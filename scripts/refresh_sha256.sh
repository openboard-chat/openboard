#!/usr/bin/env bash
# 重新生成某个 Release 的 SHA256SUMS.txt
#
# 为什么需要它：CI 里每个工作流只上传自己那一个包（gh release upload），
# 谁也不知道别的平台传了什么，所以没人能生成完整的校验文件。历史上
# SHA256SUMS.txt 一直是手工维护的，一旦 CI 补传就会过期——用户照着校验
# 会发现"对不上"，比没有校验文件更糟。
#
# 用法：
#   bash scripts/refresh_sha256.sh v10.4.0
#   GH_TOKEN=... bash scripts/refresh_sha256.sh v10.4.0
#
# 下载走 gh-proxy（可被 GH_PROXY 覆盖），因为直连 release 资产在这台机器
# 上只有 ~14KB/s。代理失败会自动回退直连。
set -euo pipefail

TAG="${1:?用法: $0 <tag>  例如 v10.4.0}"
REPO="openboard-chat/openboard"
PROXY="${GH_PROXY-https://gh-proxy.com/}"
TOKEN="${GH_TOKEN:-$(cat /root/.openboard_gh_token 2>/dev/null || true)}"
[[ -n "$TOKEN" ]] || { echo "❌ 没有 GH_TOKEN"; exit 1; }

API="https://api.github.com/repos/$REPO"
CURL=(curl -sS --max-time 60 --resolve api.github.com:443:20.205.243.168)

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

echo "==> 读取 $TAG 的附件列表"
"${CURL[@]}" -H "Authorization: Bearer $TOKEN" "$API/releases/tags/$TAG" > "$WORK/rel.json"
python3 - "$WORK/rel.json" <<'PY' > "$WORK/list.txt"
import json,sys
d=json.load(open(sys.argv[1]))
for a in d["assets"]:
    if a["name"] != "SHA256SUMS.txt":
        print(f'{a["name"]}\t{a["size"]}\t{a["browser_download_url"]}')
PY
echo "    共 $(wc -l < "$WORK/list.txt") 个附件"

: > "$WORK/SHA256SUMS.txt"
while IFS=$'\t' read -r name size url; do
  printf '  %-46s ' "$name"
  out="$WORK/$name"
  if ! curl -sSL --max-time 900 -o "$out" "${PROXY}${url}" 2>/dev/null; then
    curl -sSL --max-time 900 -o "$out" "$url"
  fi
  got=$(stat -c%s "$out")
  if [[ "$got" != "$size" ]]; then
    echo "❌ 大小不符（期望 $size，实际 $got）"
    exit 1
  fi
  h=$(sha256sum "$out" | cut -d' ' -f1)
  printf '%s  %s\n' "$h" "$name" >> "$WORK/SHA256SUMS.txt"
  echo "✓"
  rm -f "$out"
done < "$WORK/list.txt"

echo
cat "$WORK/SHA256SUMS.txt"

echo
echo "==> 上传 SHA256SUMS.txt"
# 删旧
OLD=$("${CURL[@]}" -H "Authorization: Bearer $TOKEN" "$API/releases/tags/$TAG" | python3 -c "
import json,sys
d=json.load(sys.stdin)
for a in d['assets']:
    if a['name']=='SHA256SUMS.txt': print(a['id'])
")
if [[ -n "$OLD" ]]; then
  for id in $OLD; do
    "${CURL[@]}" -o /dev/null -X DELETE -H "Authorization: Bearer $TOKEN" "$API/releases/assets/$id"
  done
  echo "    已删除旧文件"
fi

REL_ID=$("${CURL[@]}" -H "Authorization: Bearer $TOKEN" "$API/releases/tags/$TAG" | python3 -c "import json,sys;print(json.load(sys.stdin)['id'])")
code=$(curl -sS -o "$WORK/up.json" -w '%{http_code}' --max-time 120 \
  --resolve uploads.github.com:443:20.205.243.161 \
  -X POST -H "Authorization: Bearer $TOKEN" -H "Content-Type: text/plain" \
  --data-binary "@$WORK/SHA256SUMS.txt" \
  "https://uploads.github.com/repos/$REPO/releases/$REL_ID/assets?name=SHA256SUMS.txt")
[[ "$code" == "201" ]] || { echo "❌ 上传失败 HTTP $code"; head -c 300 "$WORK/up.json"; exit 1; }
echo "✅ 完成：$TAG 共 $(wc -l < "$WORK/SHA256SUMS.txt") 个文件已写入校验清单"
