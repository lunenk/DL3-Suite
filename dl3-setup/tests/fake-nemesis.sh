#!/system/bin/sh
# Emulator fixture. Log calls so the screen tests can assert what each refresh read.
F=/data/local/tmp/fake
echo "$1 $2" >> "$F/calls"
case "$1" in
    version) cat "$F/version" ;;
    pkg-info) cat "$F/info/$2" ;;
    queue)
        if [ "$2" = add ]; then
            echo "$3" >> "$F/submissions"
            if [ -f "$F/hold-add" ]; then
                second=0
                while [ -f "$F/hold-add" ] && [ "$second" -lt 60 ]; do second=$((second + 1)); sleep 1; done
            fi
        fi
        case "$2" in list) cat "$F/queue" ;; add) echo "queued 1 ${3##*/}"; j=${3##*/}; { echo "9 queued install ${j%.zip} rc=0 unclean=0" >> "$F/queue"; } 2>/dev/null || true ;; uninstall) echo "queued 1 $3" ;; *) exit 1 ;; esac ;;
    root)
        [ "$2" = -c ] || exit 1
        cmd=${3//\/data\/nemesis/$F/nemesis}
        sh -c "${cmd//\/data\/hmgapi/$F/hmgapi}" ;;
    reboot) echo "reboot (fake)" ;;
    *) exit 1 ;;
esac
