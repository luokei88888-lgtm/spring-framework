package com.demo.aspect;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.stereotype.Component;

/**
 * 日志切面 — 演示 AOP 的五种通知类型
 *
 * ⭐ 调试要点：
 *
 * 这个类会被 ReflectiveAspectJAdvisorFactory 解析：
 * - @Before  → AspectJMethodBeforeAdvice
 * - @After   → AspectJAfterAdvice（MethodInterceptor）
 * - @AfterReturning → AspectJAfterReturningAdvice
 * - @AfterThrowing  → AspectJAfterThrowingAdvice（MethodInterceptor）
 * - @Around  → AspectJAroundAdvice（MethodInterceptor）
 *
 * 执行时进入 ReflectiveMethodInvocation.proceed()，按责任链顺序调用
 */
@Aspect
@Component
public class LogAspect {

    /**
     * 切入点：com.demo.service 包下所有类的所有公共方法
     */
    @Pointcut("execution(public * com.demo.service..*.*(..))")
    public void servicePointcut() {
    }

    /**
     * @Around 环绕通知 — 最强的通知类型，可以控制是否执行目标方法
     *
     * ⭐ 源码：AspectJAroundAdvice.invoke()
     *   → 创建 MethodInvocationProceedingJoinPoint
     *   → 调用你的 advice 方法，传入 ProceedingJoinPoint
     *   → 你调用 pjp.proceed() 时，继续执行拦截器链
     */
    @Around("servicePointcut()")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        String methodName = pjp.getSignature().getName();
        System.out.println("[AOP @Around 前] " + methodName + "() 开始执行，参数: " + java.util.Arrays.toString(pjp.getArgs()));

        long start = System.currentTimeMillis();
        try {
            // ⭐ 断点：F7 进入 proceed()，会走到 ReflectiveMethodInvocation.proceed()
            Object result = pjp.proceed();
            System.out.println("[AOP @Around 后] " + methodName + "() 返回: " + result);
            return result;
        } catch (Throwable t) {
            System.out.println("[AOP @Around 异常] " + methodName + "() 抛出: " + t.getMessage());
            throw t;
        } finally {
            System.out.println("[AOP @Around 耗时] " + methodName + "() 耗时: " + (System.currentTimeMillis() - start) + "ms");
        }
    }

    /**
     * @Before 前置通知 — 在方法执行前调用
     *
     * ⭐ 源码：AspectJMethodBeforeAdvice.before()
     */
    @Before("servicePointcut()")
    public void before() {
        System.out.println("[AOP @Before] 方法即将执行");
    }

    /**
     * @After 后置通知 — 无论是否异常都会执行（类似 finally）
     *
     * ⭐ 源码：AspectJAfterAdvice — 在 proceed() 的 finally 块中调用
     */
    @After("servicePointcut()")
    public void after() {
        System.out.println("[AOP @After] 方法执行完毕（无论是否异常）");
    }

    /**
     * @AfterReturning 返回通知 — 方法正常返回后调用
     *
     * ⭐ 源码：AspectJAfterReturningAdvice.afterReturning()
     */
    @AfterReturning(pointcut = "servicePointcut()", returning = "result")
    public void afterReturning(Object result) {
        System.out.println("[AOP @AfterReturning] 方法正常返回，结果: " + result);
    }

    /**
     * @AfterThrowing 异常通知 — 方法抛出异常后调用
     *
     * ⭐ 源码：AspectJAfterThrowingAdvice — 在 catch 块中调用
     */
    @AfterThrowing(pointcut = "servicePointcut()", throwing = "ex")
    public void afterThrowing(Exception ex) {
        System.out.println("[AOP @AfterThrowing] 方法抛出异常: " + ex.getMessage());
    }
}
