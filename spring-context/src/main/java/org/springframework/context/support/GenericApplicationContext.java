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

package org.springframework.context.support;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.support.ClassHintUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.BeanDefinitionStoreException;
import org.springframework.beans.factory.BeanRegistrar;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanDefinitionCustomizer;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.config.SmartInstantiationAwareBeanPostProcessor;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.BeanRegistryAdapter;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.support.MergedBeanDefinitionPostProcessor;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.context.ApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.core.PriorityOrdered;
import org.springframework.core.io.ProtocolResolver;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.core.metrics.ApplicationStartup;
import org.springframework.util.Assert;

/**
 * Generic ApplicationContext implementation that holds a single internal
 * {@link org.springframework.beans.factory.support.DefaultListableBeanFactory}
 * instance and does not assume a specific bean definition format. Implements
 * the {@link org.springframework.beans.factory.support.BeanDefinitionRegistry}
 * interface in order to allow for applying any bean definition readers to it.
 *
 * <p>Typical usage is to register a variety of bean definitions via the
 * {@link org.springframework.beans.factory.support.BeanDefinitionRegistry}
 * interface and then call {@link #refresh()} to initialize those beans
 * with application context semantics (handling
 * {@link org.springframework.context.ApplicationContextAware}, auto-detecting
 * {@link org.springframework.beans.factory.config.BeanFactoryPostProcessor BeanFactoryPostProcessors},
 * etc).
 *
 * <p>In contrast to other ApplicationContext implementations that create a new
 * internal BeanFactory instance for each refresh, the internal BeanFactory of
 * this context is available right from the start, to be able to register bean
 * definitions on it. {@link #refresh()} may only be called once.
 *
 * <p>This ApplicationContext implementation is suitable for Ahead of Time
 * processing, using {@link #refreshForAotProcessing} as an alternative to the
 * regular {@link #refresh()}.
 *
 * <p>Usage example:
 *
 * <pre class="code">
 * GenericApplicationContext ctx = new GenericApplicationContext();
 * XmlBeanDefinitionReader xmlReader = new XmlBeanDefinitionReader(ctx);
 * xmlReader.loadBeanDefinitions(new ClassPathResource("applicationContext.xml"));
 * ctx.refresh();
 *
 * MyBean myBean = (MyBean) ctx.getBean("myBean");
 * ...</pre>
 *
 * For the typical case of XML bean definitions, you may also use
 * {@link ClassPathXmlApplicationContext} or {@link FileSystemXmlApplicationContext},
 * which are easier to set up - but less flexible, since you can just use standard
 * resource locations for XML bean definitions, rather than mixing arbitrary bean
 * definition formats. For a custom application context implementation supposed to
 * read a specific bean definition format in a refreshable manner, consider
 * deriving from the {@link AbstractRefreshableApplicationContext} base class.
 *
 * <p><b>通用应用上下文</b>，是 {@link AbstractApplicationContext} 的直接子类，
 * 内部持有一个 {@link DefaultListableBeanFactory} 实例，不假设任何特定的 Bean 定义格式。
 * 同时实现了 {@link BeanDefinitionRegistry} 接口，允许直接通过该上下文注册 Bean 定义。
 *
 * <p>与 {@link AbstractRefreshableApplicationContext} 每次刷新都创建新的 BeanFactory 不同，
 * 本类在构造时就创建好 BeanFactory，且只允许调用一次 {@link #refresh()}。
 * 这是 {@link org.springframework.context.annotation.AnnotationConfigApplicationContext}
 * 的父类，后者在此基础上增加了注解配置支持（如 {@code @Configuration}、{@code @ComponentScan}）。
 *
 * @author Juergen Hoeller
 * @author Chris Beams
 * @author Stephane Nicoll
 * @author Sam Brannen
 * @since 1.1.2
 * @see #registerBeanDefinition
 * @see #refresh()
 * @see org.springframework.beans.factory.xml.XmlBeanDefinitionReader
 */
public class GenericApplicationContext extends AbstractApplicationContext implements BeanDefinitionRegistry {

