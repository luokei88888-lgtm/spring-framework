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

import java.io.Serializable;
import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import org.springframework.aop.TargetSource;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.annotation.QualifierAnnotationAutowireCandidateResolver;
import org.springframework.beans.factory.config.DependencyDescriptor;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotationUtils;

/**
 * Complete implementation of the
 * {@link org.springframework.beans.factory.support.AutowireCandidateResolver} strategy
 * interface, providing support for qualifier annotations as well as for lazy resolution
 * driven by the {@link Lazy} annotation in the {@code context.annotation} package.
 *
 * <p><b>中文说明：</b>自动装配候选解析器的完整实现，继承自 {@link QualifierAnnotationAutowireCandidateResolver}。
 *
 * <p>核心职责：
 * <ul>
 *   <li>在父类基础上增加了 {@code @Lazy} 注解的支持</li>
 *   <li>当注入点标注了 {@code @Lazy} 时，不立即注入真实 Bean，而是注入一个代理对象</li>
 *   <li>代理对象在第一次被调用时，才从容器中获取真实的 Bean（延迟加载）</li>
 * </ul>
 *
 * <p>工作流程：
 * <ol>
 *   <li>{@code @Autowired} 注入时，调用 {@link #getLazyResolutionProxyIfNecessary()}</li>
 *   <li>检查注入点是否有 {@code @Lazy(value=true)} 注解</li>
 *   <li>如果有 → 创建一个懒加载代理（{@link LazyDependencyTargetSource}）</li>
 *   <li>如果没有 → 返回 null，走正常的即时注入逻辑</li>
 * </ol>
 *
 * @author Juergen Hoeller
 * @author Sam Brannen
 * @since 4.0
 */
public class ContextAnnotationAutowireCandidateResolver extends QualifierAnnotationAutowireCandidateResolver {

	/**
	 * <b>中文说明：</b>如果注入点标注了 {@code @Lazy}，返回一个懒加载代理；
	 * 否则返回 null，走正常的即时注入。
	 *
	 * @param descriptor 依赖描述符（描述注入点的信息）
	 * @param beanName   拥有该依赖的 Bean 名称
	 * @return 懒加载代理对象，或 null（不懒加载）
	 */
	@Override
	public @Nullable Object getLazyResolutionProxyIfNecessary(DependencyDescriptor descriptor, @Nullable String beanName) {
		return (isLazy(descriptor) ? buildLazyResolutionProxy(descriptor, beanName) : null);
	}

	/**
	 * <b>中文说明：</b>与 {@link #getLazyResolutionProxyIfNecessary} 类似，
	 * 但返回的是代理的 Class 类型（而非实例），用于某些需要提前知道类型的场景。
	 */
	@Override
	public @Nullable Class<?> getLazyResolutionProxyClass(DependencyDescriptor descriptor, @Nullable String beanName) {
		return (isLazy(descriptor) ? (Class<?>) buildLazyResolutionProxy(descriptor, beanName, true) : null);
	}

	/**
	 * <b>中文说明：</b>判断注入点是否标注了 {@code @Lazy(value=true)}。
	 * 检查逻辑：
	 * <ol>
	 *   <li>先检查字段/参数上是否有 {@code @Lazy} 直接注解</li>
	 *   <li>再检查是否有元注解（注解上的注解）包含 {@code @Lazy}</li>
	 *   <li>最后检查 setter 方法上是否有 {@code @Lazy}</li>
	 * </ol>
	 *
	 * @param descriptor 依赖描述符
	 * @return true = 有 @Lazy 且 value=true，需要懒加载
	 */
	protected boolean isLazy(DependencyDescriptor descriptor) {
		// 第1步：检查字段/参数上的直接注解和元注解
		for (Annotation ann : descriptor.getAnnotations()) {
			// 直接标注了 @Lazy(value=true)？
			if (ann instanceof Lazy lazy && lazy.value()) {
				return true;
			}
			// 元注解中包含 @Lazy(value=true)？（即自定义注解组合了 @Lazy）
			Lazy lazy = AnnotationUtils.findAnnotation(ann.annotationType(), Lazy.class);
			if (lazy != null && lazy.value()) {
				return true;
			}
		}
		// 第2步：如果是 setter 方法注入，检查方法上的 @Lazy
		MethodParameter methodParam = descriptor.getMethodParameter();
		if (methodParam != null) {
			Method method = methodParam.getMethod();
			// 只检查 void 返回类型的方法（即 setter 方法，排除工厂方法）
			if (method == null || void.class == method.getReturnType()) {
				Lazy lazy = AnnotationUtils.findAnnotation(methodParam.getAnnotatedElement(), Lazy.class);
				if (lazy != null && lazy.value()) {
					return true;
				}
			}
		}
		return false;
	}

