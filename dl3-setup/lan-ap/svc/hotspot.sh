#!/system/bin/sh
# DL3 HEV 260902. NEMESIS starts this service once per boot.
export PATH=/system/bin:/system/xbin:/vendor/bin:/sbin
umask 077
APP=/data/nemesis/apps/dl3.carplay.hotspot
STATE=/data/nemesis/backup/dl3.carplay.hotspot
USB=${USB:-/sys/bus/usb/devices}
NET_CLASS=/sys/class/net
USB_DRIVERS=/sys/bus/usb/drivers
BB=$APP/bin/busybox
OPTIONS=/data/hmgapi/settings/k5-dl3-usb-carplay.json
PRODUCT=DL3HEV22.KOR.0000.V039.001.260902

find_usb() {
    DEVICE=; DEVICE_NUM=; MODULE=
    for dev in "$USB"/*; do
        [ -r "$dev/idVendor" ] && [ -r "$dev/idProduct" ] || continue
        read -r vendor < "$dev/idVendor" && read -r product < "$dev/idProduct" || continue
        case "$vendor:$product" in
            0bda:b831|0bda:b851|0bda:b832) MODULE=8851bu ;;
            2357:012d) MODULE=88x2bu ;;
            0bda:b812)
                maker=; label=
                read -r maker < "$dev/manufacturer" 2>/dev/null
                read -r label < "$dev/product" 2>/dev/null
                case "$maker|$label" in
                    'Realtek|802.11ac NIC'|'Realtek|USB3.0 802.11ac 1200M Adapter')
                        MODULE=88x2bu ;;
                    *) continue ;;
                esac ;;
            *) continue ;;
        esac
        DEVICE=$dev
        [ ! -r "$dev/devnum" ] || read -r DEVICE_NUM < "$dev/devnum"
        return 0
    done
    return 1
}

refresh_usb() {
    # Check the active USB instance first. Re-enumeration assigns a new devnum.
    if [ "$READY" = 1 ] && [ -n "$DEVICE_NUM" ] && [ -r "$DEVICE/devnum" ] &&
        read -r num < "$DEVICE/devnum" && [ "$num" = "$DEVICE_NUM" ] &&
        read -r vid < "$DEVICE/idVendor" && [ "$vid" = "$vendor" ] &&
        read -r pid_usb < "$DEVICE/idProduct" && [ "$pid_usb" = "$product" ]; then
        return 0
    fi
    find_usb
}

owns_port() {
    [ -n "$DEVICE" ] || return 1
    for iface in "$DEVICE"/*:*; do
        [ -d "$iface/net/$WIF" ] || continue
        owner=$("$BB" readlink -f "$iface/driver/module")
        [ "${owner##*/}" = "$MODULE" ] || continue
        if [ "$MODULE" = 88x2bu ] && [ "$vendor:$product" = 0bda:b812 ]; then
            read -r mac < "$iface/net/$WIF/address" || return 1
            case "$mac" in
                00:08:9[fF]:*|00:26:66:*|58:86:94:*|64:[eE]5:99:*|70:5[dD]:[cC][cC]:*|88:36:6[cC]:*|90:9[fF]:33:*|90:[dD][eE]:80:*|[bB]0:38:6[cC]:*) ;;
                *) return 1 ;;
            esac
        fi
        return 0
    done
    # GRT47's AX build drops SET_NETDEV_DEV and set_wiphy_dev on purpose.
    [ "$MODULE" = 8851bu ] && [ "$WIF" = dl3ap0 ] || return 1
    ax_bound=0
    for bound in "$USB_DRIVERS/rtl8851bu"/*:*; do
        [ -L "$bound" ] && [ -d "$bound" ] || continue
        slot=${bound##*/}
        [ "${slot%%:*}" = "${DEVICE##*/}" ] ||
            { PORT_REASON="여러 AX 장치 연결"; return 1; }
        ax_bound=1
    done
    [ "$ax_bound" = 1 ] || { PORT_REASON="AX USB 바인딩 대기"; return 1; }
    [ ! -L "$NET_CLASS/$WIF/device" ] && [ ! -e "$NET_CLASS/$WIF/device" ] ||
        { PORT_REASON="다른 장치의 dl3ap0"; return 1; }
    # Only inspect directory names. Vendor diagnostic files can touch hardware.
    ax_net=0
    for ax_entry in "$PROCNET/rtl8851bu"/* "$PROCNET/rtl8831bu"/*; do
        [ -d "$ax_entry" ] || continue
        ax_proc_if=${ax_entry##*/}
        [ -d "$NET_CLASS/$ax_proc_if" ] || continue
        case "$ax_proc_if" in
            "$WIF") ax_net=1 ;;
            kpp*) ;;
            *) PORT_REASON="AX 이름 확인: $ax_proc_if"; return 1 ;;
        esac
    done
    [ -d "$NET_CLASS/$WIF" ] || { PORT_REASON="dl3ap0 생성 대기"; return 1; }
    [ "$ax_net" = 1 ] || { PORT_REASON="AX 인터페이스 소유 미확인"; return 1; }
    return 0
}

stop_ap() {
    # NEMESIS 1.17.2 svc_stop sends TERM to this shell only and KILLs it 200 ms later.
    # Signal both children before anything that can take time (setprop, the 1 s waits below).
    signal_child "$DH" dnsmasq
    signal_child "$HA" hostapd
    if [ "$READY" = 1 ]; then
        setprop sys.kp.dongle 0
        setprop sys.kp.aa_ap 0
    fi
    stop_child "$DH" dnsmasq
    stop_child "$HA" hostapd
    HA=; DH=; ACTIVE_DH=
    DNS_FIFO=; DNS_FIFO_OK=; DNSIN_OFF=
    READY=0
    AX_HEALTHY_SINCE=
    [ -z "$STATE" ] || "$BB" rm -f "$STATE/active" "$STATE/dns.pid"
}