	/**
	 * 延迟注册后处理器的 Bean 名称，用于在 BeanDefinitionRegistryPostProcessor 阶段末尾处理 BeanRegistrar。
	 */
	private static final String DEFERRED_REGISTRY_POST_PROCESSOR_BEAN_NAME =
			GenericApplicationContext.class.getName() + ".deferredRegistryPostProcessor";


	/**
	 * 内部持有的 BeanFactory 实例，所有 Bean 定义的注册和管理都委托给它。
	 * 在构造时就创建，整个生命周期中不会被替换。
	 */
	private final DefaultListableBeanFactory beanFactory;

	/**
	 * 自定义的资源加载器，如果设置则用于解析资源路径。
	 */
	private @Nullable ResourceLoader resourceLoader;

	/**
	 * 标识是否设置了自定义的 ClassLoader。
	 */
	private boolean customClassLoader = false;

	/**
	 * 标识 refresh() 是否已经被调用过，保证只能刷新一次。
	 */
	private final AtomicBoolean refreshed = new AtomicBoolean();


	/**
	 * Create a new GenericApplicationContext.
	 * 创建一个新的通用应用上下文，内部会创建一个新的 DefaultListableBeanFactory。
	 * @see #registerBeanDefinition
	 * @see #refresh
	 */
	public GenericApplicationContext() {
		this.beanFactory = new DefaultListableBeanFactory();
	}

	/**
	 * Create a new GenericApplicationContext with the given DefaultListableBeanFactory.
	 * 使用给定的 DefaultListableBeanFactory 创建一个新的通用应用上下文。
	 * @param beanFactory the DefaultListableBeanFactory instance to use for this context
	 * @see #registerBeanDefinition
	 * @see #refresh
	 */
	public GenericApplicationContext(DefaultListableBeanFactory beanFactory) {
		Assert.notNull(beanFactory, "BeanFactory must not be null");
		this.beanFactory = beanFactory;
	}

	/**
	 * Create a new GenericApplicationContext with the given parent.
	 * @param parent the parent application context
	 * @see #registerBeanDefinition
	 * @see #refresh
	 */
	public GenericApplicationContext(@Nullable ApplicationContext parent) {
		this();
		setParent(parent);
	}

	/**
	 * Create a new GenericApplicationContext with the given DefaultListableBeanFactory.
	 * @param beanFactory the DefaultListableBeanFactory instance to use for this context
	 * @param parent the parent application context
	 * @see #registerBeanDefinition
	 * @see #refresh
	 */
	public GenericApplicationContext(DefaultListableBeanFactory beanFactory, ApplicationContext parent) {
		this(beanFactory);
		setParent(parent);
	}


	/**
	 * Set the parent of this application context, also setting
	 * the parent of the internal BeanFactory accordingly.
	 *
	 * <p>设置父应用上下文，同时将内部 BeanFactory 的父 BeanFactory 也设置为对应的值。
	 * @see org.springframework.beans.factory.config.ConfigurableBeanFactory#setParentBeanFactory
	 */
	@Override
	public void setParent(@Nullable ApplicationContext parent) {
		super.setParent(parent);
		this.beanFactory.setParentBeanFactory(getInternalParentBeanFactory());
	}

	@Override
	public void setApplicationStartup(ApplicationStartup applicationStartup) {
		super.setApplicationStartup(applicationStartup);
		this.beanFactory.setApplicationStartup(applicationStartup);
	}

	/**
	 * Set whether it should be allowed to override bean definitions by registering
	 * a different definition with the same name, automatically replacing the former.
	 * If not, an exception will be thrown. Default is "true".
	 * @since 3.0
	 * @see org.springframework.beans.factory.support.DefaultListableBeanFactory#setAllowBeanDefinitionOverriding
	 */
	public void setAllowBeanDefinitionOverriding(boolean allowBeanDefinitionOverriding) {
		this.beanFactory.setAllowBeanDefinitionOverriding(allowBeanDefinitionOverriding);
	}

