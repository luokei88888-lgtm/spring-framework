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

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLConnection;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;

import org.springframework.util.Assert;
import org.springframework.util.ClassUtils;
import org.springframework.util.ResourceUtils;
import org.springframework.util.StringUtils;
import org.springframework.util.function.IOConsumer;

/**
 * Default implementation of the {@link ResourceLoader} interface.
 *
 * <p>Used by {@link ResourceEditor}, and serves as base class for
 * {@link org.springframework.context.support.AbstractApplicationContext}.
 * Can also be used standalone.
 *
 * <p>Will return a {@link UrlResource} if the location value is a URL,
 * and a {@link ClassPathResource} if it is a non-URL path or a
 * "classpath:" pseudo-URL.
 *
 * @author Juergen Hoeller
 * @since 10.03.2004
 * @see FileSystemResourceLoader
 * @see org.springframework.context.support.ClassPathXmlApplicationContext
 *
 * <p><b>中文说明：</b>{@link ResourceLoader} 接口的默认实现类。
 * {@link ResourceEditor} 使用此类，同时也是 {@link org.springframework.context.support.AbstractApplicationContext}
 * 的父类，因此所有 Spring 应用上下文都间接继承此类。
 * 资源加载规则：URL 位置返回 {@link UrlResource}（文件 URL 返回 {@link FileUrlResource}），
 * classpath: 前缀返回 {@link ClassPathResource}，其余路径默认也解析为 classpath 资源。
 * 可以独立使用，也可以配合 ApplicationContext 使用。
 * @see FileSystemResourceLoader
 * @see org.springframework.context.support.ClassPathXmlApplicationContext
 */
public class DefaultResourceLoader implements ResourceLoader {

	private @Nullable ClassLoader classLoader;

	private final Set<ProtocolResolver> protocolResolvers = new LinkedHashSet<>(4);

	private final Map<Class<?>, Map<Resource, ?>> resourceCaches = new ConcurrentHashMap<>(4);


	/**
	 * Create a new DefaultResourceLoader.
	 * <p>ClassLoader access will happen using the thread context class loader
	 * at the time of actual resource access. For more control, pass
	 * a specific ClassLoader to {@link #DefaultResourceLoader(ClassLoader)}.
	 * @see java.lang.Thread#getContextClassLoader()
	 *
	 * <p><b>中文说明：</b>无参构造方法。ClassLoader 将在实际资源访问时使用线程上下文类加载器。
	 */
	public DefaultResourceLoader() {
	}

	/**
	 * Create a new DefaultResourceLoader.
	 * @param classLoader the ClassLoader to load class path resources with, or {@code null}
	 * for using the thread context class loader at the time of actual resource access
	 *
	 * <p><b>中文说明：</b>带 ClassLoader 参数的构造方法。
	 * @param classLoader 用于加载 classpath 资源的 ClassLoader，传 {@code null} 则在实际访问时使用线程上下文类加载器
	 */
	public DefaultResourceLoader(@Nullable ClassLoader classLoader) {
		this.classLoader = classLoader;
	}


	/**
	 * Specify the ClassLoader to load class path resources with, or {@code null}
	 * for using the thread context class loader at the time of actual resource access.
	 * <p>The default is that ClassLoader access will happen using the thread context
	 * class loader at the time of actual resource access.
	 *
	 * <p><b>中文说明：</b>设置用于加载 classpath 资源的 ClassLoader。
	 * @param classLoader 要使用的 ClassLoader，传 {@code null} 则使用线程上下文类加载器
	 */
	public void setClassLoader(@Nullable ClassLoader classLoader) {
		this.classLoader = classLoader;
	}

	/**
	 * Return the ClassLoader to load class path resources with.
	 * <p>Will get passed to ClassPathResource's constructor for all
	 * ClassPathResource objects created by this resource loader.
	 * @see ClassPathResource
	 *
	 * <p><b>中文说明：</b>返回用于加载 classpath 资源的 ClassLoader。
	 * 如果未显式设置，则返回 {@link ClassUtils#getDefaultClassLoader()} 的结果。
	 * @return 当前使用的 ClassLoader，可能为 {@code null}
	 */
	@Override
	public @Nullable ClassLoader getClassLoader() {
		return (this.classLoader != null ? this.classLoader : ClassUtils.getDefaultClassLoader());
	}

