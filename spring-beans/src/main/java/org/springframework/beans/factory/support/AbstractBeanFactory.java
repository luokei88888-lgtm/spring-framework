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

import java.beans.PropertyEditor;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

import org.jspecify.annotations.Nullable;

import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeansException;
import org.springframework.beans.PropertyEditorRegistrar;
import org.springframework.beans.PropertyEditorRegistry;
import org.springframework.beans.PropertyEditorRegistrySupport;
import org.springframework.beans.SimpleTypeConverter;
import org.springframework.beans.TypeConverter;
import org.springframework.beans.TypeMismatchException;
import org.springframework.beans.factory.BeanCreationException;
import org.springframework.beans.factory.BeanCurrentlyInCreationException;
import org.springframework.beans.factory.BeanDefinitionStoreException;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryUtils;
import org.springframework.beans.factory.BeanIsAbstractException;
import org.springframework.beans.factory.BeanIsNotAFactoryException;
import org.springframework.beans.factory.BeanNotOfRequiredTypeException;
import org.springframework.beans.factory.CannotLoadBeanClassException;
import org.springframework.beans.factory.FactoryBean;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.SmartFactoryBean;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanDefinitionHolder;
import org.springframework.beans.factory.config.BeanExpressionContext;
import org.springframework.beans.factory.config.BeanExpressionResolver;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.beans.factory.config.DestructionAwareBeanPostProcessor;
import org.springframework.beans.factory.config.InstantiationAwareBeanPostProcessor;
import org.springframework.beans.factory.config.Scope;
import org.springframework.beans.factory.config.SmartInstantiationAwareBeanPostProcessor;
import org.springframework.core.DecoratingClassLoader;
import org.springframework.core.NamedThreadLocal;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.ResolvableType;
import org.springframework.core.convert.ConversionService;
import org.springframework.core.log.LogMessage;
import org.springframework.core.metrics.ApplicationStartup;
import org.springframework.core.metrics.StartupStep;
import org.springframework.util.Assert;
import org.springframework.util.ClassUtils;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;
import org.springframework.util.StringUtils;
import org.springframework.util.StringValueResolver;

/**
 * Abstract base class for {@link org.springframework.beans.factory.BeanFactory}
 * implementations, providing the full capabilities of the
 * {@link org.springframework.beans.factory.config.ConfigurableBeanFactory} SPI.
 * Does <i>not</i> assume a listable bean factory: can therefore also be used
 * as base class for bean factory implementations which obtain bean definitions
 * from some backend resource (where bean definition access is an expensive operation).
 *
 * <p>This class provides a singleton cache (through its base class
 * {@link org.springframework.beans.factory.support.DefaultSingletonBeanRegistry},
 * singleton/prototype determination, {@link org.springframework.beans.factory.FactoryBean}
 * handling, aliases, bean definition merging for child bean definitions,
 * and bean destruction ({@link org.springframework.beans.factory.DisposableBean}
 * interface, custom destroy methods). Furthermore, it can manage a bean factory
 * hierarchy (delegating to the parent in case of an unknown bean), through implementing
 * the {@link org.springframework.beans.factory.HierarchicalBeanFactory} interface.
 *
 * <p>The main template methods to be implemented by subclasses are
 * {@link #getBeanDefinition} and {@link #createBean}, retrieving a bean definition
 * for a given bean name and creating a bean instance for a given bean definition,
 * respectively. Default implementations of those operations can be found in
 * {@link DefaultListableBeanFactory} and {@link AbstractAutowireCapableBeanFactory}.
 *
 * @author Rod Johnson
 * @author Juergen Hoeller
 * @author Costin Leau
 * @author Chris Beams
 * @author Phillip Webb
 * @author Sam Brannen
 * @since 15 April 2001
 * @see #getBeanDefinition
 * @see #createBean
 * @see AbstractAutowireCapableBeanFactory#createBean
 * @see DefaultListableBeanFactory#getBeanDefinition
 *
 * <h3>中文说明</h3>
 * <p>AbstractBeanFactory 是 Spring IoC 容器中 BeanFactory 体系的核心抽象基类，继承自
 * {@link FactoryBeanRegistrySupport}，实现了 {@link ConfigurableBeanFactory} 接口。
 *
 * <p><b>在框架中的位置：</b>
 * <ul>
 *   <li>位于 BeanFactory 继承体系的中间层，向上承接 {@link DefaultSingletonBeanRegistry} 的单例缓存能力，
 *       向下为 {@link AbstractAutowireCapableBeanFactory}（负责自动装配和 Bean 创建）和
 *       {@link DefaultListableBeanFactory}（最终的完整实现）提供基础。</li>
 *   <li>它不假设 BeanFactory 是可列举的（Listable），因此也可以作为从后端资源（如数据库、远程服务）
 *       获取 BeanDefinition 的 BeanFactory 实现的基类。</li>
 * </ul>
 *
 * <p><b>核心职责：</b>
 * <ul>
 *   <li>提供 {@link #getBean} 入口方法族，是客户端获取 Bean 的统一入口</li>
 *   <li>定义 {@link #doGetBean} 模板方法，实现获取 Bean 的完整流程（检查缓存、处理依赖、
 *       根据 scope 创建实例、处理 FactoryBean 等）</li>
 *   <li>管理 BeanFactory 层级结构（父子工厂），当本工厂找不到 Bean 时委派给父工厂</li>
 *   <li>维护合并后的 BeanDefinition 缓存（{@link #mergedBeanDefinitions}）</li>
 *   <li>管理 BeanPostProcessor 的注册和缓存</li>
 *   <li>提供 FactoryBean 的解引用处理</li>
 *   <li>声明子类必须实现的模板方法：{@link #getBeanDefinition} 和 {@link #createBean}</li>
 * </ul>
 */
public abstract class AbstractBeanFactory extends FactoryBeanRegistrySupport implements ConfigurableBeanFactory {

	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
	//  容器层级与类加载
	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

	/**
	 * 父 BeanFactory（父子容器支持）。
	 * 作用：子容器找不到 Bean 时，会委派给父容器查找。
	 * 例如：Spring MVC 的 DispatcherServlet 容器（子）→ Root ApplicationContext（父）。
	 */
	private @Nullable BeanFactory parentBeanFactory;

	/**
	 * 加载 Bean 类的 ClassLoader。
	 * 作用：根据 BeanDefinition 中的类名字符串，加载对应的 Class 对象。
	 * 默认使用线程上下文类加载器（ClassUtils.getDefaultClassLoader()）。
	 */
	private @Nullable ClassLoader beanClassLoader = ClassUtils.getDefaultClassLoader();

	/**
	 * 临时 ClassLoader（用于加载时织入 LTW 场景）。
	 * 作用：在类型匹配阶段临时使用，确保 Bean 类尽可能延迟加载。
	 * Bootstrap 阶段完成后会被设为 null。
	 */
	private @Nullable ClassLoader tempClassLoader;


	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
	//  Bean 元数据缓存与表达式
	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

	/**
	 * 是否缓存 Bean 元数据（默认 true）。
	 * 作用：开启后，合并后的 BeanDefinition、解析后的 Class 等会被缓存，提高性能。
	 * 关闭后，每次创建 Bean 都重新解析（支持热刷新场景）。
	 */
	private boolean cacheBeanMetadata = true;

	/**
	 * SpEL 表达式解析器。
	 * 作用：解析 BeanDefinition 值中的 #{...} 表达式。
	 * 例如：@Value("#{systemProperties['user.name']}")
	 * 在 refresh() 步骤3（prepareBeanFactory）中设置。
	 */
	private @Nullable BeanExpressionResolver beanExpressionResolver;


	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
	//  类型转换（PropertyEditor + ConversionService）
	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

	/**
	 * Spring 类型转换服务（替代 PropertyEditor 的现代方案）。
	 * 作用：将属性值从一种类型转换为另一种类型（如 String → Integer）。
	 * 设置后会覆盖默认的 PropertyEditor 机制。
	 */
	private @Nullable ConversionService conversionService;

	/**
	 * 默认的 PropertyEditor 注册器集合。
	 * 作用：容器内置的属性编辑器注册器（如 ResourceEditorRegistrar）。
	 * 每次创建 Bean 时都会应用。
	 */
	private final Set<PropertyEditorRegistrar> defaultEditorRegistrars = new LinkedHashSet<>(4);

	/**
	 * 自定义的 PropertyEditor 注册器集合。
	 * 作用：用户通过 addPropertyEditorRegistrar() 注册的属性编辑器注册器。
	 * 每次创建 Bean 时都会调用，避免了共享实例的同步问题。
	 */
	private final Set<PropertyEditorRegistrar> propertyEditorRegistrars = new LinkedHashSet<>(4);

	/**
	 * 自定义的 PropertyEditor 映射：属性类型 → PropertyEditor 类。
	 * 作用：用户通过 registerCustomEditor() 注册的属性编辑器。
	 * 例如：Date.class → DateEditor.class
	 * ⚠️ 使用共享实例，需要同步。
	 */
	private final Map<Class<?>, Class<? extends PropertyEditor>> customEditors = new HashMap<>(4);

	/**
	 * 自定义的类型转换器（覆盖默认的 PropertyEditor 机制）。
	 * 作用：用户通过 setTypeConverter() 设置的类型转换器。
	 * 设置后，PropertyEditor 和 ConversionService 都会被忽略。
	 */
	private @Nullable TypeConverter typeConverter;


	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
	//  占位符解析
	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

	/**
	 * 占位符解析器列表。
	 * 作用：解析 ${...} 占位符（如 @Value("${server.port}")）。
	 * PropertySourcesPlaceholderConfigurer 会注册一个解析器到这里。
	 * 多个解析器按顺序链式执行。
	 */
	private final List<StringValueResolver> embeddedValueResolvers = new CopyOnWriteArrayList<>();


	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
	//  BeanPostProcessor（Bean 后处理器）
	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

	/**
	 * 已注册的 BeanPostProcessor 列表。
	 * 作用：在每个 Bean 创建时被调用，用于增强 Bean（如 @Autowired 注入、AOP 代理）。
	 * 在 refresh() 步骤6（registerBeanPostProcessors）中批量注册。
	 * 主要的 BPP：
	 *   - AutowiredAnnotationBeanPostProcessor → 处理 @Autowired、@Value
	 *   - CommonAnnotationBeanPostProcessor → 处理 @Resource、@PostConstruct
	 *   - AnnotationAwareAspectJAutoProxyCreator → 创建 AOP 代理
	 */
	private final List<BeanPostProcessor> beanPostProcessors = new BeanPostProcessorCacheAwareList();

	/**
	 * BeanPostProcessor 的缓存（按类型预分类）。
	 * 作用：将 BPP 按功能分类缓存（如 InstantiationAwareBPP、DestructionAwareBPP 等），
	 * 避免每次使用时都遍历列表，提高性能。
	 */
	private @Nullable BeanPostProcessorCache beanPostProcessorCache;


	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
	//  作用域管理
	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

	/**
	 * 自定义作用域映射：作用域名称 → Scope 实现。
	 * 作用：除了内置的 singleton 和 prototype，还可以注册自定义作用域。
	 * 例如：Spring Web 注册了 "request"、"session"、"application" 作用域。
	 */
	private final Map<String, Scope> scopes = new LinkedHashMap<>(8);


	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
	//  启动指标
	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

	/**
	 * 应用启动指标收集器。
	 * 作用：记录启动过程中每一步的耗时（如 Bean 创建、依赖注入等）。
	 * 用于性能分析和调优。
	 */
	private ApplicationStartup applicationStartup = ApplicationStartup.DEFAULT;


	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
	//  BeanDefinition 合并缓存与创建状态
	// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

	/**
	 * 合并后的 BeanDefinition 缓存：Bean 名称 → RootBeanDefinition。
	 * 作用：缓存子定义 + 父定义合并后的结果，避免每次创建 Bean 都重新合并。
	 * 当 BeanDefinition 被修改时，缓存会失效（stale = true），下次重新合并。
	 */
	private final Map<String, RootBeanDefinition> mergedBeanDefinitions = new ConcurrentHashMap<>(256);