	/**
	 * <b>中文说明：</b>构建懒加载代理对象。创建一个代理，注入时先注入代理，
	 * 真实 Bean 在代理方法被调用时才从容器中获取。
	 */
	protected Object buildLazyResolutionProxy(DependencyDescriptor descriptor, @Nullable String beanName) {
		return buildLazyResolutionProxy(descriptor, beanName, false);
	}

	/**
	 * <b>中文说明：</b>构建懒加载代理的核心方法。
	 *
	 * <p>工作原理：
	 * <ol>
	 *   <li>创建 {@link LazyDependencyTargetSource}（一个 TargetSource，首次调用时才解析真实 Bean）</li>
	 *   <li>用 {@link ProxyFactory} 创建代理对象，代理的"目标"是这个 TargetSource</li>
	 *   <li>如果依赖类型是接口 → JDK 代理；否则 → CGLIB 代理</li>
	 * </ol>
	 *
	 * @param descriptor 依赖描述符
	 * @param beanName   拥有该依赖的 Bean 名称
	 * @param classOnly  true = 只返回代理 Class（不创建实例）；false = 返回代理实例
	 */
	private Object buildLazyResolutionProxy(
			DependencyDescriptor descriptor, @Nullable String beanName, boolean classOnly) {

		// 必须是 DefaultListableBeanFactory 才支持懒加载
		if (!(getBeanFactory() instanceof DefaultListableBeanFactory dlbf)) {
			throw new IllegalStateException("Lazy resolution only supported with DefaultListableBeanFactory");
		}

		// 创建懒加载的 TargetSource：首次调用 getTarget() 时才从容器中解析真实 Bean
		TargetSource ts = new LazyDependencyTargetSource(dlbf, descriptor, beanName);

		// 用 ProxyFactory 创建代理
		ProxyFactory pf = new ProxyFactory();
		pf.setTargetSource(ts);
		Class<?> dependencyType = descriptor.getDependencyType();
		if (dependencyType.isInterface()) {
			// 依赖类型是接口 → 添加接口，使用 JDK 动态代理
			pf.addInterface(dependencyType);
		}
		// 依赖类型是类 → ProxyFactory 自动使用 CGLIB 代理
		ClassLoader classLoader = dlbf.getBeanClassLoader();
		return (classOnly ? pf.getProxyClass(classLoader) : pf.getProxy(classLoader));
	}


	/**
	 * <b>中文说明：</b>懒加载依赖的 TargetSource 实现。
	 *
	 * <p>这是 {@code @Lazy} 懒加载的核心实现类。它实现了 AOP 的 {@link TargetSource} 接口，
	 * 在代理对象的方法被调用时，才通过 {@link #getTarget()} 从容器中获取真实的 Bean 实例。
	 *
	 * <p>工作原理：
	 * <ol>
	 *   <li>注入时：创建一个代理对象，TargetSource 是这个类的实例</li>
	 *   <li>调用代理方法时：AOP 调用 {@link #getTarget()} 获取真实对象</li>
	 *   <li>{@link #getTarget()} 内部调用 {@code beanFactory.doResolveDependency()} 解析依赖</li>
	 *   <li>解析成功后缓存结果（如果依赖是单例），后续调用直接返回缓存</li>
	 * </ol>
	 */
	@SuppressWarnings("serial")
	private static class LazyDependencyTargetSource implements TargetSource, Serializable {

		/** BeanFactory，用于解析依赖 */
		private final DefaultListableBeanFactory beanFactory;

