import SwiftUI

// --8<-- [start:mount]
struct MainView: View {

    // use the provided app-wide dependencies
    @Environment(AppDependency.self) private var appDependency

    var body: some View {
        TodoNavigation(todoItemDao: appDependency.mockDatabaseDao)
    }
}

/// Hosts the todo navigation flow and mounts the store that every screen in the flow reads.
struct TodoNavigation: View {

    // provide the todoStore nav-flow dependency
    @State private var todoStore: TodoStore

    init(todoItemDao: MockTodoDao) {
        // Like `retain`, SwiftUI keeps the first store for as long as this view stays in the hierarchy.
        // A later init builds a store that is thrown away, which is cheap: a store's init starts no work.
        _todoStore = State(initialValue: TodoStore(todoItemDao: todoItemDao))
    }

    var body: some View {
        navigationStack
            // trigger the store observation
            .task { await todoStore.observe() }
            // pass the store to the sub-tree of views
            .environment(todoStore)
    }
    // --8<-- [end:mount]

    @State private var path = NavigationPath()

    private var navigationStack: some View {
        NavigationStack(path: $path) {
            Home(onNavigateTodoDetail: { path.append(RouteTodoDetail(id: $0)) })
                .navigationDestination(for: RouteTodoDetail.self) { key in
                    TodoDetail(identifier: key.id)
                }
        }
    }
}

#Preview {
    MainView()
        .environment(AppDependency())
}
