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
import org.springframework.beans.MutablePropertyValues;
import org.springframework.core.AttributeAccessor;
import org.springframework.core.ResolvableType;

/**
 * A BeanDefinition describes a bean instance, which has property values,
 * constructor argument values, and further information supplied by
 * concrete implementations.
 *
 * <p>This is just a minimal interface: The main intention is to allow a
 * {@link BeanFactoryPostProcessor} to introspect and modify property values
 * and other bean metadata.
 *
 * @author Juergen Hoeller
 * @author Rob Harrop
 * @since 19.03.2004
 * @see ConfigurableListableBeanFactory#getBeanDefinition
 * @see org.springframework.beans.factory.support.RootBeanDefinition
 * @see org.springframework.beans.factory.support.ChildBeanDefinition
 *
 * <h3>中文说明</h3>
 * Bean 定义接口，描述了一个 Bean 实例的元数据信息。
 * <p>Spring 容器根据 BeanDefinition 来创建和配置 Bean 实例。
 * 它包含了 Bean 的类名、作用域、构造参数、属性值、初始化/销毁方法等核心配置。
 * <p>核心职责：
 * <ul>
 *   <li>存储 Bean 的类名、作用域、懒加载等基础配置</li>
 *   <li>描述构造器参数和属性注入信息</li>
 *   <li>定义 Bean 的依赖关系、自动装配策略和生命周期回调方法</li>
 *   <li>作为 BeanFactoryPostProcessor 修改 Bean 配置的入口</li>
 * </ul>
 * <p>继承关系：BeanDefinition &larr; RootBeanDefinition / GenericBeanDefinition
 * <p>实现此接口的类有 RootBeanDefinition、GenericBeanDefinition、ChildBeanDefinition 等。
 */
public interface BeanDefinition extends AttributeAccessor, BeanMetadataElement {

	/**
	 * 作用域常量：单例模式。整个 IoC 容器中只存在一个共享实例。
	 * @see #setScope
	 * @see ConfigurableBeanFactory#SCOPE_SINGLETON
	 */
	String SCOPE_SINGLETON = ConfigurableBeanFactory.SCOPE_SINGLETON;

	/**
	 * 作用域常量：原型模式。每次请求都会创建一个新的独立实例。
	 * @see #setScope
	 * @see ConfigurableBeanFactory#SCOPE_PROTOTYPE
	 */
	String SCOPE_PROTOTYPE = ConfigurableBeanFactory.SCOPE_PROTOTYPE;


	/**
	 * 角色提示：应用程序级 Bean。通常是用户自定义的业务 Bean。
	 */
	int ROLE_APPLICATION = 0;

	/**
	 * 角色提示：辅助配置级 Bean。通常是大型配置的一部分（如外部 ComponentDefinition）。
	 * 重要程度低于应用级 Bean，但在查看特定组件配置时有用。
	 */
	int ROLE_SUPPORT = 1;

	/**
	 * 角色提示：基础设施级 Bean。完全属于 Spring 框架内部使用，与终端用户无关。
	 * 例如：AutowiredAnnotationBeanPostProcessor、CommonAnnotationBeanPostProcessor 等。
	 */
	int ROLE_INFRASTRUCTURE = 2;


	// Modifiable attributes

	/**
	 * Set the name of the parent definition of this bean definition, if any.
	 */
	void setParentName(@Nullable String parentName);

	/**
	 * Return the name of the parent definition of this bean definition, if any.
	 */
	@Nullable String getParentName();

	/**
	 * Specify the bean class name of this bean definition.
	 * <p>The class name can be modified during bean factory post-processing,
	 * typically replacing the original class name with a parsed variant of it.
	 * @see #setParentName
	 * @see #setFactoryBeanName
	 * @see #setFactoryMethodName
	 *
	 * <p><b>中文说明：</b>设置 Bean 的全限定类名。
	 * 在 BeanFactory 后处理阶段可被修改，通常用于将原始类名替换为解析后的变体。
	 */
	void setBeanClassName(@Nullable String beanClassName);

	/**
	 * Return the current bean class name of this bean definition.
	 * <p>Note that this does not have to be the actual class name used at runtime, in
	 * case of a child definition overriding/inheriting the class name from its parent.
	 * Also, this may just be the class that a factory method is called on, or it may
	 * even be empty in case of a factory bean reference that a method is called on.
	 * Hence, do <i>not</i> consider this to be the definitive bean type at runtime but
	 * rather only use it for parsing purposes at the individual bean definition level.
	 * @see #getParentName()
	 * @see #getFactoryBeanName()
	 * @see #getFactoryMethodName()
	 *
	 * <p><b>中文说明：</b>返回 Bean 的当前类名。
	 * 注意：此返回值不一定是运行时的实际类名，子定义可能从父定义继承/覆盖类名。
	 * 仅在 BeanDefinition 解析阶段有意义，不要将其视为运行时的最终类型。
	 */
	@Nullable String getBeanClassName();

