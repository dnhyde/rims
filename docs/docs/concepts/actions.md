---
icon: lucide/plug-zap
---


# Actions

An ***action*** is an ordinary method of the store that changes its state. Asynchronous actions are `suspend` functions in Kotlin and `async` methods in Swift, and the caller runs them.

!!! info

    A RIMS action ***never starts its own work***: it runs inside its caller's coroutine or task.

    It differs from [Pinia actions](https://pinia.vuejs.org/core-concepts/actions.html), which can be `async` too but belong to whoever awaits them: nothing cancels them when a component goes away.

    The difference is intended by design: the mount point owns the store's work and cancels it when it goes away ([rule 5](rules.md)).


## Who owns async work

The mount point owns every piece of work a store runs, and cancels it when it goes away. Both platforms express the rule the same way: the store exposes a method, and the host calls it from a place the UI toolkit cancels.

/// tab | Android Kotlin

**The host calls the store.** A `suspend` method runs inside its caller's coroutine, so a store needs no scope of its own. The host calls loads and observation from `LaunchedEffect(store)`, which Compose cancels when the host leaves the composition, and user actions from `rememberCoroutineScope()`.

Rotation cancels those coroutines while the retained store survives, and the new composition's `LaunchedEffect` calls the method again, so store methods are written to be restarted (see [Restarts are part of the contract](#restarts-are-part-of-the-contract)).

!!! tip

    **Inject only the dispatchers a store uses**: the host's coroutine already runs on the main dispatcher, and Room and Retrofit `suspend` functions are main-safe, so most stores take none. A store that moves CPU-heavy work off the main thread with `withContext` takes that dispatcher as a constructor parameter from its host ([rule 2](rules.md)), and never hardcodes `Dispatchers.Default` or `Dispatchers.IO`.

///

/// tab | iOS Swift

**The host awaits the store.** An `async` method runs inside its caller's task, so SwiftUI's cancellation of `.task` reaches it.

Swift has no scope object to inject: child tasks exist only inside a lexical block (`async let`, task groups), and anything a store could keep and launch into later is an unstructured `Task`, which has no parent and nobody to cancel it. So stores expose `async` methods and the host awaits them: one-off loads in `.task`, restartable loads in `.task(id:)`, and long-running observation as an `async` method that loops until it is cancelled.

!!! warning

    Never start a `Task { }` in a store. The task captures `self` strongly, so a looping task keeps the store alive forever and `deinit` never runs to cancel it.

///


## Long-running observation

Long-running observation reads the same on both platforms. `TodoStore.observe()` follows the DAO for as long as its caller runs, and replaces `todoList` on every emission:

/// tab | Android Kotlin

```kotlin title="store/TodoStore.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt:observe"
```
{{ source("android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt", "observe") }}

`collect` never returns on its own: `observe()` runs until the caller's coroutine is cancelled. The mount point starts it:

```kotlin title="MainActivity.kt"
val todoStore = retain { TodoStore(todoItemDao) }
LaunchedEffect(todoStore) { todoStore.observe() }
```
///

/// tab | iOS Swift

```swift title="store/TodoStore.swift"
--8<-- "ios/RimsExample/store/TodoStore.swift:observe"
```
{{ source("ios/RimsExample/store/TodoStore.swift", "observe") }}

The stream never finishes on its own: `observe()` runs until the caller's task is cancelled. The mount point starts it:

```swift title="MainView.swift"
navigationStack
    .task { await todoStore.observe() }
```
///

See [Mount the store](store.md#mount-the-store) for the whole mount.

### Restarts are part of the contract

A store outlives the work its host runs, so the same method can run more than once on the same store:

- On Android, rotation cancels the host's `LaunchedEffect` while the retained store survives, and the new composition calls `observe()` again. Navigation 3 also stops composing a covered screen, so a screen's `LaunchedEffect` runs again when the screen returns.
- On iOS, a screen's `.task` is cancelled when another screen is pushed on top of it, and runs again when the screen returns.

A long-running method therefore keeps the state it already has, and resets busy flags in `finally` or `defer`. `TodoStore` does both:

- `observe()` switches to `Loading` only when nothing is loaded yet, so a restart doesn't hide the list behind a loader. When it is cancelled it leaves `todoList` as it is, so the list keeps its last value.
- `addTodo()` removes its id from `addingTodoIds` in `finally` in Kotlin and in `defer` in Swift, which run on success, failure and cancellation, so the loader never gets stuck (see [Replace the value](state.md#replace-the-value)).

!!! warning

    Handle cancellation before any other error. `observe()` and `addTodo()` catch `CancellationException` and rethrow it in Kotlin, and catch `CancellationError` and return in Swift, before their generic `catch`. Without that, every rotation or covered screen would turn `todoList` into `Failed`, and a clone cancelled by going back would show as failed.

### Release listeners through cancellation

Non-coroutine resources (location updates, sensors, platform callbacks) need no separate cleanup step. Wrap them so that cancelling the consumer unregisters them, and the host's cancellation releases them with everything else:

/// tab | Android Kotlin

```kotlin
fun updates(): Flow<Location> = callbackFlow {
    val listener = LocationListener { trySend(it) }
    manager.register(listener)
    awaitClose { manager.unregister(listener) }
}
```

`awaitClose` suspends until the collector is cancelled, then unregisters the listener.
///

/// tab | iOS Swift

```swift
func updates() -> AsyncStream<Location> {
    AsyncStream { continuation in
        let token = manager.addListener { continuation.yield($0) }
        continuation.onTermination = { _ in manager.removeListener(token) }
    }
}
```

`onTermination` runs when the task iterating the stream is cancelled, and removes the listener.
///

A store that observes such a stream is written like `observe()` above, and its host cancels it like any other work.


## Short user actions

A button launches one store call. `TodoDetail` clones a todo with `addTodo`:

/// tab | Android Kotlin

```kotlin title="screens/TodoDetail.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/screens/TodoDetail.kt:boundary"
```
{{ source("android/app/src/main/java/io/rims/rimsexample/screens/TodoDetail.kt", "boundary") }}

The button launches the call on the view's own scope, from `rememberCoroutineScope()`. That scope ends when the view leaves the composition, and cancels the call with it.
///

/// tab | iOS Swift

```swift title="screens/TodoDetail.swift"
--8<-- "ios/RimsExample/screens/TodoDetail.swift:boundary"
```
{{ source("ios/RimsExample/screens/TodoDetail.swift", "boundary") }}

SwiftUI buttons can't await, so the button wraps a single store call in `Task { }`. That task lives in the view, is never stored and never loops, so it ends on its own: it is the only unstructured task a view should create. Nothing cancels it when the screen disappears.
///

An action started from a button handles its own failures. An error that escaped it would crash the Android app, because nothing catches what the button's coroutine throws, and would be lost on iOS, because the button's `Task` drops it. So `addTodo` catches the error and reports it the way `observe()` does, as a `Failed` `todoList` holding a `TodoError`, so the views react to it through the `Loadable` they already read. `observe()` puts the list back on the DAO's next emission.

The two platforms differ here: going back in the middle of a clone cancels it on Android and lets it finish on iOS (see **CoroutineScope VS Tasks** in [Platform specific behaviors](store.md#platform-specific-behaviors)). Keep the part that must complete in the repository, so both platforms agree (see [Work that must outlive the screen](#work-that-must-outlive-the-screen)).

When an action should stop with the screen, such as a refresh, drive it on iOS through state and `.task(id:)`, so SwiftUI owns it. A refresh from the backend, once the todos sync with one, would look like this:

```swift
@State private var refreshCount = 0

Button("Refresh") { refreshCount += 1 }

.task(id: refreshCount) { await todoStore.refresh() }   // also runs when the view first appears
```

Changing `refreshCount` cancels the running refresh and starts a new one, and leaving the screen cancels it. On Android the button's `rememberCoroutineScope().launch { todoStore.refresh() }` already stops with the screen.


## Work that must outlive the screen

Cancelling a store's work when its mount point goes away also cancels writes in flight: on Android, going back from `TodoDetail` in the middle of `addTodo` cancels the clone. Writes that must finish belong in the data layer, which runs them on the app scope and lets the caller wait. This is the first reason to put a repository between a store and its DAO (see [Dependency classes](../in_depth/dependency_classes.md#dao-first-repository-when-it-is-needed)):

/// tab | Android Kotlin

```kotlin title="data/TodoRepository.kt"
class TodoRepository(
    private val todoDao: TodoDao,
    private val api: TodoApi,
    private val appScope: CoroutineScope,
) {
    // Finishes even if the caller is cancelled mid-write
    suspend fun createTodo(todoItem: TodoItem): List<TodoItem> = appScope.async {
        todoDao.insert(todoItem)
        todoDao.todos()
    }.await()
}
```

`appScope` comes from `CoreDependency` and is never cancelled. If the caller is cancelled, `await()` stops waiting, while the write carries on in `appScope`.
///

/// tab | iOS Swift

```swift title="data/TodoRepository.swift"
actor TodoRepository {
    // Unstructured on purpose: the write finishes even if the caller's task is cancelled
    func createTodo(_ todoItem: TodoItem) async -> [TodoItem] {
        await Task { await self.insertAndReload(todoItem) }.value
    }

    private func insertAndReload(_ todoItem: TodoItem) async -> [TodoItem] { /* write, then read back */ }
}
```

The unstructured `Task` has no parent, so cancelling the caller doesn't reach it. `.value` waits for it to finish.
///

On Android a cancelled caller stops waiting while the write carries on; on iOS the caller waits for the write to finish.  Either way the store decides what to do, the mount point decides how long the store's work may run, and the repository decides what must finish regardless.
