---
icon: lucide/git-fork
---

# Ways to mount stores

A mount point does three things: it creates the store, runs the store's work and provides the store to its subtree. On Android those are `retain`, `LaunchedEffect` and `CompositionLocalProvider`; on iOS they are `@State`, `.task` and `.environment`. The three steps can sit inline in the host or move into a provider. Both forms are the same mount point: the store's lifetime, its scope, what redraws and how it is tested don't change.

## Inline in the host

The view that hosts the subtree declares the store itself. This is the mount from [Mount the store](../concepts/store.md#mount-the-store):

/// tab | Android Kotlin

```kotlin title="MainActivity.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/MainActivity.kt:mount"
...

```
{{ source("android/app/src/main/java/io/rims/rimsexample/MainActivity.kt", "mount") }}

One composable does everything: it reads the DAO from `LocalAppDependency` and creates the store on the next line, in the same body.
///

/// tab | iOS Swift

```swift title="MainView.swift"
--8<-- "ios/RimsExample/MainView.swift:mount"
    ...

```
{{ source("ios/RimsExample/MainView.swift", "mount") }}

The inline form already spans two views. `MainView` reads `AppDependency` in its `body` and passes the DAO to `TodoNavigation`, which creates, runs and provides the store, and also hosts the `NavigationStack`. SwiftUI forces the split: see [Why iOS needs two views](#why-ios-needs-two-views).
///

## Why iOS needs two views

On Android one composable mounts the store. On iOS the mount takes two views, `MainView` and `TodoNavigation`.

A composable is a function. `LocalAppDependency.current` returns the dependency as soon as it is called, so the next line can pass the DAO to `retain { TodoStore(todoItemDao) }` in the same body.

A SwiftUI view is a struct, and a `@State` property gets its first value when the struct is created: in a property initializer or in `init`. SwiftUI fills in `@Environment` only after it has placed the view in the hierarchy, and the value is ready when `body` runs. Neither place where a `@State` value can start can read the environment:

```swift
struct MainView: View {
    @Environment(AppDependency.self) private var appDependency

    // Doesn't compile: property initializers run before `self` is available.
    @State private var todoStore = TodoStore(todoItemDao: appDependency.mockDatabaseDao)

    init() {
        // Fails at runtime: the environment isn't filled in yet,
        // and AppDependency has no default value to fall back on.
        _todoStore = State(initialValue: TodoStore(todoItemDao: appDependency.mockDatabaseDao))
    }
}
```

So the mount is split where the environment becomes readable. `MainView` reads `AppDependency` in its `body` and passes the DAO to `TodoNavigation` as a plain init argument. `TodoNavigation` builds the store from that argument in `init`, keeps it in `@State` and provides it with `.environment`. [Rule 2](../concepts/rules.md) still holds: the host reads the data source and the store receives it through its constructor. On iOS the host is two views instead of one.

The split has one side effect. SwiftUI calls `TodoNavigation.init` every time `MainView.body` runs again, and each call builds a new `TodoStore`. `@State` keeps the first one and throws the rest away, while on Android the `retain` lambda runs only once. The extra stores are cheap because a RIMS store's `init` starts no work: `observe()` runs from `.task`, on the store `@State` kept ([rule 5](../concepts/rules.md)).

Keeping a single view is possible with an optional `@State private var todoStore: TodoStore?` that `.onAppear` fills in, but then the host has no store to provide on the first frame and must render a placeholder until it has one.

The split stays when the mount moves into [a provider](#as-a-provider): the private `TodoStoreMount` becomes the second view, and the host goes back to one view.

## As a provider

The three steps move into a view that takes the subtree as content. It reads like a [React context provider](https://react.dev/reference/react/createContext#provider), and like `MaterialTheme`, a composable that computes values and provides them through CompositionLocals.

/// tab | Android Kotlin

```kotlin title="store/TodoStoreProvider.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/store/TodoStoreProvider.kt:provider"
```
{{ source("android/app/src/main/java/io/rims/rimsexample/store/TodoStoreProvider.kt", "provider") }}

The host wraps the subtree and no longer mentions the DAO:

```kotlin title="MainActivity.kt"
val backStack = rememberNavBackStack(RouteHome)

TodoStoreProvider {
    NavDisplay(/* unchanged */)
}
```
///

/// tab | iOS Swift

```swift title="store/TodoStoreProvider.swift"
--8<-- "ios/RimsExample/store/TodoStoreProvider.swift:provider"
```
{{ source("ios/RimsExample/store/TodoStoreProvider.swift", "provider") }}

The provider is still two views, for the [same reason](#why-ios-needs-two-views) as the inline form: `TodoStoreProvider` reads `AppDependency`, and `TodoStoreMount` builds the store from an init argument. `TodoStoreMount` is `private`, so callers see one view, as with the Kotlin provider. The host goes back to a single view, because the split now lives inside the provider:

```swift title="MainView.swift"
TodoStoreProvider {
    NavigationStack(path: $path) { /* unchanged */ }
}
```

!!! warning

    Don't merge the provider into one view with an optional `@State private var todoStore: TodoStore?` that `.task` fills in. It compiles, but the subtree has no store on the first frame, so the provider has to render a placeholder. The Kotlin provider never does that.
///

Where the provider sits in the tree sets the store's scope, exactly as with the inline form: above the `NavDisplay` or the `NavigationStack` it mounts a flow store, and inside a destination it mounts a screen store. On Android a screen store also needs the entry decorator described in **NavBackStack VS NavigationStack** in [Platform specific behaviors](../concepts/store.md#platform-specific-behaviors).

## What the provider changes

- **The three steps travel together.** Nobody can create the store and forget to run `observe()` or to provide it.
- **The host gets simpler.** The host no longer knows how a `TodoStore` is built or which dependency it reads: it only hosts navigation. On iOS it also drops the second view.
- **Mount-level rendering has a home.** A gate such as "render nothing until the session resolves" lives in the provider, and only the provider redraws when that state changes.
- **The host loses its direct reference.** Code that needs the store reads it inside the content. On Android that can be the host's own content lambda: `LocalTodoStore.current` there runs inside `CompositionLocalProvider`. On iOS it has to be a view inside the content: `@Environment` resolves per view, and the host's environment never contains a store that a view below it provides.
- **Providers nest.** Five stores are five levels of indentation. The inline form stays flat: one `CompositionLocalProvider(a provides x, b provides y)` on Android, chained `.environment(x).environment(y)` on iOS.

## Android and iOS side by side

| | Android | iOS |
|---|---|---|
| Inline form | One composable reads the DAO and creates the store | Two views: `MainView` reads the DAO, `TodoNavigation` creates the store |
| Provider form | One composable, `TodoStoreProvider` | Two views: `TodoStoreProvider` and a private `TodoStoreMount` |
| Creating the store | `retain` runs its lambda once | Every `init` builds a store; `@State` keeps the first and drops the rest |
| Host code that needs the store, under a provider | `LocalTodoStore.current` in the content lambda | A view inside the content, with `@Environment(TodoStore.self)` |

The example app mounts inline: one store, one host. Extract a provider when the same mount is written in more than one place, such as the app and its previews, or when the mount needs its own gate. Either way the store has exactly one mount point ([rule 1](../concepts/rules.md)).
