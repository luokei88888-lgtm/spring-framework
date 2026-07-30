/*
 * Copyright 2002-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.springframework.context.annotation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ConfigurationCondition.ConfigurationPhase;
import org.springframework.core.annotation.AnnotationAwareOrderComparator;
import org.springframework.core.env.Environment;
import org.springframework.core.env.EnvironmentCapable;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.util.Assert;
import org.springframework.util.ClassUtils;
import org.springframework.util.MultiValueMap;

/**
 * Internal class used to evaluate {@link Conditional} annotations.
 *
 * <p><b>中文说明：</b>{@code @Conditional} 注解的内部求值器。
 *
 * <p>作用：判断一个配置类或 Bean 方法上标注的 {@code @Conditional} 是否满足条件，
 * 决定该配置类/Bean 是否应该被注册到容器中。
 *
 * <p>调用时机：在 {@code refresh()} 步骤5（{@code invokeBeanFactoryPostProcessors()}）中，
 * 由 {@link ConfigurationClassPostProcessor} 调用：
 * <ul>
 *   <li>解析 {@code @Configuration} 类时 → 判断整个配置类要不要跳过</li>
 *   <li>处理 {@code @Bean} 方法时 → 判断这个 Bean 要不要注册</li>
 * </ul>
 *
 * <p>核心判断逻辑（{@link #shouldSkip} 方法）：
 * <ol>
 *   <li>没有 {@code @Conditional} 注解 → 不跳过（正常注册）</li>
 *   <li>有 {@code @Conditional} → 收集所有 Condition 实例</li>
 *   <li>遍历每个 Condition，调用 {@code matches()}</li>
 *   <li>全部返回 true → 不跳过（注册）；任何一个返回 false → 跳过（不注册）</li>
 * </ol>
 *
 * <p>Spring Boot 中大量的条件注解（{@code @ConditionalOnClass}、{@code @ConditionalOnBean} 等）
 * 最终都走这条链路。
 *
 * @author Phillip Webb
 * @author Juergen Hoeller
 * @since 4.0
 */
class ConditionEvaluator {

	/**
	 * 条件上下文，封装了 BeanFactory、Environment、ResourceLoader、ClassLoader 等信息，
	 * 供 Condition.matches() 使用，让条件判断可以访问容器和环境信息。
	 */
	private final ConditionContextImpl context;


	/**
	 * Create a new {@link ConditionEvaluator} instance.
	 *
	 * <p><b>中文说明：</b>构造方法，创建条件求值器。
	 *
	 * @param registry      BeanDefinitionRegistry，用于注册/查询 Bean 定义（可为 null）
	 * @param environment   环境信息，包含属性源、Profile 等（可为 null，会自动创建默认环境）
	 * @param resourceLoader 资源加载器（可为 null，会自动创建默认加载器）
	 */
	public ConditionEvaluator(@Nullable BeanDefinitionRegistry registry,
			@Nullable Environment environment, @Nullable ResourceLoader resourceLoader) {

		this.context = new ConditionContextImpl(registry, environment, resourceLoader);
	}


	/**
	 * Determine if an item should be skipped based on {@code @Conditional} annotations.
	 * The {@link ConfigurationPhase} will be deduced from the type of item (i.e. a
	 * {@code @Configuration} class will be {@link ConfigurationPhase#PARSE_CONFIGURATION})
	 *
	 * <p><b>中文说明：</b>根据 {@code @Conditional} 注解判断是否应该跳过某个配置项。
	 * 阶段会根据元数据类型自动推断：{@code @Configuration} 类 → PARSE_CONFIGURATION，
	 * 其他（如 {@code @Bean} 方法）→ REGISTER_BEAN。
	 *
	 * @param metadata the meta data
	 * @return if the item should be skipped  {@code true} = 跳过（不注册），{@code false} = 不跳过（正常注册）
	 */
	public boolean shouldSkip(AnnotatedTypeMetadata metadata) {
		return shouldSkip(metadata, null);
	}

