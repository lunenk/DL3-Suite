"""Exercise the packaged entry point with real registry files and a fixture NEMESIS queue."""
import os
import io
import shutil
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
from zipfile import ZipFile


def check_shell_bytes(archive, prefix=""):
    for name in archive.namelist():
        if name.endswith(".sh"):
            assert b"\r" not in archive.read(name), f"Non-POSIX shell line endings: {prefix}{name}"
        elif name.endswith((".zip", ".apk")):
            with ZipFile(io.BytesIO(archive.read(name))) as nested:
                check_shell_bytes(nested, prefix + name + "!/")


with TemporaryDirectory() as temp:
    root = Path(temp)
    usb = root / "usb"
    with ZipFile(sys.argv[1]) as package:
        # Check the actual release bytes before read_text() normalizes newlines.
        check_shell_bytes(package)
        package.extractall(usb)
    assert "type=execute\npath=start-setup.sh" in (usb / "NEMESIS.data").read_text()
    base = root / "data/nemesis"
    apps = base / "apps"
    db = base / "packages.db"
    # These mirror the files that NEMESIS extracts, including its retained APK.
    def install_files(usb_file, samples):
        with ZipFile(usb_file) as outer, ZipFile(io.BytesIO(outer.read("packages/dl3.setup.zip"))) as setup:
            for name in setup.namelist():
                if name == "NEMESIS.data" or name.startswith(("payload/", "app/")):
                    raw = setup.read(name)
                    dest = samples / "dl3.setup" / name
                    dest.parent.mkdir(parents=True, exist_ok=True)
                    dest.write_bytes(raw)
                    if name.startswith("payload/"):
                        component = samples / Path(name).stem
                        component.mkdir(exist_ok=True)
                        with ZipFile(io.BytesIO(raw)) as package:
                            (component / "NEMESIS.data").write_bytes(package.read("NEMESIS.data"))

    samples = root / "release"
    install_files(sys.argv[1], samples)

    android_app = root / "data/app/kr.dl3.setup-1.apk"
    android_app.parent.mkdir(parents=True)
    (root / "data/local/tmp").mkdir(parents=True)
    tool = root / "bin"
    tool.mkdir()
    env = dict(os.environ, PATH=f"{tool}:{os.environ['PATH']}", DL3_TEST_ROOT=temp)
    (root / "data/hmgapi").mkdir(parents=True)
    (root / "data/hmgapi/installed.txt").write_text("version 1.1.0\n")
    (tool / "getprop").write_text("#!/bin/sh\necho DL3HEV22.KOR.0000.V039.001.260902\n")
    (tool / "nemesis").write_text("""#!/bin/sh
cd "$DL3_TEST_ROOT" || exit 1
echo "$*" >> calls
case "$1:$2" in
    version:) cat nemesis-version 2>/dev/null || echo 1.17.1 ;;
    pkg-info:*)
        case "$2" in
            dl3.setup) v=$(cat version) || exit 1 ;;
            */packages/dl3.setup.zip) v=1.1.2 ;;
            dl3.carplay.hotspot|hmgapi.k5-dl3-usb-carplay|kr.drive.home) cat "meta-$2" 2>/dev/null; exit $? ;;
            *) exit 1 ;;
        esac
        echo id=dl3.setup; echo "package-version=$v"; echo installed=1
        ;;
    queue:list)
        if [ -f queue-polls ]; then
            read left < queue-polls
            if [ "$left" -gt 1 ]; then echo $((left - 1)) > queue-polls
            else rm queue-polls; : > queue; fi
        fi
        cat queue ;;
    queue:add)
        echo 'queued 7 dl3.setup'
        if [ -f fail-job ]; then echo '7 failed install dl3.setup rc=1 unclean=0' > queue
        else
            if [ ! -d data/nemesis/apps/dl3.setup ]; then
                cp -R release/dl3.setup data/nemesis/apps/dl3.setup
                cp release/dl3.setup/app/DL3Setup.apk data/app/kr.dl3.setup-1.apk
                echo 'dl3.setup|DL3 통합 설치|0|application' >> data/nemesis/packages.db
            fi
            echo 1.1.2 > version
            echo "1.1.2 23" > android-build
            if [ -f delay-job ]; then
                echo 2 > queue-polls
                echo '7 running install dl3.setup rc=0 unclean=0' > queue
            fi
        fi
        ;;
    *) exit 1 ;;
esac
""")
    (tool / "pm").write_text("""#!/bin/sh
cd "$DL3_TEST_ROOT" || exit 1
case "$1" in
    path) [ "$2" = kr.dl3.setup ] || exit 1; echo "package:$DL3_TEST_ROOT/data/app/kr.dl3.setup-1.apk"; exit ;;
    install) [ "$2" = -r ] && [ "$#" = 3 ] || exit 1
        # On KitKat the container service opens the path under its own UID.
        case "$(ls -ld "${3%/*}")" in drwx--x--x*) ;; *) echo "Failure [INSTALL_FAILED_INVALID_URI]"; exit 0 ;; esac
        case "$(ls -l "$3")" in -rw-r--r--*) ;; *) echo "Failure [INSTALL_FAILED_INVALID_URI]"; exit 0 ;; esac
        echo install-r >> android-updates
        [ ! -f reject-update ] || { echo "Failure [test]"; exit 1; }
        cp "$3" data/app/kr.dl3.setup-1.apk || exit 1
        echo "1.0.1 7" > android-build; echo Success; exit ;;
    list) [ "$2" = packages ] || exit 1 ;;
    *) exit 1 ;;
esac
[ ! -e fail-pm ] || exit 1
echo package:android
if [ -f android-build ]; then echo package:kr.dl3.setup; fi
if [ -f appear-after-read ]; then echo '1.0.4 5' > android-build; fi
""")
    (tool / "dumpsys").write_text("""#!/bin/sh
[ "$*" = "package kr.dl3.setup" ] || exit 2
cd "$DL3_TEST_ROOT" || exit 1
if [ -f bad-dump ]; then cat bad-dump; exit 0; fi
read name code < android-build || exit 1
echo Packages:
echo '  Package [kr.dl3.setup] (42a9bc):'
echo "    versionCode=$code targetSdk=19"
echo "    versionName=$name"
""")
    (tool / "am").write_text("""#!/bin/sh
cd "$DL3_TEST_ROOT" || exit 1
echo "$*" >> activity-calls
[ "$*" = 'start -W -n kr.dl3.setup/.Setup' ] || exit 2
[ "$(cat version)" = 1.1.2 ] && [ "$(cat android-build)" = '1.1.2 23' ] || exit 3
[ ! -f queue-polls ] || exit 4
if [ -f fail-am ]; then
    case "$(cat fail-am)" in
        error) echo 'Error: Activity class does not exist.'; exit 0 ;;
        timeout) echo 'Status: timeout'; exit 0 ;;
        rc) echo 'Status: ok'; exit 1 ;;
    esac
fi
if [ "${DL3_TEST_REAL_AM:-0}" = 1 ]; then exec /system/bin/am "$@"; fi
echo 'Status: ok'
""")
    for f in tool.iterdir():
        f.chmod(0o755)
    # every payload package has a folder from install_files, so each is registered too
    user = ["battery.watchdog", "bluetooth.pan", "dl3.carplay.hotspot", "hmgapi", "hmgapi.dl3-stock-ap",
            "hmgapi.k5-dl3-usb-carplay", "hmgapi.nemesis-shortcut", "kr.drive.home", "local.hkmc.factory82"]
    records = [("usb-handler", "USB Handler", 1), ("nemesis.update-monitor", "Update Monitor", 1),
               ("dl3.setup", "DL3 통합 설치", 0)] + [(i, i, 0) for i in user]
    for pkg, name, locked in records:
        (apps / pkg).mkdir(parents=True)
        (apps / pkg / "NEMESIS.data").write_text(f"[nemesis]\nid={pkg}\n")
    shutil.copytree(samples, apps, dirs_exist_ok=True)
    shutil.copyfile(samples / "dl3.setup/app/DL3Setup.apk", android_app)
    rows = [f"{pkg}|{name}|{locked}|application\n" for pkg, name, locked in records]
    full = "".join(rows).encode()
    db.write_bytes(full)
    (root / "queue").write_text("2 failed install other rc=24 unclean=0\nreboot requested\n")
    version = root / "version"
    version.write_text("1.0.3\n")
    android = root / "android-build"
    android.write_text("1.0.3 4\n")

    if "--android" in sys.argv:
        # Execute the USB script with KitKat's mksh and toolbox and isolated
        # PackageManager and NEMESIS responses.
        remote = f"/data/local/tmp/dl3-usb-check-{os.getpid()}"
        (root / "three.db").write_bytes(b"".join(row.encode() for row in rows[:3]))
        (root / "before.db").write_bytes(full.replace(rows[2].encode(), b""))
        for f in tool.iterdir():
            f.write_text(f.read_text().replace("#!/bin/sh", "#!/system/bin/sh", 1))

        def device(command):
            raw = subprocess.check_output(["adb", "shell", command + "; echo _RC=$?"], text=True)
            output, rc = raw.rsplit("_RC=", 1)
            if rc.strip() != "0":
                why = subprocess.run(["adb", "shell", f"cat {remote}/usb/DL3-setup-result.txt"], capture_output=True, text=True)
                raise AssertionError((command, output, why.stdout))
            return output

        subprocess.run(["adb", "push", temp + "/.", remote + "/"], check=True)
        try:
            device(f"chmod 755 {remote}/bin/* && mkdir -p {remote}/data/local/tmp")
            start = f"cd {remote}/usb && PATH={remote}/bin:/system/bin DL3_TEST_ROOT={remote} DL3_TEST_REAL_AM=1 sh start-setup.sh"

            def report():
                return device(f"cat {remote}/usb/DL3-setup-result.txt")

            def held(message):
                device(f": > {remote}/activity-calls")
                device("if " + start + "; then false; else true; fi")
                assert message in report(), report()
                assert not device(f"cat {remote}/activity-calls").strip(), "Launched after failed installation"

            def opened():
                device("am force-stop kr.dl3.setup")
                device(f": > {remote}/activity-calls")
                device(start)
                assert device(f"cat {remote}/activity-calls").strip() == "start -W -n kr.dl3.setup/.Setup"
                assert "설치 화면을 열었습니다" in report(), report()
                activities = device("/system/bin/dumpsys activity activities")
                assert any("mResumedActivity:" in line and "kr.dl3.setup/.Setup" in line
                           for line in activities.splitlines()), activities

            held("이전 DL3 통합 설치")
            device(f"echo 1.0.1 > {remote}/version && echo '1.0.1 2' > {remote}/android-build")
            held("1.0.1/2")
            device(f"echo 1.0.5 > {remote}/version && echo '1.0.5 6' > {remote}/android-build")
            held("기존 설치기를 보존")
            # The released 1.0.1 (code 7) is updated in place through the NEMESIS queue.
            device(f"echo 1.0.1 > {remote}/version && echo '1.0.1 7' > {remote}/android-build")
            opened()
            assert "1.0.1 → 1.1.2 업데이트" in report() and "1.1.2 설치 완료" in report(), report()
            opened()
            assert "이미" in report()
            device(f"echo 1.1.0 > {remote}/version && echo '1.1.0 21' > {remote}/android-build && touch {remote}/delay-job")
            opened()
            assert "1.1.0 → 1.1.2 업데이트" in report(), report()
            device(f"rm {remote}/delay-job")
            device(f"cd {remote} && cp three.db data/nemesis/packages.db")
            held("등록 목록")
            device(f"cd {remote} && rm -r data/nemesis/apps/dl3.setup && cp before.db data/nemesis/packages.db")
            held("등록되지 않은 Android")
            device(f"cd {remote} && rm android-build")
            opened()
            assert "1.1.2 설치 완료" in report()
            device(f"cmp {remote}/before.db {remote}/usb/DL3-packages-before-3.db")
            opened()
            assert "이미" in report() and device(f"cat {remote}/calls").count("queue add") == 3
        finally:
            device(f"rm -r {remote}")
        print("KitKat shell: rejected states, 1.0.1/1.1.0 update, fresh fixture, reinsert, backup and real Activity launch passed")
        sys.exit(0)

    def run(success, submissions, message, launches=None):
        calls = root / "calls"
        calls.write_text("")
        activity_calls = root / "activity-calls"
        activity_calls.write_text("")
        result = subprocess.run(["sh", "start-setup.sh"], cwd=usb, env=env)
        report = (usb / "DL3-setup-result.txt").read_text()
        assert (result.returncode == 0) == success and message in report, report
        log = calls.read_text().splitlines()
        assert sum(line.startswith("queue add ") for line in log) == submissions, log
        assert all(line.split()[0] in {"version", "queue", "pkg-info"} for line in log), log
        expected_launches = int(success) if launches is None else launches
        assert activity_calls.read_text().splitlines() == ["start -W -n kr.dl3.setup/.Setup"] * expected_launches
        if success:
            assert "설치 화면을 열었습니다" in report, report

    for label, code in (("1.0.1", 2), ("1.0.2", 3), ("1.0.3", 4), ("1.0.4", 5)):
        version.write_text(label + "\n")
        android.write_text(f"{label} {code}\n")
        run(False, 0, "이전 DL3 통합 설치")
        assert db.read_bytes() == full
    for registry, build in (("1.0.1", "1.0.1 9"), ("1.0.5", "1.0.5 6"),
                            ("2.1", "2.1 11"), ("1.0.4", "1.0.1 6"), ("1.0.3", "1.0.3 9")):
        version.write_text(registry + "\n")
        android.write_text(build + "\n")
        run(False, 0, "기존 설치기를 보존")
    # The released 1.0.1 (codes 6 and 7), 1.0.2 (code 8) and 1.0.3 (code 10) are updated in place through the NEMESIS queue, with a backup.
    for label, code in (("1.0.1", "6"), ("1.0.1", "7"), ("1.0.2", "8"), ("1.0.3", "10"), ("1.0.99.1", "11"), ("1.0.99.2", "12"), ("1.0.99.3", "13"), ("1.0.99.4", "14"), ("1.0.99.5", "15"), ("1.0.99.6", "16"), ("1.0.99.7", "17"), ("1.0.99.8", "18"), ("1.0.99.9", "19"), ("1.0.99.9.1", "20"), ("1.1.0", "21"), ("1.1.1", "22")):
        version.write_text(label + "\n")
        android.write_text(f"{label} {code}\n")
        if label == "1.1.0":
            (root / "delay-job").touch()
        run(True, 1, f"{label} → 1.1.2 업데이트")
        if label == "1.1.0":
            (root / "delay-job").unlink()
        assert (usb / "DL3-packages-before-1.db").read_bytes() == full and db.read_bytes() == full
        assert android.read_text() == "1.1.2 23\n"
        run(True, 0, "이미 DL3 통합 설치")
        for backup in usb.glob("DL3-packages-before-*.db"):
            backup.unlink()
    bad = root / "bad-dump"
    for output in ("", "Error", "Packages:\n  Package [other] (42):\n    versionCode=6 targetSdk=19\n    versionName=1.0.1",
                   "Packages:\n  Package [kr.dl3.setup] (42):\n    versionCode=6 targetSdk=19\n    versionName=1.0.1\n    versionCode=6 targetSdk=19"):
        bad.write_text(output + "\n")
        run(False, 0, "Android 통합 설치 앱의 버전")
    bad.unlink()
    (root / "fail-pm").touch()
    run(False, 0, "Android 통합 설치 앱의 버전")
    (root / "fail-pm").unlink()
    for queue in ("2 running install other rc=0 unclean=0\n", "invalid response\n"):
        (root / "queue").write_text(queue)
        run(False, 0, "대기열")
    (root / "queue").write_text("")
    for broken in ("".join(rows[:3]).encode(), full + rows[0].encode(), full[:-1], full + b"bad\n"):
        db.write_bytes(broken)
        run(False, 0, "등록 목록")
        assert db.read_bytes() == broken
    db.write_bytes(full)
    android.unlink()
    run(False, 0, "기존 설치기를 보존")
    shutil.rmtree(apps / "dl3.setup")
    initial = full.replace(rows[2].encode(), b"")
    db.write_bytes(initial)
    android.write_text("1.0.4 5\n")
    run(False, 0, "등록되지 않은 Android")
    android.unlink()
    assert not list(usb.glob("DL3-packages-before-*.db"))
    (root / "fail-job").touch()
    run(False, 1, "작업 7 중단")
    (root / "fail-job").unlink()
    (root / "queue").write_text("")
    run(True, 1, "1.1.2 설치 완료")
    assert set(db.read_text().splitlines()) == set(full.decode().splitlines())
    assert (usb / "DL3-packages-before-1.db").read_bytes() == initial
    assert (usb / "DL3-packages-before-2.db").read_bytes() == initial
    run(True, 0, "이미 DL3 통합 설치")
    assert not (usb / "DL3-packages-before-3.db").exists()
    # Activity Manager may exit 0 while reporting a launch error or timeout.
    installed_db = db.read_bytes()
    for failure in ("error", "timeout", "rc"):
        (root / "fail-am").write_text(failure)
        run(False, 0, "앱은 준비됐지만 화면을 열지 못했습니다", launches=1)
        assert android.read_text() == "1.1.2 23\n" and db.read_bytes() == installed_db
    (root / "fail-am").unlink()
    run(True, 0, "이미 DL3 통합 설치")
    # NEMESIS 1.17.2 (2026-11-28): same CLI and registry format, accepted like 1.17.1.
    (root / "nemesis-version").write_text("1.17.2\n")
    run(True, 0, "이미 DL3 통합 설치")
    (root / "nemesis-version").write_text("1.17.0\n")
    run(False, 0, "NEMESIS 1.17.1 이상")
    (root / "nemesis-version").unlink()
    # HMG-API 1.1.0 (2026-11-29): rc.10 (the same code) and 1.1.0 or later pass; older ones are refused.
    hmg = root / "data/hmgapi/installed.txt"
    for v in ("1.1.0-rc.9", "1.1.0-rc.8", "1.1.0-beta.2", "1.0.2"):
        hmg.write_text(f"version {v}\n")
        run(False, 0, "HMG-API 버전은 1.1.0 이상")
    for v in ("1.1.0-rc.10", "1.1.0", "1.1.1", "1.2.0"):
        hmg.write_text(f"version {v}\n")
        run(True, 0, "이미 DL3 통합 설치")
    hmg.write_text("version 1.1.0\n")

    # An independent installation may appear after the first inventory read.
    shutil.rmtree(apps / "dl3.setup")
    db.write_bytes(initial)
    android.unlink()
    (root / "appear-after-read").touch()
    run(False, 0, "조회 중 Android 통합 설치 앱 상태가 바뀌었습니다")
    assert db.read_bytes() == initial
print("USB checks passed: APK identity, registry, queue, install/update/reinsert launch, launch failures and backups")
