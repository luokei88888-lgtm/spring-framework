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

package org.springframework.beans.factory.config;

import java.beans.PropertyEditor;
import java.util.concurrent.Executor;

import org.jspecify.annotations.Nullable;

import org.springframework.beans.PropertyEditorRegistrar;
import org.springframework.beans.PropertyEditorRegistry;
import org.springframework.beans.TypeConverter;
import org.springframework.beans.factory.BeanDefinitionStoreException;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.HierarchicalBeanFactory;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.core.convert.ConversionService;
import org.springframework.core.metrics.ApplicationStartup;
import org.springframework.util.StringValueResolver;

/**
 * Configuration interface to be implemented by most bean factories. Provides
 * facilities to configure a bean factory, in addition to the bean factory
 * client methods in the {@link org.springframework.beans.factory.BeanFactory}
 * interface.
 *
 * <p>This bean factory interface is not meant to be used in normal application
 * code: Stick to {@link org.springframework.beans.factory.BeanFactory} or
 * {@link org.springframework.beans.factory.ListableBeanFactory} for typical
 * needs. This extended interface is just meant to allow for framework-internal
 * plug'n'play and for special access to bean factory configuration methods.
 *
 * <p><b>中文说明：</b>BeanFactory 的可配置接口，是框架内部使用的扩展接口。
 *
 * <p>在继承体系中的位置：
 * <pre>
 * BeanFactory（只读，用户使用）
 *   ├── HierarchicalBeanFactory（父子容器）
 *   │     └── ConfigurableBeanFactory（可配置，框架内部使用）← 你在这里
 *   ├── ListableBeanFactory（可列举）
 *   └── AutowireCapableBeanFactory（可自动装配）
 * </pre>
 *
 * <p>核心职责（在 BeanFactory 基础上增加的能力）：
 * <ul>
 *   <li>设置父 BeanFactory（{@link #setParentBeanFactory}）</li>
 *   <li>设置类加载器（{@link #setBeanClassLoader}）</li>
 *   <li>注册自定义作用域（{@link #registerScope}）</li>
 *   <li>添加 BeanPostProcessor（{@link #addBeanPostProcessor}）</li>
 *   <li>类型转换服务（{@link #setConversionService}）</li>
 *   <li>属性占位符解析（{@link #addEmbeddedValueResolver}）</li>
 *   <li>Bean 依赖关系管理（{@link #registerDependentBean}）</li>
 *   <li>销毁 Bean（{@link #destroySingletons}）</li>
 * </ul>
 *
 * <p>⚠️ 这个接口是给框架内部用的，普通应用代码不要直接使用。
 * 普通用户用 {@link BeanFactory} 或 {@link ListableBeanFactory} 就够了。
 *
 * @author Juergen Hoeller
 * @since 03.11.2003
 * @see org.springframework.beans.factory.BeanFactory
 * @see org.springframework.beans.factory.ListableBeanFactory
 * @see ConfigurableListableBeanFactory
 */
public interface ConfigurableBeanFactory extends HierarchicalBeanFactory, SingletonBeanRegistry {

	/**
	 * Scope identifier for the standard singleton scope: {@value}.
	 * <p>Custom scopes can be added via {@code registerScope}.
	 *
	 * <p><b>中文说明：</b>单例作用域标识符。整个容器中只存在一个 Bean 实例。
	 * @see #registerScope
	 */
	String SCOPE_SINGLETON = "singleton";

	/**
	 * Scope identifier for the standard prototype scope: {@value}.
	 * <p>Custom scopes can be added via {@code registerScope}.
	 *
	 * <p><b>中文说明：</b>原型作用域标识符。每次获取 Bean 时都会创建一个新实例。
	 * @see #registerScope
	 */
	String SCOPE_PROTOTYPE = "prototype";


