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

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import org.springframework.beans.MutablePropertyValues;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanDefinitionHolder;
import org.springframework.beans.factory.config.ConstructorArgumentValues;
import org.springframework.core.ResolvableType;
import org.springframework.util.Assert;

/**
 * A root bean definition represents the <b>merged bean definition at runtime</b>
 * that backs a specific bean in a Spring BeanFactory. It might have been created
 * from multiple original bean definitions that inherit from each other, for example,
 * {@link GenericBeanDefinition GenericBeanDefinitions} from XML declarations.
 * A root bean definition is essentially the 'unified' bean definition view at runtime.
 *
 * <p>Root bean definitions may also be used for <b>registering individual bean
 * definitions in the configuration phase.</b> This is particularly applicable for
 * programmatic definitions derived from factory methods (for example, {@code @Bean} methods)
 * and instance suppliers (for example, lambda expressions) which come with extra type metadata
 * (see {@link #setTargetType(ResolvableType)}/{@link #setResolvedFactoryMethod(Method)}).
 *
 * <p>Note: The preferred choice for bean definitions derived from declarative sources
 * (for example, XML definitions) is the flexible {@link GenericBeanDefinition} variant.
 * GenericBeanDefinition comes with the advantage that it allows for dynamically
 * defining parent dependencies, not 'hard-coding' the role as a root bean definition,
 * even supporting parent relationship changes in the bean post-processor phase.
 *
 * <p><b>【中文说明】</b>合并后的最终版 BeanDefinition，是运行时创建 Bean 的完整蓝图。
 *
 * <p>BeanDefinition 家族：
 * <pre>
 * BeanDefinition（接口）
 *   └── AbstractBeanDefinition（抽象基类）
 *         ├── GenericBeanDefinition     ← 通用定义（你写代码时用的）
 *         └── RootBeanDefinition        ← 合并后的最终版 ⭐ 你在这里
 * </pre>
 *
 * <p>核心作用：
 * <ul>
 *   <li>子定义（GenericBeanDefinition）+ 父定义 → 合并成一个完整的 RootBeanDefinition</li>
 *   <li>创建 Bean 时，所有信息都从 RootBeanDefinition 中获取</li>
 *   <li>缓存合并结果，避免每次创建 Bean 都重新合并</li>
 * </ul>
 *
 * <p>使用场景：
 * <ul>
 *   <li>{@link AbstractBeanFactory#getMergedBeanDefinition()} 合并父子定义时创建</li>
 *   <li>{@link org.springframework.context.annotation.AnnotatedBeanDefinitionReader#register(Class...)}
 *       注册配置类时创建</li>
 *   <li>{@link org.springframework.context.annotation.ConfigurationClassPostProcessor}
 *       处理 @Bean 方法时创建</li>
 * </ul>
 *
 * @author Rod Johnson
 * @author Juergen Hoeller
 * @author Sam Brannen
 * @see GenericBeanDefinition
 * @see ChildBeanDefinition
 */
@SuppressWarnings("serial")
public class RootBeanDefinition extends AbstractBeanDefinition {

	/**
	 * 装饰后的 BeanDefinition（用于代理场景）。
	 * 作用：当一个 Bean 被另一个 Bean 装饰时，记录被装饰的原始定义。
	 */
	private @Nullable BeanDefinitionHolder decoratedDefinition;

	/**
	 * 用于 @Qualifier 注解的 AnnotatedElement。
	 * 作用：当 @Bean 方法标注了 @Qualifier 时，记录该元素用于解析限定符。
	 */
	private @Nullable AnnotatedElement qualifiedElement;

	/**
	 * 标记此 BeanDefinition 是否需要重新合并。
	 * 作用：当父定义被修改时，子定义的合并结果需要重新计算。
	 */
	volatile boolean stale;

	/**
	 * 是否允许缓存合并后的 BeanDefinition。
	 * 作用：控制是否可以缓存合并结果，某些场景下需要禁用缓存。
	 */
	boolean allowCaching = true;

	/**
	 * 工厂方法是否唯一（没有重载）。
	 * 作用：如果 @Bean 方法没有重载，可以直接按方法名查找；否则需要按参数匹配。
	 */
	boolean isFactoryMethodUnique;

