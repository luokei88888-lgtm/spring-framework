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

import org.springframework.beans.factory.BeanRegistrar;

/**
 * Common interface for annotation config application contexts,
 * defining {@link #register} and {@link #scan} methods.
 *
 * @author Juergen Hoeller
 * @since 4.1
 *
 * <p><b>【中文注释】</b>
 * 注解配置的应用程序上下文通用接口，定义了注解驱动配置的核心能力：
 * <ul>
 *   <li>{@link #register(BeanRegistrar...)} —— 通过 {@link BeanRegistrar} 以编程方式注册自定义 Bean</li>
 *   <li>{@link #register(Class...)} —— 注册一个或多个组件类（如 {@code @Configuration} 类）</li>
 *   <li>{@link #scan(String...)} —— 扫描指定包下的组件并自动注册</li>
 * </ul>
 *
 * <p>该接口被 {@link AnnotationConfigApplicationContext} 实现，
 * 为注解配置容器提供了统一的注册与扫描 API。
 */
public interface AnnotationConfigRegistry {

	/**
	 * Invoke the given registrars for registering their beans with this
	 * application context.
	 * <p>This can be used to register custom beans without inferring
	 * annotation-based characteristics for primary/fallback/lazy-init,
	 * rather specifying those programmatically if needed.
	 * @param registrars one or more {@link BeanRegistrar} instances
	 * @since 7.0
	 * @see #register(Class[])
	 *
	 * <p><b>【中文注释】</b>
	 * 通过一个或多个 {@link BeanRegistrar} 实例，以编程方式向当前容器注册自定义 Bean。
	 * 与 {@link #register(Class...)} 不同，此方法不会自动推断注解特性
	 * （如 {@code @Primary}、{@code @Lazy} 等），需要通过编程方式自行指定。
	 */
	void register(BeanRegistrar... registrars);

	/**
	 * Register one or more component classes to be processed, inferring
	 * annotation-based characteristics for primary/fallback/lazy-init
	 * just like for scanned component classes.
	 * <p>Calls to {@code register} are idempotent; adding the same
	 * component class more than once has no additional effect.
	 * @param componentClasses one or more component classes,
	 * for example, {@link Configuration @Configuration} classes
	 * @see #scan(String...)
	 *
	 * <p><b>【中文注释】</b>
	 * 注册一个或多个组件类，容器会自动从类的注解中推断特性
	 * （如 {@code @Primary}、{@code @Fallback}、{@code @Lazy} 等），
	 * 与扫描到的组件类处理方式一致。
	 * <p>该方法是幂等的，多次注册同一个类不会产生额外效果。
	 * 注册后需要调用 {@code refresh()} 才能使容器完全处理这些类。
	 */
	void register(Class<?>... componentClasses);

	/**
	 * Perform a scan within the specified base packages.
	 * @param basePackages the packages to scan for component classes
	 * @see #register(Class[])
	 *
	 * <p><b>【中文注释】</b>
	 * 对指定的基础包进行类路径扫描，自动发现带有 {@code @Component}
	 * 及其派生注解（{@code @Service}、{@code @Repository}、{@code @Controller} 等）的类，
	 * 并将它们注册为 BeanDefinition。
	 * 扫描后需要调用 {@code refresh()} 才能使容器完全处理这些类。
	 */
	void scan(String... basePackages);

}
