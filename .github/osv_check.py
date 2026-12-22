#!/usr/bin/env python3
"""Fail the build if a library shipped in the release APK has a known advisory (osv.dev)."""
import json
import re
import subprocess
import sys
import urllib.request

tree = subprocess.run(
    ["./gradlew", "-q", ":app:dependencies", "--configuration", "releaseRuntimeClasspath"],
    check=True, capture_output=True, text=True,
).stdout

packages = set()
# Lines look like "+--- group:name:1.0 -> 1.2 (*)"; the version after the arrow wins.
for group, name, version in re.findall(
    r"--- ([\w.\-]+):([\w.\-]+)(?::(?:\{strictly )?[\w.\-]+\}?)?(?: -> ([\w.\-]+))?", tree
):
    if not version:
        match = re.search(rf"--- {re.escape(group)}:{re.escape(name)}:(?:\{{strictly )?([\w.\-]+)", tree)
        version = match.group(1) if match else ""
    if version:
        packages.add((f"{group}:{name}", version))

packages = sorted(packages)
if len(packages) < 20:
    sys.exit(f"::error::Only {len(packages)} dependencies parsed; the check would be meaningless.")

body = {"queries": [{"package": {"ecosystem": "Maven", "name": n}, "version": v} for n, v in packages]}
request = urllib.request.Request(
    "https://api.osv.dev/v1/querybatch", json.dumps(body).encode(), {"Content-Type": "application/json"}
)
results = json.load(urllib.request.urlopen(request, timeout=60))["results"]

found = [
    f"{name} {version}: {', '.join(v['id'] for v in result['vulns'])}"
    for (name, version), result in zip(packages, results)
    if result.get("vulns")
]
if found:
    print("::error title=Vulnerable dependencies::" + "%0A".join(found))
    sys.exit(1)
print(f"::notice title=Dependency check::No known advisories in {len(packages)} shipped libraries.")
