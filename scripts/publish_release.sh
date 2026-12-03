#!/usr/bin/env bash
#
# 把某个版本目录下的**所有安装包**一次性发布到 GitHub Release。
#
#   export GH_TOKEN=xxx                       # 或预置在 /workspace/.gh_token
#   bash scripts/publish_release.sh v10.4.0            # 发布/补齐
#   bash scripts/publish_release.sh v10.4.0 --replace  # 同名附件删掉重传
#   bash scripts/publish_release.sh v10.4.0 --dry-run  # 只列出将要上传什么
#
# 设计目标是幂等：重复跑不会报错，已存在的同名附件直接跳过，
# 所以「补传漏掉的包」和「首次发布」用的是同一条命令。
#
# 目录约定：releases/<tag>/ 下放该版本全部产物，文件名必须带版本号
#   OpenBoard-Client-v10.4.0.apk
#   OpenBoard-Admin-v10.4.0.apk
#   OpenBoard-v10.4.0-harmonyos-unsigned.hap
#   OpenBoard-v10.4.0-ios-unsigned.ipa
#   OpenBoard-v10.4.0-windows-exe.zip
set -euo pipefail

TAG="${1:-}"
[[ -n "$TAG" ]] || { echo "用法: bash scripts/publish_release.sh <tag> [--replace|--dry-run]"; exit 1; }
shift || true
REPLACE=0
DRY_RUN=0
for arg in "$@"; do
  case "$arg" in
    --replace) REPLACE=1 ;;
    --dry-run) DRY_RUN=1 ;;
    *) echo "未知参数: $arg"; exit 1 ;;
  esac
done

cd "$(dirname "$0")/.."

REPO="openboard-chat/openboard"
API="https://api.github.com"
UPLOAD="https://uploads.github.com"
DIR="releases/${TAG}"

[[ -d "$DIR" ]] || { echo "❌ 目录不存在: $DIR"; exit 1; }

GH_TOKEN="${GH_TOKEN:-}"
if [[ -z "$GH_TOKEN" && -f /root/.openboard_gh_token ]]; then
  GH_TOKEN="$(cat /root/.openboard_gh_token)"
elif [[ -z "$GH_TOKEN" && -f /workspace/.gh_token ]]; then
  GH_TOKEN="$(cat /workspace/.gh_token)"
fi
[[ -n "$GH_TOKEN" ]] || { echo "❌ 未提供 GH_TOKEN"; exit 1; }

api() {  # api <method> <path> [extra curl args...]
  local method="$1" path="$2"; shift 2
  curl -sS --max-time 60 -X "$method" \
    -H "Authorization: Bearer ${GH_TOKEN}" \
    -H "Accept: application/vnd.github+json" \
    -H "X-GitHub-Api-Version: 2022-11-28" \
    "$@" "${API}${path}"
}