	/**
	 * 已经创建过的 Bean 名称集合。
	 * 作用：记录哪些 Bean 已经创建过（或正在创建），用于：
	 *   1. 判断是否可以使用元数据缓存（isBeanEligibleForMetadataCaching）
	 *   2. 标记 Bean 正在创建（markBeanAsCreated）
	 *   3. 跳过已创建的 Bean 的重新合并
	 */
	private final Set<String> alreadyCreated = ConcurrentHashMap.newKeySet(256);

	/**
	 * 当前正在创建的原型 Bean 名称（ThreadLocal）。
	 * 作用：检测原型作用域的循环依赖。
	 * 由于原型 Bean 不支持循环依赖，如果检测到 A 正在创建时又需要创建 A，直接报错。
	 * 使用 ThreadLocal 是因为每个线程的创建状态独立。
	 */
	private final ThreadLocal<Object> prototypesCurrentlyInCreation =
			new NamedThreadLocal<>("Prototype beans currently in creation");


	/**
	 * Create a new AbstractBeanFactory.
	 */
	public AbstractBeanFactory() {
	}

	/**
	 * Create a new AbstractBeanFactory with the given parent.
	 * @param parentBeanFactory parent bean factory, or {@code null} if none
	 * @see #getBean
	 */
	public AbstractBeanFactory(@Nullable BeanFactory parentBeanFactory) {
		this.parentBeanFactory = parentBeanFactory;
	}


	//---------------------------------------------------------------------
	// BeanFactory 接口实现（Bean 获取的核心入口）
	//---------------------------------------------------------------------

	/**
	 * 【第3步 · 学习主线】获取 Bean 的入口方法。内部调用 doGetBean()。
	 *
	 * 根据 Bean 名称获取 Bean 实例。这是客户端调用最频繁的 getBean 重载。
	 * 实际工作委派给 {@link #doGetBean} 完成。
	 */
	@Override
	public Object getBean(String name) throws BeansException {
		return doGetBean(name, null, null, false);
	}

	/**
	 * 根据 Bean 名称和所需类型获取 Bean 实例。
	 * 如果获取到的实例不是 requiredType 类型，会尝试通过 TypeConverter 进行类型转换。
	 */
	@Override
	public <T> T getBean(String name, Class<T> requiredType) throws BeansException {
		return doGetBean(name, requiredType, null, false);
	}

	/**
	 * 根据 Bean 名称获取实例，并通过 ParameterizedTypeReference 进行泛型类型校验。
	 * 适用于需要精确泛型匹配的场景，如 {@code getBean("myBean", new ParameterizedTypeReference<List<String>>(){})}。
	 */
	@Override
	@SuppressWarnings("unchecked")
	public <T> T getBean(String name, ParameterizedTypeReference<T> typeReference) throws BeansException {
		Object bean = getBean(name);
		Type requiredType = typeReference.getType();
		if (!ResolvableType.forType(requiredType).isInstance(bean)) {
			throw new BeanNotOfRequiredTypeException(name, requiredType, bean.getClass());
		}
		return (T) bean;
	}

	/**
	 * 根据 Bean 名称和显式构造参数获取 Bean 实例。
	 * 仅在创建新实例时使用 args，从缓存获取已有单例时忽略 args。
	 */
	@Override
	public Object getBean(String name, @Nullable Object @Nullable ... args) throws BeansException {
		return doGetBean(name, null, args, false);
	}

	/**
	 * 根据 Bean 名称、所需类型和显式构造参数获取 Bean 实例。
	 * 这是参数最完整的 getBean 重载版本。
	 */
	public <T> T getBean(String name, @Nullable Class<T> requiredType, @Nullable Object @Nullable ... args)
			throws BeansException {

		return doGetBean(name, requiredType, args, false);
	}

	/**
	 * 【第4步 · 学习主线】获取 Bean 的核心实现（模板方法）。
	 *
	 * 执行流程：
	 * 1. getSingleton() — 先查单例缓存（一级缓存）
	 * 2. 如果缓存没有 → 检查是否有父 BeanFactory
	 * 3. 标记 Bean 正在创建 markBeanAsCreated()
	 * 4. 获取合并后的 BeanDefinition
	 * 5. 处理 depends-on 依赖（先创建依赖的 Bean）
	 * 6. 根据作用域创建 Bean：
	 *    - singleton → getSingleton() + createBean()
	 *    - prototype → createBean()
	 *    - 其他作用域 → scope.get() + createBean()
	 * 7. 类型转换后返回
	 *
	 * 获取 Bean 实例的核心实现方法（模板方法模式的核心）。
	 *
	 * <p><b>执行流程：</b>
	 * <ol>
	 *   <li>将传入的 name 转换为规范的 beanName（去除 "&" 前缀、解析别名）</li>
	 *   <li>尝试从单例缓存中获取已有的单例实例（{@link #getSingleton}），
	 *       如果找到且无需创建参数，直接返回（此处也是循环引用的早期暴露点）</li>
	 *   <li>如果缓存未命中，检查当前线程是否正在创建同名 prototype Bean（防止循环依赖）</li>
	 *   <li>如果当前工厂不包含该 BeanDefinition，委派给父工厂获取</li>
	 *   <li>标记该 Bean 为"正在创建"（{@link #markBeanAsCreated}）</li>
	 *   <li>获取合并后的 {@link RootBeanDefinition}</li>
	 *   <li>递归初始化该 Bean 所依赖的所有 depends-on Bean</li>
	 *   <li>根据 Bean 的 scope 创建实例：
	 *     <ul>
	 *       <li><b>singleton</b>：通过 {@link #getSingleton(String, ObjectFactory)} 创建并缓存</li>
	 *       <li><b>prototype</b>：每次调用都创建新实例</li>
	 *       <li><b>自定义 scope</b>：委派给对应 {@link Scope} 实现</li>
	 *     </ul>
	 *   </li>
	 *   <li>对创建出的实例进行类型检查/转换后返回</li>
	 * </ol>
	 *
	 * <p>子类 {@link AbstractAutowireCapableBeanFactory} 实现了 {@link #createBean} 方法，
	 * 负责实际的 Bean 实例化（构造器注入、属性填充、初始化回调等）。
	 */
	@SuppressWarnings("unchecked")
	/**
	 * 【第4步 · 学习主线】获取 Bean 的核心实现（模板方法）。
	 *
	 * <p>这是 IoC 容器中最核心的方法，所有 getBean() 最终都会调用到这里。
	 *
	 * <p>执行流程：
	 * <ol>
	 *   <li>转换名称（去掉 & 前缀，解析别名）</li>
	 *   <li>从单例缓存中查找（一级缓存 → 二级缓存 → 三级缓存）</li>
	 *   <li>如果缓存没有：
	 *     <ul>
	 *       <li>检查原型作用域循环依赖</li>
	 *       <li>检查父容器</li>
	 *       <li>标记 Bean 正在创建</li>
	 *       <li>处理 depends-on 依赖</li>
	 *       <li>根据作用域创建 Bean（singleton/prototype/自定义）</li>
	 *     </ul>
	 *   </li>
	 *   <li>类型转换后返回</li>
	 * </ol>
	 */
	protected <T> T doGetBean(
			String name, @Nullable Class<T> requiredType, @Nullable Object @Nullable [] args, boolean typeCheckOnly)
			throws BeansException {

		// ━━━━━━━━━━ 第1步：转换名称 ━━━━━━━━━━━
		// 去掉 & 前缀（&userService → userService），解析别名
		String beanName = transformedBeanName(name);
		Object beanInstance;

		// ━━━━━━━━━━ 第2步：从单例缓存中查找 ━━━━━━━━━━━
		// 从三级缓存中查找（一级 → 二级 → 三级）
		Object sharedInstance = getSingleton(beanName);
		if (sharedInstance != null && args == null) {
			// 缓存命中！且没有传构造参数 → 直接使用缓存的实例
			if (logger.isTraceEnabled()) {
				if (isSingletonCurrentlyInCreation(beanName)) {
					// Bean 正在创建中 → 说明拿到的是早期引用（循环依赖场景）
					logger.trace("Returning eagerly cached instance of singleton bean '" + beanName +
							"' that is not fully initialized yet - a consequence of a circular reference");
				}
				else {
					// 正常缓存命中
					logger.trace("Returning cached instance of singleton bean '" + beanName + "'");
				}
			}
			// 如果是 FactoryBean → 调用 getObject() 返回生产的对象；普通 Bean → 直接返回
			beanInstance = getObjectForBeanInstance(sharedInstance, requiredType, name, beanName, null);
		}

		else {
			// ━━━━━━━━━━ 第3步：缓存没有，开始创建 Bean ━━━━━━━━━━━

			// 3a. 检查原型作用域循环依赖（原型 Bean 不支持循环依赖，直接报错）
			if (isPrototypeCurrentlyInCreation(beanName)) {
				throw new BeanCurrentlyInCreationException(beanName);
			}

			// 3b. 检查父容器（如果本地没有这个 Bean 的定义，委派给父容器）
			BeanFactory parentBeanFactory = getParentBeanFactory();
			if (parentBeanFactory != null && !containsBeanDefinition(beanName)) {
				// 本地没有找到 → 去父容器找
				String nameToLookup = originalBeanName(name);
				if (parentBeanFactory instanceof AbstractBeanFactory abf) {
					// 父容器也是 AbstractBeanFactory → 直接调用父容器的 doGetBean
					return abf.doGetBean(nameToLookup, requiredType, args, typeCheckOnly);
				}
				else if (args != null) {
					// 有构造参数 → 委派父容器的 getBean(name, args)
					return (T) parentBeanFactory.getBean(nameToLookup, args);
				}
				else if (requiredType != null) {
					// 有类型要求 → 委派父容器的 getBean(name, type)
					return parentBeanFactory.getBean(nameToLookup, requiredType);
				}
				else {
					// 无特殊要求 → 委派父容器的 getBean(name)
					return (T) parentBeanFactory.getBean(nameToLookup);
				}
			}

			// 3c. 标记 Bean 正在创建（加入 alreadyCreated 集合）
			if (!typeCheckOnly) {
				markBeanAsCreated(beanName);
			}

			// 3d. 启动性能监控（跳过，不用管）
			StartupStep beanCreation = this.applicationStartup.start("spring.beans.instantiate")
					.tag("beanName", name);
			try {
				if (requiredType != null) {
					beanCreation.tag("beanType", requiredType::toString);
				}

				// 3e. 获取合并后的 BeanDefinition（子定义 + 父定义合并）
				RootBeanDefinition mbd = getMergedLocalBeanDefinition(beanName);
				checkMergedBeanDefinition(mbd, beanName, args);

				// ━━━━━━━━━━ 第4步：处理 depends-on 依赖 ━━━━━━━━━━━
				// @DependsOn 声明的依赖必须先创建
				String[] dependsOn = mbd.getDependsOn();
				if (dependsOn != null) {
					for (String dep : dependsOn) {
						// 检查是否存在循环 depends-on（A depends-on B，B depends-on A）
						if (isDependent(beanName, dep)) {
							throw new BeanCreationException(mbd.getResourceDescription(), beanName,
									"Circular depends-on relationship between '" + beanName + "' and '" + dep + "'");
						}
						// 注册依赖关系（用于控制销毁顺序）
						registerDependentBean(dep, beanName);
						try {
							// 先创建依赖的 Bean（递归调用 getBean）
							getBean(dep);
						}
						catch (NoSuchBeanDefinitionException ex) {
							// 依赖的 Bean 不存在 → 报错
							throw new BeanCreationException(mbd.getResourceDescription(), beanName,
									"'" + beanName + "' depends on missing bean '" + dep + "'", ex);
						}
						catch (BeanCreationException ex) {
							if (requiredType != null) {
								// 依赖的 Bean 创建失败 → 包装异常信息
								throw new BeanCreationException(mbd.getResourceDescription(), beanName,
										"Failed to initialize dependency '" + ex.getBeanName() + "' of " +
												requiredType.getSimpleName() + " bean '" + beanName + "': " +
												ex.getMessage(), ex);
							}
							throw ex;
						}
					}
				}

				// ━━━━━━━━━━ 第5步：根据作用域创建 Bean（核心！）━━━━━━━━━━━

				// 分支1：单例作用域（最常见）
				if (mbd.isSingleton()) {
					// 使用 getSingleton 的 ObjectFactory 版本：
					// 1. 先在三级缓存中占位
					// 2. 调用 createBean 创建 Bean
					// 3. 创建完成后放入一级缓存
					sharedInstance = getSingleton(beanName, () -> {
						try {
							// 【第5步 · 学习主线】创建 Bean，F7 进入 AbstractAutowireCapableBeanFactory.createBean()
							return createBean(beanName, mbd, args);
						}
						catch (BeansException ex) {
							// 创建失败 → 清除缓存中可能残留的半成品
							destroySingleton(beanName);
							throw ex;
						}
					});
					// 如果是 FactoryBean → 调用 getObject()；普通 Bean → 直接返回
					beanInstance = getObjectForBeanInstance(sharedInstance, requiredType, name, beanName, mbd);
				}

				// 分支2：原型作用域（每次获取都创建新实例）
				else if (mbd.isPrototype()) {
					Object prototypeInstance = null;
					try {
						// 标记原型 Bean 正在创建（用于检测循环依赖）
						beforePrototypeCreation(beanName);
						// 创建新实例
						prototypeInstance = createBean(beanName, mbd, args);
					}
					finally {
						// 移除创建标记
						afterPrototypeCreation(beanName);
					}
					beanInstance = getObjectForBeanInstance(prototypeInstance, requiredType, name, beanName, mbd);
				}

				// 分支3：自定义作用域（如 request、session、application）
				else {
					String scopeName = mbd.getScope();
					if (!StringUtils.hasLength(scopeName)) {
						throw new IllegalStateException("No scope name defined for bean '" + beanName + "'");
					}
					// 获取作用域实现（如 RequestScope、SessionScope）
					Scope scope = this.scopes.get(scopeName);
					if (scope == null) {
						throw new IllegalStateException("No Scope registered for scope name '" + scopeName + "'");
					}
					try {
						// 委托给 Scope 实现来创建/获取 Bean
						Object scopedInstance = scope.get(beanName, () -> {
							beforePrototypeCreation(beanName);
							try {
								return createBean(beanName, mbd, args);
							}
							finally {
								afterPrototypeCreation(beanName);
							}
						});
						beanInstance = getObjectForBeanInstance(scopedInstance, requiredType, name, beanName, mbd);
					}
					catch (IllegalStateException ex) {
						throw new ScopeNotActiveException(beanName, scopeName, ex);
					}
				}
			}
			catch (BeansException ex) {
				// 创建失败 → 记录异常信息，清理创建标记
				beanCreation.tag("exception", ex.getClass().toString());
				beanCreation.tag("message", String.valueOf(ex.getMessage()));
				cleanupAfterBeanCreationFailure(beanName);
				throw ex;
			}
			finally {
				// 结束性能监控
				beanCreation.end();
				// 如果不缓存 Bean 元数据 → 清除合并后的 BeanDefinition
				if (!isCacheBeanMetadata()) {
					clearMergedBeanDefinition(beanName);
				}
			}
		}

		// ━━━━━━━━━━ 第6步：类型转换后返回 ━━━━━━━━━━━
		// 如果 requiredType 不为 null，尝试将 Bean 转换为指定类型
		return adaptBeanInstance(name, beanInstance, requiredType);
	}

