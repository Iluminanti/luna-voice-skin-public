"""Manage a single draft from a manually dispatched main branch workflow."""
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import tempfile


def require(ok, message):
    if not ok:
        raise SystemExit(message)


def gh(*args):
    return subprocess.check_output(["gh", *args], text=True).strip()


def api(endpoint, *args):
    return json.loads(gh("api", "repos/" + repo + "/" + endpoint, *args))


def guard():
    require(api("commits/main")["sha"] == sha, "main has moved")
    tags = json.loads(gh("api", "--paginate", "--slurp", f"repos/{repo}/tags?per_page=100"))
    require(not any(t["name"] == tag for page in tags for t in page), "Tag already exists")
    latest = api("releases/latest")["tag_name"]
    require(re.fullmatch(pattern, latest) and version(tag) > version(latest),
            "Expected a newer stable release")


def version(value):
    return tuple(map(int, value[1:].split(".")))


def check_draft():
    draft = api(f"releases/{draft_id}")
    require(draft["draft"] and not draft["prerelease"] and draft["tag_name"] == tag
            and draft["target_commitish"] == sha, "Unexpected draft or target")
    return draft["assets"]


def check(*args):
    subprocess.run([sys.executable, "scripts/check-release.py", tag, *args], check=True)


repo = os.environ["GITHUB_REPOSITORY"]
sha = os.environ["GITHUB_SHA"]
tag = os.environ["RELEASE_TAG"]
pattern = r"v(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)\.(?:0|[1-9]\d*)"
require(repo == "Iluminanti/luna-voice-skin-public" and os.environ["GITHUB_REF"] == "refs/heads/main"
        and os.environ["GITHUB_EVENT_NAME"] == "workflow_dispatch", "Dispatch from main only")
require(re.fullmatch(pattern, tag), "Expected vMAJOR.MINOR.PATCH")
require(subprocess.check_output(["git","rev-parse","HEAD"],text=True).strip() == sha, "Wrong checkout")
check()
guard()
if sys.argv[1:] == ["draft"]:
    releases = json.loads(gh("api","--paginate","--slurp",f"repos/{repo}/releases?per_page=100"))
    require(not any(r["tag_name"] == tag for page in releases for r in page),
            "Release or draft already exists. Review it before retrying.")
    draft = api("releases", "-X", "POST", "-f", "tag_name="+tag, "-f", "name=LUNA "+tag,
                "-f", "target_commitish="+sha, "-F", "draft=true", "-F", "generate_release_notes=true")
    draft_id = int(draft["id"])
    require(not check_draft(), "Draft must be empty")
    with open(os.environ["GITHUB_OUTPUT"], "a") as out:
        print(f"id={draft_id}", file=out)
    print("Draft created:", draft_id)
elif sys.argv[1:] == ["publish"]:
    draft_id = int(os.environ["DRAFT_ID"])
    require(not check_draft(), "Refusing to overwrite existing files")
    check("dist")
    archive = f"luna-voice-skin-{tag[1:]}.zip"
    names = {archive, archive+".sha256", "kiosk-satellite-plugin.json"}
    gh("release", "upload", tag, *["dist/"+name for name in sorted(names)])
    assets = check_draft()
    require({a["name"] for a in assets} == names and len(assets) == 3, "Unexpected asset list")
    with tempfile.TemporaryDirectory() as tmp:
        for asset in assets:
            data = subprocess.check_output(["gh","api","-H","Accept: application/octet-stream",
                    f"repos/{repo}/releases/assets/{int(asset['id'])}"])
            require(data == (Path("dist") / asset["name"]).read_bytes(), "Uploaded bytes differ")
            (Path(tmp) / asset["name"]).write_bytes(data)
        check(tmp)
    guard()
    require(check_draft() == assets, "Draft assets changed during verification")
    result = api(f"releases/{draft_id}", "-X", "PATCH", "-F", "draft=false")
    require(not result["draft"] and result["tag_name"] == tag, "Check publication status")
    require(api("commits/"+tag)["sha"] == sha, "Published tag differs from build")
    print("Published", result["html_url"])
else:
    sys.exit("Expected draft or publish")
