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

import java.util.Arrays;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import org.springframework.beans.factory.config.BeanDefinitionCustomizer;
import org.springframework.beans.factory.support.BeanNameGenerator;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.metrics.StartupStep;
import org.springframework.util.Assert;

/**
 * Standalone application context, accepting <em>component classes</em> as input &mdash;
 * in particular {@link Configuration @Configuration}-annotated classes, but also plain
 * {@link org.springframework.stereotype.Component @Component} types and JSR-330 compliant
 * classes using {@code jakarta.inject} annotations.
 *
 * <p>Allows for registering classes one by one using {@link #register(Class...)}
 * as well as for classpath scanning using {@link #scan(String...)}.
 *
 * <p>In case of multiple {@code @Configuration} classes, {@link Bean @Bean} methods
 * defined in later classes will override those defined in earlier classes. This can
 * be leveraged to deliberately override certain bean definitions via an extra
 * {@code @Configuration} class.
 *
 * <p>See {@link Configuration @Configuration}'s javadoc for usage examples.
 *
 * @author Juergen Hoeller
 * @author Chris Beams
 * @since 3.0
 * @see #register
 * @see #scan
 * @see AnnotatedBeanDefinitionReader
 * @see ClassPathBeanDefinitionScanner
 * @see org.springframework.context.support.GenericXmlApplicationContext
 *
 * <p><b>【中文注释】</b>
 * 基于注解配置的 ApplicationContext 实现，是 Spring 中最常用的容器。
 * 继承自 {@link GenericApplicationContext}，实现了 {@link AnnotationConfigRegistry} 接口。
 *
 * <p>该容器接受<strong>组件类</strong>（component classes）作为输入，特别是
 * {@link Configuration @Configuration} 注解的类，也支持普通的
 * {@link org.springframework.stereotype.Component @Component} 类型以及
 * JSR-330 规范的 {@code jakarta.inject} 注解。
 *
 * <p>内部持有两个核心组件：
 * <ul>
 *   <li>{@link AnnotatedBeanDefinitionReader} —— 用于注册注解形式的 BeanDefinition</li>
 *   <li>{@link ClassPathBeanDefinitionScanner} —— 用于类路径扫描，自动发现组件</li>
 * </ul>
 *
 * <p>典型启动流程（以配置类为例）：
 * <pre>
 *   AnnotationConfigApplicationContext context =
 *       new AnnotationConfigApplicationContext(AppConfig.class);
 * </pre>
 * 上述构造方法内部依次执行：<code>this()</code>（初始化 reader 和 scanner）
 * &rarr; <code>register()</code>（注册配置类）&rarr; <code>refresh()</code>（刷新容器）。
 *
 * <p>也可先使用无参构造，手动调用 {@link #register(Class...)} 和 {@link #scan(String...)}，
 * 最后调用 {@link #refresh()} 完成容器刷新。
 */
public class AnnotationConfigApplicationContext extends GenericApplicationContext implements AnnotationConfigRegistry {

	private final AnnotatedBeanDefinitionReader reader;

	private final ClassPathBeanDefinitionScanner scanner;


