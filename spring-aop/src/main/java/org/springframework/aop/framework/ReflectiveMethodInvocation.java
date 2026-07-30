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

import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;

import org.springframework.aop.ProxyMethodInvocation;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.BridgeMethodResolver;

/**
 * Spring's implementation of the AOP Alliance
 * {@link org.aopalliance.intercept.MethodInvocation} interface,
 * implementing the extended
 * {@link org.springframework.aop.ProxyMethodInvocation} interface.
 *
 * <p>Invokes the target object using reflection. Subclasses can override the
 * {@link #invokeJoinpoint()} method to change this behavior, so this is also
 * a useful base class for more specialized MethodInvocation implementations.
 *
 * <p>It is possible to clone an invocation, to invoke {@link #proceed()}
 * repeatedly (once per clone), using the {@link #invocableClone()} method.
 * It is also possible to attach custom attributes to the invocation,
 * using the {@link #setUserAttribute} / {@link #getUserAttribute} methods.
 *
 * <p><b>NOTE:</b> This class is considered internal and should not be
 * directly accessed. The sole reason for it being public is compatibility
 * with existing framework integrations (for example, Pitchfork). For any other
 * purposes, use the {@link ProxyMethodInvocation} interface instead.
 *
 * <h3>【中文说明】拦截器链的执行器，使用责任链模式</h3>
 * <p>这是 Spring AOP 中<strong>最核心的类</strong>，负责按照责任链模式依次执行拦截器，
 * 最终调用目标方法。
 *
 * <p>核心执行逻辑在 {@link #proceed()} 方法中：
 * <pre>
 *   拦截器链: [Interceptor1, Interceptor2, Interceptor3, ...]
 *                         ↓
 *   proceed() 被调用时，通过 currentInterceptorIndex 记录当前执行到哪个拦截器：
 *     - 如果还有下一个拦截器 → 取出并调用 interceptor.invoke(this)
 *     - 如果所有拦截器都已执行 → 调用 invokeJoinpoint() 执行目标方法
 * </pre>
 *
 * <p>每个拦截器执行完毕后，通常会调用 invocation.proceed() 来继续执行链中的下一个拦截器，
 * 这就是<strong>责任链模式</strong>的经典实现。
 *
 * <p>在 AOP 体系中的位置：
 * <pre>
 *   JdkDynamicAopProxy.invoke() / CglibAopProxy.DynamicAdvisedInterceptor.intercept()
 *       ↓ 创建实例
 *   ReflectiveMethodInvocation（携带拦截器链）
 *       ↓ 调用
 *   proceed() → 逐个执行拦截器 → 最终调用 invokeJoinpoint() → 目标方法
 * </pre>
 *
 * @author Rod Johnson
 * @author Juergen Hoeller
 * @author Adrian Colyer
 * @see #invokeJoinpoint
 * @see #proceed
 * @see #invocableClone
 * @see #setUserAttribute
 * @see #getUserAttribute
 */
public class ReflectiveMethodInvocation implements ProxyMethodInvocation, Cloneable {

	/** 代理对象本身（即 AOP 生成的代理实例） */
	protected final Object proxy;

	/** 目标对象（被代理的原始对象），可为 null */
	protected final @Nullable Object target;

	/** 被调用的方法（已解析桥接方法） */
	protected final Method method;

	/** 方法调用参数 */
	protected @Nullable Object[] arguments;

	/** 目标类，用于动态方法匹配器的匹配判断 */
	private final @Nullable Class<?> targetClass;

	/**
	 * Lazily initialized map of user-specific attributes for this invocation.
	 */
	private @Nullable Map<String, Object> userAttributes;

	/**
	 * List of MethodInterceptor and InterceptorAndDynamicMethodMatcher
	 * that need dynamic checks.
	 *
	 * 【中文说明】拦截器链，包含 MethodInterceptor 和 InterceptorAndDynamicMethodMatcher 对象。
	 * proceed() 方法通过 currentInterceptorIndex 索引来逐个执行其中的拦截器。
	 */
	protected final List<?> interceptorsAndDynamicMethodMatchers;

	/**
	 * Index from 0 of the current interceptor we're invoking.
	 * -1 until we invoke: then the current interceptor.
	 *
	 * 【中文说明】当前执行到的拦截器索引，初始为 -1。
	 * 每次调用 proceed() 时先自增，然后取出该索引位置的拦截器执行。
	 * 当索引等于拦截器链大小 -1 时，说明所有拦截器已执行完毕，调用目标方法。
	 */
	private int currentInterceptorIndex = -1;


