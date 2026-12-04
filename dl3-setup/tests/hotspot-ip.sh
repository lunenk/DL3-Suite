#!/bin/sh
# Run with the target firmware shell too: mksh R43 cannot match POSIX character classes.
set -eu
. "$1"
BB=tool; WIF=dl3ap0; AP_IP=192.168.43.1
tool() {
    [ "$1:$2" = ifconfig:dl3ap0 ] || return 2
    echo "$IFCONFIG"
    return "$IFCONFIG_RC"
}
n=0
check() {
    IFCONFIG=$3; IFCONFIG_RC=$4
    if wlan_has_ip; then actual=0; else actual=1; fi
    [ "$actual" = "$2" ] || { echo "FAIL $1: got $actual, expected $2"; exit 1; }
    n=$((n+1))
}
check normal 0 'dl3ap0    Link encap:Ethernet  HWaddr 00:00:00:00:00:01
          inet addr:192.168.43.1  Bcast:192.168.43.255  Mask:255.255.255.0
          UP BROADCAST RUNNING MULTICAST  MTU:1500' 0
check wrong-ip 1 '          inet addr:192.168.43.2  Mask:255.255.255.0' 0
check shared-prefix 1 '          inet addr:192.168.43.10  Mask:255.255.255.0' 0
check missing-ip 1 'dl3ap0    Link encap:Ethernet' 0
check ipv6-only 1 '          inet6 addr: fe80::1234/64 Scope:Link' 0
check empty-output 1 '' 0
check command-failed 1 '          inet addr:192.168.43.1  Mask:255.255.255.0' 1
echo "ok    AP IP validation: $n checks"
