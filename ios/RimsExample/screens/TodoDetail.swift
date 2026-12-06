import SwiftUI

// --8<-- [start:boundary]
struct TodoDetail: View {
    let identifier: String

    @Environment(TodoStore.self) private var todoStore

    var body: some View {
        TodoDetailContent(
            identifier: identifier,
            todo: todoStore.getTodo(id: identifier),
            isAddingTodo: todoStore.isAddingTodo(id: identifier),
            // Unlike Android's rememberCoroutineScope, a Task started from a button isn't cancelled
            // when the screen goes away, so the save still finishes if the user goes back
            onAddTodoItem: { todoItem in Task { await todoStore.addTodo(todoItem) } }
        )
    }
}
// --8<-- [end:boundary]


// --8<-- [start:leaf]
struct TodoDetailContent: View {
    let identifier: String
    let todo: Loadable<TodoItem?>
    let isAddingTodo: Bool
    let onAddTodoItem: (TodoItem) -> Void
    // --8<-- [end:leaf]

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            switch todo {
            case .notLoaded, .loading:
                Text("loading...")
            case .loaded(let item):
                if let item {
                    Text(item.title).font(.headline)
                    Text(item.description)
                    Text(item.isDone ? "Done" : "To do").foregroundStyle(.secondary)
                } else {
                    Text("Todo item \(identifier) not found")
                }
            case .failed:
                Text("Couldn't load todo item")
            }

            if case .loaded(let item) = todo {
                Button {
                    if let item { onAddTodoItem(item) }
                } label: {
                    if isAddingTodo {
                        HStack(spacing: 8) {
                            ProgressView().controlSize(.small)
                            Text("Cloning…")
                        }
                    } else {
                        Text("Clone todo")
                    }
                }
                .buttonStyle(.borderedProminent)
                .disabled(isAddingTodo)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        .padding()
        .navigationTitle("Todo")
    }
}

#Preview("Todo detail") {
    let todo = MockTodoDao.mockTodos[0]
    NavigationStack {
        TodoDetailContent(
            identifier: todo.id,
            todo: .loaded(todo),
            isAddingTodo: false,
            onAddTodoItem: { _ in }
        )
    }
}

// --8<-- [start:leaf-preview]
#Preview("Todo detail, cloning") {
    let todo = MockTodoDao.mockTodos[0]
    NavigationStack {
        TodoDetailContent(
            identifier: todo.id,
            todo: .loaded(todo),
            isAddingTodo: true,
            onAddTodoItem: { _ in }
        )
    }
}
// --8<-- [end:leaf-preview]