		/** 依赖描述符，描述注入点信息（类型、注解等） */
		private final DependencyDescriptor descriptor;

		/** 拥有该依赖的 Bean 名称（用于注册依赖关系） */
		private final @Nullable String beanName;

		/** 缓存已解析的目标对象（单例时缓存，避免每次调用都重新解析） */
		private transient volatile @Nullable Object cachedTarget;

		public LazyDependencyTargetSource(DefaultListableBeanFactory beanFactory,
				DependencyDescriptor descriptor, @Nullable String beanName) {

			this.beanFactory = beanFactory;
			this.descriptor = descriptor;
			this.beanName = beanName;
		}

		@Override
		public Class<?> getTargetClass() {
			return this.descriptor.getDependencyType();
		}

		/**
		 * <b>中文说明：</b>懒加载的核心方法。代理对象的方法被调用时，AOP 会调用此方法获取真实对象。
		 *
		 * <p>执行流程：
		 * <ol>
		 *   <li>如果有缓存 → 直接返回缓存的对象</li>
		 *   <li>没有缓存 → 调用 {@code beanFactory.doResolveDependency()} 从容器中解析真实 Bean</li>
		 *   <li>如果解析结果为 null → 对于集合类型返回空集合，否则抛异常</li>
		 *   <li>对于 Map/List/Set/Collection 类型，包装为不可变集合</li>
		 *   <li>判断是否可以缓存（依赖是单例才缓存），可以则存入 {@code cachedTarget}</li>
		 * </ol>
		 */
		@Override
		public Object getTarget() {
			// 先检查缓存（volatile 读，保证可见性）
			Object cachedTarget = this.cachedTarget;
			if (cachedTarget != null) {
				return cachedTarget;  // 已缓存，直接返回
			}

			// 从容器中解析真实依赖
			Set<String> autowiredBeanNames = new LinkedHashSet<>(2);
			Object target = this.beanFactory.doResolveDependency(
					this.descriptor, this.beanName, autowiredBeanNames, null);

			// 解析结果为 null 时的处理
			if (target == null) {
				Class<?> type = getTargetClass();
				if (Map.class == type) {
					target = Collections.emptyMap();
				}
				else if (List.class == type) {
					target = Collections.emptyList();
				}
				else if (Set.class == type || Collection.class == type) {
					target = Collections.emptySet();
				}
				else {
					throw new NoSuchBeanDefinitionException(this.descriptor.getResolvableType(),
							"Optional dependency not present for lazy injection point");
				}
			}
			else {
				// 对于集合类型，包装为不可变集合（防止外部修改）
				if (target instanceof Map<?, ?> map && Map.class == getTargetClass()) {
					target = Collections.unmodifiableMap(map);
				}
				else if (target instanceof List<?> list && List.class == getTargetClass()) {
					target = Collections.unmodifiableList(list);
				}
				else if (target instanceof Set<?> set && Set.class == getTargetClass()) {
					target = Collections.unmodifiableSet(set);
				}
				else if (target instanceof Collection<?> coll && Collection.class == getTargetClass()) {
					target = Collections.unmodifiableCollection(coll);
				}
			}

			// 判断是否可以缓存：依赖 Bean 必须存在且是单例才缓存
			boolean cacheable = false;
			if (!autowiredBeanNames.isEmpty()) {
				cacheable = true;
				for (String autowiredBeanName : autowiredBeanNames) {
					if (!this.beanFactory.containsBean(autowiredBeanName)) {
						cacheable = false;  // Bean 不存在，不缓存
					}
					else {
						// 注册依赖关系（用于容器关闭时按顺序销毁）
						if (this.beanName != null) {
							this.beanFactory.registerDependentBean(autowiredBeanName, this.beanName);
						}
						if (!this.beanFactory.isSingleton(autowiredBeanName)) {
							cacheable = false;  // 非单例，不缓存（每次都要重新获取）
						}
					}
				}
			}
			// 单例则缓存，后续调用直接返回缓存
			if (cacheable) {
				this.cachedTarget = target;
			}

			return target;
		}
	}

}
