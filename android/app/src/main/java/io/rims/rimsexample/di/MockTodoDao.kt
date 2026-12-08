package io.rims.rimsexample.di

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In a real application the TodoItem will likely be a map from a TodoItem entity to a TodoItem domain class.
 */
data class TodoItem(
    val id: String,
    val title: String,
    val description: String,
    val isDone: Boolean
)

/**
 * Typical functions you may find in a data access object interface.
 *
 * Each instance keeps its own list, like a fresh database, so the app, previews and every test start from [MOCK_TODO].
 *
 * @param failure thrown by every call after its latency, so a test can simulate a database that fails
 */
class MockTodoDao(private val failure: Exception? = null) {

    private val todoList = MutableStateFlow(MOCK_TODO)

    /**
     * Simulates Room emission every time an item changes
     */
    suspend fun observeAllTodos(): Flow<List<TodoItem>> {
        // simulate huge db latency
        delay(1000L)
        failure?.let { throw it }
        return todoList
    }

    suspend fun createTodo(todoItem: TodoItem) {
        delay(1000L)
        failure?.let { throw it }
        todoList.value += todoItem
    }

    suspend fun deleteTodo(todoItem: TodoItem) {
        delay(1000L)
        failure?.let { throw it }
        todoList.value -= todoItem
    }

    companion object {
        val MOCK_TODO = listOf(
            TodoItem(
                "todo_1", "Water the plants", "Balcony and living room.", isDone = false
            ),
            TodoItem(
                "todo_2", "Buy groceries", "Milk, eggs, bread, coffee.", isDone = false
            ),
            TodoItem(
                "todo_3", "Book dentist", "Check-up, any weekday morning.", isDone = true
            ),
            TodoItem(
                "todo_4", "Pay electricity bill", "Due on the 15th.", isDone = false
            ),
            TodoItem(
                "todo_5", "Call grandma", "Sunday afternoon.", isDone = true
            ),
        )
    }
}

