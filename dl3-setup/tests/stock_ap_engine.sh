#!/bin/sh
# beta2 (Claude, 2026-11-29): DL3 Stock AP and DL3 Wireless CarPlay + AA with HMG-API's own engine (host mode)
# on fake K5 DL3 units.
#  - Stock AP: a unit with no Wi-Fi driver refuses it. A Korean unit with the driver but an unpowered chip
#    (hmgapi.wifi.unpowered) takes it, and so does a chip seen on SDIO; apply turns the hotspot feature on and
#    asks for the projection AP. Removing it (the setup's fallback to the USB dongle) turns both off again.
#  - CarPlay + AA: goes on beside Stock AP and on a unit with no Wi-Fi driver (the dongle way), keeps the
#    firewall rules for both APs, and stays on when Stock AP comes off.
#   HMGAPI_SDK=<unpacked rc10 SDK> stock_ap_engine.sh <stock AP zip> <CarPlay + AA zip> <rc10 nemesis package zip>
set -e
abs() { echo "$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"; }
ZS=$(abs "$1"); ZC=$(abs "$2"); RT=$(abs "$3")
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
(cd $T && unzip -q "$RT" 'payload/maps/*' && unzip -q "$ZS" -d stock && unzip -q "$ZC" -d carplay)
export HMGAPI_TEST_ANY_CAR=0
. "$HMGAPI_SDK/test/lib.sh"
AP=dl3-stock-ap
CP=k5-dl3-usb-carplay
HOT=com.hkmc.software.wifihotspot

# unit <name> <wifi: none|unpowered|seen>: DL3HEV22 KOR 260902 with or without the Broadcom driver
unit() {
    R=$T/root-$1
    mkdir -p $R/system/app $R/system/lib $R/system/etc/permissions $R/data/hmgapi/mods $R/data/hmgapi/settings $R/system/onebin/dl3hev22_kr
    printf '# synthetic\n-/system/etc/permissions/com.hkmc.software.connectivity.carplay_wireless.xml\n-/system/etc/permissions/com.hkmc.software.connectivity.androidauto_wireless.xml\n' > $R/system/onebin/dl3hev22_kr/featurexml.cfg
    echo '{"overrides":{"allow_network":["'$CP'"]}}' > $R/data/hmgapi/settings/hmgapi.json
    printf 'ro.build.product=DL3HEV22.KOR.0000.V039.001.260902\n' > $R/system/build.prop
    printf 'ro.build.product=DL3HEV22.KOR.0000.V039.001.260902\nro.board.platform=tcc803x\nro.build.version.release=4.4.2\nro.mobis.onebindir=dl3hev22_kr\n' > $R/props.txt
    cp -r $T/payload/maps $R/data/hmgapi/maps
    if [ "$2" != none ]; then
        mkdir -p $R/system/wifi
        : > $R/system/wifi/bcmdhd.ko; : > $R/system/wifi/fw_bcmdhd.bin
        printf '<permissions>\n    <feature name="com.hkmc.software.wifi.module" />\n</permissions>\n' > $R/system/etc/permissions/com.hkmc.software.wifi.module.xml
    fi
    [ "$2" != seen ] || mkdir -p $R/sys/bus/sdio/devices/mmc1:0001:1
    export HMGAPI_PRODUCT=DL3HEV22.KOR.0000.V039.001.260902 HMGAPI_ONEBIN=dl3hev22_kr
}

unit none none
eng install "$T/stock/mod/package.zip"
check "no Wi-Fi driver: the engine refuses Stock AP" refused "$([ $rc = 0 ] && echo installed || echo refused)"
has "... and says why" "Wi-Fi" "$out"
eng install "$T/carplay/mod/package.zip"
check "no Wi-Fi driver: CarPlay + AA goes on (the dongle way)" 0 $rc
[ $rc = 0 ] || echo "$out"
eng apply
check "no Wi-Fi driver: apply succeeds" 0 $rc
NR=$(cat $R/data/hmgapi/state/net.rules 2>/dev/null || true)
has "dongle way: CarPlay port rule on dl3ap0" "dl3ap0" "$NR"
check "dongle way: no projection AP asked" "" "$(cat $R/data/hmgapi/state/wifi.txt 2>/dev/null | grep projection || true)"

for W in unpowered seen; do
    unit $W $W
    eng install "$T/stock/mod/package.zip"
    check "$W chip: the engine installs Stock AP" 0 $rc
    [ $rc = 0 ] || echo "$out"
    eng install "$T/carplay/mod/package.zip"
    check "$W chip: and CarPlay + AA" 0 $rc
    [ $rc = 0 ] || echo "$out"
    eng plan
    check "$W chip: plan succeeds" 0 $rc
    [ $rc = 0 ] || echo "$out" | tail -n 5
    eng apply
    check "$W chip: apply succeeds" 0 $rc
    [ $rc = 0 ] || echo "$out" | tail -n 5
    has "$W chip: apply asks for the projection AP" "projection $AP" "$(cat $R/data/hmgapi/state/wifi.txt 2>/dev/null)"
    has "$W chip: the hotspot feature is on (HMG-API's file)" "$HOT" "$(cat $R/system/etc/permissions/$HOT.xml 2>/dev/null)"
    NR=$(cat $R/data/hmgapi/state/net.rules 2>/dev/null || true)
    has "$W chip: CarPlay port rule on the hotspot (wlan0)" "7000" "$(echo "$NR" | grep -- '-i wlan0' || true)"
    # the setup's fallback to the USB dongle: NEMESIS's preuninstall does engine remove + apply
    eng remove $AP --from-nemesis
    check "$W chip: removing Stock AP succeeds" 0 $rc
    eng apply
    check "$W chip: apply after remove succeeds" 0 $rc
    check "$W chip: the hotspot feature is off again" no "$([ -f $R/system/etc/permissions/$HOT.xml ] && echo yes || echo no)"
    check "$W chip: no projection AP asked" "" "$(grep projection $R/data/hmgapi/state/wifi.txt 2>/dev/null || true)"
    check "$W chip: CarPlay + AA stays" yes "$([ -d $R/data/hmgapi/mods/$CP ] && echo yes || echo no)"
done

S=$(cat $T/stock/NEMESIS.data)
has "Stock AP: needs NEMESIS 1.17.1 and HMG-API 1.1.0-rc.10" 'depends="usb-handler@>=1.17.1,hmgapi@>=1.0.99.10,' "$S"
has "Stock AP: conflicts with the LAN AP" '!dl3.carplay.hotspot' "$S"
check "Stock AP: no CarPlay conflict" "" "$(echo "$S" | grep -o '!hmgapi.k5-dl3-usb-carplay' || true)"
check "Stock AP: mod/id" "$AP" "$(cat $T/stock/mod/id)"
C=$(cat $T/carplay/NEMESIS.data)
check "CarPlay + AA: no LAN AP dependency" "" "$(echo "$C" | grep -o 'dl3.carplay.hotspot@[^,"]*' || true)"
has "CarPlay + AA: conflicts with beta1's Stock AP + AA" '!hmgapi.dl3-stock-ap-aa' "$C"
has "CarPlay + AA: needs NEMESIS 1.17.1" 'depends="usb-handler@>=1.17.1,' "$C"
check "CarPlay + AA: mod/id" "$CP" "$(cat $T/carplay/mod/id)"
exit $fail
