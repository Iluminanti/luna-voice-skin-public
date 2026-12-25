"""Check source documentation, an optional release tag and the SDK output."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import zipfile


def require(condition, message):
    if not condition:
        raise SystemExit(message)


parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("tag", nargs="?")
parser.add_argument("assets", nargs="?", type=Path)
args = parser.parse_args()
root = Path(__file__).resolve().parents[1]
name = "kiosk-satellite-plugin.json"
source = json.loads((root / name).read_bytes())
version = source["version"]
readme = (root / "README.md").read_text(encoding="utf-8")
documented = re.findall(r"^Source version: `([^`]+)`$", readme, re.M)
require(documented == [version], f"README source version {documented} must match {version}")
require("[Latest release](https://github.com/Iluminanti/luna-voice-skin-public/releases/latest)" in readme,
        "README must link to the latest release")
if args.tag is not None:
    require(args.tag in (version, f"v{version}"), f"Tag {args.tag} does not match {version}")

if args.assets:
    archive = args.assets / f"{source['id']}-{version}.zip"
    checksum = archive.with_suffix(".zip.sha256")
    require(archive.is_file(), f"Missing {archive.name}")
    require(checksum.is_file(), f"Missing {checksum.name}")
    digest = hashlib.sha256(archive.read_bytes()).hexdigest()
    require(checksum.read_text().split() == [digest, archive.name], "Wrong ZIP checksum or filename")
    require(json.loads((args.assets / name).read_bytes()) == source, "Release manifest differs from source")
    with zipfile.ZipFile(archive) as plugin:
        require(json.loads(plugin.read(name)) == source, "ZIP manifest differs from source")
        for entry in ("LICENSE", "assets/NOTICE.txt", "plugin.jar"):
            require(plugin.getinfo(entry).file_size > 0, f"Empty {entry}")
print(f"LUNA {version} release checks passed")
