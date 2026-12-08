---
icon: lucide/combine
---

# Composing stores

A ***composed store*** uses another store: its derived values read the other store's state, and its actions read that state and call the other store's methods.

!!! info

    A RIMS store ***never looks up another store***: its host passes the other store to its constructor.

    It differs from [Pinia composing stores](https://pinia.vuejs.org/cookbook/composing-stores.html), where a store calls `useUserStore()` itself, at the top of its setup function or inside a getter or an action, and can reach every store of the app.

    The difference is intended by design: a store receives its dependencies through its constructor ([rule 2](../concepts/rules.md)), and where stores are mounted decides which stores can reach which. A store can only use a store that outlives it.


## When to compose

Compose stores to share ***state that only a store holds***: the signed-in user, a selection, a filter the user set, a draft. The composed store reads the one copy that exists, so every reader sees the same value.

Don't compose stores for anything else:

- **Shared data.** Two stores that show the same todos each take the same repository or DAO, built once (see [Splitting rules](dependency_classes.md#splitting-rules)). The data source emits to both. Taking a store only to reach its data source ties the two lifetimes together for nothing.
- **Shared rules.** Mapping or rules that several stores apply belong in a repository or a plain function (see [DAO first, repository when it is needed](dependency_classes.md#dao-first-repository-when-it-is-needed)).
- **Values shown side by side.** A screen that shows the user's name above the todo list reads both stores at its boundary and passes each value to its leaf. Neither store needs the other.

Compose as soon as a store's own logic, one of its derived values or actions, needs the other store's state. Computing it at the boundary instead, such as `todo.ownerId == session.user?.id` in a composable or a `body`, puts logic in a view, where unit tests can't reach it ([rule 7](../concepts/rules.md)).


## A store uses stores that outlive it

A store can take a store mounted by its own host or by any host above it, never one mounted below. An app-scoped store can be used by every store, a flow store by the stores of its screens, and a screen store by the stores of its components.

- **The host only sees stores above it.** The host reads the store it passes from an enclosing mount: `LocalSessionStore.current` on Android, `@Environment(SessionStore.self)` on iOS. A store mounted below isn't provided where the host is (see [Store mount point](../concepts/store.md#store-mount-point)).
- **The store it holds must stay alive.** A composed store keeps its reference for as long as it lives. A store mounted below would be released by its host and its work cancelled, while the outer store still held it and read its last state.

Two stores mounted by the same host compose the same way: the host builds the used store first and passes it to the second, in two `retain` calls on Android and in one `init` on iOS.

### No cycles

Pinia lets two stores use each other, with one rule: neither may read the other's state directly in its setup function, or the two loop forever. RIMS stores can't use each other at all. A store receives the other one in its constructor, so the other one must exist first: `TodoStore(session, todoRepo)` needs a `SessionStore`, which was built before it, and rule 2 gives a store no other way to receive a dependency.

When two stores seem to need each other, the state they share belongs to one of them, usually the one that lives longer, or to a third store that both take.


## Pass a store to a store

[Dependency classes](dependency_classes.md#split-when-a-second-feature-arrives) grows the todo app with a signed-in session and shared todo lists. `SessionStore` is an app-scoped store: `AppDependency` builds it and runs its `observe()`, and the app root provides it on its own. Its state holds the signed-in user:

/// tab | Android Kotlin

```kotlin title="store/SessionStore.kt"
class SessionStore(private val authApi: AuthApi) {

    // STATE
    var user by mutableStateOf<User?>(null); private set     // null while signed out

    // ACTIONS
    suspend fun observe() {
        authApi.observeUser().collect { user = it }
    }
}
```
///

/// tab | iOS Swift

```swift title="store/SessionStore.swift"
@MainActor
@Observable
final class SessionStore {

    private let authApi: AuthApi

    init(authApi: AuthApi) {
        self.authApi = authApi
    }

    // STATE
    private(set) var user: User?                    // nil while signed out

    // ACTIONS
    func observe() async { /* follows authApi and replaces user */ }
}
```
///

In a shared list every todo has an owner, `TodoItem.ownerId`, and only the owner can edit it. That rule needs the session's user, so `TodoStore` takes `SessionStore` through its constructor, next to its repository. Its host reads the session where it already reads the repository:

/// tab | Android Kotlin

```kotlin title="store/TodoStore.kt"
class TodoStore(
    private val session: SessionStore,        // a store, from an enclosing mount
    private val todoRepo: TodoRepository,     // a data source, from the feature dependency
) {
    // STATE, DERIVED VALUES and ACTIONS
}
```

```kotlin title="MainActivity.kt"
val session = LocalSessionStore.current                  // mounted at the app root
val todoRepo = LocalTodoDependency.current.todoRepo

val todoStore = retain { TodoStore(session, todoRepo) }
LaunchedEffect(todoStore) { todoStore.observe() }

CompositionLocalProvider(LocalTodoStore provides todoStore) {
    NavDisplay(/* unchanged */)
}
```

`LocalSessionStore.current` returns the store itself, a reference that never changes, so reading it doesn't subscribe the host to the session's state.
///

/// tab | iOS Swift

```swift title="store/TodoStore.swift"
@MainActor
@Observable
final class TodoStore {

    private let session: SessionStore               // a store, from an enclosing mount
    private let todoRepo: TodoRepository            // a data source, from the feature dependency

    init(session: SessionStore, todoRepo: TodoRepository) {
        self.session = session
        self.todoRepo = todoRepo
    }

    // STATE, DERIVED VALUES and ACTIONS
}
```

```swift title="MainView.swift"
struct MainView: View {

    @Environment(SessionStore.self) private var session          // mounted at the app root
    @Environment(TodoDependency.self) private var todoDependency

    var body: some View {
        TodoNavigation(session: session, todoRepo: todoDependency.todoRepo)
    }
}

struct TodoNavigation: View {

    @State private var todoStore: TodoStore

    init(session: SessionStore, todoRepo: TodoRepository) {
        _todoStore = State(initialValue: TodoStore(session: session, todoRepo: todoRepo))
    }

    var body: some View { /* unchanged */ }
}
```

The session crosses the [two-view split](mount_points.md#why-ios-needs-two-views) like the repository: `MainView` reads it from the environment and `TodoNavigation` builds the store from its init arguments. `MainView` reads no property of the session, so Observation doesn't redraw it when the session's state changes.
///


## Shared derived values

A derived value reads the other store's state like its own. `canEdit(id)` combines the store's `getTodo(id)` with the session's `user`:

/// tab | Android Kotlin

```kotlin title="store/TodoStore.kt"
// DERIVED VALUES
fun canEdit(id: String): Boolean {
    val user = session.user ?: return false
    val todo = getTodo(id)
    return todo is Loadable.Loaded && todo.value?.ownerId == user.id
}
```
///

/// tab | iOS Swift

```swift title="store/TodoStore.swift"
// DERIVED VALUES
func canEdit(id: String) -> Bool {
    guard let user = session.user, case .loaded(let todo?) = getTodo(id: id) else { return false }
    return todo.ownerId == user.id
}
```
///

Nothing subscribes to the session. A composable that calls `canEdit(id)` reads `session.user`, and `todoList` through `getTodo(id)`. Compose records both reads and recomposes the composable when either changes. Observation does the same in a SwiftUI `body`: it records every property read on every `@Observable` object, whichever store the read goes through. Like any [derived value](../concepts/derived_values.md), `canEdit(id)` runs on every read and caches nothing.


## Shared actions

An action reads the other store's state when it runs. `addTodo` saves the new todo under the signed-in user:

/// tab | Android Kotlin

```kotlin title="store/TodoStore.kt"
// ACTIONS
suspend fun addTodo(todoItem: TodoItem) {
    val owner = session.user ?: return            // read when the action runs
    addingTodoIds = addingTodoIds + todoItem.id
    try {
        todoRepo.createTodo(todoItem, ownerId = owner.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        todoList = Loadable.Failed(TodoError.Unknown(e.toString()))
    } finally {
        addingTodoIds = addingTodoIds - todoItem.id
    }
}
```
///

/// tab | iOS Swift

```swift title="store/TodoStore.swift"
// ACTIONS
func addTodo(_ todoItem: TodoItem) async {
    guard let owner = session.user else { return }    // read when the action runs
    addingTodoIds.insert(todoItem.id)
    defer { addingTodoIds.remove(todoItem.id) }
    do {
        try await todoRepo.createTodo(todoItem, ownerId: owner.id)
    } catch is CancellationError {
        // cancelled: not a failure
    } catch {
        todoList = .failed(.unknown(description: String(describing: error)))
    }
}
```
///

- **A value read before an `await` is a copy.** `owner` stays the same while the save runs, even if the user signs out in the meantime. Read `session.user` again after the `await` when the action needs the value of that moment.
- **The other store's methods run in the caller's work.** When an action calls a `suspend` or `async` method of the other store, the call runs inside the caller's coroutine or task, like the rest of the action, and is cancelled with it ([rule 5](../concepts/rules.md)).
- **Pinia's rule about `await` has no counterpart.** Pinia requires every `useStore()` call in an action to come before its first `await`, so that an SSR app uses the right Pinia instance. A RIMS store receives the other store once, in its constructor, and the reference is the same before and after every suspension point.


## What a store doesn't do with another store

**Read it in the constructor.** Pinia forbids two stores to read each other's state directly in their setup functions. A RIMS constructor keeps the reference and reads nothing through it:

/// tab | Android Kotlin

```kotlin title="store/TodoStore.kt"
class TodoStore(private val session: SessionStore, /* … */) {

    // ❌ the user at mount time: never updated, and no reader tracks it
    private val ownerId = session.user?.id

    // ✅ read in derived values and actions, when they run
    fun canEdit(id: String): Boolean { /* reads session.user */ }
}
```
///

/// tab | iOS Swift

```swift title="store/TodoStore.swift"
init(session: SessionStore, /* … */) {
    self.session = session
    // ❌ the user at mount time: never updated, and no reader tracks it
    self.ownerId = session.user?.id
}

// ✅ read in derived values and actions, when they run
func canEdit(id: String) -> Bool { /* reads session.user */ }
```
///

A constructor only keeps its dependencies. Derived values and actions read `session.user` when they run, so they always see the current user, and the reads made while a composable or a `body` runs are tracked.

**Run its long-running work.** `AppDependency` already runs `session.observe()` for as long as the app lives. A call from `TodoStore` would start a second observation that writes the same `user` and stops with the todo flow. A store's work has one runner, the host that mounts it ([rule 5](../concepts/rules.md)).

**Write its state.** The other store's state is read-only outside it, like every store's ([rule 4](../concepts/rules.md)), so the compiler already rejects `session.user = …`. A change goes through one of its methods.


## React to changes in the other store

A Pinia setup store can `watch` another store. A RIMS store reads the other store's current state each time its derived values and actions run, so most changes need nothing more. Two kinds of change do.

**A change that makes the store's state wrong.** When another user signs in, every todo the store holds belongs to the previous user. Don't watch `session.user` to clear the store: mount it in a subtree keyed by the user's id. A new id releases the old store, with its state and its work, and mounts a new one that starts empty:

/// tab | Android Kotlin

```kotlin title="MainActivity.kt"
val user = session.user
if (user == null) {
    SignIn()
} else {
    key(user.id) {                                       // another user: a new TodoStore
        val todoStore = retain { TodoStore(session, todoRepo) }
        LaunchedEffect(todoStore) { todoStore.observe() }

        CompositionLocalProvider(LocalTodoStore provides todoStore) {
            NavDisplay(/* unchanged */)
        }
    }
}
```
///

/// tab | iOS Swift

```swift title="MainView.swift"
var body: some View {
    if let user = session.user {
        TodoNavigation(session: session, todoRepo: todoDependency.todoRepo)
            .id(user.id)                                 // another user: a new TodoStore
    } else {
        SignIn()
    }
}
```
///

A new key gives the subtree a new identity: `retain` and `@State` build a new store, and Compose and SwiftUI cancel the old store's work. This is the split by lifetime from [Splitting rules](dependency_classes.md#splitting-rules): what belongs to one signed-in user lives in that user's subtree.

**A change that restarts the store's work.** When the store keeps its state and only reloads, such as a long-running method that follows the list the user picked in another store, the method reads that value when it starts and the host restarts it with the value as a key: `LaunchedEffect(todoStore, value)` on Android, `.task(id: value)` on iOS. [Restarts are part of the contract](../concepts/actions.md#restarts-are-part-of-the-contract) already. Inside the store, the same watch is `snapshotFlow { }` on Android and `Observations { }` on iOS 26 and later (see **Watch, in a store** in the [cheat sheet](../cheatsheet.md)). The example app targets iOS 17, which has no `Observations`, so the host form keeps both platforms on the same primitive.


## Testing a composed store

A test builds the other store too, on its own fake, and runs its work the way its mount point does. State is read-only, so the test brings the session into the state it needs through the fake, as the app does through the real data source:

/// tab | Android Kotlin

```kotlin title="store/TodoStoreTest.kt"
@Test
fun canEdit_onlyTheUsersTodos() = runTest {
    val session = SessionStore(FakeAuthApi(signedIn = ada))
    val todoStore = TodoStore(session, FakeTodoRepository(todos))

    val sessionHost = launch { session.observe() }      // what AppDependency does
    val todoHost = launch { todoStore.observe() }       // what the flow's mount does
    advanceUntilIdle()

    assertTrue(todoStore.canEdit("todo_1"))             // owned by ada
    assertFalse(todoStore.canEdit("todo_2"))            // owned by someone else

    sessionHost.cancel()
    todoHost.cancel()
}
```
///

/// tab | iOS Swift

```swift title="RimsExampleTests/TodoStoreTests.swift"
@Test func canEditOnlyTheUsersTodos() async throws {
    let session = SessionStore(authApi: FakeAuthApi(signedIn: ada))
    let todoStore = TodoStore(session: session, todoRepo: FakeTodoRepository(todos))

    let sessionHost = Task { await session.observe() }     // what AppDependency does
    let todoHost = Task { await todoStore.observe() }      // what the flow's mount does
    defer {
        sessionHost.cancel()
        todoHost.cancel()
    }

    try await waitUntil { todoStore.canEdit(id: "todo_1") }
    #expect(todoStore.canEdit(id: "todo_1"))               // owned by ada
    #expect(!todoStore.canEdit(id: "todo_2"))              // owned by someone else
}
```
///

Pinia's `createTestingPinia()` stubs the actions of every store, the used store included. A RIMS test runs both stores for real, with the fakes one level down, at the data sources. Don't put an interface in front of `SessionStore` only to replace it in tests: the test would run code the app never runs, and every store would need a fake twin to keep in sync.


## Pinia and RIMS side by side

| | Pinia | RIMS |
| --- | --- | --- |
| How a store gets another | Calls `useUserStore()` itself | Constructor parameter, read by the host from an enclosing mount |
| Which stores it can use | Every store of the app | Stores mounted by its own host or a host above it |
| Two stores that use each other | Allowed, if neither reads the other's state in its setup function | Can't be built |
| Where it reads the other store's state | Getters and actions | Derived values and actions, never the constructor |
| `useStore()` before any `await` | Required for SSR | No counterpart: the reference is fixed at construction |
| Reacting to the other store | `watch` | A keyed subtree, or a host that restarts the store's work |
| Tests | `createTestingPinia()` stubs every store's actions | Both stores run for real, on fake data sources |
