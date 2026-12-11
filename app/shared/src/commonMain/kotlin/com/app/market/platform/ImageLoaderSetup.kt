package com.app.market.platform

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import io.ktor.client.HttpClient

internal expect fun imageDiskCache(context: PlatformContext): DiskCache?

/**
 * Registers Coil's singleton loader with the Koin-managed data-layer HTTP client.
 */
fun setupImageLoader(httpClient: HttpClient) {
    SingletonImageLoader.setSafe { context ->
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory(httpClient = { httpClient })) }
            // Coil 默认拿可用堆的 25% 当内存图片缓存；桌面端堆被压到 512m 之后
            // 这个默认值会吃掉一大半，直接钉死 48MB，超出的靠磁盘缓存接。
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizeBytes(48L * 1024 * 1024)
                    .build()
            }
            .apply { imageDiskCache(context)?.let(::diskCache) }
            .build()
    }
}
