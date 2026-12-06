---
icon: lucide/lollipop
---

# Cheat sheet

The same idea under three names, for readers coming from Vue and Pinia.

| Concept | Vue and Pinia | Compose | SwiftUI |
| --- | --- | --- | --- |
| Store state | `state` | Read-only `mutableStateOf` properties, each holding an immutable value such as a `Loadable` | `private(set)` stored properties on an `@Observable` class, each holding a value type |
| Derived values | `getters` | Getter or function that returns the value (no `derivedStateOf` in stores), or `transform { }` for async sources (planned) | Computed property or method |
| Actions | `actions` | Methods | Methods |
| Batched update | `$patch` | One `state = state.copy(...)` write; `Snapshot.withMutableSnapshot { }` off the main thread | Automatic within one main-actor turn |
| Implicit delivery | `provide` / `inject` | `CompositionLocalProvider` / `LocalX.current` | `.environment()` / `@Environment` |
| A store using another store | `useOtherStore()` inside the store | Constructor parameter; the host reads the other store with `LocalX.current` | Init parameter; the host reads the other store with `@Environment` |
| Component-local state | `ref` in a component | `remember { mutableStateOf(...) }` | `@State` |
| Watch, in a view | `watch` in a component | `LaunchedEffect(key)` | `.onChange(of:initial:)`, `.task(id:)` |
| Watch, in a store | `watch` on a store | `snapshotFlow { }` | `Observations { }` |
| Who owns async work | Whoever awaits the action; nothing cancels it | The host's `LaunchedEffect`, calling the store's `suspend` method | The host's `.task`, awaiting the store's `async` method |
| Releasing a listener | `onScopeDispose` | `callbackFlow { … awaitClose { } }` | `AsyncStream` with `onTermination` |
| Persisted state | A persistence plugin | `rememberSaveable`, DataStore, Room | `@SceneStorage`, `@AppStorage`, SwiftData |
| Flow-scoped store | None built in | `retain` above `NavDisplay` | `@State` on the `NavigationStack` host |
| Screen-scoped store | None built in | `retain` in the entry, with the entry decorator | `@State` in the destination view |