	/**
	 * Set whether to allow circular references between beans - and automatically
	 * try to resolve them.
	 * <p>Default is "true". Turn this off to throw an exception when encountering
	 * a circular reference, disallowing them completely.
	 * @since 3.0
	 * @see org.springframework.beans.factory.support.DefaultListableBeanFactory#setAllowCircularReferences
	 */
	public void setAllowCircularReferences(boolean allowCircularReferences) {
		this.beanFactory.setAllowCircularReferences(allowCircularReferences);
	}

	/**
	 * Set a ResourceLoader to use for this context. If set, the context will
	 * delegate all {@code getResource} calls to the given ResourceLoader.
	 * If not set, default resource loading will apply.
	 * <p>The main reason to specify a custom ResourceLoader is to resolve
	 * resource paths (without URL prefix) in a specific fashion.
	 * The default behavior is to resolve such paths as class path locations.
	 * To resolve resource paths as file system locations, specify a
	 * FileSystemResourceLoader here.
	 * <p>You can also pass in a full ResourcePatternResolver, which will
	 * be autodetected by the context and used for {@code getResources}
	 * calls as well. Else, default resource pattern matching will apply.
	 * @see #getResource
	 * @see org.springframework.core.io.DefaultResourceLoader
	 * @see org.springframework.core.io.FileSystemResourceLoader
	 * @see org.springframework.core.io.support.ResourcePatternResolver
	 * @see #getResources
	 */
	public void setResourceLoader(ResourceLoader resourceLoader) {
		this.resourceLoader = resourceLoader;
	}


	//---------------------------------------------------------------------
	// ResourceLoader / ResourcePatternResolver override if necessary
	// （ResourceLoader / ResourcePatternResolver 的按需覆写）
	//---------------------------------------------------------------------

	/**
	 * This implementation delegates to this context's {@code ResourceLoader} if set,
	 * falling back to the default superclass behavior otherwise.
	 * <p>As of Spring Framework 5.3.22, this method also honors registered
	 * {@linkplain #getProtocolResolvers() protocol resolvers} when a custom
	 * {@code ResourceLoader} has been set.
	 *
	 * <p>获取资源。如果设置了自定义的 {@link ResourceLoader}，则委托给它处理；
	 * 同时会优先检查已注册的协议解析器（{@link ProtocolResolver}）。
	 * @see #setResourceLoader(ResourceLoader)
	 * @see #addProtocolResolver(ProtocolResolver)
	 */
	@Override
	public Resource getResource(String location) {
		if (this.resourceLoader != null) {
			for (ProtocolResolver protocolResolver : getProtocolResolvers()) {
				Resource resource = protocolResolver.resolve(location, this);
				if (resource != null) {
					return resource;
				}
			}
			return this.resourceLoader.getResource(location);
		}
		return super.getResource(location);
	}

	/**
	 * This implementation delegates to this context's ResourceLoader if it
	 * implements the ResourcePatternResolver interface, falling back to the
	 * default superclass behavior otherwise.
	 * @see #setResourceLoader
	 */
	@Override
	public Resource[] getResources(String locationPattern) throws IOException {
		if (this.resourceLoader instanceof ResourcePatternResolver resourcePatternResolver) {
			return resourcePatternResolver.getResources(locationPattern);
		}
		return super.getResources(locationPattern);
	}

	@Override
	public void setClassLoader(@Nullable ClassLoader classLoader) {
		super.setClassLoader(classLoader);
		this.customClassLoader = true;
	}

	@Override
	public @Nullable ClassLoader getClassLoader() {
		if (this.resourceLoader != null && !this.customClassLoader) {
			return this.resourceLoader.getClassLoader();
		}
		return super.getClassLoader();
	}


	//---------------------------------------------------------------------
	// Implementations of AbstractApplicationContext's template methods
	// （AbstractApplicationContext 模板方法的实现）
	//---------------------------------------------------------------------

