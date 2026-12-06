package io.rims.rimsexample.di

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * App wide dependencies, usually injected at Composition root, built once at app start. Holds repositories and app-scoped stores only.
 */
// --8<-- [start:app-dependency]
class AppDependency(applicationContext: Context) {
    /** Process-long scope. Never canceled. */
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Typical app-wide wiring of a DB, done once at app start: a real Room database is built from applicationContext */
    val mockDatabaseDao = MockTodoDao()
}

val LocalAppDependency = staticCompositionLocalOf<AppDependency> {
    error("AppDependency not mounted: did you forget to provide it as LocalContext?")
}
// --8<-- [end:app-dependency]