	/**
	 * 【学习入口 · 重要】无参构造方法，Spring 容器启动的起点。
	 *
	 * 做了两件关键的事：
	 * 1. 创建 AnnotatedBeanDefinitionReader：
	 *    → 内部调用 AnnotationConfigUtils.registerAnnotationConfigProcessors()
	 *    → 注册 5 个核心后处理器：ConfigurationClassPostProcessor（@Configuration、@ComponentScan）
	 *      AutowiredAnnotationBeanPostProcessor（@Autowired、@Value）
	 *      CommonAnnotationBeanPostProcessor（@Resource、@PostConstruct）
	 *      EventListenerMethodProcessor（@EventListener）
	 *      EventListenerFactory（@EventListener 工厂）
	 *    → 没有这一步，Spring 的注解驱动全部失效！
	 *
	 * 2. 创建 ClassPathBeanDefinitionScanner：
	 *    → 注册默认过滤器，用于识别 @Component 及其派生注解（@Service、@Repository、@Controller）
	 *    → 此时只是创建扫描器，还没有开始扫描（扫描在 refresh() 步骤5 触发）
	 *
	 * Create a new AnnotationConfigApplicationContext that needs to be populated
	 * through {@link #register} calls and then manually {@linkplain #refresh refreshed}.
	 *
	 * <p><b>【中文注释】</b>
	 * 无参构造方法。创建一个空的 ApplicationContext，需要手动调用
	 * {@link #register(Class...)} 或 {@link #scan(String...)} 注册组件，
	 * 然后调用 {@link #refresh()} 刷新容器以完成初始化。
	 *
	 * <p>内部初始化流程：
	 * <ol>
	 *   <li>创建 {@link AnnotatedBeanDefinitionReader}（同时会注册内置的 BeanFactory 后处理器）</li>
	 *   <li>创建 {@link ClassPathBeanDefinitionScanner}</li>
	 * </ol>
	 */
	public AnnotationConfigApplicationContext() {
		// 创建注解 Bean 定义读取器，内部会注册 Spring 所有核心后处理器
		this.reader = new AnnotatedBeanDefinitionReader(this);
		// 创建类路径扫描器，注册 @Component 过滤器（@Service、@Repository、@Controller 都是 @Component 的派生）
		this.scanner = new ClassPathBeanDefinitionScanner(this);
	}

	/**
	 * Create a new AnnotationConfigApplicationContext with the given DefaultListableBeanFactory.
	 * @param beanFactory the DefaultListableBeanFactory instance to use for this context
	 *
	 * <p><b>【中文注释】</b>
	 * 使用给定的 {@link DefaultListableBeanFactory} 构造容器。
	 * 允许外部传入自定义的 BeanFactory，适用于需要对 BeanFactory 进行特殊配置的场景。
	 */
	public AnnotationConfigApplicationContext(DefaultListableBeanFactory beanFactory) {
		super(beanFactory);
		this.reader = new AnnotatedBeanDefinitionReader(this);
		this.scanner = new ClassPathBeanDefinitionScanner(this);
	}

	/**
	 * Create a new AnnotationConfigApplicationContext, deriving bean definitions
	 * from the given component classes and automatically refreshing the context.
	 * @param componentClasses one or more component classes &mdash; for example,
	 * {@link Configuration @Configuration} classes
	 *
	 * <p><b>【中文注释】</b>
	 * 最常用的构造方法，传入一个或多个配置类（如 {@code @Configuration} 类），
	 * 自动完成容器的初始化、注册和刷新。
	 *
	 * <p><b>【学习入口 · 重要】Spring 容器启动的完整流程就这三步：</b>
	 * <pre>
	 * new AnnotationConfigApplicationContext(AppConfig.class)
	 *   │
	 *   ├── 第1步：this()
	 *   │     ├── 创建 AnnotatedBeanDefinitionReader
	 *   │     │     └── 注册 5 个核心后处理器（@Autowired、@ComponentScan 等的基础设施）
	 *   │     └── 创建 ClassPathBeanDefinitionScanner
	 *   │           └── 注册 @Component 过滤器
	 *   │     → 此时容器有了"工具"，但还没有任何 Bean 定义
	 *   │
	 *   ├── 第2步：register(AppConfig.class)
	 *   │     └── 把 AppConfig 的信息（BeanDefinition）存入容器
	 *   │     → 此时容器有了"档案"，但还没有创建任何对象
	 *   │
	 *   └── 第3步：refresh()（重头戏！12 步流程）
	 *         ├── 步骤5：解析 @ComponentScan → 扫描并注册更多 BeanDefinition
	 *         ├── 步骤6：注册所有 BeanPostProcessor
	 *         └── 步骤11：实例化所有单例 Bean（创建对象 + 注入依赖 + 初始化）
	 * </pre>
	 */
	public AnnotationConfigApplicationContext(Class<?>... componentClasses) {
		// 第1步：准备工具（创建 reader + scanner，注册核心后处理器）
		this();
		// 第2步：登记（把配置类的 BeanDefinition 存入容器，此时还没有创建对象）
		register(componentClasses);
		// 第3步：启动容器（12 步流程：扫描 → 注册 BPP → 实例化所有 Bean）
		refresh();
	}

