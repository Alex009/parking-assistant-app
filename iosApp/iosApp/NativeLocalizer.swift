import Foundation
import ComposeApp

final class SystemLocalizerFactory: NSObject, LocalizerFactory {
    func create(language: String?) -> NativeLocalizer {
        SystemLocalizer(requestedLanguage: language)
    }
}

private final class SystemLocalizer: NSObject, NativeLocalizer {
    let language: String
    var rtl: Bool { language == "ar" }
    private let bundle: Bundle
    private let locale: Locale
    private let numberLock = NSLock()
    private var numberFormatters: [Int32: NumberFormatter] = [:]

    init(requestedLanguage: String?) {
        let selected = requestedLanguage ?? Locale.preferredLanguages.first ?? "en"
        language = LocalizationKt.supportedLanguage(tag: selected)
        bundle = Bundle.main.path(forResource: language, ofType: "lproj").flatMap(Bundle.init(path:)) ?? .main
        locale = requestedLanguage.map(Locale.init(identifier:)) ?? .current
        super.init()
    }
    func text(key: String, arguments: [String]) -> String {
        let format = bundle.localizedString(forKey: key, value: nil, table: "Localizable")
        return String(format: format, locale: locale, arguments: arguments.map { $0 as NSString })
    }
    func quantity(key: String, count: Int32, arguments: [String]) -> String {
        let format = bundle.localizedString(forKey: key, value: nil, table: "Localizable")
        let values: [CVarArg] = [Int(count)] + arguments.map { $0 as NSString }
        return String(format: format, locale: locale, arguments: values)
    }
    func number(value: Double, fractions: Int32) -> String {
        numberLock.lock()
        defer { numberLock.unlock() }
        let formatter: NumberFormatter
        if let cached = numberFormatters[fractions] { formatter = cached }
        else {
            formatter = NumberFormatter()
            formatter.locale = locale
            formatter.numberStyle = .decimal
            formatter.usesGroupingSeparator = false
            formatter.minimumFractionDigits = 0
            formatter.maximumFractionDigits = Int(fractions)
            numberFormatters[fractions] = formatter
        }
        return formatter.string(from: NSNumber(value: value)) ?? String(value)
    }
}

#if DEBUG
extension SystemLocalizerFactory {
    /// A launch-argument test hook; excluded from release builds and never shown in the UI.
    static func resourceDiagnostics() throws -> String {
        func require(_ value: Bool, _ message: String) throws {
            if !value { throw NSError(domain: "LocalizationChecks", code: 1, userInfo: [NSLocalizedDescriptionKey: message]) }
        }
        let languages = ["en", "ru", "es", "fr", "de", "pt", "zh", "ja", "ko", "hi", "ar", "id"]
        var lines: [String] = []
        for language in languages {
            let local = SystemLocalizer(requestedLanguage: language)
            let path = Bundle.main.path(forResource: language, ofType: "lproj")!
            let strings = try PropertyListSerialization.propertyList(from: Data(contentsOf: URL(fileURLWithPath: path + "/Localizable.strings")), format: nil) as! [String: String]
            let plurals = try PropertyListSerialization.propertyList(from: Data(contentsOf: URL(fileURLWithPath: path + "/Localizable.stringsdict")), format: nil) as! [String: Any]
            try require(strings.count >= 298 && plurals.count == 8, "Missing keys for \(language)")
            for key in strings.keys {
                let value = local.text(key: key, arguments: ["1", "2", "3", "4", "5", "6"])
                try require(!value.isEmpty && !value.contains("$@"), "Unformatted \(language)/\(key)")
            }
            for key in plurals.keys {
                for count in [0, 1, 2, 3, 5, 11, 101, 1_000_000] {
                    let value = local.quantity(key: key, count: Int32(count), arguments: ["1", "2", "3", "4", "5"])
                    try require(!value.isEmpty && !value.contains("#@") && !value.contains("$@"), "Unformatted plural \(language)/\(key)/\(count): \(value)")
                }
            }
            lines.append("PASS \(language): \(strings.count) strings, \(plurals.count) plurals; \(local.text(key: "learn", arguments: []))")
        }
        try require(SystemLocalizer(requestedLanguage: "ar").quantity(key: "contact_reason", count: 2, arguments: ["٢"]).contains("ملامستان"), "Arabic dual form")
        try require(SystemLocalizer(requestedLanguage: "ru").quantity(key: "contact_reason", count: 5, arguments: ["5"]).contains("касаний"), "Russian many form")
        try require(SystemLocalizer(requestedLanguage: "de").number(value: 1.5, fractions: 1).contains(","), "German decimal separator")
        try require(SystemLocalizer(requestedLanguage: "tr").text(key: "learn", arguments: []) == "Learn", "Unknown language fallback")
        lines.append("PASS native plural categories, number formatting and English fallback")
        lines.append("System primary: \(Locale.preferredLanguages.first ?? "en"); interface: \(SystemLocalizer(requestedLanguage: nil).language)")
        return lines.joined(separator: "\n")
    }
}
#endif