# ---------------------------------------------------------------- 收集产物
# 可选忽略清单：releases/<tag>/.releaseignore
# 每行一个文件名，支持 * 通配；用来排除「把几个 APK 重新打的临时压缩包」这类冗余产物。
is_ignored() {
  local base="$1" pat
  [[ -f "${DIR}/.releaseignore" ]] || return 1
  while IFS= read -r pat; do
    [[ -z "$pat" || "$pat" == \#* ]] && continue
    [[ "$base" == $pat ]] && return 0
  done < "${DIR}/.releaseignore"
  return 1
}

INSTALLERS=()
while IFS= read -r f; do
  is_ignored "$(basename "$f")" && { echo "    忽略 $(basename "$f")（.releaseignore）" >&2; continue; }
  INSTALLERS+=("$f")
done < <(
  find "$DIR" -maxdepth 1 -type f \
    \( -name '*.apk' -o -name '*.hap' -o -name '*.ipa' -o -name '*.exe' \
       -o -name '*.msi' -o -name '*.zip' -o -name '*.7z' -o -name '*.tar.gz' \) \
    | sort
)

if [[ ${#INSTALLERS[@]} -eq 0 ]]; then
  echo "❌ ${DIR} 里没有任何安装包"; exit 1
fi

echo "==> 版本 ${TAG}"
echo "    产物 ${#INSTALLERS[@]} 个："
for f in "${INSTALLERS[@]}"; do
  printf "      %-58s %8s\n" "$(basename "$f")" "$(du -h "$f" | cut -f1)"
done

# ---------------------------------------------------------------- SHA256
SUMS="${DIR}/SHA256SUMS.txt"
if [[ ! -f "$SUMS" ]]; then
  echo "==> 生成 SHA256SUMS.txt"
  ( cd "$DIR" && sha256sum $(for f in "${INSTALLERS[@]}"; do basename "$f"; done) > SHA256SUMS.txt )
fi
UPLOAD_FILES=("${INSTALLERS[@]}" "$SUMS")

if [[ $DRY_RUN -eq 1 ]]; then
  echo "==> --dry-run，不执行上传"
  exit 0
fi

# ---------------------------------------------------------------- 查/建 Release
echo "==> 查询 Release ${TAG}"
REL_JSON="$(api GET "/repos/${REPO}/releases/tags/${TAG}" || true)"
REL_ID="$(printf '%s' "$REL_JSON" | python3 -c 'import json,sys
try:
    d=json.load(sys.stdin)
    print(d.get("id",""))
except Exception:
    print("")' 2>/dev/null || true)"

if [[ -z "$REL_ID" ]]; then
  echo "    未找到，创建新 Release"
  BODY_FILE=""
  for cand in "${DIR}/RELEASE_NOTES.md" "${DIR}/RELEASE_NOTES_${TAG}.md" "${DIR}/RELEASE_BODY.md"; do
    [[ -f "$cand" ]] && { BODY_FILE="$cand"; break; }
  done
  [[ -n "$BODY_FILE" ]] || { echo "❌ 缺少 RELEASE_NOTES.md，无法自动创建 Release"; exit 1; }

  python3 - "$TAG" "$BODY_FILE" > /workspace/.rel_payload.json <<'PY'
import json, sys
tag, body_file = sys.argv[1], sys.argv[2]
body = open(body_file, encoding="utf-8").read()
print(json.dumps({
    "tag_name": tag,
    "name": f"OpenBoard {tag}",
    "body": body,
    "draft": False,
    "prerelease": False,
}, ensure_ascii=False))
PY
  REL_JSON="$(api POST "/repos/${REPO}/releases" -H "Content-Type: application/json" --data-binary @/workspace/.rel_payload.json)"
  REL_ID="$(printf '%s' "$REL_JSON" | python3 -c 'import json,sys; print(json.load(sys.stdin).get("id",""))')"
  [[ -n "$REL_ID" ]] || { echo "❌ 创建 Release 失败: $REL_JSON"; exit 1; }
  echo "    已创建 Release id=${REL_ID}"
else
  echo "    已存在 Release id=${REL_ID}"
fi

# ---------------------------------------------------------------- 上传
echo "==> 上传附件"
for f in "${UPLOAD_FILES[@]}"; do
  name="$(basename "$f")"
  size="$(stat -c%s "$f")"

  EXIST_ID="$(api GET "/repos/${REPO}/releases/${REL_ID}/assets?per_page=100" | python3 -c "
import json,sys
name=sys.argv[1]
try:
    for a in json.load(sys.stdin):
        if a['name']==name:
            print(a['id']); break
except Exception:
    pass" "$name" 2>/dev/null || true)"

  if [[ -n "$EXIST_ID" ]]; then
    if [[ $REPLACE -eq 0 ]]; then
      echo "    跳过 ${name}（已存在）"
      continue
    fi
    echo "    删除旧附件 ${name}"
    api DELETE "/repos/${REPO}/releases/assets/${EXIST_ID}" >/dev/null
  fi

  echo "    上传 ${name} (${size} bytes)..."
  RESP="$(curl -sS --max-time 900 -X POST \
    -H "Authorization: Bearer ${GH_TOKEN}" \
    -H "Accept: application/vnd.github+json" \
    -H "Content-Type: application/octet-stream" \
    --data-binary @"$f" \
    "${UPLOAD}/repos/${REPO}/releases/${REL_ID}/assets?name=$(python3 -c 'import urllib.parse,sys;print(urllib.parse.quote(sys.argv[1]))' "$name")")"

  OK="$(printf '%s' "$RESP" | python3 -c "
import json,sys
try:
    d=json.load(sys.stdin)
    print(f\"{d.get('size',0)}|{d.get('state','')}\")
except Exception:
    print('0|error')" 2>/dev/null || echo "0|error")"

  UP_SIZE="${OK%%|*}"; STATE="${OK##*|}"
  if [[ "$UP_SIZE" == "$size" ]]; then
    echo "      ✅ 上传成功（服务端 ${UP_SIZE} bytes，与本地一致）"
  else
    echo "      ❌ 上传校验失败: 本地 ${size} / 服务端 ${UP_SIZE} / state=${STATE}"
    echo "         响应: $(printf '%s' "$RESP" | head -c 300)"
    exit 1
  fi
done

echo
echo "✅ ${TAG} 发布完成"
echo "   https://github.com/${REPO}/releases/tag/${TAG}"
