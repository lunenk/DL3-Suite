#!/bin/sh
# DL3 hotspot 1.5.16 (Claude, 2026-11-28): the state property the Gen5W home screen's AP icon reads.
#   hotspot-home.sh <built svc/hotspot.sh>
# Runs the service's own status() and ap_report()/ap_final() with setprop and the uptime mocked.
set -eu
sh -n "$1"
SVC=$1
DL3_LIB_ONLY=1
. "$SVC"
PATH=/usr/bin:/bin
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
STATE=$T; BB=tool
tool() { "$@"; }
log() { :; }
CLOCK=100
uptime_seconds() { SECONDS_UP=$CLOCK; }
setprop() {
    [ "$#" = 2 ] && [ "$1" = sys.kp.dl3_ap_state ] || { echo "unexpected setprop $*"; exit 1; }
    printf '%s\n' "$2" >> "$T/props"
}
n=0
last() { tail -n 1 "$T/props"; }
expect() {
    n=$((n + 1))
    got=$(last)
    [ "$got" = "$1" ] || { echo "FAIL  $2: expected '$1', got '$got'"; exit 1; }
}
publish() { CLOCK=$((CLOCK + 20)); status "$1"; expect "$CLOCK $2" "$1"; }

AP_LAST=; AP_PUBLISHED_AT=0; LAST_STATUS=; LAST_SYNC=; attempts=0
publish "Android 부팅 완료 대기" "waiting boot"
publish "Checking USB driver and firmware" "waiting boot"
publish "Waiting for USB Wi-Fi" "unrecognized none"
publish "Found 8851bu on 1-1" "waiting usb"
publish "Waiting for a verified 8851bu USB interface" "waiting usb"
publish "dl3ap0 생성 대기" "waiting usb"
publish "AX 보류 · 분리 후 대기" "replug ax-held"
publish "AX 보류 · 연결 후 분리" "replug ax-held"
publish "AX 분리 확인 중" "replug ax-out"
publish "AX900mini 분리 확인 · 다시 연결 가능" "replug ax-back"
publish "Driver load held after an unsuccessful attempt: 8851bu" "driver held"
publish "Driver integrity check failed" "driver integrity"
publish "Kernel refused 8851bu on tcc803x" "driver refused"
publish "Unsupported kernel: tcc803x 4.0" "failed kernel"
publish "지원 대상 DL3 펌웨어 확인 실패" "failed firmware"
publish "여러 AX 장치 연결" "failed multi"
publish "dl3ap0 already belongs to another device" "failed port"
publish "AP startup failed (hostapd/interface)" "failed hostapd"
publish "DHCP server exited during AP startup" "failed dhcp"
publish "AP 설정 적용 실패" "failed conf"
publish "시동 꺼짐 · USB AP 종료" "waiting accoff"
publish "AP active: 8851bu dl3ap0" "ready ok"
LAST_SYNC="부팅 대기"; attempts=1
publish "AP Sync: 부팅 대기" "waiting start"
attempts=6
publish "Waiting for stock Wi-Fi settings or AP startup" "failed start"
LAST_SYNC="순정값 불일치"; attempts=1
publish "AP Sync: 순정값 불일치" "failed sync"
publish "something new" "failed other"

# same state: written again only after 15 s (the home screen counts 90 s without a write as no answer)
attempts=0
publish "AP active: 8851bu dl3ap0" "ready ok"
lines=$(wc -l < "$T/props")
CLOCK=$((CLOCK + 10)); ap_report "$LAST_STATUS"; status "AP active: 8851bu dl3ap0"
n=$((n + 1)); [ "$(wc -l < "$T/props")" = "$lines" ] || { echo "FAIL  repeated within 15 s"; exit 1; }
CLOCK=$((CLOCK + 5)); ap_report "$LAST_STATUS"
expect "$CLOCK ready ok" "repeated after 15 s"

# the service ends: "stopped" with the cause it last reported, or "exit"
end() { ( AP_LAST=$1; CLOCK=500; trap 'ap_final' EXIT; exit 1 ) || :; }
end "driver held"; expect "500 stopped held" "exit after a driver hold"
end "failed firmware"; expect "500 stopped firmware" "exit after a failure"
end "ready ok"; expect "500 stopped exit" "exit while running"
end ""; expect "500 stopped exit" "exit before any report"

# a failing setprop never stops the service's own work
setprop() { return 1; }
AP_LAST=; status "AP active: 8851bu dl3ap0"; n=$((n + 1))
[ "$LAST_STATUS" = "AP active: 8851bu dl3ap0" ] || { echo "FAIL  status line after a failed setprop"; exit 1; }
[ -z "$AP_LAST" ] || { echo "FAIL  a failed setprop counted as written"; exit 1; }
grep -q '^AP active: 8851bu dl3ap0$' "$T/status" || { echo "FAIL  status file"; exit 1; }
# the hooks are in place in the service's loop and exit paths
for line in 'do ap_report "$LAST_STATUS"; sleep 1; done' "trap 'stop_ap; clear_ap_pause; ap_final' EXIT" "    trap 'ap_final' EXIT"; do
    n=$((n + 1)); grep -qF "$line" "$SVC" || { echo "FAIL  missing: $line"; exit 1; }
done
echo "ok    home screen AP state: $n checks"
