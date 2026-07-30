# Spring 源码学习指南

## 一、全局学习路线图

```
┌─────────────────────────────────────────────────────────────────────┐
│                     Spring 源码学习路线                               │
├─────────────────────────────────────────────────────────────────────┤
│                                                                     │
│  第一阶段：IoC 容器基础（1~2周）                                      │
│  ┌───────────────────────────────────────────────────────────────┐  │
│  │ 第1步：BeanFactory 接口体系                                    │  │
│  │ 第2步：BeanDefinition 数据模型                                 │  │
│  │ 第3步：Bean 生命周期（最核心！）                                │  │
│  │ 第4步：ApplicationContext 启动流程                             │  │
│  └───────────────────────────────────────────────────────────────┘  │
│                              ↓                                      │
│  第二阶段：IoC 扩展机制（1周）                                       │
│  ┌───────────────────────────────────────────────────────────────┐  │
│  │ 第5步：BeanFactoryPostProcessor（修改 Bean 定义）               │  │
│  │ 第6步：BeanPostProcessor（增强 Bean 实例）                      │  │
│  │ 第7步：依赖注入原理（@Autowired 怎么生效的）                     │  │
│  │ 第8步：组件扫描（@ComponentScan 怎么工作的）                     │  │
│  └───────────────────────────────────────────────────────────────┘  │
│                              ↓                                      │
│  第三阶段：AOP 代理机制（1~2周）                                      │
│  ┌───────────────────────────────────────────────────────────────┐  │
│  │ 第9步：代理模式基础（JDK动态代理 vs CGLIB）                      │  │
│  │ 第10步：AOP 核心概念（Pointcut/Advice/Advisor）                 │  │
│  │ 第11步：自动代理创建过程                                        │  │
│  │ 第12步：拦截器链执行（责任链模式）                                │  │
│  └───────────────────────────────────────────────────────────────┘  │
│                              ↓                                      │
│  第四阶段：串联整合（3~5天）                                         │
│  ┌───────────────────────────────────────────────────────────────┐  │
│  │ 第13步：从 main() 到 getBean() 完整断点跟踪                     │  │
│  │ 第14步：循环依赖解决原理（三级缓存）                             │  │
│  │ 第15步：AOP 代理是在什么时候创建的                               │  │
│  └───────────────────────────────────────────────────────────────┘  │
│                                                                     │
└─────────────────────────────────────────────────────────────────────┘
```


## 二、第一阶段：IoC 容器基础

### 第1步：BeanFactory 接口体系

**目标**：理解 IoC 容器的顶层接口设计

**阅读顺序**：
```
BeanFactory                    ← 最基础的 getBean() 定义
  ├── ListableBeanFactory      ← 按类型批量获取
  ├── HierarchicalBeanFactory  ← 父子容器
  └── AutowireCapableBeanFactory ← 自动装配能力
        ↓ 汇聚
ConfigurableListableBeanFactory ← 最强接口
        ↓ 包装成
ApplicationContext              ← 你最熟悉的容器
```

**文件清单**：
| 序号 | 文件 | 阅读重点 |
|------|------|---------|
| 1 | `BeanFactory.java` | 看懂 `getBean()` 的各种重载 |
| 2 | `ListableBeanFactory.java` | 看懂 `getBeansOfType()` 等批量方法 |
| 3 | `ApplicationContext.java` | 看懂它继承了哪些能力 |
| 4 | `ConfigurableApplicationContext.java` | 看懂 `refresh()` 和 `close()` |

**检验**：能回答「ApplicationContext 和 BeanFactory 是什么关系？」

---

### 第2步：BeanDefinition 数据模型

**目标**：理解 Bean 在容器中的"身份证"长什么样

**阅读顺序**：
```
BeanDefinition（接口）
  └── AbstractBeanDefinition（实现类，持有所有属性）
        ├── RootBeanDefinition（运行时合并后的定义）
        └── GenericBeanDefinition（通用定义）
```

**文件清单**：
| 序号 | 文件 | 阅读重点 |
|------|------|---------|
| 1 | `BeanDefinition.java` | 看懂有哪些属性（scope、lazyInit、dependsOn、initMethod 等） |
| 2 | `AbstractBeanDefinition.java` | 看懂属性的实际存储和默认值 |

**检验**：能回答「BeanDefinition 里存了哪些信息？」

---

### 第3步：Bean 生命周期（最核心！）

**目标**：搞清楚一个 Bean 从创建到销毁的完整过程

**核心文件**：`AbstractAutowireCapableBeanFactory.java`

**Bean 生命周期流程图**：

