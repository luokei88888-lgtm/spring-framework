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

package org.springframework.beans.factory;

import org.jspecify.annotations.Nullable;

import org.springframework.beans.BeansException;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.ResolvableType;

/**
 * The root interface for accessing a Spring bean container.
 *
 * <p>This is the basic client view of a bean container;
 * further interfaces such as {@link ListableBeanFactory} and
 * {@link org.springframework.beans.factory.config.ConfigurableBeanFactory}
 * are available for specific purposes.
 *
 * <p>This interface is implemented by objects that hold a number of bean definitions,
 * each uniquely identified by a String name. Depending on the bean definition,
 * the factory will return either an independent instance of a contained object
 * (the Prototype design pattern), or a single shared instance (a superior
 * alternative to the Singleton design pattern, in which the instance is a
 * singleton in the scope of the factory). Which type of instance will be returned
 * depends on the bean factory configuration: the API is the same. Since Spring
 * 2.0, further scopes are available depending on the concrete application
 * context (for example, "request" and "session" scopes in a web environment).
 *
 * <p>The point of this approach is that the BeanFactory is a central registry
 * of application components, and centralizes configuration of application
 * components (no more do individual objects need to read properties files,
 * for example). See chapters 4 and 11 of "Expert One-on-One J2EE Design and
 * Development" for a discussion of the benefits of this approach.
 *
 * <p>Note that it is generally better to rely on Dependency Injection
 * ("push" configuration) to configure application objects through setters
 * or constructors, rather than use any form of "pull" configuration like a
 * BeanFactory lookup. Spring's Dependency Injection functionality is
 * implemented using this BeanFactory interface and its subinterfaces.
 *
 * <p>Normally a BeanFactory will load bean definitions stored in a configuration
 * source (such as an XML document), and use the {@code org.springframework.beans}
 * package to configure the beans. However, an implementation could simply return
 * Java objects it creates as necessary directly in Java code. There are no
 * constraints on how the definitions could be stored: LDAP, RDBMS, XML,
 * properties file, etc. Implementations are encouraged to support references
 * amongst beans (Dependency Injection).
 *
 * <p>In contrast to the methods in {@link ListableBeanFactory}, all of the
 * operations in this interface will also check parent factories if this is a
 * {@link HierarchicalBeanFactory}. If a bean is not found in this factory instance,
 * the immediate parent factory will be asked. Beans in this factory instance
 * are supposed to override beans of the same name in any parent factory.
 *
 * <p>Bean factory implementations should support the standard bean lifecycle interfaces
 * as far as possible. The full set of initialization methods and their standard order is:
 * <ol>
 * <li>BeanNameAware's {@code setBeanName}
 * <li>BeanClassLoaderAware's {@code setBeanClassLoader}
 * <li>BeanFactoryAware's {@code setBeanFactory}
 * <li>EnvironmentAware's {@code setEnvironment}
 * <li>EmbeddedValueResolverAware's {@code setEmbeddedValueResolver}
 * <li>ResourceLoaderAware's {@code setResourceLoader}
 * (only applicable when running in an application context)
 * <li>ApplicationEventPublisherAware's {@code setApplicationEventPublisher}
 * (only applicable when running in an application context)
 * <li>MessageSourceAware's {@code setMessageSource}
 * (only applicable when running in an application context)
 * <li>ApplicationContextAware's {@code setApplicationContext}
 * (only applicable when running in an application context)
 * <li>ServletContextAware's {@code setServletContext}
 * (only applicable when running in a web application context)
 * <li>{@code postProcessBeforeInitialization} methods of BeanPostProcessors
 * <li>InitializingBean's {@code afterPropertiesSet}
 * <li>a custom {@code init-method} definition
 * <li>{@code postProcessAfterInitialization} methods of BeanPostProcessors
 * </ol>
 *
 * <p>On shutdown of a bean factory, the following lifecycle methods apply:
 * <ol>
 * <li>{@code postProcessBeforeDestruction} methods of DestructionAwareBeanPostProcessors
 * <li>DisposableBean's {@code destroy}
 * <li>a custom {@code destroy-method} definition
 * </ol>
 *
 * @author Rod Johnson
 * @author Juergen Hoeller
 * @author Chris Beams
 * @author Yanming Zhou
 * @since 13 April 2001
 * @see BeanNameAware#setBeanName
 * @see BeanClassLoaderAware#setBeanClassLoader
 * @see BeanFactoryAware#setBeanFactory
 * @see org.springframework.context.EnvironmentAware#setEnvironment
 * @see org.springframework.context.EmbeddedValueResolverAware#setEmbeddedValueResolver
 * @see org.springframework.context.ResourceLoaderAware#setResourceLoader
 * @see org.springframework.context.ApplicationEventPublisherAware#setApplicationEventPublisher
 * @see org.springframework.context.MessageSourceAware#setMessageSource
 * @see org.springframework.context.ApplicationContextAware#setApplicationContext
 * @see org.springframework.web.context.ServletContextAware#setServletContext
 * @see org.springframework.beans.factory.config.BeanPostProcessor#postProcessBeforeInitialization
 * @see InitializingBean#afterPropertiesSet
 * @see org.springframework.beans.factory.support.RootBeanDefinition#getInitMethodName
 * @see org.springframework.beans.factory.config.BeanPostProcessor#postProcessAfterInitialization
 * @see org.springframework.beans.factory.config.DestructionAwareBeanPostProcessor#postProcessBeforeDestruction
 * @see DisposableBean#destroy
 * @see org.springframework.beans.factory.support.RootBeanDefinition#getDestroyMethodName
 *
 * <h3>中文说明</h3>
 * Spring IoC 容器的根接口，定义了访问 Spring Bean 容器的核心契约。
 * <p>这是 Bean 容器最基本的客户端视图，所有 BeanFactory 实现都必须遵循此接口。
 * 根据配置，容器可以返回单例（Singleton）实例或原型（Prototype）实例。
 * <p>核心职责：
 * <ul>
 *   <li>根据名称或类型从容器中获取 Bean 实例</li>
 *   <li>查询 Bean 的类型、作用域、别名等元信息</li>
 *   <li>判断容器中是否存在指定 Bean</li>
 * </ul>
 * <p>接口继承关系：BeanFactory &larr; ListableBeanFactory &larr; ApplicationContext
 * <p>使用建议：推荐使用依赖注入（DI）而非通过 BeanFactory 手动拉取 Bean。
 */