	/**
	 * Construct a new ReflectiveMethodInvocation with the given arguments.
	 * @param proxy the proxy object that the invocation was made on
	 * @param target the target object to invoke
	 * @param method the method to invoke
	 * @param arguments the arguments to invoke the method with
	 * @param targetClass the target class, for MethodMatcher invocations
	 * @param interceptorsAndDynamicMethodMatchers interceptors that should be applied,
	 * along with any InterceptorAndDynamicMethodMatchers that need evaluation at runtime.
	 * MethodMatchers included in this struct must already have been found to have matched
	 * as far as was possibly statically. Passing an array might be about 10% faster,
	 * but would complicate the code. And it would work only for static pointcuts.
	 */
	protected ReflectiveMethodInvocation(
			Object proxy, @Nullable Object target, Method method, @Nullable Object[] arguments,
			@Nullable Class<?> targetClass, List<Object> interceptorsAndDynamicMethodMatchers) {

		this.proxy = proxy;
		this.target = target;
		this.targetClass = targetClass;
		this.method = BridgeMethodResolver.findBridgedMethod(method);
		this.arguments = AopProxyUtils.adaptArgumentsIfNecessary(method, arguments);
		this.interceptorsAndDynamicMethodMatchers = interceptorsAndDynamicMethodMatchers;
	}


	@Override
	public final Object getProxy() {
		return this.proxy;
	}

	@Override
	public final @Nullable Object getThis() {
		return this.target;
	}

	@Override
	public final AccessibleObject getStaticPart() {
		return this.method;
	}

	/**
	 * Return the method invoked on the proxied interface.
	 * May or may not correspond with a method invoked on an underlying
	 * implementation of that interface.
	 */
	@Override
	public final Method getMethod() {
		return this.method;
	}

	@Override
	public final @Nullable Object[] getArguments() {
		return this.arguments;
	}

	@Override
	public void setArguments(@Nullable Object... arguments) {
		this.arguments = arguments;
	}


	/**
	 * 【中文说明】责任链执行方法 —— Spring AOP 最核心的方法。
	 *
	 * <p>该方法实现了经典的责任链模式：通过 currentInterceptorIndex 索引逐个执行拦截器链中的
	 * 拦截器，每个拦截器在执行自身逻辑后，通常会调用 {@code invocation.proceed()} 来继续执行
	 * 下一个拦截器，直到所有拦截器执行完毕后调用 {@link #invokeJoinpoint()} 执行目标方法。
	 *
	 * <p>执行逻辑：
	 * <ol>
	 *   <li>如果 currentInterceptorIndex 已经到达拦截器链末尾（等于 size - 1），
	 *       说明所有拦截器都已执行，调用 invokeJoinpoint() 执行目标方法并返回结果</li>
	 *   <li>否则，将 currentInterceptorIndex 自增 1，取出下一个拦截器</li>
	 *   <li>如果取出的是 InterceptorAndDynamicMethodMatcher（动态匹配器），
	 *       则先进行运行时匹配判断：
	 *       <ul>
	 *         <li>匹配成功 → 调用其拦截器的 invoke(this)</li>
	 *         <li>匹配失败 → 跳过此拦截器，递归调用 proceed() 执行下一个</li>
	 *       </ul>
	 *   </li>
	 *   <li>如果取出的是普通 MethodInterceptor，直接调用其 invoke(this) 方法</li>
	 * </ol>
	 *
	 * <p>执行流程示意（假设拦截器链为 [Before, Around, After]）：
	 * <pre>
	 *   proceed()
	 *   ├── Before.invoke(this) → 执行前置逻辑，然后调用 proceed()
	 *   │   ├── Around.invoke(this) → 执行环绕逻辑，然后调用 proceed()
	 *   │   │   ├── After.invoke(this) → 执行后置逻辑，然后调用 proceed()
	 *   │   │   │   └── invokeJoinpoint() → 执行目标方法，返回结果
	 *   │   │   └── 返回结果给 Around
	 *   │   └── 返回结果给 Before
	 *   └── 返回最终结果给调用方
	 * </pre>
	 */
	@Override
	public @Nullable Object proceed() throws Throwable {
		// 【终止条件】当索引到达拦截器链末尾时，执行目标方法
		// We start with an index of -1 and increment early.
		if (this.currentInterceptorIndex == this.interceptorsAndDynamicMethodMatchers.size() - 1) {
			return invokeJoinpoint();
		}

		// 【递进步骤】索引自增 1，取出下一个拦截器
		Object interceptorOrInterceptionAdvice =
				this.interceptorsAndDynamicMethodMatchers.get(++this.currentInterceptorIndex);
		if (interceptorOrInterceptionAdvice instanceof InterceptorAndDynamicMethodMatcher dm) {
			// 【动态匹配】该拦截器包含运行时动态匹配条件，需要在每次调用时重新匹配
			// Evaluate dynamic method matcher here: static part will already have
			// been evaluated and found to match.
			Class<?> targetClass = (this.targetClass != null ? this.targetClass : this.method.getDeclaringClass());
			if (dm.matcher().matches(this.method, targetClass, this.arguments)) {
				// 动态匹配成功 → 执行拦截器
				return dm.interceptor().invoke(this);
			}
			else {
				// Dynamic matching failed.
				// Skip this interceptor and invoke the next in the chain.
				// 动态匹配失败 → 跳过此拦截器，继续执行下一个
				return proceed();
			}
		}
		else {
			// 【普通拦截器】直接执行，拦截器内部会调用 this.proceed() 继续链的执行
			// It's an interceptor, so we just invoke it: The pointcut will have
			// been evaluated statically before this object was constructed.
			return ((MethodInterceptor) interceptorOrInterceptionAdvice).invoke(this);
		}
	}

