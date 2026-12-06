/// Routes pushed on the todo `NavigationStack`.
///
/// Home is the stack's root view, so it has no route: unlike a Navigation 3 back stack, a SwiftUI navigation path
/// holds only the screens pushed on top of the root. `Codable` mirrors `@Serializable` on Android: it lets the path
/// be saved and restored.
///
/// Android also needs a `RetainedValuesStoreNavEntryDecorator`, so that `retain` inside an entry lives as long as
/// that entry. SwiftUI needs no counterpart: a pushed view keeps its `@State` until it is popped.
struct RouteTodoDetail: Hashable, Codable {
    let id: String
}