public interface BeanFactory {

	/**
	 * Used to dereference a {@link FactoryBean} instance and distinguish it from
	 * beans <i>created</i> by the FactoryBean. For example, if the bean named
	 * {@code myJndiObject} is a FactoryBean, getting {@code &myJndiObject}
	 * will return the factory, not the instance returned by the factory.
	 * @see #FACTORY_BEAN_PREFIX_CHAR
	 */
	/**
	 * FactoryBean 的前缀标识符，用于获取 FactoryBean 本身而非其产出的对象。
	 * 例如：bean 名称为 "myJndiObject"，使用 "&myJndiObject" 获取的是 FactoryBean 实例。
	 */
	String FACTORY_BEAN_PREFIX = "&";

	/**
	 * {@link #FACTORY_BEAN_PREFIX} 的 char 类型版本。
	 * @since 6.2.6
	 */
	char FACTORY_BEAN_PREFIX_CHAR = '&';


	/**
	 * Return an instance, which may be shared or independent, of the specified bean.
	 * <p>This method allows a Spring BeanFactory to be used as a replacement for the
	 * Singleton or Prototype design pattern. Callers may retain references to
	 * returned objects in the case of Singleton beans.
	 * <p>Translates aliases back to the corresponding canonical bean name.
	 * <p>Will ask the parent factory if the bean cannot be found in this factory instance.
	 * @param name the name of the bean to retrieve
	 * @return an instance of the bean.
	 * Note that the return value will never be {@code null} but possibly a stub for
	 * {@code null} returned from a factory method, to be checked via {@code equals(null)}.
	 * Consider using {@link #getBeanProvider(Class)} for resolving optional dependencies.
	 * @throws NoSuchBeanDefinitionException if there is no bean with the specified name
	 * @throws BeansException if the bean could not be obtained
	 *
	 * <p><b>中文说明：</b>根据 Bean 的名称获取实例。
	 * 返回值可能是单例共享实例或独立的原型实例，取决于 Bean 的配置。
	 * 支持别名解析，若当前容器找不到会向父容器查找。
	 * @param name Bean 的名称（支持别名）
	 * @return Bean 实例，不会返回 null（工厂方法返回 null 时会包装为 NullBean）
	 */
	Object getBean(String name) throws BeansException;

