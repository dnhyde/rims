import SwiftUI

/// The iOS twin of `MainApplication`, which builds the app-wide dependencies,
/// and of `MainActivity`, which provides them to the root of the view tree.
@main
struct RimsExampleApp: App {

    // Initialize app-wide dependencies, once at app start
    private let appDependency = AppDependency()

    var body: some Scene {
        WindowGroup {
            // Provide app-wide dependencies
            MainView()
                .environment(appDependency)
        }

    }
}
