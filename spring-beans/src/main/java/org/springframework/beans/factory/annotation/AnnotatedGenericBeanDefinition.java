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

package org.springframework.beans.factory.annotation;

import org.jspecify.annotations.Nullable;

import org.springframework.beans.factory.support.GenericBeanDefinition;
import org.springframework.core.type.AnnotationMetadata;
import org.springframework.core.type.MethodMetadata;
import org.springframework.core.type.StandardAnnotationMetadata;
import org.springframework.util.Assert;

/**
 * Extension of the {@link org.springframework.beans.factory.support.GenericBeanDefinition}
 * class, adding support for annotation metadata exposed through the
 * {@link AnnotatedBeanDefinition} interface.
 *
 * <p>This GenericBeanDefinition variant is mainly useful for testing code that expects
 * to operate on an AnnotatedBeanDefinition, for example strategy implementations
 * in Spring's component scanning support (where the default definition class is
 * {@link org.springframework.context.annotation.ScannedGenericBeanDefinition},
 * which also implements the AnnotatedBeanDefinition interface).
 *
 * <p><b>【中文说明】</b>带注解元数据的通用 BeanDefinition。
 *
 * <p>继承关系：
 * <pre>
 * BeanDefinition（接口）
 *   └── AbstractBeanDefinition
 *         └── GenericBeanDefinition           ← 通用定义
 *               └── AnnotatedGenericBeanDefinition  ← 带注解元数据 ⭐ 你在这里
 *                     └── ScannedGenericBeanDefinition  ← 组件扫描发现的
 * </pre>
 *
 * <p>核心作用：在 GenericBeanDefinition 基础上，增加了 {@link AnnotationMetadata} 的支持，
 * 让 BeanDefinition 能够读取类上的注解信息（如 @Lazy、@Primary、@Scope 等）。
 *
 * <p>使用场景：
 * <ul>
 *   <li>{@link org.springframework.context.annotation.AnnotatedBeanDefinitionReader#register(Class...)}
 *       注册配置类时，会创建 AnnotatedGenericBeanDefinition</li>
 *   <li>{@link org.springframework.context.annotation.ConfigurationClassPostProcessor}
 *       处理 @Bean 方法时，会创建带有 factoryMethodMetadata 的 AnnotatedGenericBeanDefinition</li>
 * </ul>
 *
 * <p>和 ScannedGenericBeanDefinition 的区别：
 * <ul>
 *   <li>AnnotatedGenericBeanDefinition：通过 register() 手动注册的类</li>
 *   <li>ScannedGenericBeanDefinition：通过 @ComponentScan 扫描发现的类</li>
 *   <li>两者都实现了 AnnotatedBeanDefinition 接口，功能相同，只是语义不同</li>
 * </ul>
 *
 * @author Juergen Hoeller
 * @author Chris Beams
 * @since 2.5
 * @see AnnotatedBeanDefinition#getMetadata()
 * @see org.springframework.core.type.StandardAnnotationMetadata
 */
@SuppressWarnings("serial")
public class AnnotatedGenericBeanDefinition extends GenericBeanDefinition implements AnnotatedBeanDefinition {

	/**
	 * 注解元数据，包含类上的所有注解信息。
	 * 作用：通过它可以读取 @Lazy、@Primary、@Scope、@Conditional 等注解的值。
	 * 例如：metadata.hasAnnotation("org.springframework.context.annotation.Lazy")
	 */
	private final AnnotationMetadata metadata;

	/**
	 * 工厂方法的元数据（@Bean 方法的信息）。
	 * 作用：记录 @Bean 方法的名称和参数信息。
	 * 例如：@Configuration 类中的 @Bean 方法
	 * 只有通过 @Bean 方法注册的 Bean 才会有值，普通 @Component 注册的为 null。
	 */
	private @Nullable MethodMetadata factoryMethodMetadata;


	/**
	 * 通过已加载的 Class 创建 AnnotatedGenericBeanDefinition。
	 *
	 * <p><b>【中文说明】</b>直接传入 Class 对象创建 BeanDefinition。
	 * 适用于：已知 Class 的情况（如 register(AppConfig.class)）。
	 */
	public AnnotatedGenericBeanDefinition(Class<?> beanClass) {
		// 设置 Bean 类
		setBeanClass(beanClass);
		// 通过反射读取类上的注解元数据
		this.metadata = AnnotationMetadata.introspect(beanClass);
	}

	/**
	 * 通过注解元数据创建 AnnotatedGenericBeanDefinition（不加载 Class）。
	 *
	 * <p><b>【中文说明】</b>通过 ASM 读取注解元数据，不需要加载类。
	 * 适用于：组件扫描时，只读取字节码信息，避免提前加载类。
	 * 功能上等同于 ScannedGenericBeanDefinition，只是语义不同。
	 */
	public AnnotatedGenericBeanDefinition(AnnotationMetadata metadata) {
		Assert.notNull(metadata, "AnnotationMetadata must not be null");
		if (metadata instanceof StandardAnnotationMetadata sam) {
			// 标准注解元数据 → 可以直接获取 Class 对象
			setBeanClass(sam.getIntrospectedClass());
		}
		else {
			// ASM 读取的元数据 → 只能获取类名字符串
			setBeanClassName(metadata.getClassName());
		}
		this.metadata = metadata;
	}

	/**
	 * 通过注解元数据和工厂方法元数据创建（@Bean 方法场景）。
	 *
	 * <p><b>【中文说明】</b>用于 @Bean 方法注册的 Bean。
	 * 例如：@Configuration 类中的 @Bean 方法，会创建带有 factoryMethodMetadata 的实例。
	 */
	public AnnotatedGenericBeanDefinition(AnnotationMetadata metadata, MethodMetadata factoryMethodMetadata) {
		this(metadata);
		Assert.notNull(factoryMethodMetadata, "MethodMetadata must not be null");
		// 设置工厂方法名称（如 "dataSource"、"userService"）
		setFactoryMethodName(factoryMethodMetadata.getMethodName());
		this.factoryMethodMetadata = factoryMethodMetadata;
	}


	/**
	 * 返回注解元数据（用于读取类上的注解信息）。
	 * 例如：读取 @Scope("request")、@Lazy(true)、@Conditional(...) 等
	 */
	@Override
	public final AnnotationMetadata getMetadata() {
		return this.metadata;
	}

	/**
	 * 返回工厂方法元数据（@Bean 方法的信息，可能为 null）。
	 */
	@Override
	public final @Nullable MethodMetadata getFactoryMethodMetadata() {
		return this.factoryMethodMetadata;
	}

}