	/**
	 * 目标类型（支持泛型的 ResolvableType）。
	 * 作用：记录 Bean 的目标类型，用于类型匹配和依赖解析。
	 */
	volatile @Nullable ResolvableType targetType;

	/**
	 * 已解析的目标 Class（缓存）。
	 * 作用：避免每次都通过 targetType.resolve() 解析，直接返回缓存的 Class 对象。
	 */
	volatile @Nullable Class<?> resolvedTargetType;

	/**
	 * 是否是 FactoryBean（缓存）。
	 * 作用：缓存 isFactoryBean 的判断结果，避免每次都检查。
	 */
	volatile @Nullable Boolean isFactoryBean;

	/**
	 * 工厂方法的返回类型（支持泛型）。
	 * 作用：缓存 @Bean 方法的返回类型，用于类型匹配。
	 */
	volatile @Nullable ResolvableType factoryMethodReturnType;

	/**
	 * 已解析的工厂方法（@Bean 方法）。
	 * 作用：缓存解析后的 Method 对象，避免每次都通过反射查找。
	 */
	volatile @Nullable Method factoryMethodToIntrospect;

	/**
	 * 已解析的销毁方法名称。
	 * 作用：缓存 @PreDestroy 或自定义 destroy-method 的名称。
	 */
	volatile @Nullable String resolvedDestroyMethodName;

	/** 构造器相关字段的公共锁 */
	final Object constructorArgumentLock = new Object();

	/**
	 * 已解析的构造器或工厂方法。
	 * 作用：缓存创建 Bean 时使用的构造器或工厂方法，避免重复解析。
	 */
	@Nullable Executable resolvedConstructorOrFactoryMethod;

	/**
	 * 构造器参数是否已解析。
	 * 作用：标记构造器参数是否已经完全解析（用于避免重复解析）。
	 */
	boolean constructorArgumentsResolved = false;

	/**
	 * 已完全解析的构造器参数。
	 * 作用：缓存解析后的构造器参数值，直接用于反射调用构造器。
	 */
	@Nullable Object @Nullable [] resolvedConstructorArguments;

	/**
	 * 部分准备好的构造器参数。
	 * 作用：缓存部分解析的构造器参数（某些参数可能还没解析）。
	 */
	@Nullable Object @Nullable [] preparedConstructorArguments;

	/** 后处理相关字段的公共锁 */
	final Object postProcessingLock = new Object();

	/**
	 * 是否已执行 MergedBeanDefinitionPostProcessor。
	 * 作用：标记 @Autowired 等元数据是否已解析（在 doCreateBean 的第二步执行）。
	 */
	boolean postProcessed = false;

	/**
	 * 是否已解析实例化前的后处理器。
	 * 作用：标记 postProcessBeforeInstantiation 是否已经执行过。
	 */
	volatile @Nullable Boolean beforeInstantiationResolved;

	/** 外部管理的配置成员（如 @Autowired 字段） */
	private @Nullable Set<Member> externallyManagedConfigMembers;

	/** 外部管理的初始化方法（如 @PostConstruct） */
	private @Nullable Set<String> externallyManagedInitMethods;

	/** 外部管理的销毁方法（如 @PreDestroy） */
	private @Nullable Set<String> externallyManagedDestroyMethods;


	/**
	 * Create a new RootBeanDefinition, to be configured through its bean
	 * properties and configuration methods.
	 *
	 * <p><b>【中文说明】</b>无参构造方法，创建空的 RootBeanDefinition。
	 * 通常用于 @Bean 方法注册的场景。
	 */
	public RootBeanDefinition() {
	}

	/**
	 * Create a new RootBeanDefinition for a singleton.
	 *
	 * <p><b>【中文说明】</b>通过 Class 对象创建 RootBeanDefinition。
	 * 最常用的构造方法，指定 Bean 的类。
	 */
	public RootBeanDefinition(@Nullable Class<?> beanClass) {
		setBeanClass(beanClass);
	}

