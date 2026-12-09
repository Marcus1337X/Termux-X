#!/usr/bin/env bash
set -euo pipefail
shopt -s nullglob
aapt="$ANDROID_HOME/build-tools/35.0.0/aapt"
dist=dist
arm64="$dist/Termux-X-arm64-v8a.apk"
read -r code name < <("$aapt" dump badging "$arm64" | sed -n "s/^package: name='com.termux' versionCode='\([^']*\)' versionName='\([^']*\)'.*/\1 \2/p")
tag="termux-x-$code"
[[ "$code" == "$(sed -n 's/^termuxXVersionCode=//p' gradle.properties)" ]]
upstream=$(sed -n 's/^termuxUpstreamTag=//p' gradle.properties)
gh auth setup-git
git push origin HEAD:refs/heads/Main
existing=$(gh api --paginate 'repos/Marcus1337X/Termux-X/releases?per_page=100'     --jq ".[] | select(.tag_name == \"$tag\") | .draft")
if [[ "$existing" == false ]]; then
    echo "$tag is already published"
    exit 0
fi
if [[ "$existing" != true ]]; then
    flags=()
    if [[ "$upstream" == *-* ]]; then flags+=(--prerelease); fi
    notes=$(mktemp)
    trap 'unlink "$notes"' EXIT
    cat > "$notes" <<NOTES
基于 Termux $upstream，保留 Termux-X 界面。包名为 com.termux。

首次启动和 Shell 已在无宿主的 Android 模拟器上通过测试。APK 使用 Termux-X 独立签名。此前安装公开测试签名版的用户需要卸载旧版后首次安装。依赖共享 UID 的插件也需要使用同一把新密钥签名。
NOTES
    gh release create "$tag" --draft "${flags[@]}" --target "$(git rev-parse HEAD)" \
        --title "Termux-X $name" --notes-file "$notes"
fi
release_commit=$(gh release view "$tag" --json targetCommitish --jq .targetCommitish)
[[ "$release_commit" == "$(git rev-parse HEAD)" ]]
gh release upload "$tag" "$dist"/*.apk --clobber
gh release edit "$tag" --draft=false
