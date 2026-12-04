# Korea Projection 1.8.0-beta.3, StopDragon. Shared AP configuration routines.

conf_ok() { [ "${NS:-0}" -ge 4 ] && [ ${#S2} -ge 1 ] && [ ${#S4} -ge 8 ]; }

src_pick() {
  if [ -e "$SRC_DEF" ] || [ ! -s "$SRC_ALT" ]; then SRC=$SRC_DEF; SRC_USED_ALT=0; SRC_WHY=def
  else SRC=$SRC_ALT; SRC_USED_ALT=1; SRC_WHY=alt-nodef; fi
  parse_conf $SRC
  conf_ok
}

decode() {
  _f=""
  for _b in "$@"; do _f="$_f\\$_b"; done
  $BB printf "$_f\n"
}

# 8진 3자리 바이트 하나 → 10진(자리마다 계산: 앞의 0을 8진으로 잘못 읽지 않게)
# 1.7.3(K-3): 결과를 echo로 내지 않고 _d에 넣는다(바이트마다 $(…) 하위 셸이 생기지 않게)
o2d() {
  _r=${1#?}
  _d=$(( ${1%??}*64 + ${_r%?}*8 + ${_r#?} ))
}

# 이 내비의 softap.conf(형식 3)는 순정 안드로이드 WifiApConfigStore 꼴이 아니다: 자바 writeUTF 문자열(2바이트 길이 + 바이트)로
# S1 일반 핫스팟 SSID, S2 카플레이 SSID, S3, S4 카플레이 비밀번호가 들어 있다.
# 산술 전에 길이를 먼저 확인한다: 틀린 $(( ))는 스크립트 전체를 끝낸다.
# 1.7.4(B-6): 순정 일반 핫스팟 이름(S1)·비밀번호(S3)가 한글이면 예전에는 그 문자열을 건너뛰어 개수가 밀렸다(S2가 S1 자리로,
# NS=3이라 서비스가 "문자열 4개를 찾지 못함"으로 시작하지 않음, 1.7.2부터). 그래서 1번째·3번째 문자열에서만 올바른 UTF-8
# 여러 바이트 글자(앞 바이트 C2~F4 + 이어지는 바이트 80~BF)를 받는다. hostapd 설정에 들어가는 S2·S4는 예전처럼 32~126만 받는다
# (줄바꿈·제어 문자가 설정 파일에 들어가지 않게). 영문 이름만 있는 파일의 결과는 예전과 바이트까지 같다(stub-test 비교).
parse_conf() {
  NS=0
  [ -s "$1" ] || return 1
  # od -b 줄: 7자리 위치 다음에 3자리 바이트들. 바이트만 남긴다
  set -- $(for _t in $($BB od -b -v "$1"); do [ ${#_t} -eq 3 ] && echo $_t; done)
  N=$#
  [ $N -ge 4 ] || return 1
  i=0
  for _t in "$@"; do o2d $_t; eval "o$i=$_t; b$i=$_d"; i=$((i+1)); done
  # 베타 3(B3-12): 첫 4바이트 = 형식 버전(int, 니로 3). 기록용
  SVER=$(( b0 * 16777216 + b1 * 65536 + b2 * 256 + b3 ))
  i=0
  while [ $((i+2)) -lt $N ]; do
    eval "_L=\$(( b$i*256 + b$((i+1)) ))"
    if [ $_L -ge 1 ] && [ $_L -le 63 ] && [ $((i+2+_L)) -le $N ]; then
      _ok=1; j=$((i+2)); _e=$((i+2+_L))
      # 이번 문자열이 몇 번째가 되는가: 1·3번째(S1·S3)만 UTF-8 글자를 받는다
      case $NS in 0|2) _u8=1 ;; *) _u8=0 ;; esac
      while [ $j -lt $_e ]; do
        eval "_v=\$b$j"
        if [ $_v -ge 32 ] && [ $_v -le 126 ]; then j=$((j+1)); continue; fi
        if [ $_u8 = 1 ] && [ $_v -ge 194 ] && [ $_v -le 244 ]; then
          # 이어지는 바이트 수: C2~DF 1개, E0~EF 2개, F0~F4 3개. 모두 80~BF이고 문자열 안에 있어야 한다
          if [ $_v -le 223 ]; then _n=1; elif [ $_v -le 239 ]; then _n=2; else _n=3; fi
          [ $((j+_n)) -lt $_e ] || { _ok=0; break; }
          _k=1
          while [ $_k -le $_n ]; do
            eval "_w=\$b$((j+_k))"
            if [ $_w -lt 128 ] || [ $_w -gt 191 ]; then _ok=0; break; fi
            _k=$((_k+1))
          done
          [ $_ok = 1 ] || break
          j=$((j+1+_n)); continue
        fi
        _ok=0; break
      done
      if [ $_ok -eq 1 ]; then
        B=""; j=$((i+2))
        while [ $j -lt $((i+2+_L)) ]; do eval "B=\"\$B \$o$j\""; j=$((j+1)); done
        NS=$((NS+1))
        eval "S$NS=\$(decode \$B)"
        i=$((i+2+_L)); continue
      fi
    fi
    i=$((i+1))
  done
}

# 1.5.6: 5GHz 149번으로 띄운다. 순정 핫스팟 기본값(softap.conf)도 5GHz 149번이다.
# 폭은 순정 netd의 149번 설정과 같은 40MHz(HT40+). 20MHz로는 재부팅 뒤 아이폰이 스스로 붙지 않았다(2026-11-07 니로).
# 니로에서 이 설정으로 AP가 뜨고 아이폰 카플레이가 연결됨을 확인했다(2026-11-07 5GHz 시험 USB, 국가 설정 없이).
# 순정처럼 2.4GHz로 되돌아가는 경로는 두지 않는다(소유자 결정). 대신 Wi-Fi 연결·끊김을 ap.log에 남긴다(wifi_events).
# 베타 2 DG-5(동글 7차 결과, 11-20 메인): 동글 wlan0에서는 이 설정(5GHz 149·HT40+)으로 hostapd가 매번 4초 안에 꺼졌다.
# 그래서 동글 길(드라이버를 올림·올라옴: wait·up·ok)일 때만 채널·대역·폭·나라를 아래 DG_HA_* 값으로 바꿔 쓴다.
# 지금 값은 내장과 같다(2h 차 결과로 정함). DG_HA_HTCAP이 비면 ht_capab 줄을 쓰지 않고(20MHz), DG_HA_COUNTRY가 있으면
# country_code·ieee80211d 줄을 더한다. 내장 Wi-Fi 길의 설정은 예전과 한 글자도 같다.

DG_HA_CHANNEL=${DG_HA_CHANNEL:-149}
DG_HA_HWMODE=${DG_HA_HWMODE:-a}
DG_HA_HTCAP=${DG_HA_HTCAP-[HT40+][SHORT-GI-20][SHORT-GI-40]}
DG_HA_COUNTRY=${DG_HA_COUNTRY:-}
dg_ha_path() { [ "$DG_RUN" = 1 ] && case "$DG_ST" in wait|up|ok) true ;; *) false ;; esac; }
write_conf() {
  _hch=149; _hhm=a; _hht='[HT40+][SHORT-GI-20][SHORT-GI-40]'; _hcc=
  if dg_ha_path; then _hch=$DG_HA_CHANNEL; _hhm=$DG_HA_HWMODE; _hht=$DG_HA_HTCAP; _hcc=$DG_HA_COUNTRY; fi
  $BB cat > $CONF <<CONFEOF
interface=$WIF
driver=nl80211
ctrl_interface=/data/misc/wifi/hostapd
ssid=$S2
channel=$_hch
hw_mode=$_hhm
CONFEOF
  [ -n "$_hht" ] && echo "ht_capab=$_hht" >> $CONF
  [ -n "$_hcc" ] && { echo "country_code=$_hcc"; echo "ieee80211d=1"; } >> $CONF
  $BB cat >> $CONF <<CONFEOF
ieee80211n=1
max_num_sta=5
ignore_broadcast_ssid=0
wpa=2
wpa_key_mgmt=WPA-PSK
rsn_pairwise=CCMP
wpa_passphrase=$S4
CONFEOF
  # hostapd는 wifi 사용자(1010)로 내려가 돈다: 순정 hostapd.conf처럼 그 사용자가 읽을 수 있게
  $BB chown 1000:1010 $CONF; $BB chmod 660 $CONF
}

# --- 1.7.2(P-3): softap.conf가 바뀌면 hostapd를 새 값으로 다시 띄운다 ---
# 순정 "키 생성"(PhoneProjection 무선 설정 화면, WifiApConfigStore.renewPasskey)은 카플레이 SSID와 비밀번호를 둘 다 새로 만든다.
# 그 뒤 아이폰·안드로이드 폰은 새 값을 받는데 우리 hostapd는 옛 값을 써서 붙지 못한다. 그래서 30초 점검에서 파일 서명(md5,
# 못 구하면 크기·시각)을 보고, 카플레이 SSID·비밀번호가 실제로 바뀌었을 때만 다시 띄운다(다시 띄우면 약 20초 끊김).
# 카플레이가 연결되어 있으면(cp_count>0) 끊지 않고 미룬다: 상태 화면에 짧게 알리고, 연결이 끝난 뒤 첫 점검에서 다시 띄운다.
# 순정 AP 경로(stock_ap_mode)는 부르지 않는다. 로그에는 길이만 남긴다. 끝나는 조건: 30초 점검 안에서만 돈다(반복 작업 없음).
# 알려진 한계: 안드로이드 오토 연결은 세지 않는다(cp_count는 카플레이 포트만 본다).
conf_sig() {
  _cs=$($BB md5sum < "$1" 2>/dev/null) && [ -n "$_cs" ] && { echo "${_cs%% *}"; return 0; }
  $BB ls -ln "$1" 2>/dev/null | $BB awk '{ print $5, $6, $7, $8 }'
}
# 우리 hostapd만 멈추고(최대 약 5초 기다림) up이 새 설정으로 다시 띄우게 한다

kp_up() { _U=; { read _U _ux < ${UPTIME:-/proc/uptime}; } 2>/dev/null; _U=${_U%%.*}; case "$_U" in ''|*[!0-9]*) _U= ;; esac; return 0; }

our_dhcp_on() {
  [ -f $DNSPID ] || return 1
  # 묶음 H 재리뷰(낮음 2): 읽기 전에 비워 지난 값으로 판단하지 않고, 그 사이 파일이 사라져도 오류 줄이 새지 않게
  _dp=; _db=; { read _dp _db < $DNSPID; } 2>/dev/null
  case "$_dp" in ''|*[!0-9]*) return 1 ;; esac
  [ "$_db" = "${BID:-$(cat $BOOT_ID 2>/dev/null)}" ] && [ -r $PROC/$_dp/stat ] || return 1
  _dc=; _ds=; { read _dx _dc _ds _dr < $PROC/$_dp/stat; } 2>/dev/null
  # 묶음 H 최종(리뷰 낮음 2): 끝났지만 아직 거두지 않은 좀비(상태 Z)는 살아 있다고 보지 않는다(그러면 다시 띄우지 않아 DHCP가 빔)
  [ "$_dc" = "(dnsmasq)" ] && [ "$_ds" != Z ]
}

dns_stdin() {
  rm -f $DNSIN 2>/dev/null
  $BB mkfifo $DNSIN 2>/dev/null || $BB mknod $DNSIN p 2>/dev/null \
    || { [ "$BB" != "$BB_OWN" ] && { $BB_OWN mkfifo $DNSIN || $BB_OWN mknod $DNSIN p; } 2>/dev/null; } || return 1
  [ -p $DNSIN ]
}

dns_stuck() {
  [ -f $DNSPID ] || return 1
  _kp=; _kb=; { read _kp _kb < $DNSPID; } 2>/dev/null
  case "$_kp" in ''|*[!0-9]*) return 1 ;; esac
  [ "$_kb" = "${BID:-$(cat $BOOT_ID 2>/dev/null)}" ] && [ -r $PROC/$_kp/stat ] || return 1
  _kpp=; { read _k1 _kc _k3 _kpp _kr < $PROC/$_kp/stat; } 2>/dev/null
  [ "$_kpp" = "$$" ] || return 1
  kill $_kp 2>/dev/null
  # 묶음 J 리뷰(낮음): 끝났는지(/proc에서 사라짐 또는 좀비 Z) 1초 간격으로 세 번까지만 본다. 끝났으면 wait로 거두고(좀비를 남기지 않음),
  # TERM을 무시해 끝나지 않으면 기다리지 않고 넘어간다(서비스의 30초 반복이 멈추지 않게)
  _kw=0
  while :; do
    _ks=; [ -r $PROC/$_kp/stat ] && { read _k1 _kc _ks _kr < $PROC/$_kp/stat; } 2>/dev/null
    if [ -z "$_ks" ] || [ "$_ks" = Z ]; then wait $_kp 2>/dev/null; break; fi
    # 묶음 J 리뷰(낮음 6): 세 번 본 뒤에도 끝나지 않았으면 kill -9를 한 번 보내고 넘어간다(대상 조건은 위와 같음: 이번 부팅·부모가 $$)
    [ $_kw -lt 3 ] || { kill -9 $_kp 2>/dev/null; break; }
    _kw=$((_kw+1)); sleep 1
  done
  return 0
}

dns_rw_ok() { ( eval 'true <> /dev/null' ) 2>/dev/null; }

dns_fifo_died() { sleep 1; ! our_dhcp_on; }

dns_launch() {
  if [ "$1" = fifo ]; then
    DNS_FIFO=1; DNS_FIFO_AT=${TICK_N:-0}
    eval 'dnsmasq --keep-in-foreground --port=0 ${AX_DHCP_PORT:-} --no-resolv --no-poll --dhcp-authoritative --pid-file --interface="$WIF" --bind-interfaces --dhcp-range=192.168.43.10,192.168.43.50,255.255.255.0,1h --dhcp-option=3 --dhcp-option=6 >/dev/null 2>&1 <> "$DNSIN" &'
  else
    DNS_FIFO=0
    dnsmasq --keep-in-foreground --port=0 ${AX_DHCP_PORT:-} --no-resolv --no-poll --dhcp-authoritative --pid-file \
      --interface=$WIF --bind-interfaces \
      --dhcp-range=192.168.43.10,192.168.43.50,255.255.255.0,1h --dhcp-option=3 --dhcp-option=6 >/dev/null 2>&1 &
  fi
  echo "$! ${BID:-$(cat $BOOT_ID 2>/dev/null)}" > $DNSPID
  kp_up; DNS_UP_AT=$_U
}

dns_exit_note() {
  _dep=; _deb=; [ -f $DNSPID ] && read _dep _deb < $DNSPID 2>/dev/null
  case "$_dep" in ''|*[!0-9]*) return 0 ;; esac
  [ "$_deb" = "${BID:-$(cat $BOOT_ID 2>/dev/null)}" ] || return 0
  [ -d $PROC/$_dep ] && return 0
  # 정말 끝난 프로세스일 때만 거둔다(살아 있으면 wait가 멈춤). 셸 함수로 바뀐 kill·wait(시험)를 건너뛰려고 command로 부른다
  command kill -0 $_dep 2>/dev/null && return 0
  command wait $_dep 2>/dev/null; _der=$?
  case "$_der" in 127) _der=모름 ;; esac
  kp_up; _dea=?; [ -n "$_U" ] && [ -n "$DNS_UP_AT" ] && _dea=$((_U - DNS_UP_AT))
  DNS_EXITN=$((${DNS_EXITN:-0} + 1))
  [ $DNS_EXITN -le 5 ] && log "dnsmasq가 꺼짐: 종료 코드 $_der, 띄운 뒤 ${_dea}초(이번 실행 ${DNS_EXITN}번째)"
  return 0
}

dns_fallback() {
  DNSIN_OFF=1
  log_cap DNS_FB "dnsmasq를 FIFO 표준입력으로 띄웠지만 떠 있지 않음: 예전 방식으로 띄움(CPU를 더 씀)" "dnsmasq를 FIFO로 띄우지 못해 예전 방식으로 내림"
}

log_cap() {
  eval "_lc=\$((\${$1:-0}+1)); $1=\$_lc"
  if [ $_lc -le 3 ]; then log "$2"
  elif [ $_lc = 4 ]; then log "$3: 이번 실행에서는 이 기록을 더 남기지 않음"; fi
}

wlan_has_ip() {
  wlan_info=$("$BB" ifconfig "$WIF" 2>/dev/null) || return 1
  case "$wlan_info" in
    # Firmware mksh R43 has no POSIX character classes; BusyBox separates the address with a space.
    *"inet addr:"*) wlan_addr=${wlan_info#*inet addr:}; [ "${wlan_addr%% *}" = "$AP_IP" ] ;;
    *) return 1 ;;
  esac
}

