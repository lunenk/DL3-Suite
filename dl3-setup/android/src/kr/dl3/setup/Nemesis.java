package kr.dl3.setup;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Map;

/**
 * The NEMESIS CLI. As an app uid, /system/xbin/nemesis hands every command except `version` to the
 * watchdog's socket, which runs it as root (NEMESIS 03-Debugging-Execution-Interface, "Privileged channel").
 * The NEMESIS Manager calls it the same way (manager/src/.../Cli.java).
 */
final class Nemesis {
    static final String BIN = "/system/xbin/nemesis";
    static final String PAYLOAD = "/data/nemesis/apps/" + Plan.SELF + "/payload/";

    static final class Result {
        final int rc;
        final String out;

        Result(int rc, String out) {
            this.rc = rc;
            this.out = out;
        }
    }

    static Result run(String... args) {
        String[] cmd = new String[args.length + 1];
        cmd[0] = BIN;
        System.arraycopy(args, 0, cmd, 1, args.length);
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            InputStream in = p.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return new Result(p.waitFor(), out.toString("UTF-8"));
        } catch (Exception e) {
            return new Result(127, e.toString());
        }
    }

    // Both the USB and the app use the same read-only check. NEMESIS 1.17.1's
    // pkg-list instead seeds the core packages and rewrites their registrations.
    private static final String SNAPSHOT = "/system/bin/sh /data/nemesis/apps/" + Plan.SELF + "/scripts/registry.sh /data/nemesis";

    static Map<String, String> installedPackages(Plan.Facts f) {
        Result snapshot = root(SNAPSHOT);
        Map<String, String> packages = Plan.parseRegistry(snapshot.rc, snapshot.out);
        if (packages == null) return null;
        for (String id : new String[]{Plan.HMGAPI, Plan.HOTSPOT, Plan.CARPLAY, Plan.HOME, Plan.STOCK}) {
            if (!packages.containsKey(id)) continue;
            // With an installed ID, pkg-info uses NEMESIS's own descriptor parser without registering it.
            Result info = run("pkg-info", id);
            String version = Plan.installedVersion(f, id, info.rc, info.out);
            if (version == null) return null;
            packages.put(id, version);
        }
        Result end = root(SNAPSHOT);
        return end.rc == 0 && snapshot.out.equals(end.out) ? packages : null;
    }

    /** One shell command as root (`nemesis root -c`). */
    static Result root(String command) {
        return run("root", "-c", command);
    }
}
