#!/system/bin/sh
# Print a consistent four-column registry with an end marker. Both callers only read it.
cd "$1" && [ -r apps ] && [ -x apps ] || exit 1
snapshot() { cat packages.db && echo @end; }
# KitKat has mksh's raw print. POSIX host shells and newer builds have printf.
line() {
    if command -v printf >/dev/null 2>&1; then printf '%s\n' "$1"; else print -r -- "$1"; fi
}
rows=$(snapshot) || exit 1
case "$rows" in *'
@end') ;; *) exit 1 ;; esac
validate() {
    ids='|'
    while IFS= read -r row; do
        case "$row" in ''|'#'*) continue ;; esac
        case "$row" in *'|'*'|'*'|'*'|'*) exit 1 ;; *'|'*'|'*'|'*) ;; *) exit 1 ;; esac
        id=${row%%\|*}
        tail=${row#*\|}; tail=${tail#*\|}
        case "${tail%%\|*}" in 0|1) ;; *) exit 1 ;; esac
        case "$id" in ''|.*|-*|*..*|*[!a-zA-Z0-9_.-]*) exit 1 ;; esac
        case "$ids" in *"|$id|"*) exit 1 ;; esac
        [ -d "apps/$id" ] || exit 1
        ids="$ids$id|"
    done
    [ "$ids" != '|' ] || exit 1
    for dir in apps/*; do
        [ -d "$dir" ] || continue
        case "$ids" in *"|${dir#apps/}|"*) ;; *) exit 1 ;; esac
    done
}
# Use a pipe. KitKat's shell implements here-documents using a temporary file.
line "${rows%@end}" | validate || exit 1
end=$(snapshot) && [ "$rows" = "$end" ] || exit 1
line "$rows"
