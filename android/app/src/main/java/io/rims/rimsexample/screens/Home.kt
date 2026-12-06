package io.rims.rimsexample.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.rims.rimsexample.di.MockTodoDao
import io.rims.rimsexample.di.TodoItem
import io.rims.rimsexample.store.Loadable
import io.rims.rimsexample.store.LocalTodoStore

// --8<-- [start:read]
@Composable
fun Home(
    modifier: Modifier,
    onNavigateTodoDetail: (String) -> Unit
) {

    // retrieve the store from Composition Local
    val todoStore = LocalTodoStore.current

    HomeContent(
        modifier = modifier,
        todos = todoStore.todoList,
        onNavigateTodoDetail = onNavigateTodoDetail,
    )
}
// --8<-- [end:read]


@Composable
fun HomeContent(
    modifier: Modifier,
    todos: Loadable<List<TodoItem>>,
    onNavigateTodoDetail: (String) -> Unit
) {
    Column(modifier = modifier) {
        Text("Home")

        when (todos) {
            Loadable.NotLoaded -> Unit
            Loadable.Loading -> Text("Loading…")
            is Loadable.Loaded -> todos.value.forEach { task ->
                Button(onClick = { onNavigateTodoDetail(task.id) }) {
                    Text(task.title)
                }
            }

            is Loadable.Failed -> Text("Couldn't load todos")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeContentPreview() {
    HomeContent(
        modifier = Modifier,
        todos = Loadable.Loaded(MockTodoDao.MOCK_TODO),
        onNavigateTodoDetail = {},
    )

}