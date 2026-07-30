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

import java.lang.annotation.Annotation;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import org.springframework.beans.factory.annotation.AnnotatedGenericBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanDefinitionCustomizer;
import org.springframework.beans.factory.config.BeanDefinitionHolder;
import org.springframework.beans.factory.support.AutowireCandidateQualifier;
import org.springframework.beans.factory.support.BeanDefinitionReaderUtils;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanNameGenerator;
import org.springframework.core.env.Environment;
import org.springframework.core.env.EnvironmentCapable;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.util.Assert;

/**
 * Convenient adapter for programmatic registration of bean classes.
 *
 * <p>This is an alternative to {@link ClassPathBeanDefinitionScanner}, applying
 * the same resolution of annotations but for explicitly registered classes only.
 *
 * @author Juergen Hoeller
 * @author Chris Beams
 * @author Sam Brannen
 * @author Phillip Webb
 * @author Yanming Zhou
 * @since 3.0
 * @see AnnotationConfigApplicationContext#register
 *
 * <p><b>【中文注释】</b>
 * 用于以编程方式注册注解形式的 BeanDefinition 的便捷适配器。
 * 与 {@link ClassPathBeanDefinitionScanner} 不同，本类仅处理<strong>显式注册</strong>的类，
 * 而不是从类路径自动扫描。
 *
 * <p>主要职责：
 * <ul>
 *   <li>将 {@code @Configuration}、{@code @Component} 等注解的类解析为 {@link BeanDefinition}</li>
 *   <li>处理类上的通用注解（如 {@code @Lazy}、{@code @Primary}、{@code @DependsOn} 等）</li>
 *   <li>支持 {@code @Conditional} 条件化注册</li>
 *   <li>支持作用域（{@code @Scope}）和作用域代理的处理</li>
 * </ul>
 *
 * <p>在构造方法中，会调用
 * {@link AnnotationConfigUtils#registerAnnotationConfigProcessors(BeanDefinitionRegistry)}
 * 注册内置的 BeanFactory 后处理器（如 {@code ConfigurationClassPostProcessor}、
 * {@code AutowiredAnnotationBeanPostProcessor} 等），
 * 这些后处理器是注解驱动的依赖注入和 {@code @Configuration} 类处理的基础。
 */
public class AnnotatedBeanDefinitionReader {

	private final BeanDefinitionRegistry registry;

	private BeanNameGenerator beanNameGenerator = AnnotationBeanNameGenerator.INSTANCE;

	private ScopeMetadataResolver scopeMetadataResolver = new AnnotationScopeMetadataResolver();

	private ConditionEvaluator conditionEvaluator;


	/**
	 * Create a new {@code AnnotatedBeanDefinitionReader} for the given registry.
	 * <p>If the registry is {@link EnvironmentCapable}, for example, is an {@code ApplicationContext},
	 * the {@link Environment} will be inherited, otherwise a new
	 * {@link StandardEnvironment} will be created and used.
	 * @param registry the {@code BeanFactory} to load bean definitions into,
	 * in the form of a {@code BeanDefinitionRegistry}
	 * @see #AnnotatedBeanDefinitionReader(BeanDefinitionRegistry, Environment)
	 * @see #setEnvironment(Environment)
	 *
	 * <p><b>【中文注释】</b>
	 * 使用给定的 {@link BeanDefinitionRegistry} 创建读取器。
	 * 如果 registry 实现了 {@link EnvironmentCapable}（如 ApplicationContext），
	 * 会继承其 Environment；否则创建一个新的 {@link StandardEnvironment}。
	 */
	public AnnotatedBeanDefinitionReader(BeanDefinitionRegistry registry) {
		this(registry, getOrCreateEnvironment(registry));
	}

