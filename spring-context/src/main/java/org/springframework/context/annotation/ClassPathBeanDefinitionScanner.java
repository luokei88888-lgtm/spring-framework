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

import java.util.LinkedHashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanDefinitionHolder;
import org.springframework.beans.factory.support.AbstractBeanDefinition;
import org.springframework.beans.factory.support.BeanDefinitionDefaults;
import org.springframework.beans.factory.support.BeanDefinitionReaderUtils;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanNameGenerator;
import org.springframework.core.env.Environment;
import org.springframework.core.env.EnvironmentCapable;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ResourceLoader;
import org.springframework.util.Assert;
import org.springframework.util.ObjectUtils;
import org.springframework.util.PatternMatchUtils;

/**
 * A bean definition scanner that detects bean candidates on the classpath,
 * registering corresponding bean definitions with a given registry ({@code BeanFactory}
 * or {@code ApplicationContext}).
 *
 * <p>Candidate classes are detected through configurable type filters. The
 * default filters include classes that are annotated or meta-annotated with Spring's
 * {@link org.springframework.stereotype.Component @Component} annotation, such as the
 * {@link org.springframework.stereotype.Repository @Repository},
 * {@link org.springframework.stereotype.Service @Service}, and
 * {@link org.springframework.stereotype.Controller @Controller} stereotypes.
 *
 * <p>Also supports JSR-330's {@link jakarta.inject.Named} annotations, if available.
 *
 * @author Mark Fisher
 * @author Juergen Hoeller
 * @author Chris Beams
 * @since 2.5
 * @see AnnotationConfigApplicationContext#scan
 * @see org.springframework.stereotype.Component
 * @see org.springframework.stereotype.Repository
 * @see org.springframework.stereotype.Service
 * @see org.springframework.stereotype.Controller
 *
 * <p><b>【中文注释】</b>
 * 类路径 Bean 定义扫描器，用于自动检测类路径下的 Bean 候选组件，
 * 并将对应的 BeanDefinition 注册到给定的 {@link BeanDefinitionRegistry}（通常是 BeanFactory 或 ApplicationContext）。
 *
 * <p>候选类通过可配置的<strong>类型过滤器</strong>（TypeFilter）进行检测。
 * 默认过滤器会包含带有以下注解或元注解的类：
 * <ul>
 *   <li>{@link org.springframework.stereotype.Component @Component}</li>
 *   <li>{@link org.springframework.stereotype.Service @Service}</li>
 *   <li>{@link org.springframework.stereotype.Repository @Repository}</li>
 *   <li>{@link org.springframework.stereotype.Controller @Controller}</li>
 * </ul>
 * 同时也支持 JSR-330 的 {@link jakarta.inject.Named} 注解（如果可用）。
 *
 * <p>继承自 {@link ClassPathScanningCandidateComponentProvider}，
 * 该父类提供了候选组件发现的基础能力（如 {@link #registerDefaultFilters()}、
 * {@link #isCandidateComponent(MetadataReader)} 等方法）。
 * 本类在此基础上增加了 BeanDefinition 注册的功能。
 */
public class ClassPathBeanDefinitionScanner extends ClassPathScanningCandidateComponentProvider {

	private final BeanDefinitionRegistry registry;

	private BeanDefinitionDefaults beanDefinitionDefaults = new BeanDefinitionDefaults();

	private String @Nullable [] autowireCandidatePatterns;

	private BeanNameGenerator beanNameGenerator = AnnotationBeanNameGenerator.INSTANCE;

	private ScopeMetadataResolver scopeMetadataResolver = new AnnotationScopeMetadataResolver();

	private boolean includeAnnotationConfig = true;


	/**
	 * Create a new {@code ClassPathBeanDefinitionScanner} for the given bean factory.
	 * @param registry the {@code BeanFactory} to load bean definitions into, in the form
	 * of a {@code BeanDefinitionRegistry}
	 *
	 * <p><b>【中文注释】</b>
	 * 使用给定的 BeanFactory 创建扫描器，默认启用默认过滤器（即 {@code @Component} 及其派生注解）。
	 */
	public ClassPathBeanDefinitionScanner(BeanDefinitionRegistry registry) {
		this(registry, true);
	}