	/**
	 * 将 Bean 实例适配为请求的类型。如果 Bean 实例与 requiredType 不匹配，
	 * 会尝试通过 {@link TypeConverter} 进行类型转换。
	 *
	 * <p><b>【第6步 · 学习主线】</b>将 Bean 实例适配为请求的类型。
	 * 如果 requiredType 不为 null 且 Bean 实例不匹配该类型，
	 * 会尝试通过 TypeConverter 进行类型转换。
	 *
	 * <p>例如：getBean("userService", UserServiceInterface.class)
	 * 如果 UserService 实现了 UserServiceInterface → 直接返回
	 * 如果不匹配 → 尝试类型转换 → 转换失败则抛 BeanNotOfRequiredTypeException
	 */
	@SuppressWarnings("unchecked")
	<T> T adaptBeanInstance(String name, Object bean, @Nullable Class<?> requiredType) {
		// 检查 Bean 实例是否匹配要求的类型
		if (requiredType != null && !requiredType.isInstance(bean)) {
			try {
				// 不匹配 → 尝试类型转换
				Object convertedBean = getTypeConverter().convertIfNecessary(bean, requiredType);
				if (convertedBean == null) {
					// 转换结果为 null → 报错
					throw new BeanNotOfRequiredTypeException(name, requiredType, bean.getClass());
				}
				return (T) convertedBean;
			}
			catch (TypeMismatchException ex) {
				if (logger.isTraceEnabled()) {
					logger.trace("Failed to convert bean '" + name + "' to required type '" +
							requiredType.getTypeName() + "'", ex);
				}
				// 类型转换失败 → 报错
				throw new BeanNotOfRequiredTypeException(name, requiredType, bean.getClass());
			}
		}
		// 类型匹配（或无类型要求）→ 直接返回
		return (T) bean;
	}

	/**
	 * 判断此 BeanFactory（包含父工厂）中是否存在指定名称的 Bean。
	 * 先检查本地单例缓存和 BeanDefinition 注册表，未找到则委派给父工厂。
	 */
	@Override
	public boolean containsBean(String name) {
		String beanName = transformedBeanName(name);
		if (containsSingleton(beanName) || containsBeanDefinition(beanName)) {
			return (!BeanFactoryUtils.isFactoryDereference(name) || isFactoryBean(name));
		}
		// Not found -> check parent.
		BeanFactory parentBeanFactory = getParentBeanFactory();
		return (parentBeanFactory != null && parentBeanFactory.containsBean(originalBeanName(name)));
	}

	/**
	 * 判断指定名称的 Bean 是否为单例。对于 FactoryBean，需要区分
	 * 是询问 FactoryBean 本身的 scope 还是其产出对象的 scope。
	 */
	@Override
	public boolean isSingleton(String name) throws NoSuchBeanDefinitionException {
		String beanName = transformedBeanName(name);

		Object beanInstance = getSingleton(beanName, false);
		if (beanInstance != null) {
			if (beanInstance instanceof FactoryBean<?> factoryBean) {
				return (BeanFactoryUtils.isFactoryDereference(name) || factoryBean.isSingleton());
			}
			else {
				return !BeanFactoryUtils.isFactoryDereference(name);
			}
		}

		// No singleton instance found -> check bean definition.
		BeanFactory parentBeanFactory = getParentBeanFactory();
		if (parentBeanFactory != null && !containsBeanDefinition(beanName)) {
			// No bean definition found in this factory -> delegate to parent.
			return parentBeanFactory.isSingleton(originalBeanName(name));
		}

		RootBeanDefinition mbd = getMergedLocalBeanDefinition(beanName);

		// In case of FactoryBean, return singleton status of created object if not a dereference.
		if (mbd.isSingleton()) {
			if (isFactoryBean(beanName, mbd)) {
				if (BeanFactoryUtils.isFactoryDereference(name)) {
					return true;
				}
				FactoryBean<?> factoryBean = (FactoryBean<?>) getBean(FACTORY_BEAN_PREFIX + beanName);
				return factoryBean.isSingleton();
			}
			else {
				return !BeanFactoryUtils.isFactoryDereference(name);
			}
		}
		else {
			return false;
		}
	}

	/**
	 * 判断指定名称的 Bean 是否为原型（prototype）作用域。
	 * 对于 FactoryBean，即使其本身是单例，其产出对象仍可能是原型。
	 */
	@Override
	public boolean isPrototype(String name) throws NoSuchBeanDefinitionException {
		String beanName = transformedBeanName(name);

		BeanFactory parentBeanFactory = getParentBeanFactory();
		if (parentBeanFactory != null && !containsBeanDefinition(beanName)) {
			// No bean definition found in this factory -> delegate to parent.
			return parentBeanFactory.isPrototype(originalBeanName(name));
		}

		RootBeanDefinition mbd = getMergedLocalBeanDefinition(beanName);
		if (mbd.isPrototype()) {
			// In case of FactoryBean, return singleton status of created object if not a dereference.
			return (!BeanFactoryUtils.isFactoryDereference(name) || isFactoryBean(beanName, mbd));
		}

		// Singleton or scoped - not a prototype.
		// However, FactoryBean may still produce a prototype object...
		if (BeanFactoryUtils.isFactoryDereference(name)) {
			return false;
		}
		if (isFactoryBean(beanName, mbd)) {
			FactoryBean<?> fb = (FactoryBean<?>) getBean(FACTORY_BEAN_PREFIX + beanName);
			return ((fb instanceof SmartFactoryBean<?> smartFactoryBean && smartFactoryBean.isPrototype()) ||
					!fb.isSingleton());
		}
		else {
			return false;
		}
	}

	@Override
	public boolean isTypeMatch(String name, ResolvableType typeToMatch) throws NoSuchBeanDefinitionException {
		return isTypeMatch(name, typeToMatch, true);
	}

