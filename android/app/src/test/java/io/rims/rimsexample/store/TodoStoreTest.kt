package io.rims.rimsexample.store

import io.rims.rimsexample.di.MockTodoDao
import io.rims.rimsexample.di.MockTodoDao.Companion.MOCK_TODO
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// --8<-- [start:test-setup]
/**
 * Each test builds the store on a fresh fake data source, and plays the host: it runs the store's work
 * in its own coroutine and cancels it, the way LaunchedEffect does when its composable leaves.
 */
@OptIn(ExperimentalCoroutinesApi::class) // runCurrent() and advanceUntilIdle()
class TodoStoreTest {

    // JUnit creates a new TodoStoreTest for every test, so every test gets its own store and data source
    private val todoStore = TodoStore(MockTodoDao())
    // --8<-- [end:test-setup]

    private val todo = MOCK_TODO.first()

    // --8<-- [start:test-initial-state]
    @Test
    fun startsNotLoaded() {
        assertEquals(Loadable.NotLoaded, todoStore.todoList)
    }
    // --8<-- [end:test-initial-state]

    // --8<-- [start:test-observe]
    @Test
    fun observe_isLoadingUntilTheDaoEmits() = runTest {
        val host = launch { todoStore.observe() }      // the test is the host
        runCurrent()
        assertEquals(Loadable.Loading, todoStore.todoList)

        advanceUntilIdle()
        assertEquals(Loadable.Loaded(MOCK_TODO), todoStore.todoList)
        host.cancel()
    }
    // --8<-- [end:test-observe]

    // --8<-- [start:test-add-todo]
    @Test
    fun addTodo_flagsTheIdWhileSaving() = runTest {
        launch { todoStore.addTodo(todo) }             // what the clone button does
        runCurrent()
        assertTrue(todoStore.isAddingTodo(todo.id))

        advanceUntilIdle()
        assertFalse(todoStore.isAddingTodo(todo.id))
    }
    // --8<-- [end:test-add-todo]

    // --8<-- [start:test-follows]
    @Test
    fun observe_followsNewTodos() = runTest {
        val host = launch { todoStore.observe() }
        advanceUntilIdle()

        todoStore.addTodo(todo)
        advanceUntilIdle()

        assertEquals(Loadable.Loaded(MOCK_TODO + todo), todoStore.todoList)
        host.cancel()
    }
    // --8<-- [end:test-follows]

    // --8<-- [start:test-restart]
    @Test
    fun observe_restarted_keepsTheTodos() = runTest {
        val firstHost = launch { todoStore.observe() }
        advanceUntilIdle()

        // what a rotation does: the host's coroutine is cancelled and a new one calls observe() again
        firstHost.cancelAndJoin()
        assertEquals(Loadable.Loaded(MOCK_TODO), todoStore.todoList)

        val secondHost = launch { todoStore.observe() }
        runCurrent()
        assertEquals(Loadable.Loaded(MOCK_TODO), todoStore.todoList)    // no loader on restart
        secondHost.cancel()
    }
    // --8<-- [end:test-restart]

    // --8<-- [start:test-add-todo-cancelled]
    @Test
    fun addTodo_cancelled_clearsTheFlag() = runTest {
        val save = launch { todoStore.addTodo(todo) }
        runCurrent()

        // what leaving the screen does to a call launched from rememberCoroutineScope()
        save.cancelAndJoin()
        assertFalse(todoStore.isAddingTodo(todo.id))
    }
    // --8<-- [end:test-add-todo-cancelled]

    // --8<-- [start:test-failed]
    @Test
    fun observe_failed_reportsTheError() = runTest {
        val failure = IOException("disk full")
        val failingStore = TodoStore(MockTodoDao(failure))

        failingStore.observe()                         // returns once the DAO throws
        assertEquals(Loadable.Failed(TodoError.Unknown(failure.toString())), failingStore.todoList)
    }

    @Test
    fun addTodo_failed_reportsTheError() = runTest {
        val failure = IOException("disk full")
        val failingStore = TodoStore(MockTodoDao(failure))

        failingStore.addTodo(todo)
        assertEquals(Loadable.Failed(TodoError.Unknown(failure.toString())), failingStore.todoList)
        assertFalse(failingStore.isAddingTodo(todo.id))
    }
    // --8<-- [end:test-failed]

    // --8<-- [start:test-derived]
    @Test
    fun getTodo_failsUntilTheListLoads() {
        assertEquals(Loadable.Failed(TodoError.ListNotLoaded), todoStore.getTodo(todo.id))
    }

    @Test
    fun getTodo_readsTheLoadedList() = runTest {
        val host = launch { todoStore.observe() }
        advanceUntilIdle()

        assertEquals(Loadable.Loaded(todo), todoStore.getTodo(todo.id))
        assertEquals(Loadable.Loaded(null), todoStore.getTodo("missing"))
        host.cancel()
    }
    // --8<-- [end:test-derived]
}