	/**
	 * Create a new AnnotationConfigApplicationContext, scanning for components
	 * in the given packages, registering bean definitions for those components,
	 * and automatically refreshing the context.
	 * @param basePackages the packages to scan for component classes
	 *
	 * <p><b>【中文注释】</b>
	 * 传入一个或多个基础包名，自动扫描包下的组件（如 {@code @Component}、
	 * {@code @Service}、{@code @Repository} 等注解的类），
	 * 注册 BeanDefinition 并刷新容器。
	 *
	 * <p><b>【学习入口】流程与按类注册类似，只是第2步换成了扫描：</b>
	 * <pre>
	 * new AnnotationConfigApplicationContext("com.demo")
	 *   ├── this()          —— 准备工具（同上）
	 *   ├── scan("com.demo") —— 扫描包下所有 @Component 类，注册为 BeanDefinition
	 *   └── refresh()        —— 启动容器（同上）
	 * </pre>
	 */
	public AnnotationConfigApplicationContext(String... basePackages) {
		// 第1步：准备工具
		this();
		// 第2步：扫描指定包，找到所有 @Component 注解的类并注册
		scan(basePackages);
		// 第3步：启动容器
		refresh();
	}


	/**
	 * Propagate the given custom {@code Environment} to the underlying
	 * {@link AnnotatedBeanDefinitionReader} and {@link ClassPathBeanDefinitionScanner}.
	 *
	 * <p><b>【中文注释】</b>
	 * 将自定义的 {@link ConfigurableEnvironment} 传播到底层的 reader 和 scanner，
	 * 确保整个容器使用统一的环境配置（如 PropertySource、Profile 等）。
	 */
	@Override
	public void setEnvironment(ConfigurableEnvironment environment) {
		super.setEnvironment(environment);
		this.reader.setEnvironment(environment);
		this.scanner.setEnvironment(environment);
	}

	/**
	 * Provide a custom {@link BeanNameGenerator} for use with {@link AnnotatedBeanDefinitionReader}
	 * and/or {@link ClassPathBeanDefinitionScanner}.
	 * <p>Default is {@code AnnotationBeanNameGenerator}.
	 * <p>When processing {@link Configuration @Configuration} classes, a
	 * {@link ConfigurationBeanNameGenerator} (such as
	 * {@link FullyQualifiedConfigurationBeanNameGenerator}) also determines the
	 * default names for {@link Bean @Bean} methods without an explicit {@code name}
	 * attribute.
	 * <p>Any call to this method must occur prior to calls to {@link #register(Class...)}
	 * and/or {@link #scan(String...)}.
	 * @see AnnotatedBeanDefinitionReader#setBeanNameGenerator
	 * @see ClassPathBeanDefinitionScanner#setBeanNameGenerator
	 * @see AnnotationBeanNameGenerator
	 * @see FullyQualifiedAnnotationBeanNameGenerator
	 * @see FullyQualifiedConfigurationBeanNameGenerator
	 *
	 * <p><b>【中文注释】</b>
	 * 设置自定义的 {@link BeanNameGenerator}，用于 Bean 名称生成。
	 * 默认使用 {@link AnnotationBeanNameGenerator}。该方法会同时设置到
	 * 内部的 reader 和 scanner 上，并注册到 BeanFactory 的单例池中以便共享。
	 * <p>必须在调用 {@link #register} 或 {@link #scan} 之前调用。
	 */
	public void setBeanNameGenerator(BeanNameGenerator beanNameGenerator) {
		this.reader.setBeanNameGenerator(beanNameGenerator);
		this.scanner.setBeanNameGenerator(beanNameGenerator);
		getBeanFactory().registerSingleton(
				AnnotationConfigUtils.CONFIGURATION_BEAN_NAME_GENERATOR, beanNameGenerator);
	}