```
                      ┌──────────────────────────────────┐
                      │      AbstractBeanFactory.getBean() │
                      │              ↓ doGetBean()        │
                      └──────────┬───────────────────────┘
                                 │
                      ┌──────────▼───────────────────────┐
                      │   1. 检查单例缓存（三级缓存）        │
                      │      getSingleton()               │
                      │      如果有 → 直接返回              │
                      └──────────┬───────────────────────┘
                                 │ 没有缓存
                      ┌──────────▼───────────────────────┐
                      │   2. 标记正在创建                  │
                      │      markBeanAsCreated()          │
                      └──────────┬───────────────────────┘
                                 │
                      ┌──────────▼───────────────────────┐
                      │   3. 处理 depends-on 依赖          │
                      │      递归 getBean() 先创建依赖      │
                      └──────────┬───────────────────────┘
                                 │
                      ┌──────────▼───────────────────────┐
                      │   4. 创建 Bean                    │
                      │      createBean() → doCreateBean() │
                      │      （下面详细展开）               │
                      └──────────┬───────────────────────┘
                                 │
                      ┌──────────▼───────────────────────┐
                      │   5. 注册销毁方法                  │
                      │      registerDisposableBeanIfNecessary() │
                      └──────────┬───────────────────────┘
                                 │
                      ┌──────────▼───────────────────────┐
                      │   6. 返回 Bean 实例               │
                      └──────────────────────────────────┘
```

**doCreateBean() 详细流程**：

```
┌──────────────────────────────────────────────────────────────┐
│                    doCreateBean() 详细流程                     │
├──────────────────────────────────────────────────────────────┤
│                                                              │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ 步骤1：实例化 createBeanInstance()                    │    │
│  │   ├── 有 Supplier？→ supplier.get()                  │    │
│  │   ├── 有工厂方法？→ instantiateUsingFactoryMethod()   │    │
│  │   ├── 有缓存构造器？→ autowireConstructor()           │    │
│  │   └── 都没有？→ 默认无参构造 instantiateBean()        │    │
│  └───────────────────────┬─────────────────────────────┘    │
│                          ↓                                   │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ 步骤2：MergedBeanDefinitionPostProcessor              │    │
│  │   AutowiredAnnotationBeanPostProcessor 在这里         │    │
│  │   解析 @Autowired 元数据（但还没注入）                  │    │
│  └───────────────────────┬─────────────────────────────┘    │
│                          ↓                                   │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ 步骤3：暴露早期引用（三级缓存）                         │    │
│  │   addSingletonFactory(beanName, () -> getEarlyBeanReference) │
│  │   🔑 这是解决循环依赖的关键！                          │    │
│  └───────────────────────┬─────────────────────────────┘    │
│                          ↓                                   │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ 步骤4a：依赖注入 populateBean()                       │    │
│  │   ├── postProcessAfterInstantiation() 回调            │    │
│  │   ├── 按名称自动装配 autowireByName()                 │    │
│  │   ├── 按类型自动装配 autowireByType()                 │    │
│  │   ├── postProcessProperties()                         │    │
│  │   │   └── @Autowired/@Value 在这里实际注入！           │    │
│  │   └── applyPropertyValues() 应用显式属性               │    │
│  └───────────────────────┬─────────────────────────────┘    │
│                          ↓                                   │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ 步骤4b：初始化 initializeBean()                       │    │
│  │   ├── invokeAwareMethods()                            │    │
│  │   │   └── BeanNameAware / BeanClassLoaderAware /      │    │
│  │   │       BeanFactoryAware                            │    │
│  │   ├── BeanPostProcessor.postProcessBeforeInit()       │    │
│  │   │   └── @PostConstruct 在这里执行！                  │    │
│  │   ├── invokeInitMethods()                             │    │
│  │   │   ├── InitializingBean.afterPropertiesSet()       │    │
│  │   │   └── 自定义 init-method                          │    │
│  │   └── BeanPostProcessor.postProcessAfterInit()        │    │
│  │       └── ⭐ AOP 代理在这里创建！                      │    │
│  └───────────────────────┬─────────────────────────────┘    │
│                          ↓                                   │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ 步骤5：注册销毁方法                                    │    │
│  │   @PreDestroy / DisposableBean / 自定义 destroy-method │    │
│  └─────────────────────────────────────────────────────┘    │
│                                                              │
└──────────────────────────────────────────────────────────────┘
```

**文件清单**：
| 序号 | 文件 | 阅读重点 |
|------|------|---------|
| 1 | `AbstractBeanFactory.java` | `doGetBean()` — 检查缓存、处理依赖、创建 Bean |
| 2 | `AbstractAutowireCapableBeanFactory.java` | ⭐ `doCreateBean()` — 整个生命周期在这里 |

