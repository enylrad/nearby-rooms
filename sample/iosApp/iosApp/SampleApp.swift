import Sample
import SwiftUI

@main
struct SampleApp: App {
    var body: some Scene {
        WindowGroup {
            SharedScreens().ignoresSafeArea()
        }
    }
}

/// The screens of the sample, which Kotlin draws. They keep clear of the edges and of the keyboard by themselves.
private struct SharedScreens: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.mainViewController()
    }

    func updateUIViewController(_ screens: UIViewController, context: Context) {}
}
