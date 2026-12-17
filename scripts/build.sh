#!/bin/sh
set -eu

project=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
revision=2d9a2fd9fa66c7a82c3d83ae6658c2f3afe431dc
scratch=""
if [ -z "${KIOSK_PLUGIN_SDK:-}" ]; then
    scratch=$(mktemp -d)
    trap 'rm -rf "$scratch"' EXIT
    sdk="$scratch/sdk"
    git init -q "$sdk"
    git -C "$sdk" fetch -q --depth=1 https://github.com/jxlarrea/kiosk-satellite-plugins.git "$revision"
    git -C "$sdk" checkout -q --detach FETCH_HEAD
else
    sdk=$KIOSK_PLUGIN_SDK
fi
test "$(git -C "$sdk" rev-parse HEAD)" = "$revision"
PYTHONDONTWRITEBYTECODE=1 PYTHONPATH="$sdk/tools" python3 - "$project/kiosk-satellite-plugin.json" <<'PYTHON'
import json
import sys
from pathlib import Path

from community_plugins import validate_manifest

validate_manifest(json.loads(Path(sys.argv[1]).read_text(encoding="utf-8")))
PYTHON
python3 "$project/scripts/generate-webview.py" "$project/assets/prototype.html"
python3 "$sdk/tools/build.py" "$project" --android-platform 35
