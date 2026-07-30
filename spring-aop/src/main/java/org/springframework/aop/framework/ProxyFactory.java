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

package org.springframework.aop.framework;

import org.aopalliance.intercept.Interceptor;
import org.jspecify.annotations.Nullable;

import org.springframework.aop.TargetSource;
import org.springframework.util.ClassUtils;

/**
 * Factory for AOP proxies for programmatic use, rather than via declarative
 * setup in a bean factory. This class provides a simple way of obtaining
 * and configuring AOP proxy instances in custom user code.
 *
 * <h3>【中文说明】AOP 代理工厂，用于编程式创建 AOP 代理</h3>
 * <p>这是 Spring AOP 中创建代理对象的<strong>编程式入口</strong>。
 * 在声明式场景中（如 @Aspect + @Around 等注解），Spring 容器内部也会使用此类来创建代理。
 *
 * <p>使用示例：
 * <pre>
 *   // 方式一：基于接口创建 JDK 动态代理
 *   ProxyFactory factory = new ProxyFactory(targetObject);
 *   factory.addAdvice(new MyAroundAdvice());
 *   Object proxy = factory.getProxy();
 *
 *   // 方式二：基于目标类创建 CGLIB 代理
 *   factory.setProxyTargetClass(true);
 *   Object proxy = factory.getProxy();
 *
 *   // 方式三：静态方法快速创建
 *   Object proxy = ProxyFactory.getProxy(MyInterface.class, new MyInterceptor());
 * </pre>
 *
 * <p>代理类型的选择由 {@link DefaultAopProxyFactory} 决定：
 * <ul>
 *   <li>如果目标类实现了接口 → 默认使用 {@link JdkDynamicAopProxy}（JDK 动态代理）</li>
 *   <li>如果目标类未实现接口或设置了 proxyTargetClass=true → 使用 {@link CglibAopProxy}</li>
 * </ul>
 *
 * <p>在 AOP 体系中的位置：
 * <pre>
 *   用户代码 / Spring 容器
 *       ↓ 创建
 *   ProxyFactory（配置接口、目标、通知等）
 *       ↓ 调用 getProxy()
 *   ProxyCreatorSupport.createAopProxy() → DefaultAopProxyFactory
 *       ↓ 决定代理类型
 *   JdkDynamicAopProxy / CglibAopProxy → 生成代理对象
 * </pre>
 *
 * @author Rod Johnson
 * @author Juergen Hoeller
 * @author Rob Harrop
 * @since 14.03.2003
 */
@SuppressWarnings("serial")
public class ProxyFactory extends ProxyCreatorSupport {

	/**
	 * Create a new ProxyFactory.
	 */
	public ProxyFactory() {
	}

	/**
	 * Create a new ProxyFactory.
	 * <p>Will proxy all interfaces that the given target implements.
	 * @param target the target object to be proxied
	 */
	public ProxyFactory(Object target) {
		setTarget(target);
		setInterfaces(ClassUtils.getAllInterfaces(target));
	}

	/**
	 * Create a new ProxyFactory.
	 * <p>No target, only interfaces. Must add interceptors.
	 * @param proxyInterfaces the interfaces that the proxy should implement
	 */
	public ProxyFactory(Class<?>... proxyInterfaces) {
		setInterfaces(proxyInterfaces);
	}

	/**
	 * Create a new ProxyFactory for the given interface and interceptor.
	 * <p>Convenience method for creating a proxy for a single interceptor,
	 * assuming that the interceptor handles all calls itself rather than
	 * delegating to a target, like in the case of remoting proxies.
	 * @param proxyInterface the interface that the proxy should implement
	 * @param interceptor the interceptor that the proxy should invoke
	 */
	public ProxyFactory(Class<?> proxyInterface, Interceptor interceptor) {
		addInterface(proxyInterface);
		addAdvice(interceptor);
	}

	/**
	 * Create a ProxyFactory for the specified {@code TargetSource},
	 * making the proxy implement the specified interface.
	 * @param proxyInterface the interface that the proxy should implement
	 * @param targetSource the TargetSource that the proxy should invoke
	 */
	public ProxyFactory(Class<?> proxyInterface, TargetSource targetSource) {
		addInterface(proxyInterface);
		setTargetSource(targetSource);
	}


