package io.rims.rimsexample.store

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import io.rims.rimsexample.di.AppDependency
import io.rims.rimsexample.di.LocalAppDependency
import io.rims.rimsexample.di.MockTodoDao.Companion.MOCK_TODO
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test

/**
 * Covers the wiring that [TodoStoreTest] can't: the real [TodoStoreProvider] is the host, and the test only
 * reads the store from the tree. Together the tests fail when any of the three steps of the mount is missing.
 */
class TodoStoreProviderTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val appDependency = AppDependency(InstrumentationRegistry.getInstrumentation().targetContext)

    // The store the content read the last time it was drawn
    private var todoStore: TodoStore? = null

    // --8<-- [start:test-provider]
    @Test
    fun provider_runsTheStoreItProvides() {
        mountProvider()

        compose.waitUntil(timeoutMillis = 5_000) { todoStore?.todoList == Loadable.Loaded(MOCK_TODO) }
    }

    @Test
    fun provider_keepsTheStore() {
        mountProvider()
        val firstStore = todoStore
        assertNotNull(firstStore)

        // what a rotation does: `retain` keeps the store, `remember` would lose it
        compose.activityRule.scenario.recreate()
        todoStore = null
        mountProvider()

        assertSame(firstStore, todoStore)
    }
    // --8<-- [end:test-provider]

    // --8<-- [start:test-provider-mount]
    /** Sets the content on the Activity, because the rule's own `setContent` works only once per test. */
    private fun mountProvider() {
        compose.runOnUiThread {
            compose.activity.setContent {
                CompositionLocalProvider(LocalAppDependency provides appDependency) {
                    TodoStoreProvider { StoreReader() }
                }
            }
        }
        compose.waitForIdle()
    }

    /** Reads the store as a boundary does, and hands it to the test. */
    @Composable
    private fun StoreReader() {
        val store = LocalTodoStore.current
        SideEffect { todoStore = store }
    }
    // --8<-- [end:test-provider-mount]
}
