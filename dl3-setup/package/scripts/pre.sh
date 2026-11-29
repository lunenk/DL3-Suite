#!/system/bin/sh
# USB checks prerequisites before queueing. NEMESIS runs this again in the staged package.
case "$(getprop ro.build.product)" in DL3.KOR.*.260902|DL322.KOR.*.260902|DL3HEV.KOR.*.260902|DL3HEV22.KOR.*.260902) ;; *) echo "이 설치 USB는 국내형 K5 DL3의 260902 펌웨어에서만 사용할 수 있습니다."; exit 1 ;; esac

# HMG-API 1.1.0 or later (or 1.1.0-rc.10, the same code) is the owner's step: without it, show where to start and stop here.
# Its version is in /data/hmgapi/installed.txt ("version 1.1.0"), as NEMESIS's boot/compat.sh reads it.
H=${DL3_TEST_ROOT:-}/data/hmgapi/installed.txt
v=
[ -f "$H" ] && while read -r k rest; do [ "$k" = version ] && { v=$rest; break; }; done < "$H"
ok=
case $v in
    1.1.0-rc.*) n=${v#1.1.0-rc.}; case $n in ''|*[!0-9]*) ;; *) [ "$n" -ge 10 ] && ok=1 ;; esac ;;
    0.*|1.0.*|1.1.0-*|'') ;;
    1.*|[2-9].*) ok=1 ;;   # 1.1.0 and later releases
esac
if [ -z "$ok" ]; then
    if [ -z "$v" ]; then
        msg="HMG-API 설치 버전을 확인할 수 없어 통합 설치를 중단했습니다.
기존 패키지를 그대로 두고 NEMESIS 매니저의 Logs에서 설치 기록을 확인해 주세요."
    else
        msg="통합 설치에 필요한 HMG-API 버전은 1.1.0 이상입니다.
감지한 버전  $v
HMG-API 화면에서도 버전을 확인해 주세요."
    fi
    echo "$msg"
    [ "$(getprop sys.boot_completed)" = 1 ] && am start -n com.nemesis.manager/.DialogActivity \
        --es nemesis_mode invalid --es nemesis_message "$msg" >/dev/null 2>&1
    exit 1
fi

[ "$1" = --requirements-only ] && exit 0

for f in dl3.carplay.hotspot.zip hmgapi.k5-dl3-usb-carplay.zip hmgapi.dl3-stock-ap-aa.zip kr.drive.home.zip; do
    [ -f "payload/$f" ] || { echo "설치 파일($f)을 찾을 수 없습니다.
1. USB에 압축을 다시 풀어 주세요."; exit 1; }
done
exit 0
