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

package org.springframework.core;

/**
 * Common interface for managing aliases. Serves as a super-interface for
 * {@link org.springframework.beans.factory.support.BeanDefinitionRegistry}.
 *
 * <p><b>中文说明：</b>
 * 别名注册表接口，用于管理 Bean 名称的别名。
 * 它是 {@link org.springframework.beans.factory.support.BeanDefinitionRegistry} 的父接口，
 * 提供了为已注册的名称添加、移除和查询别名的基础能力。
 * Spring 中 {@code DefaultListableBeanFactory} 等容器同时实现了别名管理和 Bean 定义注册功能。
 *
 * @author Juergen Hoeller
 * @since 2.5.2
 */
public interface AliasRegistry {

	/**
	 * Given a name, register an alias for it.
	 * @param name the canonical name
	 * @param alias the alias to be registered
	 * @throws IllegalStateException if the alias is already in use
	 * and may not be overridden
	 *
	 * <p><b>中文说明：</b>为指定的规范名称注册一个别名。
	 * 如果该别名已被占用且不允许覆盖，则抛出 {@code IllegalStateException}。
	 */
	void registerAlias(String name, String alias);

	/**
	 * Remove the specified alias from this registry.
	 * @param alias the alias to remove
	 * @throws IllegalStateException if no such alias was found
	 *
	 * <p><b>中文说明：</b>从注册表中移除指定的别名。
	 * 如果该别名不存在，则抛出 {@code IllegalStateException}。
	 */
	void removeAlias(String alias);

	/**
	 * Determine whether the given name is defined as an alias
	 * (as opposed to the name of an actually registered component).
	 * @param name the name to check
	 * @return whether the given name is an alias
	 *
	 * <p><b>中文说明：</b>判断给定的名称是否为别名（而非实际注册组件的名称）。
	 */
	boolean isAlias(String name);

	/**
	 * Return the aliases for the given name, if defined.
	 * @param name the name to check for aliases
	 * @return the aliases, or an empty array if none
	 *
	 * <p><b>中文说明：</b>返回给定名称对应的所有别名。
	 * 如果没有别名，则返回空数组。
	 */
	String[] getAliases(String name);

}
