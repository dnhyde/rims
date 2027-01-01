# Contributing to RIMS

RIMS is a set of conventions: no compiler or lint rule checks them, so reviewers do. When a pull request changes `android/` or `ios/`, copy the checklist below into its description and tick each line, or write "n/a".

The checklist is only a reminder. The rules are explained in the [7 golden rules](https://dnhyde.github.io/rims/concepts/rules/), and that page wins if the two disagree.

## Checklist

**The mount.** For every store you add or move, its host or provider:

- [ ] **creates** the store, in `retain` on Android and `@State` on iOS
- [ ] **runs** its long-running work, such as `observe()`, in `LaunchedEffect` or `.task` (forgetting this gives no error)
- [ ] **provides** it to its readers, with a CompositionLocal or `.environment`

**The seven rules**

1. [ ] Each store has exactly one mount point, where its readers live
2. [ ] Stores get their dependencies through the constructor, never from a CompositionLocal or the environment
3. [ ] Only screens and sections read stores; leaves take values and callbacks
4. [ ] State is immutable and read-only from outside; changes go through the store's methods
5. [ ] Stores expose `suspend` or `async` methods, and never start a coroutine or a `Task`
6. [ ] Each store has the smallest scope that covers every reader
7. [ ] Conditions, filtering, formatting and validation are in the store, not in views

**Both apps**

- [ ] `android/` and `ios/` change together, with the same names, or the description says why not
- [ ] New store logic has the same test cases on both platforms, and a new provider has [its own tests](https://dnhyde.github.io/rims/in_depth/testing/#providers)
- [ ] The `--8<--` markers still surround the code the docs show

App-scoped stores are mounted differently: `AppDependency` creates and runs them, and the app root provides them. See [Dependency classes](https://dnhyde.github.io/rims/in_depth/dependency_classes/).

## Run the tests

Android, from `android/`, with an emulator or a device connected:

```sh
./gradlew testDebugUnitTest connectedDebugAndroidTest
```

iOS, from `ios/`, with the name of a simulator you have installed:

```sh
xcodebuild test -project RimsExample.xcodeproj -scheme RimsExample -destination 'platform=iOS Simulator,name=iPhone 18 Pro'
```

To preview the docs, see the [README](README.md#whats-in-this-repository).
