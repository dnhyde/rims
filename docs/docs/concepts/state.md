---
icon: lucide/layers-2
---


# State

A store's ***state*** is the set of read-only observable properties it exposes. Each property holds one immutable value, and only the store's methods replace it.

!!! info

    RIMS state is ***read-only*** from outside the store.

    It differs from [Pinia state](https://pinia.vuejs.org/core-concepts/state.html), which any component can change directly (`store.count++`) or patch with `$patch`.

    The difference is intended by design: every change goes through a store method ([rule 4](rules.md)), so a unit test can cover it.


## One property per piece of state

Expose one property per piece of state that is read on its own. Compose and Observation track reads per property, so a view that reads `todoList` doesn't redraw when another property of the store changes.

The `TodoStore` exposes two pieces of state: the `todoList` every screen shows and the `addingTodoIds` of the todos being cloned.

/// tab | Android Kotlin

```kotlin title="store/TodoStore.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt:state-properties"
```
{{ source("android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt", "state-properties") }}

Each `mutableStateOf(...)` is its own piece of [snapshot state](https://developer.android.com/develop/ui/compose/state), and Compose records which of them each composable reads.
///

/// tab | iOS Swift

```swift title="store/TodoStore.swift"
--8<-- "ios/RimsExample/store/TodoStore.swift:state-properties"
```
{{ source("ios/RimsExample/store/TodoStore.swift", "state-properties") }}

`@Observable` makes each stored property its own piece of tracked state, and [Observation](https://developer.apple.com/documentation/observation) records which of them each view's `body` reads.
///

A store shared by several screens exposes each piece of data as its own property, named for its content, because every screen reads a different part. Bundling those parts into one state object would redraw every reader on any change and hand each screen fields it never uses.

`Home` reads only `todoList`. `TodoDetail` reads both, through `getTodo(id)` and `isAddingTodo(id)`. When a clone starts, `addingTodoIds` changes: `TodoDetail` redraws and `Home` doesn't.

## Loadable "helper" for data that loads

A value that arrives asynchronously is a `Loadable<T>`: not loaded, loading, loaded or failed. Its cases exclude each other, so it is a sealed interface in Kotlin and an enum with associated values in Swift.

`Loadable` replaces flag combinations such as `isLoading`, `hasLoaded` and `error`. Flags can say "loading" and "failed" at once, and an empty list can't tell "no todos" from "not loaded yet". With `Loadable` an empty result is `Loaded(emptyList())`, which is different from `NotLoaded`.

/// tab | Android Kotlin

```kotlin title="store/TodoStore.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt:loadable"
```
{{ source("android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt", "loadable") }}

Each case is a `data object` or a `data class`, and so is each `TodoError` case, so two `Loadable` values compare by content, failures included.
///

/// tab | iOS Swift

```swift title="store/TodoStore.swift"
--8<-- "ios/RimsExample/store/TodoStore.swift:loadable"
```
{{ source("ios/RimsExample/store/TodoStore.swift", "loadable") }}

The enum is `Equatable` whenever its value is. `TodoError` is `Equatable` too, so the compiler writes `==` and two `Loadable` values compare by content, failures included.
///

`Loadable` is declared once and reused by every store: `TodoStore.todoList` is a `Loadable<List<TodoItem>>`, and `getTodo(id)` derives a `Loadable<TodoItem?>` from it (see [Derived values](derived_values.md)).

!!! info

    `Failed` holds a ***typed error***, a `TodoError`, instead of a message. The view branches on the case and picks its own text, so the store writes no wording and the text can be localized. The example has two cases: `ListNotLoaded` for `getTodo(id)` before the list loads, and `Unknown` for any data-layer error, with its description kept for logging. A real app adds a case for each failure the view treats differently, such as offline to offer a retry.

    The data layer keeps throwing plain errors: the store's `catch` maps them into a `TodoError`. `TodoError` is the app's one error type, so `Loadable` keeps a single type parameter. An app whose stores fail in unrelated ways can give `Loadable` a second type parameter for its error.


## Group fields that change together

Fields that are written in one step, or that constrain each other, stay in one value so no reader sees half an update: a `data class` of `val`s with defaults in Kotlin, an `Equatable` `struct` with defaults in Swift. Give any field whose cases exclude each other a sealed or enum type, as `Loadable` does.

A ***screen store***, whose one screen reads all of it, can group everything into a single property named `state` and typed after the store.

!!! tip

    Start with one property per piece of data. Group fields into one value when they change together, or when a single screen reads them all.



## Pass leaves what they render

Read stores at the screen boundary and pass leaf components the values they render ([rule 3](rules.md)). Compose [skips](https://developer.android.com/develop/ui/compose/performance/stability) a leaf whose inputs haven't changed, and SwiftUI skips a child view whose inputs didn't change.

A sealed value such as a `Loadable` is passed as it is. `TodoDetailContent` takes the `Loadable<TodoItem?>` that `getTodo(id)` returns and renders each case itself, so a preview can show any case by passing it:

/// tab | Android Kotlin

```kotlin title="screens/TodoDetail.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/screens/TodoDetail.kt:leaf"
    ...
}
```
{{ source("android/app/src/main/java/io/rims/rimsexample/screens/TodoDetail.kt", "leaf") }}
///

/// tab | iOS Swift

```swift title="screens/TodoDetail.swift"
--8<-- "ios/RimsExample/screens/TodoDetail.swift:leaf"
    ...
}
```
{{ source("ios/RimsExample/screens/TodoDetail.swift", "leaf") }}
///

See [Screen boundaries](store.md#screen-boundaries) for the screen that reads the store and passes these values down.



## Replace the value

Views read state; only the store's actions write it. Every change is a write to the property: a new value in Kotlin, a new value or an in-place change of a value type in Swift. That write is what redraws every reader.

/// tab | Android Kotlin

`var todoList by mutableStateOf<Loadable<List<TodoItem>>>(Loadable.NotLoaded); private set`
: `private set` makes the property read-only outside the class. Actions assign a new value: a new case for a sealed type (`todoList = Loadable.Loaded(items)`), `state = state.copy(...)` for a `data class`.

`addingTodoIds = addingTodoIds + todoItem.id`
: Collections are replaced too. `+` and `-` on a `Set` build a new set, and assigning it is a write to the property:

```kotlin title="store/TodoStore.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt:add-todo"
```
{{ source("android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt", "add-todo") }}
///

/// tab | iOS Swift

`private(set) var todoList: Loadable<[TodoItem]> = .notLoaded`
: `private(set)` makes the property read-only outside the class. Actions assign a new case, or mutate a struct's fields in place (`state.query = query`), which counts as a write to the property. The class is `@MainActor`, so Swift 6 concurrency checking accepts UI-bound mutations.

`addingTodoIds.insert(todoItem.id)`
: Swift collections are value types. `insert` and `remove` change the property's own copy, and that counts as a write to the property, like the struct fields above:

```swift title="store/TodoStore.swift"
--8<-- "ios/RimsExample/store/TodoStore.swift:add-todo"
```
{{ source("ios/RimsExample/store/TodoStore.swift", "add-todo") }}
///

!!! warning

    Keep collections immutable inside the state: `List`, `Set` and `Map` in Kotlin, arrays, sets and dictionaries in Swift. A `MutableList` or a class instance inside the state can change without a write to the property, so nothing redraws. `mutableStateOf(mutableSetOf<String>())` followed by `addingTodoIds.add(id)` changes the set and redraws no one.

## What immutable values give you

* [x] **One equality check per assertion.** A test compares a whole property with the value it expects: `assertEquals(Loadable.Loaded(todos), todoStore.todoList)` in Kotlin, `#expect(todoStore.todoList == .loaded(todos))` in Swift.
* [x] **No impossible combinations.** A sealed type rules out states such as loading and failed at once. Flags can't.
* [x] **Snapshots for free.** Each property is one value, read and written whole, so a debugger can record and restore every property of a store in one step.