child_alive() {
    process_child "$1" "$2" "$$"
}

process_child() {
    case "$1" in ''|*[!0-9]*) return 1 ;; esac
    # /proc/PID/stat includes the command, process state and parent PID.
    [ -r "/proc/$1/stat" ] && read -r child comm state ppid rest < "/proc/$1/stat" &&
        [ "$comm" = "($2)" ] && [ "$state" != Z ] && [ "$ppid" = "$3" ]
}

sample_acc() {
    [ "$STOP_ON_ACC_OFF" = 1 ] || return 1
    if [ -z "$MODULE" ]; then
        ACC_DEVICE=; ACC=
        return 1
    fi
    acc_device="$DEVICE:$DEVICE_NUM:$MODULE"
    if [ "$ACC_DEVICE" != "$acc_device" ]; then
        ACC_DEVICE=$acc_device
        ACC=
    fi
    reading=$(hmgapid vehicle power 2>/dev/null) || return 1
    case "$reading" in
        'power on') next_acc=on ;;
        'power logic_on'|'power adm'|'power delay_mode'|'power preparing_off'|'power off') next_acc=off ;;
        *) return 1 ;;
    esac
    [ "$next_acc" != "$ACC" ] || return 1
    ACC=$next_acc
}

ap_power_allowed() {
    [ "$STOP_ON_ACC_OFF" != 1 ] || [ "$ACC" = on ]
}

wait_ap() {
    if [ "$STOP_ON_ACC_OFF" != 1 ] || [ -z "$MODULE" ]; then
        sleep "$1"
        return
    fi
    # shortcut: rc10 has no public ACC event. Sample only with opt-in and a dongle, without shortening health checks.
    read -r wait_up _ < /proc/uptime || { sleep "$1"; return; }
    wait_end=$((${wait_up%%.*} + $1))
    while [ "${wait_up%%.*}" -lt "$wait_end" ]; do
        wait_left=$((wait_end - ${wait_up%%.*}))
        [ "$wait_left" -le 2 ] || wait_left=2
        sleep "$wait_left"
        sample_acc && return 0
        read -r wait_up _ < /proc/uptime || return 0
    done
}

pause_ap() {
    pause_rc=0
    if [ "$AP_PAUSED" != 1 ]; then
        if setprop sys.kp.ap_paused 1; then AP_PAUSED=1; else pause_rc=1; fi
    fi
    [ -z "$HA$DH" ] || stop_ap
    return "$pause_rc"
}

clear_ap_pause() {
    [ "$AP_PAUSED" = 1 ] || return 0
    setprop sys.kp.ap_paused 0 || return 1
    AP_PAUSED=0
}

signal_child() {
    child_alive "$1" "$2" && kill "$1" 2>/dev/null
    return 0
}

# A service KILLed before its EXIT trap finished leaves hostapd/dnsmasq under init (PPID 1),
# where child_alive never sees them again. Match only this package's own processes: our
# hostapd config or our DHCP interface on the command line.
stop_orphans() {
    orphans=
    for orphan_stat in /proc/[0-9]*/stat; do
        orphan=${orphan_stat#/proc/}; orphan=${orphan%/stat}
        if process_child "$orphan" hostapd 1; then orphan_mark=$CONF
        elif process_child "$orphan" dnsmasq 1; then orphan_mark="--interface=$WIF"
        else continue; fi
        "$BB" grep -qF -e "$orphan_mark" "/proc/$orphan/cmdline" 2>/dev/null || continue
        kill "$orphan" 2>/dev/null && orphans="$orphans $orphan"
    done
    [ -n "$orphans" ] || return 0
    log "이전 서비스가 남긴 AP 프로세스 종료:$orphans"
    orphan_tries=0
    while [ "$orphan_tries" -lt 3 ]; do
        orphan_left=
        for orphan in $orphans; do
            ! orphan_alive "$orphan" || orphan_left="$orphan_left $orphan"
        done
        [ -n "$orphan_left" ] || return 0
        sleep 1; orphan_tries=$((orphan_tries+1))
    done
    for orphan in $orphan_left; do
        ! orphan_alive "$orphan" || kill -9 "$orphan" 2>/dev/null
    done
    return 0
}

orphan_alive() {
    process_child "$1" hostapd 1 || process_child "$1" dnsmasq 1
}

stop_child() {
    child_alive "$1" "$2" || return 0
    kill "$1" 2>/dev/null
    tries=0
    while child_alive "$1" "$2" && [ "$tries" -lt 3 ]; do sleep 1; tries=$((tries+1)); done
    child_alive "$1" "$2" && kill -9 "$1" 2>/dev/null
    return 0
}

decode_value() {
    q="'"
    case "$1" in "$q"*"$q") rest=${1#?}; rest=${rest%?} ;; *) return 1 ;; esac
    decoded=
    while :; do
        case "$rest" in
            *"$q"*) prefix=${rest%%\'*}; rest=${rest#*\'}
                tail=${rest#???}
                [ "$rest" = "\\''$tail" ] || return 1
                decoded=$decoded$prefix$q; rest=$tail ;;
            *) decoded=$decoded$rest; return 0 ;;
        esac
    done
}

read_profile() {
    { IFS= read -r ss; IFS= read -r pp; IFS= read -r mm; IFS= read -r cc; } || return 1
    if IFS= read -r extra; then return 1; fi
    case "$ss" in AP_SSID=*) decode_value "${ss#AP_SSID=}" || return 1 ;; *) return 1 ;; esac
    profile_ssid=$decoded
    case "$pp" in AP_PASS=*) decode_value "${pp#AP_PASS=}" || return 1 ;; *) return 1 ;; esac
    profile_pass=$decoded
    # mksh R43 does not support POSIX character classes in shell patterns.
    profile_controls=$("$BB" printf '\001-\037\177') || return 1
    case "$profile_ssid$profile_pass" in *[$profile_controls]*) return 1 ;; esac
    [ "${#profile_ssid}" -ge 1 ] && [ "${#profile_ssid}" -le 32 ] &&
        [ "${#profile_pass}" -ge 8 ] && [ "${#profile_pass}" -le 63 ] || return 1
    case "$cc" in AP_CHANNEL=*) ch=${cc#AP_CHANNEL=} ;; *) return 1 ;; esac
    case "$ch" in ''|*[!0-9]*|0*) return 1 ;; esac
    case "$mm" in
        AP_HW_MODE=g) [ "$ch" -le 13 ] || return 1; mode=g ;;
        AP_HW_MODE=a) [ "$ch" -ge 36 ] && [ "$ch" -le 165 ] || return 1; mode=a ;;
        *) return 1 ;;
    esac
    S2=$profile_ssid; S4=$profile_pass; DG_HA_HWMODE=$mode; DG_HA_CHANNEL=$ch
}

