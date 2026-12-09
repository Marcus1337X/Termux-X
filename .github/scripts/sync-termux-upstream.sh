#!/usr/bin/env bash
set -euo pipefail

upstream=https://github.com/termux/termux-app.git
current=$(sed -n 's/^termuxUpstreamTag=//p' gradle.properties)
releases=$(mktemp)
trap 'unlink "$releases"' EXIT
gh api --paginate --slurp 'repos/termux/termux-app/releases?per_page=100' > "$releases"
next=$(python3 - "$releases" "$current" <<'PY'
import json
import re
import sys

def version(tag):
    match = re.fullmatch(r"v(\d+)\.(\d+)\.(\d+)(?:-([a-z]+)(?:\.(\d+))?)?", tag)
    if not match:
        return None
    major, minor, patch, stage, revision = match.groups()
    return int(major), int(minor), int(patch), { "alpha": 0, "beta": 1, "rc": 2, None: 3 }.get(stage, -1), int(revision or 0)

with open(sys.argv[1]) as file:
    releases = (release for page in json.load(file) for release in page)
    tags = [release["tag_name"] for release in releases if not release["draft"] and version(release["tag_name"])]
baseline = version(sys.argv[2])
if not baseline:
    raise SystemExit("Invalid termuxUpstreamTag")
newer = [tag for tag in tags if version(tag) > baseline]
if newer:
    print(max(newer, key=version))
PY
)

if [[ -n "$next" ]]; then
    echo "Updating upstream $current -> $next"
    git fetch --no-tags "$upstream" "refs/tags/$next"
    revision=$(git rev-parse 'FETCH_HEAD^{commit}')
    git subtree merge --prefix=upstream/termux-app "$revision" --squash -m "Import Termux $next"
    previous=$(sed -n 's/^termuxXVersionCode=//p' gradle.properties)
    published=$(gh api --paginate 'repos/Marcus1337X/Termux-X/releases?per_page=100' --jq '.[].tag_name' |
        awk -F- '$0 ~ /^termux-x-[0-9]+$/ && $3+0 > max {max=$3+0} END {print max+0}')
    next_code=$(( (previous > published ? previous : published) + 1 ))
    sed -i "s/^termuxUpstreamTag=.*/termuxUpstreamTag=$next/;s/^termuxXVersionCode=.*/termuxXVersionCode=$next_code/" gradle.properties
    git add gradle.properties
    git commit -m "Update Termux-X build version for Termux $next"
    echo 'build=true' >> "$GITHUB_OUTPUT"
else
    echo "Upstream $current is current"
    code=$(sed -n 's/^termuxXVersionCode=//p' gradle.properties)
    draft=$(gh api --paginate 'repos/Marcus1337X/Termux-X/releases?per_page=100'         --jq ".[] | select(.tag_name == \"termux-x-$code\") | .draft")
    if [[ "$draft" == false ]]; then
        echo 'build=false' >> "$GITHUB_OUTPUT"
    else
        echo 'build=true' >> "$GITHUB_OUTPUT"
    fi
fi