	/**
	 * Invoke the joinpoint using reflection.
	 * Subclasses can override this to use custom invocation.
	 * @return the return value of the joinpoint
	 * @throws Throwable if invoking the joinpoint resulted in an exception
	 *
	 * <p>【中文说明】通过反射调用目标方法（即连接点/Joinpoint）。
	 * 这是责任链的终点：当所有拦截器都执行完毕后，由 proceed() 调用此方法来真正执行目标方法。
	 *
	 * <p>子类可以覆写此方法来自定义目标方法的调用方式（例如使用不同的调用策略）。
	 */
	protected @Nullable Object invokeJoinpoint() throws Throwable {
		return AopUtils.invokeJoinpointUsingReflection(this.target, this.method, this.arguments);
	}


	/**
	 * This implementation returns a shallow copy of this invocation object,
	 * including an independent copy of the original arguments array.
	 * <p>We want a shallow copy in this case: We want to use the same interceptor
	 * chain and other object references, but we want an independent value for the
	 * current interceptor index.
	 * @see java.lang.Object#clone()
	 */
	@Override
	public MethodInvocation invocableClone() {
		@Nullable Object[] cloneArguments = this.arguments;
		if (this.arguments.length > 0) {
			// Build an independent copy of the arguments array.
			cloneArguments = this.arguments.clone();
		}
		return invocableClone(cloneArguments);
	}

	/**
	 * This implementation returns a shallow copy of this invocation object,
	 * using the given arguments array for the clone.
	 * <p>We want a shallow copy in this case: We want to use the same interceptor
	 * chain and other object references, but we want an independent value for the
	 * current interceptor index.
	 * @see java.lang.Object#clone()
	 */
	@Override
	public MethodInvocation invocableClone(@Nullable Object... arguments) {
		// Force initialization of the user attributes Map,
		// for having a shared Map reference in the clone.
		if (this.userAttributes == null) {
			this.userAttributes = new HashMap<>();
		}

		// Create the MethodInvocation clone.
		try {
			ReflectiveMethodInvocation clone = (ReflectiveMethodInvocation) clone();
			clone.arguments = arguments;
			return clone;
		}
		catch (CloneNotSupportedException ex) {
			throw new IllegalStateException(
					"Should be able to clone object of type [" + getClass() + "]: " + ex);
		}
	}


	@Override
	public void setUserAttribute(String key, @Nullable Object value) {
		if (value != null) {
			if (this.userAttributes == null) {
				this.userAttributes = new HashMap<>();
			}
			this.userAttributes.put(key, value);
		}
		else {
			if (this.userAttributes != null) {
				this.userAttributes.remove(key);
			}
		}
	}

	@Override
	public @Nullable Object getUserAttribute(String key) {
		return (this.userAttributes != null ? this.userAttributes.get(key) : null);
	}

	/**
	 * Return user attributes associated with this invocation.
	 * This method provides an invocation-bound alternative to a ThreadLocal.
	 * <p>This map is initialized lazily and is not used in the AOP framework itself.
	 * @return any user attributes associated with this invocation
	 * (never {@code null})
	 */
	public Map<String, Object> getUserAttributes() {
		if (this.userAttributes == null) {
			this.userAttributes = new HashMap<>();
		}
		return this.userAttributes;
	}


	@Override
	public String toString() {
		// Don't do toString on target, it may be proxied.
		StringBuilder sb = new StringBuilder("ReflectiveMethodInvocation: ");
		sb.append(this.method).append("; ");
		if (this.target == null) {
			sb.append("target is null");
		}
		else {
			sb.append("target is of class [").append(this.target.getClass().getName()).append(']');
		}
		return sb.toString();
	}

}
