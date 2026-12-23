#!/usr/bin/env python3
"""Point updates.json on main at a published Forgejo release. Safe to run repeatedly."""
import argparse
import base64
import json
import os
import urllib.request

def newer(current, released):
    """Return the catalog to publish, or None when main already offers this version or a later one."""
    entry = released["preview"]
    existing = current.get("preview")
    if existing and existing["versionCode"] >= entry["versionCode"]:
        return None
    return {**current, "preview": entry}

def main():
    parser = argparse.ArgumentParser(description="Zaktualizuj updates.json na main po wydaniu.")
    parser.add_argument("--version", required=True)
    version = parser.parse_args().version
    repo = f"{os.environ['GITHUB_SERVER_URL']}/api/v1/repos/{os.environ['GITHUB_REPOSITORY']}"
    download = f"{os.environ['GITHUB_SERVER_URL']}/{os.environ['GITHUB_REPOSITORY']}/releases/download/v{version}"

    def request(url, body=None):
        data = None if body is None else json.dumps(body).encode()
        headers = {"Authorization": f"token {os.environ['TOKEN']}", "Content-Type": "application/json"}
        with urllib.request.urlopen(urllib.request.Request(url, data, headers, method="PUT" if data else "GET"), timeout=60) as response:
            return json.load(response)

    released = request(f"{download}/updates.json")
    if released["preview"]["versionName"] != version:
        raise ValueError(f"Wydanie v{version} zawiera katalog innej wersji.")
    stored = request(f"{repo}/contents/updates.json?ref=main")
    catalog = newer(json.loads(base64.b64decode(stored["content"])), released)
    if catalog is None:
        print(f"updates.json na main już obejmuje {version}.")
        return 0
    content = json.dumps(catalog, ensure_ascii=False, indent=2) + "\n"
    request(f"{repo}/contents/updates.json", dict(
        branch="main", sha=stored["sha"], content=base64.b64encode(content.encode()).decode(),
        message=f"Publish update catalog for CrooLyyTimer {version} [skip ci]"))
    print(f"updates.json na main wskazuje teraz {version}.")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
