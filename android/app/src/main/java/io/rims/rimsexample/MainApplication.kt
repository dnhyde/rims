package io.rims.rimsexample

import android.app.Application
import io.rims.rimsexample.di.AppDependency
import kotlin.getValue

class MainApplication : Application() {
    val appDependency by lazy { AppDependency(this) }
}