	/**
	 * Set the parent of this bean factory.
	 * <p>Note that the parent cannot be changed: It should only be set outside
	 * a constructor if it isn't available at the time of factory instantiation.
	 *
	 * <p><b>中文说明：</b>设置父 BeanFactory，建立父子容器关系。
	 * 子容器可以访问父容器的 Bean，但父容器不能访问子容器的。
	 * 例如：Spring MVC 的 DispatcherServlet 容器是子，Root ApplicationContext 是父。
	 *
	 * @param parentBeanFactory the parent BeanFactory（父容器）
	 * @throws IllegalStateException if this factory is already associated with
	 * a parent BeanFactory（已经设置过父容器则抛异常）
	 * @see #getParentBeanFactory()
	 */
	void setParentBeanFactory(BeanFactory parentBeanFactory) throws IllegalStateException;

	/**
	 * Set the class loader to use for loading bean classes.
	 * Default is the thread context class loader.
	 *
	 * <p><b>中文说明：</b>设置用于加载 Bean 类的 ClassLoader。
	 * 默认使用线程上下文类加载器。在 {@code prepareBeanFactory()} 阶段设置。
	 *
	 * @param beanClassLoader the class loader to use, or {@code null} to suggest the default class loader
	 */
	void setBeanClassLoader(@Nullable ClassLoader beanClassLoader);

	/**
	 * Return this factory's class loader for loading bean classes
	 * (only {@code null} if even the system ClassLoader isn't accessible).
	 *
	 * <p><b>中文说明：</b>返回用于加载 Bean 类的 ClassLoader。
	 * @see org.springframework.util.ClassUtils#forName(String, ClassLoader)
	 */
	@Nullable ClassLoader getBeanClassLoader();

	/**
	 * Specify a temporary ClassLoader to use for type matching purposes.
	 *
	 * <p><b>中文说明：</b>设置临时 ClassLoader，仅在类型匹配时使用。
	 * 通常在涉及加载时织入（load-time weaving）时才需要设置，
	 * 确保 Bean 类尽可能延迟加载。Bootstrap 阶段完成后会被移除。
	 *
	 * @since 2.5
	 */
	void setTempClassLoader(@Nullable ClassLoader tempClassLoader);

	/**
	 * Return the temporary ClassLoader to use for type matching purposes, if any.
	 *
	 * <p><b>中文说明：</b>返回用于类型匹配的临时 ClassLoader。
	 * @since 2.5
	 */
	@Nullable ClassLoader getTempClassLoader();

	/**
	 * Set whether to cache bean metadata such as given bean definitions
	 * (in merged fashion) and resolved bean classes. Default is on.
	 *
	 * <p><b>中文说明：</b>设置是否缓存 Bean 元数据（合并后的 BeanDefinition、解析后的 Class）。
	 * 默认开启。关闭后可以支持热刷新 Bean 定义（每次创建实例时重新加载类）。
	 */
	void setCacheBeanMetadata(boolean cacheBeanMetadata);

	/**
	 * Return whether to cache bean metadata such as given bean definitions
	 * (in merged fashion) and resolved bean classes.
	 *
	 * <p><b>中文说明：</b>返回是否缓存 Bean 元数据。
	 */
	boolean isCacheBeanMetadata();

	/**
	 * Specify the resolution strategy for expressions in bean definition values.
	 * <p>There is no expression support active in a BeanFactory by default.
	 * An ApplicationContext will typically set a standard expression strategy
	 * here, supporting "#{...}" expressions in a Unified EL compatible style.
	 *
	 * <p><b>中文说明：</b>设置 SpEL 表达式解析器，用于解析 {@code #{...}} 表达式。
	 * 在 {@code prepareBeanFactory()} 阶段设置。
	 * 例如：{@code @Value("#{systemProperties['user.name']}")}
	 *
	 * @since 3.0
	 */
	void setBeanExpressionResolver(@Nullable BeanExpressionResolver resolver);

	/**
	 * Return the resolution strategy for expressions in bean definition values.
	 *
	 * <p><b>中文说明：</b>返回 SpEL 表达式解析器。
	 * @since 3.0
	 */
	@Nullable BeanExpressionResolver getBeanExpressionResolver();