**断点跟踪方法**：
1. 在 `AbstractAutowireCapableBeanFactory.doCreateBean()` 打断点
2. 运行 Demo 的 `Main.java`
3. 按 F7 进入每个子方法，F8 跳过

**检验**：能回答「Bean 的生命周期有几个阶段？每个阶段做了什么？」

---

### 第4步：ApplicationContext 启动流程

**目标**：理解容器启动时做了哪些事情

**核心文件**：`AbstractApplicationContext.java` 的 `refresh()` 方法

**refresh() 12 步流程图**：

```
┌──────────────────────────────────────────────────────────────┐
│                  AbstractApplicationContext.refresh()          │
├──────────────────────────────────────────────────────────────┤
│                                                              │
│  步骤1  prepareRefresh()                                     │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • 设置启动时间和 active 标志                            │    │
│  │ • 初始化属性源 initPropertySources()                    │    │
│  │ • 验证必需属性                                         │    │
│  └─────────────────────────────────────────────────────┘    │
│                          ↓                                   │
│  步骤2  obtainFreshBeanFactory()                             │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • GenericApplicationContext：直接返回已有的 BeanFactory  │    │
│  │ • AbstractRefreshableApplicationContext：销毁旧的，     │    │
│  │   创建新的，加载 BeanDefinition                         │    │
│  └─────────────────────────────────────────────────────┘    │
│                          ↓                                   │
│  步骤3  prepareBeanFactory()                                 │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • 设置类加载器、SpEL 解析器                             │    │
│  │ • 注册默认环境 Bean（environment、systemProperties）     │    │
│  │ • 注册 ApplicationContextAwareProcessor               │    │
│  └─────────────────────────────────────────────────────┘    │
│                          ↓                                   │
│  步骤4  postProcessBeanFactory()                             │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • 子类扩展点（如 Web 容器注册 ServletContext）           │    │
│  └─────────────────────────────────────────────────────┘    │
│                          ↓                                   │
│  步骤5  invokeBeanFactoryPostProcessors() ⭐                 │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • 执行 BeanDefinitionRegistryPostProcessor             │    │
│  │   └── ConfigurationClassPostProcessor                  │    │
│  │       └── 处理 @Configuration、@ComponentScan、         │    │
│  │           @Import、@Bean                                │    │
│  │ • 执行 BeanFactoryPostProcessor                         │    │
│  │   └── PropertySourcesPlaceholderConfigurer              │    │
│  │       └── 处理 ${...} 占位符                             │    │
│  │ ⚠️ 这一步会注册大量新的 BeanDefinition！                  │    │
│  └─────────────────────────────────────────────────────┘    │
│                          ↓                                   │
│  步骤6  registerBeanPostProcessors() ⭐                      │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • 找到所有 BeanPostProcessor Bean                       │    │
│  │ • 按 PriorityOrdered → Ordered → 普通 顺序注册          │    │
│  │ • 包括：AutowiredAnnotationBeanPostProcessor            │    │
│  │         CommonAnnotationBeanPostProcessor               │    │
│  │         AnnotationAwareAspectJAutoProxyCreator          │    │
│  └─────────────────────────────────────────────────────┘    │
│                          ↓                                   │
│  步骤7  initMessageSource()                                  │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • 初始化国际化 MessageSource                             │    │
│  └─────────────────────────────────────────────────────┘    │
│                          ↓                                   │
│  步骤8  initApplicationEventMulticaster()                    │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • 初始化事件广播器                                      │    │
│  └─────────────────────────────────────────────────────┘    │
│                          ↓                                   │
│  步骤9  onRefresh()                                          │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • 子类扩展（SpringBoot 在这里启动内嵌 Tomcat）           │    │
│  └─────────────────────────────────────────────────────┘    │
│                          ↓                                   │
│  步骤10 registerListeners()                                  │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • 注册 ApplicationListener                              │    │
│  └─────────────────────────────────────────────────────┘    │
│                          ↓                                   │
│  步骤11 finishBeanFactoryInitialization() ⭐                 │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • 实例化所有非懒加载的单例 Bean                          │    │
│  │ • 调用 beanFactory.preInstantiateSingletons()           │    │
│  │ • ⚠️ 所有 @Service/@Repository/@Component 在这里创建！   │    │
│  │ • 第3步的 Bean 生命周期流程在这里触发                     │    │
│  └─────────────────────────────────────────────────────┘    │
│                          ↓                                   │
│  步骤12 finishRefresh()                                      │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ • 清除资源缓存                                         │    │
│  │ • 初始化 LifecycleProcessor                             │    │
│  │ • 发布 ContextRefreshedEvent 事件                      │    │
│  └─────────────────────────────────────────────────────┘    │
│                                                              │
└──────────────────────────────────────────────────────────────┘
```