cp_count() {
  _ifl=$(cp_ifs)
  _v4=; for _x in $_ifl; do
    _a=$($BB ifconfig $_x 2>/dev/null | $BB awk '/inet addr:/ { a = $0; sub(/.*inet addr:/, "", a); sub(/ .*/, "", a); print a; exit }')
    [ -n "$_a" ] && _v4="$_v4 $_a"
  done
  # 있는 파일만 넘긴다(IPv6가 꺼진 커널에는 if_inet6·tcp6이 없다. 하나도 없으면 awk가 표준입력을 기다리므로 0)
  _pf=; for _x in if_inet6 tcp tcp6; do [ -r $PROCNET/$_x ] && _pf="$_pf $PROCNET/$_x"; done
  [ -n "$_pf" ] || { echo 0; return 0; }
  $BB awk -v v4="$_v4" -v ifl=" $_ifl " '
    function le(w) { return substr(w, 7, 2) substr(w, 5, 2) substr(w, 3, 2) substr(w, 1, 2) }
    BEGIN { k = split(v4, vs, " "); for (i = 1; i <= k; i++) if (split(vs[i], o, ".") == 4) ok4[sprintf("%02X%02X%02X%02X", o[1], o[2], o[3], o[4])] = 1 }
    FILENAME ~ /if_inet6$/ { if (index(ifl, " " $6 " ") > 0) ok6[toupper($1)] = 1; next }
    $4 == "01" && split($2, p, ":") == 2 && p[2] == "1B58" {
      a = toupper(p[1])
      # busybox 1.8.1 awk가 함수 호출 결과로 in을 못 쓸 수 있어 변수에 담아 본다
      if (length(a) == 8) { k = le(a); if (k in ok4) n++; next }
      if (length(a) != 32) next
      f = le(substr(a, 1, 8)) le(substr(a, 9, 8)) le(substr(a, 17, 8)) le(substr(a, 25, 8))
      if (f in ok6) n++
      else if (substr(f, 1, 24) == "00000000000000000000FFFF") { k = substr(f, 25, 8); if (k in ok4) n++ }
    }
    END { print n + 0 }' $_pf 2>/dev/null || echo 0
}