	/**
	 * Create a new proxy according to the settings in this factory.
	 * <p>Can be called repeatedly. Effect will vary if we've added
	 * or removed interfaces. Can add and remove interceptors.
	 * <p>Uses a default class loader: Usually, the thread context class loader
	 * (if necessary for proxy creation).
	 * @return the proxy object
	 *
	 * <p>【中文说明】根据当前工厂配置创建代理对象。
	 * 核心调用链：createAopProxy() → DefaultAopProxyFactory 决定使用 JDK 还是 CGLIB 代理 → 调用对应代理的 getProxy()。
	 * 可反复调用，每次都会基于当前配置创建新的代理实例。
	 */
	public Object getProxy() {
		return createAopProxy().getProxy();
	}

	/**
	 * Create a new proxy according to the settings in this factory.
	 * <p>Can be called repeatedly. Effect will vary if we've added
	 * or removed interfaces. Can add and remove interceptors.
	 * <p>Uses the given class loader (if necessary for proxy creation).
	 * @param classLoader the class loader to create the proxy with
	 * (or {@code null} for the low-level proxy facility's default)
	 * @return the proxy object
	 *
	 * <p>【中文说明】使用指定的 ClassLoader 创建代理对象。适用于需要自定义类加载器的场景。
	 */
	public Object getProxy(@Nullable ClassLoader classLoader) {
		return createAopProxy().getProxy(classLoader);
	}

	/**
	 * Determine the proxy class according to the settings in this factory.
	 * @param classLoader the class loader to create the proxy class with
	 * (or {@code null} for the low-level proxy facility's default)
	 * @return the proxy class
	 * @since 6.0
	 */
	public Class<?> getProxyClass(@Nullable ClassLoader classLoader) {
		return createAopProxy().getProxyClass(classLoader);
	}


	/**
	 * Create a new proxy for the given interface and interceptor.
	 * <p>Convenience method for creating a proxy for a single interceptor,
	 * assuming that the interceptor handles all calls itself rather than
	 * delegating to a target, like in the case of remoting proxies.
	 * @param proxyInterface the interface that the proxy should implement
	 * @param interceptor the interceptor that the proxy should invoke
	 * @return the proxy object
	 * @see #ProxyFactory(Class, org.aopalliance.intercept.Interceptor)
	 *
	 * <p>【中文说明】静态便捷方法：为指定接口和拦截器快速创建代理。
	 * 适用于拦截器自身处理所有调用（如远程调用代理）的场景，不需要设置目标对象。
	 */
	@SuppressWarnings("unchecked")
	public static <T> T getProxy(Class<T> proxyInterface, Interceptor interceptor) {
		return (T) new ProxyFactory(proxyInterface, interceptor).getProxy();
	}

	/**
	 * Create a proxy for the specified {@code TargetSource},
	 * implementing the specified interface.
	 * @param proxyInterface the interface that the proxy should implement
	 * @param targetSource the TargetSource that the proxy should invoke
	 * @return the proxy object
	 * @see #ProxyFactory(Class, org.springframework.aop.TargetSource)
	 *
	 * <p>【中文说明】静态便捷方法：为指定接口和 TargetSource 创建代理。
	 * TargetSource 可以灵活控制目标对象的获取方式（如池化、延迟创建等）。
	 */
	@SuppressWarnings("unchecked")
	public static <T> T getProxy(Class<T> proxyInterface, TargetSource targetSource) {
		return (T) new ProxyFactory(proxyInterface, targetSource).getProxy();
	}

	/**
	 * Create a proxy for the specified {@code TargetSource} that extends
	 * the target class of the {@code TargetSource}.
	 * @param targetSource the TargetSource that the proxy should invoke
	 * @return the proxy object
	 *
	 * <p>【中文说明】静态便捷方法：基于 TargetSource 创建 CGLIB 代理（强制使用类代理而非接口代理）。
	 * 要求 TargetSource 必须有明确的目标类，否则抛出异常。
	 * 适用于需要代理目标类（而非接口）的场景。
	 */
	public static Object getProxy(TargetSource targetSource) {
		if (targetSource.getTargetClass() == null) {
			throw new IllegalArgumentException("Cannot create class proxy for TargetSource with null target class");
		}
		ProxyFactory proxyFactory = new ProxyFactory();
		proxyFactory.setTargetSource(targetSource);
		proxyFactory.setProxyTargetClass(true);
		return proxyFactory.getProxy();
	}

}
