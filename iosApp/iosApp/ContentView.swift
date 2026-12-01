import UIKit
import SwiftUI
import ComposeApp

struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        #if DEBUG
        let arguments = ProcessInfo.processInfo.arguments
        let testing = arguments.contains("--ui-testing")
        func value(_ prefix: String) -> String? {
            testing ? arguments.first { $0.hasPrefix(prefix) }.map { String($0.dropFirst(prefix.count)) } : nil
        }
        return MainViewControllerKt.MainViewController(startLesson: value("--ui-lesson="), startPage: value("--ui-page="), uiTesting: testing)
        #else
        return MainViewControllerKt.MainViewController(startLesson: nil, startPage: nil, uiTesting: false)
        #endif
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}

struct ContentView: View {
    var body: some View {
        ComposeView()
            // Compose's safeDrawingPadding owns safe areas and keyboard insets.
            // The controller itself must reach screen edges for native edge gestures.
            .ignoresSafeArea()
    }
}