	/**
	 * Internal extended variant of {@link #isTypeMatch(String, ResolvableType)}
	 * to check whether the bean with the given name matches the specified type. Allow
	 * additional constraints to be applied to ensure that beans are not created early.
	 * @param name the name of the bean to query
	 * @param typeToMatch the type to match against (as a {@code ResolvableType})
	 * @return {@code true} if the bean type matches, {@code false} if it
	 * doesn't match or cannot be determined yet
	 * @throws NoSuchBeanDefinitionException if there is no bean with the given name
	 * @since 5.2
	 * @see #getBean
	 * @see #getType
	 */
	/**
	 * 判断指定名称的 Bean 是否与给定类型匹配（支持泛型）。
	 * 内部扩展版本，允许通过 allowFactoryBeanInit 参数控制是否允许初始化 FactoryBean 来确定类型。
	 * <p>优先检查已有的单例实例；如果没有，通过预测 Bean 类型进行判断。
	 */
	protected boolean isTypeMatch(String name, ResolvableType typeToMatch, boolean allowFactoryBeanInit)
			throws NoSuchBeanDefinitionException {

		String beanName = transformedBeanName(name);
		boolean isFactoryDereference = BeanFactoryUtils.isFactoryDereference(name);

		// Check manually registered singletons.
		Object beanInstance = getSingleton(beanName, false);
		if (beanInstance != null && beanInstance.getClass() != NullBean.class) {

			// Determine target for FactoryBean match if necessary.
			if (beanInstance instanceof FactoryBean<?> factoryBean) {
				if (!isFactoryDereference) {
					Class<?> classToMatch = typeToMatch.resolve();
					if (factoryBean instanceof SmartFactoryBean<?> smartFactoryBean &&
							classToMatch != null && smartFactoryBean.supportsType(classToMatch)) {
						return true;
					}
					Class<?> type = getTypeForFactoryBean(factoryBean);
					if (type == null) {
						return false;
					}
					if (typeToMatch.isAssignableFrom(type)) {
						return true;
					}
					else if (typeToMatch.hasGenerics() && containsBeanDefinition(beanName)) {
						RootBeanDefinition mbd = getMergedLocalBeanDefinition(beanName);
						ResolvableType targetType = mbd.targetType;
						if (targetType == null) {
							targetType = mbd.factoryMethodReturnType;
						}
						if (targetType == null) {
							return false;
						}
						Class<?> targetClass = targetType.resolve();
						if (targetClass != null && FactoryBean.class.isAssignableFrom(targetClass)) {
							if (classToMatch != null && !FactoryBean.class.isAssignableFrom(classToMatch) &&
									!classToMatch.isAssignableFrom(targetType.toClass())) {
								return typeToMatch.isAssignableFrom(targetType.getGeneric());
							}
						}
						else {
							return typeToMatch.isAssignableFrom(targetType);
						}
					}
					return false;
				}
			}
			else if (isFactoryDereference) {
				return false;
			}

			// Actual matching against bean instance...
			if (typeToMatch.isInstance(beanInstance)) {
				// Direct match for exposed instance?
				return true;
			}
			else if (typeToMatch.hasGenerics() && containsBeanDefinition(beanName)) {
				// Generics potentially only match on the target class, not on the proxy...
				RootBeanDefinition mbd = getMergedLocalBeanDefinition(beanName);
				Class<?> targetType = mbd.getTargetType();
				if (targetType != null && targetType != ClassUtils.getUserClass(beanInstance)) {
					// Check raw class match as well, making sure it's exposed on the proxy.
					Class<?> classToMatch = typeToMatch.resolve();
					if (classToMatch != null && !classToMatch.isInstance(beanInstance)) {
						return false;
					}
					if (typeToMatch.isAssignableFrom(targetType)) {
						return true;
					}
				}
				ResolvableType resolvableType = mbd.targetType;
				if (resolvableType == null) {
					resolvableType = mbd.factoryMethodReturnType;
				}
				return (resolvableType != null && typeToMatch.isAssignableFrom(resolvableType));
			}
			else {
				return false;
			}
		}
		else if (containsSingleton(beanName) && !containsBeanDefinition(beanName)) {
			// null instance registered
			return false;
		}

		// No singleton instance found -> check bean definition.
		BeanFactory parentBeanFactory = getParentBeanFactory();
		if (parentBeanFactory != null && !containsBeanDefinition(beanName)) {
			// No bean definition found in this factory -> delegate to parent.
			return parentBeanFactory.isTypeMatch(originalBeanName(name), typeToMatch);
		}

		// Retrieve corresponding bean definition.
		RootBeanDefinition mbd = getMergedLocalBeanDefinition(beanName);
		BeanDefinitionHolder dbd = mbd.getDecoratedDefinition();

		// Set up the types that we want to match against
		Class<?> classToMatch = typeToMatch.resolve();
		if (classToMatch == null) {
			classToMatch = FactoryBean.class;
		}
		Class<?>[] typesToMatch = (FactoryBean.class == classToMatch ?
				new Class<?>[] {classToMatch} : new Class<?>[] {FactoryBean.class, classToMatch});

		// Attempt to predict the bean type
		Class<?> predictedType = null;

		// We're looking for a regular reference, but we're a factory bean that has
		// a decorated bean definition. The target bean should be the same type
		// as FactoryBean would ultimately return.
		if (!isFactoryDereference && dbd != null && isFactoryBean(beanName, mbd)) {
			// We should only attempt if the user explicitly set lazy-init to true
			// and we know the merged bean definition is for a factory bean.
			if (!mbd.isLazyInit() || allowFactoryBeanInit) {
				RootBeanDefinition tbd = getMergedBeanDefinition(dbd.getBeanName(), dbd.getBeanDefinition(), mbd);
				Class<?> targetType = predictBeanType(dbd.getBeanName(), tbd, typesToMatch);
				if (targetType != null && !FactoryBean.class.isAssignableFrom(targetType)) {
					predictedType = targetType;
				}
			}
		}

		// If we couldn't use the target type, try regular prediction.
		if (predictedType == null) {
			predictedType = predictBeanType(beanName, mbd, typesToMatch);
			if (predictedType == null) {
				return false;
			}
		}

		// Attempt to get the actual ResolvableType for the bean.
		ResolvableType beanType = null;

		// If it's a FactoryBean, we want to look at what it creates, not the factory class.
		if (FactoryBean.class.isAssignableFrom(predictedType)) {
			if (beanInstance == null && !isFactoryDereference) {
				beanType = getTypeForFactoryBean(beanName, mbd, allowFactoryBeanInit);
				predictedType = beanType.resolve();
				if (predictedType == null) {
					return false;
				}
			}
		}
		else if (isFactoryDereference) {
			// Special case: A SmartInstantiationAwareBeanPostProcessor returned a non-FactoryBean
			// type, but we nevertheless are being asked to dereference a FactoryBean...
			// Let's check the original bean class and proceed with it if it is a FactoryBean.
			predictedType = predictBeanType(beanName, mbd, FactoryBean.class);
			if (predictedType == null || !FactoryBean.class.isAssignableFrom(predictedType)) {
				return false;
			}
		}

		// We don't have an exact type but if bean definition target type or the factory
		// method return type matches the predicted type then we can use that.
		if (beanType == null) {
			ResolvableType definedType = mbd.targetType;
			if (definedType == null) {
				definedType = mbd.factoryMethodReturnType;
			}
			if (definedType != null && definedType.resolve() == predictedType) {
				beanType = definedType;
			}
		}

		// If we have a bean type use it so that generics are considered
		if (beanType != null) {
			return typeToMatch.isAssignableFrom(beanType);
		}

		// If we don't have a bean type, fallback to the predicted type
		return typeToMatch.isAssignableFrom(predictedType);
	}

	@Override
	public boolean isTypeMatch(String name, Class<?> typeToMatch) throws NoSuchBeanDefinitionException {
		return isTypeMatch(name, ResolvableType.forRawClass(typeToMatch));
	}

	@Override
	public @Nullable Class<?> getType(String name) throws NoSuchBeanDefinitionException {
		return getType(name, true);
	}

	/**
	 * 获取指定名称 Bean 的类型。对于 FactoryBean，返回的是其产出对象的类型（而非 FactoryBean 本身的类型）。
	 * <p>优先从已有单例实例获取；否则通过 BeanDefinition 元数据预测类型。
	 * 如果无法确定类型，返回 null。
	 */
	@Override
	public @Nullable Class<?> getType(String name, boolean allowFactoryBeanInit) throws NoSuchBeanDefinitionException {
		String beanName = transformedBeanName(name);

		// Check manually registered singletons.
		Object beanInstance = getSingleton(beanName, false);
		if (beanInstance != null && beanInstance.getClass() != NullBean.class) {
			if (beanInstance instanceof FactoryBean<?> factoryBean && !BeanFactoryUtils.isFactoryDereference(name)) {
				return getTypeForFactoryBean(factoryBean);
			}
			else {
				return beanInstance.getClass();
			}
		}

		// No singleton instance found -> check bean definition.
		BeanFactory parentBeanFactory = getParentBeanFactory();
		if (parentBeanFactory != null && !containsBeanDefinition(beanName)) {
			// No bean definition found in this factory -> delegate to parent.
			return parentBeanFactory.getType(originalBeanName(name));
		}

		RootBeanDefinition mbd = getMergedLocalBeanDefinition(beanName);
		Class<?> beanClass = predictBeanType(beanName, mbd);

		if (beanClass != null) {
			// Check bean class whether we're dealing with a FactoryBean.
			if (FactoryBean.class.isAssignableFrom(beanClass)) {
				if (!BeanFactoryUtils.isFactoryDereference(name)) {
					// If it's a FactoryBean, we want to look at what it creates, not at the factory class.
					beanClass = getTypeForFactoryBean(beanName, mbd, allowFactoryBeanInit).resolve();
				}
			}
			else if (BeanFactoryUtils.isFactoryDereference(name)) {
				return null;
			}
		}

		if (beanClass == null) {
			// Check decorated bean definition, if any: We assume it'll be easier
			// to determine the decorated bean's type than the proxy's type.
			BeanDefinitionHolder dbd = mbd.getDecoratedDefinition();
			if (dbd != null && !BeanFactoryUtils.isFactoryDereference(name)) {
				RootBeanDefinition tbd = getMergedBeanDefinition(dbd.getBeanName(), dbd.getBeanDefinition(), mbd);
				Class<?> targetClass = predictBeanType(dbd.getBeanName(), tbd);
				if (targetClass != null && !FactoryBean.class.isAssignableFrom(targetClass)) {
					return targetClass;
				}
			}
		}

		return beanClass;
	}

	/**
	 * 获取指定 Bean 名称的所有别名，包括工厂引用前缀（"&amp;"）变体。
	 * 如果本地找不到别名定义，还会查找父工厂中的别名。
	 */
	@Override
	public String[] getAliases(String name) {
		String beanName = transformedBeanName(name);
		List<String> aliases = new ArrayList<>();
		boolean hasFactoryPrefix = (!name.isEmpty() && name.charAt(0) == BeanFactory.FACTORY_BEAN_PREFIX_CHAR);
		String fullBeanName = beanName;
		if (hasFactoryPrefix) {
			fullBeanName = FACTORY_BEAN_PREFIX + beanName;
		}
		if (!fullBeanName.equals(name)) {
			aliases.add(fullBeanName);
		}
		String[] retrievedAliases = super.getAliases(beanName);
		String prefix = (hasFactoryPrefix ? FACTORY_BEAN_PREFIX : "");
		for (String retrievedAlias : retrievedAliases) {
			String alias = prefix + retrievedAlias;
			if (!alias.equals(name)) {
				aliases.add(alias);
			}
		}
		if (!containsSingleton(beanName) && !containsBeanDefinition(beanName)) {
			BeanFactory parentBeanFactory = getParentBeanFactory();
			if (parentBeanFactory != null) {
				aliases.addAll(Arrays.asList(parentBeanFactory.getAliases(fullBeanName)));
			}
		}
		return StringUtils.toStringArray(aliases);
	}


	//---------------------------------------------------------------------
	// HierarchicalBeanFactory 接口实现（BeanFactory 层级结构管理）
	//---------------------------------------------------------------------

	@Override
	public @Nullable BeanFactory getParentBeanFactory() {
		return this.parentBeanFactory;
	}

	/**
	 * 判断指定名称的 Bean 是否只在本地工厂中存在（不包括父工厂）。
	 */
	@Override
	public boolean containsLocalBean(String name) {
		String beanName = transformedBeanName(name);
		return ((containsSingleton(beanName) || containsBeanDefinition(beanName)) &&
				(!BeanFactoryUtils.isFactoryDereference(name) || isFactoryBean(beanName)));
	}


	//---------------------------------------------------------------------
	// ConfigurableBeanFactory 接口实现（可配置的 BeanFactory 扩展能力）
	//---------------------------------------------------------------------

	@Override
	public void setParentBeanFactory(@Nullable BeanFactory parentBeanFactory) {
		if (this.parentBeanFactory != null && this.parentBeanFactory != parentBeanFactory) {
			throw new IllegalStateException("Already associated with parent BeanFactory: " + this.parentBeanFactory);
		}
		if (this == parentBeanFactory) {
			throw new IllegalStateException("Cannot set parent bean factory to self");
		}
		this.parentBeanFactory = parentBeanFactory;
	}

	@Override
	public void setBeanClassLoader(@Nullable ClassLoader beanClassLoader) {
		this.beanClassLoader = (beanClassLoader != null ? beanClassLoader : ClassUtils.getDefaultClassLoader());
	}

	@Override
	public @Nullable ClassLoader getBeanClassLoader() {
		return this.beanClassLoader;
	}

	@Override
	public void setTempClassLoader(@Nullable ClassLoader tempClassLoader) {
		this.tempClassLoader = tempClassLoader;
	}

	@Override
	public @Nullable ClassLoader getTempClassLoader() {
		return this.tempClassLoader;
	}

	@Override
	public void setCacheBeanMetadata(boolean cacheBeanMetadata) {
		this.cacheBeanMetadata = cacheBeanMetadata;
	}

	@Override
	public boolean isCacheBeanMetadata() {
		return this.cacheBeanMetadata;
	}

	@Override
	public void setBeanExpressionResolver(@Nullable BeanExpressionResolver resolver) {
		this.beanExpressionResolver = resolver;
	}

	@Override
	public @Nullable BeanExpressionResolver getBeanExpressionResolver() {
		return this.beanExpressionResolver;
	}

	@Override
	public void setConversionService(@Nullable ConversionService conversionService) {
		this.conversionService = conversionService;
	}

	@Override
	public @Nullable ConversionService getConversionService() {
		return this.conversionService;
	}

	@Override
	public void addPropertyEditorRegistrar(PropertyEditorRegistrar registrar) {
		Assert.notNull(registrar, "PropertyEditorRegistrar must not be null");
		if (registrar.overridesDefaultEditors()) {
			this.defaultEditorRegistrars.add(registrar);
		}
		else {
			this.propertyEditorRegistrars.add(registrar);
		}
	}

