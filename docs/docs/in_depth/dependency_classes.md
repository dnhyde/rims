---
icon: lucide/boxes
---

# Dependency classes

Build the dependency classes once at app start, outside the view tree: in `MainApplication` on Android and in `RimsExampleApp` on iOS. Because they live outside the views, rotation and navigation never touch them.

A dependency class holds the data sources that stores read: DAOs and repositories. Hosts read them and pass them to the stores they mount, and stores never see a dependency class ([rule 2](../concepts/rules.md)).

## Start with one class

An app with a single feature needs only `AppDependency`. It builds the database, exposes the data sources that stores read, and the app root provides it to the tree: `LocalAppDependency` on Android, `.environment(appDependency)` on iOS, where the class is `@Observable` so the environment can carry it.

The example app is at this stage. Its one feature is the todo flow, and its `AppDependency` holds `MockTodoDao`, which stands in for a database DAO:

/// tab | Android Kotlin

```kotlin title="di/AppDependency.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/di/AppDependency.kt:app-dependency"
```
{{ source("android/app/src/main/java/io/rims/rimsexample/di/AppDependency.kt", "app-dependency") }}

`MainApplication` builds it once, lazily, and `MainActivity` provides it around the whole `setContent` tree with `CompositionLocalProvider(LocalAppDependency provides appDependency)`. Rotation recreates the Activity but not the `Application`, so `AppDependency` and its DAO survive it.
///

/// tab | iOS Swift

```swift title="di/AppDependency.swift"
--8<-- "ios/RimsExample/di/AppDependency.swift:app-dependency"
```
{{ source("ios/RimsExample/di/AppDependency.swift", "app-dependency") }}

`RimsExampleApp` builds it once, as a property of the `App`, and provides it to `MainView` with `.environment(appDependency)`.
///

The todo flow's mount reads the DAO from `AppDependency` and passes it to `TodoStore` (see [Mount the store](../concepts/store.md#mount-the-store)).

## DAO first, repository when it is needed

A store takes the data source it reads through its constructor. A Room DAO is already main-safe and a test can fake it, so a store can take it directly, as `TodoStore` does with `MockTodoDao`. On iOS `MockTodoDao` is an `actor`, like a real database, so the main-actor store can call it the same way. Put a repository between them only when one of these appears:

