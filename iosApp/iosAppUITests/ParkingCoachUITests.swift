import XCTest

final class ParkingCoachUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUpWithError() throws {
        continueAfterFailure = false
        XCUIDevice.shared.orientation = .portrait
    }

    private func launch(page: String? = nil, lesson: String? = nil, reset: Bool = true, language: String = "en") {
        app = XCUIApplication()
        app.launchArguments = ["--ui-testing", "-AppleLanguages", "(\(language))", "-AppleLocale", language, "-FIRDebugEnabled", "-FIRAnalyticsDebugEnabled"]
        if reset { app.launchArguments.append("--reset-state") }
        if let page { app.launchArguments.append("--ui-page=\(page)") }
        if let lesson { app.launchArguments.append("--ui-lesson=\(lesson)") }
        app.launch()
    }

    private func element(_ id: String) -> XCUIElement {
        app.descendants(matching: .any).matching(identifier: id).firstMatch
    }

    private func tap(_ id: String, file: StaticString = #filePath, line: UInt = #line) {
        let target = element(id)
        XCTAssertTrue(target.waitForExistence(timeout: 10), "Missing \(id)\n\(app.debugDescription)", file: file, line: line)
        target.tap()
    }

    private var copyAction: XCUIElement {
        app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", "Copy")).firstMatch
    }

    private func capture(_ name: String) {
        // Full-screen capture avoids XCTest's stale app crop immediately after rotation.
        let image = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        image.name = name; image.lifetime = .keepAlways; add(image)
        let tree = XCTAttachment(string: app.debugDescription)
        tree.name = "\(name)-accessibility"; tree.lifetime = .keepAlways; add(tree)
    }

    // Capture states independently so interrupted work can resume without rerunning
    // completed devices/locales. Run only one simulator at a time.
    func testStoreLearningScreenshots() throws {
        try requireStoreCapture()
        for language in ["en", "ru"] { captureStoreLearning(language: language) }
    }

    func testStoreRussianPhoneScreenshots() throws {
        try requireStoreCapture()
        captureStoreLearning(language: "ru")
    }

    func testStoreRemainingTabletScreenshots() throws {
        try requireStoreCapture()
        captureStoreLearning(language: "en", panels: [3, 4])
        captureStoreLearning(language: "ru")
    }

    private func requireStoreCapture() throws {
        try XCTSkipUnless(ProcessInfo.processInfo.environment["STORE_CAPTURE"] == "1",
            "Store capture is opt-in: set TEST_RUNNER_STORE_CAPTURE=1 and select one capture test.")
    }

    private func captureStoreLearning(language: String, panels: Set<Int> = [1, 2, 3, 4]) {
        func named(_ en: String, _ ru: String) -> XCUIElement {
            app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", language == "ru" ? ru : en)).firstMatch
        }
        func settleCapture(_ name: String) {
            RunLoop.current.run(until: Date(timeIntervalSinceNow: 0.6))
            capture("store-\(language)-" + name)
        }
        func fullRight() {
            let wheel = element("steering-wheel")
            XCTAssertTrue(wheel.waitForExistence(timeout: 10))
            // Resolve the wheel once; repeated semantic lookups are expensive while
            // Compose redraws. Coordinates still execute real steering gestures.
            let frame = wheel.frame
            let origin = app.coordinate(withNormalizedOffset: .zero)
            let start = origin.withOffset(CGVector(dx: frame.midX, dy: frame.minY + frame.height * 0.12))
            let end = origin.withOffset(CGVector(dx: frame.minX + frame.width * 0.88, dy: frame.midY))
            for _ in 0..<9 { start.press(forDuration: 0.05, thenDragTo: end) }
            XCTAssertEqual(wheel.value as? String, "540°")
        }
        if panels.contains(1) || panels.contains(2) {
            launch(lesson: "parallel", language: language)
            fullRight()
            element("pedal-go").press(forDuration: 2)
            XCTAssertFalse(element("demo-timeline").exists)
            if panels.contains(1) { settleCapture("01-trajectories") }
            if panels.contains(2) {
                element("pedal-go").press(forDuration: 4)
                named("Step hints", "Подсказки шагов").coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap()
                settleCapture("02-steps")
            }
        }
        if panels.contains(3) {
            launch(lesson: "first-move", language: language)
            fullRight()
            element("pedal-go").press(forDuration: 10)
            XCTAssertTrue(named("Rewind", "Откатить попытку").waitForExistence(timeout: 5), app.debugDescription)
            settleCapture("03-rewind")
        }
        if panels.contains(4) {
            launch(page: "custom", language: language)
            XCTAssertTrue(element("editor-save").waitForExistence(timeout: 10))
            settleCapture("04-your-spot")
        }
    }

    func testNavigationSettingsAndSafeArea() {
        launch()
        XCTAssertTrue(element("tab-learn").waitForExistence(timeout: 15))
        capture("journey")
        tap("tab-custom")
        XCTAssertTrue(element("editor-save").waitForExistence(timeout: 5))
        capture("editor")
        tap("tab-progress"); tap("app-settings")
        capture("settings")
        XCTAssertTrue(element("analytics-toggle").waitForExistence(timeout: 5), app.debugDescription)
        app.buttons["Done"].tap()
        tap("tab-learn")
        XCTAssertGreaterThan(element("app-settings").frame.minY, 20)
        XCTAssertLessThan(element("tab-learn").frame.maxY, app.frame.maxY)
    }

    func testSaveKeyboardPersistenceAndNativeShare() throws {
        guard #available(iOS 16.4, *) else { throw XCTSkip("XCUIApplication.open requires iOS 16.4") }
        launch(page: "custom")
        tap("editor-save")
        let name = element("parking-name")
        XCTAssertTrue(name.waitForExistence(timeout: 5)); name.tap()
        // Fresh simulators show Apple's first-use QuickPath explanation.
        if app.buttons["Continue"].waitForExistence(timeout: 2) { app.buttons["Continue"].tap() }
        let keyboard = app.keyboards.firstMatch
        XCTAssertTrue(keyboard.waitForExistence(timeout: 5))
        // Compose 1.7 exposes editable text as a synthetic button, so XCTest typeText
        // cannot discover native keyboard focus. Tap real keys instead (any keyboard language).
        for _ in 0..<name.label.count { keyboard.keys["delete"].firstMatch.tap() }
        // Use the active English/Russian alphabet directly: iPad has duplicate
        // numeric-mode keys that XCTest cannot address reliably by identifier.
        let letters = keyboard.keys["h"].exists ? ["h", "o", "m", "e"] : ["д", "о", "м"]
        let savedName = letters.joined()
        for letter in letters {
            let key = keyboard.keys[letter].firstMatch
            XCTAssertTrue(key.waitForExistence(timeout: 5))
            key.tap()
        }
        capture("save-with-keyboard")
        let save = element("parking-save-confirm")
        XCTAssertTrue(save.isHittable)
        if app.keyboards.firstMatch.exists {
            XCTAssertLessThanOrEqual(save.frame.maxY, app.keyboards.firstMatch.frame.minY + 1, "Keyboard covers Save")
        }
        keyboard.buttons["Done"].firstMatch.tap()
        let hiddenKeyboard = XCTNSPredicateExpectation(predicate: NSPredicate(format: "exists == false"), object: keyboard)
        XCTAssertEqual(XCTWaiter.wait(for: [hiddenKeyboard], timeout: 3), .completed, "Done should dismiss the keyboard")
        save.tap()
        tap("editor-library")
        XCTAssertTrue(app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", savedName)).firstMatch.waitForExistence(timeout: 5))
        capture("saved-library")
        tap("saved-close")
        app.terminate()
        launch(page: "custom", reset: false)
        tap("editor-library")
        tap("saved-share-1")
        XCTAssertTrue(element("parking-share-link").waitForExistence(timeout: 5))
        let sharedURL = try XCTUnwrap(URL(string: element("parking-share-link").label))
        XCTAssertEqual(sharedURL.scheme, "parkingcoach")
        tap("parking-share-system")
        capture("link-share-presented")
        XCTAssertTrue(copyAction.waitForExistence(timeout: 10), "Native share sheet did not open\n\(app.debugDescription)")
        capture("link-system-share")
        copyAction.tap()
        XCTAssertTrue(element("parking-share-close").waitForExistence(timeout: 5))
        tap("parking-share-close")
        tap("saved-close")
        app.open(sharedURL)
        XCTAssertTrue(element("parking-import-add").waitForExistence(timeout: 10))
        tap("parking-import-cancel")
        app.open(URL(string: "parkingcoach://p/not-valid")!)
        XCTAssertTrue(element("parking-import-add").waitForExistence(timeout: 10))
        XCTAssertFalse(element("parking-import-add").isEnabled)
        tap("parking-import-cancel")
        app.terminate()
        launch(reset: true)
        app.terminate()
        app.launchArguments.removeAll { $0 == "--reset-state" }
        app.open(sharedURL)
        XCTAssertTrue(element("parking-import-add").waitForExistence(timeout: 10))
        capture("cold-link-import")
        tap("parking-import-add")
        XCTAssertTrue(element("saved-practice-1").waitForExistence(timeout: 5))
    }

    func testRotationAndNativeBackGesture() {
        launch(lesson: "first-move")
        XCTAssertTrue(element("steering-wheel").waitForExistence(timeout: 15))
        XCUIDevice.shared.orientation = .landscapeLeft
        XCTAssertTrue(element("pedal-go").isHittable)
        capture("landscape-driving")
        let wheel = element("steering-wheel")
        let initialSteering = wheel.value as? String
        let wheelFrame = wheel.frame
        let screenOrigin = app.coordinate(withNormalizedOffset: .zero)
        screenOrigin.withOffset(CGVector(dx: wheelFrame.minX + wheelFrame.width * 0.85, dy: wheelFrame.midY)).press(forDuration: 0.05,
            thenDragTo: screenOrigin.withOffset(CGVector(dx: wheelFrame.midX, dy: wheelFrame.minY + wheelFrame.height * 0.85)))
        XCTAssertNotEqual(wheel.value as? String, initialSteering, "A center drag must still steer")
        let origin = app.coordinate(withNormalizedOffset: .zero)
        origin.withOffset(CGVector(dx: 1, dy: 150)).press(forDuration: 0.05,
            thenDragTo: origin.withOffset(CGVector(dx: 180, dy: 150)))
        XCTAssertTrue(element("tab-learn").waitForExistence(timeout: 5))
        XCUIDevice.shared.orientation = .portrait
        launch(lesson: "first-move", language: "ar")
        XCTAssertTrue(element("steering-wheel").waitForExistence(timeout: 15))
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.999, dy: 0.4)).press(forDuration: 0.05,
            thenDragTo: app.coordinate(withNormalizedOffset: CGVector(dx: 0.3, dy: 0.4)))
        XCTAssertTrue(element("tab-learn").waitForExistence(timeout: 5))
    }

    func testSystemLanguagesAndEditorLayout() {
        for language in ["ru", "de", "ar", "pl"] {
            launch(page: "custom", language: language)
            XCTAssertTrue(element("editor-save").waitForExistence(timeout: 15))
            XCTAssertTrue(element("editor-save").isHittable)
            let expectedSave = ["ru": "Сохранить", "de": "Speichern", "ar": "حفظ", "pl": "Save"][language]!
            XCTAssertEqual(element("editor-save").label, expectedSave)
            XCTAssertTrue(element("tab-learn").isHittable)
            capture("editor-\(language)")
            tap("editor-save")
            XCTAssertTrue(element("parking-name").waitForExistence(timeout: 5))
            XCTAssertTrue(element("parking-save-confirm").isHittable)
            capture("save-\(language)")
            app.terminate()
        }
    }

    func testRealDrivingCompletionAndResultSharing() {
        launch(lesson: "first-move")
        XCTAssertTrue(element("parking-scene").waitForExistence(timeout: 15))
        capture("driving")
        element("pedal-go").press(forDuration: 8)
        XCTAssertTrue(element("result-heading").waitForExistence(timeout: 10), "A clean straight park must finish\n\(app.debugDescription)")
        capture("earned-result")
        tap("result-share")
        capture("result-share-presented")
        XCTAssertTrue(copyAction.waitForExistence(timeout: 10), app.debugDescription)
        capture("result-system-share")
        let printPreview = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", "Print")).firstMatch
        XCTAssertTrue(printPreview.exists)
        printPreview.tap()
        let closePrint = app.buttons.matching(NSPredicate(format: "label == %@ OR label == %@", "Cancel", "Close")).firstMatch
        XCTAssertTrue(closePrint.waitForExistence(timeout: 10), app.debugDescription)
        capture("result-native-print-preview")
        closePrint.tap()
        XCTAssertTrue(element("result-heading").waitForExistence(timeout: 5))
        tap("result-back")
        XCTAssertTrue(element("tab-learn").waitForExistence(timeout: 5))
    }
}
