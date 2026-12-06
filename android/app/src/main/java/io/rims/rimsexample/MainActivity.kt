package io.rims.rimsexample

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import io.rims.rimsexample.di.LocalAppDependency
import io.rims.rimsexample.nav.RouteHome
import io.rims.rimsexample.nav.RouteTodoDetail
import io.rims.rimsexample.nav.rememberRetainedValuesStoreNavEntryDecorator
import io.rims.rimsexample.screens.Home
import io.rims.rimsexample.screens.TodoDetail
import io.rims.rimsexample.store.LocalTodoStore
import io.rims.rimsexample.store.TodoStore
import io.rims.rimsexample.ui.theme.RimsExampleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize app-wide dependencies
        val appDependency = (application as MainApplication).appDependency

        setContent {

            // Provide app-wide dependencies
            CompositionLocalProvider(LocalAppDependency provides appDependency) {

                RimsExampleTheme {
                    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                        Column(modifier = Modifier.padding(innerPadding)) {

                            val backStack = rememberNavBackStack(RouteHome)

                            // --8<-- [start:mount]
                            // use the provided app-wide dependencies
                            val todoItemDao = LocalAppDependency.current.mockDatabaseDao

                            // provide the todoStore nav-flow dependency
                            val todoStore = retain { TodoStore(todoItemDao) }

                            // trigger the store observation
                            LaunchedEffect(todoStore) { todoStore.observe() }

                            //Pass the store to sub-tree of components
                            CompositionLocalProvider(LocalTodoStore provides todoStore) {
                                NavDisplay(
                                    // --8<-- [end:mount]
                                    backStack = backStack,
                                    onBack = { backStack.removeLastOrNull() },
                                    entryDecorators = listOf(
                                        rememberSaveableStateHolderNavEntryDecorator(),
                                        rememberRetainedValuesStoreNavEntryDecorator(),
                                    ),
                                    entryProvider = entryProvider {
                                        entry<RouteHome> {
                                            Home(
                                                modifier = Modifier,
                                                onNavigateTodoDetail = {
                                                    backStack.add(RouteTodoDetail(it))
                                                }
                                            )
                                        }
                                        entry<RouteTodoDetail> { key ->
                                            TodoDetail(
                                                modifier = Modifier,
                                                identifier = key.id
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
