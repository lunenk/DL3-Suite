#!/usr/bin/env bash
# Screenshots of the setup screen on an Android 4.4 emulator (Claude, 2026-11-28). A fake nemesis
# (fake-nemesis.sh) answers the app's reads, so each state is drawn as the real app draws it.
# Usage: screens.sh <DL3Setup.apk> <out dir>
set -eu
apk=$1 out=$2
here=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$out"
settle() {   # the emulator reports boot_completed before the framework is done starting
    adb wait-for-device
    for i in $(seq 1 90); do
        [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] \
            && adb shell pm path android 2>/dev/null | grep -q package: && break
        sleep 2
    done
    sleep 15
}
settle
adb root >/dev/null || true; sleep 3; settle
adb remount
trap 'adb logcat -d > "$out/logcat.txt" 2>/dev/null || true' EXIT
adb push "$here/fake-nemesis.sh" /system/xbin/nemesis >/dev/null
adb shell chmod 755 /system/xbin/nemesis
adb install -r "$apk"
if [ -n "${3:-}" ]; then python3 "$here/usb_check.py" "$3" --android; fi
F=/data/local/tmp/fake
tmp=$(mktemp -d)
# Use the released Manager's real result dialog; do not install the NEMESIS engine.
curl -fLsS --retry 2 -o "$tmp/nemesis.zip" https://github.com/xwtk/hmg_nemesis/releases/download/v1.17.2/nemesis-update-1.17.2.zip
printf '%s  %s\n' 65e9f7333018d243142601e507ce5a6a53b8009fd3813de2127e97ccb3a8fa36 "$tmp/nemesis.zip" | sha256sum -c -
unzip -p "$tmp/nemesis.zip" core/NEMESIS.apk > "$tmp/NEMESIS.apk"
adb install -r "$tmp/NEMESIS.apk"
state() {
    # The first four fixture fields are the registry row. pkg-info supplies the version and dependencies.
    adb shell am force-stop kr.dl3.setup
    printf '%s\n' "$1" > "$tmp/version"
    printf '%b' "$2" > "$tmp/pkgs"
    printf '%b' "$3" > "$tmp/queue"
    if [ "$4" = yes ]; then echo '{"overrides":{"allow_network":["k5-dl3-usb-carplay"]}}' > "$tmp/hmgapi.json"
    else echo '{"overrides":{}}' > "$tmp/hmgapi.json"; fi
    printf 'dl3.setup|DL3 통합 설치|0|application\nusb-handler|USB Handler|1|service\nnemesis.update-monitor|Update Monitor|1|service\n' > "$tmp/packages.db"
    cut -d '|' -f1-4 "$tmp/pkgs" >> "$tmp/packages.db"
    adb shell "rm -r $F/nemesis $F/info 2>/dev/null; mkdir -p $F/info $F/nemesis/apps $F/hmgapi/settings; : > $F/calls; : > $F/submissions; chmod 666 $F/calls $F/submissions"
    while IFS='|' read -r id rest; do adb shell "mkdir -p $F/nemesis/apps/$id" </dev/null; done < "$tmp/packages.db"
    adb shell "mkdir -p $F/nemesis/apps/dl3.setup/scripts"
    adb push "$here/../package/scripts/registry.sh" "$F/nemesis/apps/dl3.setup/scripts/registry.sh" >/dev/null
    while IFS='|' read -r id name locked types version depends; do
        printf 'id=%s\nname=%s\npackage-version=%s\ndepends=%s\ninstalled=1\n' \
            "$id" "$name" "$version" "$depends" > "$tmp/info"
        adb push "$tmp/info" "$F/info/$id" >/dev/null
    done < "$tmp/pkgs"
    for f in version queue; do adb push "$tmp/$f" "$F/$f" >/dev/null; done
    adb push "$tmp/packages.db" "$F/nemesis/packages.db" >/dev/null
    adb push "$tmp/hmgapi.json" "$F/hmgapi/settings/hmgapi.json" >/dev/null
    adb shell "chmod -R 755 $F/nemesis $F/info; chmod 755 $F $F/hmgapi $F/hmgapi/settings; chmod 644 $F/version $F/queue $F/hmgapi/settings/hmgapi.json"
}
wait_for_text() {
    local expected=$1
    # Wait for the async status read and first draw on slower emulators.
    for i in $(seq 1 15); do
        adb shell uiautomator dump /data/local/tmp/setup-ui.xml >/dev/null 2>&1 || continue
        if adb shell cat /data/local/tmp/setup-ui.xml | grep -F "text=\"$expected" >/dev/null; then break; fi
        sleep 1
    done
    adb shell cat /data/local/tmp/setup-ui.xml | grep -F "text=\"$expected" >/dev/null || {
        echo "Missing screen text: $expected" >&2
        adb pull /data/local/tmp/setup-ui.xml "$out/failed-ui.xml" >/dev/null
        return 1
    }
    if adb shell cat /data/local/tmp/setup-ui.xml | grep -F 'NEMESIS 매니저로 돌아가기'; then exit 1; fi
}
# The first branch of a new install (built-in Wi-Fi or AX900mini) as if pressed; empty shows the choice.
WIFI_PATH=dongle
show_screen() {
    adb shell am force-stop kr.dl3.setup || { settle; adb shell am force-stop kr.dl3.setup; }
    adb shell am start -n kr.dl3.setup/.Setup ${1:+--ez $1 true} ${WIFI_PATH:+--es wifi_path $WIFI_PATH} >/dev/null
    wait_for_text "$2"
}
shot() {
    show_screen "${2:-}" "${3:-DL3 Wireless LAN AP}"
    adb shell screencap -p /data/local/tmp/shot.png && adb pull /data/local/tmp/shot.png "$out/$1.png" >/dev/null
    echo "$out/$1.png"
}
button_coordinates() {
    adb pull /data/local/tmp/setup-ui.xml "$tmp/ui.xml" >/dev/null
    python3 - "$tmp/ui.xml" "$1" <<'PYTHON'
import re, sys, xml.etree.ElementTree as ET
matches = [n for n in ET.parse(sys.argv[1]).iter("node")
           if sys.argv[2] in (n.get("text"), n.get("content-desc")) and n.get("clickable") == "true"]
button = next((n for n in matches if n.get("class") == "android.widget.Button"), None)
if button is None: button = matches[0]
x0, y0, x1, y1 = map(int, re.findall(r"[0-9]+", button.get("bounds")))
print((x0+x1)//2, (y0+y1)//2)
PYTHON
}
verify_intro() {
    adb pull /data/local/tmp/setup-ui.xml "$tmp/intro.xml" >/dev/null
    python3 - "$tmp/intro.xml" "$1" <<'PYTHON'
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

# Preserve literal attribute line breaks if KitKat's XML serializer did not encode them.
xml = Path(sys.argv[1]).read_text(encoding="utf-8")
xml = re.sub(r'\btext="[^"]*"', lambda attr: attr.group().replace("\n", "&#10;"), xml)
nodes = list(ET.fromstring(xml).iter("node"))
texts = [node.get("text", "") for node in nodes]
assert "DL3 통합 설치" in texts, "Missing installer title"
notice = ("이 패키지는 K5 DL3와 Apple CarPlay 조합에서만 동작을 확인했습니다.\n"
          "무선 랜카드는 ipTIME AX900mini 모델만 테스트했습니다.\n\n"
          "설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다.")
assert any(("\n" + notice + "\n") in ("\n" + body + "\n") for body in texts), "Missing full introductory notice"
# the unplug notice is on the start screen only
for phrase in ("AX900mini가 꽂혀 있으면 뽑아 주세요.", "모든 패키지의 설치가 끝날 때까지 무선랜 동글을 분리해 두세요."):
    assert (sys.argv[2] != "legacy") == any(phrase in body for body in texts), phrase
if sys.argv[2] == "legacy":
    buttons = [node.get("text") for node in nodes if node.get("class") == "android.widget.Button"
               and node.get("package") == "kr.dl3.setup" and node.get("clickable") == "true"]
    assert buttons == ["뒤로", "닫기", "NEMESIS 매니저 열기"], buttons
    assert any("DL3 NEMESIS Wireless CarPlay + TBT" in body for body in texts)
PYTHON
}
verify_navigation() {
    adb pull /data/local/tmp/setup-ui.xml "$tmp/navigation.xml" >/dev/null
    python3 - "$tmp/navigation.xml" "${1:-true}" <<'PYTHON'
import re, sys, xml.etree.ElementTree as ET
nodes = list(ET.parse(sys.argv[1]).iter('node'))
for label in ('뒤로', '닫기'):
    button = next(n for n in nodes if n.get('text') == label and n.get('clickable') == 'true')
    assert button.get('enabled') == sys.argv[2], label
    x0, y0, x1, y1 = map(int, re.findall(r'[0-9]+', button.get('bounds')))
    assert x1 - x0 >= 48 and y1 - y0 >= 48, (label, button.get('bounds'))
PYTHON
}
capture() {
    adb shell screencap -p /data/local/tmp/shot.png
    adb pull /data/local/tmp/shot.png "$out/$1.png" >/dev/null
}
verify_connection_guide() {
    adb pull /data/local/tmp/setup-ui.xml "$tmp/connection.xml" >/dev/null
    python3 - "$tmp/connection.xml" <<'PYTHON'
import sys
import xml.etree.ElementTree as ET

parts = ("모든 패키지의 설치가 끝났습니다.",
         "AX900mini를 꽂아 주세요.",
         "아이폰을 차량의 무선 CarPlay에 연결해 주세요.",
         "연결되면 그 상태를 2분 이상 유지해 주세요.",
         "연결이 끊기면 다시 연결된 때부터 2분을 세어 주세요.")
guides = [node.get("text", "") for node in ET.parse(sys.argv[1]).iter("node")]
guide = next(text for text in guides if parts[0] in text)
positions = [guide.index(phrase) for phrase in parts]
assert positions == sorted(positions), guide
PYTHON
}
hmg='hmgapi|HMG-API|0|application|1.1.0|\n'
ap_old='dl3.carplay.hotspot|DL3 USB Wi-Fi Hotspot|0|service,application|1.5.16|\n'
ap='dl3.carplay.hotspot|DL3 Wireless LAN AP|0|service,application|1.1.1|usb-handler@>=1.17.1\n'
cp_old='hmgapi.k5-dl3-usb-carplay|DL3 NEMESIS Wireless CarPlay + TBT|0|application|1.98.3|dl3.carplay.hotspot@>=1.5.16,hmgapi@>=1.0.99.10\n'
cp='hmgapi.k5-dl3-usb-carplay|DL3 Wireless CarPlay + AA|0|application|1.1.0|usb-handler@>=1.17.1,hmgapi@>=1.0.99.10,!hmgapi.dl3-stock-ap-aa\n'
home='kr.drive.home|드라이브 홈|0|application|1.1.1|usb-handler@>=1.17.1\n'
# NEMESIS opens its result dialog after the USB script has launched Setup.
# Closing that independent task must reveal Setup without a manual app launch.
state 1.17.1 "$hmg" '' no
WIFI_PATH=
show_screen "" "AX900mini 있음"
adb shell am start -W -n com.nemesis.manager/.DialogActivity --es nemesis_mode result_ok --es session_dir /data/local/tmp/dl3-ui-reply >/dev/null
wait_for_text "Operation completed successfully."
capture "usb-1-complete-dialog"
coordinates=$(button_coordinates "OK")
adb shell input tap $coordinates
wait_for_text "AX900mini 있음"
verify_navigation
capture "usb-2-auto-open-setup"
WIFI_PATH=dongle
for size in 1280x456 800x480; do
    adb shell wm size $size
    adb shell wm density 160
    state 1.16.9 'hmgapi|HMG-API|0|application|1.0.99.8|\n' '' no
    shot "$size-1-missing"
    state 1.17.1 "$hmg$ap_old" '' yes
    shot "$size-0-start" "" "설치 시작"
    verify_intro normal
    # the guide's own scroll bar (GuideScroll): drag the guide up and capture where it ends
    w=${size%x*} h=${size#*x}
    adb shell input swipe $((w * 7 / 10)) $((h * 3 / 4)) $((w * 7 / 10)) $((h / 4)) 400
    sleep 1
    adb shell screencap -p /data/local/tmp/shot.png && adb pull /data/local/tmp/shot.png "$out/$size-0-start-scrolled.png" >/dev/null
    shot "$size-2-install" started "DL3 Wireless LAN AP 업데이트"
    state 1.17.1 "$hmg$ap_old$cp_old" '' no
    shot "$size-3-blocked" "" "NEMESIS 매니저 열기"
    verify_intro legacy
    verify_navigation
    # An unsupported CarPlay row must not trap an otherwise valid Home update.
    cp_unknown='hmgapi.k5-dl3-usb-carplay|DL3 Wireless CarPlay + AA|0|application|9.9|hmgapi@>=1.0.99.10\n'
    home_old='kr.drive.home|드라이브 홈|0|application|1.0.8|usb-handler@>=1.17.1\n'
    state 1.17.1 "$hmg$ap$cp_unknown$home_old" '' yes
    show_screen started "설치된 버전 9.9"
    verify_navigation
    capture "$size-select-1-blocked-carplay"
    coordinates=$(button_coordinates "드라이브 홈 1.1.1 업데이트")
    adb shell input tap $coordinates
    wait_for_text "드라이브 홈 업데이트"
    capture "$size-select-2-home-update"
    verify_navigation
    # Back returns to the automatic step without submitting anything.
    coordinates=$(button_coordinates "뒤로")
    adb shell input tap $coordinates
    wait_for_text "설치된 버전 9.9"
    # Completed rows can also be inspected without offering a reinstall.
    coordinates=$(button_coordinates "DL3 Wireless LAN AP 1.1.1, 완료")
    adb shell input tap $coordinates
    wait_for_text "현재 버전 1.1.1"
    capture "$size-select-3-installed-ap"
    coordinates=$(button_coordinates "닫기")
    adb shell input tap $coordinates
    sleep 1
    adb shell uiautomator dump /data/local/tmp/setup-ui.xml >/dev/null 2>&1
    if adb shell cat /data/local/tmp/setup-ui.xml | grep -F 'package="kr.dl3.setup"'; then exit 1; fi
    adb pull "$F/calls" "$tmp/calls" >/dev/null
    if grep -E '^queue (add|uninstall|delete)' "$tmp/calls"; then exit 1; fi
    state 1.17.1 "$hmg" '4 running install dl3.carplay.hotspot rc=0 unclean=0\n5 queued install hmgapi.k5-dl3-usb-carplay rc=0 unclean=0\n' no
    adb shell "> $F/calls"
    shot "$size-4-busy" started "설치하는 중"
    verify_navigation
    sleep 3
    adb pull "$F/calls" "$tmp/calls" >/dev/null
    test "$(grep -c '^queue list$' "$tmp/calls")" -ge 2
    if grep -v '^queue list$' "$tmp/calls"; then exit 1; fi
    state 1.17.1 "$hmg$ap$cp$home" '' yes
    shot "$size-5-done" started "설치 완료"
    verify_connection_guide
    shot "$size-6-remove" removing "CarPlay 제거"
done
# The photo's beta.6 registration is normalized; Home can be chosen before updating it.
cp_synced='hmgapi.k5-dl3-usb-carplay|DL3 Wireless CarPlay + AA|0|application|1.0.98.6|hmgapi@>=1.0\n'
state 1.17.1 "$hmg$ap$cp_synced$home_old" '' yes
show_screen started "DL3 Wireless CarPlay + AA 업데이트"
capture "select-4-photo-beta6-normalized"
coordinates=$(button_coordinates "드라이브 홈 1.1.1 업데이트")
adb shell input tap $coordinates
wait_for_text "드라이브 홈 업데이트"
coordinates=$(button_coordinates "드라이브 홈 업데이트")
# A registry change after selecting Home must block the stale action too.
adb shell "mkdir $F/nemesis/apps/unregistered.test"
adb shell input tap $coordinates
wait_for_text "다시 조회"
adb pull "$F/calls" "$tmp/calls" >/dev/null
if grep -E '^queue (add|uninstall|delete)' "$tmp/calls"; then exit 1; fi
# A valid independent Home update submits only that package, even with unknown CarPlay.
state 1.17.1 "$hmg$ap$cp_unknown$home_old" '' yes
show_screen started "설치된 버전 9.9"
coordinates=$(button_coordinates "드라이브 홈 1.1.1 업데이트")
adb shell input tap $coordinates
wait_for_text "드라이브 홈 업데이트"
coordinates=$(button_coordinates "드라이브 홈 업데이트")
adb shell "touch $F/hold-add"
adb shell input tap $coordinates
for i in $(seq 1 15); do
    if adb shell cat "$F/submissions" | grep -F '/payload/kr.drive.home.zip' >/dev/null; then break; fi
    sleep 1
done
adb shell uiautomator dump /data/local/tmp/setup-ui.xml >/dev/null 2>&1
verify_navigation false
adb shell input keyevent 4
adb shell uiautomator dump /data/local/tmp/setup-ui.xml >/dev/null 2>&1
verify_navigation false
capture "select-5-submitting"
# Leaving and resuming during submission must preserve the command's eventual result.
adb shell input keyevent 3
adb shell am start -n kr.dl3.setup/.Setup >/dev/null
adb shell uiautomator dump /data/local/tmp/setup-ui.xml >/dev/null 2>&1
verify_navigation false
adb shell "rm $F/hold-add"
wait_for_text "queued 1 kr.drive.home.zip"
adb pull "$F/calls" "$tmp/calls" >/dev/null
test "$(grep -c '^queue add$' "$tmp/calls")" = 1
if grep -E '^queue (uninstall|delete)' "$tmp/calls"; then exit 1; fi
adb pull "$F/submissions" "$tmp/submissions" >/dev/null
test "$(tr -d '\r' < "$tmp/submissions")" = /data/nemesis/apps/dl3.setup/payload/kr.drive.home.zip
state 1.17.1 "$hmg$ap$cp_unknown$home" '' yes
show_screen started "설치된 버전 9.9"
coordinates=$(button_coordinates "드라이브 홈 1.1.1, 완료")
adb shell input tap $coordinates
wait_for_text "다시 시작"
capture "select-6-home-only-restart"
adb shell pm clear kr.dl3.setup >/dev/null
# Recreate the Activity while queue submission is held. The new instance must wait
# for the same process-wide executor rather than submitting the package twice.
state 1.17.1 "$hmg$ap$cp_unknown$home_old" '' yes
show_screen started "설치된 버전 9.9"
coordinates=$(button_coordinates "드라이브 홈 1.1.1 업데이트")
adb shell input tap $coordinates
wait_for_text "드라이브 홈 업데이트"
coordinates=$(button_coordinates "드라이브 홈 업데이트")
adb shell "touch $F/hold-add; chmod 666 $F/queue"
adb shell input tap $coordinates
for i in $(seq 1 15); do
    if adb shell cat "$F/submissions" | grep -F '/payload/kr.drive.home.zip' >/dev/null; then break; fi
    sleep 1
done
adb shell wm size 1280x456
wait_for_text "설치 상태 확인"
if adb shell cat /data/local/tmp/setup-ui.xml | grep -F 'text="드라이브 홈 업데이트"'; then exit 1; fi
capture "select-7-recreated-during-submission"
adb shell "rm $F/hold-add"
wait_for_text "설치하는 중"
verify_navigation
coordinates=$(button_coordinates "닫기")
adb shell input tap $coordinates
sleep 1
adb shell cat "$F/queue" | grep -F '9 queued install kr.drive.home rc=0 unclean=0' >/dev/null
adb pull "$F/submissions" "$tmp/submissions" >/dev/null
test "$(tr -d '\r' < "$tmp/submissions")" = /data/nemesis/apps/dl3.setup/payload/kr.drive.home.zip
adb shell pm clear kr.dl3.setup >/dev/null
# The install button was drawn while the registry was valid. A directory appearing
# before the press must block queue submission and refresh the displayed step.
state 1.17.1 "$hmg" '' no
shot "before-stale-press" started
coordinates=$(button_coordinates "DL3 Wireless LAN AP 설치")
adb shell "mkdir $F/nemesis/apps/kr.drive.home"
adb shell input tap $coordinates
for i in $(seq 1 15); do
    adb shell uiautomator dump /data/local/tmp/setup-ui.xml >/dev/null 2>&1 || continue
    if adb shell cat /data/local/tmp/setup-ui.xml | grep -F 'text="다시 조회"' >/dev/null; then break; fi
    sleep 1
done
adb shell cat /data/local/tmp/setup-ui.xml | grep -F 'text="다시 조회"' >/dev/null

# A 3-row registry with working package folders must not offer an install/removal.
state 1.17.1 '' '' no
for id in battery.watchdog bluetooth.pan dl3.carplay.hotspot hmgapi hmgapi.k5-dl3-usb-carplay hmgapi.nemesis-shortcut kr.drive.home local.hkmc.factory82; do
    adb shell "mkdir $F/nemesis/apps/$id"
done
shot "incomplete-registry" "" "설치 상태 확인"
adb shell cat /data/local/tmp/setup-ui.xml | grep -F 'text="다시 조회"' >/dev/null
adb pull "$F/nemesis/packages.db" "$tmp/actual.db" >/dev/null
cmp "$tmp/packages.db" "$tmp/actual.db"
adb pull "$F/calls" "$tmp/calls" >/dev/null
if grep -E '^pkg-list|^queue (add|uninstall|delete)' "$tmp/calls"; then exit 1; fi
# Exercise the reboot-pending guide after one successful install in the fake queue.
# A missing Home package is the last install step. The stub reports success so the
# setup's normal action handler records its pending reboot before the next read.
state 1.17.1 "$hmg$ap$cp" '' yes
show_screen started "드라이브 홈 설치"
coordinates=$(button_coordinates "드라이브 홈 설치")
adb shell input tap $coordinates
wait_for_text "queued 1 kr.drive.home.zip"
state 1.17.1 "$hmg$ap$cp$home" '' yes
for size in 1280x456 800x480; do
    adb shell wm size "$size"
    show_screen started "다시 시작"
    verify_connection_guide
    adb shell screencap -p /data/local/tmp/shot.png && adb pull /data/local/tmp/shot.png "$out/$size-7-restart.png" >/dev/null
    # the confirmation dialog, then back out of it
    coordinates=$(button_coordinates "다시 시작")
    adb shell input tap $coordinates
    wait_for_text "내비게이션을 다시 시작할까요?"
    adb shell screencap -p /data/local/tmp/shot.png && adb pull /data/local/tmp/shot.png "$out/$size-8-restart-dialog.png" >/dev/null
    adb shell input keyevent 4
done
# Start the next test run without the reboot marker created by the fake install.
adb shell pm clear kr.dl3.setup >/dev/null
# A fresh install, one screen per package step, for the README's install guide (Claude, 2026-11-29).
adb shell wm size 1280x456
state 1.17.1 "$hmg" '' no
shot "install-1-start" "" "설치 시작"
shot "install-2-lan-ap" started "DL3 Wireless LAN AP 설치"
# press it: the fake queue then lists the job (as NEMESIS does), and the busy screen keeps the step list it came from
coordinates=$(button_coordinates "DL3 Wireless LAN AP 설치")
adb shell chmod 666 $F/queue
adb shell input tap $coordinates
wait_for_text "설치하는 중"
sleep 1
adb shell screencap -p /data/local/tmp/shot.png && adb pull /data/local/tmp/shot.png "$out/install-2-busy.png" >/dev/null
adb shell pm clear kr.dl3.setup >/dev/null
state 1.17.1 "$hmg$ap" '' no
shot "install-3-carplay" started "DL3 Wireless CarPlay + AA 설치"
state 1.17.1 "$hmg$ap$cp" '' no
shot "install-4-home" started "드라이브 홈 설치"
state 1.17.1 "$hmg$ap$cp$home" '' no
shot "install-5-network" started "연결 허용"
# Built-in Wi-Fi found, maybe there, or not there (Claude, 2026-11-29): which packages the setup puts on.
# The chip is faked the way Setup.builtInWifi() looks for it: HMG-API's wifi-chip file, or the Broadcom driver only.
stock='hmgapi.dl3-stock-ap|DL3 Stock AP|0|application|1.1.0|usb-handler@>=1.17.1,hmgapi@>=1.0.99.10\n'
driver="/system/wifi/bcmdhd.ko /system/wifi/fw_bcmdhd.bin /system/etc/permissions/com.hkmc.software.wifi.module.xml"   # all three, as HMG-API asks
feature=/system/etc/permissions/com.hkmc.software.wifihotspot.xml
adb shell pm clear kr.dl3.setup >/dev/null
adb shell "mkdir -p /data/hmgapi/public && : > /data/hmgapi/public/wifi-chip && chmod 755 /data/hmgapi /data/hmgapi/public && chmod 644 /data/hmgapi/public/wifi-chip"
state 1.17.1 "$hmg" '' no
WIFI_PATH=
shot "wifi-found-1-start" "" "순정 Wi-Fi 모듈 있음"
adb shell cat /data/local/tmp/setup-ui.xml | grep -F 'Hooks on' >/dev/null   # HMG-API's hooks, checked before starting
adb shell cat /data/local/tmp/setup-ui.xml | grep -F 'Wi-Fi 모듈을 찾았습니다.' >/dev/null
WIFI_PATH=stock
shot "wifi-found-2-stock" started "DL3 Stock AP 설치"
state 1.17.1 "$hmg$stock" '' no
shot "wifi-found-3-carplay" started "DL3 Wireless CarPlay + AA 설치"
state 1.17.1 "$hmg$stock$cp" '' no
shot "wifi-found-4-home" started "드라이브 홈 설치"
state 1.17.1 "$hmg$stock$cp$home" '' no
shot "wifi-found-5-network" started "연결 허용"
state 1.17.1 "$hmg$stock$cp$home" '' yes
shot "wifi-found-6-done" started "설치 완료"
adb shell cat /data/local/tmp/setup-ui.xml | grep -F 'Hooks on' >/dev/null
adb shell "rm /data/hmgapi/public/wifi-chip; mkdir -p /system/wifi; for f in $driver; do : > \$f; chmod 644 \$f; done"
adb shell pm clear kr.dl3.setup >/dev/null
state 1.17.1 "$hmg" '' no
WIFI_PATH=
shot "wifi-maybe-1-start" "" "순정 Wi-Fi 모듈 있음"
adb shell cat /data/local/tmp/setup-ui.xml | grep -F '차량의 Wi-Fi 모듈이 NONE 입니다.' >/dev/null
WIFI_PATH=stock
# after the restart: the hotspot feature is on, three minutes have passed, and still no chip
adb shell ": > $feature && chmod 644 $feature"
until [ "$(adb shell cat /proc/uptime | cut -d. -f1)" -gt 190 ]; do sleep 5; done   # Plan.WIFI_WAIT_SECONDS
state 1.17.1 "$hmg$stock$cp$home" '' yes
shot "wifi-maybe-2-nochip" started "무선랜카드로 설치"
adb shell "rm $driver $feature"
adb shell pm clear kr.dl3.setup >/dev/null
state 1.17.1 "$hmg" '' no
WIFI_PATH=
shot "wifi-none-1-start" "" "AX900mini 있음"
WIFI_PATH=dongle
shot "wifi-none-2-lan-ap" started "DL3 Wireless LAN AP 설치"
# Removal, one screen per step, for the README (Claude, 2026-11-29).
state 1.17.1 "$hmg$ap$cp$home" '' yes
shot "remove-0-start" "" "설치 상태 확인"
coordinates=$(button_coordinates "제거")
adb shell input tap $coordinates
wait_for_text "설치한 기능을 제거할까요?"
adb shell screencap -p /data/local/tmp/shot.png && adb pull /data/local/tmp/shot.png "$out/remove-0-dialog.png" >/dev/null
coordinates=$(button_coordinates "제거 시작")
adb shell input tap $coordinates
wait_for_text "CarPlay 제거"
sleep 1
adb shell screencap -p /data/local/tmp/shot.png && adb pull /data/local/tmp/shot.png "$out/remove-1-carplay.png" >/dev/null
state 1.17.1 "$hmg$ap$home" '' yes
shot "remove-2-hotspot" removing "핫스팟 제거"
state 1.17.1 "$hmg$home" '' yes
shot "remove-3-home" removing "드라이브 홈 제거"
# press it: the fake queue accepts the uninstall, so the app owes a restart at the end
coordinates=$(button_coordinates "드라이브 홈 제거")
adb shell input tap $coordinates
wait_for_text "queued 1 kr.drive.home"
state 1.17.1 "$hmg" '' yes
shot "remove-4-network" removing "허용 해제"
state 1.17.1 "$hmg" '' no
shot "remove-5-restart" removing "다시 시작"
adb shell pm clear kr.dl3.setup >/dev/null
adb shell wm size reset; adb shell wm density reset
