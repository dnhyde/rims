package io.rims.rimsexample.store

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.retain.retain
import io.rims.rimsexample.di.LocalAppDependency

/**
 * The provider form of the inline mount in [io.rims.rimsexample.MainActivity]: same store, same lifetime, same scope.
 *
 * The example app mounts the store inline. This file shows the alternative described in the docs
 * ("Ways to mount stores"): wrap the subtree, `TodoStoreProvider { NavDisplay(...) }`.
 */
// --8<-- [start:provider]
@Composable
fun TodoStoreProvider(content: @Composable () -> Unit) {
    // use the provided app-wide dependencies
    val todoItemDao = LocalAppDependency.current.mockDatabaseDao

    // provide the todoStore nav-flow dependency
    val todoStore = retain { TodoStore(todoItemDao) }

    // trigger the store observation
    LaunchedEffect(todoStore) { todoStore.observe() }

    // pass the store to the sub-tree of components
    CompositionLocalProvider(LocalTodoStore provides todoStore, content = content)
}
// --8<-- [end:provider]