ht_cap() {
    case "$DG_HA_CHANNEL" in
        36|44|52|60|100|108|116|124|132|149|157) DG_HA_HTCAP='[HT40+][SHORT-GI-20][SHORT-GI-40]' ;;
        40|48|56|64|104|112|120|128|136|153|161) DG_HA_HTCAP='[HT40-][SHORT-GI-20][SHORT-GI-40]' ;;
        *) DG_HA_HTCAP='[SHORT-GI-20]' ;;
    esac
}

stock_profile() {
    SRC=$SRC_DEF
    [ -e "$SRC_DEF" ] || [ ! -s "$SRC_ALT" ] || SRC=$SRC_ALT
    PROFILE_BOOT=0; PROFILE_SOURCE=; PROFILE_NOTE="부팅 대기"
    if [ "$(getprop sys.boot_completed)" = 1 ]; then
        # The 1.0.1 helper reads live CarPlay credentials and channel. With no backup
        # argument it never changes credentials. Its quoted values are data, never shell code.
        profile_rc=0
        # Match the original AP Sync helper environment when NEMESIS starts a bare shell.
        framework=/system/framework
        default_bootcp=$framework/core.jar:$framework/conscrypt.jar:$framework/okhttp.jar:$framework/core-junit.jar:$framework/bouncycastle.jar:$framework/ext.jar:$framework/framework.jar:$framework/framework2.jar:$framework/telephony-common.jar:$framework/voip-common.jar:$framework/mms-common.jar:$framework/android.policy.jar:$framework/services.jar:$framework/apache-xml.jar:$framework/webviewchromium.jar:$framework/automotive.jar
        raw=$(ANDROID_ROOT="${ANDROID_ROOT:-/system}" ANDROID_DATA="${ANDROID_DATA:-/data}" \
            BOOTCLASSPATH="${BOOTCLASSPATH:-$default_bootcp}" LD_LIBRARY_PATH="${LD_LIBRARY_PATH:-/vendor/lib:/system/lib}" \
            CLASSPATH="$APP/bin/softapconf.jar" "$BB" timeout 6 app_process /system/bin \
            ev6kr.cpw.SoftApConf usbconf "$SRC" 2>/dev/null) || profile_rc=$?
        # usbconf exits 7 with valid saved fields when Android's live lookup failed.
        PROFILE_NOTE="조회 실패 rc=$profile_rc"
        case "$profile_rc" in 0|7)
            PROFILE_NOTE="조회 형식 오류"
            if read_profile <<DL3PROFILE
$raw
DL3PROFILE
            then
                ht_cap
                # Beta3 reads the projection fields (S2/S4) in the stock file.
                # Keep the K5 channel from the live helper when the fields agree.
                NS=0; S2=; S4=
                if src_pick && [ "${#S2}" -le 32 ] && [ "${#S4}" -le 63 ]; then
                    if [ "$S2" != "$profile_ssid" ] || [ "$S4" != "$profile_pass" ]; then
                        PROFILE_NOTE="순정값 불일치"
                        failure="$PROFILE_NOTE"
                        return 1
                    fi
                elif [ "$profile_rc" = 7 ]; then
                    PROFILE_NOTE="저장값 대조 실패"; return 1
                else
                    S2=$profile_ssid; S4=$profile_pass
                fi
                if [ "$profile_rc" = 0 ]; then
                    PROFILE_BOOT=1; PROFILE_SOURCE=live; PROFILE_NOTE="실시간값 확인"
                else
                    PROFILE_SOURCE=saved; PROFILE_NOTE="저장값 일치"
                fi
                return 0
            fi ;;
        esac
        # Keep a running AP on its current channel until the live lookup succeeds.
        [ "$READY" != 1 ] || return 1
    elif fast_dongle; then
        # LAN AP 1.1.0-beta.1: before Android is up, a proven dongle uses the stock file's SSID and key
        # with its last good channel. The live lookup checks them once Android is up (verify_cached).
        NS=0; S2=; S4=
        if src_pick && [ "${#S2}" -le 32 ] && [ "${#S4}" -le 63 ]; then
            DG_HA_HWMODE=$P_MODE; DG_HA_CHANNEL=$P_CH; ht_cap
            PROFILE_SOURCE=cached; PROFILE_NOTE="이전 성공값"
            return 0
        fi
        PROFILE_NOTE="순정 파일 대기"
    fi
    DG_HA_HWMODE=a; DG_HA_CHANNEL=149; DG_HA_HTCAP='[HT40+][SHORT-GI-20][SHORT-GI-40]'
    src_pick && [ "${#S2}" -le 32 ] && [ "${#S4}" -le 63 ]
}

# Record the service's last sync decision for this boot. No SSID or key is stored here.
sync_state() {
    [ "$LAST_SYNC" != "$1" ] || return 0
    "$BB" printf '%s %s\n' "$boot_id" "$1" > "$STATE/sync.tmp" &&
        "$BB" mv "$STATE/sync.tmp" "$STATE/sync" || return 1
    LAST_SYNC=$1
    log "AP Sync: $1"
}

