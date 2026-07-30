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

package org.springframework.core.annotation;

import java.lang.reflect.AnnotatedElement;
import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;

import org.springframework.core.DecoratingProxy;
import org.springframework.core.OrderComparator;
import org.springframework.core.annotation.MergedAnnotations.SearchStrategy;

/**
 * {@code AnnotationAwareOrderComparator} is an extension of
 * {@link OrderComparator} that supports Spring's
 * {@link org.springframework.core.Ordered} interface as well as the
 * {@link Order @Order} and {@link jakarta.annotation.Priority @Priority}
 * annotations, with an order value provided by an {@code Ordered}
 * instance overriding a statically defined annotation value (if any).
 *
 * <p>Consult the Javadoc for {@link OrderComparator} for details on the
 * sort semantics for non-ordered objects.
 *
 * <p><b>中文说明：</b>支持注解的排序比较器，是 {@link OrderComparator} 的扩展。
 *
 * <p>核心职责：决定 Spring 容器中多个组件的执行顺序（谁先谁后）。
 *
 * <p>支持三种排序方式（优先级从高到低）：
 * <ol>
 *   <li>实现 {@link Ordered} 接口，重写 {@code getOrder()} 方法（优先级最高）</li>
 *   <li>标注 {@code @Order} 注解（Spring 自定义注解）</li>
 *   <li>标注 {@code @Priority} 注解（JSR-250 标准注解，优先级最低）</li>
 * </ol>
 *
 * <p>数值越小，优先级越高，越先执行。
 *
 * <p>使用场景：
 * <ul>
 *   <li>BeanPostProcessor 的执行顺序</li>
 *   <li>BeanFactoryPostProcessor 的执行顺序</li>
 *   <li>ApplicationListener 的执行顺序</li>
 *   <li>{@code @Autowired} 多候选时通过 {@code @Priority} 选择注入哪个</li>
 * </ul>
 *
 * @author Juergen Hoeller
 * @author Oliver Gierke
 * @author Stephane Nicoll
 * @since 2.0.1
 * @see org.springframework.core.Ordered
 * @see org.springframework.core.annotation.Order
 * @see jakarta.annotation.Priority
 */
public class AnnotationAwareOrderComparator extends OrderComparator {

	/**
	 * Shared default instance of {@code AnnotationAwareOrderComparator}.
	 *
	 * <p><b>中文说明：</b>全局共享的单例实例。
	 * Spring 内部排序时直接用 {@code INSTANCE.sort(list)}，避免重复创建对象。
	 */
	public static final AnnotationAwareOrderComparator INSTANCE = new AnnotationAwareOrderComparator();


	/**
	 * This implementation checks for {@link Order @Order} or
	 * {@link jakarta.annotation.Priority @Priority} on various kinds of
	 * elements, in addition to the {@link org.springframework.core.Ordered}
	 * check in the superclass.
	 *
	 * <p><b>中文说明：</b>获取对象的排序值。优先级：Ordered 接口 > @Order 注解 > @Priority 注解。
	 *
	 * @param obj 要获取排序值的对象（Bean 实例、Class、BeanDefinition 等）
	 * @return 排序值，数值越小优先级越高；如果没有任何排序信息则返回 null
	 */
	@Override
	protected @Nullable Integer findOrder(Object obj) {
		// 第1步：问父类 —— 这个对象实现了 Ordered 接口吗？有 getOrder() 方法吗？
		Integer order = super.findOrder(obj);
		if (order != null) {
			return order;  // Ordered 接口优先级最高，直接返回
		}
		// 第2步：查注解 —— 有没有 @Order 或 @Priority？
		return findOrderFromAnnotation(obj);
	}

