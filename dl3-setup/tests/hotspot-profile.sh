#!/bin/sh
# Validate real read_profile under host sh or the firmware mksh R43 (pass BusyBox as $2).
set -eu
test_path=$PATH
DL3_LIB_ONLY=1
. "$1"
PATH=$test_path
tool() { "$@"; }
BB=${2:-tool}
n=0
check() {
    input=$("$BB" printf "AP_SSID='%s'\nAP_PASS='%s'\nAP_HW_MODE=a\nAP_CHANNEL=149\n" "$3" "$4")
    if read_profile <<PROFILE
$input
PROFILE
    then actual=0; else actual=1; fi
    [ "$actual" = "$2" ] || { echo "FAIL $1: got $actual, expected $2"; exit 1; }
    n=$((n+1))
}
check normal 0 CarPlay abcdefgh
check valid-bracket 0 'validc]' abcdefgh
check unicode 0 '차량' abcdefgh
check ssid-tab 1 "$("$BB" printf 'Car\tPlay')" abcdefgh
check pass-bell 1 CarPlay "$("$BB" printf 'abcd\007efgh')"
check pass-del 1 CarPlay "$("$BB" printf 'abcd\177efgh')"
check pass-cr 1 CarPlay "$("$BB" printf 'abcd\refgh')"
check pass-newline 1 CarPlay "$("$BB" printf 'abcd\nefgh')"
echo "ok    AP profile validation: $n checks"
