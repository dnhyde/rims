---
icon: lucide/pocket-knife
---


# Store

A ***store*** is a plain class holding observable state, derived values and methods for one job.

!!! info
    
    A RIMS store ***is bound*** to a specific host lifecycle.  

    It differs from [Pinia stores](https://pinia.vuejs.org/getting-started.html#What-is-a-Store-) that aren't bound to the component tree and host global state.

    The difference is intended by design since a mobile app's lifecycle can be paused at any time (on Android even re-created on screen rotations).


## Store mount point

A store exposes state readable by any component in the component's sub-tree. Any component that has access to the "context" of the component hosting the store. The host's `local composition` on Android and the host's `environment` on iOS. The term context is inspired by frontend "context" [Vue](https://vuejs.org/guide/components/provide-inject.html) | [React](https://react.dev/learn/passing-data-deeply-with-context).

A store can be mounted at several layers of the component tree:

 * **root/app scoped**: the store and its state are accessible throughout the entire app lifetime - usually global state.
 * **navigation scoped**: the store and its state are accessible from any component belonging to that navigation flow. Typically a [NavBackStack](https://developer.android.com/guide/navigation/navigation-3/basics) on Android and a [NavigationStack](https://developer.apple.com/documentation/swiftui/navigationstack) on iOS.
 * **screen scoped**: the store and its state are accessible from any component belonging to that screen. This can be a [StateHolder](https://developer.android.com/topic/architecture/ui-layer/stateholders) or a [ViewModel](https://developer.android.com/topic/architecture/ui-layer/stateholders#viewmodel-as) on Android and an [observable data model object](https://developer.apple.com/documentation/swiftui/managing-model-data-in-your-app) on iOS.
 * **component scoped**: the store and its state are accessible from the single component that hosts it. Typically a [hoisted state](https://developer.android.com/develop/ui/compose/state-hoisting) or a lean [StateHolder](https://developer.android.com/topic/architecture/ui-layer/stateholders) on Android and an [observable state passed to subviews](https://developer.apple.com/documentation/swiftui/state()#Share-observable-state-objects-with-subviews) on iOS. It may be overkill to create a store for a single component: usually it's better to hoist the state when possible.


Since the store is mounted at a specific depth in the component tree the store state must be designed to accommodate the entire component sub-tree hierarchy. 

Read it from the outside in: the app scope outlives every flow, a flow outlives its screens, and a screen outlives its components. Each scope also bounds the work started in it: on Android Compose cancels the `LaunchedEffect` that calls the store, and on iOS SwiftUI cancels the `.task` that awaits it.

Observation follows the mount. A save that must finish doesn't: it belongs in a repository, which runs it outside the mount's scope (see [Work that must outlive the screen](actions.md#work-that-must-outlive-the-screen)).

!!! tip

    Binding a store to a specific host's lifecycle forces developers to be explicit about which business logic is active while a given section of the app is in use.


## Define the store

Create a plain class that takes as constructor parameters the store dependencies. 
The snippets below are from an example "todo" app, whose sources are in the "android" and "ios" folders of the repository.

The `TodoStore` exposes as state a `todoList`, views that read it will redraw when its value changes. 

The store has one single dependency to read the data from a local data source (mocked data access object of a local database). Tests pass fakes to the store constructor. 

The store never reads the `CompositionLocal`/`environment` by itself. 

/// tab | Android Kotlin

```kotlin title="store/TodoStore.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt:store-state"
    
    --8<-- "android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt:store-derived"

    --8<-- "android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt:store-actions-signature"
        --8<-- "android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt:store-actions-implementation"
    ...
```
{{ source("android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt", "store-state", "store-actions-implementation") }}


`// STATE`
: `todoList` is the piece of state exposed by the store. `mutableStateOf(...)` makes it Compose snapshot state. Every composable that reads `todoList` recomposes when its value changes. `private set` makes it read-only outside the class. Views read it; only the store's actions assign it.


`// DERIVED VALUES`
: `getTodo(id)` "derives" its value from `todoList` and holds no state of its own. Because it reads `todoList`, a composable that calls it recomposes whenever the list changes.

`// ACTIONS`
: `observe()` is a `suspend` function: the store doesn't start coroutines, it exposes work for the host to run. It proxies the `observeAllTodos()` that emits the full todo list every time the data changes, like a Room query. On each emission, it replaces the state with the new todo list. That assignment is what makes every reader recompose.


Do not forget to declare the CompositionLocal for the newly created store.

```kotlin title="store/TodoStore.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt:store-composition"

```
{{ source("android/app/src/main/java/io/rims/rimsexample/store/TodoStore.kt", "store-composition") }}
///

/// tab | iOS Swift

```swift title="store/TodoStore.swift"
--8<-- "ios/RimsExample/store/TodoStore.swift:store-state"

    --8<-- "ios/RimsExample/store/TodoStore.swift:store-derived"

    --8<-- "ios/RimsExample/store/TodoStore.swift:store-actions-signature"
        --8<-- "ios/RimsExample/store/TodoStore.swift:store-actions-implementation"
    ...
```
{{ source("ios/RimsExample/store/TodoStore.swift", "store-state", "store-actions-implementation") }}


`// STATE`
: `todoList` is the piece of state exposed by the store. `@Observable` makes it Observation-tracked state. Every view whose `body` reads `todoList` redraws when its value changes. `private(set)` makes it read-only outside the class. Views read it; only the store's actions assign it. `@MainActor` keeps every change on the main thread, where SwiftUI reads it.


`// DERIVED VALUES`
: `getTodo(id:)` "derives" its value from `todoList` and holds no state of its own. Because it reads `todoList`, a view that calls it from `body` redraws whenever the list changes.

`// ACTIONS`
: `observe()` is an `async` method: the store doesn't start a `Task`, it exposes work for the host to run. It proxies the `observeAllTodos()` stream that yields the full todo list every time the data changes, like a database observation. On each value, it replaces the state with the new todo list. That assignment is what makes every reader redraw.


There is nothing else to declare: `.environment(_:)` and `@Environment(TodoStore.self)` find the store by its type. Like a `CompositionLocal` with no default, reading a store that nobody mounted stops the app with a clear message.
///

## Mount the store

To mount the store select the most appropriate [store mount point](#store-mount-point). In the example the store is scoped to the navigation flow.

!!! tip

    **In a production app, use a provider**: the example mounts the store inline to show the three steps: create the store, run `observe()`, provide it. No lint rule or skill enforces that all three are there. In a production app, move them into a [provider](../in_depth/mount_points.md#as-a-provider), so the app, its previews and its tests all mount the store the same way.

/// tab | Android Kotlin

Mount it above `NavDisplay`, so every screen in the navigation flow can read it:

```kotlin title="MainActivity.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/MainActivity.kt:mount"
...

```
{{ source("android/app/src/main/java/io/rims/rimsexample/MainActivity.kt", "mount") }}

`retain` is necessary: Compose runs the code in `setContent { … }` again on every recomposition and throws away the whole composition when the Activity is recreated. `retain` keeps the same `TodoStore` alive through both. See the retain [lifespan](https://developer.android.com/develop/ui/compose/state-lifespans#choose-correct).

!!! quote

    For advanced users designing custom app architecture patterns outside of the Modern Android app architecture recommendations: retain can also be used to build an in-house "ViewModel-like" API. Although support for coroutines and saved-state is not offered out-of-the-box, retain can serve as the building block for the lifecycle of such ViewModel-look-alikes with these features built on top. The specifics of how to design such a component are outside the scope of this guide. ***Those specifics are the scope of RIMS.***

///

/// tab | iOS Swift

Mount it around `NavigationStack`, so every screen in the navigation flow can read it:

```swift title="MainView.swift"
--8<-- "ios/RimsExample/MainView.swift:mount"
    ...

```
{{ source("ios/RimsExample/MainView.swift", "mount") }}

SwiftUI can't build a `@State` value from `@Environment` in the same view, so the mount spans two views: `MainView` reads the data source from `AppDependency`, and `TodoNavigation` receives it in its initializer and owns the store. `@State` keeps the store for as long as `TodoNavigation` stays in the hierarchy, like `retain`. SwiftUI cancels the `.task` running `observe()` when the view goes away, like `LaunchedEffect`.
///

## Use the store

/// tab | Android Kotlin

Read it from any component below the mount point (any component in the navigation flow):

```kotlin title="screens/Home.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/screens/Home.kt:read"
```
{{ source("android/app/src/main/java/io/rims/rimsexample/screens/Home.kt", "read") }}
///

/// tab | iOS Swift

Read it from any view below the mount point (any view in the navigation flow):

```swift title="screens/Home.swift"
--8<-- "ios/RimsExample/screens/Home.swift:read"
```
{{ source("ios/RimsExample/screens/Home.swift", "read") }}
///

## Platform specific behaviors

!!! info
    RIMS uses only primitives that exist, with the same meaning, on both platforms.

The code snippets read very much alike, still, there are platform specific behaviors worth mentioning:

* [x] **CoroutineScope VS Tasks**: on Android the `LaunchedEffect` or the `rememberCoroutineScope` in `TodoDetail` to clone a todo item will cancel if the `TodoDetail` composable exits the composition (back press, orientation change, ...). On iOS going back mid-clone still saves the todo: a `Task` started from a button isn't cancelled when the screen closes, unlike `rememberCoroutineScope` and Swift cancellation only stops code that checks for it.  
  
    To mimic the same iOS behavior we can swap context of the coroutine scope `withContext(NonCancellable)`. The save finishes on its own. The two platforms match without an extra primitive.  

    Use it only for short saves. Code inside `NonCancellable` can't be cancelled. For writes that must happen even if the app is killed or offline, save locally first and sync in the background - [Android WorkManager](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started) | [iOS Background Tasks](https://developer.apple.com/documentation/backgroundtasks/performing-long-running-tasks-on-ios-and-ipados).

* [x] **NavBackStack VS NavigationStack**: SwiftUI keeps covered screens alive inside a `NavigationStack`; Navigation 3 on Android stops composing them. Screen stores on Android therefore need one extra piece: an entry decorator that keeps each back-stack entry's retained values until that entry is popped.

    `retain` follows composition, not back-stack membership. A retained value is retired once its content permanently leaves the composition, and pushing screen B stops composing screen A. Navigation 3 ships decorators for `rememberSaveable` state and for ViewModels, but Google's docs list `retain` support for Navigation as coming in a future release.

* [x] **One view VS two views**: on Android one composable reads the DAO and mounts the store. On iOS the mount takes two views: `MainView` reads the DAO from `AppDependency` and passes it to `TodoNavigation`, which creates and provides the store. SwiftUI forces the split, because a `@State` value can't start from `@Environment` in the same view. See [Why iOS needs two views](../in_depth/mount_points.md#why-ios-needs-two-views).

* [x] **Android-only pieces**: three parts of the Android example have no iOS counterpart, by design:

    - `appScope`, the process-long `CoroutineScope` in `AppDependency`. A Swift `Task { }` already outlives the view that starts it.
    - `RouteHome`. A SwiftUI navigation path holds only the screens pushed on top of the root view, so `Home` needs no route.
    - `RetainedValuesStoreNavEntryDecorator`. A pushed SwiftUI view keeps its `@State` until it is popped: see **NavBackStack VS NavigationStack** above.

## Screen boundaries

A ***boundary*** is the view that reads the store, usually a screen. The views below it, the ***leaves***, take plain values and callbacks, so they render in a preview without a store ([rule 3](rules.md)).

Android's architecture guide treats a ViewModel the same way: one screen-level composable reads it, and the guide [warns against passing it down to other composables](https://developer.android.com/topic/architecture/ui-layer/stateholders#business-logic). Children get only the state they need and send their events back up.

`TodoDetail` is a boundary. It reads `getTodo(identifier)` and `isAddingTodo(identifier)` from the store, passes the values to `TodoDetailContent`, and handles the leaf's `onAddTodoItem` callback by calling `addTodo`:

/// tab | Android Kotlin

```kotlin title="screens/TodoDetail.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/screens/TodoDetail.kt:boundary"

--8<-- "android/app/src/main/java/io/rims/rimsexample/screens/TodoDetail.kt:leaf"
    ...
}
```
{{ source("android/app/src/main/java/io/rims/rimsexample/screens/TodoDetail.kt", "boundary", "leaf") }}
///

/// tab | iOS Swift

```swift title="screens/TodoDetail.swift"
--8<-- "ios/RimsExample/screens/TodoDetail.swift:boundary"

--8<-- "ios/RimsExample/screens/TodoDetail.swift:leaf"
    ...
}
```
{{ source("ios/RimsExample/screens/TodoDetail.swift", "boundary", "leaf") }}
///

`Home` from [Use the store](#use-the-store) is a boundary too: `HomeContent` gets the `todoList` value and an `onNavigateTodoDetail` callback.

!!! warning

    Never pass a store as a parameter or read it below a boundary. The store's CompositionLocal or environment entry reaches the whole flow, so only this rule keeps the boundary its only reader.

## Testing stores

This section is the summary. [Testing](../in_depth/testing.md) has the recipes for stores, data sources and UI, and the comparison with other architectures.

RIMS puts everything worth testing in a class that a unit test can build by hand. Four properties make that true:

- **Stores are plain classes.** Creating one needs no Activity, ViewModel, composition or lifecycle, so the tests run on the JVM, or in a plain Swift test target, with no emulator and no UI test rule.
- **Dependencies come in through the constructor.** A test passes a fake repository or DAO. Nothing reads a CompositionLocal, the environment or a singleton.
- **State is plain readable values.** Snapshot state and `@Observable` properties can be read outside the UI, and each holds an immutable value, so a test compares a whole value with one equality check.
- **The caller owns the work.** Store methods are `suspend` or `async` functions, so the test is the host: it calls them directly, decides when a long-running one starts, and cancels it to check that the work stops.

Views only render state and forward events, so the logic a test needs to reach is all in the store.