	/**
	 * Do nothing: We hold a single internal BeanFactory and rely on callers
	 * to register beans through our public methods (or the BeanFactory's).
	 *
	 * <p>刷新内部的 BeanFactory。本类作为 {@link AbstractRefreshableApplicationContext} 的替代方案，
	 * 不会在每次刷新时创建新的 BeanFactory 实例，而是直接使用构造时已经创建好的
	 * {@link DefaultListableBeanFactory}。本方法只能被调用一次，重复调用将抛出
	 * {@link IllegalStateException}。刷新时会为 BeanFactory 设置序列化 ID。
	 * @see #registerBeanDefinition
	 */
	@Override
	protected final void refreshBeanFactory() throws IllegalStateException {
		if (!this.refreshed.compareAndSet(false, true)) {
			throw new IllegalStateException(
					"GenericApplicationContext does not support multiple refresh attempts: just call 'refresh' once");
		}
		this.beanFactory.setSerializationId(getId());
	}

	/**
	 * 取消刷新操作，清除 BeanFactory 的序列化 ID 并调用父类的取消逻辑。
	 */
	@Override
	protected void cancelRefresh(Throwable ex) {
		this.beanFactory.setSerializationId(null);
		super.cancelRefresh(ex);
	}

	/**
	 * Not much to do: We hold a single internal BeanFactory that will never
	 * get released.
	 *
	 * <p>关闭内部的 BeanFactory。由于本类始终持有同一个 BeanFactory 实例（不会像
	 * {@link AbstractRefreshableApplicationContext} 那样在关闭时释放 BeanFactory），
	 * 所以此处只需清除 BeanFactory 的序列化 ID 即可。
	 */
	@Override
	protected final void closeBeanFactory() {
		this.beanFactory.setSerializationId(null);
	}

	/**
	 * Return the single internal BeanFactory held by this context
	 * (as ConfigurableListableBeanFactory).
	 *
	 * <p>返回上下文内部持有的唯一 BeanFactory 实例，以 {@link ConfigurableListableBeanFactory}
	 * 类型返回。这是 {@link AbstractApplicationContext} 定义的模板方法的具体实现，
	 * 供上下文的 {@code getBean()} 等方法内部使用。
	 */
	@Override
	public final ConfigurableListableBeanFactory getBeanFactory() {
		return this.beanFactory;
	}

	/**
	 * Return the underlying bean factory of this context,
	 * available for registering bean definitions.
	 * <p><b>NOTE:</b> You need to call {@link #refresh()} to initialize the
	 * bean factory and its contained beans with application context semantics
	 * (autodetecting BeanFactoryPostProcessors, etc).
	 *
	 * <p>返回内部持有的 {@link DefaultListableBeanFactory} 实例，用于注册 Bean 定义。
	 * 与 {@link #getBeanFactory()} 不同，此方法以具体的 {@code DefaultListableBeanFactory}
	 * 类型返回，可以使用更多底层功能，如直接注册单例、获取 Bean 定义数量等。
	 * <p><b>注意：</b>需要调用 {@link #refresh()} 才能初始化 BeanFactory 及其包含的 Bean。
	 * @return the internal bean factory (as DefaultListableBeanFactory)
	 */
	public final DefaultListableBeanFactory getDefaultListableBeanFactory() {
		return this.beanFactory;
	}

	/**
	 * 返回可自动装配的 BeanFactory，调用前会检查上下文是否处于活跃状态。
	 */
	@Override
	public AutowireCapableBeanFactory getAutowireCapableBeanFactory() throws IllegalStateException {
		assertBeanFactoryActive();
		return this.beanFactory;
	}


	//---------------------------------------------------------------------
	// Implementation of BeanDefinitionRegistry
	// （BeanDefinitionRegistry 接口的实现——将所有注册操作委托给内部 BeanFactory）
	//---------------------------------------------------------------------

	/**
	 * 注册 Bean 定义到内部的 BeanFactory。实现 {@link BeanDefinitionRegistry} 接口。
	 * 该方法直接委托给内部的 {@link DefaultListableBeanFactory}。
	 */
	@Override
	public void registerBeanDefinition(String beanName, BeanDefinition beanDefinition)
			throws BeanDefinitionStoreException {

		this.beanFactory.registerBeanDefinition(beanName, beanDefinition);
	}