	/**
	 * Override the target scope of this bean, specifying a new scope name.
	 * @see #SCOPE_SINGLETON
	 * @see #SCOPE_PROTOTYPE
	 *
	 * <p><b>中文说明：</b>设置该 Bean 的作用域名称。
	 * 常用值：singleton（单例）、prototype（原型），Web 环境还支持 request、session 等。
	 */
	void setScope(@Nullable String scope);

	/**
	 * Return the name of the current target scope for this bean,
	 * or {@code null} if not known yet.
	 *
	 * <p><b>中文说明：</b>返回该 Bean 的作用域名称，尚未确定时返回 null。
	 */
	@Nullable String getScope();

	/**
	 * Set whether this bean should be lazily initialized.
	 * <p>If {@code false}, the bean will get instantiated on startup by bean
	 * factories that perform eager initialization of singletons.
	 *
	 * <p><b>中文说明：</b>设置该 Bean 是否延迟初始化。
	 * 设为 true 时，Bean 将在首次请求时才创建（而非容器启动时），仅对单例 Bean 有效。
	 */
	void setLazyInit(boolean lazyInit);

	/**
	 * Return whether this bean should be lazily initialized, i.e. not
	 * eagerly instantiated on startup. Only applicable to a singleton bean.
	 *
	 * <p><b>中文说明：</b>返回该 Bean 是否为延迟初始化。仅对单例 Bean 有意义。
	 */
	boolean isLazyInit();

	/**
	 * Set the names of the beans that this bean depends on being initialized.
	 * The bean factory will guarantee that these beans get initialized first.
	 * <p>Note that dependencies are normally expressed through bean properties or
	 * constructor arguments. This property should just be necessary for other kinds
	 * of dependencies like statics (*ugh*) or database preparation on startup.
	 *
	 * <p><b>中文说明：</b>设置该 Bean 依赖的其他 Bean 名称列表。
	 * 容器会保证这些依赖 Bean 先于当前 Bean 完成初始化。
	 * 通常依赖通过属性注入或构造器参数表达，此属性仅用于非标准依赖（如静态初始化、数据库准备等）。
	 */
	void setDependsOn(String @Nullable ... dependsOn);

	/**
	 * Return the bean names that this bean depends on.
	 *
	 * <p><b>中文说明：</b>返回该 Bean 依赖的其他 Bean 名称数组。
	 */
	String @Nullable [] getDependsOn();

	/**
	 * Set whether this bean is a candidate for getting autowired into some other bean.
	 * <p>Note that this flag is designed to only affect type-based autowiring.
	 * It does not affect explicit references by name, which will get resolved even
	 * if the specified bean is not marked as an autowire candidate. As a consequence,
	 * autowiring by name will nevertheless inject a bean if the name matches.
	 *
	 * <p><b>中文说明：</b>设置该 Bean 是否可作为自动装配的候选者。
	 * 此标志仅影响基于类型的自动装配（byType），不影响按名称的显式引用。
	 * 设为 false 可以将该 Bean 从类型自动装配的候选列表中排除。
	 */
	void setAutowireCandidate(boolean autowireCandidate);

	/**
	 * Return whether this bean is a candidate for getting autowired into some other bean.
	 *
	 * <p><b>中文说明：</b>返回该 Bean 是否为自动装配的候选者。
	 */
	boolean isAutowireCandidate();

	/**
	 * Set whether this bean is a primary autowire candidate.
	 * <p>If this value is {@code true} for exactly one bean among multiple
	 * matching candidates, it will serve as a tie-breaker.
	 * @see #setFallback
	 *
	 * <p><b>中文说明：</b>设置该 Bean 是否为首选的自动装配候选者。
	 * 当存在多个类型匹配的候选 Bean 时，标记为 primary 的 Bean 将被优先选择（打破平局）。
	 */
	void setPrimary(boolean primary);

	/**
	 * Return whether this bean is a primary autowire candidate.
	 *
	 * <p><b>中文说明：</b>返回该 Bean 是否为首选的自动装配候选者。
	 */
	boolean isPrimary();

	/**
	 * Set whether this bean is a fallback autowire candidate.
	 * <p>If this value is {@code true} for all beans but one among multiple
	 * matching candidates, the remaining bean will be selected.
	 * @since 6.2
	 * @see #setPrimary
	 *
	 * <p><b>中文说明：</b>设置该 Bean 是否为兜底的自动装配候选者。
	 * 当多个匹配候选者中仅有一个未标记为 fallback 时，该 Bean 将被选中。
	 * 与 primary 互为补充：primary 是"优先选我"，fallback 是"实在没得选才选我"。
	 */
	void setFallback(boolean fallback);

