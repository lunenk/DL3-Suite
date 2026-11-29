#!/bin/sh
# DL3 Stock AP + AA beta1 (Claude, 2026-11-29): the signed mod with HMG-API's own engine (host mode) on fake
# K5 DL3 units. A unit with no Wi-Fi driver refuses it. A Korean unit with the driver but an unpowered chip
# (HMG-API's hmgapi.wifi.unpowered) takes it, and apply turns on the hotspot feature and asks for the
# projection AP. A chip seen on SDIO takes it too. No dl3ap0 firewall rule is left. Removing it (the setup's
# fallback to the USB dongle) turns the hotspot feature off again.
#   HMGAPI_SDK=<unpacked rc10 SDK> stock_ap_engine.sh <stock component zip> <rc10 nemesis package zip>
set -e
Z=$(cd "$(dirname "$1")" && pwd)/$(basename "$1"); RT=$(cd "$(dirname "$2")" && pwd)/$(basename "$2")
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
(cd $T && unzip -q "$RT" 'payload/maps/*' && unzip -q "$Z" -d wrap && mkdir mod && cd mod && unzip -q ../wrap/mod/package.zip)
export HMGAPI_TEST_ANY_CAR=0
. "$HMGAPI_SDK/test/lib.sh"
MOD=dl3-stock-ap-aa
HOT=com.hkmc.software.wifihotspot

# unit <name> <wifi: none|unpowered|seen>: DL3HEV22 KOR 260902 with or without the Broadcom driver
unit() {
    R=$T/root-$1
    mkdir -p $R/system/app $R/system/lib $R/system/etc/permissions $R/data/hmgapi/mods $R/data/hmgapi/settings $R/system/onebin/dl3hev22_kr
    printf '# synthetic\n-/system/etc/permissions/com.hkmc.software.connectivity.carplay_wireless.xml\n-/system/etc/permissions/com.hkmc.software.connectivity.androidauto_wireless.xml\n' > $R/system/onebin/dl3hev22_kr/featurexml.cfg
    echo '{"overrides":{"allow_network":["'$MOD'"]}}' > $R/data/hmgapi/settings/hmgapi.json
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
eng install "$T/wrap/mod/package.zip"
check "no Wi-Fi driver: the engine refuses the mod" refused "$([ $rc = 0 ] && echo installed || echo refused)"
has "... and says why" "Wi-Fi" "$out"

for W in unpowered seen; do
    unit $W $W
    eng install "$T/wrap/mod/package.zip"
    check "$W chip: the engine installs the signed mod" 0 $rc
    [ $rc = 0 ] || echo "$out"
    eng plan
    check "$W chip: plan succeeds" 0 $rc
    [ $rc = 0 ] || echo "$out" | tail -n 5
    eng apply
    check "$W chip: apply succeeds" 0 $rc
    [ $rc = 0 ] || echo "$out" | tail -n 5
    has "$W chip: apply asks for the projection AP" "projection $MOD" "$(cat $R/data/hmgapi/state/wifi.txt 2>/dev/null)"
    has "$W chip: the hotspot feature is on (HMG-API's file)" "$HOT" "$(cat $R/system/etc/permissions/$HOT.xml 2>/dev/null)"
    NR=$(cat $R/data/hmgapi/state/net.rules 2>/dev/null || true)
    check "$W chip: no dl3ap0 rule" "" "$(echo "$NR" | grep dl3ap0 || true)"
    has "$W chip: CarPlay port rule on the hotspot" "7000" "$NR"
    # the setup's fallback to the USB dongle: NEMESIS's preuninstall does engine remove + apply
    eng remove $MOD --from-nemesis
    check "$W chip: remove succeeds" 0 $rc
    eng apply
    check "$W chip: apply after remove succeeds" 0 $rc
    check "$W chip: the hotspot feature is off again" no "$([ -f $R/system/etc/permissions/$HOT.xml ] && echo yes || echo no)"
    check "$W chip: no projection AP asked" "" "$(grep $MOD $R/data/hmgapi/state/wifi.txt 2>/dev/null || true)"
done

W=$(cat $T/wrap/NEMESIS.data)
has "NEMESIS: needs HMG-API 1.1.0-rc.10" 'depends="hmgapi@>=1.0.99.10,' "$W"
has "NEMESIS: conflicts with the LAN AP" '!dl3.carplay.hotspot' "$W"
has "NEMESIS: conflicts with the dongle CarPlay" '!hmgapi.k5-dl3-usb-carplay' "$W"
check "NEMESIS: no LAN AP dependency" "" "$(echo "$W" | grep -o 'dl3.carplay.hotspot@[^,"]*' || true)"
check "mod/id" "$MOD" "$(cat $T/wrap/mod/id)"
exit $fail
