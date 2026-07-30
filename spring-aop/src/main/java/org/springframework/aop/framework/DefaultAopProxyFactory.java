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

import java.io.Serializable;
import java.lang.reflect.Proxy;

import org.springframework.util.ClassUtils;

/**
 * 默认的 AopProxy 工厂，根据配置决定使用 JDK 动态代理还是 CGLIB 代理。
 *
 * <p>选择 CGLIB 代理的条件（满足其一即可）：
 * <ul>
 * <li>{@code optimize} 标志为 true</li>
 * <li>{@code proxyTargetClass} 标志为 true</li>
 * <li>没有用户指定的代理接口</li>
 * </ul>
 * 否则使用 JDK 动态代理。
 *
 * Default {@link AopProxyFactory} implementation, creating either a CGLIB proxy
 * or a JDK dynamic proxy.
 *
 * <p>Creates a CGLIB proxy if one the following is true for a given
 * {@link AdvisedSupport} instance:
 * <ul>
 * <li>the {@code optimize} flag is set
 * <li>the {@code proxyTargetClass} flag is set
 * <li>no proxy interfaces have been specified
 * </ul>
 *
 * <p>In general, specify {@code proxyTargetClass} to enforce a CGLIB proxy,
 * or specify one or more interfaces to use a JDK dynamic proxy.
 *
 * @author Rod Johnson
 * @author Juergen Hoeller
 * @author Sebastien Deleuze
 * @author Sam Brannen
 * @since 12.03.2004
 * @see AdvisedSupport#setOptimize
 * @see AdvisedSupport#setProxyTargetClass
 * @see AdvisedSupport#setInterfaces
 */
public class DefaultAopProxyFactory implements AopProxyFactory, Serializable {

	/**
	 * Singleton instance of this class.
	 * @since 6.0.10
	 */
	public static final DefaultAopProxyFactory INSTANCE = new DefaultAopProxyFactory();

	private static final long serialVersionUID = 7930414337282325166L;


	/**
	 * 根据代理配置选择创建哪种类型的 AOP 代理。
	 *
	 * <p>决策逻辑：
	 * <ol>
	 * <li>如果开启了 optimize/proxyTargetClass 或用户未指定接口 → 倾向 CGLIB：
	 *   <ul>
	 *   <li>目标类为 null 且无接口 → 抛出异常</li>
	 *   <li>目标类是接口 / JDK 代理类 / Lambda 类 → 回退为 JDK 动态代理</li>
	 *   <li>否则 → 使用 CGLIB 代理（{@link ObjenesisCglibAopProxy}）</li>
	 *   </ul>
	 * </li>
	 * <li>其他情况 → 使用 JDK 动态代理（{@link JdkDynamicAopProxy}）</li>
	 * </ol>
	 */
	@Override
	public AopProxy createAopProxy(AdvisedSupport config) throws AopConfigException {
		if (config.isOptimize() || config.isProxyTargetClass() || !config.hasUserSuppliedInterfaces()) {
			Class<?> targetClass = config.getTargetClass();
			if (targetClass == null && config.getProxiedInterfaces().length == 0) {
				throw new AopConfigException("TargetSource cannot determine target class: " +
						"Either an interface or a target is required for proxy creation.");
			}
			if (targetClass == null || targetClass.isInterface() ||
					Proxy.isProxyClass(targetClass) || ClassUtils.isLambdaClass(targetClass)) {
				return new JdkDynamicAopProxy(config);
			}
			return new ObjenesisCglibAopProxy(config);
		}
		else {
			return new JdkDynamicAopProxy(config);
		}
	}

}
