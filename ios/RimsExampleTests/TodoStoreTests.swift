import Testing
@testable import RimsExample

// --8<-- [start:test-setup]
/// Each test builds the store on a fresh fake data source, and plays the host: it runs the store's work
/// in its own task and cancels it, the way `.task` does when its view goes away.
@MainActor
struct TodoStoreTests {

    // Swift Testing creates a new TodoStoreTests for every test, so every test gets its own store and data source
    private let todoStore = TodoStore(todoItemDao: MockTodoDao())
    // --8<-- [end:test-setup]

    private let todo = MockTodoDao.mockTodos[0]

    // --8<-- [start:test-initial-state]
    @Test func startsNotLoaded() {
        #expect(todoStore.todoList == .notLoaded)
    }
    // --8<-- [end:test-initial-state]

    // --8<-- [start:test-observe]
    @Test func observeIsLoadingUntilTheDaoEmits() async throws {
        let host = Task { await todoStore.observe() }   // the test is the host
        defer { host.cancel() }
        try await waitUntil { todoStore.todoList == .loading }
        #expect(todoStore.todoList == .loading)

        try await waitUntil { todoStore.todoList == .loaded(MockTodoDao.mockTodos) }
        #expect(todoStore.todoList == .loaded(MockTodoDao.mockTodos))
    }
    // --8<-- [end:test-observe]

    // --8<-- [start:test-add-todo]
    @Test func addTodoFlagsTheIdWhileSaving() async throws {
        let save = Task { await todoStore.addTodo(todo) }   // what the clone button does
        try await waitUntil { todoStore.isAddingTodo(id: todo.id) }
        #expect(todoStore.isAddingTodo(id: todo.id))

        await save.value
        #expect(!todoStore.isAddingTodo(id: todo.id))
    }
    // --8<-- [end:test-add-todo]

    // --8<-- [start:test-follows]
    @Test func observeFollowsNewTodos() async throws {
        let host = Task { await todoStore.observe() }
        defer { host.cancel() }
        try await waitUntil { todoStore.todoList.isLoaded }

        await todoStore.addTodo(todo)
        try await waitUntil { todoStore.todoList == .loaded(MockTodoDao.mockTodos + [todo]) }

        #expect(todoStore.todoList == .loaded(MockTodoDao.mockTodos + [todo]))
    }
    // --8<-- [end:test-follows]

    // --8<-- [start:test-restart]
    @Test func observeRestartedKeepsTheTodos() async throws {
        let firstHost = Task { await todoStore.observe() }
        try await waitUntil { todoStore.todoList.isLoaded }

        // what a covered screen does: SwiftUI cancels the host's .task and runs it again when the screen returns
        firstHost.cancel()
        await firstHost.value
        #expect(todoStore.todoList == .loaded(MockTodoDao.mockTodos))

        let secondHost = Task { await todoStore.observe() }
        defer { secondHost.cancel() }
        await Task.yield()
        #expect(todoStore.todoList == .loaded(MockTodoDao.mockTodos))   // no loader on restart
    }
    // --8<-- [end:test-restart]

    // --8<-- [start:test-add-todo-cancelled]
    @Test func addTodoCancelledClearsTheFlag() async throws {
        let save = Task { await todoStore.addTodo(todo) }
        try await waitUntil { todoStore.isAddingTodo(id: todo.id) }

        // the defer in addTodo runs on cancellation too
        save.cancel()
        await save.value
        #expect(!todoStore.isAddingTodo(id: todo.id))
    }
    // --8<-- [end:test-add-todo-cancelled]

    // --8<-- [start:test-failed]
    @Test func observeFailedReportsTheError() async {
        let failure = DiskFull()
        let failingStore = TodoStore(todoItemDao: MockTodoDao(failure: failure))

        await failingStore.observe()                      // returns once the DAO throws
        #expect(failingStore.todoList == .failed(.unknown(description: String(describing: failure))))
    }

    @Test func addTodoFailedReportsTheError() async {
        let failure = DiskFull()
        let failingStore = TodoStore(todoItemDao: MockTodoDao(failure: failure))

        await failingStore.addTodo(todo)
        #expect(failingStore.todoList == .failed(.unknown(description: String(describing: failure))))
        #expect(!failingStore.isAddingTodo(id: todo.id))
    }
    // --8<-- [end:test-failed]

    // --8<-- [start:test-derived]
    @Test func getTodoFailsUntilTheListLoads() {
        #expect(todoStore.getTodo(id: todo.id) == .failed(.listNotLoaded))
    }

    @Test func getTodoReadsTheLoadedList() async throws {
        let host = Task { await todoStore.observe() }
        defer { host.cancel() }
        try await waitUntil { todoStore.todoList.isLoaded }

        #expect(todoStore.getTodo(id: todo.id) == .loaded(todo))
        #expect(todoStore.getTodo(id: "missing") == .loaded(nil))
    }
    // --8<-- [end:test-derived]
}

/// The error a failing fake throws
struct DiskFull: Error {}

// --8<-- [start:wait-until]
/// Suspends until `condition` holds or `timeout` passes, checking every 10 ms: the twin of `runCurrent()` and
/// `advanceUntilIdle()`, for a language with no virtual time. Follow it with an `#expect` on the same condition:
/// when the state never arrives, the `#expect` fails and prints the actual value.
@MainActor
func waitUntil(timeout: Duration = .seconds(5), _ condition: () -> Bool) async throws {
    let deadline = ContinuousClock.now + timeout
    while !condition(), ContinuousClock.now < deadline {
        try await Task.sleep(for: .milliseconds(10))
    }
}
// --8<-- [end:wait-until]
