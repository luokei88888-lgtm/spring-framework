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

package org.springframework.core.io;

import org.jspecify.annotations.Nullable;

import org.springframework.util.ResourceUtils;

/**
 * Strategy interface for loading resources (for example, class path or file system
 * resources). An {@link org.springframework.context.ApplicationContext}
 * is required to provide this functionality plus extended
 * {@link org.springframework.core.io.support.ResourcePatternResolver} support.
 *
 * <p>{@link DefaultResourceLoader} is a standalone implementation that is
 * usable outside an ApplicationContext and is also used by {@link ResourceEditor}.
 *
 * <p>Bean properties of type {@code Resource} and {@code Resource[]} can be populated
 * from Strings when running in an ApplicationContext, using the particular
 * context's resource loading strategy.
 *
 * @author Juergen Hoeller
 * @since 10.03.2004
 * @see Resource
 * @see org.springframework.core.io.support.ResourcePatternResolver
 * @see org.springframework.context.ApplicationContext
 * @see org.springframework.context.ResourceLoaderAware
 *
 * <p><b>中文说明：</b>资源加载器的顶层策略接口，定义了根据资源位置字符串加载 {@link Resource} 的统一抽象。
 * Spring 的 {@code ApplicationContext} 直接继承此接口，因此每个应用上下文本身就是一个资源加载器。
 * 位置字符串支持 URL（如 {@code "file:C:/test.properties"}）、classpath 伪 URL（如 {@code "classpath:test.properties"}）等格式。
 * @see Resource
 * @see org.springframework.core.io.support.ResourcePatternResolver
 * @see org.springframework.context.ApplicationContext
 * @see org.springframework.context.ResourceLoaderAware
 */
public interface ResourceLoader {

	/**
	 * Pseudo URL prefix for loading from the class path: {@value}.
	 * <p>This retrieves the "nearest" matching resource in the classpath.
	 * @see ClassLoader#getResource
	 *
	 * <p><b>中文说明：</b>classpath 伪 URL 前缀常量，值为 {@code "classpath:"}。
	 * 使用此前缀时，会从 classpath 中加载"最近"匹配的单个资源。
	 */
	String CLASSPATH_URL_PREFIX = ResourceUtils.CLASSPATH_URL_PREFIX;

	/**
	 * Pseudo URL prefix for all matching resources from the class path: {@value}.
	 * <p>This differs from the common {@link #CLASSPATH_URL_PREFIX "classpath:"} prefix
	 * in that it retrieves all matching resources for a given path. For example, to
	 * locate all "messages.properties" files in the root of all deployed JAR files
	 * you can use the location pattern {@code "classpath*:/messages.properties"}.
	 * <p>As of Spring Framework 6.0, the semantics for the {@code "classpath*:"}
	 * prefix have been expanded to include the module path as well as the class path.
	 * <p>As of Spring Framework 7.1, this prefix is supported for {@link #getResource}
	 * calls as well (exposing a multi-content resource handle), rather than just for
	 * {@link org.springframework.core.io.support.ResourcePatternResolver#getResources}.
	 * @since 7.1 (previously only declared on the
	 * {@link org.springframework.core.io.support.ResourcePatternResolver} sub-interface)
	 * @see ClassLoader#getResources
	 * @see Resource#consumeContent
	 *
	 * <p><b>中文说明：</b>classpath 全匹配伪 URL 前缀常量，值为 {@code "classpath*:"}。
	 * 使用此前缀时，会从 classpath 中加载所有匹配的资源（包括模块路径和 classpath），
	 * 例如 {@code "classpath*:/messages.properties"} 会找到所有 JAR 中的 messages.properties。
	 * 返回的 Resource 是一个多内容资源句柄，通过 {@code consumeContent} 方法可逐个访问每个匹配的资源。
	 */
	String CLASSPATH_ALL_URL_PREFIX = "classpath*:";


	/**
	 * Return a {@code Resource} handle for the specified resource location.
	 * <p>The handle should always be a reusable resource descriptor,
	 * allowing for multiple {@link Resource#getInputStream()} calls.
	 * <ul>
	 * <li>Must support fully qualified URLs, for example, "file:C:/test.properties".
	 * <li>Must support classpath pseudo-URLs, for example, "classpath:test.properties".
	 * (Exposing the "nearest" resource in the classpath; see {@link ClassLoader#getResource}.)
	 * <li>Should support classpath-all URLs, for example, "classpath*:test.properties".
	 * (If supported, the returned {@code Resource} needs to expose the entire content of
	 * all same-named resources in the classpath through {@link Resource#consumeContent};
	 * see {@link ClassLoader#getResources}.
	 * For individual access to each such matching resource in the classpath, use
	 * {@link org.springframework.core.io.support.ResourcePatternResolver#getResources}.)
	 * <li>Should support relative file paths, for example, "WEB-INF/test.properties".
	 * (This will be implementation-specific, typically provided by an
	 * ApplicationContext implementation.)
	 * </ul>
	 * <p>Note that a {@code Resource} handle does not imply an existing resource;
	 * you need to invoke {@link Resource#exists} to check for existence.
	 * @param location the resource location
	 * @return a corresponding {@code Resource} handle (never {@code null})
	 * @see #CLASSPATH_URL_PREFIX
	 * @see #CLASSPATH_ALL_URL_PREFIX
	 * @see Resource#exists()
	 * @see Resource#consumeContent
	 *
	 * <p><b>中文说明：</b>根据资源位置字符串返回对应的 {@link Resource} 句柄。
	 * 返回的 Resource 并不代表资源一定存在，需要调用 {@code Resource.exists()} 进行确认。
	 * 子接口 {@link org.springframework.core.io.support.ResourcePatternResolver 资源模式解析器} 扩展了此方法，
	 * 支持 Ant 风格通配符匹配多个资源。
	 * @param location 资源位置字符串，支持 URL、classpath:、classpath*:、相对路径等
	 * @return 资源句柄，永不返回 {@code null}
	 */
	Resource getResource(String location);

	/**
	 * Expose the {@link ClassLoader} used by this {@code ResourceLoader}.
	 * <p>Clients which need to access the {@code ClassLoader} directly can do so
	 * in a uniform manner with the {@code ResourceLoader}, rather than relying
	 * on the thread context {@code ClassLoader}.
	 * @return the {@code ClassLoader}
	 * (only {@code null} if even the system {@code ClassLoader} isn't accessible)
	 * @see org.springframework.util.ClassUtils#getDefaultClassLoader()
	 * @see org.springframework.util.ClassUtils#forName(String, ClassLoader)
	 *
	 * <p><b>中文说明：</b>暴露此资源加载器使用的 {@link ClassLoader}。
	 * 客户端可以通过此方法统一获取 ClassLoader，而无需依赖线程上下文的 ClassLoader。
	 * @return 当前使用的 ClassLoader，仅当系统 ClassLoader 也不可访问时才返回 {@code null}
	 */
	@Nullable ClassLoader getClassLoader();

}