	/**
	 * Determine if an item should be skipped based on {@code @Conditional} annotations.
	 *
	 * <p><b>中文说明：</b>核心判断方法。根据 {@code @Conditional} 注解决定是否跳过某个配置项。
	 *
	 * <p>执行逻辑：
	 * <ol>
	 *   <li>没有 {@code @Conditional} 注解 → 返回 false（不跳过，正常注册）</li>
	 *   <li>phase 为 null 时，根据元数据类型自动推断阶段</li>
	 *   <li>收集所有 Condition 实例（从 {@code @Conditional} 的 value 属性中获取）</li>
	 *   <li>遍历每个 Condition，调用 {@code condition.matches(context, metadata)}</li>
	 *   <li>如果某个 Condition 不匹配 → 返回 true（跳过，不注册）</li>
	 *   <li>如果 Condition 是 ConfigurationCondition，只在对应的阶段才执行判断</li>
	 *   <li>全部匹配 → 返回 false（不跳过，正常注册）</li>
	 * </ol>
	 *
	 * @param metadata the annotated type metadata（被检查的类或方法的元数据）
	 * @param phase    the configuration phase（当前所处的阶段，null 时自动推断）
	 * @return {@code true} = 跳过（不注册），{@code false} = 不跳过（正常注册）
	 */
	public boolean shouldSkip(@Nullable AnnotatedTypeMetadata metadata, @Nullable ConfigurationPhase phase) {
		// 没有 @Conditional 注解 → 不跳过（正常注册）
		if (metadata == null || !metadata.isAnnotated(Conditional.class.getName())) {
			return false;
		}

		// phase 为 null 时自动推断阶段
		if (phase == null) {
			// 如果是 @Configuration 类 → 进入解析配置类阶段
			if (metadata instanceof AnnotationMetadata annotationMetadata &&
					ConfigurationClassUtils.isConfigurationCandidate(annotationMetadata)) {
				return shouldSkip(metadata, ConfigurationPhase.PARSE_CONFIGURATION);
			}
			// 否则（如 @Bean 方法）→ 进入注册 Bean 阶段
			return shouldSkip(metadata, ConfigurationPhase.REGISTER_BEAN);
		}

		// 收集 @Conditional 注解中指定的所有 Condition 实例
		List<Condition> conditions = collectConditions(metadata);
		// 遍历每个 Condition，逐一判断
		for (Condition condition : conditions) {
			ConfigurationPhase requiredPhase = null;
			// 如果是 ConfigurationCondition，获取它要求的阶段
			if (condition instanceof ConfigurationCondition configurationCondition) {
				requiredPhase = configurationCondition.getConfigurationPhase();
			}
			// 如果阶段匹配（或没有阶段要求），且 matches() 返回 false → 跳过
			if ((requiredPhase == null || requiredPhase == phase) && !condition.matches(this.context, metadata)) {
				return true;  // 任何一个条件不满足就跳过
			}
		}

		// 全部条件都满足 → 不跳过（正常注册）
		return false;
	}

	/**
	 * Return the {@linkplain Condition conditions} that should be applied when
	 * considering the given annotated type.
	 *
	 * <p><b>中文说明：</b>收集指定元数据上 {@code @Conditional} 注解中声明的所有 Condition 实例。
	 * 从 {@code @Conditional({A.class, B.class})} 中取出 A、B 的类名，
	 * 反射实例化后按 {@code @Order} 排序返回。
	 *
	 * @param metadata the metadata of the annotated type（类或方法的元数据）
	 * @return the ordered list of conditions for that type（排序后的 Condition 列表）
	 */
	List<Condition> collectConditions(@Nullable AnnotatedTypeMetadata metadata) {
		// 没有 @Conditional 注解 → 返回空列表
		if (metadata == null || !metadata.isAnnotated(Conditional.class.getName())) {
			return Collections.emptyList();
		}

		List<Condition> conditions = new ArrayList<>();
		// 遍历 @Conditional 的 value 属性（可能有多个值，每个值是一个 Condition 类名数组）
		for (String[] conditionClasses : getConditionClasses(metadata)) {
			for (String conditionClass : conditionClasses) {
				// 通过反射实例化 Condition 类
				Condition condition = getCondition(conditionClass, this.context.getClassLoader());
				conditions.add(condition);
			}
		}
		// 按 @Order 注解排序（优先级高的先执行）
		AnnotationAwareOrderComparator.sort(conditions);
		return conditions;
	}

	/**
	 * <b>中文说明：</b>从元数据中获取 {@code @Conditional} 注解的 value 属性值。
	 * 例如 {@code @Conditional({OnClassCondition.class, OnBeanCondition.class})}
	 * 会返回包含这两个类名的列表。
	 */
	@SuppressWarnings("unchecked")
	private List<String[]> getConditionClasses(AnnotatedTypeMetadata metadata) {
		MultiValueMap<String, @Nullable Object> attributes = metadata.getAllAnnotationAttributes(Conditional.class.getName(), true);
		Object values = (attributes != null ? attributes.get("value") : null);
		return (List<String[]>) (values != null ? values : Collections.emptyList());
	}

	/**
	 * <b>中文说明：</b>通过反射实例化一个 Condition 类。
	 */
	private Condition getCondition(String conditionClassName, @Nullable ClassLoader classloader) {
		Class<?> conditionClass = ClassUtils.resolveClassName(conditionClassName, classloader);
		return (Condition) BeanUtils.instantiateClass(conditionClass);
	}


	/**
	 * Implementation of a {@link ConditionContext}.
	 *
	 * <p><b>中文说明：</b>{@link ConditionContext} 的内部实现类。
	 * 封装了 {@code Condition.matches()} 执行时需要用到的上下文信息，
	 * 包括 BeanFactory、Environment、ResourceLoader、ClassLoader。
	 * 让 Condition 实现类可以通过这些信息做条件判断（例如检查 classpath 中是否有某个类、
	 * 检查某个属性是否配置、检查容器中是否有某个 Bean 等）。
	 */
	private static class ConditionContextImpl implements ConditionContext {

		/** BeanDefinition 注册表，用于查询/注册 Bean 定义 */
		private final @Nullable BeanDefinitionRegistry registry;