	/**
	 * Create a new RootBeanDefinition for a singleton.
	 * @param beanType the type of bean to instantiate
	 * @since 6.0
	 * @see #setTargetType(ResolvableType)
	 * @deprecated as of 6.0.11, in favor of an extra {@link #setTargetType(ResolvableType)} call
	 */
	@Deprecated(since = "6.0.11")
	public RootBeanDefinition(@Nullable ResolvableType beanType) {
		setTargetType(beanType);
	}

	/**
	 * Create a new RootBeanDefinition for a singleton bean, constructing each instance
	 * through calling the given supplier (possibly a lambda or method reference).
	 * @param beanClass the class of the bean to instantiate
	 * @param instanceSupplier the supplier to construct a bean instance,
	 * as an alternative to a declaratively specified factory method
	 * @since 5.0
	 * @see #setInstanceSupplier
	 */
	public <T> RootBeanDefinition(@Nullable Class<T> beanClass, @Nullable Supplier<T> instanceSupplier) {
		setBeanClass(beanClass);
		setInstanceSupplier(instanceSupplier);
	}

	/**
	 * Create a new RootBeanDefinition for a scoped bean, constructing each instance
	 * through calling the given supplier (possibly a lambda or method reference).
	 * @param beanClass the class of the bean to instantiate
	 * @param scope the name of the corresponding scope
	 * @param instanceSupplier the supplier to construct a bean instance,
	 * as an alternative to a declaratively specified factory method
	 * @since 5.0
	 * @see #setInstanceSupplier
	 */
	public <T> RootBeanDefinition(@Nullable Class<T> beanClass, String scope, @Nullable Supplier<T> instanceSupplier) {
		setBeanClass(beanClass);
		setScope(scope);
		setInstanceSupplier(instanceSupplier);
	}

	/**
	 * Create a new RootBeanDefinition for a singleton,
	 * using the given autowire mode.
	 *
	 * <p><b>【中文说明】</b>通过 Class + 自动装配模式创建。
	 */
	public RootBeanDefinition(@Nullable Class<?> beanClass, int autowireMode, boolean dependencyCheck) {
		setBeanClass(beanClass);
		setAutowireMode(autowireMode);
		if (dependencyCheck && getResolvedAutowireMode() != AUTOWIRE_CONSTRUCTOR) {
			setDependencyCheck(DEPENDENCY_CHECK_OBJECTS);
		}
	}

	/**
	 * Create a new RootBeanDefinition for a singleton,
	 * providing constructor arguments and property values.
	 *
	 * <p><b>【中文说明】</b>通过 Class + 构造器参数 + 属性值创建。
	 */
	public RootBeanDefinition(@Nullable Class<?> beanClass, @Nullable ConstructorArgumentValues cargs,
			@Nullable MutablePropertyValues pvs) {

		super(cargs, pvs);
		setBeanClass(beanClass);
	}

	/**
	 * Create a new RootBeanDefinition for a singleton,
	 * providing constructor arguments and property values.
	 * <p>Takes a bean class name to avoid eager loading of the bean class.
	 *
	 * <p><b>【中文说明】</b>通过类名字符串创建（不加载 Class，避免提前加载）。
	 */
	public RootBeanDefinition(String beanClassName) {
		setBeanClassName(beanClassName);
	}

	/**
	 * Create a new RootBeanDefinition for a singleton,
	 * providing constructor arguments and property values.
	 * <p>Takes a bean class name to avoid eager loading of the bean class.
	 *
	 * <p><b>【中文说明】</b>通过类名字符串 + 构造器参数 + 属性值创建。
	 */
	public RootBeanDefinition(String beanClassName, ConstructorArgumentValues cargs, MutablePropertyValues pvs) {
		super(cargs, pvs);
		setBeanClassName(beanClassName);
	}

	/**
	 * Create a new RootBeanDefinition as deep copy of the given
	 * bean definition.
	 *
	 * <p><b>【中文说明】</b>拷贝构造方法，深拷贝另一个 RootBeanDefinition。
	 */
	public RootBeanDefinition(RootBeanDefinition original) {
		super(original);
		this.decoratedDefinition = original.decoratedDefinition;
		this.qualifiedElement = original.qualifiedElement;
		this.allowCaching = original.allowCaching;
		this.isFactoryMethodUnique = original.isFactoryMethodUnique;
		this.targetType = original.targetType;
		this.factoryMethodToIntrospect = original.factoryMethodToIntrospect;
	}

