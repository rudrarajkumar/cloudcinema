import json, re, urllib.request
from pathlib import Path

OUT_DIR = Path("app/src/main/assets/bundled_plugins")
OUT_DIR.mkdir(parents=True, exist_ok=True)
for old in OUT_DIR.glob("*.cs3"):
    old.unlink()

PRIMARY_REPOS = [
    ("Phisher", "https://raw.githubusercontent.com/phisher98/cloudstream-extensions-phisher/refs/heads/builds/repo.json"),
]

TARGETS = {
    "moviebox": [re.compile(r"^movieboxprovider$", re.I), re.compile(r"^moviebox$", re.I), re.compile(r"moviebox", re.I)],
    "kisskh": [re.compile(r"^kisskhprovider$", re.I), re.compile(r"^kisskh$", re.I), re.compile(r"kisskh", re.I)],
    "hdhub4u": [re.compile(r"^hdhub4u$", re.I), re.compile(r"^hdhub4uprovider$", re.I), re.compile(r"hdhub4u", re.I)],
}

def fetch_bytes(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 NovaFlixCI/2.0"})
    with urllib.request.urlopen(req, timeout=30) as resp:
        return resp.read()

def fetch_json(url: str):
    return json.loads(fetch_bytes(url).decode("utf-8", errors="replace"))

candidates = {k: [] for k in TARGETS}

def scan_repo(repo_name: str, repo_url: str):
    try:
        repo = fetch_json(repo_url)
    except Exception as e:
        print(f"Skip repo {repo_url}: {e}")
        return
    rname = repo.get("name") or repo_name
    for pl_url in repo.get("pluginLists") or []:
        try:
            plugins = fetch_json(pl_url)
        except Exception as e:
            print(f"Skip list {pl_url}: {e}")
            continue
        if not isinstance(plugins, list):
            continue
        for p in plugins:
            if not isinstance(p, dict):
                continue
            iname = str(p.get("internalName") or p.get("name") or "").strip()
            purl = str(p.get("url") or "").strip()
            status = int(p.get("status", 1) or 0)
            ver = int(p.get("version", 1) or 1)
            if not iname or not purl.endswith(".cs3") or status == 0:
                continue
            for key, patterns in TARGETS.items():
                for rank, pat in enumerate(patterns):
                    if pat.search(iname):
                        candidates[key].append((rank, -status, -ver, {
                            "key": key, "internalName": iname, "pluginUrl": purl,
                            "repoUrl": repo_url, "repoName": rname, "version": ver,
                        }))
                        break

for rname, rurl in PRIMARY_REPOS:
    scan_repo(rname, rurl)

missing = [k for k, v in candidates.items() if not v]
if missing:
    try:
        db = fetch_json("https://raw.githubusercontent.com/recloudstream/cs-repos/master/repos-db.json")
        for item in db:
            u = item.get("url") if isinstance(item, dict) else str(item)
            if u and "cncverse" not in u.lower() and all(u != r[1] for r in PRIMARY_REPOS):
                scan_repo("Community", u)
            if all(candidates[k] for k in TARGETS):
                break
    except Exception as e:
        print(f"Fallback repos-db error: {e}")

manifest = []
for key in ["moviebox", "kisskh", "hdhub4u"]:
    opts = sorted(candidates[key], key=lambda x: (x[0], x[1], x[2]))
    for _, _, _, info in opts:
        try:
            data = fetch_bytes(info["pluginUrl"])
            if len(data) < 2000:
                continue
            asset_name = f"{info['internalName']}.cs3"
            (OUT_DIR / asset_name).write_bytes(data)
            info["assetName"] = asset_name
            manifest.append(info)
            print(f"BUNDLED [{key}] -> {info['internalName']} v{info['version']} ({len(data)} B) from {info['repoName']}")
            break
        except Exception as e:
            print(f"Download failed for {info['pluginUrl']}: {e}")

(OUT_DIR / "manifest.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
print(f"Bundled {len(manifest)}/3 NovaFlix Phisher plugins.")
assert len(manifest) >= 1, "Failed to bundle NovaFlix plugins!"
