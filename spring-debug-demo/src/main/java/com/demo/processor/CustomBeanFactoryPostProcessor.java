package com.demo.processor;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.stereotype.Component;

/**
 * 自定义 BeanFactoryPostProcessor — 在所有 Bean 实例化之前执行
 *
 * ⭐ 调试要点：
 * - 在 AbstractApplicationContext.invokeBeanFactoryPostProcessors() 中执行
 * - 此时 Bean 还没有被创建，只能操作 BeanDefinition
 * - 用途：修改 Bean 定义的属性、注册新的 BeanDefinition
 *
 * 源码入口：
 * PostProcessorRegistrationDelegate.invokeBeanFactoryPostProcessors()
 */
@Component
public class CustomBeanFactoryPostProcessor implements BeanFactoryPostProcessor {

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        System.out.println("[CustomBeanFactoryPostProcessor] ===== BeanFactory 后处理器执行 =====");
        System.out.println("此时 Bean 还没有被实例化，当前 BeanDefinition 数量: " + beanFactory.getBeanDefinitionCount());

        // 列出所有 BeanDefinition 的名字
        for (String name : beanFactory.getBeanDefinitionNames()) {
            System.out.println("  → BeanDefinition: " + name);
        }
    }
}