	/**
	 * Create a new {@code AnnotatedBeanDefinitionReader} for the given registry,
	 * using the given {@link Environment}.
	 * @param registry the {@code BeanFactory} to load bean definitions into,
	 * in the form of a {@code BeanDefinitionRegistry}
	 * @param environment the {@code Environment} to use when evaluating bean definition
	 * profiles.
	 * @since 3.1
	 *
	 * <p><b>【中文注释】</b>
	 * 使用给定的 registry 和 Environment 创建读取器。
	 * <p>此构造方法执行了关键的初始化操作：
	 * <ol>
	 *   <li>保存 BeanDefinitionRegistry 引用</li>
	 *   <li>创建 {@link ConditionEvaluator}（用于 {@code @Conditional} 条件评估）</li>
	 *   <li>调用 {@link AnnotationConfigUtils#registerAnnotationConfigProcessors(BeanDefinitionRegistry)}，
	 *       注册内置的 BeanFactory 后处理器，包括：
	 *       <ul>
	 *         <li>{@code ConfigurationClassPostProcessor} —— 处理 {@code @Configuration} 类</li>
	 *         <li>{@code AutowiredAnnotationBeanPostProcessor} —— 处理 {@code @Autowired} 注入</li>
	 *         <li>{@code CommonAnnotationBeanPostProcessor} —— 处理 JSR-250 注解</li>
	 *         <li>以及事件监听器、AOP 相关的后处理器等</li>
	 *       </ul>
	 *   </li>
	 * </ol>
	 * 这些后处理器是 Spring 注解驱动功能的基础设施。
	 */
	public AnnotatedBeanDefinitionReader(BeanDefinitionRegistry registry, Environment environment) {
		Assert.notNull(registry, "BeanDefinitionRegistry must not be null");
		Assert.notNull(environment, "Environment must not be null");
		this.registry = registry;
		this.conditionEvaluator = new ConditionEvaluator(registry, environment, null);
		// ⭐ 注册 Spring 核心后处理器（这是 Spring 注解驱动的基础设施！）
		// 注册：ConfigurationClassPostProcessor、AutowiredAnnotationBeanPostProcessor、
		//       CommonAnnotationBeanPostProcessor、EventListenerMethodProcessor、EventListenerFactory
		AnnotationConfigUtils.registerAnnotationConfigProcessors(this.registry);
	}


	/**
	 * Get the BeanDefinitionRegistry that this reader operates on.
	 *
	 * <p><b>【中文注释】</b>
	 * 获取此读取器所操作的 {@link BeanDefinitionRegistry}。
	 */
	public final BeanDefinitionRegistry getRegistry() {
		return this.registry;
	}

	/**
	 * Set the {@code Environment} to use when evaluating whether
	 * {@link Conditional @Conditional}-annotated component classes should be registered.
	 * <p>The default is a {@link StandardEnvironment}.
	 *
	 * <p><b>【中文注释】</b>
	 * 设置用于条件评估的 {@link Environment}。
	 * 更新内部 {@link ConditionEvaluator}，以便在注册 Bean 时正确评估
	 * {@code @Conditional} 注解。默认使用 {@link StandardEnvironment}。
	 */
	public void setEnvironment(Environment environment) {
		this.conditionEvaluator = new ConditionEvaluator(this.registry, environment, null);
	}

	/**
	 * Set the {@code BeanNameGenerator} to use for detected bean classes.
	 * <p>The default is an {@link AnnotationBeanNameGenerator}.
	 * @see FullyQualifiedAnnotationBeanNameGenerator
	 * @see FullyQualifiedConfigurationBeanNameGenerator
	 *
	 * <p><b>【中文注释】</b>
	 * 设置用于生成 Bean 名称的 {@link BeanNameGenerator}。
	 * 默认使用 {@link AnnotationBeanNameGenerator}（基于注解生成名称）。
	 * 传入 null 时将恢复为默认策略。
	 */
	public void setBeanNameGenerator(@Nullable BeanNameGenerator beanNameGenerator) {
		this.beanNameGenerator =
				(beanNameGenerator != null ? beanNameGenerator : AnnotationBeanNameGenerator.INSTANCE);
	}

	/**
	 * Set the {@code ScopeMetadataResolver} to use for registered component classes.
	 * <p>The default is an {@link AnnotationScopeMetadataResolver}.
	 *
	 * <p><b>【中文注释】</b>
	 * 设置用于解析作用域元数据的 {@link ScopeMetadataResolver}。
	 * 默认使用 {@link AnnotationScopeMetadataResolver}（基于 {@code @Scope} 注解解析）。
	 */
	public void setScopeMetadataResolver(@Nullable ScopeMetadataResolver scopeMetadataResolver) {
		this.scopeMetadataResolver =
				(scopeMetadataResolver != null ? scopeMetadataResolver : new AnnotationScopeMetadataResolver());
	}


