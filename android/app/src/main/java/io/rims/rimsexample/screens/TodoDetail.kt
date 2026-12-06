package io.rims.rimsexample.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.rims.rimsexample.di.MockTodoDao
import io.rims.rimsexample.di.TodoItem
import io.rims.rimsexample.store.Loadable
import io.rims.rimsexample.store.LocalTodoStore
import kotlinx.coroutines.launch

// --8<-- [start:boundary]
@Composable
fun TodoDetail(modifier: Modifier, identifier: String) {

    val todoStore = LocalTodoStore.current
    val coroutineScope = rememberCoroutineScope()

    TodoDetailContent(
        modifier = modifier,
        identifier = identifier,
        todo = todoStore.getTodo(identifier),
        isAddingTodo = todoStore.isAddingTodo(identifier),
        onAddTodoItem = { coroutineScope.launch { todoStore.addTodo(it) } }
    )
}
// --8<-- [end:boundary]


// --8<-- [start:leaf]
@Composable
fun TodoDetailContent(
    modifier: Modifier,
    identifier: String,
    todo: Loadable<TodoItem?>,
    isAddingTodo: Boolean,
    onAddTodoItem: (TodoItem) -> Unit
) {
    // --8<-- [end:leaf]
    Column(modifier = modifier) {
        Text("Todo")
        when (todo) {
            Loadable.NotLoaded, Loadable.Loading -> Text("loading...")
            is Loadable.Loaded -> {
                val item = todo.value
                if (item != null) {
                    Text(item.title)
                    Text(item.description)
                    Text(if (item.isDone) "Done" else "To do")
                } else {
                    Text("Todo item $identifier not found")
                }
            }

            is Loadable.Failed -> Text("Couldn't load todo item")
        }

        if (todo is Loadable.Loaded) {
            Button(
                onClick = { todo.value?.let { onAddTodoItem(it) } },
                enabled = !isAddingTodo,
            ) {
                if (isAddingTodo) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = LocalContentColor.current,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Cloning…")
                } else {
                    Text("Clone todo")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TodoDetailContentPreview() {
    val todo = MockTodoDao.MOCK_TODO.first()
    TodoDetailContent(
        modifier = Modifier,
        identifier = todo.id,
        todo = Loadable.Loaded(todo),
        isAddingTodo = false,
        onAddTodoItem = {},
    )
}

// --8<-- [start:leaf-preview]
@Preview(showBackground = true)
@Composable
private fun TodoDetailContentCloningPreview() {
    val todo = MockTodoDao.MOCK_TODO.first()
    TodoDetailContent(
        modifier = Modifier,
        identifier = todo.id,
        todo = Loadable.Loaded(todo),
        isAddingTodo = true,
        onAddTodoItem = {},
    )
}
// --8<-- [end:leaf-preview]