	/**
	 * Return the set of PropertyEditorRegistrars.
	 */
	public Set<PropertyEditorRegistrar> getPropertyEditorRegistrars() {
		return this.propertyEditorRegistrars;
	}

	@Override
	public void registerCustomEditor(Class<?> requiredType, Class<? extends PropertyEditor> propertyEditorClass) {
		Assert.notNull(requiredType, "Required type must not be null");
		Assert.notNull(propertyEditorClass, "PropertyEditor class must not be null");
		this.customEditors.put(requiredType, propertyEditorClass);
	}

	@Override
	public void copyRegisteredEditorsTo(PropertyEditorRegistry registry) {
		registerCustomEditors(registry);
	}

	/**
	 * Return the map of custom editors, with Classes as keys and PropertyEditor classes as values.
	 */
	public Map<Class<?>, Class<? extends PropertyEditor>> getCustomEditors() {
		return this.customEditors;
	}

	@Override
	public void setTypeConverter(TypeConverter typeConverter) {
		this.typeConverter = typeConverter;
	}

	/**
	 * Return the custom TypeConverter to use, if any.
	 * @return the custom TypeConverter, or {@code null} if none specified
	 */
	protected @Nullable TypeConverter getCustomTypeConverter() {
		return this.typeConverter;
	}

	@Override
	public TypeConverter getTypeConverter() {
		TypeConverter customConverter = getCustomTypeConverter();
		if (customConverter != null) {
			return customConverter;
		}
		else {
			// Build default TypeConverter, registering custom editors.
			SimpleTypeConverter typeConverter = new SimpleTypeConverter();
			typeConverter.setConversionService(getConversionService());
			registerCustomEditors(typeConverter);
			return typeConverter;
		}
	}

	@Override
	public void addEmbeddedValueResolver(StringValueResolver valueResolver) {
		Assert.notNull(valueResolver, "StringValueResolver must not be null");
		this.embeddedValueResolvers.add(valueResolver);
	}

	@Override
	public boolean hasEmbeddedValueResolver() {
		return !this.embeddedValueResolvers.isEmpty();
	}

	@Override
	public @Nullable String resolveEmbeddedValue(@Nullable String value) {
		if (value == null) {
			return null;
		}
		String result = value;
		for (StringValueResolver resolver : this.embeddedValueResolvers) {
			result = resolver.resolveStringValue(result);
			if (result == null) {
				return null;
			}
		}
		return result;
	}

	/**
	 * 添加 BeanPostProcessor 到此工厂。如果已存在相同实例，会先移除旧位置再添加到末尾，
	 * 以确保处理器的执行顺序可控。同时会使 BeanPostProcessor 缓存失效。
	 */
	@Override
	public void addBeanPostProcessor(BeanPostProcessor beanPostProcessor) {
		Assert.notNull(beanPostProcessor, "BeanPostProcessor must not be null");
		synchronized (this.beanPostProcessors) {
			// Remove from old position, if any
			this.beanPostProcessors.remove(beanPostProcessor);
			// Add to end of list
			this.beanPostProcessors.add(beanPostProcessor);
		}
	}

	/**
	 * Add new BeanPostProcessors that will get applied to beans created
	 * by this factory. To be invoked during factory configuration.
	 * @since 5.3
	 * @see #addBeanPostProcessor
	 */
	public void addBeanPostProcessors(Collection<? extends BeanPostProcessor> beanPostProcessors) {
		synchronized (this.beanPostProcessors) {
			// Remove from old position, if any
			this.beanPostProcessors.removeAll(beanPostProcessors);
			// Add to end of list
			this.beanPostProcessors.addAll(beanPostProcessors);
		}
	}

	@Override
	public int getBeanPostProcessorCount() {
		return this.beanPostProcessors.size();
	}

	/**
	 * Return the list of BeanPostProcessors that will get applied
	 * to beans created with this factory.
	 */
	public List<BeanPostProcessor> getBeanPostProcessors() {
		return this.beanPostProcessors;
	}

	/**
	 * 获取 BeanPostProcessor 的分类缓存。如果缓存未初始化或已失效，会遍历当前所有
	 * BeanPostProcessor 按类型（InstantiationAware、SmartInstantiationAware、
	 * DestructionAware、MergedDefinition）进行分类缓存，提升后续查找效率。
	 */
	BeanPostProcessorCache getBeanPostProcessorCache() {
		synchronized (this.beanPostProcessors) {
			BeanPostProcessorCache bppCache = this.beanPostProcessorCache;
			if (bppCache == null) {
				bppCache = new BeanPostProcessorCache();
				for (BeanPostProcessor bpp : this.beanPostProcessors) {
					if (bpp instanceof InstantiationAwareBeanPostProcessor instantiationAwareBpp) {
						bppCache.instantiationAware.add(instantiationAwareBpp);
						if (bpp instanceof SmartInstantiationAwareBeanPostProcessor smartInstantiationAwareBpp) {
							bppCache.smartInstantiationAware.add(smartInstantiationAwareBpp);
						}
					}
					if (bpp instanceof DestructionAwareBeanPostProcessor destructionAwareBpp) {
						bppCache.destructionAware.add(destructionAwareBpp);
					}
					if (bpp instanceof MergedBeanDefinitionPostProcessor mergedBeanDefBpp) {
						bppCache.mergedDefinition.add(mergedBeanDefBpp);
					}
				}
				this.beanPostProcessorCache = bppCache;
			}
			return bppCache;
		}
	}

	private void resetBeanPostProcessorCache() {
		synchronized (this.beanPostProcessors) {
			this.beanPostProcessorCache = null;
		}
	}

	/**
	 * 判断此工厂是否包含任何 InstantiationAwareBeanPostProcessor。
	 * 在 Bean 实例化阶段之前调用，用于决定是否需要执行实例化前置处理。
	 */
	protected boolean hasInstantiationAwareBeanPostProcessors() {
		return !getBeanPostProcessorCache().instantiationAware.isEmpty();
	}

	/**
	 * 判断此工厂是否包含任何 DestructionAwareBeanPostProcessor。
	 * 在 Bean 销毁阶段使用，用于决定是否需要执行销毁前置处理。
	 */
	protected boolean hasDestructionAwareBeanPostProcessors() {
		return !getBeanPostProcessorCache().destructionAware.isEmpty();
	}

	/**
	 * 注册自定义的作用域实现。不能替换内置的 "singleton" 和 "prototype" 作用域。
	 * 例如 RequestScope、SessionScope 等都是通过此方法注册的。
	 */
	@Override
	public void registerScope(String scopeName, Scope scope) {
		Assert.notNull(scopeName, "Scope identifier must not be null");
		Assert.notNull(scope, "Scope must not be null");
		if (SCOPE_SINGLETON.equals(scopeName) || SCOPE_PROTOTYPE.equals(scopeName)) {
			throw new IllegalArgumentException("Cannot replace existing scopes 'singleton' and 'prototype'");
		}
		Scope previous = this.scopes.put(scopeName, scope);
		if (previous != null && previous != scope) {
			if (logger.isDebugEnabled()) {
				logger.debug("Replacing scope '" + scopeName + "' from [" + previous + "] to [" + scope + "]");
			}
		}
		else {
			if (logger.isTraceEnabled()) {
				logger.trace("Registering scope '" + scopeName + "' with implementation [" + scope + "]");
			}
		}
	}

	@Override
	public String[] getRegisteredScopeNames() {
		return StringUtils.toStringArray(this.scopes.keySet());
	}

	@Override
	public @Nullable Scope getRegisteredScope(String scopeName) {
		Assert.notNull(scopeName, "Scope identifier must not be null");
		return this.scopes.get(scopeName);
	}

	@Override
	public void setApplicationStartup(ApplicationStartup applicationStartup) {
		Assert.notNull(applicationStartup, "ApplicationStartup must not be null");
		this.applicationStartup = applicationStartup;
	}

	@Override
	public ApplicationStartup getApplicationStartup() {
		return this.applicationStartup;
	}

	/**
	 * 将另一个 BeanFactory 的完整配置复制到当前工厂，包括 ClassLoader、元数据缓存策略、
	 * 表达式解析器、类型转换器、自定义编辑器、BeanPostProcessor 和作用域等。
	 */
	@Override
	public void copyConfigurationFrom(ConfigurableBeanFactory otherFactory) {
		Assert.notNull(otherFactory, "BeanFactory must not be null");
		setBeanClassLoader(otherFactory.getBeanClassLoader());
		setCacheBeanMetadata(otherFactory.isCacheBeanMetadata());
		setBeanExpressionResolver(otherFactory.getBeanExpressionResolver());
		setConversionService(otherFactory.getConversionService());
		if (otherFactory instanceof AbstractBeanFactory otherAbstractFactory) {
			this.defaultEditorRegistrars.addAll(otherAbstractFactory.defaultEditorRegistrars);
			this.propertyEditorRegistrars.addAll(otherAbstractFactory.propertyEditorRegistrars);
			this.customEditors.putAll(otherAbstractFactory.customEditors);
			this.typeConverter = otherAbstractFactory.typeConverter;
			this.beanPostProcessors.addAll(otherAbstractFactory.beanPostProcessors);
			this.scopes.putAll(otherAbstractFactory.scopes);
		}
		else {
			setTypeConverter(otherFactory.getTypeConverter());
			String[] otherScopeNames = otherFactory.getRegisteredScopeNames();
			for (String scopeName : otherScopeNames) {
				this.scopes.put(scopeName, otherFactory.getRegisteredScope(scopeName));
			}
		}
	}

	/**
	 * Return a 'merged' BeanDefinition for the given bean name,
	 * merging a child bean definition with its parent if necessary.
	 * <p>This {@code getMergedBeanDefinition} considers bean definition
	 * in ancestors as well.
	 * @param name the name of the bean to retrieve the merged definition for
	 * (may be an alias)
	 * @return a (potentially merged) RootBeanDefinition for the given bean
	 * @throws NoSuchBeanDefinitionException if there is no bean with the given name
	 * @throws BeanDefinitionStoreException in case of an invalid bean definition
	 */
	/**
	 * 获取合并后的 BeanDefinition，考虑父子 BeanDefinition 的继承关系。
	 * 会优先委派给父工厂（如果当前工厂不包含该 BeanDefinition）。
	 */
	@Override
	public BeanDefinition getMergedBeanDefinition(String name) throws BeansException {
		String beanName = transformedBeanName(name);
		// Efficiently check whether bean definition exists in this factory.
		if (getParentBeanFactory() instanceof ConfigurableBeanFactory parent && !containsBeanDefinition(beanName)) {
			return parent.getMergedBeanDefinition(beanName);
		}
		// Resolve merged bean definition locally.
		return getMergedLocalBeanDefinition(beanName);
	}

	/**
	 * 判断指定 Bean 是否是 FactoryBean。先检查单例缓存中的实例，
	 * 再检查 BeanDefinition 的元数据（通过预测 Bean 类型）。
	 *
	 * <p><b>【中文说明】</b>判断指定名称的 Bean 是否是 FactoryBean。
	 *
	 * <p>FactoryBean 是 Spring 提供的一个特殊接口，实现它的 Bean 不是直接返回自己，
	 * 而是返回 {@code getObject()} 方法的结果。
	 * 例如：MyBatis 的 SqlSessionFactoryBean 就是 FactoryBean，
	 * 它的 {@code getObject()} 返回的是 SqlSessionFactory。
	 *
	 * <p>获取 FactoryBean 本身需要加 {@code &} 前缀：
	 * <pre>
	 * getBean("myFactoryBean")       → 返回 getObject() 的结果
	 * getBean("&myFactoryBean")      → 返回 FactoryBean 本身
	 * </pre>
	 *
	 * <p>判断逻辑（三步）：
	 * <ol>
	 *   <li>先查单例缓存 → 如果有实例，直接 instanceof 判断</li>
	 *   <li>如果没有实例，检查父容器 → 委托给父容器判断</li>
	 *   <li>如果本地有 BeanDefinition → 通过类型预测判断（不创建实例）</li>
	 * </ol>
	 */
	@Override
	public boolean isFactoryBean(String name) throws NoSuchBeanDefinitionException {
		// 第1步：转换名称（去掉 & 前缀，解析别名）
		String beanName = transformedBeanName(name);

		// 第2步：从单例缓存中获取实例（allowEarlyReference = false，不从三级缓存取）
		Object beanInstance = getSingleton(beanName, false);
		if (beanInstance != null) {
			// 缓存中有实例 → 直接用 instanceof 判断是否是 FactoryBean
			return (beanInstance instanceof FactoryBean);
		}

		// 第3步：缓存中没有实例 → 检查 BeanDefinition

		// 如果本地没有这个 Bean 的定义，且有父容器 → 委托给父容器判断
		if (!containsBeanDefinition(beanName) && getParentBeanFactory() instanceof ConfigurableBeanFactory cbf) {
			return cbf.isFactoryBean(name);
		}

		// 第4步：本地有 BeanDefinition → 通过类型预测判断（不需要真正创建实例）
		return isFactoryBean(beanName, getMergedLocalBeanDefinition(beanName));
	}