**断点跟踪方法**：
1. 在 `AbstractApplicationContext.refresh()` 打断点
2. 逐步 F8 跳过，观察每一步的输出
3. 对步骤5和步骤11用 F7 进入深入

**检验**：能回答「refresh() 的 12 步分别做了什么？哪几步最重要？」


## 三、第二阶段：IoC 扩展机制

### 第5步：BeanFactoryPostProcessor

**目标**：理解 Bean 实例化之前的扩展点

**执行时机**：`refresh()` 的步骤5

```
┌──────────────────────────────────────────────────────┐
│  BeanFactoryPostProcessor                             │
│  时机：Bean 实例化之前，操作的是 BeanDefinition         │
│                                                      │
│  ┌────────────────────────────────────────────────┐  │
│  │ BeanDefinitionRegistryPostProcessor             │  │
│  │ （BeanFactoryPostProcessor 的子接口）             │  │
│  │                                                │  │
│  │  代表：ConfigurationClassPostProcessor          │  │
│  │  作用：                                         │  │
│  │  1. 解析 @Configuration 类                      │  │
│  │  2. 处理 @ComponentScan → 触发组件扫描            │  │
│  │  3. 处理 @Import → 导入其他配置类                  │  │
│  │  4. 处理 @Bean → 注册 Bean 方法                  │  │
│  └────────────────────────────────────────────────┘  │
│                                                      │
│  ┌────────────────────────────────────────────────┐  │
│  │ BeanFactoryPostProcessor                        │  │
│  │                                                │  │
│  │  代表：PropertySourcesPlaceholderConfigurer      │  │
│  │  作用：处理 ${...} 占位符                         │  │
│  └────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────┘
```

---

### 第6步：BeanPostProcessor

**目标**：理解 Bean 实例化之后的扩展点

**执行时机**：`doCreateBean()` → `initializeBean()` 阶段

```
┌──────────────────────────────────────────────────────────────┐
│  BeanPostProcessor 执行顺序                                    │
│  时机：Bean 实例化之后，操作的是 Bean 实例                       │
│                                                              │
│  initializeBean() 内部执行顺序：                                │
│                                                              │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ 1. invokeAwareMethods()                                │  │
│  │    └── BeanNameAware / BeanClassLoaderAware /           │  │
│  │        BeanFactoryAware                                 │  │
│  ├────────────────────────────────────────────────────────┤  │
│  │ 2. BeanPostProcessor.postProcessBeforeInitialization() │  │
│  │    └── CommonAnnotationBeanPostProcessor                │  │
│  │        └── @PostConstruct 在这里执行                     │  │
│  ├────────────────────────────────────────────────────────┤  │
│  │ 3. invokeInitMethods()                                  │  │
│  │    ├── InitializingBean.afterPropertiesSet()            │  │
│  │    └── 自定义 init-method                                │  │
│  ├────────────────────────────────────────────────────────┤  │
│  │ 4. BeanPostProcessor.postProcessAfterInitialization()  │  │
│  │    └── AnnotationAwareAspectJAutoProxyCreator           │  │
│  │        └── ⭐ AOP 代理在这里创建！                       │  │
│  └────────────────────────────────────────────────────────┘  │
│                                                              │
│  主要的 BeanPostProcessor：                                    │
│  ┌──────────────────────────────┬─────────────────────────┐  │
│  │ 类名                         │ 作用                     │  │
│  ├──────────────────────────────┼─────────────────────────┤  │
│  │ AutowiredAnnotationBPP       │ 处理 @Autowired/@Value  │  │
│  │ CommonAnnotationBPP          │ 处理 @Resource          │  │
│  │                              │ @PostConstruct          │  │
│  │                              │ @PreDestroy             │  │
│  │ AnnotationAwareAspectJAuto   │ 处理 @Aspect → 创建代理  │  │
│  │ ProxyCreator                 │                         │  │
│  └──────────────────────────────┴─────────────────────────┘  │
└──────────────────────────────────────────────────────────────┘
```

---

### 第7步：依赖注入原理

**目标**：搞清楚 `@Autowired` 是怎么把依赖注入进来的

**核心文件**：`AutowiredAnnotationBeanPostProcessor.java`

**执行流程**：