	/**
	 * Register one or more component classes to be processed.
	 * <p>Calls to {@code register} are idempotent; adding the same
	 * component class more than once has no additional effect.
	 * @param componentClasses one or more component classes,
	 * for example, {@link Configuration @Configuration} classes
	 *
	 * <p><b>【中文注释】</b>
	 * 注册一个或多个组件类。遍历每个类，委托给 {@link #registerBean(Class)} 处理。
	 * 该方法是幂等的，多次注册同一个类不会产生额外效果。
	 */
	public void register(Class<?>... componentClasses) {
		for (Class<?> componentClass : componentClasses) {
			registerBean(componentClass);
		}
	}

	/**
	 * Register a bean from the given bean class, deriving its metadata from
	 * class-declared annotations.
	 * @param beanClass the class of the bean
	 *
	 * <p><b>【中文注释】</b>
	 * 注册单个 Bean 类，从类声明的注解中自动推断 Bean 元数据。
	 * 委托给 {@link #doRegisterBean} 方法完成实际注册逻辑。
	 */
	public void registerBean(Class<?> beanClass) {
		doRegisterBean(beanClass, null, null, null, null);
	}

	/**
	 * Register a bean from the given bean class, deriving its metadata from
	 * class-declared annotations.
	 * @param beanClass the class of the bean
	 * @param name an explicit name for the bean
	 * (or {@code null} for generating a default bean name)
	 * @since 5.2
	 */
	public void registerBean(Class<?> beanClass, @Nullable String name) {
		doRegisterBean(beanClass, name, null, null, null);
	}

	/**
	 * Register a bean from the given bean class, deriving its metadata from
	 * class-declared annotations.
	 * @param beanClass the class of the bean
	 * @param qualifiers specific qualifier annotations to consider,
	 * in addition to qualifiers at the bean class level
	 */
	@SuppressWarnings("unchecked")
	public void registerBean(Class<?> beanClass, Class<? extends Annotation>... qualifiers) {
		doRegisterBean(beanClass, null, qualifiers, null, null);
	}

	/**
	 * Register a bean from the given bean class, deriving its metadata from
	 * class-declared annotations.
	 * @param beanClass the class of the bean
	 * @param name an explicit name for the bean
	 * (or {@code null} for generating a default bean name)
	 * @param qualifiers specific qualifier annotations to consider,
	 * in addition to qualifiers at the bean class level
	 */
	@SuppressWarnings("unchecked")
	public void registerBean(Class<?> beanClass, @Nullable String name,
			Class<? extends Annotation>... qualifiers) {

		doRegisterBean(beanClass, name, qualifiers, null, null);
	}

	/**
	 * Register a bean from the given bean class, deriving its metadata from
	 * class-declared annotations, using the given supplier for obtaining a new
	 * instance (possibly declared as a lambda expression or method reference).
	 * @param beanClass the class of the bean
	 * @param supplier a callback for creating an instance of the bean
	 * (may be {@code null})
	 * @since 5.0
	 */
	public <T> void registerBean(Class<T> beanClass, @Nullable Supplier<T> supplier) {
		doRegisterBean(beanClass, null, null, supplier, null);
	}

	/**
	 * Register a bean from the given bean class, deriving its metadata from
	 * class-declared annotations, using the given supplier for obtaining a new
	 * instance (possibly declared as a lambda expression or method reference).
	 * @param beanClass the class of the bean
	 * @param name an explicit name for the bean
	 * (or {@code null} for generating a default bean name)
	 * @param supplier a callback for creating an instance of the bean
	 * (may be {@code null})
	 * @since 5.0
	 */
	public <T> void registerBean(Class<T> beanClass, @Nullable String name, @Nullable Supplier<T> supplier) {
		doRegisterBean(beanClass, name, null, supplier, null);
	}

	/**
	 * Register a bean from the given bean class, deriving its metadata from
	 * class-declared annotations.
	 * @param beanClass the class of the bean
	 * @param name an explicit name for the bean
	 * (or {@code null} for generating a default bean name)
	 * @param supplier a callback for creating an instance of the bean
	 * (may be {@code null})
	 * @param customizers one or more callbacks for customizing the factory's
	 * {@link BeanDefinition}, for example, setting a lazy-init or primary flag
	 * @since 5.2
	 */
	public <T> void registerBean(Class<T> beanClass, @Nullable String name, @Nullable Supplier<T> supplier,
			BeanDefinitionCustomizer... customizers) {

		doRegisterBean(beanClass, name, null, supplier, customizers);
	}