	/**
	 * Create a new RootBeanDefinition as deep copy of the given
	 * bean definition.
	 *
	 * <p><b>【中文说明】</b>从任意 BeanDefinition 拷贝创建。
	 */
	RootBeanDefinition(BeanDefinition original) {
		super(original);
	}


	@Override
	/**
	 * <b>【中文说明】</b>RootBeanDefinition 没有父定义，始终返回 null。
	 */
	public @Nullable String getParentName() {
		return null;
	}

	@Override
	/**
	 * <b>【中文说明】</b>RootBeanDefinition 不允许设置父定义。
	 * 如果尝试设置非 null 的父名称，会抛出异常。
	 */
	public void setParentName(@Nullable String parentName) {
		if (parentName != null) {
			throw new IllegalArgumentException("Root bean cannot be changed into a child bean with parent reference");
		}
	}

	/**
	 * Register a target definition that is being decorated by this bean definition.
	 *
	 * <p><b>【中文说明】</b>设置被装饰的 BeanDefinition（用于代理场景）。
	 */
	public void setDecoratedDefinition(@Nullable BeanDefinitionHolder decoratedDefinition) {
		this.decoratedDefinition = decoratedDefinition;
	}

	/**
	 * Return the target definition that is being decorated by this bean definition, if any.
	 *
	 * <p><b>【中文说明】</b>返回被装饰的 BeanDefinition。
	 */
	public @Nullable BeanDefinitionHolder getDecoratedDefinition() {
		return this.decoratedDefinition;
	}

	/**
	 * Specify the {@link AnnotatedElement} defining qualifiers,
	 * to be used instead of the target class or factory method.
	 *
	 * <p><b>【中文说明】</b>设置用于 @Qualifier 的 AnnotatedElement。
	 * 例如：@Bean 方法上标注了 @Qualifier("primary")，这里记录该方法。
	 */
	public void setQualifiedElement(@Nullable AnnotatedElement qualifiedElement) {
		this.qualifiedElement = qualifiedElement;
	}

	/**
	 * Return the {@link AnnotatedElement} defining qualifiers, if any.
	 * Otherwise, the factory method and target class will be checked.
	 *
	 * <p><b>【中文说明】</b>返回用于 @Qualifier 的 AnnotatedElement。
	 */
	public @Nullable AnnotatedElement getQualifiedElement() {
		return this.qualifiedElement;
	}

	/**
	 * Specify a generics-containing target type of this bean definition, if known in advance.
	 *
	 * <p><b>【中文说明】</b>设置目标类型（支持泛型的 ResolvableType）。
	 * 例如：@Bean 方法返回 Map&lt;String, User&gt;，这里记录 Map&lt;String, User&gt; 的类型信息。
	 */
	public void setTargetType(@Nullable ResolvableType targetType) {
		this.targetType = targetType;
	}

	/**
	 * Specify the target type of this bean definition, if known in advance.
	 *
	 * <p><b>【中文说明】</b>设置目标类型（通过 Class 对象）。
	 */
	public void setTargetType(@Nullable Class<?> targetType) {
		this.targetType = (targetType != null ? ResolvableType.forClass(targetType) : null);
	}

	/**
	 * Return the target type of this bean definition, if known
	 * (either specified in advance or resolved on first instantiation).
	 *
	 * <p><b>【中文说明】</b>返回目标类型。
	 * 先检查缓存（resolvedTargetType），再从 targetType 解析。
	 */
	public @Nullable Class<?> getTargetType() {
		if (this.resolvedTargetType != null) {
			return this.resolvedTargetType;  // 直接返回缓存
		}
		ResolvableType targetType = this.targetType;
		return (targetType != null ? targetType.resolve() : null);
	}