	/**
	 * Return whether this bean is a fallback autowire candidate.
	 * @since 6.2
	 *
	 * <p><b>中文说明：</b>返回该 Bean 是否为兜底的自动装配候选者。
	 */
	boolean isFallback();

	/**
	 * Specify the factory bean to use, if any.
	 * This is the name of the bean to call the specified factory method on.
	 * <p>A factory bean name is only necessary for instance-based factory methods.
	 * For static factory methods, the method will be derived from the bean class.
	 * @see #setFactoryMethodName
	 * @see #setBeanClassName
	 *
	 * <p><b>中文说明：</b>设置工厂 Bean 的名称（用于实例工厂方法模式）。
	 * 工厂方法将在此指定的 Bean 上调用。对于静态工厂方法，无需设置此项。
	 */
	void setFactoryBeanName(@Nullable String factoryBeanName);

	/**
	 * Return the factory bean name, if any.
	 * <p>This will be {@code null} for static factory methods which will
	 * be derived from the bean class instead.
	 * @see #getFactoryMethodName()
	 * @see #getBeanClassName()
	 *
	 * <p><b>中文说明：</b>返回工厂 Bean 的名称。静态工厂方法时返回 null。
	 */
	@Nullable String getFactoryBeanName();

	/**
	 * Specify a factory method, if any. This method will be invoked with
	 * constructor arguments, or with no arguments if none are specified.
	 * The method will be invoked on the specified factory bean, if any,
	 * or otherwise as a static method on the local bean class.
	 * @see #setFactoryBeanName
	 * @see #setBeanClassName
	 *
	 * <p><b>中文说明：</b>设置工厂方法名称。
	 * 该方法将在工厂 Bean（若已指定）上或本地 Bean 类的静态方法上调用。
	 * 配合构造器参数使用，若无参数则以无参方式调用。
	 */
	void setFactoryMethodName(@Nullable String factoryMethodName);

	/**
	 * Return a factory method, if any.
	 * @see #getFactoryBeanName()
	 * @see #getBeanClassName()
	 *
	 * <p><b>中文说明：</b>返回工厂方法名称，无工厂方法时返回 null。
	 */
	@Nullable String getFactoryMethodName();

	/**
	 * Return the constructor argument values for this bean.
	 * <p>The returned instance can be modified during bean factory post-processing.
	 * @return the ConstructorArgumentValues object (never {@code null})
	 *
	 * <p><b>中文说明：</b>返回该 Bean 的构造器参数值集合。
	 * 返回的实例可在 BeanFactory 后处理阶段被修改，用于动态调整构造参数。
	 * @return 构造器参数值对象，不会返回 null
	 */
	ConstructorArgumentValues getConstructorArgumentValues();

	/**
	 * Return if there are constructor argument values defined for this bean.
	 * @since 5.0.2
	 * @see #getConstructorArgumentValues()
	 *
	 * <p><b>中文说明：</b>判断是否定义了构造器参数。快速检查方法，避免获取完整参数对象。
	 */
	default boolean hasConstructorArgumentValues() {
		return !getConstructorArgumentValues().isEmpty();
	}

	/**
	 * Return the property values to be applied to a new instance of the bean.
	 * <p>The returned instance can be modified during bean factory post-processing.
	 * @return the MutablePropertyValues object (never {@code null})
	 *
	 * <p><b>中文说明：</b>返回要注入到新 Bean 实例的属性值集合（Setter 注入）。
	 * 返回的实例可在 BeanFactory 后处理阶段被修改。
	 * @return 可变属性值对象，不会返回 null
	 */
	MutablePropertyValues getPropertyValues();

	/**
	 * Return if there are property values defined for this bean.
	 * @since 5.0.2
	 * @see #getPropertyValues()
	 *
	 * <p><b>中文说明：</b>判断是否定义了属性注入值。快速检查方法。
	 */
	default boolean hasPropertyValues() {
		return !getPropertyValues().isEmpty();
	}

	/**
	 * Set the name of the initializer method.
	 * @since 5.1
	 *
	 * <p><b>中文说明：</b>设置 Bean 的初始化方法名称。
	 * 该方法将在 Bean 属性赋值完成后、BeanPostProcessor 后处理之前调用。
	 */
	void setInitMethodName(@Nullable String initMethodName);

	/**
	 * Return the name of the initializer method.
	 * @since 5.1
	 */
	@Nullable String getInitMethodName();

