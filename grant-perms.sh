#!/bin/bash
# Muse TV 免点击授权：用户口头说“是/授权”后，Muse 经已配对 ADB 直接开全部权限。
# 用法: grant-perms.sh <adb设备地址，如 127.0.0.1:15556 或 <电视IP>:5555>
# 前提: 该电视 ADB 已配对/已授权这台电脑。无 ADB 通道的电视仍须在系统设置页手动开（Android 限制，应用自身无法静默开无障碍/装应用/全部文件）。
set -e
ADB=${ADB:-$HOME/workspace/tv/apple-tv/platform-tools/adb}
D=${1:?usage: grant-perms.sh <adb-device>}
P=com.feige.musetv
"$ADB" connect "$D" >/dev/null 2>&1 || true
CUR=$("$ADB" -s "$D" shell settings get secure enabled_accessibility_services | tr -d '\r')
case ":$CUR:" in
  *":$P/"*) echo "accessibility already enabled" ;;
  null|"") "$ADB" -s "$D" shell settings put secure enabled_accessibility_services "$P/$P.ControlService" ;;
  *) "$ADB" -s "$D" shell settings put secure enabled_accessibility_services "$CUR:$P/$P.ControlService" ;;
esac
"$ADB" -s "$D" shell settings put secure accessibility_enabled 1
"$ADB" -s "$D" shell appops set --uid "$P" REQUEST_INSTALL_PACKAGES allow
"$ADB" -s "$D" shell appops set --uid "$P" MANAGE_EXTERNAL_STORAGE allow
echo "granted: accessibility + install + all-files"
"$ADB" -s "$D" shell settings get secure enabled_accessibility_services
