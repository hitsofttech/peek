package com.mustafashakir.peek

import android.app.Application
import com.mustafashakir.peek.app.AppContainer
import com.mustafashakir.peek.app.DefaultAppContainer

class PeekApplication : Application() {
    internal val library by lazy { com.mustafashakir.peek.data.instagram.VideoLibrary(applicationContext) }
    val container: AppContainer by lazy { DefaultAppContainer(applicationContext) }
}