	/**
	 * Return an instance, which may be shared or independent, of the specified bean.
	 * <p>Behaves the same as {@link #getBean(String)}, but provides a measure of type
	 * safety by throwing a BeanNotOfRequiredTypeException if the bean is not of the
	 * required type. This means that ClassCastException can't be thrown on casting
	 * the result correctly, as can happen with {@link #getBean(String)}.
	 * <p>Translates aliases back to the corresponding canonical bean name.
	 * <p>Will ask the parent factory if the bean cannot be found in this factory instance.
	 * @param name the name of the bean to retrieve
	 * @param requiredType type the bean must match; can be an interface or superclass
	 * @return an instance of the bean.
	 * Note that the return value will never be {@code null}. In case of a stub for
	 * {@code null} from a factory method having been resolved for the requested bean, a
	 * {@code BeanNotOfRequiredTypeException} against the NullBean stub will be raised.
	 * Consider using {@link #getBeanProvider(Class)} for resolving optional dependencies.
	 * @throws NoSuchBeanDefinitionException if there is no such bean definition
	 * @throws BeanNotOfRequiredTypeException if the bean is not of the required type
	 * @throws BeansException if the bean could not be created
	 *
	 * <p><b>中文说明：</b>根据名称和类型获取 Bean 实例，提供类型安全保证。
	 * 若 Bean 类型不匹配会抛出 BeanNotOfRequiredTypeException，避免后续强制转换异常。
	 * @param name Bean 的名称
	 * @param requiredType 期望的 Bean 类型（接口或父类均可）
	 * @return 类型匹配的 Bean 实例
	 */
	<T> T getBean(String name, Class<T> requiredType) throws BeansException;

	/**
	 * Return an instance, which may be shared or independent, of the specified bean.
	 * <p>Behaves the same as {@link #getBean(String)}, but provides a measure of type
	 * safety by throwing a BeanNotOfRequiredTypeException if the bean is not of the
	 * required type. This means that ClassCastException can't be thrown on casting
	 * the result correctly, as can happen with {@link #getBean(String)}.
	 * <p>Translates aliases back to the corresponding canonical bean name.
	 * <p>Will ask the parent factory if the bean cannot be found in this factory instance.
	 * @param name the name of the bean to retrieve
	 * @param typeReference the reference to obtain type the bean must match
	 * @return an instance of the bean.
	 * Note that the return value will never be {@code null}. In case of a stub for
	 * {@code null} from a factory method having been resolved for the requested bean, a
	 * {@code BeanNotOfRequiredTypeException} against the NullBean stub will be raised.
	 * Consider using {@link #getBeanProvider(Class)} for resolving optional dependencies.
	 * @throws NoSuchBeanDefinitionException if there is no such bean definition
	 * @throws BeanNotOfRequiredTypeException if the bean is not of the required type
	 * @throws BeansException if the bean could not be created
	 * @since 7.1
	 * @see #getBean(String, Class)
	 *
	 * <p><b>中文说明：</b>根据名称和参数化类型引用获取 Bean 实例。
	 * 支持泛型类型匹配，例如 {@code getBean("myBean", new ParameterizedTypeReference<List<String>>() {})}。
	 * @param name Bean 的名称
	 * @param typeReference 参数化类型引用，用于泛型类型匹配
	 * @return 类型匹配的 Bean 实例
	 * @since 7.1
	 */
	<T> T getBean(String name, ParameterizedTypeReference<T> typeReference) throws BeansException;

