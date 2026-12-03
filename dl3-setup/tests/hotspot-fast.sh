#!/bin/sh
# LAN AP 1.1.0-beta.1 (Claude, 2026-12-01): the proven-dongle fast start. beta.2: normal priority for the children too.
#   hotspot-fast.sh <built svc/hotspot.sh>
# Runs the service's own proven_*, stock_profile, verify_cached and ax_short_trip with the Android calls mocked.
set -eu
sh -n "$1"
DL3_LIB_ONLY=1
. "$1"
PATH=/usr/bin:/bin
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
STATE=$T; BB=tool; boot_id=boot-1
tool() { "$@"; }
log() { :; }
fail() { echo "FAIL  $*"; exit 1; }
CLOCK=100
uptime_seconds() { SECONDS_UP=$CLOCK; }
cp_count() { echo 0; }
BOOTED=0
getprop() { case "$1" in sys.boot_completed) echo "$BOOTED" ;; *) echo ;; esac; }
sync_state() { LAST_SYNC=$1; }

MODULE=8851bu; vendor=0bda; product=b851
READY=1; AP_SRC=live; GOOD_SINCE=; GOOD_COUNTED=; DG_HA_HWMODE=a; DG_HA_CHANNEL=149

# good boots are counted once per boot, after 120 s on the live profile
! fast_dongle || fail "no record yet"
proven_check; CLOCK=219; proven_check
[ ! -e "$T/proven-8851bu" ] || fail "counted before 120 s"
CLOCK=220; proven_check
[ "$(cat "$T/proven-8851bu")" = "0bda:b851 1 0 a 149 boot-1" ] || fail "first good boot: $(cat "$T/proven-8851bu")"
CLOCK=400; proven_check
[ "$(cat "$T/proven-8851bu")" = "0bda:b851 1 0 a 149 boot-1" ] || fail "counted twice in one boot"
! fast_dongle || fail "fast after one good boot"
boot_id=boot-2; GOOD_SINCE=; GOOD_COUNTED=; AP_SRC=cached; CLOCK=100
proven_check; CLOCK=300; proven_check
[ "$(cat "$T/proven-8851bu")" = "0bda:b851 1 0 a 149 boot-1" ] || fail "cached start counted"
AP_SRC=live; proven_check; CLOCK=420; proven_check
[ "$(cat "$T/proven-8851bu")" = "0bda:b851 2 0 a 149 boot-2" ] || fail "second good boot"
fast_dongle || fail "not fast after two good boots"
product=b831; ! fast_dongle || fail "another dongle id"; product=b851
MODULE=88x2bu; ! fast_dongle || fail "another module"; MODULE=8851bu

# before Android: the stock file's SSID/key and the last good channel
SRC_DEF=$T/softap.conf; SRC_ALT=$T/none
src_pick() { S2=car; S4=secret12; NS=4; }
READY=0
stock_profile || fail "cached profile refused"
[ "$PROFILE_SOURCE:$PROFILE_BOOT:$DG_HA_HWMODE:$DG_HA_CHANNEL:$S2" = "cached:0:a:149:car" ] || fail "cached profile"
[ "$DG_HA_HTCAP" = '[HT40+][SHORT-GI-20][SHORT-GI-40]' ] || fail "cached HT"
get_ap_profile || fail "get_ap_profile refused the cached profile"
src_pick() { NS=0; S2=; S4=; return 1; }
! stock_profile || fail "no stock file"
src_pick() { S2=car; S4=secret12; NS=4; }
product=b831; ! get_ap_profile || fail "cached profile for an unproven dongle"; product=b851

# after Android: the live lookup keeps a matching AP and restarts a different one
starts=0; stops=0
start_ap() { starts=$((starts + 1)); READY=1; AP_SRC=$PROFILE_SOURCE; }
stop_ap() { stops=$((stops + 1)); READY=0; }
LIVE=ok
stock_profile() {
    case "$LIVE" in
        ok) PROFILE_BOOT=1; PROFILE_SOURCE=live; DG_HA_CHANNEL=${LIVE_CH:-149} ;;
        down) PROFILE_BOOT=0; PROFILE_SOURCE=; PROFILE_NOTE="조회 실패 rc=1"; return 1 ;;
        diff) PROFILE_BOOT=0; PROFILE_SOURCE=; PROFILE_NOTE="순정값 불일치"; return 1 ;;
    esac
}
MATCH=0
config_matches_profile() { [ "$MATCH" = 1 ]; }
READY=1; AP_SRC=cached; VERIFY_TRIES=0
verify_cached; [ "$VERIFY_TRIES:$starts:$stops:$AP_SRC" = "0:0:0:cached" ] || fail "checked before Android"
BOOTED=1; LIVE=down
verify_cached; [ "$VERIFY_TRIES:$starts:$stops:$AP_SRC" = "1:0:0:cached" ] || fail "lookup not ready"
LIVE=ok; MATCH=1
verify_cached; [ "$starts:$stops:$AP_SRC:$LAST_SYNC" = "0:0:live:빠른 시작 확인 ch149" ] || fail "match"
verify_cached; [ "$VERIFY_TRIES" = 2 ] || fail "checked again after a match"
AP_SRC=cached; MATCH=0; LIVE_CH=153
verify_cached; [ "$starts:$stops:$AP_SRC" = "1:1:live" ] || fail "restart on a different channel"
AP_SRC=cached; LIVE=diff
verify_cached; [ "$starts:$stops:$READY:$LAST_SYNC" = "1:2:0:순정값 불일치" ] || fail "stock mismatch"

