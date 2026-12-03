#!/usr/bin/env bash
#
# 构建 HarmonyOS 未签名 HAP，并把产物放进 releases/<tag>/，可直接接 publish_release.sh。
#
#   bash scripts/build_hap.sh 10.4.0
#
# 前置：已安装 HarmonyOS Command Line Tools 到 /opt/command-line-tools
#       （5.1.0.840，自带 SDK 5.1.0 / API 18 与 hvigor 5.18.5）
#
# 踩过的坑（都在下面处理了，改脚本前先读一遍）：
#   ① hvigorfile.ts 里 import 的 @ohos/hvigor-ohos-plugin 不在工程 node_modules 里，
#      而在工具链的 $TOOLS/hvigor/ 下。必须链接到 **hvigor 自己算出来的工作区**
#      （~/.hvigor/project_caches/<hash>/workspace），链接到工程根目录无效。
#   ② 插件内部 require('@ohos/hvigor') 是按 realpath 解析的，工具链自带的
#      hvigor-ohos-plugin/node_modules/@ohos/hvigor 可能指向另一份旧工具链副本。
#      两份 hvigor 实例会导致 "The root node is not yet available for build"。
#   ③ hvigor-config.json5 / oh-package.json5 的 modelVersion 必须一致，
#      且与工具链支持的版本相同（本工具链是 5.1.0）。
#   ④ compileSdkVersion 必须等于工具链自带 SDK 版本（5.1.0(18)）。
set -euo pipefail

VERSION="${1:-}"
[[ -n "$VERSION" ]] || { echo "用法: bash scripts/build_hap.sh <version，如 10.4.0>"; exit 1; }
VERSION="${VERSION#v}"

TOOLS=/opt/command-line-tools
[[ -d "$TOOLS" ]] || { echo "❌ 未安装命令行工具: $TOOLS"; exit 1; }

export DEVECO_SDK_HOME="$TOOLS/sdk"
export PATH="$TOOLS/tool/node/bin:$TOOLS/bin:$PATH"

cd "$(dirname "$0")/.."
PROJ=OpenBoardHarmony
[[ -d "$PROJ" ]] || { echo "❌ 找不到 $PROJ"; exit 1; }

PLUGIN="$TOOLS/hvigor/hvigor-ohos-plugin"
[[ -d "$PLUGIN" ]] || { echo "❌ 工具链里没有 hvigor-ohos-plugin"; exit 1; }

# ---------------------------------------------------------------- 版本号
CODE="$(python3 - "$VERSION" <<'PY'
import sys
v = sys.argv[1].split('.')
while len(v) < 3: v.append('0')
major, minor, patch = (int(x) for x in v[:3])
print(major * 1000000 + minor * 10000 + patch * 100)
PY
)"
echo "==> 版本 ${VERSION}（versionCode ${CODE}）"
python3 - "$VERSION" "$CODE" "$PROJ/AppScope/app.json5" <<'PY'
import re, sys
name, code, path = sys.argv[1], sys.argv[2], sys.argv[3]
s = open(path, encoding='utf-8').read()
s = re.sub(r'"versionCode":\s*\d+', f'"versionCode": {code}', s)
s = re.sub(r'"versionName":\s*"[^"]*"', f'"versionName": "{name}"', s)
open(path, 'w', encoding='utf-8').write(s)
PY

# ---------------------------------------------------------------- 版本常量对齐
python3 - "$PLUGIN" "$PROJ" <<'PY'
import json, re, subprocess, sys
plugin, proj = sys.argv[1], sys.argv[2]
out = subprocess.check_output(
    ['node', '-e',
     f"const {{VersionConst}}=require('{plugin}/src/const/version-const.js');"
     "console.log((VersionConst.CURRENT_MODEL_VERSION||'')+' '+(VersionConst.SUPPORT_COMPILE_VERSION||''))"],
    text=True).split()
model, sdk = (out + ['', ''])[:2]
print(f"    工具链支持 modelVersion={model} compileSdk={sdk}")

def patch(path, pairs):
    try:
        s = open(path, encoding='utf-8').read()
    except FileNotFoundError:
        return
    orig = s
    for pattern, repl in pairs:
        s = re.sub(pattern, repl, s)
    if s != orig:
        open(path, 'w', encoding='utf-8').write(s)
        print(f"    已对齐 {path}")