get_ap_profile() {
    if stock_profile && { [ "$PROFILE_BOOT" = 1 ] || [ "$PROFILE_SOURCE" = saved ] || [ "$PROFILE_SOURCE" = cached ]; }; then
        sync_state "${PROFILE_NOTE:-실시간값 확인}" || :
        return 0
    fi
    failure="AP Sync: ${PROFILE_NOTE:-순정값 대기}"
    sync_state "${PROFILE_NOTE:-순정값 대기}" || :
    return 1
}

config_matches_profile() {
    written_name=; written_key=; written_channel=; written_mode=
    while IFS= read -r field; do
        case "$field" in
            ssid=*) written_name=${field#ssid=} ;;
            wpa_passphrase=*) written_key=${field#wpa_passphrase=} ;;
            channel=*) written_channel=${field#channel=} ;;
            hw_mode=*) written_mode=${field#hw_mode=} ;;
        esac
    done < "$CONF" || return 1
    [ -n "$S2" ] && [ -n "$S4" ] &&
        [ "$written_name" = "$S2" ] && [ "$written_key" = "$S4" ] &&
        [ "$written_channel" = "$DG_HA_CHANNEL" ] && [ "$written_mode" = "$DG_HA_HWMODE" ]
}

record_active() {
    "$BB" printf '%s %s %s %s %s\n' "$boot_id" "$$" "$HA" "$DH" "$WIF" > "$STATE/active.tmp" &&
        "$BB" mv "$STATE/active.tmp" "$STATE/active" || return 1
    ACTIVE_DH=$DH
}