```
┌──────────────────────────────────────────────────────────────┐
│  @Autowired 注入流程                                           │
│                                                              │
│  populateBean()                                              │
│    ↓                                                         │
│  AutowiredAnnotationBeanPostProcessor.postProcessProperties()│
│    ↓                                                         │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ 1. 找到所有标注 @Autowired 的字段和方法                   │  │
│  │    （在 MergedBeanDefinitionPostProcessor 阶段已缓存）    │  │
│  ├────────────────────────────────────────────────────────┤  │
│  │ 2. 对每个注入点，调用 resolveDependency()                 │  │
│  │    └── DefaultListableBeanFactory.doResolveDependency()  │  │
│  │        ├── 先查 @Value → 解析表达式                       │  │
│  │        ├── 按类型查找候选 Bean                             │  │
│  │        ├── 多个候选？                                     │  │
│  │        │   ├── 有 @Primary？→ 用它                        │  │
│  │        │   ├── 有 @Priority？→ 用优先级最高的              │  │
│  │        │   └── 有 @Qualifier？→ 按名称匹配                │  │
│  │        └── 只有一个？→ 直接返回                            │  │
│  ├────────────────────────────────────────────────────────┤  │
│  │ 3. 通过反射注入字段值                                     │  │
│  │    field.set(bean, resolvedDependency)                   │  │
│  └────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────┘
```

**文件清单**：
| 文件 | 作用 |
|------|------|
| `AutowiredAnnotationBeanPostProcessor.java` | 发现 @Autowired 注入点 |
| `DefaultListableBeanFactory.java` | `doResolveDependency()` 解析依赖 |

---

### 第8步：组件扫描原理

**目标**：搞清楚 `@ComponentScan` 是怎么扫描到 Bean 的

**执行流程**：

```
┌──────────────────────────────────────────────────────────────┐
│  @ComponentScan 执行流程                                       │
│                                                              │
│  refresh() 步骤5                                             │
│    ↓                                                         │
│  ConfigurationClassPostProcessor                             │
│    ↓                                                         │
│  解析 @Configuration 类                                       │
│    ↓                                                         │
│  发现 @ComponentScan("com.demo")                              │
│    ↓                                                         │
│  ClassPathBeanDefinitionScanner.scan()                        │
│    ↓                                                         │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ doScan() 核心流程：                                      │  │
│  │                                                        │  │
│  │ 1. findCandidateComponents(basePackage)                 │  │
│  │    └── 扫描 classpath 下所有 .class 文件                 │  │
│  │        ├── 用 ASM 读取字节码（不加载类）                  │  │
│  │        └── 检查是否有 @Component 注解                    │  │
│  │           （@Service/@Repository/@Controller             │  │
│  │            都是 @Component 的派生注解）                    │  │
│  │                                                        │  │
│  │ 2. 对每个候选类：                                        │  │
│  │    ├── 解析作用域 @Scope                                 │  │
│  │    ├── 生成 Bean 名称                                    │  │
│  │    ├── 处理通用注解（@Lazy、@Primary 等）                 │  │
│  │    └── 注册 BeanDefinition                               │  │
│  └────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────┘
```

**文件清单**：
| 文件 | 作用 |
|------|------|
| `ClassPathBeanDefinitionScanner.java` | 扫描 @Component |
| `ClassPathScanningCandidateComponentProvider.java` | 判断类是否有 @Component |
| `ConfigurationClassPostProcessor.java` | 解析 @ComponentScan 注解 |


## 四、第三阶段：AOP 代理机制

### 第9步：代理模式基础

**目标**：理解 JDK 动态代理和 CGLIB 代理的区别

```
┌──────────────────────────────────────────────────────────────┐
│  两种代理方式对比                                               │
│                                                              │
│  ┌─────────────────────────┬──────────────────────────────┐  │
│  │    JDK 动态代理          │       CGLIB 代理              │  │
│  ├─────────────────────────┼──────────────────────────────┤  │
│  │ 基于接口                 │ 基于继承（生成子类）            │  │
│  │ 目标类必须实现接口        │ 目标类不能是 final             │  │
│  │ Proxy.newProxyInstance() │ Enhancer.create()            │  │
│  │ InvocationHandler.invoke │ MethodInterceptor.intercept  │  │
│  │ 性能稍好                 │ 性能稍慢（需要生成字节码）       │  │
│  └─────────────────────────┴──────────────────────────────┘  │
│                                                              │
│  选择逻辑（DefaultAopProxyFactory.createAopProxy()）：          │
│                                                              │
│  proxyTargetClass=true？──是──→ CGLIB                         │
│        │ 否                                                   │
│        ↓                                                      │
│  目标类有接口？──否──→ CGLIB                                    │
│        │ 是                                                   │
│        ↓                                                      │
│  JDK 动态代理                                                  │
│                                                              │
│  ⚠️ SpringBoot 默认 proxyTargetClass=true，所以默认用 CGLIB    │
└──────────────────────────────────────────────────────────────┘
```