	/**
	 * Return an instance, which may be shared or independent, of the specified bean.
	 * <p>Allows for specifying explicit constructor arguments / factory method arguments,
	 * overriding the specified default arguments (if any) in the bean definition.
	 * Note that the provided arguments need to match a specific candidate constructor /
	 * factory method in the order of declared parameters.
	 * @param name the name of the bean to retrieve
	 * @param args arguments to use when creating a bean instance using explicit arguments
	 * (only applied when creating a new instance as opposed to retrieving an existing one)
	 * @return an instance of the bean
	 * @throws NoSuchBeanDefinitionException if there is no such bean definition
	 * @throws BeanDefinitionStoreException if arguments have been given but
	 * the affected bean isn't a prototype
	 * @throws BeansException if the bean could not be created
	 * @since 2.5
	 *
	 * <p><b>中文说明：</b>根据名称获取 Bean 实例，允许传入显式的构造器参数或工厂方法参数，
	 * 覆盖 BeanDefinition 中的默认参数。仅在创建新实例时生效，获取已有单例时忽略。
	 * @param name Bean 的名称
	 * @param args 创建实例时使用的构造参数（可变参数）
	 * @return Bean 实例
	 */
	Object getBean(String name, @Nullable Object @Nullable ... args) throws BeansException;

	/**
	 * Return the bean instance that uniquely matches the given object type, if any.
	 * <p>This method goes into {@link ListableBeanFactory} by-type lookup territory
	 * but may also be translated into a conventional by-name lookup based on the name
	 * of the given type. For more extensive retrieval operations across sets of beans,
	 * use {@link ListableBeanFactory} and/or {@link BeanFactoryUtils}.
	 * @param requiredType type the bean must match; can be an interface or superclass
	 * @return an instance of the single bean matching the required type
	 * @throws NoSuchBeanDefinitionException if no bean of the given type was found
	 * @throws NoUniqueBeanDefinitionException if more than one bean of the given type was found
	 * @throws BeansException if the bean could not be created
	 * @since 3.0
	 * @see ListableBeanFactory
	 *
	 * <p><b>中文说明：</b>根据类型获取唯一匹配的 Bean 实例（按类型查找）。
	 * 若容器中存在多个同类型 Bean，会抛出 NoUniqueBeanDefinitionException。
	 * @param requiredType 期望的 Bean 类型（接口或父类均可）
	 * @return 与指定类型匹配的 Bean 实例
	 */
	<T> T getBean(Class<T> requiredType) throws BeansException;

	/**
	 * Return an instance, which may be shared or independent, of the specified bean.
	 * <p>Allows for specifying explicit constructor arguments / factory method arguments,
	 * overriding the specified default arguments (if any) in the bean definition.
	 * Note that the provided arguments need to match a specific candidate constructor /
	 * factory method in the order of declared parameters.
	 * <p>This method goes into {@link ListableBeanFactory} by-type lookup territory
	 * but may also be translated into a conventional by-name lookup based on the name
	 * of the given type. For more extensive retrieval operations across sets of beans,
	 * use {@link ListableBeanFactory} and/or {@link BeanFactoryUtils}.
	 * @param requiredType type the bean must match; can be an interface or superclass
	 * @param args arguments to use when creating a bean instance using explicit arguments
	 * (only applied when creating a new instance as opposed to retrieving an existing one)
	 * @return an instance of the bean
	 * @throws NoSuchBeanDefinitionException if there is no such bean definition
	 * @throws BeanDefinitionStoreException if arguments have been given but
	 * the affected bean isn't a prototype
	 * @throws BeansException if the bean could not be created
	 * @since 4.1
	 *
	 * <p><b>中文说明：</b>根据类型获取 Bean 实例，允许传入显式构造参数覆盖默认值。
	 * 结合了按类型查找和自定义构造参数的能力，仅在创建新实例时使用参数。
	 * @param requiredType 期望的 Bean 类型
	 * @param args 创建实例时使用的构造参数（可变参数）
	 * @return 类型匹配的 Bean 实例
	 */
	<T> T getBean(Class<T> requiredType, @Nullable Object @Nullable ... args) throws BeansException;

	/**
	 * Return a provider for the specified bean, allowing for lazy on-demand retrieval
	 * of instances, including availability and uniqueness options.
	 * <p>For matching a generic type, consider {@link #getBeanProvider(ResolvableType)}.
	 * @param requiredType type the bean must match; can be an interface or superclass
	 * @return a corresponding provider handle
	 * @since 5.1
	 * @see #getBeanProvider(ResolvableType)
	 *
	 * <p><b>中文说明：</b>获取指定类型的 ObjectProvider，支持延迟按需获取 Bean 实例。
	 * 适用于可选依赖注入场景，通过 ObjectProvider 可判断 Bean 是否可用后再决定是否获取。
	 * @param requiredType 期望的 Bean 类型
	 * @return ObjectProvider 代理对象，提供延迟获取能力
	 */
	<T> ObjectProvider<T> getBeanProvider(Class<T> requiredType);

