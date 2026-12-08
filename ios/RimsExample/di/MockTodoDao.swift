import Foundation

/// In a real application the TodoItem will likely be a map from a TodoItem entity to a TodoItem domain struct.
struct TodoItem: Equatable, Sendable {
    let id: String
    let title: String
    let description: String
    let isDone: Bool
}

/// Typical functions you may find in a data access object.
///
/// An `actor`, like a real database, so any caller can use it: the main-actor store, tests and previews.
actor MockTodoDao {

    private var todoList: [TodoItem] = MockTodoDao.mockTodos

    /// Thrown by every call after its latency, so a test can simulate a database that fails
    private let failure: (any Error)?

    /// One continuation per running `observeAllTodos()` stream
    private var observers: [AsyncStream<[TodoItem]>.Continuation] = []

    init(failure: (any Error)? = nil) {
        self.failure = failure
    }

    /// Simulates a database observation, like a Room `Flow` on Android: the stream yields the full list
    /// right away and again every time the data changes. It never finishes on its own.
    func observeAllTodos() async throws -> AsyncStream<[TodoItem]> {
        // simulate huge db latency
        try await Task.sleep(for: .seconds(1))
        if let failure { throw failure }
        let (stream, observer) = AsyncStream.makeStream(of: [TodoItem].self, bufferingPolicy: .bufferingNewest(1))
        observer.yield(todoList)
        observers.append(observer)
        return stream
    }

    func createTodo(_ todoItem: TodoItem) async throws {
        try await Task.sleep(for: .seconds(1))
        if let failure { throw failure }
        todoList.append(todoItem)
        notifyObservers()
    }

    func deleteTodo(_ todoItem: TodoItem) async throws {
        try await Task.sleep(for: .seconds(1))
        if let failure { throw failure }
        if let index = todoList.firstIndex(of: todoItem) {
            todoList.remove(at: index)
        }
        notifyObservers()
    }

    /// Yields the new list to every observer and drops the observers whose stream ended (their task was cancelled).
    private func notifyObservers() {
        let todos = todoList
        observers.removeAll { observer in
            if case .terminated = observer.yield(todos) { true } else { false }
        }
    }

    static let mockTodos = [
        TodoItem(
            id: "todo_1", title: "Water the plants", description: "Balcony and living room.", isDone: false
        ),
        TodoItem(
            id: "todo_2", title: "Buy groceries", description: "Milk, eggs, bread, coffee.", isDone: false
        ),
        TodoItem(
            id: "todo_3", title: "Book dentist", description: "Check-up, any weekday morning.", isDone: true
        ),
        TodoItem(
            id: "todo_4", title: "Pay electricity bill", description: "Due on the 15th.", isDone: false
        ),
        TodoItem(
            id: "todo_5", title: "Call grandma", description: "Sunday afternoon.", isDone: true
        ),
    ]
}
