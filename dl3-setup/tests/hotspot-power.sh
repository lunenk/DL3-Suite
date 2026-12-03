#!/bin/sh
set -eu
sh -n "$1"
DL3_LIB_ONLY=1
. "$1"
PATH=/usr/bin:/bin
T=$(mktemp -d)
trap 'rm -rf "$T"' EXIT
BB=tool
STATE=$T
OPTIONS=$T/settings.json

tool() { "$@"; }
hmgapid() {
    [ "$*" = "vehicle power" ] || return 1
    : > "$T/queried"
    printf '%s\n' "$POWER"
}
setprop() {
    printf '%s\n' "$*" >> "$T/events"
    [ "${FAIL_PAUSE:-0}:$*" != "1:sys.kp.ap_paused 1" ]
}
stop_child() { printf 'stop %s %s\n' "$1" "$2" >> "$T/events"; }

printf '%s\n' '{"usb_diagnostics":true, "usb_stop_on_acc_off":false}' > "$OPTIONS"
usb_option usb_diagnostics
! usb_option usb_stop_on_acc_off
printf '%s\n' '{"usb_stop_on_acc_off":true}' > "$OPTIONS"
usb_option usb_stop_on_acc_off

STOP_ON_ACC_OFF=0
ACC=; ACC_DEVICE=; DEVICE=/sys/device; DEVICE_NUM=3; MODULE=8851bu; POWER='power logic_on'
ap_power_allowed
! sample_acc
[ ! -f "$T/queried" ]
STOP_ON_ACC_OFF=1
! ap_power_allowed
MODULE=
! sample_acc
[ ! -f "$T/queried" ]
MODULE=8851bu
sample_acc
[ "$ACC" = off ]
! ap_power_allowed
POWER='power system_ready'
! sample_acc
[ "$ACC" = off ]
AP_PAUSED=0; READY=1; HA=12; DH=13
pause_ap
pause_ap
[ "$AP_PAUSED:$READY:$HA:$DH" = 1:0:: ]
[ "$(cat "$T/events")" = "$(printf '%s\n' 'sys.kp.ap_paused 1' 'sys.kp.dongle 0' 'sys.kp.aa_ap 0' 'stop 13 dnsmasq' 'stop 12 hostapd')" ]

sleep() {
    [ "$1" -le 2 ]
    POWER='power on'
}
wait_ap 60
[ "$ACC:$AP_PAUSED" = on:1 ]
clear_ap_pause
[ "$AP_PAUSED" = 0 ]
[ "$(tail -n 1 "$T/events")" = 'sys.kp.ap_paused 0' ]
ap_power_allowed

DEVICE_NUM=4; POWER='power system_ready'
! sample_acc
! ap_power_allowed
FAIL_PAUSE=1; READY=1; HA=12; DH=13
! pause_ap
[ "$READY:$HA:$DH" = 0:: ]
echo 'ok    USB AP: opt-in ACC pause, unknown state, early wake and cleanup'