start_ap() {
    owns_port || return 1
    # Android hostapd reads its config after switching to the wifi account.
    conf_dir=${CONF%/*}
    if ! { [ -d /data/misc/wifi ] && mkdir -p "$conf_dir" &&
        "$BB" chown 0:1010 "$conf_dir" && "$BB" chmod 710 "$conf_dir"; }; then
        failure="Wi-Fi configuration directory unavailable"
        return 1
    fi
    if ! { write_conf && "$BB" chown 0:1010 "$CONF" && "$BB" chmod 640 "$CONF" && config_matches_profile; }; then
        failure="AP 설정 적용 실패"; sync_state "$failure" || :; return 1
    fi
    case "$PROFILE_SOURCE" in saved) source_label=저장 ;; cached) source_label="빠른 시작" ;; *) source_label=실시간 ;; esac
    sync_state "$source_label 적용 ch$DG_HA_CHANNEL" || :
    AX_DHCP_PORT=
    [ "$MODULE" != 8851bu ] || AX_DHCP_PORT=--dhcp-alternate-port=1067,68
    ax_stage ap || { failure="AX900mini 핫스팟 단계 기록 실패"; return 1; }
    beta3_up || { stop_ap; return 1; }
    if ! owns_port || ! child_alive "$HA" hostapd || ! child_alive "$DH" dnsmasq ||
        ! wlan_has_ip; then
        failure="USB AP lost readiness during startup"
        stop_ap
        return 1
    fi
    sample_acc || :
    if ! ap_power_allowed; then
        pause_ap || :
        return 1
    fi
    record_active || { stop_ap; return 1; }
    READY=1; AP_SRC=$PROFILE_SOURCE; VERIFY_TRIES=0
    ACTIVE_MODE=$DG_HA_HWMODE; ACTIVE_CHANNEL=$DG_HA_CHANNEL
    if ! setprop sys.kp.aa_ap 1 || ! setprop sys.kp.dongle 1; then
        failure="Could not publish USB AP readiness"
        stop_ap
        return 1
    fi
    if [ "$AP_PAUSED" = 1 ] && clear_ap_pause; then
        am broadcast -a com.lunenk.dl3.USB_AP_RESUMED -p com.daudio.app.dipo >/dev/null 2>&1 &
    fi
    return 0
}

maintain_ap() {
    if child_alive "$HA" hostapd && wlan_has_ip; then
        if child_alive "$DH" dnsmasq; then
            [ "$DNS_FIFO" != 1 ] || DNS_FIFO_OK=1
        else
            # DHCP recovery must not tear down an established projection session.
            ensure_dhcp || return 1
        fi
        if [ "$ACTIVE_DH" != "$DH" ]; then
            record_active || { failure="DHCP readiness record failed"; return 1; }
        fi
        # An associated phone can have no TCP 7000 socket while pairing or reconnecting.
        # Keep the radio on its startup channel for this entire AP lifetime.
        return 0
    fi
    stop_ap
    get_ap_profile || return 1
    start_ap
}

# DL3 hotspot 1.5.16 (Claude): the home screen's AP icon reads sys.kp.dl3_ap_state "<uptime s> <state> <reason>".
ap_report() {
    case "$1" in
        "AP active"*) set -- ready ok ;;
        "Android 부팅"*|"Checking USB"*) set -- waiting boot ;;
        Found*|"Waiting for a verified"*|"dl3ap0 생성 대기"|"AX USB 바인딩 대기") set -- waiting usb ;;
        "Waiting for stock"*|"AP Sync:"*)
            case "$LAST_SYNC" in *불일치*|*실패*) set -- failed sync ;; *) set -- waiting start ;; esac
            [ "$1" = failed ] || [ "${attempts:-0}" -lt 6 ] || set -- failed start ;;
        "시동 꺼짐"*) set -- waiting accoff ;;
        "USB AP 시동 켜짐"*) set -- waiting acc ;;
        "Waiting for USB Wi-Fi") set -- unrecognized none ;;
        "AX 보류"*) set -- replug ax-held ;;
        "AX 분리 확인 중") set -- replug ax-out ;;
        "AX900mini 분리 확인"*) set -- replug ax-back ;;
        "Driver load held"*) set -- driver held ;;
        "Driver integrity"*) set -- driver integrity ;;
        "Kernel refused"*) set -- driver refused ;;
        "Unsupported kernel"*|*"stack protector"*) set -- failed kernel ;;
        "지원 대상 DL3 펌웨어"*) set -- failed firmware ;;
        "여러 AX 장치 연결") set -- failed multi ;;
        *"already belongs"*|"다른 장치의 dl3ap0"|"AX 이름 확인"*|"AX 인터페이스 소유"*) set -- failed port ;;
        "AP startup failed"*|"USB AP lost"*) set -- failed hostapd ;;
        *DHCP*) set -- failed dhcp ;;
        "AP 설정 적용 실패"|"Wi-Fi configuration"*) set -- failed conf ;;
        *) set -- failed other ;;
    esac
    uptime_seconds || return 0
    [ "$AP_LAST" != "$1 $2" ] || [ "$((SECONDS_UP - AP_PUBLISHED_AT))" -ge 15 ] || return 0
    setprop sys.kp.dl3_ap_state "$SECONDS_UP $1 $2" || return 0
    AP_LAST="$1 $2"; AP_PUBLISHED_AT=$SECONDS_UP
}

ap_final() {
    case "$AP_LAST" in failed\ *|driver\ *) set -- "${AP_LAST#* }" ;; *) set -- exit ;; esac
    uptime_seconds || SECONDS_UP=0
    setprop sys.kp.dl3_ap_state "$SECONDS_UP stopped $1" || :
}

status() {
    ap_report "$*"
    [ "$LAST_STATUS" = "$*" ] && return 0
    LAST_STATUS=$*
    echo "$LAST_STATUS" > "$STATE/status"
    log "$LAST_STATUS"
}

# The HMG-API settings file contains the owner's boolean switches.
usb_option() {
    [ -r "$OPTIONS" ] || return 1
    "$BB" awk -v key="$1" '
        { doc = doc $0 }
        END {
            gsub(/[[:space:]]/, "", doc)
            if (doc !~ /^\{("[a-zA-Z0-9_]+":(true|false),)*"[a-zA-Z0-9_]+":(true|false)\}$/) exit 1
            if (doc !~ ("[{,]\"" key "\":true[,}]")) exit 1
        }' "$OPTIONS"
}

log() {
    usb_option usb_diagnostics || return 0
    # One writer (the service). Raw credentials and packet data are never passed here.
    diag_file="$STATE/diagnostic.log"
    read -r up _ < /proc/uptime || return 0
    event="$boot_id ${up%%.*} $*"
    size=0
    [ ! -f "$diag_file" ] || size=$("$BB" wc -c < "$diag_file") || return 0
    if [ $((size + 1024)) -gt 32768 ]; then
        "$BB" mv -f "$diag_file" "$diag_file.1" || return 0
    fi
    "$BB" printf '%s\n' "$event" >> "$diag_file" || :
    "$BB" printf '%s\n' "$event" >&2
}

load_driver() {
    marker="$STATE/load-$MODULE"
    last=; count=0
    [ ! -r "$marker" ] || read -r last count < "$marker"
    case "$count" in ''|*[!0-9]*) count=2 ;; esac
    # Old releases kept this marker through AP startup. A matching owner record
    # proves that particular kernel insertion had already returned successfully.
    if [ -n "$last" ] && [ -r "$STATE/owner-$MODULE" ] &&
        read -r loaded_boot loaded_if < "$STATE/owner-$MODULE" && [ "$loaded_boot" = "$last" ]; then
        last=; count=0
    fi
    if [ "$last" = "$boot_id" ] || [ "$count" -ge 2 ]; then
        proven_forget "$MODULE"
        status "Driver load held after an unsuccessful attempt: $MODULE"; return 1
    fi
    entry=$("$BB" grep "  drv/$BOARD/$MODULE[.]ko$" "$APP/SHA256SUMS")
    [ -n "$entry" ] && (cd "$APP" && echo "$entry" | "$BB" sha256sum -c -) ||
        { status "Driver integrity check failed"; return 1; }
    "$BB" rm -f "$STATE/owner-$MODULE" || return 1
    echo "$boot_id $((count+1))" > "$marker.tmp" &&
        "$BB" mv "$marker.tmp" "$marker" && "$BB" sync || return 1
    set -- "ifname=$WIF" 'if2name=kpp%d'
    [ "$MODULE" != 8851bu ] || set -- "$@" rtw_country_code=KR
    insmod "$APP/drv/$BOARD/$MODULE.ko" "$@" ||
        { proven_forget "$MODULE"; status "Kernel refused $MODULE on $BOARD"; return 1; }
    echo "$boot_id $WIF" > "$STATE/owner-$MODULE.tmp" &&
        "$BB" mv "$STATE/owner-$MODULE.tmp" "$STATE/owner-$MODULE" &&
        "$BB" rm -f "$marker" && "$BB" sync
}

# LAN AP 1.1.0-beta.2: back to normal priority, the service and the hostapd/dnsmasq it started while at -10
# (children inherit nice; beta.1 put only the service back, so they stayed at -10 for the whole drive).
normal_priority() {
    if "$BB" renice 0 -p $$ $HA $DH >/dev/null 2>&1; then RENICED=0; fi
}

uptime_seconds() {
    read -r stamp rest < /proc/uptime || return 1
    SECONDS_UP=${stamp%%.*}
    case "$SECONDS_UP" in ''|*[!0-9]*) return 1 ;; esac
}

# Keep one checkpoint, also when optional diagnostic logging is off.
ax_stage() {
    [ "$MODULE" = 8851bu ] && [ "$AX_TRIAL" = pending ] && [ "$AX_STAGE" != "$1" ] || return 0
    "$BB" printf '%s %s\n' "$boot_id" "$1" > "$AX_PENDING.tmp" &&
        "$BB" mv "$AX_PENDING.tmp" "$AX_PENDING" && "$BB" sync || return 1
    AX_STAGE=$1
}

ax_stage_label() {
    case "$1" in
        driver) echo "AX 드라이버 적재 직전" ;;
        interface) echo "AX 드라이버 반환 · USB 인터페이스 확인 단계" ;;
        ap) echo "USB 핫스팟 기동 진입 (무선 설정·hostapd·DHCP)" ;;
        active) echo "USB 핫스팟 활성 확인" ;;
        *) echo "시작 단계 미확인" ;;
    esac
}

prepare_driver() {
    [ "$MODULE" = 8851bu ] && [ "$AX_TRIAL" = idle ] || return 0
    if ! get_ap_profile; then
        status "$failure"
        sleep "$profile_delay"
        case "$profile_delay" in 2|4|8) profile_delay=$((profile_delay * 2));; *) profile_delay=30;; esac
        return 1
    fi
    AX_TRIAL=pending; AX_STAGE=
    if ! ax_stage "$1"; then
        AX_TRIAL=idle
        status "AX900mini 시작 보호 기록 저장 실패"
        sleep 30
        return 1
    fi
    return 0
}

ax_check_healthy() {
    [ "$AX_TRIAL" = pending ] && [ "$READY" = 1 ] || return 0
    ax_stage active || return 0
    uptime_seconds || return 0
    if [ -z "$AX_HEALTHY_SINCE" ]; then AX_HEALTHY_SINCE=$SECONDS_UP; return 0; fi
    [ "$((SECONDS_UP - AX_HEALTHY_SINCE))" -ge 120 ] || return 0
    if "$BB" rm -f "$AX_PENDING" && "$BB" sync; then AX_TRIAL=stable; fi
}

ax_absent() {
    AX_HEALTHY_SINCE=
    if [ "$AX_TRIAL" = stable ]; then AX_TRIAL=idle; fi
    [ "$AX_HELD" = 1 ] || [ "$AX_TRIAL" = pending ] || return 0
    # During boot USB may enumerate late. Release an interrupted trial only
    # after this service has actually seen AX and then observed a stable absence.
    [ "$AX_SEEN" = 1 ] && uptime_seconds || return 0
    if [ -z "$AX_ABSENT_SINCE" ]; then AX_ABSENT_SINCE=$SECONDS_UP; return 0; fi
    [ "$((SECONDS_UP - AX_ABSENT_SINCE))" -ge 10 ] || return 0
    if "$BB" rm -f "$AX_PENDING" && "$BB" sync; then
        AX_TRIAL=idle; AX_HELD=0; AX_SEEN=0
        status "AX900mini 분리 확인 · 다시 연결 가능"
    fi
}

# LAN AP 1.1.0-beta.1 (Claude, 2026-12-01): a faster start for a dongle that already worked.
# proven-<module> = "<vid:pid> <good boots> <short boots> <hw mode> <channel> <boot id of the last good boot>".
# A good boot: this dongle's AP ran 120 s on the live stock profile. From the second good boot on, the next boot
# loads the driver and starts the AP as soon as the dongle shows up, without waiting for Android, on the stock
# file's SSID and key and the last good channel. A failed driver load or an AX start that stopped before the AP
# was active forgets the record, and the dongle proves itself again.
proven_read() {
    P_ID=; P_GOOD=; P_SHORT=; P_MODE=; P_CH=; P_BOOT=
    [ -r "$STATE/proven-$1" ] && read -r P_ID P_GOOD P_SHORT P_MODE P_CH P_BOOT < "$STATE/proven-$1" || return 1
    case "$P_GOOD:$P_SHORT:$P_CH" in *[!0-9:]*|:*|*::*|*:) return 1 ;; esac
    case "$P_CH" in 0*) return 1 ;; esac
    case "$P_MODE" in
        g) [ "$P_CH" -le 13 ] ;;
        a) [ "$P_CH" -ge 36 ] && [ "$P_CH" -le 165 ] ;;
        *) return 1 ;;
    esac
}

proven_write() {
    "$BB" printf '%s %s %s %s %s %s\n' "$2" "$3" "$4" "$5" "$6" "$7" > "$STATE/proven-$1.tmp" &&
        "$BB" mv "$STATE/proven-$1.tmp" "$STATE/proven-$1" && "$BB" sync
}

proven_forget() {
    [ -e "$STATE/proven-$1" ] || return 0
    "$BB" rm -f "$STATE/proven-$1"
    log "빠른 시작 기록 삭제: $1"
}

fast_dongle() {
    [ -n "$MODULE" ] && proven_read "$MODULE" && [ "$P_ID" = "$vendor:$product" ] && [ "$P_GOOD" -ge 2 ]
}

proven_check() {
    if [ "$READY" != 1 ] || { [ "$AP_SRC" != live ] && [ "$AP_SRC" != linked ]; }; then GOOD_SINCE=; return 0; fi
    [ "$GOOD_COUNTED" != 1 ] && uptime_seconds || return 0
    if [ -z "$GOOD_SINCE" ]; then GOOD_SINCE=$SECONDS_UP; return 0; fi
    [ "$((SECONDS_UP - GOOD_SINCE))" -ge 120 ] || return 0
    GOOD_COUNTED=1
    good=0
    if proven_read "$MODULE" && [ "$P_ID" = "$vendor:$product" ]; then
        [ "$P_BOOT" != "$boot_id" ] || return 0
        good=$P_GOOD
    fi
    [ "$good" -ge 9 ] || good=$((good + 1))
    proven_write "$MODULE" "$vendor:$product" "$good" 0 "$DG_HA_HWMODE" "$DG_HA_CHANNEL" "$boot_id" &&
        log "빠른 시작 기록: 정상 부팅 $good회"
}

# LAN AP 1.1.0-beta.1: a proven AX900mini whose last start had reached an active AP (power off within
# 2 minutes, a short trip) is not held. The third such boot in a row, or a stop at an earlier stage,
# keeps the hold and forgets the proof.
ax_short_trip() {
    proven_read 8851bu || return 0
    if [ "$prev_step" = active ] && [ "$P_GOOD" -ge 2 ] && [ "$P_SHORT" -lt 2 ] &&
        proven_write 8851bu "$P_ID" "$P_GOOD" "$((P_SHORT + 1))" "$P_MODE" "$P_CH" "$P_BOOT" &&
        "$BB" rm -f "$AX_PENDING" && "$BB" sync; then
        AX_HELD=0
        log "AX 짧은 운행 후 시작: 보류하지 않음 ($((P_SHORT + 1))/2)"
    else
        proven_forget 8851bu
    fi
}

# A transport on this dongle proves the running AP's credentials work.
cached_ap_linked() {
    [ "$(cp_count)" -gt 0 ] 2>/dev/null || return 1
    AP_SRC=linked
    DG_HA_HWMODE=$ACTIVE_MODE; DG_HA_CHANNEL=$ACTIVE_CHANNEL
    sync_state "빠른 시작 확인 · 동글 CarPlay 연결" || :
}

verify_cached() {
    [ "$AP_SRC" = cached ] || return 0
    [ "$(getprop sys.boot_completed)" = 1 ] || return 0
    cached_ap_linked && return 0
    VERIFY_TRIES=$((VERIFY_TRIES + 1))
    if stock_profile && [ "$PROFILE_BOOT" = 1 ]; then
        if config_matches_profile; then
            AP_SRC=live
            sync_state "빠른 시작 확인 ch$DG_HA_CHANNEL" || :
        else
            # The phone may have connected during the live lookup.
            cached_ap_linked && return 0
            sync_state "빠른 시작 값 다름 · 재시작" || :
            stop_ap
            start_ap || :
        fi
    elif [ "$PROFILE_NOTE" = "순정값 불일치" ] || [ "$PROFILE_NOTE" = "저장값 대조 실패" ]; then
        cached_ap_linked && return 0
        sync_state "$PROFILE_NOTE" || :
        stop_ap
    fi
}

boot() {
    mkdir -p "$STATE" && "$BB" chmod 700 "$STATE" ||
        { echo "DL3 hotspot: cannot initialize $STATE" >&2; return 1; }
    read -r boot_id < /proc/sys/kernel/random/boot_id || return 1
    LAST_STATUS=; LAST_SYNC=
    status "Android 부팅 완료 대기"
    sync_state "미실행" || :
    "$BB" printf '%s\n' "$boot_id" > "$STATE/status.boot.tmp" &&
        "$BB" mv "$STATE/status.boot.tmp" "$STATE/status.boot" || return 1
    # LAN AP 1.1.0-beta.1: run before the other boot services settle, back to normal once the AP is up
    "$BB" renice -10 -p $$ >/dev/null 2>&1 || :
    case "$(getprop ro.build.product)" in
        DL3.KOR.*.260902|DL322.KOR.*.260902|DL3HEV.KOR.*.260902|DL3HEV22.KOR.*.260902) ;;
        *) status "지원 대상 DL3 펌웨어 확인 실패"; return 1 ;;
    esac
    setprop sys.kp.dongle 0 && setprop sys.kp.aa_ap 0 ||
        { status "프로젝션 준비 상태 초기화 실패"; return 1; }
    status "Checking USB driver and firmware"
    BOARD=$(getprop ro.board.platform)
    read -r release < /proc/sys/kernel/osrelease
    case "$BOARD:$release" in
        tcc803x:3.18.24-tcc|tcc897x:3.18.24-tcc) ;;
        *) status "Unsupported kernel: $BOARD $release"; return 1 ;;
    esac
    # Both ARM modules have the same vermagic. GRT47 built different kernel ABIs.
    case "$BOARD" in
        tcc803x) "$BB" grep -qw __stack_chk_fail /proc/kallsyms ||
                 { status "tcc803x kernel stack protector not confirmed"; return 1; } ;;
    esac
    . "$APP/bin/ap-conf.sh" || { status "핫스팟 설정 도구 로드 실패"; return 1; }
    WIF=dl3ap0
    CONF=/data/misc/wifi/dl3.carplay.hotspot/hostapd.conf
    SRC_DEF=/data/misc/wifi/softap.conf; SRC_ALT=/securedata/wifi/softap.conf
    DG_RUN=1; DG_ST=up; DG_HA_COUNTRY=KR
    HA=; DH=; READY=0; previous=; attempts=0; delay=1; profile_delay=2; LOADED_UP=
    STOP_ON_ACC_OFF=0; ACC=; ACC_DEVICE=; AP_PAUSED=0
    if usb_option usb_stop_on_acc_off; then
        setprop sys.kp.ap_paused 0 || return 1
        STOP_ON_ACC_OFF=1
    elif [ "$(getprop sys.kp.ap_paused)" = 1 ]; then
        setprop sys.kp.ap_paused 0 || :
    fi
    AX_PENDING="$STATE/ax-start.pending"
    AX_STAGE=; AX_HELD=0; AX_TRIAL=idle; AX_SEEN=0; AX_HEALTHY_SINCE=; AX_ABSENT_SINCE=
    AP_SRC=; VERIFY_TRIES=0; GOOD_SINCE=; GOOD_COUNTED=; RENICED=1; prev_step=
    if [ -e "$AX_PENDING" ]; then
        AX_HELD=1
        if read -r prev_boot prev_step < "$AX_PENDING" && [ "$prev_boot" != "$boot_id" ]; then
            "$BB" printf '%s %s\n' "$prev_boot" "$prev_step" > "$STATE/ax-previous.tmp" &&
                "$BB" mv "$STATE/ax-previous.tmp" "$STATE/ax-previous" || :
        fi
        ax_short_trip
    fi
    BID=$boot_id; AP_IP=192.168.43.1; PROC=/proc; PROCNET=/proc/net; BB_OWN=$BB
    DNSPID="$STATE/dns.pid"; DNSIN="$STATE/dns.in"
    stop_orphans
    "$BB" rm -f "$STATE/active"
    trap 'stop_ap; clear_ap_pause; ap_final' EXIT
    trap 'exit 0' TERM INT HUP
    find_usb || :
    # Wait for Android unless a proven dongle is already on the bus.
    status "Android 부팅 완료 대기"
    while [ "$(getprop sys.boot_completed)" != 1 ] && ! { find_usb && fast_dongle; }; do ap_report "$LAST_STATUS"; sleep 1; done
    while :; do
        ap_report "$LAST_STATUS"
        # beta.2: -10 only for the boot rush; no AP within 5 minutes of power-on (no dongle, a failure) ends it too
        [ "$RENICED" != 1 ] || ! uptime_seconds || [ "$SECONDS_UP" -lt 300 ] || normal_priority
        if [ "$MODULE" = 8851bu ]; then
            AX_SEEN=1; AX_ABSENT_SINCE=
        else
            ax_absent
        fi
        sample_acc || :
        if [ -n "$MODULE" ] && ! ap_power_allowed; then
            if ! pause_ap; then status "USB AP 전원 연동 신호 설정 실패"
            elif [ "$ACC" = off ]; then status "시동 꺼짐 · USB AP 종료"
            else status "USB AP 시동 켜짐 확인 대기"; fi
            if [ "$AX_HELD" = 1 ]; then wait_ap 5; else wait_ap 60; fi
            refresh_usb || :
            continue
        fi
        PORT_REASON=
        if [ -z "$MODULE" ]; then
            [ -z "$HA$DH" ] || stop_ap
            clear_ap_pause || :
            if [ "$previous" != absent ]; then
                if [ "$AX_HELD" = 1 ]; then
                    if [ "$AX_SEEN" = 1 ]; then status "AX 분리 확인 중"
                    else status "AX 보류 · 연결 후 분리"; fi
                else
                    status "Waiting for USB Wi-Fi"
                fi
                sync_state "동글 대기" || :
                previous=absent
            fi
            if [ "$AX_HELD" = 1 ] && [ "$AX_SEEN" = 1 ]; then
                sleep 2
            else
                sleep "$delay"
                case "$delay" in 1|2|4|8) delay=$((delay*2)) ;; *) delay=30 ;; esac
                if [ "$delay" -gt 2 ] && uptime_seconds && [ "$SECONDS_UP" -lt 180 ]; then delay=2; fi
            fi
        else
            delay=1
            if [ "$previous" != "$DEVICE:$DEVICE_NUM:$MODULE" ]; then
                stop_ap; previous="$DEVICE:$DEVICE_NUM:$MODULE"; attempts=0; profile_delay=2
                GOOD_SINCE=; GOOD_COUNTED=
                [ "$AX_TRIAL" != stable ] || AX_TRIAL=idle
                sync_state "이번 연결 미실행" || :
                status "Found $MODULE on ${DEVICE##*/}"
            fi
            # A clean insmod return does not cover a later probe or AP failure.
            # Guard only our AX driver and only when we would actually use it.
            if [ "$MODULE" = 8851bu ] && [ "$AX_HELD" = 1 ]; then
                status "AX 보류 · 분리 후 대기"
                sleep 5
            elif [ ! -d "/sys/module/$MODULE" ]; then
                WIF=dl3ap0
                if [ -e "/sys/class/net/$WIF" ]; then
                    status "$WIF already belongs to another device"; sleep 30
                elif prepare_driver driver; then
                    load_driver || return 1
                    uptime_seconds && LOADED_UP=$SECONDS_UP || LOADED_UP=
                    ax_stage interface || { status "AX900mini 적재 후 단계 기록 실패"; return 1; }
                fi
            elif owned_driver && owns_port; then
                if ! prepare_driver interface; then refresh_usb || :; continue; fi
                failure="Waiting for stock Wi-Fi settings or AP startup"
                if maintain_ap; then
                    attempts=0; status "AP active: $MODULE $WIF"
                    [ "$MODULE" != 8851bu ] || ax_check_healthy
                    verify_cached
                    proven_check
                    [ "$RENICED" != 1 ] || normal_priority
                else
                    AX_HEALTHY_SINCE=; GOOD_SINCE=
                    [ "$attempts" -ge 6 ] || attempts=$((attempts+1))
                    status "$failure"
                fi
                if [ "$READY" = 1 ] && [ "$attempts" -gt 0 ]; then
                    wait_ap 5
                elif [ "$READY" = 1 ] && [ "$AP_SRC" = cached ]; then
                    case "$VERIFY_TRIES" in
                        0|1) wait_ap 10 ;;
                        2) wait_ap 20 ;;
                        3) wait_ap 40 ;;
                        *) wait_ap 60 ;;
                    esac
                elif [ "$READY" = 1 ] || [ "$attempts" -ge 6 ]; then wait_ap 60; else wait_ap 5; fi
            else
                [ -z "$HA$DH" ] || stop_ap
                status "${PORT_REASON:-Waiting for a verified $MODULE USB interface}"
                if [ -n "$LOADED_UP" ] && uptime_seconds && [ "$((SECONDS_UP - LOADED_UP))" -lt 20 ]; then sleep 1; else sleep 15; fi
            fi
        fi
        refresh_usb || :
    done
}

owned_driver() {
    owner_boot=; owner_if=
    [ -r "$STATE/owner-$MODULE" ] && read -r owner_boot owner_if < "$STATE/owner-$MODULE" || return 1
    [ "$owner_boot" = "$boot_id" ] || return 1
    [ "$owner_if" = dl3ap0 ] || return 1
    WIF=$owner_if
}

if [ "${DL3_LIB_ONLY:-0}" != 1 ]; then
    AP_LAST=; AP_PUBLISHED_AT=0
    trap 'ap_final' EXIT
    boot
fi