# A working CarPlay transport ends stock-profile verification for this AP lifetime.
starts=0; stops=0; READY=1; AP_SRC=cached; ACTIVE_MODE=a; ACTIVE_CHANNEL=149
cp_count() { echo query >> "$T/transport-queries"; cat "$T/sessions"; }
echo 1 > "$T/sessions"
stock_profile() { echo called > "$T/stock-queried"; return 1; }
verify_cached
[ "$AP_SRC:$starts:$stops" = linked:0:0 ] || fail "connected AP restarted"
[ ! -e "$T/stock-queried" ] || fail "stock queried after connection"
verify_cached; verify_cached
[ "$(wc -l < "$T/transport-queries" | tr -d ' ')" = 1 ] || fail "verified again after connection"

# The phone can connect while the live lookup is running; keep its established channel.
AP_SRC=cached; MATCH=0
echo 0 > "$T/sessions"
stock_profile() { echo 1 > "$T/sessions"; PROFILE_BOOT=1; PROFILE_SOURCE=live; DG_HA_CHANNEL=153; }
verify_cached
[ "$AP_SRC:$starts:$stops:$DG_HA_CHANNEL" = linked:0:0:149 ] || fail "connection during lookup restarted AP"

# a proven AX900mini after a short trip: not held twice in a row, the third time held and forgotten
AX_PENDING=$T/ax-start.pending
printf '0bda:b851 2 0 a 149 boot-2\n' > "$T/proven-8851bu"
for n in 1 2; do
    echo "boot-x active" > "$AX_PENDING"; AX_HELD=1; prev_step=active
    ax_short_trip
    [ "$AX_HELD" = 0 ] && [ ! -e "$AX_PENDING" ] || fail "short trip $n held"
    [ "$(cat "$T/proven-8851bu")" = "0bda:b851 2 $n a 149 boot-2" ] || fail "short count $n"
done
echo "boot-x active" > "$AX_PENDING"; AX_HELD=1; prev_step=active
ax_short_trip
[ "$AX_HELD" = 1 ] && [ -e "$AX_PENDING" ] && [ ! -e "$T/proven-8851bu" ] || fail "third short trip"
printf '0bda:b851 3 0 a 149 boot-2\n' > "$T/proven-8851bu"
AX_HELD=1; prev_step=driver
ax_short_trip
[ "$AX_HELD" = 1 ] && [ ! -e "$T/proven-8851bu" ] || fail "stop before an active AP"
printf '0bda:b851 1 0 a 149 boot-2\n' > "$T/proven-8851bu"
AX_HELD=1; prev_step=active
ax_short_trip
[ "$AX_HELD" = 1 ] || fail "short trip with one good boot"

# a good boot resets the short-trip count
printf '0bda:b851 2 1 a 149 boot-2\n' > "$T/proven-8851bu"
boot_id=boot-3; READY=1; AP_SRC=live; GOOD_SINCE=; GOOD_COUNTED=; DG_HA_CHANNEL=149; CLOCK=0
proven_check; CLOCK=120; proven_check
[ "$(cat "$T/proven-8851bu")" = "0bda:b851 3 0 a 149 boot-3" ] || fail "good boot after a short trip"

# broken records are ignored
for bad in "0bda:b851 x 0 a 149 b" "0bda:b851 2 0 a 14 b" "0bda:b851 2 0 g 36 b" "0bda:b851 2 0 n 149 b" "0bda:b851 2" "0bda:b851 2 0 a 0149 b"; do
    printf '%s\n' "$bad" > "$T/proven-8851bu"
    ! proven_read 8851bu || fail "accepted '$bad'"
done
# beta.2: back to normal priority takes the hostapd/dnsmasq started at -10 along
RENICE=
renice() { RENICE="$*"; }
RENICED=1; HA=11; DH=12
normal_priority
[ "$RENICED:$RENICE" = "0:0 -p $$ 11 12" ] || fail "normal priority: $RENICED:$RENICE"
RENICED=1; HA=; DH=
normal_priority
[ "$RENICE" = "0 -p $$" ] || fail "normal priority without an AP: $RENICE"

echo "proven dongle fast start passed"
