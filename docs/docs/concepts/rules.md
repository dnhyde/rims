---
icon: lucide/spotlight
---

# Recommendations

## 7 golden rules to make RIMS work

Seven rules keep the two apps aligned:

1. **Mount each store where its readers live.** The lifetime host creates the store, runs its long-running work, such as `observe()`, and provides it to the subtree that reads it: `retain`, `LaunchedEffect` and a CompositionLocal on Android, `@State`, `.task` and `.environment` on iOS. Skip a step only when it doesn't apply: the store has no long-running work, or nothing below the host reads it. The mount point sets both the store's lifetime and its reach: the host's descendants, nobody else. Every store has exactly one mount point, written inline in the host or as a provider (see [Ways to mount stores](../in_depth/mount_points.md)).
2. **Stores receive their own dependencies through constructors.** The host reads data sources (a DAO or a repository) from its dependency class and stores from enclosing mounts, then passes them to the new store (see [Composing stores](../in_depth/composing_stores.md)). On Android a store that moves work with `withContext` also takes that `CoroutineDispatcher` from the host; it never takes a `CoroutineScope`. Stores never read a CompositionLocal or the environment themselves.
3. **Read stores at boundaries, keep leaves plain.** Screens and section composables read stores from the local composition or the environment. Reusable leaf components take values and callbacks, so they render in previews and other screens without a store.
4. **Views read state and call methods.** Each store exposes its state as read-only properties that hold immutable values, one per piece of state that is read on its own, with the same names and types on both platforms (see [State](state.md)). They are read-only from outside (`private set` in Kotlin, `private(set)` in Swift); changes go through the store's methods.
5. **The host owns the store's work.** Stores expose `suspend` methods in Kotlin and `async` methods in Swift, and the host calls them: in `LaunchedEffect` on Android, in `.task` on iOS. A store never launches a coroutine, holds a `CoroutineScope` or starts a `Task { }`.
6. **Use the smallest scope that covers every reader.** Hoist a store only when a second reader appears outside its current scope (see [Screen Boundaries](./store.md#screen-boundaries)).
7. **Keep logic out of views.** Views render state and forward events, with one store method per effect or action. Conditions on store state, filtering, sorting, formatting rules, validation and multi-step sequences belong in the store, as methods or derived values, so unit tests cover them.

A store's CompositionLocal or environment entry has no default, so reading a store nobody mounted fails immediately with a clear message. Forgetting to run a store's work gives no error: the store stays in its initial state, such as `NotLoaded`. Previews and tests mount stores built on fake data sources. On Android, declare the local with `staticCompositionLocalOf`: a mounted store's reference never changes, and reads of its properties are tracked through snapshot state anyway.