	/**
	 * 移除指定名称的 Bean 定义。实现 {@link BeanDefinitionRegistry} 接口。
	 */
	@Override
	public void removeBeanDefinition(String beanName) throws NoSuchBeanDefinitionException {
		this.beanFactory.removeBeanDefinition(beanName);
	}

	/**
	 * 获取指定名称的 Bean 定义。实现 {@link BeanDefinitionRegistry} 接口。
	 */
	@Override
	public BeanDefinition getBeanDefinition(String beanName) throws NoSuchBeanDefinitionException {
		return this.beanFactory.getBeanDefinition(beanName);
	}

	/**
	 * 判断指定 Bean 定义是否允许被覆盖。
	 */
	@Override
	public boolean isBeanDefinitionOverridable(String beanName) {
		return this.beanFactory.isBeanDefinitionOverridable(beanName);
	}

	/**
	 * 判断指定 Bean 名称是否正在被使用。
	 */
	@Override
	public boolean isBeanNameInUse(String beanName) {
		return this.beanFactory.isBeanNameInUse(beanName);
	}

	/**
	 * 注册 Bean 名称的别名。
	 */
	@Override
	public void registerAlias(String beanName, String alias) {
		this.beanFactory.registerAlias(beanName, alias);
	}

	/**
	 * 移除 Bean 名称的别名。
	 */
	@Override
	public void removeAlias(String alias) {
		this.beanFactory.removeAlias(alias);
	}

	/**
	 * 判断给定名称是否是一个别名。
	 */
	@Override
	public boolean isAlias(String beanName) {
		return this.beanFactory.isAlias(beanName);
	}


	//---------------------------------------------------------------------
	// AOT processing （AOT 提前编译处理）
	//---------------------------------------------------------------------

	/**
	 * Load or refresh the persistent representation of the configuration up to
	 * a point where the underlying bean factory is ready to create bean
	 * instances.
	 * <p>This variant of {@link #refresh()} is used by Ahead of Time (AOT)
	 * processing that optimizes the application context, typically at build time.
	 * <p>In this mode, only {@link BeanDefinitionRegistryPostProcessor} and
	 * {@link MergedBeanDefinitionPostProcessor} are invoked.
	 *
	 * <p>为 AOT（Ahead of Time，提前编译）处理刷新 BeanFactory。与常规的 {@link #refresh()} 不同，
	 * 本方法只执行到 Bean 定义加载和后处理阶段，不会实例化普通的单例 Bean。
	 * 仅调用 {@link BeanDefinitionRegistryPostProcessor} 和 {@link MergedBeanDefinitionPostProcessor}。
	 * @param runtimeHints the runtime hints
	 * @throws BeansException if the bean factory could not be initialized
	 * @throws IllegalStateException if already initialized and multiple refresh
	 * attempts are not supported
	 * @since 6.0
	 */
	public void refreshForAotProcessing(RuntimeHints runtimeHints) {
		if (logger.isDebugEnabled()) {
			logger.debug("Preparing bean factory for AOT processing");
		}
		prepareRefresh();
		obtainFreshBeanFactory();
		prepareBeanFactory(this.beanFactory);
		postProcessBeanFactory(this.beanFactory);
		invokeBeanFactoryPostProcessors(this.beanFactory);
		this.beanFactory.freezeConfiguration();
		PostProcessorRegistrationDelegate.invokeMergedBeanDefinitionPostProcessors(this.beanFactory);
		preDetermineBeanTypes(runtimeHints);
	}

