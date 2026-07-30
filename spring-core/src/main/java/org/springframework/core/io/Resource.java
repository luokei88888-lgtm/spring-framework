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

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URL;
import java.nio.channels.Channels;
import java.nio.channels.ReadableByteChannel;
import java.nio.charset.Charset;
import java.nio.file.Path;

import org.jspecify.annotations.Nullable;

import org.springframework.util.FileCopyUtils;
import org.springframework.util.function.IOConsumer;

/**
 * Interface for a resource descriptor that abstracts from the actual
 * type of underlying resource, such as a file or class path resource.
 *
 * <p>An InputStream can be opened for every resource if it exists in
 * physical form, but a URL or File handle can just be returned for
 * certain resources. The actual behavior is implementation-specific.
 *
 * @author Juergen Hoeller
 * @author Arjen Poutsma
 * @since 28.12.2003
 * @see #getInputStream()
 * @see #getURL()
 * @see #getURI()
 * @see #getFile()
 * @see WritableResource
 * @see ContextResource
 * @see UrlResource
 * @see FileUrlResource
 * @see FileSystemResource
 * @see ClassPathResource
 * @see ByteArrayResource
 * @see InputStreamResource
 *
 * <p><b>中文说明：</b>资源描述符的顶层接口，对底层资源类型（文件、classpath 资源、URL 资源等）进行了统一抽象。
 * 每个 Resource 实现都代表一种特定来源的资源，如 {@link FileUrlResource}（文件系统 URL）、
 * {@link ClassPathResource}（classpath 资源）、{@link FileSystemResource}（文件系统资源）、
 * {@link ByteArrayResource}（字节数组资源）等。
 * 通过 {@link ResourceLoader} 加载资源时返回的就是此接口的实例。
 * @see #getInputStream()
 * @see #getURL()
 * @see #getURI()
 * @see #getFile()
 * @see WritableResource
 * @see ContextResource
 * @see UrlResource
 * @see FileUrlResource
 * @see FileSystemResource
 * @see ClassPathResource
 * @see ByteArrayResource
 * @see InputStreamResource
 */
public interface Resource extends InputStreamSource {

	/**
	 * Determine whether this resource actually exists in physical form.
	 * <p>This method performs a definitive existence check, whereas the
	 * existence of a {@code Resource} handle only guarantees a valid
	 * descriptor handle.
	 *
	 * <p><b>中文说明：</b>判断此资源是否真实存在于物理形态中。
	 * 获取到 Resource 句柄并不意味着资源一定存在，必须通过此方法进行确认。
	 * @return 如果资源实际存在则返回 {@code true}
	 */
	boolean exists();

	/**
	 * Indicate whether non-empty contents of this resource can be read via
	 * {@link #getInputStream()}.
	 * <p>Will be {@code true} for typical resource descriptors that exist
	 * since it strictly implies {@link #exists()} semantics as of 5.1.
	 * Note that actual content reading may still fail when attempted.
	 * However, a value of {@code false} is a definitive indication
	 * that the resource content cannot be read.
	 * @see #getInputStream()
	 * @see #exists()
	 *
	 * <p><b>中文说明：</b>判断此资源的内容是否可通过 {@link #getInputStream()} 读取。
	 * 返回 {@code true} 意味着资源存在且内容可读（隐含 {@link #exists()} 为 true）；
	 * 返回 {@code false} 则明确表示内容不可读。实际读取时仍可能失败。
	 */
	default boolean isReadable() {
		return exists();
	}

	/**
	 * Indicate whether this resource represents a handle with an open stream.
	 * If {@code true}, the InputStream cannot be read multiple times,
	 * and must be read and closed to avoid resource leaks.
	 * <p>Will be {@code false} for typical resource descriptors.
	 *
	 * <p><b>中文说明：</b>判断此资源是否代表一个已打开的流句柄。
	 * 如果返回 {@code true}，则 InputStream 不能被多次读取，必须读取并关闭以避免资源泄漏。
	 * 典型的资源描述符通常返回 {@code false}。
	 * @return 如果资源持有一个已打开的流则返回 {@code true}
	 */
	default boolean isOpen() {
		return false;
	}

	/**
	 * Determine whether this resource represents a file in a file system.
	 * <p>A value of {@code true} suggests (but does not guarantee) that a
	 * {@link #getFile()} call will succeed. For non-default file systems,
	 * {@link #getFilePath()} is the more reliable follow-up call.
	 * <p>This is conservatively {@code false} by default.
	 * @since 5.0
	 * @see #getFile()
	 * @see #getFilePath()
	 *
	 * <p><b>中文说明：</b>判断此资源是否代表文件系统中的一个文件。
	 * 返回 {@code true} 表示 {@link #getFile()} 调用可能成功（但不保证）；
	 * 对于非默认文件系统，建议使用 {@link #getFilePath()} 作为更可靠的替代方法。
	 */
	default boolean isFile() {
		return false;
	}