	/**
	 * Return a provider for the specified bean, allowing for lazy on-demand retrieval
	 * of instances, including availability and uniqueness options. This variant allows
	 * for specifying a generic type to match, similar to reflective injection points
	 * with generic type declarations in method/constructor parameters.
	 * <p>Note that collections of beans are not supported here, in contrast to reflective
	 * injection points. For programmatically retrieving a list of beans matching a
	 * specific type, specify the actual bean type as an argument here and subsequently
	 * use {@link ObjectProvider#orderedStream()} or its lazy streaming/iteration options.
	 * <p>Also, generics matching is strict here, as per the Java assignment rules.
	 * For lenient fallback matching with unchecked semantics (similar to the 'unchecked'
	 * Java compiler warning), consider calling {@link #getBeanProvider(Class)} with the
	 * raw type as a second step if no full generic match is
	 * {@link ObjectProvider#getIfAvailable() available} with this variant.
	 * @return a corresponding provider handle
	 * @param requiredType type the bean must match; can be a generic type declaration
	 * @since 5.1
	 * @see ObjectProvider#iterator()
	 * @see ObjectProvider#stream()
	 * @see ObjectProvider#orderedStream()
	 *
	 * <p><b>中文说明：</b>获取支持泛型类型匹配的 ObjectProvider。
	 * 泛型匹配是严格的（遵循 Java 赋值规则），若需宽松匹配可退化使用 {@link #getBeanProvider(Class)}。
	 * @param requiredType 泛型类型声明（如 {@code ResolvableType.forType(...)}）
	 * @return ObjectProvider 代理对象
	 */
	<T> ObjectProvider<T> getBeanProvider(ResolvableType requiredType);

	/**
	 * Return a provider for the specified bean, allowing for lazy on-demand retrieval
	 * of instances, including availability and uniqueness options. This variant allows
	 * for specifying a generic type to match, similar to reflective injection points
	 * with generic type declarations in method/constructor parameters.
	 * <p>This is a variant of {@link #getBeanProvider(ResolvableType)} with a
	 * captured generic type for type-safe retrieval, typically used inline:
	 * {@code getBeanProvider(new ParameterizedTypeReference<>() {})} - and
	 * effectively equivalent to {@code getBeanProvider(ResolvableType.forType(...))}.
	 * @return a corresponding provider handle
	 * @param requiredType a captured generic type that the bean must match
	 * @since 7.0
	 * @see #getBeanProvider(ResolvableType)
	 *
	 * <p><b>中文说明：</b>使用参数化类型引用获取 ObjectProvider，等同于 {@code getBeanProvider(ResolvableType.forType(...))}。
	 * 通常以内联方式使用：{@code getBeanProvider(new ParameterizedTypeReference<>() {})}。
	 * @param requiredType 参数化类型引用，用于泛型类型匹配
	 * @return ObjectProvider 代理对象
	 * @since 7.0
	 */
	<T> ObjectProvider<T> getBeanProvider(ParameterizedTypeReference<T> requiredType);

	/**
	 * Does this bean factory contain a bean definition or externally registered singleton
	 * instance with the given name?
	 * <p>If the given name is an alias, it will be translated back to the corresponding
	 * canonical bean name.
	 * <p>If this factory is hierarchical, will ask any parent factory if the bean cannot
	 * be found in this factory instance.
	 * <p>If a bean definition or singleton instance matching the given name is found,
	 * this method will return {@code true} whether the named bean definition is concrete
	 * or abstract, lazy or eager, in scope or not. Therefore, note that a {@code true}
	 * return value from this method does not necessarily indicate that {@link #getBean}
	 * will be able to obtain an instance for the same name.
	 * @param name the name of the bean to query
	 * @return whether a bean with the given name is present
	 *
	 * <p><b>中文说明：</b>判断容器中是否包含指定名称的 Bean（包括 BeanDefinition 或外部注册的单例）。
	 * 注意：返回 true 不代表 {@code getBean} 一定能获取到实例（如抽象 Bean）。
	 * 支持别名解析和父容器查找。
	 * @param name Bean 的名称
	 * @return 如果存在该名称的 Bean 则返回 true
	 */
	boolean containsBean(String name);