	/**
	 * Pre-determine bean types in order to trigger early proxy class creation.
	 *
	 * <p>预先确定 Bean 的类型，以触发早期的代理类创建（用于 AOT 处理）。
	 * 分三轮处理：第一轮处理已注册的单例实例，第二轮处理非懒加载的单例 Bean，
	 * 第三轮处理懒加载的单例 Bean 和其他作用域的 Bean。
	 * @see org.springframework.beans.factory.BeanFactory#getType
	 * @see SmartInstantiationAwareBeanPostProcessor#determineBeanType
	 */
	private void preDetermineBeanTypes(RuntimeHints runtimeHints) {
		List<String> singletons = new ArrayList<>();
		List<String> lazyBeans = new ArrayList<>();

		// First round: pre-registered singleton instances, if any.
		for (String beanName : this.beanFactory.getSingletonNames()) {
			Class<?> beanType = this.beanFactory.getType(beanName);
			if (beanType != null) {
				ClassHintUtils.registerProxyIfNecessary(beanType, runtimeHints);
			}
			singletons.add(beanName);
		}

		List<SmartInstantiationAwareBeanPostProcessor> bpps =
				PostProcessorRegistrationDelegate.loadBeanPostProcessors(
						this.beanFactory, SmartInstantiationAwareBeanPostProcessor.class);

		// Second round: non-lazy singleton beans in definition order,
		// matching preInstantiateSingletons.
		for (String beanName : this.beanFactory.getBeanDefinitionNames()) {
			if (!singletons.contains(beanName)) {
				BeanDefinition bd = getBeanDefinition(beanName);
				if (bd.isSingleton() && !bd.isLazyInit()) {
					preDetermineBeanType(beanName, bpps, runtimeHints);
				}
				else {
					lazyBeans.add(beanName);
				}
			}
		}

		// Third round: lazy singleton beans and scoped beans.
		for (String beanName : lazyBeans) {
			preDetermineBeanType(beanName, bpps, runtimeHints);
		}
	}

	/**
	 * 预先确定单个 Bean 的类型，如果有代理则注册代理类到运行时提示中。
	 * 会依次调用 {@link SmartInstantiationAwareBeanPostProcessor} 来确定最终类型。
	 */
	private void preDetermineBeanType(String beanName, List<SmartInstantiationAwareBeanPostProcessor> bpps,
			RuntimeHints runtimeHints) {

		Class<?> beanType = this.beanFactory.getType(beanName);
		if (beanType != null) {
			ClassHintUtils.registerProxyIfNecessary(beanType, runtimeHints);
			for (SmartInstantiationAwareBeanPostProcessor bpp : bpps) {
				Class<?> newBeanType = bpp.determineBeanType(beanType, beanName);
				if (newBeanType != beanType) {
					ClassHintUtils.registerProxyIfNecessary(newBeanType, runtimeHints);
					beanType = newBeanType;
				}
			}
		}
	}


	//---------------------------------------------------------------------
	// Convenient methods for registering individual beans （便捷的 Bean 注册方法）
	//---------------------------------------------------------------------

	/**
	 * Register a bean from the given bean class, optionally providing explicit
	 * constructor arguments for consideration in the autowiring process.
	 *
	 * <p>注册一个 Bean，使用指定的类和可选的构造函数参数。
	 * @param beanClass the class of the bean
	 * @param constructorArgs custom argument values to be fed into Spring's
	 * constructor resolution algorithm, resolving either all arguments or just
	 * specific ones, with the rest to be resolved through regular autowiring
	 * (may be {@code null} or empty)
	 * @since 5.2 (since 5.0 on the AnnotationConfigApplicationContext subclass)
	 */
	public <T> void registerBean(Class<T> beanClass, @Nullable Object... constructorArgs) {
		registerBean(null, beanClass, constructorArgs);
	}

	/**
	 * Register a bean from the given bean class, optionally providing explicit
	 * constructor arguments for consideration in the autowiring process.
	 * @param beanName the name of the bean (may be {@code null})
	 * @param beanClass the class of the bean
	 * @param constructorArgs custom argument values to be fed into Spring's
	 * constructor resolution algorithm, resolving either all arguments or just
	 * specific ones, with the rest to be resolved through regular autowiring
	 * (may be {@code null} or empty)
	 * @since 5.2 (since 5.0 on the AnnotationConfigApplicationContext subclass)
	 */
	public <T> void registerBean(@Nullable String beanName, Class<T> beanClass, @Nullable Object... constructorArgs) {
		registerBean(beanName, beanClass, (Supplier<T>) null,
				bd -> {
					for (Object arg : constructorArgs) {
						bd.getConstructorArgumentValues().addGenericArgumentValue(arg);
					}
				});
	}

