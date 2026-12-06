import Foundation
import Observation

/// App-wide dependencies, built once at app start and provided at the root view. Holds repositories and app-scoped stores only.
///
/// `@Observable` lets `.environment(_:)` provide it, and makes `@Environment(AppDependency.self)` fail with a clear
/// message when nobody provided it. Its members are `let`s, so nothing in it is tracked.
// --8<-- [start:app-dependency]
@Observable
final class AppDependency {

    // Android also holds a process-long `appScope` here. Swift needs none: a `Task { }` already outlives the view that starts it.

    /// Typical app-wide wiring of a DB that needs a file location and is done once at app start
    let mockDatabaseDao = MockTodoDao()
}
// --8<-- [end:app-dependency]