cp_ifs() { echo "$WIF"; }

beta3_up() {
$BB ifconfig $WIF $AP_IP netmask 255.255.255.0 up 2>/dev/null || return 1
hostapd $CONF >/dev/null 2>&1 &
HA=$!
sleep 4
$BB ifconfig $WIF $AP_IP netmask 255.255.255.0 up 2>/dev/null || return 1
child_alive "$HA" hostapd && wlan_has_ip || { failure="AP startup failed (hostapd/interface)"; return 1; }
ensure_dhcp
}

ensure_dhcp() {
  if our_dhcp_on; then
    # 묶음 H 최종(리뷰 중간 1): FIFO로 띄운 것이 점검에서 살아 있는 것을 한 번이라도 보면, 이 차에서는 FIFO가 된다(DNS_FIFO_OK).
    # 그 뒤의 죽음은 FIFO 탓으로 보지 않고 다시 FIFO로 띄운다. 그동안 쌓인 "이어진 실패" 횟수도 비운다
    # 묶음 H 재리뷰(중간 2): 띄운 회차(DNS_FIFO_AT)와 같은 회차에서 본 것은 치지 않는다(conf_tick → restart_hostapd → up 직후의
    # main up()이 1초 산 것을 성공으로 치지 않게). 다음 30초 회차(TICK_N, 메인 반복이 올림)에서 살아 있어야 OK
    [ "$DNS_FIFO" = 1 ] && [ "${TICK_N:-0}" != "$DNS_FIFO_AT" ] && { DNS_FIFO_OK=1; DNS_FB=0; }
  else
    # netd와 같은 꼴: 값 없는 --pid-file(이 내비에는 /var/run이 없다)
    # PF-1(니로 2026-11-15, dnsmasq가 CPU 26.2%): 순정 dnsmasq(Android 판)는 표준입력에서 명령을 읽는다. 뒤에서 그냥 띄우면
    # 표준입력이 /dev/null이라 읽을 때마다 끝이 바로 돌아와 쉬지 않고 돈다(추정). FIFO를 읽기·쓰기로 열어 준다: 쓰는 쪽도
    # dnsmasq가 쥐어 끝이 오지 않고, 아무도 쓰지 않아 읽을 것도 없다(netd의 파이프와 같은 상태). 프로세스를 더 띄우지 않는다.
    # 지키는 성질: 어떤 실패에서도 hostapd만 있고 DHCP가 없는 상태를 남기지 않는다. 예전 방식(표준입력 리다이렉션 없음)은
    # 동작은 하고 CPU만 더 쓴다. 예전 방식으로 띄우는 경우:
    # ① 셸이 읽기·쓰기 열기를 받지 않음(dns_rw_ok, 이번 실행 내내, 로그 한 번) ② FIFO를 만들지 못함(로그 한 번)
    # ③ FIFO가 된다고 아직 모르는데(DNS_FIFO_OK 없음) FIFO로 띄운 것이 떠 있지 않음: 띄운 직후 1초 확인 또는 다음 점검
    #    (FIFO를 열지 못함, FIFO에서만 바로 끝남, 그 밖의 이유를 가리지 않음). 이번 실행에서는 DNSIN_OFF=1로 예전 방식.
    # 예전 방식으로 내린 뒤 예전 방식도 떠 있지 않으면 원인이 FIFO가 아니었으므로 DNSIN_OFF를 비우고 다시 FIFO를 시도한다
    # (FIFO→예전→FIFO…가 되풀이되어도 점검마다 dnsmasq는 늘 띄운다, 로그는 log_cap 3번 한도). 일부러 끈 것(stop_ours)은 DNS_FIFO가 비어 여기에 걸리지 않는다
    # 직전에 띄운 pid가 살아 있는데 dnsmasq가 아니면(아직 dnsmasq로 바뀌기 전의 하위 셸 등) 먼저 끝낸다: 둘이 뜨지 않게
    # 베타 3(B3-11): 우리가 띄운 dnsmasq가 꺼졌으면 종료 코드와 띄운 뒤 시간을 한 줄(같은 실행 5번까지)
    [ -n "$DNS_FIFO" ] && dns_exit_note
    [ -n "$DNS_FIFO" ] && dns_stuck
    if [ "$DNS_FIFO" = 1 ]; then
      [ "$DNS_FIFO_OK" = 1 ] || dns_fallback
    elif [ "$DNS_FIFO" = 0 ] && [ "$DNSIN_OFF" = 1 ]; then
      DNSIN_OFF=
    fi
    if [ -z "$DNS_RW" ]; then
      if dns_rw_ok; then DNS_RW=1
      else DNS_RW=0; log "이 내비의 셸이 FIFO 표준입력 열기를 받지 않음: dnsmasq를 예전 방식으로 띄움(CPU를 더 씀)"; fi
    fi
    if [ "$DNS_RW" = 1 ] && [ -z "$DNSIN_OFF" ] && dns_stdin; then
      DNS_FIFO_OK=
      dns_launch fifo
      # 낮음 4: FIFO가 된다고 아직 모르면 1초 뒤 한 번 보고, 떠 있지 않으면 같은 점검에서 바로 예전 방식으로(부팅 직후 DHCP 공백을 줄임).
      # 1초 뒤 살아 있는 것은 "된다"로 치지 않는다(다음 점검에서 살아 있어야 DNS_FIFO_OK)
      if [ "$DNS_FIFO_OK" != 1 ] && dns_fifo_died; then
        dns_stuck
        dns_fallback
        dns_launch old
      fi
    else
      if [ "$DNS_RW" = 1 ] && [ -z "$DNSIN_OFF" ] && [ -z "$DNSIN_TOLD" ]; then
        log "dnsmasq 표준입력용 FIFO를 만들지 못함: 예전 방식으로 띄움(CPU를 더 씀)"
        DNSIN_TOLD=1
      fi
      dns_launch old
    fi
    # 바로 꺼지는 dnsmasq(포트를 못 잡음 등)를 30초마다 다시 띄워도 기록은 이번 실행에 3번까지만(리뷰 L1)
    DN_STARTS=$((${DN_STARTS:-0}+1))
    if [ $DN_STARTS -le 3 ]; then log "dnsmasq 시작"
    elif [ $DN_STARTS = 4 ]; then log "dnsmasq가 자꾸 꺼짐: 이번 실행에서는 시작 기록을 더 남기지 않음"; fi
  fi
read -r DH _boot < "$DNSPID" || return 1
sleep 1
child_alive "$DH" dnsmasq || { failure="DHCP server exited during AP startup"; return 1; }
}