**文件清单**：
| 文件 | 阅读重点 |
|------|---------|
| `JdkDynamicAopProxy.java` | `invoke()` 方法 — 获取拦截器链、创建 MethodInvocation |
| `CglibAopProxy.java` | `DynamicAdvisedInterceptor.intercept()` — 同上 |
| `DefaultAopProxyFactory.java` | `createAopProxy()` — 选择逻辑 |

---

### 第10步：AOP 核心概念

**目标**：理解 Pointcut、Advice、Advisor 三个核心概念

```
┌──────────────────────────────────────────────────────────────┐
│  AOP 核心概念三角                                               │
│                                                              │
│              ┌─────────────┐                                 │
│              │   Advisor   │ = Pointcut + Advice              │
│              │  （通知器）   │                                 │
│              └──────┬──────┘                                 │
│                     │                                        │
│          ┌──────────┴──────────┐                             │
│          │                     │                             │
│  ┌───────▼───────┐    ┌───────▼───────┐                      │
│  │   Pointcut    │    │    Advice     │                      │
│  │   （切点）      │    │   （通知）     │                      │
│  │               │    │               │                      │
│  │ 在哪里做？      │    │ 做什么？       │                      │
│  └───────┬───────┘    └───────┬───────┘                      │
│          │                    │                             │
│  ┌───────▼───────┐    ┌───────▼───────┐                      │
│  │ ClassFilter   │    │ @Before       │ → MethodBeforeAdvice │
│  │ MethodMatcher │    │ @After        │ → MethodInterceptor  │
│  │               │    │ @AfterReturn  │ → AfterReturningAdvice│
│  │               │    │ @AfterThrow   │ → MethodInterceptor  │
│  │               │    │ @Around       │ → MethodInterceptor  │
│  └───────────────┘    └───────────────┘                      │
└──────────────────────────────────────────────────────────────┘
```

---

### 第11步：自动代理创建过程

**目标**：搞清楚 AOP 代理是在什么时候、怎么创建的

**核心文件**：`AbstractAutoProxyCreator.java`

```
┌──────────────────────────────────────────────────────────────┐
│  AOP 代理创建流程                                               │
│                                                              │
│  什么时候触发？                                                │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ @EnableAspectJAutoProxy                                │  │
│  │   ↓                                                    │  │
│  │ @Import(AspectJAutoProxyRegistrar.class)               │  │
│  │   ↓                                                    │  │
│  │ 注册 AnnotationAwareAspectJAutoProxyCreator            │  │
│  │ （这是一个 BeanPostProcessor）                            │  │
│  └────────────────────────────────────────────────────────┘  │
│                                                              │
│  怎么创建代理？                                                │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ 每个 Bean 初始化完成后：                                  │  │
│  │ postProcessAfterInitialization()                       │  │
│  │   ↓                                                    │  │
│  │ wrapIfNecessary()                                      │  │
│  │   ├── 1. 跳过基础设施类（Advice/Pointcut/Advisor）       │  │
│  │   ├── 2. findCandidateAdvisors()                       │  │
│  │   │      ├── 找到容器中所有 Advisor Bean                 │  │
│  │   │      └── 扫描所有 @Aspect 类，解析为 Advisor         │  │
│  │   ├── 3. findAdvisorsThatCanApply()                    │  │
│  │   │      └── 筛选出匹配当前 Bean 的 Advisor              │  │
│  │   ├── 4. 如果没有匹配的 → 返回原 Bean（不代理）           │  │
│  │   └── 5. 如果有匹配的 → createProxy()                   │  │
│  │           ├── 创建 ProxyFactory                          │  │
│  │           ├── 设置 TargetSource、Advisor、接口           │  │
│  │           └── proxyFactory.getProxy()                   │  │
│  │               └── 选择 JDK 或 CGLIB → 创建代理对象       │  │
│  └────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────┘
```

---

### 第12步：拦截器链执行（责任链模式）

**目标**：理解代理方法被调用时，通知是怎么依次执行的

**核心文件**：`ReflectiveMethodInvocation.java` 的 `proceed()` 方法

