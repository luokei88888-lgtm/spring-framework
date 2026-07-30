package com.demo.service;

import com.demo.entity.User;
import com.demo.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * 用户业务层
 *
 * ⭐ 调试要点：
 * - @Autowired 由 AutowiredAnnotationBeanPostProcessor 在 populateBean() 阶段处理
 * - 这个类会被 AOP 代理（因为 LogAspect 切入了 com.demo.service 包下的所有方法）
 *
 * 源码断点：
 * 1. AbstractAutowireCapableBeanFactory.populateBean()
 *    → AutowiredAnnotationBeanPostProcessor.postProcessProperties()
 *    → 反射注入 userRepository
 *
 * 2. AbstractAutoProxyCreator.postProcessAfterInitialization()
 *    → 发现有匹配的 Advisor → 创建代理
 */
@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    public UserService() {
        System.out.println("[UserService] 构造方法被调用 — Bean 实例化");
    }

    @PostConstruct
    public void init() {
        System.out.println("[UserService] @PostConstruct — 初始化完成");
    }

    @PreDestroy
    public void destroy() {
        System.out.println("[UserService] @PreDestroy — 销毁前回调");
    }

    /**
     * 创建用户 — 会被 AOP 拦截
     */
    public User createUser(String name) {
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("用户名不能为空");
        }
        System.out.println("[UserService] 执行 createUser(" + name + ") 业务逻辑");
        User user = new User(System.currentTimeMillis(), name);
        userRepository.save(user);
        return user;
    }

    /**
     * 查询用户 — 会被 AOP 拦截
     */
    public User findUserById(Long id) {
        System.out.println("[UserService] 执行 findUserById(" + id + ") 业务逻辑");
        return userRepository.findById(id);
    }
}