	/**
	 * Set the {@link Executor} (possibly a {@link org.springframework.core.task.TaskExecutor})
	 * for background bootstrapping.
	 *
	 * <p><b>中文说明：</b>设置后台启动的线程池，用于并行初始化 Bean（Spring 6.2+ 新特性）。
	 * 设置后，标记为 {@code backgroundInit} 的 Bean 会在后台线程中初始化，加速启动。
	 *
	 * @since 6.2
	 */
	void setBootstrapExecutor(@Nullable Executor executor);

	/**
	 * Return the {@link Executor} (possibly a {@link org.springframework.core.task.TaskExecutor})
	 * for background bootstrapping, if any.
	 *
	 * <p><b>中文说明：</b>返回后台启动的线程池。
	 * @since 6.2
	 */
	@Nullable Executor getBootstrapExecutor();

	/**
	 * Specify a {@link ConversionService} to use for converting
	 * property values, as an alternative to JavaBeans PropertyEditors.
	 *
	 * <p><b>中文说明：</b>设置类型转换服务（Spring 类型转换体系的核心）。
	 * 用于将属性值从一种类型转换为另一种类型（如 String → Integer）。
	 * 是 PropertyEditor 的现代替代方案，推荐使用。
	 *
	 * @since 3.0
	 */
	void setConversionService(@Nullable ConversionService conversionService);

	/**
	 * Return the associated ConversionService, if any.
	 *
	 * <p><b>中文说明：</b>返回关联的类型转换服务。
	 * @since 3.0
	 */
	@Nullable ConversionService getConversionService();

	/**
	 * Add a PropertyEditorRegistrar to be applied to all bean creation processes.
	 *
	 * <p><b>中文说明：</b>注册属性编辑器注册器。
	 * 每次创建 Bean 时，都会调用它来注册 PropertyEditor。
	 * 比 {@link #registerCustomEditor} 更推荐，因为避免了同步问题。
	 *
	 * @param registrar the PropertyEditorRegistrar to register
	 */
	void addPropertyEditorRegistrar(PropertyEditorRegistrar registrar);

	/**
	 * Register the given custom property editor for all properties of the
	 * given type. To be invoked during factory configuration.
	 *
	 * <p><b>中文说明：</b>注册自定义属性编辑器。
	 * 例如：将 String 类型的 "2024-01-01" 转换为 Date 类型。
	 * ⚠️ 这个方法会注册共享实例，需要同步，推荐用 {@link #addPropertyEditorRegistrar} 代替。
	 *
	 * @param requiredType type of the property（属性类型，如 Date.class）
	 * @param propertyEditorClass the PropertyEditor class to register
	 */
	void registerCustomEditor(Class<?> requiredType, Class<? extends PropertyEditor> propertyEditorClass);

	/**
	 * Initialize the given PropertyEditorRegistry with the custom editors
	 * that have been registered with this BeanFactory.
	 *
	 * <p><b>中文说明：</b>将已注册的自定义属性编辑器复制到目标 PropertyEditorRegistry。
	 */
	void copyRegisteredEditorsTo(PropertyEditorRegistry registry);

	/**
	 * Set a custom type converter that this BeanFactory should use for converting
	 * bean property values, constructor argument values, etc.
	 *
	 * <p><b>中文说明：</b>设置自定义类型转换器，用于 Bean 属性值和构造器参数的类型转换。
	 * 设置后会覆盖默认的 PropertyEditor 机制。
	 *
	 * @since 2.5
	 */
	void setTypeConverter(TypeConverter typeConverter);

	/**
	 * Obtain a type converter as used by this BeanFactory. This may be a fresh
	 * instance for each call, since TypeConverters are usually <i>not</i> thread-safe.
	 *
	 * <p><b>中文说明：</b>获取类型转换器。每次调用可能返回新实例（因为 TypeConverter 通常非线程安全）。
	 * @since 2.5
	 */
	TypeConverter getTypeConverter();