		/** BeanFactory，用于查询容器中的 Bean */
		private final @Nullable ConfigurableListableBeanFactory beanFactory;

		/** 环境信息，包含属性源和 Profile */
		private final Environment environment;

		/** 资源加载器 */
		private final ResourceLoader resourceLoader;

		/** 类加载器 */
		private final @Nullable ClassLoader classLoader;

		public ConditionContextImpl(@Nullable BeanDefinitionRegistry registry,
				@Nullable Environment environment, @Nullable ResourceLoader resourceLoader) {

			this.registry = registry;
			// 从 registry 中推断 BeanFactory（如果 registry 本身就是 BeanFactory 或 ApplicationContext）
			this.beanFactory = deduceBeanFactory(registry);
			// 环境信息：优先使用传入的，否则从 registry 中推断，都没有则创建默认环境
			this.environment = (environment != null ? environment : deduceEnvironment(registry));
			// 资源加载器：优先使用传入的，否则从 registry 中推断
			this.resourceLoader = (resourceLoader != null ? resourceLoader : deduceResourceLoader(registry));
			// 类加载器：从 resourceLoader 或 beanFactory 中获取
			this.classLoader = deduceClassLoader(resourceLoader, this.beanFactory);
		}

		/**
		 * <b>中文说明：</b>从 registry 中推断 BeanFactory。
		 * 如果 registry 本身就是 ConfigurableListableBeanFactory → 直接用；
		 * 如果是 ApplicationContext → 从其中获取 BeanFactory。
		 */
		private static @Nullable ConfigurableListableBeanFactory deduceBeanFactory(@Nullable BeanDefinitionRegistry source) {
			if (source instanceof ConfigurableListableBeanFactory configurableListableBeanFactory) {
				return configurableListableBeanFactory;
			}
			if (source instanceof ConfigurableApplicationContext configurableApplicationContext) {
				return configurableApplicationContext.getBeanFactory();
			}
			return null;
		}

		/**
		 * <b>中文说明：</b>从 registry 中推断 Environment。
		 * 如果 registry 实现了 EnvironmentCapable（如 ApplicationContext）→ 用其环境；
		 * 否则创建默认的 StandardEnvironment。
		 */
		private static Environment deduceEnvironment(@Nullable BeanDefinitionRegistry source) {
			if (source instanceof EnvironmentCapable environmentCapable) {
				return environmentCapable.getEnvironment();
			}
			return new StandardEnvironment();
		}

		/**
		 * <b>中文说明：</b>从 registry 中推断 ResourceLoader。
		 * 如果 registry 本身就是 ResourceLoader（如 ApplicationContext）→ 直接用；
		 * 否则创建默认的 DefaultResourceLoader。
		 */
		private static ResourceLoader deduceResourceLoader(@Nullable BeanDefinitionRegistry source) {
			if (source instanceof ResourceLoader resourceLoader) {
				return resourceLoader;
			}
			return new DefaultResourceLoader();
		}

		/**
		 * <b>中文说明：</b>推断 ClassLoader。
		 * 优先从 resourceLoader 获取，其次从 beanFactory 获取，最后使用默认的。
		 */
		private static @Nullable ClassLoader deduceClassLoader(@Nullable ResourceLoader resourceLoader,
				@Nullable ConfigurableListableBeanFactory beanFactory) {

			if (resourceLoader != null) {
				ClassLoader classLoader = resourceLoader.getClassLoader();
				if (classLoader != null) {
					return classLoader;
				}
			}
			if (beanFactory != null) {
				return beanFactory.getBeanClassLoader();
			}
			return ClassUtils.getDefaultClassLoader();
		}

		/**
		 * <b>中文说明：</b>返回 BeanDefinitionRegistry，用于注册/查询 Bean 定义。
		 * Condition 实现类可以通过它检查容器中是否有某个 Bean。
		 */
		@Override
		public BeanDefinitionRegistry getRegistry() {
			Assert.state(this.registry != null, "No BeanDefinitionRegistry available");
			return this.registry;
		}

		/**
		 * <b>中文说明：</b>返回 BeanFactory，用于查询容器中的 Bean。
		 */
		@Override
		public @Nullable ConfigurableListableBeanFactory getBeanFactory() {
			return this.beanFactory;
		}

		/**
		 * <b>中文说明：</b>返回环境信息，包含系统属性、环境变量、配置文件属性等。
		 * Condition 实现类可以通过它检查某个属性是否配置（如 {@code @ConditionalOnProperty}）。
		 */
		@Override
		public Environment getEnvironment() {
			return this.environment;
		}

		/**
		 * <b>中文说明：</b>返回资源加载器，用于加载 classpath、文件系统等资源。
		 */
		@Override
		public ResourceLoader getResourceLoader() {
			return this.resourceLoader;
		}

		/**
		 * <b>中文说明：</b>返回类加载器。Condition 实现类可以通过它检查 classpath 中是否有某个类
		 * （如 {@code @ConditionalOnClass} 就是用它来判断的）。
		 */
		@Override
		public @Nullable ClassLoader getClassLoader() {
			return this.classLoader;
		}
	}

}