	/**
	 * Return a {@link ResolvableType} for this bean definition,
	 * either from runtime-cached type information or from configuration-time
	 * {@link #setTargetType(ResolvableType)} or {@link #setBeanClass(Class)},
	 * also considering resolved factory method definitions.
	 *
	 * <p><b>【中文说明】</b>返回可解析的类型信息。
	 * 优先级：targetType → factoryMethodReturnType → 已解析的工厂方法 → 父类默认实现。
	 */
	@Override
	public ResolvableType getResolvableType() {
		ResolvableType targetType = this.targetType;
		if (targetType != null) {
			return targetType;
		}
		ResolvableType returnType = this.factoryMethodReturnType;
		if (returnType != null) {
			return returnType;
		}
		Method factoryMethod = getResolvedFactoryMethod();
		if (factoryMethod != null) {
			return ResolvableType.forMethodReturnType(factoryMethod);
		}
		return super.getResolvableType();
	}

	/**
	 * Determine preferred constructors to use for default construction, if any.
	 * Constructor arguments will be autowired if necessary.
	 *
	 * <p><b>【中文说明】</b>返回首选构造器（如 @Constructor、@Autowired 构造器）。
	 * 如果返回 null，则使用默认的无参构造器。
	 */
	public Constructor<?> @Nullable [] getPreferredConstructors() {
		Object attribute = getAttribute(PREFERRED_CONSTRUCTORS_ATTRIBUTE);
		if (attribute == null) {
			return null;
		}
		if (attribute instanceof Constructor<?> constructor) {
			return new Constructor<?>[] {constructor};
		}
		if (attribute instanceof Constructor<?>[] constructors) {
			return constructors;
		}
		throw new IllegalArgumentException("Invalid value type for attribute '" +
				PREFERRED_CONSTRUCTORS_ATTRIBUTE + "': " + attribute.getClass().getName());
	}

	/**
	 * Specify a factory method name that refers to a non-overloaded method.
	 *
	 * <p><b>【中文说明】</b>设置唯一的工厂方法名（@Bean 方法没有重载时）。
	 */
	public void setUniqueFactoryMethodName(String name) {
		Assert.hasText(name, "Factory method name must not be empty");
		setFactoryMethodName(name);
		this.isFactoryMethodUnique = true;
	}

	/**
	 * Specify a factory method name that refers to an overloaded method.
	 *
	 * <p><b>【中文说明】</b>设置可重载的工厂方法名（@Bean 方法有重载时）。
	 */
	public void setNonUniqueFactoryMethodName(String name) {
		Assert.hasText(name, "Factory method name must not be empty");
		setFactoryMethodName(name);
		this.isFactoryMethodUnique = false;
	}

	/**
	 * Check whether the given candidate qualifies as a factory method.
	 *
	 * <p><b>【中文说明】</b>判断给定的 Method 是否是此 BeanDefinition 的工厂方法。
	 */
	public boolean isFactoryMethod(Method candidate) {
		return candidate.getName().equals(getFactoryMethodName());
	}

	/**
	 * Set a resolved Java Method for the factory method on this bean definition.
	 *
	 * <p><b>【中文说明】</b>设置已解析的工厂方法（@Bean 方法）。
	 * 设置后会自动设置 isFactoryMethodUnique = true。
	 */
	public void setResolvedFactoryMethod(@Nullable Method method) {
		this.factoryMethodToIntrospect = method;
		if (method != null) {
			setUniqueFactoryMethodName(method.getName());
		}
	}

	/**
	 * Return the resolved factory method as a Java Method object, if available.
	 *
	 * <p><b>【中文说明】</b>返回已解析的工厂方法。
	 * 先检查缓存，再从 InstanceSupplier 中获取。
	 */
	public @Nullable Method getResolvedFactoryMethod() {
		Method factoryMethod = this.factoryMethodToIntrospect;
		if (factoryMethod == null &&
				getInstanceSupplier() instanceof InstanceSupplier<?> instanceSupplier) {
			factoryMethod = instanceSupplier.getFactoryMethod();
		}
		return factoryMethod;
	}

