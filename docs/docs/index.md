---
icon: lucide/loader-pinwheel
---

![RIMS: Reactive Injected Mounted Stores](assets/brand/rims-banner-light.svg#only-light)
![RIMS: Reactive Injected Mounted Stores](assets/brand/rims-banner-dark.svg#only-dark)

# What is RIMS?

RIMS - Reactive Injected Mounted Stores, is a set of conventions to develop native-first mobile applications. One mental model, two native apps - Android Kotlin and iOS Swift.

!!! note

    RIMS is a set of conventions - not a library (yet).


## Why RIMS?

RIMS guarantees the same logic can be implemented in both Android and iOS. It guides you in choosing platform and language primitives that are equivalent.

RIMS is for teams shipping two native apps with one architecture that both halves can review, without sharing code through multiplatform solutions that may fall behind native updates. 

!!! info

    RIMS uses only primitives that exist, with the same meaning, on both platforms.


## What does RIMS stand for?

| What it means | Android (Compose) | iOS (SwiftUI) |
|----------|----------|----------|
| R - Reactive: views redraw when an observed "state" property of a store changes. | snapshot state `mutableStateOf` | Observation `@Observable` |
| I - Injected: views get stores from the tree; stores get dependencies through constructors. | `CompositionLocalProvider`  and `LocalStore.current` | `.environment` and `@Environment` |
| M - Mounted: where a store is mounted decides how long it and its work live.  | `retain` + store's work runs in host's `LaunchedEffect` | `@State` + store's work awaited in `.task` |
| S - Stores: expose state properties and methods for one job (not a [screen state](https://developer.android.com/topic/architecture/ui-layer/stateholders)). | Plain Kotlin class with `suspend` methods and `mutableStateOf` flows | `@MainActor` `@Observable` class |


## RIMS principles

* [x] **One mental model, two native apps.** A Kotlin store and its Swift twin read almost line for line the same.
* [x] **Explicit lifetimes.** Every store belongs to the app, a navigation flow, one screen or one component, and is released together with it. 
* [x] **Host-owned work.** Stores never start work. They expose `suspend` methods on Android and `async` methods on iOS. The host calls them from `LaunchedEffect` or `.task`, and the mount point cancels the work when it goes away. The lifetime plumbing lives in the hosts.
* [x] **Injection by placement.** Where a store is mounted decides who can read it: the host's subtree receives it through a `CompositionLocal` or the `environment`. Stores still get their own dependencies through constructors, so tests pass in fakes.
* [x] **No third-party framework.** Built on Compose snapshot state and `retain`, and on SwiftUI's `async` and `@Observable` + `@State`.
* [x] **Pinia-style stores.** Immutable state values, derived values and plain methods that replace them. No reducers or action types. Inspired by [Pinia](https://pinia.vuejs.org/) state management system.


## RIMS versus existing approaches

A similar architecture framework is [Uber RIBs](https://github.com/uber/ribs). RIMS differs from RIBs since it re-uses the platform primitives without the need for an abstraction layer. Developers don't need to learn a new pattern with a steep learning curve.

| Approach | What it gives you | Cost when building two native apps |
| --- | --- | --- |
| Reducers ([MVI](https://orbit-mvi.org/), [TCA](https://www.pointfree.co/collections/composable-architecture)) | One auditable path for every change; exhaustive tests | More ceremony per feature; the libraries differ per platform |
| Jetpack ViewModel + `StateFlow` ([MVVM](https://developer.android.com/topic/architecture))| Google's default; survives rotation; Hilt and `SavedStateHandle` integration | No iOS counterpart, so the two apps drift apart |
| Shared code ([Kotlin Multiplatform](https://kotlinlang.org/multiplatform/)) | One implementation of the logic | Kotlin running on iOS, consumed from Swift through bridges |
| Composable presenters ([Circuit](https://slackhq.github.io/circuit/)) | Structure enforced by a framework; navigation, retained state and DI wiring included | Kotlin only, so the iOS app needs Kotlin Multiplatform or a different architecture |
| Reactive Injected Mounted Stores (RIMS) | The same store shape on both platforms, no framework | Fewer guard rails; lifetimes are wired per platform, once, in the hosts |

!!! note

    **Rotation is not process death**: `retain` and `@State` keep a store only while the app's process is running. When the system kills the app in the background, the store and its state are gone, like a ViewModel's state that isn't in `SavedStateHandle`. When the user comes back, the mount creates a new store and `observe()` loads the data again. Persist what can't be reloaded, such as a draft (see **Persisted state** in the [cheat sheet](cheatsheet.md)).
