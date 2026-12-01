#!/usr/bin/env python3
"""Validate the built app, including resources actually copied by Xcode."""
import plistlib
import sys
from pathlib import Path

app = Path(sys.argv[1])
def plist(name):
    with (app / name).open("rb") as source:
        return plistlib.load(source)

info = plist("Info.plist")
firebase = plist("GoogleService-Info.plist")
assert info["CFBundleIdentifier"] == firebase["BUNDLE_ID"], "Firebase bundle ID mismatch"
assert info["CFBundleIdentifier"] == "dev.icerock.parking.assistant"
assert "armv7" not in info.get("UIRequiredDeviceCapabilities", [])
assert "parkingcoach" in [scheme for kind in info["CFBundleURLTypes"] for scheme in kind["CFBundleURLSchemes"]]
assert info["CADisableMinimumFrameDurationOnPhone"]
assert info["FirebaseAutomaticScreenReportingEnabled"] is False
assert info["GOOGLE_ANALYTICS_IDFV_COLLECTION_ENABLED"] is False
languages = {"en", "ru", "es", "fr", "de", "pt", "zh", "ja", "ko", "hi", "ar", "id"}
assert set(info["CFBundleLocalizations"]) == languages
for language in languages:
    assert (app / f"{language}.lproj" / "Localizable.strings").is_file(), language
    assert (app / f"{language}.lproj" / "Localizable.stringsdict").is_file(), language
reasons = {entry["NSPrivacyAccessedAPIType"]: entry["NSPrivacyAccessedAPITypeReasons"]
           for entry in plist("PrivacyInfo.xcprivacy")["NSPrivacyAccessedAPITypes"]}
assert "CA92.1" in reasons["NSPrivacyAccessedAPICategoryUserDefaults"]
assert "35F9.1" in reasons["NSPrivacyAccessedAPICategorySystemBootTime"]
assert "C617.1" in reasons["NSPrivacyAccessedAPICategoryFileTimestamp"]
assert (app / "Assets.car").is_file(), "App icon assets missing"
print(f"PASS: {app}: bundle ID, Firebase, deep link, privacy reasons, 12 language catalogs and icons")
