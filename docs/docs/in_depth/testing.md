---
icon: lucide/test-tube-diagonal
---


# Testing

A RIMS ***test*** plays the host: it builds a store on a fake data source, runs the store's methods and compares its state with the value it expects. Most tests are plain unit tests that need no emulator, no simulator and no mocking library.

!!! info

    A RIMS store ***is tested like a plain class***: a test builds it with its constructor.

    It differs from [Pinia testing](https://pinia.vuejs.org/cookbook/testing.html), where every test creates a fresh `pinia` instance, and component tests install `@pinia/testing` to stub actions and set the initial state.

    The difference is intended by design: a store receives its dependencies through its constructor ([rule 2](../concepts/rules.md)) and its caller runs its work ([rule 5](../concepts/rules.md)), so a test needs nothing that a plain class doesn't.

A test takes care of three things, the same way on both platforms:

- **A fresh store on a fresh fake.** Every test builds its own, so no test sees what another one wrote.
- **The store's work.** Store methods run in their caller's coroutine or task, so the test is the host: it starts them, lets them run and cancels them.
- **The mount point**, in UI tests only. A screen boundary reads its store from the tree, so the test builds the store, runs its work and provides it, as a host does.


## Where each kind of test goes

| What | Android | iOS | How many |
| --- | --- | --- | --- |
| Store logic: state, derived values, actions, restarts | JVM unit test in `app/src/test` | Swift Testing in `RimsExampleTests` | Most of the suite |
| Leaf components | Preview, or a Compose UI test that passes values | `#Preview` that passes values | Where rendering has branches |
| Screen boundaries | Compose UI test with the store mounted on a fake | `#Preview` with the store mounted on a fake | A few |
| The mount, in a provider | Compose UI test of the provider | Swift Testing, with the provider in a `UIHostingController` | Two per provider |
| Whole flows | Compose UI test of the Activity | XCUITest | A few |
| A real data source | Instrumented test on an in-memory Room database | Unit test on an in-memory database | One per promise a fake copies |


## Unit testing a store

The tests below are from `TodoStoreTest` on Android and its twin `TodoStoreTests` on iOS. They cover the `TodoStore` from [Store](../concepts/store.md), built on the example's `MockTodoDao`: an in-memory fake that answers after one second, like a slow database.

### A fresh store per test

Build the store and its data source in every test. Pinia does it with `setActivePinia(createPinia())` in `beforeEach`. A RIMS test needs only a property: JUnit and Swift Testing both create a new instance of the test class for every test.

/// tab | Android Kotlin

```kotlin title="store/TodoStoreTest.kt"
--8<-- "android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt:test-setup"

    ...
}
```
{{ source("android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt", "test-setup") }}

Store tests live in `app/src/test` and need `kotlinx-coroutines-test` next to JUnit:

```kotlin title="app/build.gradle.kts"
testImplementation(libs.junit)
testImplementation(libs.kotlinx.coroutines.test)
```

Snapshot state works in a JVM test without a composition: the test reads `todoStore.todoList` like any property. Run the suite with `./gradlew :app:testDebugUnitTest`.
///

/// tab | iOS Swift

```swift title="RimsExampleTests/TodoStoreTests.swift"
--8<-- "ios/RimsExampleTests/TodoStoreTests.swift:test-setup"

    ...
}
```
{{ source("ios/RimsExampleTests/TodoStoreTests.swift", "test-setup") }}

The suite is `@MainActor`, like the store, so the test reads the store's state and starts its work on the main actor, as a view does. Run it from Xcode, or with `xcodebuild test -scheme RimsExample -destination 'platform=iOS Simulator,name=iPhone 18 Pro'`.
///

!!! warning

    Keep a fake's data in the instance. A fake that keeps its rows in a `companion object` or a `static var` carries one test's writes into the next. `MockTodoDao` keeps its list in an instance property on both platforms. Only the seed data, `MOCK_TODO` and `mockTodos`, is shared, and it is immutable.

### Initial state

Building a store does no work ([rule 5](../concepts/rules.md)), so the first test needs no coroutine and no task:

/// tab | Android Kotlin

```kotlin title="store/TodoStoreTest.kt"
--8<-- "android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt:test-initial-state"
```
{{ source("android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt", "test-initial-state") }}
///

/// tab | iOS Swift

```swift title="RimsExampleTests/TodoStoreTests.swift"
--8<-- "ios/RimsExampleTests/TodoStoreTests.swift:test-initial-state"
```
{{ source("ios/RimsExampleTests/TodoStoreTests.swift", "test-initial-state") }}
///

A test can't write state either: it is read-only outside the store ([rule 4](../concepts/rules.md)). Where Pinia's `createTestingPinia({ initialState })` patches a store, a RIMS test puts the data in the fake and calls the store's methods until the store holds the state it needs.

### Run the store's work

A store never starts its own work, so the test is the host: it starts a method, lets it run and cancels it, as `LaunchedEffect` and `.task` do. `observe()` never returns on its own, so the test keeps the job or the task that runs it and cancels it before the test ends.

/// tab | Android Kotlin

```kotlin title="store/TodoStoreTest.kt"
--8<-- "android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt:test-observe"
```
{{ source("android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt", "test-observe") }}

`launch { todoStore.observe() }`
: Starts `observe()` in a coroutine of the test, the way `LaunchedEffect` does. `runTest` runs it on virtual time, and nothing runs until the test lets it.

`runCurrent()`
: Runs `observe()` until it suspends: it has switched to `Loading` and waits for the DAO.

`advanceUntilIdle()`
: Runs everything that is scheduled. The DAO's one-second latency passes instantly on virtual time, and `observe()` suspends again, waiting for the next emission.

`host.cancel()`
: Cancels the work, as Compose does when the host leaves the composition. `runTest` waits for every coroutine the test launched, so a host left running fails the test after a timeout.

!!! tip

    `backgroundScope.launch { }` cancels the host for you when the test ends, but `advanceUntilIdle()` doesn't run work launched there. Move that work forward with `runCurrent()` and `advanceTimeBy()` instead.
///

/// tab | iOS Swift

```swift title="RimsExampleTests/TodoStoreTests.swift"
--8<-- "ios/RimsExampleTests/TodoStoreTests.swift:test-observe"
```
{{ source("ios/RimsExampleTests/TodoStoreTests.swift", "test-observe") }}

`Task { await todoStore.observe() }`
: Starts `observe()` in a task the test owns, the way `.task` does. The task inherits the suite's main actor, so it runs next to the test.

`defer { host.cancel() }`
: Cancels the work when the test ends, as SwiftUI does when the view goes away.

`waitUntil { … }`
: Swift has no virtual time, so the test waits for the state instead. The DAO's one-second latency is real.

`#expect`
: Follows every `waitUntil` with the same condition. When the state never arrives, `waitUntil` gives up after its timeout and `#expect` fails, printing the actual value.

`waitUntil` is a small helper in the test target. It checks the condition every 10 ms and gives up after five seconds, so a wrong expectation fails instead of hanging:

```swift title="RimsExampleTests/TodoStoreTests.swift"
--8<-- "ios/RimsExampleTests/TodoStoreTests.swift:wait-until"
```
{{ source("ios/RimsExampleTests/TodoStoreTests.swift", "wait-until") }}
///

### Actions

An action is called like any method. Pinia stubs actions in component tests; a store test runs them for real, on the fake: that is what it is for. Two tests cover `addTodo`: the busy flag it sets while it saves, and the clone that `observe()` then delivers to `todoList`.

/// tab | Android Kotlin

```kotlin title="store/TodoStoreTest.kt"
--8<-- "android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt:test-add-todo"

--8<-- "android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt:test-follows"
```
{{ source("android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt", "test-add-todo", "test-follows") }}

A one-shot method can also be called straight from the test body, as `observe_followsNewTodos` does: `runTest` skips its `delay` on virtual time.
///

/// tab | iOS Swift

```swift title="RimsExampleTests/TodoStoreTests.swift"
--8<-- "ios/RimsExampleTests/TodoStoreTests.swift:test-add-todo"

--8<-- "ios/RimsExampleTests/TodoStoreTests.swift:test-follows"
```
{{ source("ios/RimsExampleTests/TodoStoreTests.swift", "test-add-todo", "test-follows") }}

A one-shot method can also be awaited straight from the test, as `observeFollowsNewTodos` does.
///

`isAddingTodo(id)` is a derived value of `addingTodoIds`, so the test reads the flag the way `TodoDetail` does.

### Cancellation and restart

A store outlives the work its host runs, so its methods are written to be cancelled and called again (see [Restarts are part of the contract](../concepts/actions.md#restarts-are-part-of-the-contract)). The test cancels the job or the task the way the platform does, then checks that the store is ready for the next call. Two cases are worth a test in every store.

First, a restart keeps what is already loaded:

/// tab | Android Kotlin

```kotlin title="store/TodoStoreTest.kt"
--8<-- "android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt:test-restart"
```
{{ source("android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt", "test-restart") }}

The test does what a rotation does: Compose cancels the host's `LaunchedEffect`, the retained store survives, and the new composition calls `observe()` again. `cancelAndJoin()` waits for the cancelled coroutine to finish before the assertion.
///

/// tab | iOS Swift

```swift title="RimsExampleTests/TodoStoreTests.swift"
--8<-- "ios/RimsExampleTests/TodoStoreTests.swift:test-restart"
```
{{ source("ios/RimsExampleTests/TodoStoreTests.swift", "test-restart") }}

The test does what a covered screen does: SwiftUI cancels the screen's `.task` and runs it again when the screen returns. `await firstHost.value` waits for the cancelled task to finish, and `Task.yield()` lets the second host start.

!!! note

    `MockTodoDao` hands out a new stream on every `observeAllTodos()` call. A Swift stream has one consumer and ends when that consumer's task is cancelled, so a fake that returned one shared stream would give the restarted `observe()` nothing to read.
///

Second, a cancelled action leaves no busy flag behind, because the store resets it in `finally` or `defer`:

/// tab | Android Kotlin

```kotlin title="store/TodoStoreTest.kt"
--8<-- "android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt:test-add-todo-cancelled"
```
{{ source("android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt", "test-add-todo-cancelled") }}
///

/// tab | iOS Swift

```swift title="RimsExampleTests/TodoStoreTests.swift"
--8<-- "ios/RimsExampleTests/TodoStoreTests.swift:test-add-todo-cancelled"
```
{{ source("ios/RimsExampleTests/TodoStoreTests.swift", "test-add-todo-cancelled") }}

The clone button's `Task` isn't cancelled when the screen closes, but the same `defer` covers a failed save and a call made from `.task(id:)`.
///

### Failures

`MockTodoDao` takes a `failure` that every call throws after its latency, so a test can build a store whose data source fails. `TodoError` compares by content on both platforms, so each test compares the whole value it expects:

/// tab | Android Kotlin

```kotlin title="store/TodoStoreTest.kt"
--8<-- "android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt:test-failed"
```
{{ source("android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt", "test-failed") }}
///

/// tab | iOS Swift

```swift title="RimsExampleTests/TodoStoreTests.swift"
--8<-- "ios/RimsExampleTests/TodoStoreTests.swift:test-failed"
```
{{ source("ios/RimsExampleTests/TodoStoreTests.swift", "test-failed") }}

`DiskFull` is an empty `Error` struct declared in the test target.
///

### Derived values

A derived value is a plain function of state (see [Derived values](../concepts/derived_values.md)), so the test brings the store into a state and calls it. Pinia tests can overwrite a getter (`counter.double = 3`). A RIMS derived value can't be written and needs no mock: the fake provides its inputs.

/// tab | Android Kotlin

```kotlin title="store/TodoStoreTest.kt"
--8<-- "android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt:test-derived"
```
{{ source("android/app/src/test/java/io/rims/rimsexample/store/TodoStoreTest.kt", "test-derived") }}
///

/// tab | iOS Swift

```swift title="RimsExampleTests/TodoStoreTests.swift"
--8<-- "ios/RimsExampleTests/TodoStoreTests.swift:test-derived"
```
{{ source("ios/RimsExampleTests/TodoStoreTests.swift", "test-derived") }}
///

### Cases `TodoStore` doesn't have

- **A store that takes a dispatcher (Android).** Pass `StandardTestDispatcher(testScheduler)` for the constructor parameter, so the work it moves with `withContext` runs on the test's virtual time.
- **A store that uses `snapshotFlow` (Android).** Nothing applies global snapshot writes in a JVM test. Call `Snapshot.sendApplyNotifications()` after writing, or write inside `Snapshot.withMutableSnapshot { }`.
- **A store that uses `Observations` (iOS).** It delivers the latest value at a suspension point and doesn't skip equal values, so wait for the state the test expects, never for a number of emissions.
- **A screen store with a grouped `state`.** Compare the whole object: `assertEquals(CartState(items = listOf(tea)), store.state)` in Kotlin, `#expect(store.state == CartState(items: [tea]))` in Swift.

### What to cover in every store

Both suites cover the same cases, one for one, so comparing the two lists is a quick check that the twins behave alike:

| Case | Kotlin, in `TodoStoreTest` | Swift, in `TodoStoreTests` |
| --- | --- | --- |
| The initial state | `startsNotLoaded` | `startsNotLoaded` |
| Loading until the first result, then loaded | `observe_isLoadingUntilTheDaoEmits` | `observeIsLoadingUntilTheDaoEmits` |
| An action's busy flag | `addTodo_flagsTheIdWhileSaving` | `addTodoFlagsTheIdWhileSaving` |
| Later changes are followed | `observe_followsNewTodos` | `observeFollowsNewTodos` |
| Restarted: the loaded state is kept | `observe_restarted_keepsTheTodos` | `observeRestartedKeepsTheTodos` |
| Cancelled: no busy flag left behind | `addTodo_cancelled_clearsTheFlag` | `addTodoCancelledClearsTheFlag` |
| A failed load | `observe_failed_reportsTheError` | `observeFailedReportsTheError` |
| A failed action reports its error | `addTodo_failed_reportsTheError` | `addTodoFailedReportsTheError` |
| A derived value before loading | `getTodo_failsUntilTheListLoads` | `getTodoFailsUntilTheListLoads` |
| A derived value, found and missing | `getTodo_readsTheLoadedList` | `getTodoReadsTheLoadedList` |


## Unit testing components

Pinia stubs every action in a component test by default, so the test checks the component without running the store's logic. RIMS gets the same split from [screen boundaries](../concepts/store.md#screen-boundaries): leaves take values and callbacks, so their tests need no store. Only the few boundaries need one, mounted on a fake.

### Leaves

A leaf is a function of its parameters, so a preview renders any of its states by passing values. `TodoDetail` previews its leaf while a clone is saving:

/// tab | Android Kotlin

```kotlin title="screens/TodoDetail.kt"
--8<-- "android/app/src/main/java/io/rims/rimsexample/screens/TodoDetail.kt:leaf-preview"
```
{{ source("android/app/src/main/java/io/rims/rimsexample/screens/TodoDetail.kt", "leaf-preview") }}

A Compose UI test does the same with assertions. A callback stands in for the store's action, like a Pinia stub that records its calls:

```kotlin
class TodoDetailContentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun cloneSendsTheTodo() {
        val todo = MockTodoDao.MOCK_TODO.first()
        var cloned: TodoItem? = null
        compose.setContent {
            TodoDetailContent(
                modifier = Modifier,
                identifier = todo.id,
                todo = Loadable.Loaded(todo),
                isAddingTodo = false,
                onAddTodoItem = { cloned = it },        // stands in for the store's addTodo
            )
        }

        compose.onNodeWithText("Clone todo").performClick()

        assertEquals(todo, cloned)
    }
}
```
///

/// tab | iOS Swift

```swift title="screens/TodoDetail.swift"
--8<-- "ios/RimsExample/screens/TodoDetail.swift:leaf-preview"
```
{{ source("ios/RimsExample/screens/TodoDetail.swift", "leaf-preview") }}

SwiftUI has no first-party way to find or tap what a view renders in a unit test, the job the Compose test rule does on Android. Previews take its place. A `UIHostingController` can still put a view on screen, which is enough to test [a provider](#providers): that test checks the store, not what is drawn.
///

### Boundaries

A boundary reads its store from the tree. Its test is the mount point: it builds the store on a fake, runs its work and provides it, as Pinia's `createTestingPinia()` does for a component test. The store's actions stay real: the fake already keeps them in memory.

/// tab | Android Kotlin

```kotlin
class HomeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun listsTheTodosOfTheMountedStore() {
        val todoStore = TodoStore(MockTodoDao())

        compose.setContent {
            LaunchedEffect(todoStore) { todoStore.observe() }                // the test is the mount point
            CompositionLocalProvider(LocalTodoStore provides todoStore) {
                Home(modifier = Modifier, onNavigateTodoDetail = {})
            }
        }

        compose.waitUntil(timeoutMillis = 5_000) { todoStore.todoList is Loadable.Loaded }
        compose.onNodeWithText("Water the plants").assertIsDisplayed()
    }
}
```

`MockTodoDao` sits in the app's main source set, so the app, the previews, the unit tests and the UI tests share one fake.
///

/// tab | iOS Swift

```swift
#Preview("Mounted store") {
    let todoStore = TodoStore(todoItemDao: MockTodoDao())
    NavigationStack {
        Home(onNavigateTodoDetail: { _ in })
    }
    .environment(todoStore)
    .task { await todoStore.observe() }      // the preview is the mount point
}
```

The preview does the three steps of a mount point: it builds the store on a fake, runs `observe()` in `.task` and provides the store with `.environment`.
///

!!! tip

    When the app and its tests or previews write the same mount, extract it into a provider (see [Ways to mount stores](mount_points.md#as-a-provider)). The three steps then travel together, and no test can provide a store and forget to run its work.


### Providers

A store test plays the host, so it can't notice a host that forgets one of the three steps. When the mount lives in a [provider](mount_points.md#as-a-provider), a test can mount the real one and only read the store from the tree, as a boundary does. Two tests cover the three steps:

| Case | Kotlin, in `TodoStoreProviderTest` | Swift, in `TodoStoreProviderTests` | Fails when |
| --- | --- | --- | --- |
| The provided store loads | `provider_runsTheStoreItProvides` | `providerRunsTheStoreItProvides` | The provider doesn't run `observe()`, or doesn't provide the store |
| The host is rebuilt: the store is kept | `provider_keepsTheStore` | `providerKeepsTheStore` | The provider doesn't create the store in `retain` or `@State` |

/// tab | Android Kotlin

```kotlin title="store/TodoStoreProviderTest.kt"
--8<-- "android/app/src/androidTest/java/io/rims/rimsexample/store/TodoStoreProviderTest.kt:test-provider"

--8<-- "android/app/src/androidTest/java/io/rims/rimsexample/store/TodoStoreProviderTest.kt:test-provider-mount"
```
{{ source("android/app/src/androidTest/java/io/rims/rimsexample/store/TodoStoreProviderTest.kt", "test-provider", "test-provider-mount") }}

`recreate()` rebuilds the Activity as a rotation does, so the second test also fails when the provider uses `remember` instead of `retain`. This is a Compose UI test: it lives in `app/src/androidTest` and needs an emulator or a device.
///

/// tab | iOS Swift

```swift title="RimsExampleTests/TodoStoreProviderTests.swift"
--8<-- "ios/RimsExampleTests/TodoStoreProviderTests.swift:test-provider"

--8<-- "ios/RimsExampleTests/TodoStoreProviderTests.swift:test-provider-mount"
```
{{ source("ios/RimsExampleTests/TodoStoreProviderTests.swift", "test-provider", "test-provider-mount") }}

`host(redraw:)` wraps a small view in `TodoStoreProvider`. That view reads the store from the environment and records it in `reading`. iOS doesn't rebuild the host on rotation, so the second test redraws it instead: SwiftUI runs the provider's `init` again, which [builds another store](mount_points.md#why-ios-needs-two-views), and `@State` must keep the first one.
///


## Testing a data source

A fake is only as good as the promise it copies. `MockTodoDao.observeAllTodos()` emits the whole list and emits again after every write, as a Room query does, and `observe_followsNewTodos` relies on that promise.

Once a real DAO replaces the mock, check that it keeps the same promises, one test per promise, on an in-memory database: an instrumented test on `Room.inMemoryDatabaseBuilder` on Android, a unit test on `ModelConfiguration(isStoredInMemoryOnly: true)` with SwiftData or on `DatabaseQueue()` with GRDB on iOS.

A repository is tested like a store, with a fake DAO and a fake API client. On Android, pass the test's scope where `appScope` goes (see [Dependency classes](dependency_classes.md#dao-first-repository-when-it-is-needed)).


## End-to-end tests

End-to-end tests need nothing from RIMS: they drive the whole app as a user does, with a Compose UI test of `MainActivity` on Android and an XCUITest on iOS. Hosts read their data sources from `AppDependency` ([rule 2](../concepts/rules.md)), so an `AppDependency` built on fakes runs the whole app on fake data, with no change to any store or view. The example app already runs on `MockTodoDao`.


## What you gain

* [x] **Speed.** Store tests run on the JVM or in a unit-test target, with no device. On Android the DAO's one-second latency passes on virtual time.
* [x] **Determinism.** The test decides when the store's work starts, runs and stops. No test sleeps for a fixed time: Kotlin tests run on virtual time, and Swift tests wait for the state they expect.
* [x] **Lifecycle bugs become unit tests.** A rotation or a covered screen is a cancelled job and a new call, so "the list flashes back to loading" is an ordinary assertion.
* [x] **Assertions that catch more.** Each state property holds one immutable value, so a test compares the whole value: a field the test forgot about still fails the check. A `Loadable` can't be loading and failed at once, so those combinations need no test.
* [x] **One fake for everything.** `MockTodoDao` behaves like a database: it emits again after every write. The app, the previews and the tests share it, and tests don't break when the store calls it in a different order.
* [x] **The same test list on both platforms.** A store and its twin have the same members, so their suites have the same cases.
* [x] **No test tooling to learn.** `runTest`, `launch` and `assertEquals` in Kotlin; `Task`, `await` and `#expect` in Swift.


## Compared with other architectures

The same store logic under three Android architectures:

| | RIMS store | ViewModel with `StateFlow` | Circuit presenter |
| --- | --- | --- | --- |
| How a test drives it | Calls a `suspend` method | Calls a method that launches on `viewModelScope` | Runs `present()` as a composition with `presenter.test { }` |
| How it reads state | Reads a property | Reads or collects a `StateFlow`, often with Turbine | `awaitItem()` on each emitted state |
| Setup | None | `Dispatchers.setMain` with a test dispatcher | The `circuit-test` artifact, built on Molecule and Turbine |

And under three iOS architectures:

| | RIMS store | View model that starts its own `Task { }` | TCA reducer |
| --- | --- | --- | --- |
| How a test drives it | Awaits an `async` method | Calls a method, then waits for a task it can't await | `await store.send(.action)` on a `TestStore` |
| How it reads state | Reads a property | Reads a property once the task has finished | Asserts each state change in the closure passed to `send` and `receive` |
| Setup | None | Polling or expectations | The Composable Architecture library, with dependencies overridden for the test |


## Limits

- **Assertions aren't exhaustive.** Nothing forces a test to check every state change, as TCA's `TestStore` does. Comparing whole values after each step gets close.
- **Store tests don't cover the wiring.** `retain`, `LaunchedEffect` and the provided local on Android, and `@State`, `.task` and `.environment` on iOS, are covered by [a provider test](#providers). An inline mount, like the one in the example app, has nothing to test on its own: only an end-to-end test or running the app covers it.
- **A fake can drift from the real data source.** Keep one test per promise the fake copies (see [Testing a data source](#testing-a-data-source)).
- **Swift has no virtual time.** The DAO's latency is real in Swift tests, so each test that loads takes about a second. `waitUntil` works because the store, the test and the stream's values all resume on the main actor. A store that hops to another actor for long work needs the test to await that work directly.
- **`runCurrent()` and `advanceUntilIdle()` are still experimental**, so the Kotlin test class opts in with `@OptIn(ExperimentalCoroutinesApi::class)`.
