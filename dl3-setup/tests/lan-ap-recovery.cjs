const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const {spawnSync} = require('node:child_process');
const source = fs.readFileSync(path.join(__dirname, '../lan-ap/svc/hotspot.sh'), 'utf8');
const maintain = source.slice(source.indexOf('maintain_ap() {'), source.indexOf('# DL3 hotspot 1.5.16'));
const record = source.slice(source.indexOf('record_active() {'), source.indexOf('start_ap() {'));
const waiting = source.slice(source.indexOf('                if [ "$READY" = 1 ] && [ "$attempts" -gt 0 ]; then'),
    source.indexOf('\n            else\n                [ -z "$HA$DH" ]'));
assert.ok(waiting.includes('wait_ap 5') && waiting.includes('wait_ap 60'));
const dir = fs.mkdtempSync(path.join(__dirname, 'ap-state-')).replaceAll('\\', '/');
const script = `${record}\n${maintain}
STATE='${dir}'; BB=busybox; boot_id=test-boot; WIF=dl3ap0
busybox() { "$@"; }
child_alive() { if [ "$2" = hostapd ]; then return "$host_status"; else return "$dns_status"; fi; }
wlan_has_ip() { return "$ip_status"; }
stop_ap() { stops=$((stops+1)); }
get_ap_profile() { profile=$((profile+1)); }
start_ap() { starts=$((starts+1)); }
ensure_dhcp() { dhcp=$((dhcp+1)); DH=201; return "$dhcp_status"; }
reset() {
  HA=100; DH=200; ACTIVE_DH=200; READY=1; DNS_FIFO=1; DNS_FIFO_OK=
  stops=0; starts=0; dhcp=0; profile=0; host_status=0; dns_status=0; ip_status=0; dhcp_status=0
}
reset; maintain_ap || exit 1
[ "$stops:$starts:$dhcp:$profile:$DNS_FIFO_OK" = 0:0:0:0:1 ] || exit 2
reset; dns_status=1; maintain_ap || exit 3
[ "$stops:$starts:$dhcp:$profile:$ACTIVE_DH" = 0:0:1:0:201 ] || exit 4
read -r b service h d w < "$STATE/active"
[ "$b:$service:$h:$d:$w" = "test-boot:$$:100:201:dl3ap0" ] || exit 5
reset; dns_status=1; dhcp_status=1; maintain_ap && exit 6
[ "$stops:$starts:$dhcp:$profile" = 0:0:1:0 ] || exit 7
reset; host_status=1; maintain_ap || exit 8
[ "$stops:$starts:$dhcp:$profile" = 1:1:0:1 ] || exit 9
reset; ip_status=1; maintain_ap || exit 10
[ "$stops:$starts:$dhcp:$profile" = 1:1:0:1 ] || exit 11
reset; dns_status=1; real_state=$STATE; STATE=$STATE/missing
maintain_ap && exit 12
[ "$stops:$starts:$dhcp:$profile:$ACTIVE_DH" = 0:0:1:0:200 ] || exit 13
STATE=$real_state; dns_status=0; maintain_ap || exit 14
[ "$ACTIVE_DH:$dhcp" = 201:1 ] || exit 15
wait_ap() { waited=$1; }
wait_next_check() {
${waiting}
}
READY=1; attempts=1; AP_SRC=saved; wait_next_check
[ "$waited" = 5 ] || exit 16
attempts=6; AP_SRC=cached; VERIFY_TRIES=99; wait_next_check
[ "$waited" = 5 ] || exit 17
attempts=0; AP_SRC=saved; wait_next_check
[ "$waited" = 60 ] || exit 18
AP_SRC=cached; VERIFY_TRIES=0; wait_next_check
[ "$waited" = 10 ] || exit 19
READY=0; attempts=6; wait_next_check
[ "$waited" = 60 ] || exit 20
echo 'AP recovery: 6 recovery scenarios and 5 retry timing cases passed'
`;
try {
  const result = spawnSync(process.platform === 'win32' ? 'C:/Program Files/Git/bin/sh.exe' : 'sh', ['-s'], {input: script, encoding: 'utf8'});
  assert.equal(result.status, 0, result.stdout + result.stderr);
  console.log(result.stdout.trim());
} finally {
  fs.rmSync(dir, {recursive: true});
}