	/**
	 * Set the {@link ScopeMetadataResolver} to use for registered component classes.
	 * <p>The default is an {@link AnnotationScopeMetadataResolver}.
	 * <p>Any call to this method must occur prior to calls to {@link #register(Class...)}
	 * and/or {@link #scan(String...)}.
	 *
	 * <p><b>【中文注释】</b>
	 * 设置自定义的 {@link ScopeMetadataResolver}，用于解析组件的作用域元数据
	 * （如 {@code @Scope} 注解）。默认使用 {@link AnnotationScopeMetadataResolver}。
	 * 必须在调用 {@link #register} 或 {@link #scan} 之前调用。
	 */
	public void setScopeMetadataResolver(ScopeMetadataResolver scopeMetadataResolver) {
		this.reader.setScopeMetadataResolver(scopeMetadataResolver);
		this.scanner.setScopeMetadataResolver(scopeMetadataResolver);
	}


	//---------------------------------------------------------------------
	// Implementation of AnnotationConfigRegistry
	//---------------------------------------------------------------------

	/**
	 * Register one or more component classes to be processed.
	 * <p>Note that {@link #refresh()} must be called in order for the context
	 * to fully process the new classes.
	 * @param componentClasses one or more component classes &mdash; for example,
	 * {@link Configuration @Configuration} classes
	 * @see #scan(String...)
	 * @see #refresh()
	 *
	 * <p><b>【中文注释】</b>
	 * 注册一个或多个组件类（如 {@code @Configuration} 类）。
	 * 内部委托给 {@link AnnotatedBeanDefinitionReader#register(Class...)}，
	 * 将每个组件类解析为 {@code BeanDefinition} 并注册到 BeanFactory 中。
	 * <p>注意：注册后需要调用 {@link #refresh()} 才能使上下文完全处理这些类。
	 */
	@Override
	public void register(Class<?>... componentClasses) {
		Assert.notEmpty(componentClasses, "At least one component class must be specified");
		StartupStep registerComponentClass = getApplicationStartup().start("spring.context.component-classes.register")
				.tag("classes", () -> Arrays.toString(componentClasses));
		this.reader.register(componentClasses);
		registerComponentClass.end();
	}

	/**
	 * Perform a scan within the specified base packages.
	 * <p>Note that {@link #refresh()} must be called in order for the context
	 * to fully process the new classes.
	 * @param basePackages the packages to scan for component classes
	 * @see #register(Class...)
	 * @see #refresh()
	 *
	 * <p><b>【中文注释】</b>
	 * 对指定的基础包进行组件扫描，自动发现带有 {@code @Component} 及其派生注解
	 * （{@code @Service}、{@code @Repository}、{@code @Controller} 等）的类，
	 * 并将它们注册为 BeanDefinition。
	 * 内部委托给 {@link ClassPathBeanDefinitionScanner#scan(String...)}。
	 * <p>注意：扫描后需要调用 {@link #refresh()} 才能使上下文完全处理这些类。
	 */
	@Override
	public void scan(String... basePackages) {
		Assert.notEmpty(basePackages, "At least one base package must be specified");
		StartupStep scanPackages = getApplicationStartup().start("spring.context.base-packages.scan")
				.tag("packages", () -> Arrays.toString(basePackages));
		this.scanner.scan(basePackages);
		scanPackages.end();
	}


	//---------------------------------------------------------------------
	// Adapt superclass registerBean calls to AnnotatedBeanDefinitionReader
	//---------------------------------------------------------------------

	/**
	 * <p><b>【中文注释】</b>
	 * 将父类 {@link GenericApplicationContext#registerBean} 的调用适配到底层的
	 * {@link AnnotatedBeanDefinitionReader}，以利用注解驱动的 Bean 注册能力。
	 *
	 * @param beanName Bean 的名称（可为 null，由系统自动生成）
	 * @param beanClass Bean 的类型
	 * @param supplier 用于创建 Bean 实例的回调（可为 null）
	 * @param customizers BeanDefinition 自定义回调
	 */
	@Override
	public <T> void registerBean(@Nullable String beanName, Class<T> beanClass,
			@Nullable Supplier<T> supplier, BeanDefinitionCustomizer... customizers) {

		this.reader.registerBean(beanClass, beanName, supplier, customizers);
	}

}
