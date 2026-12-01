import SwiftUI
import ComposeApp
import FirebaseCore
import FirebaseAnalytics

private final class FirebaseSink: NSObject, AnalyticsSink {
    func configure(enabled: Bool) {
        FirebaseAnalytics.Analytics.setConsent([.adStorage: .denied, .adUserData: .denied, .adPersonalization: .denied])
        FirebaseAnalytics.Analytics.setAnalyticsCollectionEnabled(enabled)
        #if DEBUG
        FirebaseAnalytics.Analytics.setUserProperty("debug", forName: "build_type")
        #else
        FirebaseAnalytics.Analytics.setUserProperty("release", forName: "build_type")
        #endif
    }
    func log(name: String, strings: [String: String], integers: [String: KotlinLong]) {
        var parameters: [String: Any] = strings
        integers.forEach { parameters[$0.key] = NSNumber(value: $0.value.int64Value) }
        FirebaseAnalytics.Analytics.logEvent(name, parameters: parameters)
    }
    func property(name: String, value: String) {
        FirebaseAnalytics.Analytics.setUserProperty(value, forName: name)
    }
}

@main
struct iOSApp: App {
    init() {
        #if DEBUG
        let arguments = ProcessInfo.processInfo.arguments
        if arguments.contains("--ui-testing") {
            if arguments.contains("--reset-state"), let bundle = Bundle.main.bundleIdentifier {
                UserDefaults.standard.removePersistentDomain(forName: bundle)
            }
            UserDefaults.standard.set("false", forKey: "analyticsEnabled")
        }
        #endif
        Localization.shared.install(factory: SystemLocalizerFactory())
        #if DEBUG
        if ProcessInfo.processInfo.arguments.contains("--check-localization") {
            let result: String
            do { result = try SystemLocalizerFactory.resourceDiagnostics() }
            catch { result = "FAIL: \(error)" }
            try? result.write(toFile: NSTemporaryDirectory() + "localization-check.txt", atomically: true, encoding: .utf8)
        }
        #endif
        FirebaseApp.configure()
        ComposeApp.Analytics.shared.bootstrap(sink: FirebaseSink())
    }
    var body: some Scene {
        WindowGroup {
            ContentView()
                .onOpenURL { url in
                    MainViewControllerKt.receiveParkingLink(url: url.absoluteString)
                }
        }
    }
}