	/**
	 * Create a new {@code ClassPathBeanDefinitionScanner} for the given bean factory.
	 * <p>If the passed-in bean factory does not only implement the
	 * {@code BeanDefinitionRegistry} interface but also the {@code ResourceLoader}
	 * interface, it will be used as default {@code ResourceLoader} as well. This will
	 * usually be the case for {@link org.springframework.context.ApplicationContext}
	 * implementations.
	 * <p>If given a plain {@code BeanDefinitionRegistry}, the default {@code ResourceLoader}
	 * will be a {@link org.springframework.core.io.support.PathMatchingResourcePatternResolver}.
	 * <p>If the passed-in bean factory also implements {@link EnvironmentCapable} its
	 * environment will be used by this reader.  Otherwise, the reader will initialize and
	 * use a {@link org.springframework.core.env.StandardEnvironment}. All
	 * {@code ApplicationContext} implementations are {@code EnvironmentCapable}, while
	 * normal {@code BeanFactory} implementations are not.
	 * @param registry the {@code BeanFactory} to load bean definitions into, in the form
	 * of a {@code BeanDefinitionRegistry}
	 * @param useDefaultFilters whether to include the default filters for the
	 * {@link org.springframework.stereotype.Component @Component},
	 * {@link org.springframework.stereotype.Repository @Repository},
	 * {@link org.springframework.stereotype.Service @Service}, and
	 * {@link org.springframework.stereotype.Controller @Controller} stereotype annotations
	 * @see #setResourceLoader
	 * @see #setEnvironment
	 *
	 * <p><b>【中文注释】</b>
	 * 核心构造方法。根据 {@code useDefaultFilters} 参数决定是否注册默认过滤器。
	 * <p>当 {@code useDefaultFilters} 为 {@code true} 时（默认），
	 * 会调用父类的 {@link #registerDefaultFilters()} 方法，注册 {@code @Component}
	 * 注解的类型过滤器，使得扫描时能发现所有被 {@code @Component}
	 * 及其派生注解（{@code @Service}、{@code @Repository}、{@code @Controller}）标记的类。
	 */
	public ClassPathBeanDefinitionScanner(BeanDefinitionRegistry registry, boolean useDefaultFilters) {
		this(registry, useDefaultFilters, getOrCreateEnvironment(registry));
	}

	/**
	 * Create a new {@code ClassPathBeanDefinitionScanner} for the given bean factory and
	 * using the given {@link Environment} when evaluating bean definition profile metadata.
	 * <p>If the passed-in bean factory does not only implement the {@code
	 * BeanDefinitionRegistry} interface but also the {@link ResourceLoader} interface, it
	 * will be used as default {@code ResourceLoader} as well. This will usually be the
	 * case for {@link org.springframework.context.ApplicationContext} implementations.
	 * <p>If given a plain {@code BeanDefinitionRegistry}, the default {@code ResourceLoader}
	 * will be a {@link org.springframework.core.io.support.PathMatchingResourcePatternResolver}.
	 * @param registry the {@code BeanFactory} to load bean definitions into, in the form
	 * of a {@code BeanDefinitionRegistry}
	 * @param useDefaultFilters whether to include the default filters for the
	 * {@link org.springframework.stereotype.Component @Component},
	 * {@link org.springframework.stereotype.Repository @Repository},
	 * {@link org.springframework.stereotype.Service @Service}, and
	 * {@link org.springframework.stereotype.Controller @Controller} stereotype annotations
	 * @param environment the Spring {@link Environment} to use when evaluating bean
	 * definition profile metadata
	 * @since 3.1
	 * @see #setResourceLoader
	 */
	public ClassPathBeanDefinitionScanner(BeanDefinitionRegistry registry, boolean useDefaultFilters,
			Environment environment) {

		this(registry, useDefaultFilters, environment,
				(registry instanceof ResourceLoader resourceLoader ? resourceLoader : null));
	}

	/**
	 * Create a new {@code ClassPathBeanDefinitionScanner} for the given bean factory and
	 * using the given {@link Environment} when evaluating bean definition profile metadata.
	 * @param registry the {@code BeanFactory} to load bean definitions into, in the form
	 * of a {@code BeanDefinitionRegistry}
	 * @param useDefaultFilters whether to include the default filters for the
	 * {@link org.springframework.stereotype.Component @Component},
	 * {@link org.springframework.stereotype.Repository @Repository},
	 * {@link org.springframework.stereotype.Service @Service}, and
	 * {@link org.springframework.stereotype.Controller @Controller} stereotype annotations
	 * @param environment the Spring {@link Environment} to use when evaluating bean
	 * definition profile metadata
	 * @param resourceLoader the {@link ResourceLoader} to use
	 * @since 4.3.6
	 */
	public ClassPathBeanDefinitionScanner(BeanDefinitionRegistry registry, boolean useDefaultFilters,
			Environment environment, @Nullable ResourceLoader resourceLoader) {

		Assert.notNull(registry, "BeanDefinitionRegistry must not be null");
		this.registry = registry;

		if (useDefaultFilters) {
			registerDefaultFilters();
		}
		setEnvironment(environment);
		setResourceLoader(resourceLoader);
	}