	/**
	 * Register the given resolver with this resource loader, allowing for
	 * additional protocols to be handled.
	 * <p>Any such resolver will be invoked ahead of this loader's standard
	 * resolution rules. It may therefore also override any default rules.
	 * @since 4.3
	 * @see #getProtocolResolvers()
	 *
	 * <p><b>中文说明：</b>注册一个自定义的协议解析器，用于处理额外的协议格式。
	 * 注册的解析器会在默认解析规则之前被调用，因此可以覆盖默认的资源解析行为。
	 * @param resolver 要注册的协议解析器，不能为 {@code null}
	 */
	public void addProtocolResolver(ProtocolResolver resolver) {
		Assert.notNull(resolver, "ProtocolResolver must not be null");
		this.protocolResolvers.add(resolver);
	}

	/**
	 * Return the collection of currently registered protocol resolvers,
	 * allowing for introspection as well as modification.
	 * @since 4.3
	 * @see #addProtocolResolver(ProtocolResolver)
	 *
	 * <p><b>中文说明：</b>返回当前已注册的协议解析器集合，可用于内省和修改。
	 * @return 已注册的协议解析器集合
	 */
	public Collection<ProtocolResolver> getProtocolResolvers() {
		return this.protocolResolvers;
	}

	/**
	 * Obtain a cache for the given value type, keyed by {@link Resource}.
	 * @param valueType the value type, for example, an ASM {@code MetadataReader}
	 * @return the cache {@link Map}, shared at the {@code ResourceLoader} level
	 * @since 5.0
	 *
	 * <p><b>中文说明：</b>获取指定值类型的资源缓存 Map（以 Resource 为键）。
	 * 缓存在 ResourceLoader 级别共享，例如 ASM MetadataReader 缓存即通过此方法获取。
	 * @param valueType 值类型，例如 ASM 的 {@code MetadataReader}
	 * @return 以 {@link Resource} 为键的缓存 Map
	 */
	@SuppressWarnings("unchecked")
	public <T> Map<Resource, T> getResourceCache(Class<T> valueType) {
		return (Map<Resource, T>) this.resourceCaches.computeIfAbsent(valueType, key -> new ConcurrentHashMap<>());
	}

	/**
	 * Clear all resource caches in this resource loader.
	 * @since 5.0
	 * @see #getResourceCache
	 *
	 * <p><b>中文说明：</b>清除此资源加载器中的所有资源缓存。
	 */
	public void clearResourceCaches() {
		this.resourceCaches.clear();
	}


	/**
	 * <b>中文说明：</b>核心资源加载方法。根据位置字符串的前缀选择不同的解析策略：
	 * <ol>
	 *   <li>先尝试所有已注册的 {@link ProtocolResolver}</li>
	 *   <li>以 {@code "/"} 开头的路径通过 {@link #getResourceByPath} 解析</li>
	 *   <li>以 {@code "classpath:"} 开头的返回 {@link ClassPathResource}</li>
	 *   <li>以 {@code "classpath*:"} 开头的返回 {@link ClassPathAllResource}（多内容资源）</li>
	 *   <li>其余尝试解析为 URL：文件 URL 返回 {@link FileUrlResource}，其他 URL 返回 {@link UrlResource}</li>
	 *   <li>URL 解析失败则回退到 {@link #getResourceByPath}</li>
	 * </ol>
	 * @param location 资源位置字符串
	 * @return 对应的 Resource 句柄，永不返回 {@code null}
	 */
	@Override
	public Resource getResource(String location) {
		Assert.notNull(location, "Location must not be null");

		for (ProtocolResolver protocolResolver : getProtocolResolvers()) {
			Resource resource = protocolResolver.resolve(location, this);
			if (resource != null) {
				return resource;
			}
		}

		if (location.startsWith("/")) {
			return getResourceByPath(location);
		}
		else if (location.startsWith(CLASSPATH_URL_PREFIX)) {
			return new ClassPathResource(location.substring(CLASSPATH_URL_PREFIX.length()), getClassLoader());
		}
		else if (location.startsWith(CLASSPATH_ALL_URL_PREFIX)) {
			return new ClassPathAllResource(location.substring(CLASSPATH_ALL_URL_PREFIX.length()), getClassLoader());
		}
		else {
			try {
				// Try to parse the location as a URL...
				URL url = ResourceUtils.toURL(location);
				return (ResourceUtils.isFileURL(url) ? new FileUrlResource(url) : new UrlResource(url));
			}
			catch (MalformedURLException ex) {
				// No URL -> resolve as resource path.
				return getResourceByPath(location);
			}
		}
	}

