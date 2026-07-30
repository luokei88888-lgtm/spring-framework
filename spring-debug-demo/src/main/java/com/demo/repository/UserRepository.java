package com.demo.repository;

import com.demo.entity.User;
import org.springframework.stereotype.Repository;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * 数据访问层
 *
 * ⭐ 调试要点：
 * - @Repository 会被 ClassPathBeanDefinitionScanner 扫描为 BeanDefinition
 * - @PostConstruct 由 CommonAnnotationBeanPostProcessor 处理
 * - @PreDestroy 在容器关闭时调用
 */
@Repository
public class UserRepository {

    public UserRepository() {
        System.out.println("[UserRepository] 构造方法被调用 — Bean 实例化");
    }

    @PostConstruct
    public void init() {
        System.out.println("[UserRepository] @PostConstruct — 初始化完成");
    }

    @PreDestroy
    public void destroy() {
        System.out.println("[UserRepository] @PreDestroy — 销毁前回调");
    }

    public User findById(Long id) {
        System.out.println("[UserRepository] 查询用户 id=" + id);
        return new User(id, "用户" + id);
    }

    public void save(User user) {
        System.out.println("[UserRepository] 保存用户: " + user);
    }
}