	/**
	 * Return the BeanDefinitionRegistry that this scanner operates on.
	 *
	 * <p><b>【中文注释】</b>
	 * 返回此扫描器所操作的 {@link BeanDefinitionRegistry}。
	 */
	@Override
	public final BeanDefinitionRegistry getRegistry() {
		return this.registry;
	}

	/**
	 * Set the defaults to use for detected beans.
	 * @see BeanDefinitionDefaults
	 */
	public void setBeanDefinitionDefaults(@Nullable BeanDefinitionDefaults beanDefinitionDefaults) {
		this.beanDefinitionDefaults =
				(beanDefinitionDefaults != null ? beanDefinitionDefaults : new BeanDefinitionDefaults());
	}

	/**
	 * Return the defaults to use for detected beans (never {@code null}).
	 * @since 4.1
	 */
	public BeanDefinitionDefaults getBeanDefinitionDefaults() {
		return this.beanDefinitionDefaults;
	}

	/**
	 * Set the name-matching patterns for determining autowire candidates.
	 * @param autowireCandidatePatterns the patterns to match against
	 */
	public void setAutowireCandidatePatterns(String @Nullable ... autowireCandidatePatterns) {
		this.autowireCandidatePatterns = autowireCandidatePatterns;
	}

	/**
	 * Set the {@link BeanNameGenerator} to use for detected bean classes.
	 * <p>Default is an {@code AnnotationBeanNameGenerator}.
	 * @see AnnotationBeanNameGenerator
	 * @see FullyQualifiedAnnotationBeanNameGenerator
	 * @see FullyQualifiedConfigurationBeanNameGenerator
	 *
	 * <p><b>【中文注释】</b>
	 * 设置扫描到的 Bean 类使用的名称生成器。
	 * 默认使用 {@link AnnotationBeanNameGenerator}（基于注解生成名称）。
	 * 传入 null 时恢复为默认策略。
	 */
	public void setBeanNameGenerator(@Nullable BeanNameGenerator beanNameGenerator) {
		this.beanNameGenerator =
				(beanNameGenerator != null ? beanNameGenerator : AnnotationBeanNameGenerator.INSTANCE);
	}

	/**
	 * Set the ScopeMetadataResolver to use for detected bean classes.
	 * Note that this will override any custom "scopedProxyMode" setting.
	 * <p>The default is an {@link AnnotationScopeMetadataResolver}.
	 * @see #setScopedProxyMode
	 *
	 * <p><b>【中文注释】</b>
	 * 设置扫描到的 Bean 类使用的作用域元数据解析器。
	 * 默认使用 {@link AnnotationScopeMetadataResolver}（基于 {@code @Scope} 注解）。
	 * 注意：设置此属性会覆盖自定义的 scopedProxyMode 设置。
	 */
	public void setScopeMetadataResolver(@Nullable ScopeMetadataResolver scopeMetadataResolver) {
		this.scopeMetadataResolver =
				(scopeMetadataResolver != null ? scopeMetadataResolver : new AnnotationScopeMetadataResolver());
	}

	/**
	 * Specify the proxy behavior for non-singleton scoped beans.
	 * Note that this will override any custom "scopeMetadataResolver" setting.
	 * <p>The default is {@link ScopedProxyMode#NO}.
	 * @see #setScopeMetadataResolver
	 */
	public void setScopedProxyMode(ScopedProxyMode scopedProxyMode) {
		this.scopeMetadataResolver = new AnnotationScopeMetadataResolver(scopedProxyMode);
	}

	/**
	 * Specify whether to register annotation config post-processors.
	 * <p>The default is to register the post-processors. Turn this off
	 * to be able to ignore the annotations or to process them differently.
	 *
	 * <p><b>【中文注释】</b>
	 * 设置是否注册注解配置后处理器。默认为 {@code true}。
	 * 设为 {@code false} 可以跳过注册注解后处理器，
	 * 适用于自定义注解处理或忽略注解的场景。
	 */
	public void setIncludeAnnotationConfig(boolean includeAnnotationConfig) {
		this.includeAnnotationConfig = includeAnnotationConfig;
	}