	/**
	 * <b>中文说明：</b>从对象的注解中查找排序值。
	 * 扫描对象类上的 @Order 注解，如果没有且对象是 DecoratingProxy，
	 * 则递归查找被装饰的实际类。
	 */
	private @Nullable Integer findOrderFromAnnotation(Object obj) {
		AnnotatedElement element = (obj instanceof AnnotatedElement ae ? ae : obj.getClass());
		MergedAnnotations annotations = MergedAnnotations.from(element, SearchStrategy.TYPE_HIERARCHY);
		Integer order = OrderUtils.getOrderFromAnnotations(element, annotations);
		if (order == null && obj instanceof DecoratingProxy decoratingProxy) {
			return findOrderFromAnnotation(decoratingProxy.getDecoratedClass());
		}
		return order;
	}

	/**
	 * This implementation retrieves an @{@link jakarta.annotation.Priority}
	 * value, allowing for additional semantics over the regular @{@link Order}
	 * annotation: typically, selecting one object over another in case of
	 * multiple matches but only one object to be returned.
	 *
	 * <p><b>中文说明：</b>获取 {@code @Priority} 注解的值。
	 * 与 {@code @Order} 不同，{@code @Priority} 除了排序还有"选优"语义：
	 * 当 {@code @Autowired} 有多个候选 Bean 时，{@code @Priority} 值最小的那个会被优先注入。
	 *
	 * @param obj 要获取优先级的对象
	 * @return @Priority 的值；如果没有该注解则返回 null
	 */
	@Override
	public @Nullable Integer getPriority(Object obj) {
		// 如果传入的是 Class，直接从类上获取 @Priority
		if (obj instanceof Class<?> clazz) {
			return OrderUtils.getPriority(clazz);
		}
		// 否则从对象的类上获取 @Priority
		Integer priority = OrderUtils.getPriority(obj.getClass());
		// 如果没有找到且对象是代理，递归查找被代理的实际类
		if (priority == null && obj instanceof DecoratingProxy decoratingProxy) {
			return getPriority(decoratingProxy.getDecoratedClass());
		}
		return priority;
	}


	/**
	 * Sort the given list with a default {@link AnnotationAwareOrderComparator}.
	 * <p>Optimized to skip sorting for lists with size 0 or 1,
	 * in order to avoid unnecessary array extraction.
	 *
	 * <p><b>中文说明：</b>对 List 按照 @Order / @Priority / Ordered 进行排序。
	 * 如果列表只有 0 或 1 个元素则跳过排序（优化）。
	 * Spring 内部大量使用此方法，例如排序 BeanPostProcessor、Listener 等。
	 *
	 * @param list the List to sort（要排序的列表）
	 * @see java.util.List#sort(java.util.Comparator)
	 */
	public static void sort(List<?> list) {
		if (list.size() > 1) {
			list.sort(INSTANCE);
		}
	}

	/**
	 * Sort the given array with a default AnnotationAwareOrderComparator.
	 * <p>Optimized to skip sorting for lists with size 0 or 1,
	 * in order to avoid unnecessary array extraction.
	 *
	 * <p><b>中文说明：</b>对数组按照 @Order / @Priority / Ordered 进行排序。
	 *
	 * @param array the array to sort（要排序的数组）
	 * @see java.util.Arrays#sort(Object[], java.util.Comparator)
	 */
	public static void sort(Object[] array) {
		if (array.length > 1) {
			Arrays.sort(array, INSTANCE);
		}
	}

	/**
	 * Sort the given array or List with a default AnnotationAwareOrderComparator,
	 * if necessary. Simply skips sorting when given any other value.
	 * <p>Optimized to skip sorting for lists with size 0 or 1,
	 * in order to avoid unnecessary array extraction.
	 *
	 * <p><b>中文说明：</b>智能排序：自动判断传入的是数组还是 List，然后排序。
	 * 如果传入的既不是数组也不是 List，则什么都不做。
	 *
	 * @param value the array or List to sort（要排序的数组或列表）
	 * @see java.util.Arrays#sort(Object[], java.util.Comparator)
	 */
	public static void sortIfNecessary(Object value) {
		if (value instanceof Object[] objects) {
			sort(objects);
		}
		else if (value instanceof List<?> list) {
			sort(list);
		}
	}

}