	/**
	 * 判断指定 Bean 是否正在创建中（包括单例和原型两种情况）。
	 * 用于循环依赖检测。
	 */
	@Override
	public boolean isActuallyInCreation(String beanName) {
		return (isSingletonCurrentlyInCreation(beanName) || isPrototypeCurrentlyInCreation(beanName));
	}

	/**
	 * 判断指定的原型 Bean 是否正在当前线程中创建（用于检测原型 Bean 的循环依赖）。
	 */
	protected boolean isPrototypeCurrentlyInCreation(String beanName) {
		Object curVal = this.prototypesCurrentlyInCreation.get();
		return (curVal != null &&
				(curVal.equals(beanName) || (curVal instanceof Set<?> set && set.contains(beanName))));
	}

	/**
	 * Callback before prototype creation.
	 * <p>The default implementation registers the prototype as currently in creation.
	 * @param beanName the name of the prototype about to be created
	 * @see #isPrototypeCurrentlyInCreation
	 */
	@SuppressWarnings("unchecked")
	protected void beforePrototypeCreation(String beanName) {
		Object curVal = this.prototypesCurrentlyInCreation.get();
		if (curVal == null) {
			this.prototypesCurrentlyInCreation.set(beanName);
		}
		else if (curVal instanceof String strValue) {
			Set<String> beanNameSet = CollectionUtils.newHashSet(2);
			beanNameSet.add(strValue);
			beanNameSet.add(beanName);
			this.prototypesCurrentlyInCreation.set(beanNameSet);
		}
		else {
			Set<String> beanNameSet = (Set<String>) curVal;
			beanNameSet.add(beanName);
		}
	}

	/**
	 * Callback after prototype creation.
	 * <p>The default implementation marks the prototype as not in creation anymore.
	 * @param beanName the name of the prototype that has been created
	 * @see #isPrototypeCurrentlyInCreation
	 */
	@SuppressWarnings("unchecked")
	protected void afterPrototypeCreation(String beanName) {
		Object curVal = this.prototypesCurrentlyInCreation.get();
		if (curVal instanceof String) {
			this.prototypesCurrentlyInCreation.remove();
		}
		else if (curVal instanceof Set<?> beanNameSet) {
			beanNameSet.remove(beanName);
			if (beanNameSet.isEmpty()) {
				this.prototypesCurrentlyInCreation.remove();
			}
		}
	}

	@Override
	public void destroyBean(String beanName, Object beanInstance) {
		destroyBean(beanName, beanInstance, getMergedLocalBeanDefinition(beanName));
	}

	/**
	 * 根据给定的 BeanDefinition 销毁 Bean 实例。
	 * 通过 {@link DisposableBeanAdapter} 统一执行 DestructionAwareBeanPostProcessor、
	 * DisposableBean 接口和自定义销毁方法。
	 */
	protected void destroyBean(String beanName, Object bean, RootBeanDefinition mbd) {
		new DisposableBeanAdapter(
				bean, beanName, mbd, getBeanPostProcessorCache().destructionAware).destroy();
	}

	/**
	 * 销毁指定的作用域 Bean。从对应 {@link Scope} 中移除后执行销毁回调。
	 * 单例和原型 Bean 不适用此方法。
	 */
	@Override
	public void destroyScopedBean(String beanName) {
		RootBeanDefinition mbd = getMergedLocalBeanDefinition(beanName);
		if (mbd.isSingleton() || mbd.isPrototype()) {
			throw new IllegalArgumentException(
					"Bean name '" + beanName + "' does not correspond to an object in a mutable scope");
		}
		String scopeName = mbd.getScope();
		Scope scope = this.scopes.get(scopeName);
		if (scope == null) {
			throw new IllegalStateException("No Scope SPI registered for scope name '" + scopeName + "'");
		}
		Object bean = scope.remove(beanName);
		if (bean != null) {
			destroyBean(beanName, bean, mbd);
		}
	}


	//---------------------------------------------------------------------
	// 内部实现方法（供子类和内部逻辑调用）
	//---------------------------------------------------------------------

	/**
	 * 将用户传入的 Bean 名称转换为规范名称：去除 FactoryBean 的 "&amp;" 前缀，并解析别名。
	 * 例如：将 "&amp;myFactory" 转换为 "myFactory"（去前缀后解析别名）。
	 */
	protected String transformedBeanName(String name) {
		return canonicalName(BeanFactoryUtils.transformedBeanName(name));
	}

	/**
	 * 通过 BeanName 查找别名后返回原始的 Bean 名称（保留 FactoryBean 前缀 "&amp;"）。
	 * 与 {@link #transformedBeanName} 的区别在于此方法会保留 "&amp;" 前缀。
	 */
	protected String originalBeanName(String name) {
		String beanName = transformedBeanName(name);
		if (!name.isEmpty() && name.charAt(0) == BeanFactory.FACTORY_BEAN_PREFIX_CHAR) {
			beanName = FACTORY_BEAN_PREFIX + beanName;
		}
		return beanName;
	}

	/**
	 * 初始化 BeanWrapper，为其设置类型转换服务和自定义属性编辑器。
	 * 在 Bean 实例化后、属性填充之前调用。
	 */
	protected void initBeanWrapper(BeanWrapper bw) {
		bw.setConversionService(getConversionService());
		registerCustomEditors(bw);
	}

	/**
	 * 将此 BeanFactory 中注册的所有自定义 PropertyEditor 应用到给定的 PropertyEditorRegistry。
	 * 包括默认编辑器、自定义编辑器注册器和自定义编辑器类。
	 */
	protected void registerCustomEditors(PropertyEditorRegistry registry) {
		if (registry instanceof PropertyEditorRegistrySupport registrySupport) {
			registrySupport.useConfigValueEditors();
			if (!this.defaultEditorRegistrars.isEmpty()) {
				// Optimization: lazy overriding of default editors only when needed
				registrySupport.setDefaultEditorRegistrar(new BeanFactoryDefaultEditorRegistrar());
			}
		}
		else if (!this.defaultEditorRegistrars.isEmpty()) {
			// Fallback: proactive overriding of default editors
			applyEditorRegistrars(registry, this.defaultEditorRegistrars);
		}

		if (!this.propertyEditorRegistrars.isEmpty()) {
			applyEditorRegistrars(registry, this.propertyEditorRegistrars);
		}
		if (!this.customEditors.isEmpty()) {
			this.customEditors.forEach((requiredType, editorClass) ->
					registry.registerCustomEditor(requiredType, BeanUtils.instantiateClass(editorClass)));
		}
	}

	private void applyEditorRegistrars(PropertyEditorRegistry registry, Set<PropertyEditorRegistrar> registrars) {
		for (PropertyEditorRegistrar registrar : registrars) {
			try {
				registrar.registerCustomEditors(registry);
			}
			catch (BeanCreationException ex) {
				Throwable rootCause = ex.getMostSpecificCause();
				if (rootCause instanceof BeanCurrentlyInCreationException bce) {
					String bceBeanName = bce.getBeanName();
					if (bceBeanName != null && isCurrentlyInCreation(bceBeanName)) {
						if (logger.isDebugEnabled()) {
							logger.debug("PropertyEditorRegistrar [" + registrar.getClass().getName() +
									"] failed because it tried to obtain currently created bean '" +
									ex.getBeanName() + "': " + ex.getMessage());
						}
						onSuppressedException(ex);
						return;
					}
				}
				throw ex;
			}
		}
	}

	/**
	 * 获取合并后的 RootBeanDefinition（本地版本，不委派给父工厂）。
	 * 先从 {@link #mergedBeanDefinitions} 缓存中快速查找，缓存未命中则
	 * 调用 {@link #getMergedBeanDefinition(String, BeanDefinition)} 进行合并并缓存。
	 */
	protected RootBeanDefinition getMergedLocalBeanDefinition(String beanName) throws BeansException {
		// Quick check on the concurrent map first, with minimal locking.
		RootBeanDefinition mbd = this.mergedBeanDefinitions.get(beanName);
		if (mbd != null && !mbd.stale) {
			return mbd;
		}
		return getMergedBeanDefinition(beanName, getBeanDefinition(beanName));
	}

	/**
	 * Return a RootBeanDefinition for the given top-level bean, by merging with
	 * the parent if the given bean's definition is a child bean definition.
	 * @param beanName the name of the bean definition
	 * @param bd the original bean definition (Root/ChildBeanDefinition)
	 * @return a (potentially merged) RootBeanDefinition for the given bean
	 * @throws BeanDefinitionStoreException in case of an invalid bean definition
	 */
	protected RootBeanDefinition getMergedBeanDefinition(String beanName, BeanDefinition bd)
			throws BeanDefinitionStoreException {

		return getMergedBeanDefinition(beanName, bd, null);
	}

	/**
	 * 获取合并后的 BeanDefinition。如果 Bean 存在父子 BeanDefinition 继承关系，
	 * 则将子定义与父定义进行深度合并（子定义的属性覆盖父定义）。
	 * <p>合并后的 RootBeanDefinition 会被缓存在 {@link #mergedBeanDefinitions} 中。
	 * 如果包含在非单例外部 Bean 中，内部 Bean 的 scope 会被修正为外部 Bean 的 scope。
	 */
	protected RootBeanDefinition getMergedBeanDefinition(
			String beanName, BeanDefinition bd, @Nullable BeanDefinition containingBd)
			throws BeanDefinitionStoreException {

		synchronized (this.mergedBeanDefinitions) {
			RootBeanDefinition mbd = null;
			RootBeanDefinition previous = null;

			// Check with full lock now in order to enforce the same merged instance.
			if (containingBd == null) {
				mbd = this.mergedBeanDefinitions.get(beanName);
			}

			if (mbd == null || mbd.stale) {
				previous = mbd;
				if (bd.getParentName() == null) {
					// Use copy of given root bean definition.
					if (bd instanceof RootBeanDefinition rootBeanDef) {
						mbd = rootBeanDef.cloneBeanDefinition();
					}
					else {
						mbd = new RootBeanDefinition(bd);
					}
				}
				else {
					// Child bean definition: needs to be merged with parent.
					BeanDefinition pbd;
					try {
						String parentBeanName = transformedBeanName(bd.getParentName());
						if (!beanName.equals(parentBeanName)) {
							pbd = getMergedBeanDefinition(parentBeanName);
						}
						else {
							if (getParentBeanFactory() instanceof ConfigurableBeanFactory parent) {
								pbd = parent.getMergedBeanDefinition(parentBeanName);
							}
							else {
								throw new NoSuchBeanDefinitionException(parentBeanName,
										"Parent name '" + parentBeanName + "' is equal to bean name '" + beanName +
												"': cannot be resolved without a ConfigurableBeanFactory parent");
							}
						}
					}
					catch (NoSuchBeanDefinitionException ex) {
						throw new BeanDefinitionStoreException(bd.getResourceDescription(), beanName,
								"Could not resolve parent bean definition '" + bd.getParentName() + "'", ex);
					}
					// Deep copy with overridden values.
					mbd = new RootBeanDefinition(pbd);
					mbd.overrideFrom(bd);
				}

				// Set default singleton scope, if not configured before.
				if (!StringUtils.hasLength(mbd.getScope())) {
					mbd.setScope(SCOPE_SINGLETON);
				}

				// A bean contained in a non-singleton bean cannot be a singleton itself.
				// Let's correct this on the fly here, since this might be the result of
				// parent-child merging for the outer bean, in which case the original inner bean
				// definition will not have inherited the merged outer bean's singleton status.
				if (containingBd != null && !containingBd.isSingleton() && mbd.isSingleton()) {
					mbd.setScope(containingBd.getScope());
				}

				// Cache the merged bean definition for the time being
				// (it might still get re-merged later on in order to pick up metadata changes)
				if (containingBd == null && (isCacheBeanMetadata() || isBeanEligibleForMetadataCaching(beanName))) {
					cacheMergedBeanDefinition(mbd, beanName);
				}
			}
			if (previous != null) {
				copyRelevantMergedBeanDefinitionCaches(previous, mbd);
			}
			return mbd;
		}
	}