	/**
	 * Perform a scan within the specified base packages.
	 * @param basePackages the packages to check for annotated classes
	 * @return number of beans registered
	 *
	 * <p><b>【中文注释】</b>
	 * 组件扫描的入口方法。执行流程如下：
	 * <ol>
	 *   <li>记录扫描前的 BeanDefinition 数量</li>
	 *   <li>调用 {@link #doScan(String...)} 执行实际的扫描和注册</li>
	 *   <li>如果 {@code includeAnnotationConfig} 为 true，注册注解配置的后处理器
	 *       （如 {@code ConfigurationClassPostProcessor} 等）</li>
	 *   <li>返回本次扫描新注册的 Bean 数量</li>
	 * </ol>
	 */
	public int scan(String... basePackages) {
		int beanCountAtScanStart = this.registry.getBeanDefinitionCount();

		doScan(basePackages);

		// Register annotation config processors, if necessary.
		if (this.includeAnnotationConfig) {
			AnnotationConfigUtils.registerAnnotationConfigProcessors(this.registry);
		}

		return (this.registry.getBeanDefinitionCount() - beanCountAtScanStart);
	}

	/**
	 * Perform a scan within the specified base packages,
	 * returning the registered bean definitions.
	 * <p>This method does <i>not</i> register an annotation config processor
	 * but rather leaves this up to the caller.
	 * @param basePackages the packages to check for annotated classes
	 * @return set of beans registered if any for tooling registration purposes (never {@code null})
	 *
	 * <p><b>【中文注释】</b>
	 * 实际执行扫描逻辑的核心方法。对每个基础包：
	 * <ol>
	 *   <li>调用父类 {@link #findCandidateComponents(String)} 发现候选组件类</li>
	 *   <li>对每个候选组件：
	 *     <ul>
	 *       <li>解析作用域元数据（{@code @Scope}）</li>
	 *       <li>生成 Bean 名称</li>
	 *       <li>如果候选是 {@link AbstractBeanDefinition}，应用默认设置</li>
	 *       <li>如果候选是 {@link AnnotatedBeanDefinition}，处理通用注解</li>
	 *       <li>通过 {@link #checkCandidate(String, BeanDefinition)} 检查名称是否冲突</li>
	 *       <li>注册 BeanDefinition 到 registry（如需作用域代理则包装）</li>
	 *     </ul>
	 *   </li>
	 * </ol>
	 * <p>注意：此方法不会注册注解配置后处理器，这由调用方（如 {@link #scan}）负责。
	 */
	protected Set<BeanDefinitionHolder> doScan(String... basePackages) {
		Assert.notEmpty(basePackages, "At least one base package must be specified");
		Set<BeanDefinitionHolder> beanDefinitions = new LinkedHashSet<>();
		for (String basePackage : basePackages) {
			Set<BeanDefinition> candidates = findCandidateComponents(basePackage);
			for (BeanDefinition candidate : candidates) {
				ScopeMetadata scopeMetadata = this.scopeMetadataResolver.resolveScopeMetadata(candidate);
				candidate.setScope(scopeMetadata.getScopeName());
				String beanName = this.beanNameGenerator.generateBeanName(candidate, this.registry);
				if (candidate instanceof AbstractBeanDefinition abstractBeanDefinition) {
					postProcessBeanDefinition(abstractBeanDefinition, beanName);
				}
				if (candidate instanceof AnnotatedBeanDefinition annotatedBeanDefinition) {
					AnnotationConfigUtils.processCommonDefinitionAnnotations(annotatedBeanDefinition);
				}
				if (checkCandidate(beanName, candidate)) {
					BeanDefinitionHolder definitionHolder = new BeanDefinitionHolder(candidate, beanName);
					definitionHolder =
							AnnotationConfigUtils.applyScopedProxyMode(scopeMetadata, definitionHolder, this.registry);
					beanDefinitions.add(definitionHolder);
					registerBeanDefinition(definitionHolder, this.registry);
				}
			}
		}
		return beanDefinitions;
	}

	/**
	 * Apply further settings to the given bean definition,
	 * beyond the contents retrieved from scanning the component class.
	 * @param beanDefinition the scanned bean definition
	 * @param beanName the generated bean name for the given bean
	 *
	 * <p><b>【中文注释】</b>
	 * 对扫描到的 BeanDefinition 应用额外设置：
	 * 应用默认的 BeanDefinition 配置（如默认的懒加载、自动装配模式等），
	 * 并根据 {@code autowireCandidatePatterns} 设置是否为自动装配候选者。
	 */
	protected void postProcessBeanDefinition(AbstractBeanDefinition beanDefinition, String beanName) {
		beanDefinition.applyDefaults(this.beanDefinitionDefaults);
		if (this.autowireCandidatePatterns != null) {
			beanDefinition.setAutowireCandidate(PatternMatchUtils.simpleMatch(this.autowireCandidatePatterns, beanName));
		}
	}