	/**
	 * Register a bean from the given bean class, optionally customizing its
	 * bean definition metadata (typically declared as a lambda expression).
	 * @param beanClass the class of the bean (resolving a public constructor
	 * to be autowired, possibly simply the default constructor)
	 * @param customizers one or more callbacks for customizing the factory's
	 * {@link BeanDefinition}, for example, setting a lazy-init or primary flag
	 * @since 5.0
	 * @see #registerBean(String, Class, Supplier, BeanDefinitionCustomizer...)
	 */
	public final <T> void registerBean(Class<T> beanClass, BeanDefinitionCustomizer... customizers) {
		registerBean(null, beanClass, null, customizers);
	}

	/**
	 * Register a bean from the given bean class, optionally customizing its
	 * bean definition metadata (typically declared as a lambda expression).
	 * @param beanName the name of the bean (may be {@code null})
	 * @param beanClass the class of the bean (resolving a public constructor
	 * to be autowired, possibly simply the default constructor)
	 * @param customizers one or more callbacks for customizing the factory's
	 * {@link BeanDefinition}, for example, setting a lazy-init or primary flag
	 * @since 5.0
	 * @see #registerBean(String, Class, Supplier, BeanDefinitionCustomizer...)
	 */
	public final <T> void registerBean(
			@Nullable String beanName, Class<T> beanClass, BeanDefinitionCustomizer... customizers) {

		registerBean(beanName, beanClass, null, customizers);
	}

	/**
	 * Register a bean from the given bean class, using the given supplier for
	 * obtaining a new instance (typically declared as a lambda expression or
	 * method reference), optionally customizing its bean definition metadata
	 * (again typically declared as a lambda expression).
	 * @param beanClass the class of the bean
	 * @param supplier a callback for creating an instance of the bean
	 * @param customizers one or more callbacks for customizing the factory's
	 * {@link BeanDefinition}, for example, setting a lazy-init or primary flag
	 * @since 5.0
	 * @see #registerBean(String, Class, Supplier, BeanDefinitionCustomizer...)
	 */
	public final <T> void registerBean(
			Class<T> beanClass, Supplier<T> supplier, BeanDefinitionCustomizer... customizers) {

		registerBean(null, beanClass, supplier, customizers);
	}

	/**
	 * Register a bean from the given bean class, using the given supplier for
	 * obtaining a new instance (typically declared as a lambda expression or
	 * method reference), optionally customizing its bean definition metadata
	 * (again typically declared as a lambda expression).
	 * <p>This method can be overridden to adapt the registration mechanism for
	 * all {@code registerBean} methods (since they all delegate to this one).
	 *
	 * <p>注册一个 Bean，使用指定的 Supplier 创建实例。所有其他 {@code registerBean} 方法
	 * 最终都会委托给此方法，因此可以重写此方法来自定义注册机制。
	 * 内部会创建 {@link ClassDerivedBeanDefinition} 并注册到 BeanFactory。
	 * @param beanName the name of the bean (may be {@code null})
	 * @param beanClass the class of the bean
	 * @param supplier a callback for creating an instance of the bean (in case
	 * of {@code null}, resolving a public constructor to be autowired instead)
	 * @param customizers one or more callbacks for customizing the factory's
	 * {@link BeanDefinition}, for example, setting a lazy-init or primary flag
	 * @since 5.0
	 */
	public <T> void registerBean(@Nullable String beanName, Class<T> beanClass,
			@Nullable Supplier<T> supplier, BeanDefinitionCustomizer... customizers) {

		ClassDerivedBeanDefinition beanDefinition = new ClassDerivedBeanDefinition(beanClass);
		if (supplier != null) {
			beanDefinition.setInstanceSupplier(supplier);
		}
		for (BeanDefinitionCustomizer customizer : customizers) {
			customizer.customize(beanDefinition);
		}

		String nameToUse = (beanName != null ? beanName : beanClass.getName());
		registerBeanDefinition(nameToUse, beanDefinition);
	}