	private void copyRelevantMergedBeanDefinitionCaches(RootBeanDefinition previous, RootBeanDefinition mbd) {
		if (ObjectUtils.nullSafeEquals(mbd.getBeanClassName(), previous.getBeanClassName()) &&
				ObjectUtils.nullSafeEquals(mbd.getFactoryBeanName(), previous.getFactoryBeanName()) &&
				ObjectUtils.nullSafeEquals(mbd.getFactoryMethodName(), previous.getFactoryMethodName())) {
			ResolvableType targetType = mbd.targetType;
			ResolvableType previousTargetType = previous.targetType;
			if (targetType == null || targetType.equals(previousTargetType)) {
				mbd.targetType = previousTargetType;
				mbd.isFactoryBean = previous.isFactoryBean;
				mbd.resolvedTargetType = previous.resolvedTargetType;
				mbd.factoryMethodReturnType = previous.factoryMethodReturnType;
				mbd.factoryMethodToIntrospect = previous.factoryMethodToIntrospect;
			}
			if (previous.hasMethodOverrides()) {
				mbd.setMethodOverrides(new MethodOverrides(previous.getMethodOverrides()));
			}
		}
	}

	/**
	 * 将合并后的 RootBeanDefinition 缓存到 {@link #mergedBeanDefinitions} 中。
	 * 子类可以重写此方法以从最终的后处理 BeanDefinition 中派生额外的缓存状态。
	 */
	protected void cacheMergedBeanDefinition(RootBeanDefinition mbd, String beanName) {
		this.mergedBeanDefinitions.put(beanName, mbd);
	}

	/**
	 * 检查合并后的 BeanDefinition 是否合法。如果 Bean 定义为抽象的（abstract=true），
	 * 则抛出异常，因为抽象 Bean 不能被实例化。
	 */
	protected void checkMergedBeanDefinition(RootBeanDefinition mbd, String beanName, @Nullable Object @Nullable [] args) {
		if (mbd.isAbstract()) {
			throw new BeanIsAbstractException(beanName);
		}
	}

	/**
	 * 清除指定 Bean 的合并 BeanDefinition 缓存（标记为 stale），
	 * 使其在下次访问时重新合并。通常在 BeanFactoryPostProcessor 修改了原始 BeanDefinition 后调用。
	 */
	protected void clearMergedBeanDefinition(String beanName) {
		RootBeanDefinition bd = this.mergedBeanDefinitions.get(beanName);
		if (bd != null) {
			bd.stale = true;
		}
	}

	/**
	 * 清除合并 BeanDefinition 缓存中尚不适合完整元数据缓存的条目。
	 * 通常在 BeanFactoryPostProcessor 修改原始 BeanDefinition 后触发，
	 * 例如在 ApplicationContext 的 BeanFactory 后处理阶段。
	 * 已经创建过的 Bean 的元数据会被保留。
	 */
	public void clearMetadataCache() {
		this.mergedBeanDefinitions.forEach((beanName, bd) -> {
			if (!isBeanEligibleForMetadataCaching(beanName)) {
				bd.stale = true;
			}
		});
	}

	/**
	 * 根据 BeanDefinition 解析 Bean 的 Class 对象。
	 * 将 BeanDefinition 中的类名字符串解析为实际的 Class，并在 BeanDefinition 中缓存解析结果。
	 * 解析成功后还会触发方法覆盖（method overrides）的准备。
	 */
	protected @Nullable Class<?> resolveBeanClass(RootBeanDefinition mbd, String beanName, Class<?>... typesToMatch)
			throws CannotLoadBeanClassException {

		try {
			if (mbd.hasBeanClass()) {
				return mbd.getBeanClass();
			}
			Class<?> beanClass = doResolveBeanClass(mbd, typesToMatch);
			if (mbd.hasBeanClass()) {
				mbd.prepareMethodOverrides();
			}
			return beanClass;
		}
		catch (ClassNotFoundException ex) {
			throw new CannotLoadBeanClassException(mbd.getResourceDescription(), beanName, mbd.getBeanClassName(), ex);
		}
		catch (LinkageError err) {
			throw new CannotLoadBeanClassException(mbd.getResourceDescription(), beanName, mbd.getBeanClassName(), err);
		}
		catch (BeanDefinitionValidationException ex) {
			throw new BeanDefinitionStoreException(mbd.getResourceDescription(),
					beanName, "Validation of method overrides failed", ex);
		}
	}

	private @Nullable Class<?> doResolveBeanClass(RootBeanDefinition mbd, Class<?>... typesToMatch)
			throws ClassNotFoundException {

		ClassLoader beanClassLoader = getBeanClassLoader();
		ClassLoader dynamicLoader = beanClassLoader;
		boolean freshResolve = false;

		if (!ObjectUtils.isEmpty(typesToMatch)) {
			// When just doing type checks (i.e. not creating an actual instance yet),
			// use the specified temporary class loader (for example, in a weaving scenario).
			ClassLoader tempClassLoader = getTempClassLoader();
			if (tempClassLoader != null) {
				dynamicLoader = tempClassLoader;
				freshResolve = true;
				if (tempClassLoader instanceof DecoratingClassLoader dcl) {
					for (Class<?> typeToMatch : typesToMatch) {
						dcl.excludeClass(typeToMatch.getName());
					}
				}
			}
		}

		String className = mbd.getBeanClassName();
		if (className != null) {
			Object evaluated = evaluateBeanDefinitionString(className, mbd);
			if (!className.equals(evaluated)) {
				// A dynamically resolved expression, supported as of 4.2...
				if (evaluated instanceof Class<?> clazz) {
					return clazz;
				}
				else if (evaluated instanceof String name) {
					className = name;
					freshResolve = true;
				}
				else {
					throw new IllegalStateException("Invalid class name expression result: " + evaluated);
				}
			}
			if (freshResolve) {
				// When resolving against a temporary class loader, exit early in order
				// to avoid storing the resolved Class in the bean definition.
				if (dynamicLoader != null) {
					try {
						return dynamicLoader.loadClass(className);
					}
					catch (ClassNotFoundException ex) {
						if (logger.isTraceEnabled()) {
							logger.trace("Could not load class [" + className + "] from " + dynamicLoader + ": " + ex);
						}
					}
				}
				return ClassUtils.forName(className, dynamicLoader);
			}
		}

		// Resolve regularly, caching the result in the BeanDefinition...
		return mbd.resolveBeanClass(beanClassLoader);
	}

	/**
	 * 对 BeanDefinition 中的字符串值进行求值，支持表达式语言（如 "#{...}" SpEL 表达式）。
	 * 如果没有配置 {@link BeanExpressionResolver}，则直接返回原始字符串。
	 */
	protected @Nullable Object evaluateBeanDefinitionString(@Nullable String value, @Nullable BeanDefinition beanDefinition) {
		if (this.beanExpressionResolver == null) {
			return value;
		}

		Scope scope = null;
		if (beanDefinition != null) {
			String scopeName = beanDefinition.getScope();
			if (scopeName != null) {
				scope = getRegisteredScope(scopeName);
			}
		}
		return this.beanExpressionResolver.evaluate(value, new BeanExpressionContext(this, scope));
	}


	/**
	 * 预测指定 Bean 的最终类型。由 {@link #getType} 和 {@link #isTypeMatch} 调用。
	 * 默认实现较为简单，仅适用于标准 Bean（不处理工厂方法和 BeanPostProcessor 的情况），
	 * 子类 {@link AbstractAutowireCapableBeanFactory} 提供了更精确的预测实现。
	 *
	 * @return 预测的 Bean 类型，如果无法预测则返回 null
	 */
	protected @Nullable Class<?> predictBeanType(String beanName, RootBeanDefinition mbd, Class<?>... typesToMatch) {
		Class<?> targetType = mbd.getTargetType();
		if (targetType != null) {
			return targetType;
		}
		if (mbd.getFactoryMethodName() != null) {
			return null;
		}
		return resolveBeanClass(mbd, beanName, typesToMatch);
	}

	/**
	 * 判断给定 Bean 是否是 FactoryBean（基于 BeanDefinition 元数据）。
	 * 通过预测 Bean 类型并检查是否实现了 FactoryBean 接口来确定。
	 * 结果会缓存在 RootBeanDefinition 的 isFactoryBean 字段中。
	 *
	 * <p><b>【中文说明】</b>通过 BeanDefinition 的元数据判断是否是 FactoryBean（不需要创建实例）。
	 * 结果会缓存在 {@code mbd.isFactoryBean} 中，避免重复判断。
	 */
	protected boolean isFactoryBean(String beanName, RootBeanDefinition mbd) {
		// 先检查缓存（之前已经判断过了）
		Boolean result = mbd.isFactoryBean;
		if (result == null) {
			// 没有缓存 → 预测 Bean 的类型（不创建实例，通过 BeanDefinition 元数据推断）
			Class<?> beanType = predictBeanType(beanName, mbd, FactoryBean.class);
			// 判断预测的类型是否实现了 FactoryBean 接口
			result = (beanType != null && FactoryBean.class.isAssignableFrom(beanType));
			// 缓存结果
			mbd.isFactoryBean = result;
		}
		return result;
	}

	/**
	 * 获取 FactoryBean 产出对象的类型。优先从 BeanDefinition 属性中获取；
	 * 如果无法获取且允许初始化，则通过创建 FactoryBean 实例并调用其 getObjectType() 方法来确定。
	 * 这是一个相对昂贵的操作，子类通常会通过内省泛型签名来优化。
	 */
	protected ResolvableType getTypeForFactoryBean(String beanName, RootBeanDefinition mbd, boolean allowInit) {
		try {
			ResolvableType result = getTypeForFactoryBeanFromAttributes(mbd);
			if (result != ResolvableType.NONE) {
				return result;
			}
		}
		catch (IllegalArgumentException ex) {
			throw new BeanDefinitionStoreException(mbd.getResourceDescription(), beanName,
					String.valueOf(ex.getMessage()));
		}

		if (allowInit && mbd.isSingleton()) {
			try {
				FactoryBean<?> factoryBean = doGetBean(FACTORY_BEAN_PREFIX + beanName, FactoryBean.class, null, true);
				Class<?> objectType = getTypeForFactoryBean(factoryBean);
				return (objectType != null ? ResolvableType.forClass(objectType) : ResolvableType.NONE);
			}
			catch (BeanCreationException ex) {
				if (ex.contains(BeanCurrentlyInCreationException.class)) {
					logger.trace(LogMessage.format("Bean currently in creation on FactoryBean type check: %s", ex));
				}
				else if (mbd.isLazyInit()) {
					logger.trace(LogMessage.format("Bean creation exception on lazy FactoryBean type check: %s", ex));
				}
				else {
					logger.debug(LogMessage.format("Bean creation exception on eager FactoryBean type check: %s", ex));
				}
				onSuppressedException(ex);
			}
		}

		// FactoryBean type not resolvable
		return ResolvableType.NONE;
	}

