#!/bin/sh
# Shutdown and leftover cleanup of the AP service's own hostapd/dnsmasq.
#   hotspot-stop.sh <built svc/hotspot.sh>
# NEMESIS 1.17.2 svc_stop: TERM to the service shell, 200 ms, then KILL; the children get no signal.
# The stand-ins are a POSIX shell started under the names hostapd and dnsmasq (same /proc comm),
# with the real command-line markers. No radio, USB or DHCP is involved.
set -eu
SVC=$(cd "$(dirname "$1")" && pwd)/$(basename "$1")
sh -n "$SVC"
T=$(mktemp -d)
# A real shell binary for the stand-ins (not a busybox multi-call link, whose name selects the applet).
SHELL_BIN=${TEST_SHELL:-$(command -v sh)}
cleanup() {
    for pid in $(cat "$T"/pid.* 2>/dev/null); do kill -9 "$pid" 2>/dev/null || :; done
    rm -rf "$T"
}
trap cleanup EXIT
ln -s "$SHELL_BIN" "$T/hostapd"
ln -s "$SHELL_BIN" "$T/dnsmasq"
OUR_CONF=/data/misc/wifi/dl3.carplay.hotspot/hostapd.conf
# Like a daemon, a stand-in needs a moment (0.5 s or more, whatever the shell) to exit after TERM.
IDLE='trap "sleep 0.5; exit 0" TERM; while :; do sleep 1; done'
n=0

# Running: not a zombie, same name. Orphans are reaped by init, so a gone PID also counts as stopped.
running() {
    [ -r "/proc/$1/stat" ] || return 1
    read -r _p comm state _rest < "/proc/$1/stat" || return 1
    [ "$comm" = "($2)" ] && [ "$state" != Z ]
}

wait_stopped() {
    tries=0
    while running "$1" "$2"; do
        [ "$tries" -lt 30 ] || return 1
        sleep 0.1; tries=$((tries + 1))
    done
}

# 1. NEMESIS stop sequence on a running service: both children must stop with it.
cat > "$T/service.sh" <<EOF
DL3_LIB_ONLY=1
. "$SVC"
PATH='$PATH'
BB=tool; tool() { "\$@"; }
STATE='$T/state'; mkdir -p "\$STATE"
READY=1
setprop() { :; }
"$T/hostapd" -c '$IDLE' hostapd '$OUR_CONF' & HA=\$!
"$T/dnsmasq" -c '$IDLE' dnsmasq --interface=dl3ap0 & DH=\$!
echo "\$\$ \$HA \$DH" > '$T/pid.service.tmp'; mv '$T/pid.service.tmp' '$T/pid.service'
trap 'stop_ap' EXIT
trap 'exit 0' TERM INT HUP
while :; do sleep 30 & wait \$!; done
EOF
"$SHELL_BIN" "$T/service.sh" &
tries=0
until [ -s "$T/pid.service" ]; do
    [ "$tries" -lt 50 ] || { echo "FAIL  service fixture did not start"; exit 1; }
    sleep 0.1; tries=$((tries + 1))
done
read -r service host dns < "$T/pid.service"
running "$host" hostapd && running "$dns" dnsmasq || { echo "FAIL  stand-ins not running"; exit 1; }
kill -TERM "$service"
sleep 0.2
kill -KILL "$service" 2>/dev/null || :
wait "$service" 2>/dev/null || :
n=$((n + 1)); wait_stopped "$host" hostapd || { echo "FAIL  hostapd outlived a 200 ms NEMESIS stop"; exit 1; }
n=$((n + 1)); wait_stopped "$dns" dnsmasq || { echo "FAIL  dnsmasq outlived a 200 ms NEMESIS stop"; exit 1; }

# 2. Leftovers from a KILLed service: only this package's orphans are stopped at service start.
DL3_LIB_ONLY=1
. "$SVC"
PATH=/usr/bin:/bin:$PATH
BB=tool; tool() { "$@"; }
STATE=$T/state; OPTIONS=$T/none.json
WIF=dl3ap0; CONF=$OUR_CONF

orphan() {
    # The subshell exits at once, so the stand-in is reparented to init (or the nearest subreaper).
    ( "$T/$2" -c "$IDLE" "$2" "$3" & echo $! > "$T/pid.$1" )
    tries=0
    until [ -s "$T/pid.$1" ] && read -r pid < "$T/pid.$1" && running "$pid" "$2" &&
        read -r _p _c _s parent _rest < "/proc/$pid/stat" && [ "$parent" != "$$" ]; do
        [ "$tries" -lt 50 ] || { echo "FAIL  orphan $1 not set up"; exit 1; }
        sleep 0.1; tries=$((tries + 1))
    done
    eval "$1=$pid"
}
orphan our_host hostapd "$OUR_CONF"
orphan our_dns dnsmasq --interface=dl3ap0
orphan other_host hostapd /data/misc/wifi/hostapd.conf
orphan other_dns dnsmasq --interface=wlan0
"$T/hostapd" -c "$IDLE" hostapd "$OUR_CONF" & own_child=$!
echo "$own_child" > "$T/pid.own_child"

# The service checks for init (PPID 1). A CI runner may reparent orphans to a subreaper instead;
# treat that PID as init here only.
read -r _p _c _s reaper _rest < "/proc/$our_host/stat"
if [ "$reaper" != 1 ]; then
    real_process_child() {
        case "$1" in ''|*[!0-9]*) return 1 ;; esac
        [ -r "/proc/$1/stat" ] && read -r child comm state ppid rest < "/proc/$1/stat" &&
            [ "$comm" = "($2)" ] && [ "$state" != Z ] &&
            { [ "$ppid" = "$3" ] || { [ "$3" = 1 ] && [ "$ppid" = "$reaper" ]; }; }
    }
    process_child() { real_process_child "$@"; }
fi

stop_orphans
n=$((n + 1)); wait_stopped "$our_host" hostapd || { echo "FAIL  our orphaned hostapd survived"; exit 1; }
n=$((n + 1)); wait_stopped "$our_dns" dnsmasq || { echo "FAIL  our orphaned dnsmasq survived"; exit 1; }
n=$((n + 1)); running "$other_host" hostapd || { echo "FAIL  another hostapd (stock config) was stopped"; exit 1; }
n=$((n + 1)); running "$other_dns" dnsmasq || { echo "FAIL  another dnsmasq (other interface) was stopped"; exit 1; }
n=$((n + 1)); running "$own_child" hostapd || { echo "FAIL  a hostapd that is not an orphan was stopped"; exit 1; }
# Nothing left: a second start finds no work.
stop_orphans
n=$((n + 1)); running "$other_host" hostapd && running "$own_child" hostapd || { echo "FAIL  second pass"; exit 1; }
n=$((n + 1)); grep -qF 'stop_orphans' "$SVC" && grep -qF '    signal_child "$HA" hostapd' "$SVC" || { echo "FAIL  hooks missing"; exit 1; }
echo "ok    AP shutdown: $n checks (200 ms NEMESIS stop, leftover cleanup)"
