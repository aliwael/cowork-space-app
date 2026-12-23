#!/usr/bin/env python3
"""Fail the build if the merged release manifest exposes more than intended."""
import glob
import sys
import xml.etree.ElementTree as ET

A = "{http://schemas.android.com/apk/res/android}"
paths = glob.glob("app/build/intermediates/merged_manifests/release/**/AndroidManifest.xml", recursive=True)
if not paths:
    sys.exit("::error::Merged release manifest not found")
root = ET.parse(paths[0]).getroot()
app = root.find("application")
problems = []

for flag, wanted in [("debuggable", None), ("allowBackup", "false"), ("usesCleartextTraffic", "false"),
                     ("testOnly", None), ("networkSecurityConfig", None)]:
    value = app.get(A + flag)
    if value != wanted and not (wanted is None and value == "false"):
        problems.append(f"application {flag}={value}")

exported = []
for component in app:
    if component.get(A + "exported") == "true":
        name, permission = component.get(A + "name"), component.get(A + "permission")
        exported.append(f"{component.tag} {name} permission={permission}")
        # Only the launcher may be open to everyone; library receivers must demand a system permission.
        if not permission and name != "com.gazahub.app.MainActivity":
            problems.append(f"exported without permission: {name}")

permissions = sorted(p.get(A + "name") for p in root.findall("uses-permission"))
allowed = {
    "android.permission.INTERNET", "android.permission.POST_NOTIFICATIONS",
    "android.permission.ACCESS_NETWORK_STATE", "android.permission.WAKE_LOCK",
    "com.google.android.c2dm.permission.RECEIVE",
}
problems += [f"unexpected permission: {p}" for p in permissions
             if p not in allowed and not p.endswith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")]

print("::notice title=Release manifest::" + "%0A".join(permissions + exported))
if problems:
    print("::error title=Release manifest::" + "%0A".join(problems))
    sys.exit(1)
