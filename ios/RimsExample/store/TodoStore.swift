import Observation

/// Helper enum to track status of loaded data
// --8<-- [start:loadable]
enum Loadable<Value> {
    case notLoaded
    case loading
    case loaded(Value)
    case failed(TodoError)

    var isLoaded: Bool {
        if case .loaded = self { true } else { false }
    }
}

/// Lets two `Loadable` values be compared with `==` (the tests do) when their `Value` can be compared.
/// The body is empty because the compiler writes `==`: every associated value, `TodoError` included, is `Equatable`.
extension Loadable: Equatable where Value: Equatable {}

/// What went wrong, as cases a view can tell apart. A real app adds one per failure it reports differently, such as offline.
enum TodoError: Equatable {
    case listNotLoaded
    /// A data-layer error with no case of its own, described for logging
    case unknown(description: String)
}
// --8<-- [end:loadable]

/// Store dependencies (``MockTodoDao``) are injected through the initializer so tests can fake them.
// --8<-- [start:store-state]
@MainActor
@Observable
final class TodoStore {

    private let todoItemDao: MockTodoDao

    init(todoItemDao: MockTodoDao) {
        self.todoItemDao = todoItemDao
    }

    // --8<-- [start:state-properties]
    // STATE
    private(set) var todoList: Loadable<[TodoItem]> = .notLoaded
    // --8<-- [end:store-state]

    private(set) var addingTodoIds: Set<String> = []
    // --8<-- [end:state-properties]

    // --8<-- [start:derived-values]
    // --8<-- [start:store-derived]
    // DERIVED VALUES
    func getTodo(id: String) -> Loadable<TodoItem?>
    // --8<-- [end:store-derived]
    {
        switch todoList {
        case .loaded(let todos): .loaded(todos.first(where: { $0.id == id }))
        default: .failed(.listNotLoaded)
        }
    }

    func isAddingTodo(id: String) -> Bool { addingTodoIds.contains(id) }
    // --8<-- [end:derived-values]

    // --8<-- [start:store-actions-signature]
    // --8<-- [start:observe]
    // ACTIONS
    func observe() async {
        // --8<-- [end:store-actions-signature]
        if !todoList.isLoaded {
            todoList = .loading
        }
        do {
            // --8<-- [start:store-actions-implementation]
            for await items in try await todoItemDao.observeAllTodos() {
                todoList = .loaded(items)
                // --8<-- [end:store-actions-implementation]
            }

        } catch is CancellationError {
            // Cancelled because the host left: return without reporting a failure, so todoList keeps its last value
        } catch {
            // A real app maps each data-layer error to its own TodoError case, such as offline
            todoList = .failed(.unknown(description: String(describing: error)))
        }
    }
    // --8<-- [end:observe]

    // --8<-- [start:add-todo]
    func addTodo(_ todoItem: TodoItem) async {
        addingTodoIds.insert(todoItem.id)
        // Runs on success, failure and cancellation, so the loader never gets stuck
        defer { addingTodoIds.remove(todoItem.id) }
        do {
            try await todoItemDao.createTodo(todoItem)
        } catch is CancellationError {
            // Cancelled: not a failure to report
        } catch {
            // A Task drops what it throws, so the store reports the failure through todoList, like observe() does
            todoList = .failed(.unknown(description: String(describing: error)))
        }
    }
    // --8<-- [end:add-todo]
}