```
┌──────────────────────────────────────────────────────────────┐
│  拦截器链执行流程                                               │
│                                                              │
│  调用代理对象的方法                                             │
│    ↓                                                         │
│  JdkDynamicAopProxy.invoke()                                 │
│  或 CglibAopProxy.DynamicAdvisedInterceptor.intercept()     │
│    ↓                                                         │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ 1. 获取拦截器链                                         │  │
│  │    advised.getInterceptorsAndDynamicInterceptionAdvice() │  │
│  │    → 返回 List<MethodInterceptor>                       │  │
│  ├────────────────────────────────────────────────────────┤  │
│  │ 2. 如果链为空 → 直接反射调用目标方法                       │  │
│  ├────────────────────────────────────────────────────────┤  │
│  │ 3. 如果链不为空 → 创建 ReflectiveMethodInvocation        │  │
│  │    └── 调用 proceed()                                   │  │
│  └────────────────────────────────────────────────────────┘  │
│    ↓                                                         │
│  ┌────────────────────────────────────────────────────────┐  │
│  │  ReflectiveMethodInvocation.proceed() 责任链：           │  │
│  │                                                        │  │
│  │  index = -1（初始值）                                    │  │
│  │                                                        │  │
│  │  循环：                                                 │  │
│  │  ┌──────────────────────────────────────────────────┐  │  │
│  │  │ if index == 拦截器链长度 - 1                       │  │  │
│  │  │   → invokeJoinpoint()  ← 调用目标方法（终点）       │  │  │
│  │  │ else                                               │  │  │
│  │  │   → index++                                        │  │  │
│  │  │   → 取出第 index 个拦截器                           │  │  │
│  │  │   → 拦截器.invoke(this)  ← 传入自身，让拦截器决定    │  │  │
│  │  │                            是否继续调用 proceed()   │  │  │
│  │  └──────────────────────────────────────────────────┘  │  │
│  │                                                        │  │
│  │  执行顺序示例（@Around + @Before + 目标方法）：            │  │
│  │                                                        │  │
│  │  ExposeInvocationInterceptor                            │  │
│  │    ↓                                                   │  │
│  │  AspectJAroundAdvice（@Around 前半段）                   │  │
│  │    ↓ pjp.proceed()                                     │  │
│  │  AspectJMethodBeforeAdvice（@Before）                    │  │
│  │    ↓                                                   │  │
│  │  invokeJoinpoint() ← 目标方法执行                       │  │
│  │    ↓                                                   │  │
│  │  AspectJAfterAdvice（@After，finally 中执行）            │  │
│  │    ↓                                                   │  │
│  │  AspectJAfterReturningAdvice（@AfterReturning）         │  │
│  │    ↓                                                   │  │
│  │  AspectJAroundAdvice（@Around 后半段）                   │  │
│  └────────────────────────────────────────────────────────┘  │
└──────────────────────────────────────────────────────────────┘
```


## 五、第四阶段：串联整合

### 第13步：完整断点跟踪

**从 main() 到 getBean() 的完整调用链**：

```
Main.main()
  ↓
new AnnotationConfigApplicationContext(AppConfig.class)
  ├── this()                          ← 初始化 reader + scanner
  │   └── AnnotatedBeanDefinitionReader(this)
  │       └── registerAnnotationConfigProcessors() ← 注册内置 BPP
  ├── register(AppConfig.class)       ← 注册配置类
  └── refresh()                       ← 容器启动 12 步
      ├── 步骤5：解析 @ComponentScan → 扫描并注册所有 BeanDefinition
      ├── 步骤6：注册所有 BeanPostProcessor
      └── 步骤11：实例化所有单例 Bean
          └── 遍历每个 BeanDefinition
              └── getBean(name)
                  └── doGetBean()
                      └── createBean()
                          └── doCreateBean()     ← Bean 生命周期
                              ├── createBeanInstance()  ← 实例化
                              ├── populateBean()        ← @Autowired 注入
                              └── initializeBean()      ← 初始化
                                  └── postProcessAfterInit()
                                      └── AOP 代理在这里创建
```

---

### 第14步：循环依赖（三级缓存）

**核心文件**：`DefaultSingletonBeanRegistry.java`