	/**
	 * Set the name of the destroy method.
	 * @since 5.1
	 *
	 * <p><b>中文说明：</b>设置 Bean 的销毁方法名称。
	 * 该方法将在容器关闭时、DisposableBean.destroy() 之后调用。
	 */
	void setDestroyMethodName(@Nullable String destroyMethodName);

	/**
	 * Return the name of the destroy method.
	 * @since 5.1
	 */
	@Nullable String getDestroyMethodName();

	/**
	 * Set the role hint for this {@code BeanDefinition}. The role hint
	 * provides the frameworks as well as tools an indication of
	 * the role and importance of a particular {@code BeanDefinition}.
	 * @since 5.1
	 * @see #ROLE_APPLICATION
	 * @see #ROLE_SUPPORT
	 * @see #ROLE_INFRASTRUCTURE
	 *
	 * <p><b>中文说明：</b>设置该 BeanDefinition 的角色提示。
	 * 角色用于标识 Bean 的重要程度，供框架内部和开发工具使用。
	 */
	void setRole(int role);

	/**
	 * Get the role hint for this {@code BeanDefinition}. The role hint
	 * provides the frameworks as well as tools an indication of
	 * the role and importance of a particular {@code BeanDefinition}.
	 * @see #ROLE_APPLICATION
	 * @see #ROLE_SUPPORT
	 * @see #ROLE_INFRASTRUCTURE
	 *
	 * <p><b>中文说明：</b>返回该 BeanDefinition 的角色提示。
	 */
	int getRole();

	/**
	 * Set a human-readable description of this bean definition.
	 * @since 5.1
	 *
	 * <p><b>中文说明：</b>设置该 BeanDefinition 的可读描述信息，便于调试和问题排查。
	 */
	void setDescription(@Nullable String description);

	/**
	 * Return a human-readable description of this bean definition.
	 *
	 * <p><b>中文说明：</b>返回该 BeanDefinition 的可读描述信息。
	 */
	@Nullable String getDescription();


	// Read-only attributes

	/**
	 * Return a resolvable type for this bean definition,
	 * based on the bean class or other specific metadata.
	 * <p>This is typically fully resolved on a runtime-merged bean definition
	 * but not necessarily on a configuration-time definition instance.
	 * @return the resolvable type (potentially {@link ResolvableType#NONE})
	 * @since 5.2
	 * @see ConfigurableBeanFactory#getMergedBeanDefinition
	 *
	 * <p><b>中文说明：</b>返回该 BeanDefinition 的可解析类型（ResolvableType）。
	 * 在运行时合并后的 BeanDefinition 中通常已完全解析，但配置阶段的定义可能尚未解析。
	 * 支持泛型类型信息的获取。
	 */
	ResolvableType getResolvableType();

	/**
	 * Return whether this a <b>Singleton</b>, with a single, shared instance
	 * returned on all calls.
	 * @see #SCOPE_SINGLETON
	 *
	 * <p><b>中文说明：</b>返回该 Bean 是否为单例作用域。所有请求返回同一个共享实例。
	 */
	boolean isSingleton();

	/**
	 * Return whether this a <b>Prototype</b>, with an independent instance
	 * returned for each call.
	 * @since 3.0
	 * @see #SCOPE_PROTOTYPE
	 *
	 * <p><b>中文说明：</b>返回该 Bean 是否为原型作用域。每次请求返回一个全新的独立实例。
	 */
	boolean isPrototype();

	/**
	 * Return whether this bean is "abstract", that is, not meant to be instantiated
	 * itself but rather just serving as parent for concrete child bean definitions.
	 *
	 * <p><b>中文说明：</b>返回该 Bean 是否为抽象定义。
	 * 抽象 Bean 不能被直接实例化，仅作为子 BeanDefinition 的模板使用。
	 */
	boolean isAbstract();

	/**
	 * Return a description of the resource that this bean definition
	 * came from (for the purpose of showing context in case of errors).
	 *
	 * <p><b>中文说明：</b>返回该 BeanDefinition 来源的资源描述（如 XML 文件路径），
	 * 用于在出错时提供上下文信息，便于定位问题。
	 */
	@Nullable String getResourceDescription();

	/**
	 * Return the originating BeanDefinition, or {@code null} if none.
	 * <p>Allows for retrieving the decorated bean definition, if any.
	 * <p>Note that this method returns the immediate originator. Iterate through the
	 * originator chain to find the original BeanDefinition as defined by the user.
	 *
	 * <p><b>中文说明：</b>返回被装饰前的原始 BeanDefinition。
	 * 若 BeanDefinition 被 BeanDefinitionDecorator 装饰过，此方法返回装饰前的定义。
	 * 可沿 originator 链追溯到用户最初定义的 BeanDefinition。
	 */
	@Nullable BeanDefinition getOriginatingBeanDefinition();

}