	/**
	 * Mark this bean definition as post-processed,
	 * i.e. processed by {@link MergedBeanDefinitionPostProcessor}.
	 *
	 * <p><b>【中文说明】</b>标记已执行 MergedBeanDefinitionPostProcessor。
	 * 在 doCreateBean() 的第二步执行，标记 @Autowired 元数据已解析。
	 */
	public void markAsPostProcessed() {
		synchronized (this.postProcessingLock) {
			this.postProcessed = true;
		}
	}

	/**
	 * Register an externally managed configuration method or field.
	 *
	 * <p><b>【中文说明】</b>注册外部管理的配置成员（如 @Autowired 字段）。
	 */
	public void registerExternallyManagedConfigMember(Member configMember) {
		synchronized (this.postProcessingLock) {
			if (this.externallyManagedConfigMembers == null) {
				this.externallyManagedConfigMembers = new LinkedHashSet<>(1);
			}
			this.externallyManagedConfigMembers.add(configMember);
		}
	}

	/**
	 * Determine if the given method or field is an externally managed configuration member.
	 *
	 * <p><b>【中文说明】</b>判断指定的成员是否是外部管理的配置成员。
	 */
	public boolean isExternallyManagedConfigMember(Member configMember) {
		synchronized (this.postProcessingLock) {
			return (this.externallyManagedConfigMembers != null &&
					this.externallyManagedConfigMembers.contains(configMember));
		}
	}

	/**
	 * Get all externally managed configuration methods and fields (as an immutable Set).
	 *
	 * <p><b>【中文说明】</b>返回所有外部管理的配置成员（不可变集合）。
	 */
	public Set<Member> getExternallyManagedConfigMembers() {
		synchronized (this.postProcessingLock) {
			return (this.externallyManagedConfigMembers != null ?
					Collections.unmodifiableSet(new LinkedHashSet<>(this.externallyManagedConfigMembers)) :
					Collections.emptySet());
		}
	}

	/**
	 * Register an externally managed configuration initialization method &mdash;
	 * for example, a method annotated with Jakarta's
	 * {@link jakarta.annotation.PostConstruct} annotation.
	 *
	 * <p><b>【中文说明】</b>注册外部管理的初始化方法（如 @PostConstruct）。
	 * 记录后，Spring 不会再自动调用该方法（由外部管理）。
	 */
	public void registerExternallyManagedInitMethod(String initMethod) {
		synchronized (this.postProcessingLock) {
			if (this.externallyManagedInitMethods == null) {
				this.externallyManagedInitMethods = new LinkedHashSet<>(1);
			}
			this.externallyManagedInitMethods.add(initMethod);
		}
	}

	/**
	 * Determine if the given method name indicates an externally managed
	 * initialization method.
	 *
	 * <p><b>【中文说明】</b>判断指定的方法名是否是外部管理的初始化方法。
	 */
	public boolean isExternallyManagedInitMethod(String initMethod) {
		synchronized (this.postProcessingLock) {
			return (this.externallyManagedInitMethods != null &&
					this.externallyManagedInitMethods.contains(initMethod));
		}
	}

	/**
	 * Determine if the given method name indicates an externally managed
	 * initialization method, regardless of method visibility.
	 *
	 * <p><b>【中文说明】</b>判断指定的方法名是否是外部管理的初始化方法（不区分可见性）。
	 * 会检查全限定名（如 "com.example.MyBean.init"）。
	 */
	boolean hasAnyExternallyManagedInitMethod(String initMethod) {
		synchronized (this.postProcessingLock) {
			if (isExternallyManagedInitMethod(initMethod)) {
				return true;
			}
			return hasAnyExternallyManagedMethod(this.externallyManagedInitMethods, initMethod);
		}
	}

	/**
	 * Get all externally managed initialization methods (as an immutable Set).
	 *
	 * <p><b>【中文说明】</b>返回所有外部管理的初始化方法（不可变集合）。
	 */
	public Set<String> getExternallyManagedInitMethods() {
		synchronized (this.postProcessingLock) {
			return (this.externallyManagedInitMethods != null ?
					Collections.unmodifiableSet(new LinkedHashSet<>(this.externallyManagedInitMethods)) :
					Collections.emptySet());
		}
	}

