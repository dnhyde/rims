---
icon: lucide/layers-arrow-up
---


# Derived Values

A ***derived value*** is computed from state each time it is read. It holds no state of its own.

!!! info

    A RIMS derived value ***is not cached***: it runs on every read.

    It differs from [Pinia getters](https://pinia.vuejs.org/core-concepts/getters.html), which are cached like Vue computed properties until their inputs change.

    The difference is intended by design: Compose can cache a derived value with `derivedStateOf`, but SwiftUI has no counterpart. See [The `derivedStateOf` trade-off](#the-derivedstateof-trade-off).


## Define a derived value

Add a function to the store that reads state and returns the value. The `TodoStore` has two:

/// tab | Android Kotlin

```kotlin title="store/TodoStore.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt:derived-values"
```
{{ source("android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt", "derived-values") }}

A getter, or a function when it takes an argument, that reads state and returns the value. A composable that calls it is tracked through the state it reads: `getTodo(id)` reads `todoList`, so a composable that calls it recomposes when `todoList` changes.
///

/// tab | iOS Swift

```swift title="store/TodoStore.swift"
--8<-- "ios/RimsExample/store/TodoStore.swift:derived-values"
```
{{ source("ios/RimsExample/store/TodoStore.swift", "derived-values") }}

A computed property, or a method when it takes an argument. Observation tracks the stored properties it reads: `getTodo(id:)` reads `todoList`, so a view whose `body` calls it redraws when `todoList` changes.
///

`getTodo(id)` finds one todo in the loaded list. While the list isn't loaded there is no todo to find, so it returns a `Loadable` too. `isAddingTodo(id)` tells whether a clone of that todo is being saved. Each one tracks only the state it reads: a clone that starts changes `addingTodoIds`, which `isAddingTodo(id)` reads and `getTodo(id)` doesn't.

A derived value that takes no argument is a getter in Kotlin and a computed property in Swift. A count of the todos that are done would look like this:

/// tab | Android Kotlin

```kotlin
val doneCount: Int
    get() = when (val todos = todoList) {
        is Loadable.Loaded -> todos.value.count { it.isDone }
        else -> 0
    }
```
///

/// tab | iOS Swift

```swift
var doneCount: Int {
    guard case .loaded(let todos) = todoList else { return 0 }
    return todos.filter(\.isDone).count
}
```
///


## Use a derived value

Readers call it like any method. `TodoDetail` calls both derived values and passes their results to its leaf:

/// tab | Android Kotlin

```kotlin title="screens/TodoDetail.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/screens/TodoDetail.kt:boundary"
```
{{ source("android/app/src/main/java/io/rims/rimsexample/screens/TodoDetail.kt", "boundary") }}
///

/// tab | iOS Swift

```swift title="screens/TodoDetail.swift"
--8<-- "ios/RimsExample/screens/TodoDetail.swift:boundary"
```
{{ source("ios/RimsExample/screens/TodoDetail.swift", "boundary") }}
///

!!! warning
    A derived value returns the value itself, never a Compose `State` that wraps it. 

Readers call it like any method, and tests compare its result directly:

-  `assertEquals(Loadable.Loaded(null), todoStore.getTodo("missing"))` in Kotlin, 
- `#expect(todoStore.getTodo(id: "missing") == .loaded(nil))` in Swift.

RIMS stores don't use `derivedStateOf`. [The `derivedStateOf` trade-off](#the-derivedstateof-trade-off) explains what that gives up on Android and why.


## Keep it cheap

A derived value runs on every read: keep it to a lookup or a filter over a list the screen already holds, like `getTodo(id)`'s `find`.

A result too costly to recompute on every redraw belongs in state. Compute it where its inputs change, in an action or in `observe()`, and store it in its own property, on both platforms. Sorting thousands of todos by title, for example, happens once in `observe()` when the DAO emits, not in every `body` or recomposition that reads the sorted list.

!!! note

    **Async derivations (planned)**: when a derivation needs a `Flow`, a debounce or other composable APIs, a planned RIMS [`transform`](https://developer.android.com/topic/libraries/architecture/appstate/transform) will produce it inside the store. It needs a `CoroutineScope`, which stores don't otherwise hold ([rule 5](rules.md)).


## The `derivedStateOf` trade-off

Compose's [`derivedStateOf`](https://developer.android.com/develop/ui/compose/side-effects#derivedstateof) has no SwiftUI counterpart. RIMS gives up what it adds on Android so that each store and its Swift twin keep the same members, the same behavior and the same tests.

### What `derivedStateOf` adds on Android

Caching
: It computes its result once per change to the state it reads, and every later read returns the cached result until an input changes. A plain getter runs on every read.

Change filtering
: Its readers are invalidated only when the result changes, compared with structural equality by default, not whenever an input changes. If `getTodo(id)` returned a `derivedStateOf`, a `TodoDetail` showing `todo_1` would not recompose when another todo in `todoList` changes. The composition records the value each reader saw and compares it after every change to the inputs.

Frequent inputs, rare outputs
: It turns a value that changes often into one that changes rarely. `listState.firstVisibleItemIndex > 0` flips only when the list leaves or returns to the top, while the index changes with every item scrolled, so its reader recomposes at those two moments instead of on every item.

### What it costs in a store

A different API
: A derived value that takes an argument has to be a function that returns `State<T>`, and its Swift twin returns `T`. The twins no longer have the same members and types.

A duty on every reader
: Each call creates a new derived state, so every reader has to keep it with `remember(todoStore, identifier) { todoStore.getTodo(identifier) }`. Without `remember`, each recomposition allocates a new derived state and throws its cache away. Without both keys, the lambda keeps its first `todoStore` and `identifier` and shows a stale todo when either changes. Compose lint (`UnrememberedMutableState`) flags a bare `derivedStateOf` in a composable, but not one returned by a store method.

A different test shape
: A Kotlin test holds the returned `State` and reads `.value`, and the Swift test calls the method.

No Swift equivalent
: Observation tracks reads of stored properties, so a SwiftUI view that calls `getTodo(id:)` reruns its `body` whenever `todoList` changes. Matching Android's filter would need an `@Observable` projection per reader, fed by an `Observations` loop in `.task(id:)`: more code than the redraw it saves.

### What RIMS does instead

Derived values are plain getters and functions on both platforms and the two platforms behave alike:

1. **The boundary reruns when an input changes.** `TodoDetail` re-evaluates in Compose and in SwiftUI on every change to `todoList`. Each rerun costs one `getTodo(id)` lookup.
2. **The leaf skips when its value is unchanged.** Compose compares the `Loadable` parameter of `TodoDetailContent` with `equals`, so the leaf skips its body even though `getTodo(id)` returns a new `Loaded` on every call. `Loadable` needs no `@Immutable` for this: the compiler reports an interface's stability as unknown, and only parameters it knows to be unstable are compared by instance. SwiftUI compares a child view's inputs before it runs the child's body. To make it compare with `==`, conform the leaf to `Equatable` and apply `.equatable()`.

The redraw that costs something, the leaf's, is skipped on both platforms. Android gives up skipping the boundary's rerun, which is one function call per change to the list. The split between boundary and leaf is the one from [Screen boundaries](store.md#screen-boundaries).

### Where `derivedStateOf` is still allowed

It never appears in a store or in a store method's return type. An Android-only use allowed in compose that leaves the store's API unchanged is the following one:

Component state
: A value derived from state the component owns, such as a scroll position. No store is involved:

```kotlin
val showToTop by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
```

See the Android docs on [`derivedStateOf`](https://developer.android.com/develop/ui/compose/side-effects#derivedstateof) for correct usage.