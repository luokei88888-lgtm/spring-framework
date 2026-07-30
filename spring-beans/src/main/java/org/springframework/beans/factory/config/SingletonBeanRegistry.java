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

import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

/**
 * Interface that defines a registry for shared bean instances.
 * Can be implemented by {@link org.springframework.beans.factory.BeanFactory}
 * implementations in order to expose their singleton management facility
 * in a uniform manner.
 *
 * <p>The {@link ConfigurableBeanFactory} interface extends this interface.
 *
 * <p><b>中文说明：</b>
 * 单例 Bean 注册表接口，定义了管理共享 Bean 实例（单例）的标准契约。
 * BeanFactory 的实现类可以实现此接口，以统一的方式暴露单例管理能力。
 * {@link ConfigurableBeanFactory} 接口继承了本接口。
 * Spring 中 {@code DefaultSingletonBeanRegistry} 是其核心实现，
 * 提供了单例对象的存储、注册、查询和回调机制。
 *
 * @author Juergen Hoeller
 * @since 2.0
 * @see ConfigurableBeanFactory
 * @see org.springframework.beans.factory.support.DefaultSingletonBeanRegistry
 * @see org.springframework.beans.factory.support.AbstractBeanFactory
 */
public interface SingletonBeanRegistry {

	/**
	 * Register the given existing object as singleton in the bean registry,
	 * under the given bean name.
	 * <p>The given instance is supposed to be fully initialized; the registry
	 * will not perform any initialization callbacks (in particular, it won't
	 * call InitializingBean's {@code afterPropertiesSet} method).
	 * The given instance will not receive any destruction callbacks
	 * (like DisposableBean's {@code destroy} method) either.
	 * <p>When running within a full BeanFactory: <b>Register a bean definition
	 * instead of an existing instance if your bean is supposed to receive
	 * initialization and/or destruction callbacks.</b>
	 * <p>Typically invoked during registry configuration, but can also be used
	 * for runtime registration of singletons. As a consequence, a registry
	 * implementation should synchronize singleton access; it will have to do
	 * this anyway if it supports a BeanFactory's lazy initialization of singletons.
	 * @param beanName the name of the bean
	 * @param singletonObject the existing singleton object
	 * @see org.springframework.beans.factory.InitializingBean#afterPropertiesSet
	 * @see org.springframework.beans.factory.DisposableBean#destroy
	 * @see org.springframework.beans.factory.support.BeanDefinitionRegistry#registerBeanDefinition
	 *
	 * <p><b>中文说明：</b>将一个已存在的对象注册为单例 Bean。
	 * 传入的对象应已完全初始化，注册表不会执行任何初始化回调（如 {@code afterPropertiesSet}），
	 * 也不会执行销毁回调（如 {@code destroy}）。
	 * 如果需要初始化/销毁回调，应使用 {@link BeanDefinitionRegistry#registerBeanDefinition} 注册 Bean 定义。
	 */
	void registerSingleton(String beanName, Object singletonObject);

	/**
	 * Add a callback to be triggered when the specified singleton becomes available
	 * in the bean registry.
	 * @param beanName the name of the bean
	 * @param singletonConsumer a callback for reacting to the availability of the freshly
	 * registered/created singleton instance (intended for follow-up steps before the bean is
	 * actively used by other callers, not for modifying the given singleton instance itself)
	 * @since 6.2
	 *
	 * <p><b>中文说明：</b>添加一个回调，当指定的单例 Bean 在注册表中可用时触发。
	 * 该回调用于在 Bean 被其他调用者使用之前执行后续步骤，而非修改单例实例本身。
	 * 自 Spring 6.2 起引入。
	 */
	void addSingletonCallback(String beanName, Consumer<Object> singletonConsumer);

	/**
	 * Return the (raw) singleton object registered under the given name.
	 * <p>Only checks already instantiated singletons; does not return an Object
	 * for singleton bean definitions which have not been instantiated yet.
	 * <p>The main purpose of this method is to access manually registered singletons
	 * (see {@link #registerSingleton}). Can also be used to access a singleton
	 * defined by a bean definition that already been created, in a raw fashion.
	 * <p><b>NOTE:</b> This lookup method is not aware of FactoryBean prefixes or aliases.
	 * You need to resolve the canonical bean name first before obtaining the singleton instance.
	 * @param beanName the name of the bean to look for
	 * @return the registered singleton object, or {@code null} if none found
	 * @see ConfigurableListableBeanFactory#getBeanDefinition
	 *
	 * <p><b>中文说明：</b>返回注册表中给定名称对应的（原始）单例对象。
	 * 仅查找已实例化的单例，不会实例化尚未创建的 Bean 定义。
	 * 此方法不识别 FactoryBean 前缀或别名，调用前需先解析规范的 Bean 名称。
	 */
	@Nullable Object getSingleton(String beanName);