	/**
	 * Resolve the inferred destroy method if necessary.
	 *
	 * <p><b>【中文说明】</b>解析推断的销毁方法（@PreDestroy 或自定义 destroy-method）。
	 * 如果没有显式指定销毁方法，会尝试推断（如 close()、shutdown() 方法）。
	 */
	public void resolveDestroyMethodIfNecessary() {
		setDestroyMethodNames(DisposableBeanAdapter
				.inferDestroyMethodsIfNecessary(getResolvableType().toClass(), this));
	}

	/**
	 * Register an externally managed configuration destruction method &mdash;
	 * for example, a method annotated with JSR-250's
	 * {@link jakarta.annotation.PreDestroy} annotation.
	 *
	 * <p><b>【中文说明】</b>注册外部管理的销毁方法（如 @PreDestroy）。
	 * 记录后，Spring 不会再自动调用该方法（由外部管理）。
	 */
	public void registerExternallyManagedDestroyMethod(String destroyMethod) {
		synchronized (this.postProcessingLock) {
			if (this.externallyManagedDestroyMethods == null) {
				this.externallyManagedDestroyMethods = new LinkedHashSet<>(1);
			}
			this.externallyManagedDestroyMethods.add(destroyMethod);
		}
	}

	/**
	 * Determine if the given method name indicates an externally managed
	 * destruction method.
	 *
	 * <p><b>【中文说明】</b>判断指定的方法名是否是外部管理的销毁方法。
	 */
	public boolean isExternallyManagedDestroyMethod(String destroyMethod) {
		synchronized (this.postProcessingLock) {
			return (this.externallyManagedDestroyMethods != null &&
					this.externallyManagedDestroyMethods.contains(destroyMethod));
		}
	}

	/**
	 * Determine if the given method name indicates an externally managed
	 * destruction method, regardless of method visibility.
	 *
	 * <p><b>【中文说明】</b>判断指定的方法名是否是外部管理的销毁方法（不区分可见性）。
	 * 会检查全限定名（如 "com.example.MyBean.destroy"）。
	 */
	boolean hasAnyExternallyManagedDestroyMethod(String destroyMethod) {
		synchronized (this.postProcessingLock) {
			if (isExternallyManagedDestroyMethod(destroyMethod)) {
				return true;
			}
			return hasAnyExternallyManagedMethod(this.externallyManagedDestroyMethods, destroyMethod);
		}
	}

	/**
	 * <b>【中文说明】</b>辅助方法：检查候选集合中是否有匹配的方法名（支持全限定名匹配）。
	 */
	private static boolean hasAnyExternallyManagedMethod(@Nullable Set<String> candidates, String methodName) {
		if (candidates != null) {
			for (String candidate : candidates) {
				int indexOfDot = candidate.lastIndexOf('.');
				if (indexOfDot > 0) {
					String candidateMethodName = candidate.substring(indexOfDot + 1);
					if (candidateMethodName.equals(methodName)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	/**
	 * Get all externally managed destruction methods (as an immutable Set).
	 *
	 * <p><b>【中文说明】</b>返回所有外部管理的销毁方法（不可变集合）。
	 */
	public Set<String> getExternallyManagedDestroyMethods() {
		synchronized (this.postProcessingLock) {
			return (this.externallyManagedDestroyMethods != null ?
					Collections.unmodifiableSet(new LinkedHashSet<>(this.externallyManagedDestroyMethods)) :
					Collections.emptySet());
		}
	}


	/**
	 * <b>【中文说明】</b>克隆此 RootBeanDefinition（深拷贝）。
	 */
	@Override
	public RootBeanDefinition cloneBeanDefinition() {
		return new RootBeanDefinition(this);
	}

	/**
	 * <b>【中文说明】</b>判断两个 RootBeanDefinition 是否相等（基于父类的 equals 实现）。
	 */
	@Override
	public boolean equals(@Nullable Object other) {
		return (this == other || (other instanceof RootBeanDefinition && super.equals(other)));
	}

	/**
	 * <b>【中文说明】</b>返回字符串描述（以 "Root bean: " 开头）。
	 */
	@Override
	public String toString() {
		return "Root bean: " + super.toString();
	}

}
