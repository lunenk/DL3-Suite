#!/system/bin/sh
# Run via NEMESIS USB "execute". Its USB "install" handler opens the native
# Package Manager while the queue writes packages.db; the Manager calls pkg-list.
db=${DL3_TEST_ROOT:-}/data/nemesis
package="$PWD/packages/dl3.setup.zip"
want='@SETUP_VERSION@'
want_code=23

stop() { echo "$*" >&2; exit 1; }

# Return the verified package version from native pkg-info. Names and descriptions
# are arbitrary text and never used as commands.
setup_version() {
    info=$(nemesis pkg-info "$1") || return 1
    id= version= installed=
    while IFS= read -r line; do
        case "$line" in id=*) id=${line#id=} ;; package-version=*) version=${line#package-version=} ;; installed=*) installed=${line#installed=} ;; esac
    done <<INFO
$info
INFO
    [ "$id" = dl3.setup ] && [ -n "$version" ] || return 1
    [ "$1" != dl3.setup ] || [ "$installed" = 1 ] || return 1
    echo "$version"
}

# Package labels were reused. Read the Android package's own name/code before
# deciding that an existing installation matches this release.
android_setup_build() {
    packages=$(pm list packages) || return 1
    system_seen= setup_seen=
    while IFS= read -r row; do
        case "$row" in
            package:android) system_seen=1 ;;
            package:kr.dl3.setup) [ -z "$setup_seen" ] || return 1; setup_seen=1 ;;
            package:?*) ;;
            *) return 1 ;;
        esac
    done <<PACKAGES
$packages
PACKAGES
    [ -n "$system_seen" ] || return 1
    if [ -z "$setup_seen" ]; then echo absent; return 0; fi

    details=$(dumpsys package kr.dl3.setup) || return 1
    section= found= code= name=
    while IFS= read -r line; do
        case "$line" in
            Packages:) section=packages; continue ;;
            ' '*) ;;
            *) section=; continue ;;
        esac
        [ "$section" = packages ] || continue
        while [ "${line# }" != "$line" ]; do line=${line# }; done
        case "$line" in
            'Package [kr.dl3.setup] ('*'):') [ -z "$found" ] || return 1; found=1 ;;
            'Package ['*) return 1 ;;
            versionCode=*)
                [ -n "$found" ] && [ -z "$code" ] || return 1
                code=${line#versionCode=}; code=${code%% *}
                case "$code" in ''|*[!0-9]*) return 1 ;; esac ;;
            versionName=*)
                [ -n "$found" ] && [ -z "$name" ] || return 1
                name=${line#versionName=}
                case "$name" in ''|*[!0-9A-Za-z._-]*) return 1 ;; esac ;;
        esac
    done <<DETAILS
$details
DETAILS
    [ -n "$found" ] && [ -n "$code" ] && [ -n "$name" ] || return 1
    echo "$name/$code"
}

# Compare dotted decimal versions. Limit numeric conversion to the range supported
# by the head unit's shell; an unrecognised version must not authorize an update.
version_order() {
    left=$1 right=$2
    for v in "$left" "$right"; do
        case "$v" in ''|.*|*.|*..*|*[!0-9.]*) return 1 ;; esac
    done
    while [ -n "$left$right" ]; do
        l=${left%%.*}; r=${right%%.*}
        case "$left" in *.*) left=${left#*.} ;; *) left= ;; esac
        case "$right" in *.*) right=${right#*.} ;; *) right= ;; esac
        while [ "${l#0}" != "$l" ]; do l=${l#0}; done
        while [ "${r#0}" != "$r" ]; do r=${r#0}; done
        [ "${#l}" -le 9 ] && [ "${#r}" -le 9 ] || return 1
        if [ "${l:-0}" -lt "${r:-0}" ]; then echo older; return; fi
        if [ "${l:-0}" -gt "${r:-0}" ]; then echo newer; return; fi
    done
    echo equal
}

# With no job number, require an idle queue. With a job number, watch only that job.
queue_state() {
    queue=$(nemesis queue list) || return 1
    pending=idle
    while read -r seq state action id rc unclean extra; do
        [ -n "$seq$state$action$id$rc$unclean$extra" ] || continue
        if [ "$seq" = reboot ] && [ "$state" = requested ] && [ -z "$action$id$rc$unclean$extra" ]; then continue; fi
        case "$seq" in ''|*[!0-9]*) return 1 ;; esac
        case "$state" in queued|running|failed|interrupted) ;; *) return 1 ;; esac
        [ -n "$action" ] && [ -n "$id" ] && [ -z "$extra" ] || return 1
        case "$rc" in rc=*) ;; *) return 1 ;; esac
        case "$unclean" in unclean=0|unclean=1) ;; *) return 1 ;; esac
        if [ -z "$1" ]; then
            case "$state" in queued|running) pending=busy ;; esac
        elif [ "$seq" = "$1" ]; then
            [ "$action $id" = 'install dl3.setup' ] || return 1
            pending=$state
        fi
    done <<JOBS