	/**
	 * Is this bean a shared singleton? That is, will {@link #getBean} always
	 * return the same instance?
	 * <p>Note: This method returning {@code false} does not clearly indicate
	 * independent instances. It indicates non-singleton instances, which may correspond
	 * to a scoped bean as well. Use the {@link #isPrototype} operation to explicitly
	 * check for independent instances.
	 * <p>Translates aliases back to the corresponding canonical bean name.
	 * <p>Will ask the parent factory if the bean cannot be found in this factory instance.
	 * @param name the name of the bean to query
	 * @return whether this bean corresponds to a singleton instance
	 * @throws NoSuchBeanDefinitionException if there is no bean with the given name
	 * @see #getBean
	 * @see #isPrototype
	 *
	 * <p><b>中文说明：</b>判断指定 Bean 是否为单例作用域。
	 * 返回 false 并不一定是原型（Prototype），也可能是其他自定义作用域（如 request、session）。
	 * @param name Bean 的名称
	 * @return 如果是单例 Bean 返回 true
	 */
	boolean isSingleton(String name) throws NoSuchBeanDefinitionException;

	/**
	 * Is this bean a prototype? That is, will {@link #getBean} always return
	 * independent instances?
	 * <p>Note: This method returning {@code false} does not clearly indicate
	 * a singleton object. It indicates non-independent instances, which may correspond
	 * to a scoped bean as well. Use the {@link #isSingleton} operation to explicitly
	 * check for a shared singleton instance.
	 * <p>Translates aliases back to the corresponding canonical bean name.
	 * <p>Will ask the parent factory if the bean cannot be found in this factory instance.
	 * @param name the name of the bean to query
	 * @return whether this bean will always deliver independent instances
	 * @throws NoSuchBeanDefinitionException if there is no bean with the given name
	 * @since 2.0.3
	 * @see #getBean
	 * @see #isSingleton
	 *
	 * <p><b>中文说明：</b>判断指定 Bean 是否为原型作用域（每次获取都是独立实例）。
	 * 返回 false 并不一定是单例，也可能是其他自定义作用域。
	 * @param name Bean 的名称
	 * @return 如果是原型 Bean 返回 true
	 */
	boolean isPrototype(String name) throws NoSuchBeanDefinitionException;

	/**
	 * Check whether the bean with the given name matches the specified type.
	 * More specifically, check whether a {@link #getBean} call for the given name
	 * would return an object that is assignable to the specified target type.
	 * <p>Translates aliases back to the corresponding canonical bean name.
	 * <p>Will ask the parent factory if the bean cannot be found in this factory instance.
	 * @param name the name of the bean to query
	 * @param typeToMatch the type to match against (as a {@code ResolvableType})
	 * @return {@code true} if the bean type matches,
	 * {@code false} if it doesn't match or cannot be determined yet
	 * @throws NoSuchBeanDefinitionException if there is no bean with the given name
	 * @since 4.2
	 * @see #getBean
	 * @see #getType
	 *
	 * <p><b>中文说明：</b>检查指定名称的 Bean 是否匹配给定的 ResolvableType 类型。
	 * 可用于在获取 Bean 之前预先判断类型兼容性。
	 * @param name Bean 的名称
	 * @param typeToMatch 要匹配的目标类型（ResolvableType 形式，支持泛型）
	 * @return 匹配返回 true，不匹配或无法确定返回 false
	 */
	boolean isTypeMatch(String name, ResolvableType typeToMatch) throws NoSuchBeanDefinitionException;

	/**
	 * Check whether the bean with the given name matches the specified type.
	 * More specifically, check whether a {@link #getBean} call for the given name
	 * would return an object that is assignable to the specified target type.
	 * <p>Translates aliases back to the corresponding canonical bean name.
	 * <p>Will ask the parent factory if the bean cannot be found in this factory instance.
	 * @param name the name of the bean to query
	 * @param typeToMatch the type to match against (as a {@code Class})
	 * @return {@code true} if the bean type matches,
	 * {@code false} if it doesn't match or cannot be determined yet
	 * @throws NoSuchBeanDefinitionException if there is no bean with the given name
	 * @since 2.0.1
	 * @see #getBean
	 * @see #getType
	 *
	 * <p><b>中文说明：</b>检查指定名称的 Bean 是否匹配给定的 Class 类型。
	 * 可用于在获取 Bean 之前预先判断类型兼容性。
	 * @param name Bean 的名称
	 * @param typeToMatch 要匹配的目标类型（Class 形式）
	 * @return 匹配返回 true，不匹配或无法确定返回 false
	 */
	boolean isTypeMatch(String name, Class<?> typeToMatch) throws NoSuchBeanDefinitionException;