```
┌──────────────────────────────────────────────────────────────┐
│  三级缓存机制                                                  │
│                                                              │
│  一级缓存：singletonObjects                                   │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ Map<String, Object>                                    │  │
│  │ 存放：完全初始化好的 Bean                                  │  │
│  └────────────────────────────────────────────────────────┘  │
│                                                              │
│  二级缓存：earlySingletonObjects                              │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ Map<String, Object>                                    │  │
│  │ 存放：提前暴露的 Bean（可能是代理对象）                     │  │
│  │ 作用：解决循环依赖时，让依赖方拿到引用                       │  │
│  └────────────────────────────────────────────────────────┘  │
│                                                              │
│  三级缓存：singletonFactories                                │
│  ┌────────────────────────────────────────────────────────┐  │
│  │ Map<String, ObjectFactory<?>>                          │  │
│  │ 存放：Bean 的工厂（lambda：() -> getEarlyBeanReference） │  │
│  │ 作用：延迟创建代理，只在需要时才生成代理对象                  │  │
│  └────────────────────────────────────────────────────────┘  │
│                                                              │
│  循环依赖示例：A 依赖 B，B 依赖 A                               │
│                                                              │
│  1. 创建 A → 实例化 A → A 放入三级缓存                         │
│  2. 填充 A 的依赖 → 发现需要 B → 去创建 B                     │
│  3. 创建 B → 实例化 B → B 放入三级缓存                         │
│  4. 填充 B 的依赖 → 发现需要 A                                │
│  5. 从三级缓存获取 A 的 ObjectFactory → 调用 getObject()       │
│     → 返回 A 的早期引用（如果需要代理则返回代理）                 │
│  6. A 的早期引用放入二级缓存，从三级缓存移除                     │
│  7. B 完成创建 → 放入一级缓存                                  │
│  8. A 拿到 B → A 完成创建 → 放入一级缓存                       │
│                                                              │
│  ⚠️ 不能解决的情况：                                           │
│  • 构造器注入的循环依赖（实例化阶段就需要依赖）                   │
│  • prototype 作用域的循环依赖                                  │
└──────────────────────────────────────────────────────────────┘
```

---

### 第15步：AOP 代理是在什么时候创建的

```
┌──────────────────────────────────────────────────────────────┐
│  AOP 代理创建时机                                              │
│                                                              │
│  答案：在 Bean 初始化的最后一步                                  │
│                                                              │
│  doCreateBean()                                              │
│    └── initializeBean()                                      │
│        └── applyBeanPostProcessorsAfterInitialization()      │
│            └── 遍历所有 BeanPostProcessor                     │
│                └── AnnotationAwareAspectJAutoProxyCreator     │
│                    └── postProcessAfterInitialization()       │
│                        └── wrapIfNecessary()                  │
│                            ├── 有匹配的 Advisor？             │
│                            │   ├── 是 → createProxy()        │
│                            │   └── 否 → 返回原 Bean           │
│                            └── createProxy()                  │
│                                ├── 创建 ProxyFactory          │
│                                ├── 设置 TargetSource          │
│                                ├── 设置匹配的 Advisor         │
│                                └── getProxy()                 │
│                                    ├── 有接口 → JDK 代理      │
│                                    └── 无接口 → CGLIB 代理    │
│                                                              │
│  关键点：                                                      │
│  • 代理是在 populateBean()（注入依赖）之后创建的                │
│  • 所以代理对象里已经包含了注入好的依赖                          │
│  • @PostConstruct 在代理创建之前执行                           │
└──────────────────────────────────────────────────────────────┘
```


## 六、阅读检查清单

完成每个阶段后，用下面的问题检验自己的理解：

### 第一阶段检查
- [ ] BeanFactory 和 ApplicationContext 是什么关系？
- [ ] BeanDefinition 里存了哪些信息？
- [ ] Bean 的生命周期有几个阶段？
- [ ] refresh() 的 12 步分别做了什么？
- [ ] @Autowired 是在哪个阶段注入的？
- [ ] @PostConstruct 是在哪个阶段执行的？

### 第二阶段检查
- [ ] BeanFactoryPostProcessor 和 BeanPostProcessor 有什么区别？
- [ ] @ComponentScan 是怎么扫描到类的？
- [ ] @Autowired 有多个候选时怎么选择？（@Primary、@Priority、@Qualifier）
- [ ] ConfigurationClassPostProcessor 做了哪些事？

### 第三阶段检查
- [ ] JDK 动态代理和 CGLIB 代理有什么区别？
- [ ] Spring 什么时候用 JDK 代理，什么时候用 CGLIB？
- [ ] @Aspect 类是怎么被解析成 Advisor 的？
- [ ] 拦截器链的执行顺序是什么？（@Around → @Before → 目标 → @After → @AfterReturning → @Around 后半段）
- [ ] proceed() 方法的责任链是怎么工作的？

### 第四阶段检查
- [ ] 循环依赖的三级缓存分别存了什么？
- [ ] 为什么需要三级而不是两级？
- [ ] 哪些情况的循环依赖无法解决？
- [ ] AOP 代理是在 Bean 生命周期的哪个阶段创建的？
- [ ] 从 main() 到 getBean() 的完整调用链是什么？