$queue
JOBS
    echo "$pending"
}

main() {
    version=$(nemesis version) || stop "NEMESIS 버전을 확인할 수 없습니다."
    order=$(version_order "$version" 1.17.1) && [ "$order" != older ] || stop "NEMESIS 1.17.1 이상이 필요합니다."
    [ "$(queue_state)" = idle ] || stop "대기열이 비어 있는지 확인할 수 없습니다. 진행 중인 작업이 끝난 뒤 다시 실행해 주세요."
    sh scripts/pre.sh --requirements-only || exit 1
    [ "$(setup_version "$package")" = "$want" ] || stop "통합 설치 패키지 ID 또는 버전을 확인할 수 없습니다."
    inventory=$(sh scripts/registry.sh "$db") || stop "NEMESIS 등록 목록과 패키지 폴더가 일치하는지 확인할 수 없습니다."
    self= hmg= upgrade=
    while IFS='|' read -r id rest; do
        case "$id" in dl3.setup) self=1 ;; hmgapi) hmg=1 ;; esac
    done <<REGISTRY
$inventory
REGISTRY
    [ -n "$hmg" ] || stop "NEMESIS 목록에서 HMG-API 등록을 확인할 수 없습니다."
    build=$(android_setup_build) || stop "Android 통합 설치 앱의 버전을 확인할 수 없습니다. USB 대상은 $want (코드 $want_code)입니다."
    if [ -n "$self" ]; then
        current=$(setup_version dl3.setup) || stop "기존 통합 설치 버전을 확인할 수 없습니다."
        echo "기존 DL3 통합 설치 등록 $current · Android 버전/코드 $build · USB 대상 $want/$want_code"
        if [ "$current" = "$want" ] && [ "$build" = "$want/$want_code" ]; then
            echo "이미 DL3 통합 설치 $want (코드 $want_code)입니다."; return 0
        fi
        case "$current/$build" in
            # The released 1.0.1 (codes 6 and 7) and 1.0.2 (code 8): NEMESIS updates it in place through the queue (Claude, 1.0.2·1.0.3).
            # 1.0.3 code 9 was withdrawn on its release day and replaced by 1.0.3 code 10: not updated here (stop below).
            # Stock AP + AA beta1 (1.0.99.1, code 11) updates 1.0.3 code 10 the same way, and beta2 (1.0.99.2, code 12) beta1 (Claude, 2026-11-29).
            # beta3 (1.0.99.3, code 13) also updates beta2 (Claude, 2026-11-30), beta4 (1.0.99.4, code 14) beta3, beta5 (1.0.99.5, code 15) beta4, beta6 (1.0.99.6, code 16) beta5, beta7 (1.0.99.7, code 17) beta6, beta8 (1.0.99.8, code 18) beta7, and beta9 (1.0.99.9, code 19) beta8.
            1.0.1/1.0.1/6|1.0.1/1.0.1/7|1.0.2/1.0.2/8|1.0.3/1.0.3/10|1.0.99.1/1.0.99.1/11|1.0.99.2/1.0.99.2/12|1.0.99.3/1.0.99.3/13|1.0.99.4/1.0.99.4/14|1.0.99.5/1.0.99.5/15|1.0.99.6/1.0.99.6/16|1.0.99.7/1.0.99.7/17|1.0.99.8/1.0.99.8/18|1.0.99.9/1.0.99.9/19|1.0.99.9.1/1.0.99.9.1/20|1.1.0/1.1.0/21|1.1.1/1.1.1/22) upgrade=$build ;;
            1.0.1/1.0.1/2|1.0.2/1.0.2/3|1.0.3/1.0.3/4|1.0.4/1.0.4/5)
                stop "이전 DL3 통합 설치가 등록되어 있습니다. 자동 교체를 중단했습니다. 기존 설치기 제거가 필요하면 NEMESIS 매니저에서 DL3 통합 설치 항목만 확인해 주세요." ;;
            *) stop "등록 상태와 Android 빌드를 확인해 주세요. 기존 설치기를 보존했습니다." ;;
        esac
    fi
    [ -n "$upgrade" ] || [ "$build" = absent ] || stop "등록되지 않은 Android 통합 설치 앱 $build 값이 확인됐습니다. USB 대상은 $want/$want_code 입니다. 기존 설치기를 보존했습니다."
    final=$(sh scripts/registry.sh "$db") && [ "$inventory" = "$final" ] && [ "$(queue_state)" = idle ] || stop "조회 중 설치 상태가 바뀌었습니다."
    n=1
    while [ -e "DL3-packages-before-$n.db" ]; do n=$((n + 1)); done
    backup="DL3-packages-before-$n.db"
    (set -C; cat "$db/packages.db" > "$backup") || stop "USB에 등록 목록 사본을 저장하지 못했습니다."
    saved=$(cat "$backup" && echo @end) && [ "$saved" = "$inventory" ] || stop "USB 등록 목록 사본을 검증하지 못했습니다."
    sync
    echo "설치 전 등록 목록: $backup"
    [ "$(android_setup_build)" = "${upgrade:-absent}" ] || stop "조회 중 Android 통합 설치 앱 상태가 바뀌었습니다. 기존 설치기를 보존했습니다."
    [ -z "$upgrade" ] || echo "DL3 통합 설치 $current → $want 업데이트"
    queued=$(nemesis queue add "$package") || stop "설치 대기열에 추가할 수 없습니다. $queued"
    job=${queued#queued }; job=${job% dl3.setup}
    case "$job" in ''|*[!0-9]*) stop "작업 번호를 확인할 수 없습니다. $queued" ;; esac
    [ "$queued" = "queued $job dl3.setup" ] || stop "작업 응답을 확인할 수 없습니다. $queued"

    # Successful jobs disappear from the queue. Confirm the installed version.
    tries=0
    while [ "$tries" -lt 150 ]; do
        state=$(queue_state "$job") || stop "작업 $job 상태를 확인할 수 없습니다."
        case "$state" in failed|interrupted) stop "작업 $job 중단: $state" ;; esac
        if [ "$state" = idle ]; then
            final=$(sh scripts/registry.sh "$db") && [ "$(setup_version dl3.setup)" = "$want" ] && [ "$(android_setup_build)" = "$want/$want_code" ] || stop "설치 완료 상태를 확인할 수 없습니다."
            while IFS= read -r row; do
                case "$row" in ''|'#'*|dl3.setup'|'*|@end) continue ;; esac
                case "
$final
" in *"
$row
"*) ;; *) stop "설치 전 등록이 달라졌습니다. $backup 파일을 보관해 주세요." ;; esac
            done <<REGISTRY
$inventory
REGISTRY
            echo "DL3 통합 설치 $want 설치 완료"
            return 0
        fi
        tries=$((tries + 1))
        sleep 2
    done
    stop "작업 $job 완료를 기다리는 시간이 지났습니다. 대기열을 확인해 주세요."
}
(
    main || exit $?
    sync
    # The queue and Android version are verified before opening the installed APK.
    # NEMESIS shows its USB result dialog afterwards; dismiss it to continue here.
    opened=$(am start -W -n kr.dl3.setup/.Setup 2>&1)
    open_rc=$?
    printf '%s\n' "$opened"
    [ "$open_rc" = 0 ] && case "$opened" in *'Status: ok'*) true ;; *) false ;; esac \
        || stop "통합 설치 앱은 준비됐지만 화면을 열지 못했습니다. 앱 목록에서 ‘DL3 통합 설치’를 열어 주세요."
    echo "설치 화면을 열었습니다. NEMESIS 완료 알림을 확인한 뒤 계속해 주세요."
) > DL3-setup-result.txt 2>&1
rc=$?
sync
exit "$rc"