	/**
	 * Return a Resource handle for the resource at the given path.
	 * <p>The default implementation supports class path locations. This should
	 * be appropriate for standalone implementations but can be overridden,
	 * for example, for implementations targeted at a Servlet container.
	 * @param path the path to the resource
	 * @return the corresponding Resource handle
	 * @see ClassPathResource
	 * @see org.springframework.context.support.FileSystemXmlApplicationContext#getResourceByPath
	 * @see org.springframework.web.context.support.XmlWebApplicationContext#getResourceByPath
	 *
	 * <p><b>中文说明：</b>根据路径返回资源句柄。默认实现将路径解析为 classpath 资源。
	 * 子类可以覆盖此方法以支持不同的解析策略，例如 {@code FileSystemXmlApplicationContext}
	 * 将路径解析为文件系统资源，{@code XmlWebApplicationContext} 将路径解析为 Servlet 上下文资源。
	 * @param path 资源路径
	 * @return 对应的 Resource 句柄
	 */
	protected Resource getResourceByPath(String path) {
		return new ClassPathContextResource(path, getClassLoader());
	}


	/**
	 * A multi-content ClassPathResource handle that can expose the content
	 * from all matching resources in the classpath.
	 * @since 7.1
	 *
	 * <p><b>中文说明：</b>多内容 ClassPathResource 句柄，用于 {@code "classpath*:"} 前缀的资源加载。
	 * 能够将 classpath 中所有匹配的资源内容暴露出来，{@link #getInputStream()} 返回合并后的流，
	 * {@link #consumeContent} 则逐个处理每个匹配资源的内容。
	 */
	protected static class ClassPathAllResource extends ClassPathResource {

		public ClassPathAllResource(String path, @Nullable ClassLoader classLoader) {
			super(path, classLoader);
		}

		@Override
		public boolean isFile() {
			return false;
		}

		@Override
		public URL getURL() throws IOException {
			throw new FileNotFoundException(
					getDescription() + " cannot be resolved to single URL or File - use 'classpath:' instead");
		}

		@Override
		public long contentLength() throws IOException {
			long combinedLength = 0;
			ClassLoader cl = getClassLoader();
			Enumeration<URL> urls = (cl != null ? cl.getResources(getPath()) : ClassLoader.getSystemResources(getPath()));
			while (urls.hasMoreElements()) {
				URLConnection con = urls.nextElement().openConnection();
				long length = con.getContentLengthLong();
				if (length < 0) {
					return -1;
				}
				combinedLength += length;
			}
			return combinedLength;
		}

		@Override
		public InputStream getInputStream() throws IOException {
			List<InputStream> streams = new ArrayList<>();
			ClassLoader cl = getClassLoader();
			Enumeration<URL> urls = (cl != null ? cl.getResources(getPath()) : ClassLoader.getSystemResources(getPath()));
			while (urls.hasMoreElements()) {
				try {
					streams.add(urls.nextElement().openStream());
				}
				catch (IOException ex) {
					streams.forEach(stream -> {
						try {
							stream.close();
						}
						catch (IOException ex2) {
							ex.addSuppressed(ex2);
						}
					});
					throw ex;
				}
			}
			return switch (streams.size()) {
				case 0 -> InputStream.nullInputStream();
				case 1 -> streams.get(0);
				default -> new SequenceInputStream(Collections.enumeration(streams));
			};
		}

		@Override
		public void consumeContent(IOConsumer<InputStream> consumer) throws IOException {
			ClassLoader cl = getClassLoader();
			Enumeration<URL> urls = (cl != null ? cl.getResources(getPath()) : ClassLoader.getSystemResources(getPath()));
			while (urls.hasMoreElements()) {
				try (InputStream inputStream = urls.nextElement().openStream()) {
					consumer.accept(inputStream);
				}
			}
		}

		@Override
		public Resource createRelative(String relativePath) {
			String pathToUse = StringUtils.applyRelativePath(getPath(), relativePath);
			return new ClassPathAllResource(pathToUse, getClassLoader());
		}

		@Override
		public String getDescription() {
			return "'classpath*:' resource [" + getPath() + "]";
		}
	}


	/**
	 * ClassPathResource that explicitly expresses a context-relative path
	 * through implementing the ContextResource interface.
	 *
	 * <p><b>中文说明：</b>实现了 {@link ContextResource} 接口的 ClassPathResource，
	 * 表示一个相对于应用上下文的 classpath 路径资源。
	 * 由 {@link #getResourceByPath} 方法在默认实现中使用。
	 */
	protected static class ClassPathContextResource extends ClassPathResource implements ContextResource {

		public ClassPathContextResource(String path, @Nullable ClassLoader classLoader) {
			super(path, classLoader);
		}

		@Override
		public String getPathWithinContext() {
			return getPath();
		}

		@Override
		public Resource createRelative(String relativePath) {
			String pathToUse = StringUtils.applyRelativePath(getPath(), relativePath);
			return new ClassPathContextResource(pathToUse, getClassLoader());
		}
	}

}