	/**
	 * Register the specified bean with the given registry.
	 * <p>Can be overridden in subclasses, for example, to adapt the registration
	 * process or to register further bean definitions for each scanned bean.
	 * @param definitionHolder the bean definition plus bean name for the bean
	 * @param registry the BeanDefinitionRegistry to register the bean with
	 *
	 * <p><b>【中文注释】</b>
	 * 将 BeanDefinition 注册到 registry 中。可被子类覆盖以自定义注册行为。
	 * 默认委托给 {@link BeanDefinitionReaderUtils#registerBeanDefinition}。
	 */
	protected void registerBeanDefinition(BeanDefinitionHolder definitionHolder, BeanDefinitionRegistry registry) {
		BeanDefinitionReaderUtils.registerBeanDefinition(definitionHolder, registry);
	}


	/**
	 * Check the given candidate's bean name, determining whether the corresponding
	 * bean definition needs to be registered or conflicts with an existing definition.
	 * @param beanName the suggested name for the bean
	 * @param beanDefinition the corresponding bean definition
	 * @return {@code true} if the bean can be registered as-is;
	 * {@code false} if it should be skipped because there is an
	 * existing, compatible bean definition for the specified name
	 * @throws IllegalStateException if an existing, incompatible bean definition
	 * has been found for the specified name
	 *
	 * <p><b>【中文注释】</b>
	 * 检查候选 Bean 的名称是否可用，判断逻辑如下：
	 * <ul>
	 *   <li>如果 registry 中不存在该名称的 BeanDefinition，返回 {@code true}（可注册）</li>
	 *   <li>如果已存在且是显式注册的非扫描 BeanDefinition（可覆盖），返回 {@code false}（跳过）</li>
	 *   <li>如果已存在且与当前候选兼容（来自同一来源），返回 {@code false}（跳过重复扫描）</li>
	 *   <li>如果已存在但不兼容，抛出 {@link ConflictingBeanDefinitionException} 异常</li>
	 * </ul>
	 */
	protected boolean checkCandidate(String beanName, BeanDefinition beanDefinition) throws IllegalStateException {
		if (!this.registry.containsBeanDefinition(beanName)) {
			return true;
		}

		BeanDefinition existingDef = this.registry.getBeanDefinition(beanName);
		BeanDefinition originatingDef = existingDef.getOriginatingBeanDefinition();
		if (originatingDef != null) {
			existingDef = originatingDef;
		}

		// Explicitly registered overriding bean?
		if (!(existingDef instanceof ScannedGenericBeanDefinition) &&
				(this.registry.isBeanDefinitionOverridable(beanName) || ObjectUtils.nullSafeEquals(
						beanDefinition.getBeanClassName(), existingDef.getBeanClassName()))) {
			return false;
		}

		// Scanned same file or equivalent class twice?
		if (isCompatible(beanDefinition, existingDef)) {
			return false;
		}

		throw new ConflictingBeanDefinitionException("Annotation-specified bean name '" + beanName +
				"' for bean class [" + beanDefinition.getBeanClassName() + "] conflicts with existing, " +
				"non-compatible bean definition of same name and class [" + existingDef.getBeanClassName() + "]");
	}

	/**
	 * Determine whether the given new bean definition is compatible with
	 * the given existing bean definition.
	 * <p>The default implementation considers them as compatible when the existing
	 * bean definition comes from the same source or from a non-scanning source.
	 * @param newDef the new bean definition, originated from scanning
	 * @param existingDef the existing bean definition, potentially an
	 * explicitly defined one or a previously generated one from scanning
	 * @return whether the definitions are considered as compatible, with the
	 * new definition to be skipped in favor of the existing definition
	 *
	 * <p><b>【中文注释】</b>
	 * 判断两个 BeanDefinition 是否兼容。当新的扫描定义与已有定义来源相同，
	 * 或两者内容相等时，认为是兼容的（跳过新的定义，保留已有定义）。
	 */
	protected boolean isCompatible(BeanDefinition newDef, BeanDefinition existingDef) {
		return ((newDef.getSource() != null && newDef.getSource().equals(existingDef.getSource())) ||
				newDef.equals(existingDef));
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