	/**
	 * Determine the type of the bean with the given name. More specifically,
	 * determine the type of object that {@link #getBean} would return for the given name.
	 * <p>For a {@link FactoryBean}, return the type of object that the FactoryBean creates,
	 * as exposed by {@link FactoryBean#getObjectType()}. This may lead to the initialization
	 * of a previously uninitialized {@code FactoryBean} (see {@link #getType(String, boolean)}).
	 * <p>Translates aliases back to the corresponding canonical bean name.
	 * <p>Will ask the parent factory if the bean cannot be found in this factory instance.
	 * @param name the name of the bean to query
	 * @return the type of the bean, or {@code null} if not determinable
	 * @throws NoSuchBeanDefinitionException if there is no bean with the given name
	 * @since 1.1.2
	 * @see #getBean
	 * @see #isTypeMatch
	 *
	 * <p><b>中文说明：</b>获取指定名称 Bean 的运行时类型。
	 * 对于 FactoryBean，返回的是其创建对象的类型（而非 FactoryBean 本身）。
	 * 可能会触发未初始化的 FactoryBean 的初始化操作。
	 * @param name Bean 的名称
	 * @return Bean 的类型，无法确定时返回 null
	 */
	@Nullable Class<?> getType(String name) throws NoSuchBeanDefinitionException;

	/**
	 * Determine the type of the bean with the given name. More specifically,
	 * determine the type of object that {@link #getBean} would return for the given name.
	 * <p>For a {@link FactoryBean}, return the type of object that the FactoryBean creates,
	 * as exposed by {@link FactoryBean#getObjectType()}. Depending on the
	 * {@code allowFactoryBeanInit} flag, this may lead to the initialization of a previously
	 * uninitialized {@code FactoryBean} if no early type information is available.
	 * <p>Translates aliases back to the corresponding canonical bean name.
	 * <p>Will ask the parent factory if the bean cannot be found in this factory instance.
	 * @param name the name of the bean to query
	 * @param allowFactoryBeanInit whether a {@code FactoryBean} may get initialized
	 * just for the purpose of determining its object type
	 * @return the type of the bean, or {@code null} if not determinable
	 * @throws NoSuchBeanDefinitionException if there is no bean with the given name
	 * @since 5.2
	 * @see #getBean
	 * @see #isTypeMatch
	 *
	 * <p><b>中文说明：</b>获取指定名称 Bean 的运行时类型，可控制是否允许初始化 FactoryBean。
	 * 当 {@code allowFactoryBeanInit} 为 false 时，不会为了确定类型而触发 FactoryBean 初始化。
	 * @param name Bean 的名称
	 * @param allowFactoryBeanInit 是否允许初始化 FactoryBean 以确定其对象类型
	 * @return Bean 的类型，无法确定时返回 null
	 */
	@Nullable Class<?> getType(String name, boolean allowFactoryBeanInit) throws NoSuchBeanDefinitionException;

	/**
	 * Return the aliases for the given bean name, if any.
	 * <p>All of those aliases point to the same bean when used in a {@link #getBean} call.
	 * <p>If the given name is an alias, the corresponding original bean name
	 * and other aliases (if any) will be returned, with the original bean name
	 * being the first element in the array.
	 * <p>Will ask the parent factory if the bean cannot be found in this factory instance.
	 * @param name the bean name to check for aliases
	 * @return the aliases, or an empty array if none
	 * @see #getBean
	 *
	 * <p><b>中文说明：</b>获取指定 Bean 名称的所有别名。
	 * 返回的数组中第一个元素为原始 Bean 名称，其余为别名。所有别名指向同一个 Bean。
	 * @param name Bean 的名称（可以是别名）
	 * @return 别名数组，无别名时返回空数组
	 */
	String[] getAliases(String name);

}