	/**
	 * Add a String resolver for embedded values such as annotation attributes.
	 *
	 * <p><b>中文说明：</b>添加属性占位符解析器，用于解析 {@code ${...}} 占位符。
	 * 例如：{@code @Value("${server.port}")}
	 * PropertySourcesPlaceholderConfigurer 会注册一个解析器到这里。
	 *
	 * @param valueResolver the String resolver to apply to embedded values
	 * @since 3.0
	 */
	void addEmbeddedValueResolver(StringValueResolver valueResolver);

	/**
	 * Determine whether an embedded value resolver has been registered with this
	 * bean factory, to be applied through {@link #resolveEmbeddedValue(String)}.
	 *
	 * <p><b>中文说明：</b>检查是否已注册了占位符解析器。
	 * @since 4.3
	 */
	boolean hasEmbeddedValueResolver();

	/**
	 * Resolve the given embedded value, for example, an annotation attribute.
	 *
	 * <p><b>中文说明：</b>解析占位符。例如 {@code resolveEmbeddedValue("${server.port}")} 返回 "8080"。
	 *
	 * @param value the value to resolve（如 "${server.port}"）
	 * @return the resolved value（如 "8080"；如果没有对应的解析器，返回原值）
	 * @since 3.0
	 */
	@Nullable String resolveEmbeddedValue(String value);

	/**
	 * Add a new BeanPostProcessor that will get applied to beans created
	 * by this factory. To be invoked during factory configuration.
	 *
	 * <p><b>中文说明：</b>添加一个 BeanPostProcessor，它会在每个 Bean 创建时被调用。
	 * 在 {@code refresh()} 的步骤6（registerBeanPostProcessors）中批量注册。
	 * 顺序：先注册 PriorityOrdered，再 Ordered，最后普通 BPP。
	 * 手动注册的 BPP 始终在自动检测的 BPP 之前执行。
	 *
	 * @param beanPostProcessor the post-processor to register（要注册的后处理器）
	 */
	void addBeanPostProcessor(BeanPostProcessor beanPostProcessor);

	/**
	 * Return the current number of registered BeanPostProcessors, if any.
	 *
	 * <p><b>中文说明：</b>返回当前已注册的 BeanPostProcessor 数量。
	 */
	int getBeanPostProcessorCount();

	/**
	 * Register the given scope, backed by the given Scope implementation.
	 *
	 * <p><b>中文说明：</b>注册自定义作用域。除了内置的 singleton 和 prototype，
	 * Spring Web 还注册了 request、session、application 等作用域。
	 * 例如：Spring MVC 的 RequestContextListener 会注册 request 和 session 作用域。
	 *
	 * @param scopeName the scope identifier（作用域名称，如 "request"）
	 * @param scope the backing Scope implementation（作用域实现类）
	 */
	void registerScope(String scopeName, Scope scope);

	/**
	 * Return the names of all currently registered scopes.
	 * <p>This will only return the names of explicitly registered scopes.
	 * Built-in scopes such as "singleton" and "prototype" won't be exposed.
	 *
	 * <p><b>中文说明：</b>返回所有已注册的自定义作用域名称。
	 * 内置的 singleton 和 prototype 不会返回，只返回通过 {@link #registerScope} 注册的。
	 *
	 * @return the array of scope names, or an empty array if none
	 * @see #registerScope
	 */
	String[] getRegisteredScopeNames();

	/**
	 * Return the Scope implementation for the given scope name, if any.
	 * <p>This will only return explicitly registered scopes.
	 * Built-in scopes such as "singleton" and "prototype" won't be exposed.
	 *
	 * <p><b>中文说明：</b>根据作用域名称返回对应的 Scope 实现。
	 *
	 * @param scopeName the name of the scope（如 "request"、"session"）
	 * @return the registered Scope implementation, or {@code null} if none
	 * @see #registerScope
	 */
	@Nullable Scope getRegisteredScope(String scopeName);

