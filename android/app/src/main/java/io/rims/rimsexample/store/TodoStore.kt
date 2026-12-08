package io.rims.rimsexample.store

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import io.rims.rimsexample.di.MockTodoDao
import io.rims.rimsexample.di.TodoItem
import kotlin.coroutines.cancellation.CancellationException

/**
 * Helper interface to track status of loaded data
 */
// --8<-- [start:loadable]
sealed interface Loadable<out T> {
    data object NotLoaded : Loadable<Nothing>
    data object Loading : Loadable<Nothing>
    data class Loaded<T>(val value: T) : Loadable<T>
    data class Failed(val error: TodoError) : Loadable<Nothing>
}

/**
 * What went wrong, as cases a view can tell apart. A real app adds one per failure it reports differently, such as offline.
 */
sealed interface TodoError {
    data object ListNotLoaded : TodoError
    /** A data-layer error with no case of its own, described for logging */
    data class Unknown(val description: String) : TodoError
}
// --8<-- [end:loadable]

/**
 * Store dependencies [MockTodoDao] are injected through constructor so test can fake them.
 */
// --8<-- [start:store-state]
class TodoStore(private val todoItemDao: MockTodoDao) {

    // --8<-- [start:state-properties]
    // STATE
    var todoList by mutableStateOf<Loadable<List<TodoItem>>>(Loadable.NotLoaded); private set
    // --8<-- [end:store-state]

    var addingTodoIds by mutableStateOf<Set<String>>(emptySet()); private set
    // --8<-- [end:state-properties]

    // --8<-- [start:derived-values]
    // --8<-- [start:store-derived]
    // DERIVED VALUES
    fun getTodo(id: String): Loadable<TodoItem?>
    // --8<-- [end:store-derived]
    {
        return when (val todos = todoList) {
            is Loadable.Loaded -> Loadable.Loaded(todos.value.find { it.id == id })
            else -> Loadable.Failed(TodoError.ListNotLoaded)
        }
    }

    fun isAddingTodo(id: String): Boolean = id in addingTodoIds
    // --8<-- [end:derived-values]

    // --8<-- [start:store-actions-signature]
    // --8<-- [start:observe]
    // ACTIONS
    suspend fun observe() {
        // --8<-- [end:store-actions-signature]
        if (todoList !is Loadable.Loaded) {
            todoList = Loadable.Loading
        }
        try {
            // --8<-- [start:store-actions-implementation]
            todoItemDao.observeAllTodos().collect { items ->
                todoList = Loadable.Loaded(items)
                // --8<-- [end:store-actions-implementation]
            }

        } catch (e: CancellationException) {
            // Cancelled because the host left (e.g. rotation): rethrow so todoList keeps its last value
            throw e
        } catch (e: Exception) {
            // A real app maps each data-layer error to its own TodoError case, such as offline
            todoList = Loadable.Failed(TodoError.Unknown(e.toString()))
        }
    }
    // --8<-- [end:observe]

    // --8<-- [start:add-todo]
    suspend fun addTodo(todoItem: TodoItem) {
        addingTodoIds = addingTodoIds + todoItem.id
        try {
            todoItemDao.createTodo(todoItem)
        } catch (e: CancellationException) {
            // Cancelled: rethrow, it is not a failure to report
            throw e
        } catch (e: Exception) {
            // An exception that escaped the button's coroutine would crash the app, so the store reports the failure through todoList, like observe() does
            todoList = Loadable.Failed(TodoError.Unknown(e.toString()))
        } finally {
            // Runs on success, failure and cancellation, so the loader never gets stuck
            addingTodoIds = addingTodoIds - todoItem.id
        }
    }
    // --8<-- [end:add-todo]
}

/**
 * Static way to pass down this store through Android Composition Locals.
 */
// --8<-- [start:store-composition]
val LocalTodoStore = staticCompositionLocalOf<TodoStore> {
    error("TodoStore not mounted: did you forget to create an instance in the view hierarchy or the root app dependencies?")
}
// --8<-- [end:store-composition]