if model:
    patch(f'{proj}/hvigor/hvigor-config.json5', [(r'"modelVersion"\s*:\s*"[^"]*"', f'"modelVersion": "{model}"')])
    patch(f'{proj}/oh-package.json5', [(r'"modelVersion"\s*:\s*"[^"]*"', f'"modelVersion": "{model}"')])
if sdk:
    patch(f'{proj}/build-profile.json5', [
        (r'"compileSdkVersion"\s*:\s*"[^"]*"', f'"compileSdkVersion": "{sdk}"'),
        (r'"targetSdkVersion"\s*:\s*"[^"]*"', f'"targetSdkVersion": "{sdk}"'),
    ])
PY

# ---------------------------------------------------------------- 依赖
cd "$PROJ"
echo "==> 安装 ohpm 依赖"
ohpm install --all 2>&1 | tail -2 || echo "    ⚠️ ohpm install 有警告，继续"

# ---------------------------------------------------------------- 工作区 + 插件链接
echo "==> 准备工作区"
hvigorw --no-daemon --sync >/dev/null 2>&1 || true
WS="$(find "$HOME/.hvigor/project_caches" -maxdepth 2 -type d -name workspace -printf '%T@ %p\n' 2>/dev/null \
      | sort -n | tail -1 | cut -d' ' -f2-)"
[[ -n "$WS" ]] || { echo "❌ 没找到 hvigor 工作区"; exit 1; }
echo "    $WS"

mkdir -p "$WS/node_modules/@ohos"
ln -sfn "$TOOLS/hvigor/hvigor" "$WS/node_modules/@ohos/hvigor"
ln -sfn "$PLUGIN" "$WS/node_modules/@ohos/hvigor-ohos-plugin"
printf '{"dependencies":{"@ohos/hvigor-ohos-plugin":"%s"}}' \
  "$(node -p "require('$PLUGIN/package.json').version")" > "$WS/package.json"

# 坑②：插件按 realpath 找 hvigor，必须让它指向同一份工具链
PLUGIN_NM="$PLUGIN/node_modules/@ohos"
mkdir -p "$PLUGIN_NM"
ln -sfn "$TOOLS/hvigor/hvigor" "$PLUGIN_NM/hvigor"

node -e "require('$WS/node_modules/@ohos/hvigor-ohos-plugin')" \
  || { echo "❌ 插件加载失败，工作区链接没生效"; exit 1; }

# ---------------------------------------------------------------- 构建
echo "==> 构建 HAP"
hvigorw --no-daemon clean assembleHap 2>&1 | tail -8

HAP="$(find . -name '*.hap' -path '*outputs*' | head -1)"
[[ -f "$HAP" ]] || { echo "❌ 没有产出 HAP"; exit 1; }

# ---------------------------------------------------------------- 归档
OUT="../releases/v${VERSION}/OpenBoard-v${VERSION}-harmonyos-unsigned.hap"
mkdir -p "$(dirname "$OUT")"
cp "$HAP" "$OUT"

echo "==> 校验产物"
unzip -p "$OUT" module.json | python3 -c "
import json,sys
a=json.load(sys.stdin)['app']
print(f\"    versionName={a['versionName']} versionCode={a['versionCode']} minAPI={a['minAPIVersion']}\")"
ls -lh "$OUT" | awk '{print "    "$5, $9}'

# HAP 不是可复现构建（包内有构建时间戳），重编一次 hash 就变；
# 目录里若已有校验文件，必须同步刷新，否则线上 SHA256SUM 会对不上。
SUMS="$(dirname "$OUT")/SHA256SUMS.txt"
if [[ -f "$SUMS" ]]; then
  ( cd "$(dirname "$OUT")" && sha256sum $(find . -maxdepth 1 -type f \
      \( -name '*.apk' -o -name '*.hap' -o -name '*.ipa' -o -name '*.zip' \) \
      -printf '%f\n' | sort) > SHA256SUMS.txt )
  echo "==> 已刷新 SHA256SUMS.txt"
fi

echo "✅ 完成：$OUT"
echo "   下一步：bash scripts/publish_release.sh v${VERSION}（hash 变了，需 --replace 或先删旧附件）"
