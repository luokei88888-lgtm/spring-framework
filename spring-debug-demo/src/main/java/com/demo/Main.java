package com.demo;

import com.demo.config.AppConfig;
import com.demo.service.UserService;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

/**
 * Spring 源码调试入口
 *
 * 推荐断点位置（按启动顺序）：
 *
 * 【IoC 部分】
 * 1. AbstractApplicationContext.refresh()                          — 容器启动的 12 步流程
 * 2. AbstractApplicationContext.invokeBeanFactoryPostProcessors() — 组件扫描在这里触发
 * 3. AbstractApplicationContext.registerBeanPostProcessors()      — 注册 @Autowired 等处理器
 * 4. AbstractAutowireCapableBeanFactory.doCreateBean()            — Bean 创建入口
 * 5. AbstractAutowireCapableBeanFactory.populateBean()            — 依赖注入
 * 6. AbstractAutowireCapableBeanFactory.initializeBean()          — 初始化 + BeanPostProcessor
 *
 * 【AOP 部分】
 * 7. AbstractAutoProxyCreator.postProcessAfterInitialization()    — 判断是否需要代理
 * 8. JdkDynamicAopProxy.invoke()                                  — JDK 代理执行
 * 9. CglibAopProxy$CglibAopProxyAdapter.intercept()              — CGLIB 代理执行
 * 10. ReflectiveMethodInvocation.proceed()                        — 拦截器链执行
 */
public class Main {

    public static void main(String[] args) {
        System.out.println("========== Spring 容器启动 ==========\n");

        // ⭐ 断点 1: 进入这里，F7 进入 refresh() 开始跟源码
        AnnotationConfigApplicationContext context =
                new AnnotationConfigApplicationContext(AppConfig.class);

        System.out.println("\n========== 从容器获取 Bean ==========\n");

        // ⭐ 断点 2: getBean() 会触发 Bean 的创建流程
        UserService userService = context.getBean(UserService.class);

        System.out.println("\n========== 调用业务方法（触发 AOP）==========\n");

        // ⭐ 断点 3: 调用方法时会进入 AOP 代理的 invoke/intercept
        userService.createUser("张三");

        System.out.println();

        // 测试 @AfterThrowing
        try {
            userService.createUser("");  // 空名字会抛异常
        } catch (Exception e) {
            System.out.println("捕获到异常: " + e.getMessage());
        }

        System.out.println();

        // 测试另一个方法
        userService.findUserById(1L);

        System.out.println("\n========== 关闭容器 ==========\n");

        // ⭐ 断点 4: 关闭时会执行 @PreDestroy 和 DisposableBean
        context.close();
    }
}
