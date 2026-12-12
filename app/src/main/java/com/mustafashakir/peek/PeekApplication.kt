package com.mustafashakir.peek

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.mustafashakir.peek.app.AppContainer
import com.mustafashakir.peek.app.DefaultAppContainer
import okhttp3.OkHttpClient

class PeekApplication : Application(), SingletonImageLoader.Factory {
    internal val library by lazy { com.mustafashakir.peek.data.instagram.VideoLibrary(applicationContext) }
    val container: AppContainer by lazy { DefaultAppContainer(applicationContext) }

    override fun onCreate() {
        super.onCreate()
        com.mustafashakir.peek.data.discovery.DiscoveryFeed.initialize(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val httpClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val updated = if (request.header("User-Agent") == null) {
                    request.newBuilder()
                        .header("User-Agent", "Vista/1.3.0 (Android)")
                        .build()
                } else {
                    request
                }
                chain.proceed(updated)
            }
            .build()
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { httpClient }))
            }
            .build()
    }
}