	/**
	 * 标记指定 Bean 已经创建过（或即将创建）。
	 * <p>此方法将 Bean 加入 {@link #alreadyCreated} 集合，使得后续对该 Bean 的
	 * BeanDefinition 元数据访问可以安全地使用缓存（避免反复重新合并）。
	 * 同时，在首次标记时会清除已有的合并缓存，确保使用最新的 BeanDefinition 元数据。
	 */
	protected void markBeanAsCreated(String beanName) {
		if (!this.alreadyCreated.contains(beanName)) {
			synchronized (this.mergedBeanDefinitions) {
				if (!isBeanEligibleForMetadataCaching(beanName)) {
					// Let the bean definition get re-merged now that we're actually creating
					// the bean... just in case some of its metadata changed in the meantime.
					clearMergedBeanDefinition(beanName);
				}
				this.alreadyCreated.add(beanName);
			}
		}
	}

	/**
	 * 在 Bean 创建失败后清理缓存中的痕迹，将 Bean 从 {@link #alreadyCreated} 集合中移除，
	 * 以便下次可以重新尝试创建。
	 */
	protected void cleanupAfterBeanCreationFailure(String beanName) {
		synchronized (this.mergedBeanDefinitions) {
			this.alreadyCreated.remove(beanName);
		}
	}

	/**
	 * 判断指定 Bean 是否适合缓存其 BeanDefinition 元数据。
	 * 只有已经被创建过的 Bean（存在于 {@link #alreadyCreated} 集合中）才适合缓存，
	 * 以避免在 BeanFactoryPostProcessor 修改 BeanDefinition 之前就缓存了过时的元数据。
	 */
	protected boolean isBeanEligibleForMetadataCaching(String beanName) {
		return this.alreadyCreated.contains(beanName);
	}

	/**
	 * 如果 Bean 仅用于类型检查（而非实际使用），则移除其单例注册。
	 * 这避免了仅因类型检查而创建的单例污染单例缓存。
	 */
	protected boolean removeSingletonIfCreatedForTypeCheckOnly(String beanName) {
		if (!this.alreadyCreated.contains(beanName)) {
			removeSingleton(beanName);
			return true;
		}
		else {
			return false;
		}
	}

	/**
	 * 检查 Bean 创建阶段是否已经开始（即 {@link #alreadyCreated} 集合是否非空）。
	 * 用于判断是否可以安全地应用 BeanDefinition 元数据缓存策略。
	 */
	protected boolean hasBeanCreationStarted() {
		return !this.alreadyCreated.isEmpty();
	}

	/**
	 * 从 Bean 实例中获取实际要暴露的对象。
	 * 如果 Bean 实例是 FactoryBean，则调用其 getObject() 方法获取真实对象；
	 * 如果 name 带有 "&amp;" 前缀，则直接返回 FactoryBean 实例本身。
	 * 这是处理 FactoryBean 解引用的关键方法。
	 */
	protected Object getObjectForBeanInstance(Object beanInstance, @Nullable Class<?> requiredType,
			String name, String beanName, @Nullable RootBeanDefinition mbd) {

		// Don't let calling code try to dereference the factory if the bean isn't a factory.
		if (BeanFactoryUtils.isFactoryDereference(name)) {
			if (beanInstance instanceof NullBean) {
				return beanInstance;
			}
			if (!(beanInstance instanceof FactoryBean)) {
				throw new BeanIsNotAFactoryException(beanName, beanInstance.getClass());
			}
			if (mbd != null) {
				mbd.isFactoryBean = true;
			}
			return beanInstance;
		}

		// Now we have the bean instance, which may be a normal bean or a FactoryBean.
		// If it's a FactoryBean, we use it to create a bean instance, unless the
		// caller actually wants a reference to the factory.
		if (!(beanInstance instanceof FactoryBean<?> factoryBean)) {
			return beanInstance;
		}

		Object object = null;
		if (mbd != null) {
			mbd.isFactoryBean = true;
		}
		else {
			object = getCachedObjectForFactoryBean(beanName);
		}
		if (object == null) {
			// Return bean instance from factory.
			// Caches object obtained from FactoryBean if it is a singleton.
			if (mbd == null && containsBeanDefinition(beanName)) {
				mbd = getMergedLocalBeanDefinition(beanName);
			}
			boolean synthetic = (mbd != null && mbd.isSynthetic());
			object = getObjectFromFactoryBean(factoryBean, requiredType, beanName, !synthetic);
		}
		return object;
	}

	/**
	 * 判断给定 Bean 名称是否已被此工厂使用（作为本地 Bean、别名或被其他 Bean 依赖）。
	 * 主要用于 Bean 名称冲突检测。
	 */
	public boolean isBeanNameInUse(String beanName) {
		return isAlias(beanName) || containsLocalBean(beanName) || hasDependentBean(beanName);
	}

	/**
	 * 判断 Bean 是否需要在关闭时执行销毁操作。
	 * 检查条件包括：是否实现了 DisposableBean 接口、是否指定了自定义销毁方法、
	 * 是否有匹配的 DestructionAwareBeanPostProcessor。
	 */
	protected boolean requiresDestruction(Object bean, RootBeanDefinition mbd) {
		return (bean.getClass() != NullBean.class && (DisposableBeanAdapter.hasDestroyMethod(bean, mbd) ||
				(hasDestructionAwareBeanPostProcessors() && DisposableBeanAdapter.hasApplicableProcessors(
						bean, getBeanPostProcessorCache().destructionAware))));
	}

	/**
	 * 根据 Bean 是否需要销毁来注册 DisposableBean 适配器。
	 * 对于单例 Bean，注册到工厂的 disposable beans 列表中（工厂关闭时统一销毁）；
	 * 对于自定义作用域 Bean，注册到对应 Scope 的销毁回调中。
	 * 原型 Bean 不注册销毁回调（由调用方自行管理生命周期）。
	 */
	protected void registerDisposableBeanIfNecessary(String beanName, Object bean, RootBeanDefinition mbd) {
		if (!mbd.isPrototype() && requiresDestruction(bean, mbd)) {
			if (mbd.isSingleton()) {
				// Register a DisposableBean implementation that performs all destruction
				// work for the given bean: DestructionAwareBeanPostProcessors,
				// DisposableBean interface, custom destroy method.
				registerDisposableBean(beanName, new DisposableBeanAdapter(
						bean, beanName, mbd, getBeanPostProcessorCache().destructionAware));
			}
			else {
				// A bean with a custom scope...
				Scope scope = this.scopes.get(mbd.getScope());
				if (scope == null) {
					throw new IllegalStateException("No Scope registered for scope name '" + mbd.getScope() + "'");
				}
				scope.registerDestructionCallback(beanName, new DisposableBeanAdapter(
						bean, beanName, mbd, getBeanPostProcessorCache().destructionAware));
			}
		}
	}


	//---------------------------------------------------------------------
	// 子类必须实现的抽象模板方法
	//---------------------------------------------------------------------

	/**
	 * 检查此 BeanFactory 是否包含指定名称的 BeanDefinition（不考虑父工厂层级）。
	 * 由 {@link #containsBean} 在单例缓存未命中时调用。
	 * 子类实现此方法的典型做法是查询内部的 BeanDefinition 注册表。
	 */
	protected abstract boolean containsBeanDefinition(String beanName);

	/**
	 * 根据 Bean 名称返回对应的 BeanDefinition。
	 * 子类通常需要在此方法中实现缓存，因为本类会频繁调用此方法来获取 Bean 元数据。
	 * 典型实现如 {@link DefaultListableBeanFactory#getBeanDefinition}。
	 */
	protected abstract BeanDefinition getBeanDefinition(String beanName) throws BeansException;

	/**
	 * 根据合并后的 BeanDefinition 创建 Bean 实例（含显式构造参数）。
	 * 这是所有 Bean 获取方法最终调用的创建入口，由 {@link #doGetBean} 调用。
	 * <p>在当前类中声明为抽象方法，实际实现位于
	 * {@link AbstractAutowireCapableBeanFactory#createBean}，
	 * 负责实例化、属性填充（依赖注入）、BeanPostProcessor 回调等完整的 Bean 创建流程。
	 */
	protected abstract Object createBean(String beanName, RootBeanDefinition mbd, @Nullable Object @Nullable [] args)
			throws BeanCreationException;


	/**
	 * 内部使用的 CopyOnWriteArrayList 子类，重写了所有修改操作，
	 * 使其在每次列表变更时自动使 {@link BeanPostProcessorCache} 失效，
	 * 确保缓存始终与最新的 BeanPostProcessor 列表保持一致。
	 */
	@SuppressWarnings("serial")
	private class BeanPostProcessorCacheAwareList extends CopyOnWriteArrayList<BeanPostProcessor> {

		@Override
		public BeanPostProcessor set(int index, BeanPostProcessor element) {
			BeanPostProcessor result = super.set(index, element);
			resetBeanPostProcessorCache();
			return result;
		}

		@Override
		public boolean add(BeanPostProcessor o) {
			boolean success = super.add(o);
			resetBeanPostProcessorCache();
			return success;
		}

		@Override
		public void add(int index, BeanPostProcessor element) {
			super.add(index, element);
			resetBeanPostProcessorCache();
		}

		@Override
		public BeanPostProcessor remove(int index) {
			BeanPostProcessor result = super.remove(index);
			resetBeanPostProcessorCache();
			return result;
		}

		@Override
		public boolean remove(Object o) {
			boolean success = super.remove(o);
			if (success) {
				resetBeanPostProcessorCache();
			}
			return success;
		}

		@Override
		public boolean removeAll(Collection<?> c) {
			boolean success = super.removeAll(c);
			if (success) {
				resetBeanPostProcessorCache();
			}
			return success;
		}

		@Override
		public boolean retainAll(Collection<?> c) {
			boolean success = super.retainAll(c);
			if (success) {
				resetBeanPostProcessorCache();
			}
			return success;
		}

		@Override
		public boolean addAll(Collection<? extends BeanPostProcessor> c) {
			boolean success = super.addAll(c);
			if (success) {
				resetBeanPostProcessorCache();
			}
			return success;
		}

		@Override
		public boolean addAll(int index, Collection<? extends BeanPostProcessor> c) {
			boolean success = super.addAll(index, c);
			if (success) {
				resetBeanPostProcessorCache();
			}
			return success;
		}

		@Override
		public boolean removeIf(Predicate<? super BeanPostProcessor> filter) {
			boolean success = super.removeIf(filter);
			if (success) {
				resetBeanPostProcessorCache();
			}
			return success;
		}

		@Override
		public void replaceAll(UnaryOperator<BeanPostProcessor> operator) {
			super.replaceAll(operator);
			resetBeanPostProcessorCache();
		}
	}


	/**
	 * BeanPostProcessor 的分类缓存。将注册的 BeanPostProcessor 按类型预分类存储，
	 * 避免在 Bean 创建过程中每次都遍历完整列表并进行 instanceof 检查，
	 * 从而提升性能。
	 * <p>包含以下四个分类列表：
	 * <ul>
	 *   <li>{@code instantiationAware} -- 实例化感知的后处理器</li>
	 *   <li>{@code smartInstantiationAware} -- 智能实例化感知的后处理器</li>
	 *   <li>{@code destructionAware} -- 销毁感知的后处理器</li>
	 *   <li>{@code mergedDefinition} -- 合并 BeanDefinition 的后处理器</li>
	 * </ul>
	 */
	static class BeanPostProcessorCache {

		final List<InstantiationAwareBeanPostProcessor> instantiationAware = new ArrayList<>();

		final List<SmartInstantiationAwareBeanPostProcessor> smartInstantiationAware = new ArrayList<>();

		final List<DestructionAwareBeanPostProcessor> destructionAware = new ArrayList<>();

		final List<MergedBeanDefinitionPostProcessor> mergedDefinition = new ArrayList<>();
	}


	/**
	 * BeanFactory 的默认 PropertyEditor 注册器实现。
	 * 通过委派给 BeanFactory 的 defaultEditorRegistrars 来注册默认编辑器，
	 * 并添加了循环引用场景的异常处理（例如编辑器在注册时尝试获取正在创建的 Bean）。
	 */
	class BeanFactoryDefaultEditorRegistrar implements PropertyEditorRegistrar {

		@Override
		public void registerCustomEditors(PropertyEditorRegistry registry) {
			applyEditorRegistrars(registry, defaultEditorRegistrars);
		}
	}

}