	/**
	 * Check if this registry contains a singleton instance with the given name.
	 * <p>Only checks already instantiated singletons; does not return {@code true}
	 * for singleton bean definitions which have not been instantiated yet.
	 * <p>The main purpose of this method is to check manually registered singletons
	 * (see {@link #registerSingleton}). Can also be used to check whether a
	 * singleton defined by a bean definition has already been created.
	 * <p>To check whether a bean factory contains a bean definition with a given name,
	 * use ListableBeanFactory's {@code containsBeanDefinition}. Calling both
	 * {@code containsBeanDefinition} and {@code containsSingleton} answers
	 * whether a specific bean factory contains a local bean instance with the given name.
	 * <p>Use BeanFactory's {@code containsBean} for general checks whether the
	 * factory knows about a bean with a given name (whether manually registered singleton
	 * instance or created by bean definition), also checking ancestor factories.
	 * <p><b>NOTE:</b> This lookup method is not aware of FactoryBean prefixes or aliases.
	 * You need to resolve the canonical bean name first before checking the singleton status.
	 * @param beanName the name of the bean to look for
	 * @return if this bean factory contains a singleton instance with the given name
	 * @see #registerSingleton
	 * @see org.springframework.beans.factory.ListableBeanFactory#containsBeanDefinition
	 * @see org.springframework.beans.factory.BeanFactory#containsBean
	 *
	 * <p><b>中文说明：</b>检查注册表中是否包含给定名称的单例实例。
	 * 仅检查已实例化的单例，未实例化的 Bean 定义返回 {@code false}。
	 * 若需检查 Bean 定义是否存在，使用 {@code containsBeanDefinition}；
	 * 若需通用检查（包括别名和父容器），使用 {@code containsBean}。
	 */
	boolean containsSingleton(String beanName);

	/**
	 * Return the names of singleton beans registered in this registry.
	 * <p>Only checks already instantiated singletons; does not return names
	 * for singleton bean definitions which have not been instantiated yet.
	 * <p>The main purpose of this method is to check manually registered singletons
	 * (see {@link #registerSingleton}). Can also be used to check which singletons
	 * defined by a bean definition have already been created.
	 * @return the list of names as a String array (never {@code null})
	 * @see #registerSingleton
	 * @see org.springframework.beans.factory.support.BeanDefinitionRegistry#getBeanDefinitionNames
	 * @see org.springframework.beans.factory.ListableBeanFactory#getBeanDefinitionNames
	 *
	 * <p><b>中文说明：</b>返回注册表中所有已实例化单例 Bean 的名称数组。
	 * 不包含尚未实例化的单例 Bean 定义对应的名称。
	 */
	String[] getSingletonNames();

	/**
	 * Return the number of singleton beans registered in this registry.
	 * <p>Only checks already instantiated singletons; does not count
	 * singleton bean definitions which have not been instantiated yet.
	 * <p>The main purpose of this method is to check manually registered singletons
	 * (see {@link #registerSingleton}). Can also be used to count the number of
	 * singletons defined by a bean definition that have already been created.
	 * @return the number of singleton beans
	 * @see #registerSingleton
	 * @see org.springframework.beans.factory.support.BeanDefinitionRegistry#getBeanDefinitionCount
	 * @see org.springframework.beans.factory.ListableBeanFactory#getBeanDefinitionCount
	 *
	 * <p><b>中文说明：</b>返回注册表中已实例化的单例 Bean 数量。
	 * 不计入尚未实例化的单例 Bean 定义。
	 */
	int getSingletonCount();

	/**
	 * Return the singleton mutex used by this registry (for external collaborators).
	 * @return the mutex object (never {@code null})
	 * @since 4.2
	 * @deprecated as of 6.2, in favor of lenient singleton locking
	 * (with this method returning an arbitrary object to lock on)
	 *
	 * <p><b>中文说明：</b>返回此注册表使用的单例互斥锁对象，供外部协作方使用。
	 * 自 Spring 6.2 起已废弃，推荐使用宽松的单例锁定策略。
	 */
	@Deprecated(since = "6.2")
	Object getSingletonMutex();

}