	/**
	 * Set the {@code ApplicationStartup} for this bean factory.
	 * <p>This allows the application context to record metrics during application startup.
	 *
	 * <p><b>中文说明：</b>设置应用启动指标收集器，用于记录启动过程中的性能指标。
	 *
	 * @param applicationStartup the new application startup
	 * @since 5.3
	 */
	void setApplicationStartup(ApplicationStartup applicationStartup);

	/**
	 * Return the {@code ApplicationStartup} for this bean factory.
	 *
	 * <p><b>中文说明：</b>返回应用启动指标收集器。
	 * @since 5.3
	 */
	ApplicationStartup getApplicationStartup();

	/**
	 * Copy all relevant configuration from the given other factory.
	 *
	 * <p><b>中文说明：</b>从另一个 BeanFactory 复制所有配置。
	 * 包括 BeanPostProcessor、Scope、类型转换器等，但不包括 BeanDefinition。
	 */
	void copyConfigurationFrom(ConfigurableBeanFactory otherFactory);

	/**
	 * Given a bean name, create an alias. We typically use this method to
	 * support names that are illegal within XML ids (used for bean names).
	 * <p>Typically invoked during factory configuration, but can also be
	 * used for runtime registration of aliases. Therefore, a factory
	 * implementation should synchronize alias access.
	 *
	 * <p><b>中文说明：</b>为 Bean 注册别名。
	 * 例如：{@code registerAlias("myBean", "myAlias")} 后，
	 * {@code getBean("myAlias")} 和 {@code getBean("myBean")} 返回同一个 Bean。
	 *
	 * @param beanName the canonical name of the target bean（规范名称）
	 * @param alias the alias to be registered for the bean（别名）
	 * @throws BeanDefinitionStoreException if the alias is already in use
	 */
	void registerAlias(String beanName, String alias) throws BeanDefinitionStoreException;

	/**
	 * Resolve all alias target names and aliases registered in this
	 * factory, applying the given StringValueResolver to them.
	 * <p>The value resolver may for example resolve placeholders
	 * in target bean names and even in alias names.
	 *
	 * <p><b>中文说明：</b>对所有已注册的别名应用解析器（如占位符解析）。
	 * 例如：将别名中的 "${alias}" 替换为实际值。
	 *
	 * @param valueResolver the StringValueResolver to apply
	 * @since 2.5
	 */
	void resolveAliases(StringValueResolver valueResolver);

	/**
	 * Return a merged BeanDefinition for the given bean name,
	 * merging a child bean definition with its parent if necessary.
	 *
	 * <p><b>中文说明：</b>获取合并后的 BeanDefinition。
	 * 如果一个 BeanDefinition 有 parent（通过 parentName 指定），
	 * 会将子定义和父定义合并成一个完整的 RootBeanDefinition。
	 * 合并结果会缓存，避免重复合并。
	 *
	 * @param beanName the name of the bean
	 * @return a (potentially merged) BeanDefinition
	 * @since 2.5
	 */
	BeanDefinition getMergedBeanDefinition(String beanName) throws NoSuchBeanDefinitionException;

	/**
	 * Determine whether the bean with the given name is a FactoryBean.
	 *
	 * <p><b>中文说明：</b>判断指定名称的 Bean 是否是 FactoryBean。
	 * 如果 Bean 实现了 {@link org.springframework.beans.factory.FactoryBean} 接口，
	 * 它不是直接返回自己，而是返回 {@code getObject()} 的结果。
	 * 获取 FactoryBean 本身需要加 {@code &} 前缀：{@code getBean("&myBean")}
	 *
	 * @param name the name of the bean
	 * @return {@code true} = 是 FactoryBean；{@code false} = 存在但不是 FactoryBean
	 * @since 2.5
	 */
	boolean isFactoryBean(String name) throws NoSuchBeanDefinitionException;

