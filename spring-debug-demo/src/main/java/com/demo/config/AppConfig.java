package com.demo.config;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

/**
 * Spring 配置类
 *
 * ⭐ 调试要点：
 * - @ComponentScan 会触发 ClassPathBeanDefinitionScanner 扫描
 * - @EnableAspectJAutoProxy 会注册 AnnotationAwareAspectJAutoProxyCreator
 *
 * 源码入口：
 * - AnnotatedBeanDefinitionReader.register()          — 注册配置类
 * - ConfigurationClassPostProcessor                    — 处理 @Configuration/@ComponentScan
 * - AspectJAutoProxyRegistrar                         — 处理 @EnableAspectJAutoProxy
 */
@Configuration
@ComponentScan("com.demo")
@EnableAspectJAutoProxy
public class AppConfig {
}
