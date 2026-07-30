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

import org.jspecify.annotations.Nullable;

import org.springframework.beans.BeanMetadataElement;
import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.util.Assert;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;

/**
 * Holder for a BeanDefinition with name and aliases.
 * Can be registered as a placeholder for an inner bean.
 *
 * <p>Can also be used for programmatic registration of inner bean
 * definitions. If you don't care about BeanNameAware and the like,
 * registering RootBeanDefinition or ChildBeanDefinition is good enough.
 *
 * <p><b>【中文说明】</b>BeanDefinition 的包装类，把 BeanDefinition + 名称 + 别名打包在一起。
 *
 * <p>作用：注册 BeanDefinition 时，需要同时传递定义、名称、别名三样东西。
 * 用 BeanDefinitionHolder 包装后，一次传递搞定，方便注册。
 *
 * <p>使用场景：
 * <ul>
 *   <li>组件扫描（{@code ClassPathBeanDefinitionScanner.doScan()}）扫描到 @Component 类时，
 *       创建 BeanDefinitionHolder 打包后统一注册</li>
 *   <li>内部 Bean（inner bean）的占位符</li>
 *   <li>XML 解析时，将解析结果打包传递</li>
 * </ul>
 *
 * @author Juergen Hoeller
 * @since 1.0.2
 * @see org.springframework.beans.factory.BeanNameAware
 * @see org.springframework.beans.factory.support.RootBeanDefinition
 * @see org.springframework.beans.factory.support.ChildBeanDefinition
 */
public class BeanDefinitionHolder implements BeanMetadataElement {

	/** Bean 定义（包含类名、作用域、属性等元数据） */
	private final BeanDefinition beanDefinition;

	/** Bean 名称（如 "userService"） */
	private final String beanName;

	/** Bean 别名（如 {"userSvc", "user"}，可以没有别名） */
	private final String @Nullable [] aliases;


	/**
	 * Create a new BeanDefinitionHolder.
	 * @param beanDefinition the BeanDefinition to wrap
	 * @param beanName the name of the bean, as specified for the bean definition
	 *
	 * <p><b>【中文说明】</b>构造方法，只有定义和名称，没有别名。
	 */
	public BeanDefinitionHolder(BeanDefinition beanDefinition, String beanName) {
		this(beanDefinition, beanName, null);
	}

	/**
	 * Create a new BeanDefinitionHolder.
	 * @param beanDefinition the BeanDefinition to wrap
	 * @param beanName the name of the bean, as specified for the bean definition
	 * @param aliases alias names for the bean, or {@code null} if none
	 *
	 * <p><b>【中文说明】</b>完整构造方法，包含定义、名称、别名。
	 * 组件扫描时通常用这个构造方法，把扫描结果打包。
	 */
	public BeanDefinitionHolder(BeanDefinition beanDefinition, String beanName, String @Nullable [] aliases) {
		Assert.notNull(beanDefinition, "BeanDefinition must not be null");
		Assert.notNull(beanName, "Bean name must not be null");
		this.beanDefinition = beanDefinition;
		this.beanName = beanName;
		this.aliases = aliases;
	}

	/**
	 * Copy constructor: Create a new BeanDefinitionHolder with the
	 * same contents as the given BeanDefinitionHolder instance.
	 * <p>Note: The wrapped BeanDefinition reference is taken as-is;
	 * it is {@code not} deeply copied.
	 *
	 * <p><b>【中文说明】</b>拷贝构造方法，浅拷贝（只复制引用，不复制 BeanDefinition 本身）。
	 *
	 * @param beanDefinitionHolder the BeanDefinitionHolder to copy
	 */
	public BeanDefinitionHolder(BeanDefinitionHolder beanDefinitionHolder) {
		Assert.notNull(beanDefinitionHolder, "BeanDefinitionHolder must not be null");
		this.beanDefinition = beanDefinitionHolder.getBeanDefinition();
		this.beanName = beanDefinitionHolder.getBeanName();
		this.aliases = beanDefinitionHolder.getAliases();
	}


	/**
	 * Return the wrapped BeanDefinition.
	 *
	 * <p><b>【中文说明】</b>返回包装的 BeanDefinition。
	 */
	public BeanDefinition getBeanDefinition() {
		return this.beanDefinition;
	}

	/**
	 * Return the primary name of the bean, as specified for the bean definition.
	 *
	 * <p><b>【中文说明】</b>返回 Bean 的主名称（如 "userService"）。
	 */
	public String getBeanName() {
		return this.beanName;
	}

	/**
	 * Return the alias names for the bean, as specified directly for the bean definition.
	 * @return the array of alias names, or {@code null} if none
	 *
	 * <p><b>【中文说明】</b>返回 Bean 的别名数组。没有别名则返回 null。
	 */
	public String @Nullable [] getAliases() {
		return this.aliases;
	}

	/**
	 * Expose the bean definition's source object.
	 *
	 * <p><b>【中文说明】</b>返回 BeanDefinition 的来源对象（如 XML 文件、注解类等）。
	 * @see BeanDefinition#getSource()
	 */
	@Override
	public @Nullable Object getSource() {
		return this.beanDefinition.getSource();
	}

	/**
	 * Determine whether the given candidate name matches the bean name
	 * or the aliases stored in this bean definition.
	 *
	 * <p><b>【中文说明】</b>判断给定名称是否匹配这个 Bean 的名称或别名。
	 * 匹配规则：名称等于 beanName，或等于转换后的 beanName（去掉 & 前缀），或在别名中。
	 */
	public boolean matchesName(@Nullable String candidateName) {
		return (candidateName != null && (candidateName.equals(this.beanName) ||
				candidateName.equals(BeanFactoryUtils.transformedBeanName(this.beanName)) ||
				ObjectUtils.containsElement(this.aliases, candidateName)));
	}


	/**
	 * Return a friendly, short description for the bean, stating name and aliases.
	 *
	 * <p><b>【中文说明】</b>返回简短描述（如 "Bean definition with name 'userService' and aliases [userSvc]"）。
	 * @see #getBeanName()
	 * @see #getAliases()
	 */
	public String getShortDescription() {
		if (this.aliases == null) {
			return "Bean definition with name '" + this.beanName + "'";
		}
		return "Bean definition with name '" + this.beanName + "' and aliases [" + StringUtils.arrayToCommaDelimitedString(this.aliases) + ']';
	}

	/**
	 * Return a long description for the bean, including name and aliases
	 * as well as a description of the contained {@link BeanDefinition}.
	 *
	 * <p><b>【中文说明】</b>返回详细描述，包含名称、别名和 BeanDefinition 的详细信息。
	 * @see #getShortDescription()
	 * @see #getBeanDefinition()
	 */
	public String getLongDescription() {
		return getShortDescription() + ": " + this.beanDefinition;
	}

	/**
	 * This implementation returns the long description. Can be overridden
	 * to return the short description or any kind of custom description instead.
	 *
	 * <p><b>【中文说明】</b>toString 默认返回长描述。
	 * @see #getLongDescription()
	 * @see #getShortDescription()
	 */
	@Override
	public String toString() {
		return getLongDescription();
	}


	@Override
	public boolean equals(@Nullable Object other) {
		return (this == other || (other instanceof BeanDefinitionHolder that &&
				this.beanDefinition.equals(that.beanDefinition) &&
				this.beanName.equals(that.beanName) &&
				ObjectUtils.nullSafeEquals(this.aliases, that.aliases)));
	}

	@Override
	public int hashCode() {
		return ObjectUtils.nullSafeHash(this.beanDefinition, this.beanName, this.aliases);
	}

}
