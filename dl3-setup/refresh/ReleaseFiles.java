import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;

/** File migration between the two official 1.0.1 installer builds. Runs on Java 7 / KitKat. */
public final class ReleaseFiles {
    private static final String[] IDS = {"dl3.carplay.hotspot", "hmgapi.k5-dl3-usb-carplay", "kr.drive.home"};
    private static final String[] OLD = {
        "c2bfb65ca5d98a4ffb91b4485db131d152062955fbaf316778d6f030e56cd8bf",
        "99920acbaa6a6417e98ad8d0616aa47401fd5a87f3f49c5cbf8669c3a9cccdc2",
        "f761ad4096d966304495195f2581e5a57bc636f225a1f586e1b54f1a9a5a132d",
        "c84318c6d33d033eecbc1ee18ae6fefc009c25345f09a1388599a04dfeaa5440",
        "82fe83701108eac31e6d11610cc1dd987166b500a9e52a7e57f52725ab196a7b",
        "e3a8d60b769d2f02aac53c0117b4f91340bff982c1d2f8bf9e37fad912786357",
        "a01eb8adff59ab5d7a466dc0c4828581649f6cbdde0781f5ccc012fc464c2536",
        "b6e1fe5f443e9b4ccd469fb1230309c814cd2770ea8002e36d7b338eea3a40e8"
    };

    private static String fileName(int i) {
        if (i == 0) return "dl3.setup/NEMESIS.data";
        if (i == 1) return "dl3.setup/app/DL3Setup.apk";
        if (i < 5) return "dl3.setup/payload/" + IDS[i-2] + ".zip";
        return IDS[i-5] + "/NEMESIS.data";
    }

    private static void require(boolean ok, String reason) throws IOException {
        if (!ok) throw new IOException(reason);
    }

    private static File checked(File file) throws IOException {
        require(file.getCanonicalFile().equals(file.getAbsoluteFile()), "링크 경로를 사용할 수 없습니다: " + file);
        return file;
    }

    private static String hash(InputStream in, OutputStream out) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buf = new byte[32768];
        int n;
        try {
            while ((n = in.read(buf)) != -1) {
                digest.update(buf, 0, n);
                if (out != null) out.write(buf, 0, n);
            }
        } finally { in.close(); }
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest()) hex.append(Integer.toHexString((b & 255) + 256).substring(1));
        return hex.toString();
    }

    private static String hash(File file) throws Exception {
        require(checked(file).isFile(), "파일을 찾을 수 없습니다: " + file);
        return hash(new FileInputStream(file), null);
    }

    private static void copy(InputStream in, File target, String expected) throws Exception {
        FileOutputStream out = new FileOutputStream(checked(target));
        try {
            require(hash(in, out).equals(expected), "파일 체크섬이 일치하지 않습니다: " + target.getName());
            out.getFD().sync();
        } finally { out.close(); }
    }

    private static void extract(ZipFile zip, String name, File dest, String expected) throws Exception {
        ZipEntry entry = zip.getEntry(name);
        require(entry != null && !entry.isDirectory(), "USB 파일이 없습니다: " + name);
        copy(zip.getInputStream(entry), dest, expected);
    }

    private static String[] readPins(File file) throws IOException {
        String[] pins = new String[OLD.length];
        BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "US-ASCII"));
        try {
            for (int i = 0; i < pins.length; i++) {
                String line = reader.readLine();
                require(line != null && line.matches("[0-9a-f]{64}"), "잘못된 USB 체크섬 목록");
                pins[i] = line;
            }
            require(reader.readLine() == null, "USB 체크섬 목록 길이 오류");
        } finally { reader.close(); }
        return pins;
    }

    private static void replace(File source, File target, String oldHash, String newHash) throws Exception {
        String found = hash(target);
        if (found.equals(newHash)) return;
        require(found.equals(oldHash), "갱신 중 파일이 바뀌었습니다: " + target);
        File temp = File.createTempFile(".dl3-setup-", ".tmp", target.getParentFile());
        try {
            // Preserve the installed file's ownership and mode before writing the replacement.
            Process copyAttrs = new ProcessBuilder("cp", "-p", target.getPath(), temp.getPath()).start();
            require(copyAttrs.waitFor() == 0, "파일 권한을 보존할 수 없습니다: " + target);
            copy(new FileInputStream(source), temp, newHash);
            require(hash(temp).equals(newHash) && hash(target).equals(oldHash), "갱신 전 파일 확인 실패: " + target);
            require(temp.renameTo(target), "파일 교체에 실패했습니다: " + target);
        } finally { if (temp.exists()) temp.delete(); }
    }

    public static void main(String[] args) {
        try { run(args); }
        catch (Exception e) { System.err.println(e.getMessage()); System.exit(1); }
    }

    private static void run(String[] args) throws Exception {
        require(args.length == 7 && ("prepare".equals(args[0]) || "apply".equals(args[0])), "잘못된 갱신 요청");
        boolean prepare = "prepare".equals(args[0]);
        File apps = checked(new File(args[1]));
        File work = checked(new File(args[2]));
        String[] pins = readPins(new File(args[4]));
        boolean oldLive = "6".equals(args[6]);
        require(oldLive || "7".equals(args[6]), "지원하지 않는 Android 버전 코드");
        require(hash(new File(args[5])).equals(oldLive ? OLD[1] : pins[1]), "실행 중인 통합 설치 APK가 배포본과 일치하지 않습니다.");
        require(prepare || !oldLive, "Android 앱의 갱신 확인이 필요합니다.");

        File[] files = new File[pins.length];
        boolean[] pending = new boolean[pins.length];
        String[] before = new String[pins.length];
        for (int i = 0; i < pins.length; i++) {
            files[i] = new File(work, i == 1 ? "Setup.apk" : "file-" + i);
            File target = checked(new File(apps, fileName(i)));
            if (i >= 5 && (!target.getParentFile().exists() || new File(work, "keep-" + IDS[i-5]).isFile())) continue;
            String found = hash(target);
            before[i] = found;
            pending[i] = !found.equals(pins[i]);
            // The signed standalone Home release preceded the suite's wrapper description.
            boolean standaloneHome = i == 7 && found.equals("f4bf0dc4762259c757f31015445588151fe7b2d21a3896570b27099560157b83");
            require(!pending[i] || found.equals(OLD[i]) || standaloneHome, "기존 파일이 확인된 1.0.1 배포본과 다릅니다: " + fileName(i));
        }
        if (prepare) {
            boolean changed = false;
            for (boolean entry : pending) changed |= entry;
            if (!changed && !oldLive) {
                require(new File(work, "current").createNewFile(), "상태를 기록할 수 없습니다.");
                return;
            }
            ZipFile setup = new ZipFile(args[3]);
            try {
                for (int i = 0; i < 5; i++) extract(setup, fileName(i).substring("dl3.setup/".length()), files[i], pins[i]);
            } finally { setup.close(); }
            for (int i = 5; i < pins.length; i++) {
                ZipFile component = new ZipFile(files[i-3]);
                try { extract(component, "NEMESIS.data", files[i], pins[i]); }
                finally { component.close(); }
            }
        } else {
            // Inspect all candidate files before the first write, then verify each replacement again.
            for (int i = 0; i < pins.length; i++) if (pending[i]) require(hash(files[i]).equals(pins[i]), "갱신 사본 확인 실패");
            for (int i = 0; i < pins.length; i++) if (pending[i]) replace(files[i], new File(apps, fileName(i)), before[i], pins[i]);
        }
    }
}