	/**
	 * Return a URL handle for this resource.
	 * @throws IOException if the resource cannot be resolved as URL,
	 * i.e. if the resource is not available as a descriptor
	 *
	 * <p><b>中文说明：</b>返回此资源的 URL 句柄。
	 * @return 资源对应的 URL
	 * @throws IOException 如果资源无法解析为 URL
	 */
	URL getURL() throws IOException;

	/**
	 * Return a URI handle for this resource.
	 * @throws IOException if the resource cannot be resolved as URI,
	 * i.e. if the resource is not available as a descriptor
	 * @since 2.5
	 *
	 * <p><b>中文说明：</b>返回此资源的 URI 句柄。
	 * @return 资源对应的 URI
	 * @throws IOException 如果资源无法解析为 URI
	 */
	URI getURI() throws IOException;

	/**
	 * Return a File handle for this resource.
	 * <p>Note: This only works for files in the default file system.
	 * @throws UnsupportedOperationException if the resource is a file but cannot be
	 * exposed as a {@code java.io.File}; try {@link #getFilePath()} instead
	 * @throws java.io.FileNotFoundException if the resource cannot be resolved as a file
	 * @throws IOException in case of general resolution/reading failures
	 * @see #getInputStream()
	 *
	 * <p><b>中文说明：</b>返回此资源对应的 {@link java.io.File} 句柄。
	 * 注意：仅适用于默认文件系统中的资源。
	 * @return 资源对应的 File 对象
	 * @throws UnsupportedOperationException 如果资源是文件但无法暴露为 File；请尝试 {@link #getFilePath()}
	 * @throws java.io.FileNotFoundException 如果资源无法解析为文件
	 * @throws IOException 解析或读取过程中的一般性失败
	 */
	File getFile() throws IOException;

	/**
	 * Return an NIO Path handle for this resource.
	 * <p>Note: This works for files in non-default file systems as well.
	 * @throws java.io.FileNotFoundException if the resource cannot be resolved as a file
	 * @throws IOException in case of general resolution/reading failures
	 * @since 7.0
	 *
	 * <p><b>中文说明：</b>返回此资源对应的 NIO {@link java.nio.file.Path} 句柄。
	 * 与 {@link #getFile()} 不同，此方法也支持非默认文件系统中的文件。
	 * @return 资源对应的 Path 对象
	 * @throws java.io.FileNotFoundException 如果资源无法解析为文件路径
	 * @throws IOException 解析或读取过程中的一般性失败
	 */
	default Path getFilePath() throws IOException {
		return getFile().toPath();
	}

	/**
	 * Return a {@link ReadableByteChannel}.
	 * <p>It is expected that each call creates a <i>fresh</i> channel.
	 * <p>The default implementation returns {@link Channels#newChannel(InputStream)}
	 * with the result of {@link #getInputStream()}.
	 * @return the byte channel for the underlying resource (must not be {@code null})
	 * @throws java.io.FileNotFoundException if the underlying resource doesn't exist
	 * @throws IOException if the content channel could not be opened
	 * @since 5.0
	 * @see #getInputStream()
	 *
	 * <p><b>中文说明：</b>返回此资源的 {@link ReadableByteChannel} 通道。
	 * 每次调用都会创建一个新的通道。默认实现基于 {@link #getInputStream()} 通过
	 * {@link Channels#newChannel(InputStream)} 创建。
	 * @return 资源对应的字节通道，不为 {@code null}
	 * @throws java.io.FileNotFoundException 如果底层资源不存在
	 * @throws IOException 如果无法打开内容通道
	 */
	default ReadableByteChannel readableChannel() throws IOException {
		return Channels.newChannel(getInputStream());
	}

	/**
	 * Process the contents of this resource through the given consumer callback.
	 * <p>The given consumer will be invoked a single time by default - but may
	 * also be invoked multiple times in case of a multi-content resource handle,
	 * for example returned from a
	 * {@link ResourceLoader#getResource getResource("classpath*:...")} call.
	 * While {@link #getInputStream()} returns a merged sequence of content
	 * in such a case, this method performs one callback per file content.
	 * @param consumer a consumer for each InputStream
	 * @throws IOException in case of general resolution/reading failures
	 * @since 7.1
	 * @see #getInputStream()
	 * @see ResourceLoader#CLASSPATH_ALL_URL_PREFIX
	 *
	 * <p><b>中文说明：</b>通过回调消费者处理此资源的内容。
	 * 对于多内容资源句柄（如 {@code "classpath*:..."} 返回的资源），消费者会被多次调用，
	 * 每次针对一个匹配的资源文件内容；而 {@link #getInputStream()} 返回的是合并后的流。
	 * @param consumer 接收每个 InputStream 的消费者回调
	 * @throws IOException 解析或读取过程中的一般性失败
	 */
	default void consumeContent(IOConsumer<InputStream> consumer) throws IOException {
		try (InputStream inputStream = getInputStream()) {
			consumer.accept(inputStream);
		}
	}

