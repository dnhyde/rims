import SwiftUI

/// The provider form of the inline mount in ``TodoNavigation``: same store, same lifetime, same scope.
///
/// The example app mounts the store inline. This file shows the alternative described in the docs
/// ("Ways to mount stores"): wrap the subtree, `TodoStoreProvider { NavigationStack { ... } }`.
// --8<-- [start:provider]
struct TodoStoreProvider<Content: View>: View {

    // use the provided app-wide dependencies
    @Environment(AppDependency.self) private var appDependency

    @ViewBuilder let content: () -> Content

    var body: some View {
        TodoStoreMount(todoItemDao: appDependency.mockDatabaseDao, content: content)
    }
}

/// Owns the store. A second view because `@State` can start from an init argument, not from `@Environment`.
private struct TodoStoreMount<Content: View>: View {

    // provide the todoStore nav-flow dependency
    @State private var todoStore: TodoStore

    let content: () -> Content

    init(todoItemDao: MockTodoDao, @ViewBuilder content: @escaping () -> Content) {
        // Like `retain`, SwiftUI keeps the first store for as long as this view stays in the hierarchy.
        _todoStore = State(initialValue: TodoStore(todoItemDao: todoItemDao))
        self.content = content
    }

    var body: some View {
        content()
            // trigger the store observation
            .task { await todoStore.observe() }
            // pass the store to the sub-tree of views
            .environment(todoStore)
    }
}
// --8<-- [end:provider]
