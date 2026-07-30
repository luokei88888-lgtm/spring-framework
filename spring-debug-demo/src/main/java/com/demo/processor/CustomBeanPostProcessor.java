package com.demo.processor;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

/**
 * 自定义 BeanPostProcessor — 在每个 Bean 初始化前后执行
 *
 * ⭐ 调试要点：
 * - 在 AbstractAutowireCapableBeanFactory.initializeBean() 中被调用
 * - postProcessBeforeInitialization() 在 @PostConstruct 之前
 * - postProcessAfterInitialization() 在 @PostConstruct 之后（AOP 代理也是在这里创建的）
 *
 * 源码入口：
 * AbstractAutowireCapableBeanFactory.applyBeanPostProcessorsBeforeInitialization()
 * AbstractAutowireCapableBeanFactory.applyBeanPostProcessorsAfterInitialization()
 */
@Component
public class CustomBeanPostProcessor implements BeanPostProcessor {

    @Override
    public Object postProcessBeforeInitialization(Object bean, String beanName) throws BeansException {
        // 只打印自定义的 Bean，过滤掉 Spring 内部的 Bean
        if (beanName.startsWith("custom") || bean.getClass().getName().contains("com.demo")) {
            System.out.println("[CustomBeanPostProcessor] postProcessBeforeInitialization → Bean: " + beanName);
        }
        return bean;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (beanName.startsWith("custom") || bean.getClass().getName().contains("com.demo")) {
            System.out.println("[CustomBeanPostProcessor] postProcessAfterInitialization → Bean: " + beanName
                    + " (类型: " + bean.getClass().getSimpleName() + ")");
            // ⭐ 注意：如果这里返回的类型和原始类型不同，说明被 AOP 代理了！
        }
        return bean;
    }
}