- A write that must finish after its caller is cancelled. On Android it runs on `appScope`, which a store never holds; on iOS the repository runs it in a `Task { }` of its own, which a store never starts ([rule 5](../concepts/rules.md)). See [Work that must outlive the screen](../concepts/actions.md#work-that-must-outlive-the-screen).
- Several sources behind one API, such as a database cache in front of a network client.
- Mapping or rules that several stores share.

The examples below grow the todo app until it needs repositories: its todos sync with a backend, so `TodoRepository` puts the database cache in front of a network client, and `TodoStore` takes the repository instead of the DAO.

## Split when a second feature arrives

Split the class so no single object becomes a service locator. One object that every host reads grows with each feature, lets any screen reach any data source and, in a multi-module build, makes every feature module depend on it. Two separate concerns are at stake. Building the whole object graph in one place is right: that is the composition root. Reading it from everywhere is the problem: each feature should see only what it reads. From the second feature on, RIMS therefore uses three kinds of dependency class:

- **Core dependency (`CoreDependency`):** process-wide resources shared by every feature, such as the database, HTTP clients, DataStore and, on Android, `appScope`. It is never provided to views.
- **Feature dependency (`TodoDependency`, `ShareDependency`):** one class per feature, holding only the data sources (DAOs or repositories) that feature's hosts read. The app root provides each through its own CompositionLocal or environment entry, and hosts read only their own feature dependency.
- **App dependency (`AppDependency`):** the composition root. It builds the core dependency, each data source once, the app-scoped stores and every feature dependency. After the split, only the app root and non-view code read it, and it is no longer provided to the view tree: `LocalAppDependency` goes away on Android, and the Swift class no longer needs `@Observable`.

In the example below the todo app has grown a second feature, sharing a todo list with other people, and a signed-in session. Both features read the same `TodoRepository`.

/// tab | Android Kotlin

```kotlin title="di/AppDependency.kt"
// Process-wide resources shared by every feature; never provided to views
class CoreDependency(applicationContext: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)   // hosts the app scope: never cancelled
    val db = AppDatabase.build(applicationContext)                      // one database for every feature
    val api = TodoApi.create()
    val authApi = AuthApi.create()
}

// One class per feature: only the data sources its hosts read
class TodoDependency(val todoRepo: TodoRepository)
class ShareDependency(val shareRepo: ShareRepository, val todoRepo: TodoRepository)

// The composition root: builds each repository once and hands it to every feature that reads it
class AppDependency(applicationContext: Context) {
    private val core = CoreDependency(applicationContext)
    private val todoRepo = TodoRepository(core.db.todoDao(), core.api, core.appScope)   // must-complete writes run here

    val session = SessionStore(core.authApi)                            // an app-scoped store
    val todo = TodoDependency(todoRepo)
    val share = ShareDependency(ShareRepository(core.api, core.appScope), todoRepo)   // the same todoRepo

    init {
        core.appScope.launch { session.observe() }                      // hosts the app scope: started once, never cancelled
    }
}

// One local per feature dependency and per app-scoped store; LocalShareDependency is declared the same way
val LocalTodoDependency = staticCompositionLocalOf<TodoDependency> {
    error("TodoDependency not provided: provide it at the app root")
}
val LocalSessionStore = staticCompositionLocalOf<SessionStore> {
    error("SessionStore not provided: provide it at the app root")
}
```

`MainApplication` doesn't change: it still builds `AppDependency` once, lazily. `MainActivity` provides each feature dependency and app-scoped store instead of the whole class:

```kotlin title="MainActivity.kt"
// in MainActivity.onCreate: the only UI code that reads AppDependency
val appDependency = (application as MainApplication).appDependency

setContent {
    CompositionLocalProvider(
        LocalSessionStore provides appDependency.session,
        LocalTodoDependency provides appDependency.todo,
        LocalShareDependency provides appDependency.share,
    ) {
        RimsExampleTheme { /* unchanged */ }
    }
}
```

The todo flow's host reads only its own feature dependency:

```kotlin title="MainActivity.kt"
// was: val todoItemDao = LocalAppDependency.current.mockDatabaseDao
val todoRepo = LocalTodoDependency.current.todoRepo

val todoStore = retain { TodoStore(todoRepo) }
```
///

/// tab | iOS Swift

```swift title="di/AppDependency.swift"
// Process-wide resources shared by every feature; never provided to views
@MainActor
final class CoreDependency {
    let db = AppDatabase()                        // one database for every feature
    let api = TodoApi()
    let authApi = AuthApi()
}

// One class per feature: only the data sources its hosts read; ShareDependency is declared the same way
@MainActor @Observable          // @Observable only so .environment can carry it
final class TodoDependency {
    let todoRepo: TodoRepository
    init(todoRepo: TodoRepository) { self.todoRepo = todoRepo }
}

// The composition root: builds each repository once and hands it to every feature that reads it
@MainActor
final class AppDependency {
    let session: SessionStore                     // an app-scoped store
    let todo: TodoDependency
    let share: ShareDependency
    init() {
        let core = CoreDependency()
        let todoRepo = TodoRepository(db: core.db, api: core.api)
        session = SessionStore(authApi: core.authApi)
        todo = TodoDependency(todoRepo: todoRepo)
        share = ShareDependency(shareRepo: ShareRepository(api: core.api), todoRepo: todoRepo)   // the same todoRepo
        Task { [session] in await session.observe() }   // hosts the app scope: started once, never cancelled
    }
}
```

`RimsExampleApp` provides each feature dependency and app-scoped store instead of the whole class:

```swift title="RimsExampleApp.swift"
@main
struct RimsExampleApp: App {

    // the only UI code that reads AppDependency
    private let appDependency = AppDependency()

    var body: some Scene {
        WindowGroup {
            MainView()
                .environment(appDependency.session)
                .environment(appDependency.todo)
                .environment(appDependency.share)
        }
    }
}
```

The todo flow's host reads only its own feature dependency:

```swift title="MainView.swift"
struct MainView: View {

    // was: @Environment(AppDependency.self) private var appDependency
    @Environment(TodoDependency.self) private var todoDependency

    var body: some View {
        TodoNavigation(todoRepo: todoDependency.todoRepo)
    }
}
```
///

`TodoStoreProvider` changes the same way: it reads `TodoDependency` instead of `AppDependency`.

### Splitting rules

- **Build each data source once.** When two features read the same repository or DAO, `AppDependency` passes the same instance to both feature dependencies, as it does with `todoRepo`. Never build a repository, database or client in a composable, a view, a store or a `retain`: a second instance means a second cache and, with Room, a second database whose `Flow`s miss the first one's writes. `MockTodoDao` fails the same way: each instance notifies only its own observers, so a todo added through a second instance never reaches the screens observing the first.
- **Provide app-scoped stores on their own.** The session, feature flags and preferences each get their own CompositionLocal or environment entry at the root, like feature dependencies. A display-only screen reads them directly.
- **Keep one database.** Room needs one `@Database` class that lists every entity stored in a database file, so the database lives in `CoreDependency`. Features never see it: they read the DAOs or repositories that `AppDependency` hands them.
- **Split by lifetime as well as by feature.** Objects that live exactly as long as a signed-in user, such as a per-user database or repositories bound to a user id, go in a session dependency. The code that owns the session creates it at sign-in and closes it at sign-out, and the root provides it to the signed-in subtree. Its lifetime follows the session's data, never a back stack, a `retain` or a view.
- **Move wiring next to its feature when it grows.** When building a feature dependency takes more than a few lines, or needs helpers no other feature uses, move it into a function beside the feature, such as `fun shareDependency(core: CoreDependency, todoRepo: TodoRepository): ShareDependency`, and keep those helpers as locals there. `AppDependency` then reads as one line per feature.
- **Modules point one way.** The example app is a single `:app` module. In a multi-module build, each feature module owns its dependency class and its local, and only `:app` builds them. Feature modules never depend on `:app` or on another feature's dependency.

## Design notes

- **Static locals, no default.** Feature dependencies and app-scoped stores never change, so `staticCompositionLocalOf` avoids tracking reads, as `LocalAppDependency` and `LocalTodoStore` already do. They have no sensible default, so a missing provider fails immediately; SwiftUI's `@Environment(TodoDependency.self)` also crashes when nothing provided it.
- **The core dependency hosts the app scope.** On Android, `appScope` runs the must-complete writes of repositories and the process-long work `AppDependency` starts; nothing cancels it, because the app scope ends with the process. iOS needs no scope to hold, because a `Task { }` already outlives the code that starts it: repositories start one for each must-complete write, and the `AppDependency` initializer starts any process-long work of its app-scoped stores, once. These are the only places where work starts without a mount point to cancel it.
- **Previews and tests provide only what they read.** A preview provides the feature dependency its screen reads, built from fake repositories, plus any app-scoped store it uses: `CompositionLocalProvider(LocalTodoDependency provides TodoDependency(FakeTodoRepository()))` on Android, `.environment(TodoDependency(todoRepo: FakeTodoRepository()))` on iOS. Today the `MainView` preview provides a whole `AppDependency()`; after the split it provides only `TodoDependency`.
- **No dispatcher holder.** Nothing in the pattern needs an injectable set of dispatchers, so there is no `AppDispatchers` class. Stores run in their caller's coroutine, Room and Retrofit `suspend` functions are main-safe, and a test passes its own scope wherever `appScope` goes. The rare store or repository that moves work with `withContext` takes that one `CoroutineDispatcher` as a constructor parameter ([rule 2](../concepts/rules.md)).
- **Stores travel the same way, from their mount points.** Feature dependencies are provided at the root and each store by its host. Google's [CompositionLocal guidance](https://developer.android.com/develop/ui/compose/compositionlocal) warns against exposing one screen's ViewModel to every composable below it, so read stores only at screen and section boundaries and keep leaf composables plain (see [Screen boundaries](../concepts/store.md#screen-boundaries)).
- **Non-view code reads `AppDependency` directly.** WorkManager workers, services and notification handlers cannot see a CompositionLocal or the environment. On Android they get `AppDependency` from `MainApplication`; on iOS, from the object that builds it, such as `RimsExampleApp`, which can hand it to a `.backgroundTask` handler or an app delegate. Because store methods are `suspend` and `async` functions, these components can also call a store from their own coroutine or task, such as a `CoroutineWorker`'s `doWork()`, a `launch` on a `LifecycleService`'s `lifecycleScope` or a `.backgroundTask` closure.
- **DI libraries are optional.** Hilt or Koin on Android, swift-dependencies or Factory on iOS can build these classes; their components, modules and scopes map onto the same core, feature and session split. Koin already exposes its container through a CompositionLocal (`LocalKoinScope`).