	/**
	 * Register a bean from the given bean class, deriving its metadata from
	 * class-declared annotations.
	 * @param beanClass the class of the bean
	 * @param name an explicit name for the bean
	 * (or {@code null} for generating a default bean name)
	 * @param qualifiers specific qualifier annotations to consider,
	 * in addition to qualifiers at the bean class level
	 * @param supplier a callback for creating an instance of the bean
	 * (may be {@code null})
	 * @param customizers one or more callbacks for customizing the factory's
	 * {@link BeanDefinition}, for example, setting a lazy-init or primary flag
	 * @since 5.0
	 *
	 * <p><b>【中文注释】</b>
	 * 注册 Bean 的核心内部方法，所有 {@code registerBean} 重载方法最终都会调用此方法。
	 *
	 * <p>执行流程：
	 * <ol>
	 *   <li>根据 beanClass 创建 {@link AnnotatedGenericBeanDefinition}</li>
	 *   <li>通过 {@link ConditionEvaluator} 评估 {@code @Conditional} 条件，不满足则跳过</li>
	 *   <li>解析作用域元数据（{@code @Scope} 注解）</li>
	 *   <li>生成或使用指定的 Bean 名称</li>
	 *   <li>处理通用注解（{@code @Lazy}、{@code @Primary}、{@code @DependsOn} 等）</li>
	 *   <li>处理额外的限定符注解（qualifiers）</li>
	 *   <li>应用 {@link BeanDefinitionCustomizer} 自定义回调</li>
	 *   <li>根据作用域代理模式创建代理包装（如需要）</li>
	 *   <li>将最终的 BeanDefinition 注册到 registry</li>
	 * </ol>
	 */
	private <T> void doRegisterBean(Class<T> beanClass, @Nullable String name,
			Class<? extends Annotation> @Nullable [] qualifiers, @Nullable Supplier<T> supplier,
			BeanDefinitionCustomizer @Nullable [] customizers) {

		AnnotatedGenericBeanDefinition abd = new AnnotatedGenericBeanDefinition(beanClass);
		if (this.conditionEvaluator.shouldSkip(abd.getMetadata())) {
			return;
		}

		abd.setAttribute(ConfigurationClassUtils.CANDIDATE_ATTRIBUTE, Boolean.TRUE);
		abd.setInstanceSupplier(supplier);
		ScopeMetadata scopeMetadata = this.scopeMetadataResolver.resolveScopeMetadata(abd);
		abd.setScope(scopeMetadata.getScopeName());
		String beanName = (name != null ? name : this.beanNameGenerator.generateBeanName(abd, this.registry));

		AnnotationConfigUtils.processCommonDefinitionAnnotations(abd);
		if (qualifiers != null) {
			for (Class<? extends Annotation> qualifier : qualifiers) {
				if (Primary.class == qualifier) {
					abd.setPrimary(true);
				}
				else if (Fallback.class == qualifier) {
					abd.setFallback(true);
				}
				else if (Lazy.class == qualifier) {
					abd.setLazyInit(true);
				}
				else {
					abd.addQualifier(new AutowireCandidateQualifier(qualifier));
				}
			}
		}
		if (customizers != null) {
			for (BeanDefinitionCustomizer customizer : customizers) {
				customizer.customize(abd);
			}
		}

		BeanDefinitionHolder definitionHolder = new BeanDefinitionHolder(abd, beanName);
		definitionHolder = AnnotationConfigUtils.applyScopedProxyMode(scopeMetadata, definitionHolder, this.registry);
		BeanDefinitionReaderUtils.registerBeanDefinition(definitionHolder, this.registry);
	}


	/**
	 * Get the Environment from the given registry if possible, otherwise return a new
	 * StandardEnvironment.
	 *
	 * <p><b>【中文注释】</b>
	 * 工具方法：从 registry 获取 Environment，如果 registry 实现了
	 * {@link EnvironmentCapable} 则使用其 Environment，否则创建新的 {@link StandardEnvironment}。
	 */
	private static Environment getOrCreateEnvironment(BeanDefinitionRegistry registry) {
		Assert.notNull(registry, "BeanDefinitionRegistry must not be null");
		if (registry instanceof EnvironmentCapable environmentCapable) {
			return environmentCapable.getEnvironment();
		}
		return new StandardEnvironment();
	}

}