	/**
	 * Explicitly control the current in-creation status of the specified bean.
	 * For container-internal use only.
	 *
	 * <p><b>中文说明：</b>标记 Bean 是否正在创建中。
	 * 用于循环依赖检测：如果 A 正在创建中，发现需要 B，而 B 又需要 A，
	 * 此时检查到 A 正在创建中，就从三级缓存中获取 A 的早期引用。
	 *
	 * @param beanName the name of the bean
	 * @param inCreation true = 正在创建；false = 创建完成
	 * @since 3.1
	 */
	void setCurrentlyInCreation(String beanName, boolean inCreation);

	/**
	 * Determine whether the specified bean is currently in creation.
	 *
	 * <p><b>中文说明：</b>判断指定 Bean 是否正在创建中。用于循环依赖检测。
	 *
	 * @param beanName the name of the bean
	 * @return whether the bean is currently in creation
	 * @since 2.5
	 */
	boolean isCurrentlyInCreation(String beanName);

	/**
	 * Register a dependent bean for the given bean,
	 * to be destroyed before the given bean is destroyed.
	 *
	 * <p><b>中文说明：</b>注册 Bean 之间的依赖关系（用于控制销毁顺序）。
	 * 例如：A 依赖 B → 注册后，销毁时先销毁 A，再销毁 B（与创建顺序相反）。
	 * 在 {@code populateBean()} 注入依赖时会自动调用此方法。
	 *
	 * @param beanName the name of the bean（如 "orderService"）
	 * @param dependentBeanName the name of the dependent bean（如 "userService"，依赖 orderService 的 Bean）
	 * @since 2.5
	 */
	void registerDependentBean(String beanName, String dependentBeanName);

	/**
	 * Return the names of all beans which depend on the specified bean, if any.
	 *
	 * <p><b>中文说明：</b>返回依赖于指定 Bean 的所有 Bean 名称。
	 * 例如：{@code getDependentBeans("userRepository")} 返回 ["userService"]。
	 *
	 * @param beanName the name of the bean
	 * @return the array of dependent bean names, or an empty array if none
	 * @since 2.5
	 */
	String[] getDependentBeans(String beanName);

	/**
	 * Return the names of all beans that the specified bean depends on, if any.
	 *
	 * <p><b>中文说明：</b>返回指定 Bean 所依赖的所有 Bean 名称。
	 * 例如：{@code getDependenciesForBean("userService")} 返回 ["userRepository"]。
	 *
	 * @param beanName the name of the bean
	 * @return the array of names of beans which the bean depends on, or an empty array if none
	 * @since 2.5
	 */
	String[] getDependenciesForBean(String beanName);

	/**
	 * Destroy the given bean instance (usually a prototype instance
	 * obtained from this factory) according to its bean definition.
	 *
	 * <p><b>中文说明：</b>销毁指定的 Bean 实例。
	 * 通常用于销毁 prototype 作用域的 Bean（singleton 的由容器关闭时统一销毁）。
	 * 销毁顺序：先调用 @PreDestroy → DisposableBean.destroy() → 自定义 destroy-method。
	 *
	 * @param beanName the name of the bean definition
	 * @param beanInstance the bean instance to destroy
	 */
	void destroyBean(String beanName, Object beanInstance);

	/**
	 * Destroy the specified scoped bean in the current target scope, if any.
	 *
	 * <p><b>中文说明：</b>销毁指定作用域中的 Bean（如 request、session 作用域的 Bean）。
	 *
	 * @param beanName the name of the scoped bean
	 */
	void destroyScopedBean(String beanName);

	/**
	 * Destroy all singleton beans in this factory, including inner beans that have
	 * been registered as disposable. To be called on shutdown of a factory.
	 *
	 * <p><b>中文说明：</b>销毁容器中所有单例 Bean。在容器关闭时调用（{@code close()} 方法中）。
	 * 销毁顺序与创建顺序相反（后创建的先销毁），通过 {@link #registerDependentBean}
	 * 注册的依赖关系来保证顺序。
	 */
	void destroySingletons();

}
