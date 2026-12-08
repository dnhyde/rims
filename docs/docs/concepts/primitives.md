---
icon: lucide/compass
---

# Primitives

Each RIMS concept maps to one API per platform, one native platform primitive.

!!! quote

    One primitive to rule them both.    
    :fontawesome-brands-android: + :fontawesome-brands-apple:

## Store, State, Derived Values and Actions

`Store`
: A **store** is a plain class holding observable state, derived values and methods (actions) for one job (your business logic).

<div class="equal-cols" markdown>

| Android (Compose) | iOS (SwiftUI) |
| --- | --- |
| A class holding immutable values in read-only `mutableStateOf` properties, whose `suspend` methods run in the caller's (coroutine) scope `LaunchedEffect`.| A `@MainActor @Observable` class holding immutable values in `private(set)` properties, whose `async` methods run in the caller's task. |

</div>

`State`
: A **state** is a set of read-only observable properties. Each property holds one immutable value, and only the store's methods replace it. One property per piece of state that is read on its own.


<div class="equal-cols" markdown>

| Android (Compose) | iOS (SwiftUI) |
| --- | --- |
|  A `data class` of `val`s with defaults in Kotlin. | An `Equatable` `struct` with defaults in Swift. |

</div>

`Derived values`
: A **derived value** is a value computed from state each time the value is read.


<div class="equal-cols" markdown>

| Android (Compose) | iOS (SwiftUI) |
| --- | --- |
|  A getter, or a function when it takes an argument, that reads state and returns the value. | A computed property, or a method when it takes an argument. |

</div>

`Actions`
: An **action** is an ordinary method that changes the state or a piece of state. Typically they perform asynchronous work before changing the state.


<div class="equal-cols" markdown>

| Android (Compose) | iOS (SwiftUI) |
| --- | --- |
|  A `suspend` method runs inside its caller's coroutine, so a store needs no scope of its own. | An `async` method runs inside its caller's task. |

</div>

## Dependency wiring

Stores get their dependencies injected in their constructors (tests pass in fakes). However some dependencies need wiring at the application start. The app-wide dependencies must be injected at the composition root.

!!! tip

    Start simple with a single "service locator" and then move the wiring next to its feature when the app grows. 

`App dependencies`

:   Wires dependencies that are tied to the application once at the application start. For example, the context for a database (database is created once and is app-wide). 


<div class="equal-cols" markdown>

| Android (Compose) | iOS (SwiftUI) |
| --- | --- |
|  An `AppDependency` created in Application; the composition root provides it, through a CompositionLocal. |  An `AppDependency` created in the App struct; the root view provides it, with `.environment`. |

</div>



## Shared terminology

A parallel between RIMS terminology and Pinia and Vue.js terminology can help understand how RIMS maps for mobile development the established terminologies for frontend development.


<div class="equal-cols" markdown>

| Primitive | RIMS | Pinia | Vue |
| --- | --- | --- | --- |
| Store | [RIMS store](store.md)  | [Pinia store](https://pinia.vuejs.org/core-concepts/) | [Vue state management](https://vuejs.org/guide/scaling-up/state-management.html) |
| State | [RIMS state](state.md)  | [Pinia state](https://pinia.vuejs.org/core-concepts/state.html)  | [Vue reactive state](https://vuejs.org/guide/essentials/reactivity-fundamentals.html#declaring-reactive-state-1)|
| Derived Values | [RIMS derived values](derived_values.md)  | [Pinia getters](https://pinia.vuejs.org/core-concepts/getters.html) | [Vue computed properties](https://vuejs.org/guide/essentials/computed.html)|
| Actions | [RIMS actions](actions.md)  | [Pinia actions](https://pinia.vuejs.org/core-concepts/actions.html)  | [Vue methods for event handling](https://vuejs.org/guide/essentials/event-handling.html)|

</div>
