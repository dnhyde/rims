import SwiftUI

// --8<-- [start:read]
struct Home: View {
    let onNavigateTodoDetail: (String) -> Void

    // retrieve the store from the environment
    @Environment(TodoStore.self) private var todoStore

    var body: some View {
        HomeContent(
            todos: todoStore.todoList,
            onNavigateTodoDetail: onNavigateTodoDetail
        )
    }
}
// --8<-- [end:read]


struct HomeContent: View {
    let todos: Loadable<[TodoItem]>
    let onNavigateTodoDetail: (String) -> Void

    var body: some View {
        List {
            switch todos {
            case .notLoaded:
                EmptyView()
            case .loading:
                Text("Loading…")
            case .loaded(let items):
                // Clones keep the original's id, so rows are told apart by position
                ForEach(Array(items.enumerated()), id: \.offset) { _, task in
                    Button(task.title) { onNavigateTodoDetail(task.id) }
                }
            case .failed:
                Text("Couldn't load todos")
            }
        }
        .navigationTitle("Home")
    }
}

#Preview {
    NavigationStack {
        HomeContent(
            todos: .loaded(MockTodoDao.mockTodos),
            onNavigateTodoDetail: { _ in }
        )
    }
}
