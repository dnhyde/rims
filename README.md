<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/docs/assets/brand/rims-banner-dark.svg">
  <img alt="RIMS: Reactive Injected Mounted Stores" src="docs/docs/assets/brand/rims-banner-light.svg">
</picture>

**RIMS, Reactive Injected Mounted Stores,** is a set of conventions for building native-first mobile apps. One mental model, two native apps: Android in Kotlin with Jetpack Compose, iOS in Swift with SwiftUI. RIMS uses only primitives that exist, with the same meaning, on both platforms, so a Kotlin store and its Swift twin read almost line for line the same. It is a set of conventions, not a library (yet), and needs no third-party framework.

| | What it means | Android (Compose) | iOS (SwiftUI) |
| --- | --- | --- | --- |
| **R**eactive | Views redraw when a store's state changes | `mutableStateOf` | `@Observable` |
| **I**njected | Views get stores from the tree; stores get their dependencies through constructors | `CompositionLocalProvider` and `LocalStore.current` | `.environment` and `@Environment` |
| **M**ounted | Where a store is mounted decides how long it and its work live | `retain`, with the work in `LaunchedEffect` | `@State`, with the work in `.task` |
| **S**tores | State, derived values and methods for one job | A plain class with read-only state and `suspend` methods | A `@MainActor @Observable` class with `private(set)` state and `async` methods |

Stores follow [Pinia](https://pinia.vuejs.org/): immutable state values, derived values and plain methods that replace them, with no reducers or action types.

## What's in this repository

- [`docs/`](docs/): the documentation site, built with [Zensical](https://zensical.org/). Its code samples come from the two example apps.
- [`android/`](android/): an example todo app in Kotlin and Jetpack Compose.
- [`ios/`](ios/): the same app in Swift and SwiftUI, file for file.

To read the docs locally, run them with [uv](https://docs.astral.sh/uv/):

```sh
cd docs
uv run zensical serve
```

## License

[Apache 2.0](LICENSE)
