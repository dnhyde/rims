import SwiftUI
import Testing
import UIKit
@testable import RimsExample

/// Covers the wiring that ``TodoStoreTests`` can't: the real ``TodoStoreProvider`` is the host, and the test only
/// reads the store from the tree. Together the tests fail when any of the three steps of the mount is missing.
@MainActor
struct TodoStoreProviderTests {

    private let appDependency = AppDependency()

    // What the content read the last time it was drawn
    private let reading = Reading()

    // --8<-- [start:test-provider]
    @Test func providerRunsTheStoreItProvides() async throws {
        let window = try mountProvider()
        defer { window.isHidden = true }

        try await waitUntil { reading.todoStore?.todoList == .loaded(MockTodoDao.mockTodos) }
        #expect(reading.todoStore?.todoList == .loaded(MockTodoDao.mockTodos))
    }

    @Test func providerKeepsTheStore() async throws {
        let window = try mountProvider()
        defer { window.isHidden = true }
        try await waitUntil { reading.todoStore != nil }
        let firstStore = try #require(reading.todoStore)

        // The twin of a rotation on Android: a redrawn host runs the provider's init again, which builds another store.
        // `@State` keeps the first one
        (window.rootViewController as? UIHostingController)?.rootView = host(redraw: 1)
        try await waitUntil { reading.drawn == 1 }

        #expect(reading.drawn == 1)
        #expect(reading.todoStore === firstStore)
    }
    // --8<-- [end:test-provider]

    private func host(redraw: Int) -> Host {
        Host(appDependency: appDependency, reading: reading, redraw: redraw)
    }

    // --8<-- [start:test-provider-mount]
    /// SwiftUI runs `.task` only for a view that is on screen, so the provider needs a window. Hide it to unmount.
    private func mountProvider() throws -> UIWindow {
        let scene = try #require(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        let window = UIWindow(windowScene: scene)
        window.rootViewController = UIHostingController(rootView: host(redraw: 0))
        window.isHidden = false
        return window
    }
    // --8<-- [end:test-provider-mount]
}

@MainActor
private final class Reading {
    var todoStore: TodoStore?
    var drawn = -1
}

private struct Host: View {
    let appDependency: AppDependency
    let reading: Reading
    let redraw: Int

    var body: some View {
        TodoStoreProvider { StoreReader(reading: reading, redraw: redraw) }
            .environment(appDependency)
    }
}

/// Reads the store as a boundary does, and hands it to the test. A boundary's `@Environment` isn't optional: here it is,
/// so a store that nobody provided fails the test instead of crashing the whole run.
private struct StoreReader: View {
    @Environment(TodoStore.self) private var todoStore: TodoStore?

    let reading: Reading
    let redraw: Int

    var body: some View {
        let _ = record()
        Color.clear
    }

    private func record() {
        reading.todoStore = todoStore
        reading.drawn = redraw
    }
}