	/**
	 * Invoke the given registrars for registering their beans with this
	 * application context.
	 * <p>This can be used to apply encapsulated pieces of programmatic
	 * bean registration to this application context without relying on
	 * individual calls to its context-level {@code registerBean} methods.
	 *
	 * <p>调用给定的 {@link BeanRegistrar} 来向应用上下文注册 Bean。
	 * 这允许将封装好的编程式 Bean 注册逻辑应用到上下文中，而无需逐个调用
	 * {@code registerBean} 方法。内部通过 {@link DeferredRegistryPostProcessor}
	 * 在 {@link BeanDefinitionRegistryPostProcessor} 阶段的末尾执行注册。
	 * @param registrars one or more {@link BeanRegistrar} instances
	 * @since 7.0
	 */
	public void register(BeanRegistrar... registrars) {
		for (BeanRegistrar registrar : registrars) {
			DeferredRegistryPostProcessor pp = (DeferredRegistryPostProcessor)
					this.beanFactory.getSingleton(DEFERRED_REGISTRY_POST_PROCESSOR_BEAN_NAME);
			if (pp == null) {
				pp = new DeferredRegistryPostProcessor();
				this.beanFactory.registerSingleton(DEFERRED_REGISTRY_POST_PROCESSOR_BEAN_NAME, pp);
			}
			pp.addRegistrar(registrar);
		}
	}


	/**
	 * {@link RootBeanDefinition} subclass for {@code #registerBean} based
	 * registrations with flexible autowiring for public constructors.
	 *
	 * <p>{@link RootBeanDefinition} 的子类，用于 {@code #registerBean} 注册的 Bean。
	 * 支持灵活的构造函数自动装配：优先使用主构造函数，其次使用公共构造函数。
	 */
	@SuppressWarnings("serial")
	private static class ClassDerivedBeanDefinition extends RootBeanDefinition {

		public ClassDerivedBeanDefinition(Class<?> beanClass) {
			super(beanClass);
		}

		public ClassDerivedBeanDefinition(ClassDerivedBeanDefinition original) {
			super(original);
		}

		@Override
		public Constructor<?> @Nullable [] getPreferredConstructors() {
			Constructor<?>[] fromAttribute = super.getPreferredConstructors();
			if (fromAttribute != null) {
				return fromAttribute;
			}
			Class<?> clazz = getBeanClass();
			Constructor<?> primaryCtor = BeanUtils.findPrimaryConstructor(clazz);
			if (primaryCtor != null) {
				return new Constructor<?>[] {primaryCtor};
			}
			Constructor<?>[] publicCtors = clazz.getConstructors();
			if (publicCtors.length > 0) {
				return publicCtors;
			}
			return null;
		}

		@Override
		public RootBeanDefinition cloneBeanDefinition() {
			return new ClassDerivedBeanDefinition(this);
		}
	}


	/**
	 * Internal post-processor for invoking DeferredBeanRegistrars at the end
	 * of the BeanDefinitionRegistryPostProcessor PriorityOrdered phase,
	 * right before a potential ConfigurationClassPostProcessor.
	 *
	 * <p>内部后处理器，用于在 {@link BeanDefinitionRegistryPostProcessor} 的
	 * {@link PriorityOrdered} 阶段末尾（紧接在可能的 {@code ConfigurationClassPostProcessor} 之前）
	 * 执行延迟的 {@link BeanRegistrar} 注册。
	 */
	private class DeferredRegistryPostProcessor implements BeanDefinitionRegistryPostProcessor, PriorityOrdered {

		private final List<BeanRegistrar> registrars = new ArrayList<>();

		public void addRegistrar(BeanRegistrar registrar) {
			this.registrars.add(registrar);
		}

		@Override
		public int getOrder() {
			return Ordered.LOWEST_PRECEDENCE - 1;  // within PriorityOrdered, 1 before ConfigurationClassPostProcessor
		}

		@Override
		public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) throws BeansException {
			for (BeanRegistrar registrar : this.registrars) {
				new BeanRegistryAdapter(beanFactory, getEnvironment(), registrar.getClass()).register(registrar);
			}
		}
	}

}
