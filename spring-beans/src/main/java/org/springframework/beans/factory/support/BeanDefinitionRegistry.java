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

package org.springframework.beans.factory.support;

import org.springframework.beans.factory.BeanDefinitionStoreException;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.core.AliasRegistry;

/**
 * Interface for registries that hold bean definitions, for example RootBeanDefinition
 * and ChildBeanDefinition instances. Typically implemented by BeanFactories that
 * internally work with the AbstractBeanDefinition hierarchy.
 *
 * <p>This is the only interface in Spring's bean factory packages that encapsulates
 * <i>registration</i> of bean definitions. The standard BeanFactory interfaces
 * only cover access to a <i>fully configured factory instance</i>.
 *
 * <p>Spring's bean definition readers expect to work on an implementation of this
 * interface. Known implementors within the Spring core are DefaultListableBeanFactory
 * and GenericApplicationContext.
 *
 * @author Juergen Hoeller
 * @since 26.11.2003
 * @see org.springframework.beans.factory.config.BeanDefinition
 * @see AbstractBeanDefinition
 * @see RootBeanDefinition
 * @see ChildBeanDefinition
 * @see DefaultListableBeanFactory
 * @see org.springframework.context.support.GenericApplicationContext
 * @see org.springframework.beans.factory.xml.XmlBeanDefinitionReader
 *
 * <p><b>中文说明：</b>
 * Bean 定义注册表接口，是 Spring IoC 容器中最核心的接口之一。
 * 用于注册、移除和查询 BeanDefinition（Bean 定义）。
 * 这是 Spring Bean 工厂包中唯一封装了 Bean 定义 <i>注册</i> 功能的接口，
 * 而标准的 BeanFactory 接口仅覆盖对已配置工厂实例的访问。
 * 继承自 {@link org.springframework.core.AliasRegistry}，因此同时具备别名管理能力。
 * 核心实现类包括 {@code DefaultListableBeanFactory} 和 {@code GenericApplicationContext}。
 * Spring 的 Bean 定义读取器（如 {@code XmlBeanDefinitionReader}）依赖此接口来注册解析出的 Bean 定义。
 */
public interface BeanDefinitionRegistry extends AliasRegistry {

	/**
	 * Register a new bean definition with this registry.
	 * Must support RootBeanDefinition and ChildBeanDefinition.
	 * @param beanName the name of the bean instance to register
	 * @param beanDefinition definition of the bean instance to register
	 * @throws BeanDefinitionStoreException if the BeanDefinition is invalid
	 * @throws BeanDefinitionOverrideException if there is already a BeanDefinition
	 * for the specified bean name and we are not allowed to override it
	 * @see GenericBeanDefinition
	 * @see RootBeanDefinition
	 * @see ChildBeanDefinition
	 *
	 * <p><b>中文说明：</b>向注册表注册一个新的 Bean 定义。
	 * 必须支持 {@code RootBeanDefinition} 和 {@code ChildBeanDefinition}。
	 * 如果 Bean 定义无效则抛出 {@code BeanDefinitionStoreException}；
	 * 如果同名 Bean 定义已存在且不允许覆盖，则抛出 {@code BeanDefinitionOverrideException}。
	 */
	void registerBeanDefinition(String beanName, BeanDefinition beanDefinition)
			throws BeanDefinitionStoreException;

	/**
	 * Remove the BeanDefinition for the given name.
	 * @param beanName the name of the bean instance to register
	 * @throws NoSuchBeanDefinitionException if there is no such bean definition
	 *
	 * <p><b>中文说明：</b>移除给定名称的 Bean 定义。
	 * 如果该名称对应的 Bean 定义不存在，则抛出 {@code NoSuchBeanDefinitionException}。
	 */
	void removeBeanDefinition(String beanName) throws NoSuchBeanDefinitionException;

	/**
	 * Return the BeanDefinition for the given bean name.
	 * @param beanName name of the bean to find a definition for
	 * @return the BeanDefinition for the given name (never {@code null})
	 * @throws NoSuchBeanDefinitionException if there is no such bean definition
	 *
	 * <p><b>中文说明：</b>返回给定名称对应的 Bean 定义，结果不为 {@code null}。
	 * 如果该名称对应的 Bean 定义不存在，则抛出 {@code NoSuchBeanDefinitionException}。
	 */
	BeanDefinition getBeanDefinition(String beanName) throws NoSuchBeanDefinitionException;

	/**
	 * Check if this registry contains a bean definition with the given name.
	 * @param beanName the name of the bean to look for
	 * @return if this registry contains a bean definition with the given name
	 *
	 * <p><b>中文说明：</b>检查注册表中是否包含给定名称的 Bean 定义。
	 */
	boolean containsBeanDefinition(String beanName);

	/**
	 * Return the names of all beans defined in this registry.
	 * @return the names of all beans defined in this registry,
	 * or an empty array if none defined
	 *
	 * <p><b>中文说明：</b>返回注册表中所有已定义的 Bean 名称。
	 * 如果没有任何 Bean 定义，返回空数组。
	 */
	String[] getBeanDefinitionNames();

	/**
	 * Return the number of beans defined in the registry.
	 * @return the number of beans defined in the registry
	 *
	 * <p><b>中文说明：</b>返回注册表中已定义的 Bean 数量。
	 */
	int getBeanDefinitionCount();

	/**
	 * Determine whether the bean definition for the given name is overridable,
	 * i.e. whether {@link #registerBeanDefinition} would successfully return
	 * against an existing definition of the same name.
	 * <p>The default implementation returns {@code true}.
	 * @param beanName the name to check
	 * @return whether the definition for the given bean name is overridable
	 * @since 6.1
	 *
	 * <p><b>中文说明：</b>判断给定名称的 Bean 定义是否允许被覆盖。
	 * 即调用 {@link #registerBeanDefinition} 注册同名 Bean 定义时是否能成功。
	 * 默认实现返回 {@code true}。
	 */
	default boolean isBeanDefinitionOverridable(String beanName) {
		return true;
	}

	/**
	 * Determine whether the given bean name is already in use within this registry,
	 * i.e. whether there is a local bean or alias registered under this name.
	 * @param beanName the name to check
	 * @return whether the given bean name is already in use
	 *
	 * <p><b>中文说明：</b>判断给定的 Bean 名称是否已被占用。
	 * 即检查该名称下是否有本地 Bean 或别名被注册。
	 */
	boolean isBeanNameInUse(String beanName);

}