	/**
	 * Return the contents of this resource as a byte array.
	 * @return the contents of this resource as byte array
	 * @throws java.io.FileNotFoundException if the resource cannot be resolved as
	 * absolute file path, i.e. if the resource is not available in a file system
	 * @throws IOException in case of general resolution/reading failures
	 * @since 6.0.5
	 *
	 * <p><b>中文说明：</b>以字节数组形式返回此资源的全部内容。
	 * @return 资源内容的字节数组
	 * @throws java.io.FileNotFoundException 如果资源无法解析为绝对文件路径
	 * @throws IOException 解析或读取过程中的一般性失败
	 */
	default byte[] getContentAsByteArray() throws IOException {
		return FileCopyUtils.copyToByteArray(getInputStream());
	}

	/**
	 * Return the contents of this resource as a string, using the specified charset.
	 * @param charset the charset to use for decoding
	 * @return the contents of this resource as a {@code String}
	 * @throws java.io.FileNotFoundException if the resource cannot be resolved as
	 * absolute file path, i.e. if the resource is not available in a file system
	 * @throws IOException in case of general resolution/reading failures
	 * @since 6.0.5
	 *
	 * <p><b>中文说明：</b>使用指定的字符集，以字符串形式返回此资源的全部内容。
	 * @param charset 解码使用的字符集
	 * @return 资源内容的字符串
	 * @throws java.io.FileNotFoundException 如果资源无法解析为绝对文件路径
	 * @throws IOException 解析或读取过程中的一般性失败
	 */
	default String getContentAsString(Charset charset) throws IOException {
		return FileCopyUtils.copyToString(new InputStreamReader(getInputStream(), charset));
	}

	/**
	 * Determine the content length for this resource.
	 * @return the content length (or -1 if undetermined)
	 * @throws IOException if the resource cannot be resolved
	 * (in the file system or as some other known physical resource type)
	 *
	 * <p><b>中文说明：</b>获取此资源的内容长度（字节数）。
	 * @return 内容长度，如果无法确定则返回 -1
	 * @throws IOException 如果资源无法解析
	 */
	long contentLength() throws IOException;

	/**
	 * Determine the last-modified timestamp for this resource.
	 * @return the last-modified timestamp (or 0 if not known)
	 * @throws IOException if the resource cannot be resolved
	 * (in the file system or as some other known physical resource type)
	 *
	 * <p><b>中文说明：</b>获取此资源的最后修改时间戳。
	 * @return 最后修改时间戳（毫秒），如果未知则返回 0
	 * @throws IOException 如果资源无法解析
	 */
	long lastModified() throws IOException;

	/**
	 * Create a resource relative to this resource.
	 * @param relativePath the relative path (relative to this resource)
	 * @return the resource handle for the relative resource
	 * @throws IOException if the relative resource cannot be determined
	 *
	 * <p><b>中文说明：</b>基于当前资源创建一个相对路径的资源。
	 * @param relativePath 相对于当前资源的相对路径
	 * @return 相对路径对应的资源句柄
	 * @throws IOException 如果无法确定相对资源
	 */
	Resource createRelative(String relativePath) throws IOException;

	/**
	 * Determine the filename for this resource &mdash; typically the last
	 * part of the path &mdash; for example, {@code "myfile.txt"}.
	 * <p>Returns {@code null} if this type of resource does not
	 * have a filename.
	 * <p>Implementations are encouraged to return the filename unencoded.
	 *
	 * <p><b>中文说明：</b>获取此资源的文件名，通常是路径的最后一部分，例如 {@code "myfile.txt"}。
	 * 如果此类型的资源没有文件名则返回 {@code null}。
	 * @return 资源文件名，可能为 {@code null}
	 */
	@Nullable String getFilename();

	/**
	 * Return a description for this resource,
	 * to be used for error output when working with the resource.
	 * <p>Implementations are also encouraged to return this value
	 * from their {@code toString} method.
	 * @see Object#toString()
	 *
	 * <p><b>中文说明：</b>返回此资源的描述信息，通常用于错误输出和日志中。
	 * 实现类建议在 {@code toString()} 方法中也返回此描述值。
	 * @return 资源的描述字符串
	 */
	String getDescription();

}
