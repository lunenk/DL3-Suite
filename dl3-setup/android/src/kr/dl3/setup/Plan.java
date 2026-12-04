package kr.dl3.setup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the head unit has, what this setup carries, and the one step to do next.
 * Plain Java (no Android classes) so checks/PlanCheck.java runs it on a JVM.
 * build_setup.py checks the versions and conflict lists below against the bundled packages.
 * Claude (Anthropic), 2026-11-28.
 */
final class Plan {
    static final String SELF = "dl3.setup";
    static final String HMGAPI = "hmgapi", HMGAPI_VER = "1.0.99.10", HMGAPI_NAME = "1.1.0";   // 1.0.99.10 is 1.1.0-rc.10, the same code as 1.1.0
    static final String NEMESIS_MIN = "1.17.1";
    static final String HOTSPOT = "dl3.carplay.hotspot", HOTSPOT_VER = "1.1.1", HOTSPOT_NAME = "DL3 Wireless LAN AP";
    // beta6 (owner's request, 2026-12-01): LAN AP 1.0.99.1 = 1.1.0-beta.1, fast start for a proven dongle; 1.0.1 updates in place
    static final String HOTSPOT_STABLE = "1.0.1";
    // beta7 (owner's instruction, 2026-12-01: never on NEMESIS 1.16): every bundled package and dl3.setup itself
    // has depends usb-handler@>=1.17.1. LAN AP 1.0.99.3 = 1.1.0-beta.3 (beta.2's priority fix + that condition);
    // beta.1 and beta.2 update in place
    static final String HOTSPOT_BETA1 = "1.0.99.1", HOTSPOT_BETA2 = "1.0.99.2", HOTSPOT_BETA3 = "1.0.99.3";
    // beta2 (user decision, 2026-11-29): one CarPlay + AA package for both APs, 1.0.99.2 = 1.1.0-beta.2
    // beta3 (user request, 2026-11-30): 1.0.99.3 = 1.1.0-beta.3, Android Auto's ramps in the Korean stock numbers; beta2's updates in place
    // beta4 (user request, 2026-11-30): 1.0.99.4 = 1.1.0-beta.4, the test setting pascd_display_speed (default off); beta2's and beta3's update in place
    // beta5 (owner's decision after the car test, 2026-11-30): 1.0.99.5 = 1.1.0-beta.5, beta4's setting removed, TBT side phrase synonyms; beta2-4 update in place
    // beta7 (Claude, 2026-12-01): 1.0.99.6 = 1.1.0-beta.6, beta5's code with depends usb-handler@>=1.17.1; beta2-5 update in place
    // beta9 (Claude, 2026-12-01): 1.0.99.7 = 1.1.0-beta.7, CarPlay again after a start (dl3_resume_carplay); beta2-6 update in place
    static final String CARPLAY = "hmgapi.k5-dl3-usb-carplay", CARPLAY_VER = "1.1.0", CARPLAY_BETA2 = "1.0.99.2", CARPLAY_BETA3 = "1.0.99.3", CARPLAY_BETA4 = "1.0.99.4", CARPLAY_BETA5 = "1.0.99.5", CARPLAY_BETA6 = "1.0.99.6", CARPLAY_NAME = "DL3 Wireless CarPlay + AA", CARPLAY_MOD = "k5-dl3-usb-carplay";
    static final String CARPLAY_NAME_102 = "DL3 Wireless CarPlay";   // 1.0.1 and 1.0.2: the same signer, updated in place
    static final String HOME = "kr.drive.home", HOME_VER = "1.1.1", HOME_NAME = "드라이브 홈";   // 1.1.0-beta.8 (beta8: beta.7 + reads HMG-API's version on the unit; beta7: right split screen option via HMG-API, faster safety notice close, depends usb-handler@>=1.17.1)
    // beta2: the built-in Wi-Fi on its own, a mod with no code that has HMG-API turn the chip and the projection AP on
    // beta7 (Claude, 2026-12-01): 1.0.99.3 = 1.1.0-beta.3, beta2's mod with depends usb-handler@>=1.17.1; beta2 updates in place
    static final String STOCK = "hmgapi.dl3-stock-ap", STOCK_VER = "1.1.0", STOCK_BETA2 = "1.0.99.2", STOCK_NAME = "DL3 Stock AP";
    // beta1's Stock AP + AA (CarPlay's code on the built-in Wi-Fi in one package): taken off for the two above
    static final String OLD_STOCK = "hmgapi.dl3-stock-ap-aa", OLD_STOCK_NAME = "DL3 Stock AP + AA", OLD_STOCK_MOD = "dl3-stock-ap-aa";

    static final String OLD_HOTSPOT = "DL3 USB Wi-Fi Hotspot";
    static final String OLD_CARPLAY = "DL3 NEMESIS Wireless CarPlay + TBT";
    static final String RC8_CARPLAY = "K5 DL3 HEV USB Wi-Fi CarPlay (rc8)";

    // the "!id" items of each bundled package's depends=
    static final String[] HOTSPOT_CONFLICTS = {"usbwifi.hotspot", "jmk-wifi", "korea.projection", "k5dl3.usbap.sync", "stock.hotspot"};
    static final String[] CARPLAY_CONFLICTS = {"wireless.projection", "projection.tbt", "enhanced.projection",
            "hmgapi.wireless-carplay-aa", "hmgapi.k5-dl3-wireless-carplay", "hmgapi.k5-dl3-tbt", "hmgapi.dl3-stock-ap-aa"};
    static final String[] STOCK_CONFLICTS = {"dl3.carplay.hotspot", "usbwifi.hotspot", "jmk-wifi", "korea.projection", "k5dl3.usbap.sync", "stock.hotspot"};
    // beta2 (Claude, 2026-11-29): earlier USB dongle packages; a car with one of them is an existing dongle user
    static final String[] OLD_DONGLE = {"usbwifi.hotspot", "k5dl3.usbap.sync", "hmgapi.k5-dl3-wireless-carplay", "hmgapi.k5-dl3-tbt"};

    // the built-in Wi-Fi, as HMG-API's SystemCheck sees it: on SDIO, or the Broadcom driver there with the chip not powered yet
    static final String WIFI_SEEN = "seen", WIFI_UNPOWERED = "unpowered";
    // the setup's saved choice: the owner picked the USB dongle, or the check after the restart found no chip
    static final String PATH_DONGLE = "dongle", PATH_NOCHIP = "nochip";
    // beta2 (user request, 2026-11-29): a new install asks first which Wi-Fi the car has; PATH_STOCK is the built-in one
    static final String PATH_STOCK = "stock";
    /** HMG-API powers the chip once Android's Wi-Fi service is up after boot: give it this long. */
    static final long WIFI_WAIT_SECONDS = 180;

    enum Kind { DONE, TODO, MANUAL, BLOCKED, BUSY }

    // what a button does
    static final String A_INSTALL = "install", A_UNINSTALL = "uninstall", A_NETWORK = "network", A_UNNETWORK = "unnetwork",
            A_REBOOT = "reboot", A_MANAGER = "manager", A_RETRY = "retry",
            A_START = "start", A_REMOVE = "remove", A_REFRESH = "refresh", A_NONE = "",
            A_DONGLE = "dongle", A_NOCHIP = "nochip", A_STOCK = "stock";   // change the saved Wi-Fi choice only

    static final class Step {
        final String title, guide, action, button, pkg;   // pkg: the package an install or uninstall press is for
        final Kind kind;

        Step(String title, Kind kind, String guide, String action, String button) {
            this(title, kind, guide, action, button, null);
        }

        Step(String title, Kind kind, String guide, String action, String button, String pkg) {
            this.title = title;
            this.kind = kind;
            this.guide = guide;
            this.action = action;
            this.button = button;
            this.pkg = pkg;
        }
    }

    /** What the setup read on the head unit. */
    static final class Facts {
        String nemesis;                                     // `nemesis version`, null if it didn't answer
        Map<String, String> pkgs;                            // null if registration, directories or required versions could not be verified
        String hotspotName, carplayName, carplayDepends, homeName, stockName;
        boolean carplaySynced;                              // CarPlay's row is HMG-API's NEMESIS sync listing (syncedVersion)
        Boolean allowNetwork;                               // hmgapi.json lists the dongle CarPlay mod; null = couldn't read it
        Boolean allowStock;                                 // ... beta1's Stock AP + AA mod (left from before)
        String wifi;                                        // WIFI_SEEN, WIFI_UNPOWERED, or null: no built-in Wi-Fi driver
        String wifiModule;                                  // the chip on SDIO, "<vendor>:<device>" in hex, or null
        boolean wifiOn;                                     // the hotspot feature file is there (HMG-API's, which powers the chip)
        long uptime;                                        // seconds since boot
        String wifiPath;                                    // PATH_DONGLE, PATH_NOCHIP or null (saved by the setup)
        String rebootFor;                                   // an action done in this boot that needs a restart, or null
        boolean queueUnknown;
        boolean queueBusy;                                  // a NEMESIS queue job is queued or running
        String queueBusyId;                                 // the first queued or running package of this setup, or null
        String queueFailed;                                 // "<seq> <id>" of a failed job for a bundled package
    }

    /** The screen: the ordered list of steps, the one the main button acts on, and an optional second button. */
    static final class Screen {
        final List<Step> steps = new ArrayList<Step>();
        Step current;
        String altLabel, altAction;
    }

    private static final String MANAGER = "NEMESIS 매니저 열기";
    private static final String WARNING = "이 패키지는 K5 DL3와 Apple CarPlay 조합에서만 동작을 확인했습니다.\n무선 랜카드는 ipTIME AX900mini 모델만 테스트했습니다.\n\n설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다.";
    private static final String STOCK_WARNING = "내장 Wi-Fi가 있는 K5 DL3에서 아직 실차 확인 전입니다.\n\n설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다.";
    private static final String STOCK_ANTENNA_TIP = "오른쪽 위 안테나 아이콘을 누르면 내장 Wi-Fi 상태를 볼 수 있습니다.\n무선랜카드 상태가 보이면 시계를 길게 눌러 ‘Wi-Fi 표시’를 ‘순정 AP’로 바꿔 주세요.";
    private static final String CONNECT_PHONE = "아이폰은 무선 CarPlay, 안드로이드 폰은 무선 Android Auto로 차량에 연결해 주세요.\n처음 연결할 때는 안전한 곳에 주차한 뒤 폰의 Wi-Fi와 Bluetooth를 켜 주세요.";
    static final String WIFI_CHECK = "내장 Wi-Fi 확인";
    static final String CHOOSE = "설치 방법 선택";
    private static final String ANTENNA_TIP = "오른쪽 위 안테나 아이콘을 누르면 Wi-Fi 상태와 해야 할 일을 볼 수 있습니다.";
    private static final String CLOCK_TIP = "왼쪽 위 시계를 길게 누르면 ‘런처 메뉴’가 열립니다.\n여기서 배경화면이나 시계 표시를 바꿀 수 있습니다.";
    private static final String DONGLE_OFF = "AX900mini가 꽂혀 있으면 뽑아 주세요.\n모든 패키지의 설치가 끝날 때까지 무선랜 동글을 분리해 두세요.";
    private static final String INSTALLED = "모든 패키지의 설치가 끝났습니다.\n";
    // HMG-API's hooks (user request, 2026-11-29): the setup can't read them, the HMG-API app shows them at its top
    private static final String HOOK_FIRST = "HMG-API 앱을 열어 위쪽에 ‘Hooks on’이 보이는지 확인해 주세요.\n"
            + "‘hooks not running’이나 ‘Hooks off’가 보이면 HMG-API 문제부터 해결해 주세요.";
    private static final String HOOK_AFTER = "다시 시작한 뒤 HMG-API 앱을 열어 위쪽에 ‘Hooks on’이 보이는지 확인해 주세요.\n"
            + "다른 표시가 보이면 무선 연결이 동작하지 않습니다.";
    private static final String HOOK_DONE = "HMG-API 앱을 열어 위쪽에 ‘Hooks on’이 보이는지 확인해 주세요.\n"
            + "다른 표시가 보이면 무선 연결이 동작하지 않습니다.";
    private static final String REBOOT_FIRST = "무선랜 동글(AX900mini)을 꽂지 않은 상태에서 ‘다시 시작’을 눌러 주세요.\n다시 시작해야 무선 CarPlay가 연결됩니다.";
    private static final String PICK_HOME = "다시 시작한 뒤 홈 화면 선택 창이 뜨면 ‘드라이브 홈’을 고르고 ‘항상’을 눌러 주세요.";
    private static final String DONGLE_IN = "드라이브 홈 오른쪽 위 안테나 아이콘을 눌러 주세요.\n‘꽂아 주세요’라는 안내가 보이면 AX900mini를 꽂아 주세요.";
    private static final String CONNECT_CARPLAY = "아이폰을 차량의 무선 CarPlay에 연결해 주세요.\n연결되면 그 상태를 2분 이상 유지해 주세요.\n연결이 끊기면 다시 연결된 때부터 2분을 세어 주세요.";
    static final String UNPLUGGED = "설치 USB와 무선랜 동글(AX900mini)이 빠져 있는지 확인해 주세요.";
    static final String FIREWALL = "CarPlay 연결 허용";

    /** Each argument is one action. Its other lines belong under the same number. */
    static String numbered(int first, String... items) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < items.length; i++) {
            String prefix = (first + i) + ". ";
            if (text.length() > 0) text.append('\n');
            text.append(prefix).append(items[i].replace("\n", "\n" + prefix.replaceAll("[^ ]", " ")));
        }
        return text.toString();
    }

    /** Install: one row and one press per package, then the firewall setting. */
    static Screen screen(Facts f) {
        Screen unknown = pending(f, false);
        if (unknown != null) return unknown;
        if (choosing(f)) return choice(f);
        if (stock(f)) return stockScreen(f);
        Screen s = new Screen();
        // HMG-API 1.1.0 (or 1.1.0-rc.10) and NEMESIS 1.17.1 are prerequisites the owner installs: not steps here (see first())
        String hs = f.pkgs.get(HOTSPOT), cp = f.pkgs.get(CARPLAY), t, c;

        // the built-in Wi-Fi package is there but this car goes the dongle way: take it off first (it refuses the LAN AP)
        Step off = stockOff(f);
        if (off != null) s.steps.add(off);

        t = HOTSPOT_NAME + " " + shown(HOTSPOT_VER);
        c = installed(f, HOTSPOT_CONFLICTS);
        Step ap;
        if (HOTSPOT_VER.equals(hs) && HOTSPOT_NAME.equals(f.hotspotName)) ap = done(t);
        else if (hs != null && !legacyHotspot(f)) ap = unsupported(t, hs, WARNING);
        else if (c != null) ap = blocked(t, WARNING, removeGuide(c));
        else ap = put(t, hs, HOTSPOT_VER, "이 기능은 아이폰이 연결할 차량용 Wi-Fi를 만듭니다."
                + (HOTSPOT_STABLE.equals(hs) ? "\n이전에 2분 이상 연결에 성공한 무선랜카드는 다음 부팅부터 더 빨리 연결하는 버전으로 업데이트합니다."
                : HOTSPOT_BETA1.equals(hs) ? "\nbeta.1에서 CarPlay보다 앞서던 hostapd·dnsmasq 우선순위를 보통으로 되돌린 버전으로 업데이트합니다."
                : HOTSPOT_BETA2.equals(hs) ? "\nNEMESIS 1.17.1 이상에서만 설치되도록 패키지 조건을 적용한 버전으로 업데이트합니다."
                : (HOTSPOT_BETA3.equals(hs) || "1.0.99.3.1".equals(hs)) ? "\n무선랜카드 서비스의 반복 조회를 줄이고 DHCP 복구 중 AP를 유지하는 버전으로 업데이트합니다." : ""),
                HOTSPOT_NAME, HOTSPOT, WARNING);
        s.steps.add(packageRow(HOTSPOT, ap));

        Step carplay = packageRow(CARPLAY, carplayRow(f, WARNING));
        s.steps.add(carplay);

        s.steps.add(packageRow(HOME, home(f, WARNING)));

        t = FIREWALL;
        if (allowed(f)) s.steps.add(done(t));
        else s.steps.add(new Step(t, Kind.TODO, numbered(1, "‘연결 허용’을 눌러 주세요.\n이제 무선 CarPlay가 차량용 Wi-Fi를 쓸 수 있습니다."), A_NETWORK, "연결 허용"));

        if (!ready(f)) s.current = missing(f);
        else {
            s.current = pick(f, s.steps, false, false);
            if (f.queueFailed == null) {
                // The old CarPlay depends on the old AP and has a different HMG author.
                if (cp != null && carplay.kind == Kind.BLOCKED && off == null) s.current = carplay;
                for (Step row : s.steps) {
                    if (row.kind == Kind.BLOCKED && A_NONE.equals(row.action)) {
                        s.current = row;
                        break;
                    }
                }
            }
            // the owner chose the dongle on a car that may have the built-in Wi-Fi: let them go back before anything is on
            if (PATH_DONGLE.equals(f.wifiPath) && f.wifi != null && hs == null && cp == null && s.current.kind == Kind.TODO) {
                s.altLabel = "내장 Wi-Fi로 설치";
                s.altAction = A_STOCK;
            }
        }
        return s;
    }

    /** True for the built-in Wi-Fi way: the owner chose it (or an earlier beta put Stock AP + AA on), and no dongle package is there. */
    static boolean stock(Facts f) {
        if (f.pkgs.containsKey(HOTSPOT) || installed(f, OLD_DONGLE) != null) return false;
        boolean on = f.pkgs.containsKey(STOCK) || f.pkgs.containsKey(OLD_STOCK);
        if (f.wifiPath == null) return on;
        return PATH_STOCK.equals(f.wifiPath) && (on || f.wifi != null);
    }

    /** A new install: nothing of ours or of the old dongle packages, and no choice saved yet. */
    static boolean choosing(Facts f) {
        return f.wifiPath == null && !f.pkgs.containsKey(STOCK) && !f.pkgs.containsKey(OLD_STOCK) && !f.pkgs.containsKey(HOTSPOT) && !f.pkgs.containsKey(CARPLAY)
                && installed(f, OLD_DONGLE) == null;
    }

    /** The built-in Wi-Fi module as Engineering Mode's "Module Version" names it (NONE without a chip on SDIO), then what that means. */
    static String moduleText(Facts f) {
        String module = f.wifiModule != null ? f.wifiModule + (f.wifiModule.startsWith("02d0:") ? " (Broadcom)" : "")
                : WIFI_SEEN.equals(f.wifi) ? "이전에 인식됨(HMG-API 기록)" : "NONE";
        String t = "Module Version: " + module + "\n";
        if (WIFI_SEEN.equals(f.wifi)) return t + "Wi-Fi 모듈을 찾았습니다.";
        if (WIFI_UNPOWERED.equals(f.wifi)) return t + "차량의 Wi-Fi 모듈이 NONE 입니다. 시도는 가능하지만 실패할 수 있습니다.";
        return t + "Wi-Fi 드라이버가 없습니다.\n이 차량 펌웨어에는 내장 Wi-Fi 드라이버가 없어 순정 Wi-Fi로는 설치할 수 없습니다.";
    }

    /** The first branch of a new install: the car's Wi-Fi module, or an ipTIME AX900mini. */
    private static Screen choice(Facts f) {
        Screen s = new Screen();
        s.steps.add(new Step(CHOOSE, Kind.TODO, "", A_NONE, null));
        if (!ready(f)) {
            s.current = missing(f);
            return s;
        }
        String pick = f.wifi == null
                ? "‘AX900mini 있음’을 눌러 주세요.\nipTIME AX900mini 무선랜카드로 무선 CarPlay를 설치합니다."
                : "가지고 있는 것을 골라 주세요.\n‘순정 Wi-Fi 모듈 있음’: 차량 내장 Wi-Fi로 무선 CarPlay와 Android Auto를 설치합니다.\n"
                        + "‘AX900mini 있음’: ipTIME AX900mini 무선랜카드로 무선 CarPlay를 설치합니다.";
        // the module first, so it shows without scrolling
        String text = "이 차량의 Wi-Fi 정보\n" + moduleText(f) + "\n\n"
                + numbered(1, "설치 USB를 빼 주세요.\n" + DONGLE_OFF, HOOK_FIRST, pick) + "\n\n설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다.";
        if (f.wifi == null) s.current = new Step(CHOOSE, Kind.TODO, text, A_DONGLE, "AX900mini 있음");
        else {
            s.current = new Step(CHOOSE, Kind.TODO, text, A_STOCK, "순정 Wi-Fi 모듈 있음");
            s.altLabel = "AX900mini 있음";
            s.altAction = A_DONGLE;
        }
        return s;
    }

    /** The mod whose CarPlay port the firewall step opens: CarPlay + AA on both ways. */
    static String networkMod(Facts f) {
        return CARPLAY_MOD;
    }

    /** The firewall step is done when CarPlay + AA is allowed and beta1's Stock AP + AA isn't (left from before). */
    private static boolean allowed(Facts f) {
        return Boolean.TRUE.equals(f.allowNetwork) && !Boolean.TRUE.equals(f.allowStock);
    }

    /** The row that takes the built-in Wi-Fi package off (beta1's first), or null when none is there. */
    private static Step stockOff(Facts f) {
        String id = f.pkgs.containsKey(OLD_STOCK) ? OLD_STOCK : f.pkgs.containsKey(STOCK) ? STOCK : null;
        if (id == null) return null;
        return new Step((OLD_STOCK.equals(id) ? OLD_STOCK_NAME : STOCK_NAME) + " 제거", Kind.TODO, numbered(1,
                "‘내장 Wi-Fi 패키지 제거’를 눌러 주세요.\n무선랜카드(AX900mini)로 설치하려면 내장 Wi-Fi용 패키지를 먼저 지워야 합니다."),
                A_UNINSTALL, "내장 Wi-Fi 패키지 제거", id);
    }

    /** beta9 (Claude, 2026-12-01): what CarPlay + AA 1.1.0-beta.7 adds over beta6 */
    static final String RESUME = "시동 후 CarPlay가 늦게 연결되어 미디어 화면이 뜨면 CarPlay로 한 번 전환하는 기능이 추가됩니다.";

    /** DL3 Wireless CarPlay + AA, the same package on both ways. */
    private static Step carplayRow(Facts f, String warning) {
        String cp = f.pkgs.get(CARPLAY), t = CARPLAY_NAME + " " + shown(CARPLAY_VER), c = installed(f, CARPLAY_CONFLICTS);
        if (currentCarplay(f)) return done(t);
        if (cp != null && legacyCarplay(f)) return blocked(t, warning, "기존 CarPlay와 새 패키지의 서명자가 다릅니다.\nNEMESIS 매니저의 My Packages에서 ‘"
                + f.carplayName + "’만 선택하고 Uninstall을 누르세요.\n제거가 끝나면 매니저를 닫고 ‘DL3 통합 설치’로 돌아오세요.");
        if ("1.0.99.7".equals(cp) && betaCarplay(f)) return put(t, cp, CARPLAY_VER,
                "기존 CarPlay·Android Auto 동작을 유지하는 정식 버전으로 업데이트합니다.", CARPLAY_NAME, CARPLAY, warning);
        if (cp != null && betaCarplay(f) && CARPLAY_BETA6.equals(cp)) return put(t, cp, CARPLAY_VER,
                RESUME + " 다른 CarPlay·Android Auto 기능은 같습니다.", CARPLAY_NAME, CARPLAY, warning);
        if (cp != null && betaCarplay(f) && CARPLAY_BETA5.equals(cp)) return put(t, cp, CARPLAY_VER,
                "NEMESIS 1.17.1 이상에서만 설치되도록 패키지 조건이 바뀌고, " + RESUME + " 다른 CarPlay·Android Auto 기능은 같습니다.", CARPLAY_NAME, CARPLAY, warning);
        if (cp != null && betaCarplay(f)) return put(t, cp, CARPLAY_VER, (CARPLAY_BETA2.equals(cp)
                ? "Android Auto 계기판의 고속도로 진입·진출 그림을 순정 번호로 바꾸고, " : "")
                + "CarPlay 안내의 ‘고가도로’, ‘왼쪽·오른쪽’ 문구도 순정 고가차도·지하차도 그림으로 바꾸는 버전으로 업데이트합니다."
                + (CARPLAY_BETA4.equals(cp) ? " beta4의 계기판 속도 시험 설정은 빠집니다." : "") + " " + RESUME + " 다른 CarPlay 기능은 같습니다.", CARPLAY_NAME, CARPLAY, warning);
        if (cp != null && currentSignerCarplay(f)) return put(t, cp, CARPLAY_VER,
                "무선 Android Auto가 함께 들어간 버전으로 바뀝니다. CarPlay 기능은 같습니다.", CARPLAY_NAME, CARPLAY, warning);
        if (cp != null) return unsupported(t, cp, warning);
        if (c != null && !OLD_STOCK.equals(c)) return blocked(t, warning, removeGuide(c));
        return put(t, null, CARPLAY_VER, "아이폰은 무선 CarPlay, 안드로이드 폰은 무선 Android Auto로 연결합니다.\n"
                + "CarPlay 길안내 중에는 계기판에 다음 회전 안내가 나옵니다.\n처음 연결할 때는 안전한 곳에 주차한 뒤 폰의 Wi-Fi와 Bluetooth를 켜 주세요.",
                CARPLAY_NAME, CARPLAY, warning);
    }

    /** The built-in Wi-Fi: (beta1's package off,) Stock AP, CarPlay + AA, Drive Home, the firewall, a restart, then a look for the chip. */
    private static Screen stockScreen(Facts f) {
        Screen s = new Screen();
        String st = f.pkgs.get(STOCK), c = installed(f, STOCK_CONFLICTS), t = STOCK_NAME + " " + shown(STOCK_VER);

        if (f.pkgs.containsKey(OLD_STOCK)) s.steps.add(new Step(OLD_STOCK_NAME + " 제거", Kind.TODO, numbered(1,
                "‘이전 시험판 제거’를 눌러 주세요.\nbeta1의 DL3 Stock AP + AA를 지우고 DL3 Stock AP와 DL3 Wireless CarPlay + AA로 나눠 설치합니다.\n"
                + "다시 시작은 설치가 모두 끝난 뒤 한 번만 하면 됩니다."), A_UNINSTALL, "이전 시험판 제거", OLD_STOCK));
        Step ap;
        if (STOCK_VER.equals(st) && STOCK_NAME.equals(f.stockName)) ap = done(t);
        else if (legacyStock(f)) ap = put(t, st, STOCK_VER, "NEMESIS 1.17.1 이상에서만 설치되도록 패키지 조건만 바뀐 버전으로 업데이트합니다.\n내장 Wi-Fi 동작은 같습니다.",
                STOCK_NAME, STOCK, STOCK_WARNING);
        else if (st != null) ap = unsupported(t, st, STOCK_WARNING);
        else if (c != null) ap = blocked(t, STOCK_WARNING, removeGuide(c));
        else ap = put(t, null, STOCK_VER, "차량 내장 Wi-Fi를 켜서 폰이 연결할 AP를 만듭니다.\n무선랜카드(AX900mini)는 필요 없습니다.",
                STOCK_NAME, STOCK, STOCK_WARNING);
        s.steps.add(packageRow(STOCK, ap));
        s.steps.add(packageRow(CARPLAY, carplayRow(f, STOCK_WARNING)));
        s.steps.add(packageRow(HOME, home(f, STOCK_WARNING)));
        if (allowed(f)) s.steps.add(done(FIREWALL));
        else s.steps.add(new Step(FIREWALL, Kind.TODO, numbered(1, "‘연결 허용’을 눌러 주세요.\n이제 무선 CarPlay와 Android Auto가 차량 내장 Wi-Fi를 쓸 수 있습니다."), A_NETWORK, "연결 허용"));
        Step check;
        if (st == null) check = new Step(WIFI_CHECK, Kind.TODO, "설치와 다시 시작이 끝난 뒤 내장 Wi-Fi를 확인합니다.", A_REFRESH, "다시 확인");
        else if (WIFI_SEEN.equals(f.wifi)) check = done(WIFI_CHECK);
        else if (!f.wifiOn) check = new Step(WIFI_CHECK, Kind.TODO, numbered(1,
                "HMG-API가 아직 내장 Wi-Fi를 켜지 않았습니다.\nHMG-API 앱에서 Apply changes를 누른 뒤 내비게이션을 다시 시작해 주세요.",
                "‘DL3 통합 설치’를 다시 열고 ‘다시 확인’을 눌러 주세요."), A_REFRESH, "다시 확인");
        else if (f.uptime < WIFI_WAIT_SECONDS) check = new Step(WIFI_CHECK, Kind.TODO, numbered(1,
                "내장 Wi-Fi를 켜는 중입니다.\n내비게이션이 켜진 뒤 3분쯤 걸립니다.", "잠시 뒤 ‘다시 확인’을 눌러 주세요."), A_REFRESH, "다시 확인");
        else check = new Step(WIFI_CHECK, Kind.TODO, "내장 Wi-Fi를 켜지 못했습니다.\n"
                + "원인: 다시 시작하고 3분이 지나도 Wi-Fi 모듈이 NONE 입니다.\n이 차량에는 Wi-Fi 드라이버만 있고 Wi-Fi 칩은 없는 것 같습니다.\n\n"
                + numbered(1, "ipTIME AX900mini 무선랜카드를 구매해 주세요.",
                        "‘무선랜카드로 설치’를 눌러 주세요.\n내장 Wi-Fi용 패키지를 지우고 무선랜카드 설치로 넘어갑니다."), A_NOCHIP, "무선랜카드로 설치");
        s.steps.add(check);
        if (!ready(f)) {
            s.current = missing(f);
            return s;
        }
        // the chip is looked for only after the restart that turns it on
        s.current = pick(f, f.rebootFor != null ? s.steps.subList(0, s.steps.size() - 1) : s.steps, false, true);
        if (f.queueFailed == null) for (Step row : s.steps) {
            if (row.kind == Kind.BLOCKED && A_NONE.equals(row.action)) {
                s.current = row;
                break;
            }
        }
        // before Stock AP + AA is on, and while the chip is awaited, the owner can still take the dongle way
        boolean before = s.current.kind == Kind.TODO && f.pkgs.get(STOCK) == null && f.pkgs.get(OLD_STOCK) == null;
        // HMG-API refused Stock AP + AA (no Wi-Fi on this car): the job output shows why, the dongle is the way on
        if (f.queueFailed != null && f.queueFailed.endsWith(" " + STOCK)) before = true;
        if (before || A_REFRESH.equals(s.current.action) && WIFI_CHECK.equals(s.current.title)) {
            s.altLabel = "무선랜카드로 설치";
            s.altAction = A_DONGLE;
        }
        return s;
    }

    private static Step home(Facts f, String warning) {
        String home = f.pkgs.get(HOME), t = HOME_NAME + " " + shown(HOME_VER);
        if (HOME_VER.equals(home) && HOME_NAME.equals(f.homeName)) return done(t);
        if (home != null && !legacyHome(f)) return unsupported(t, home, warning);
        return put(t, home, HOME_VER, "홈 화면에서 시계와 날씨, 현재 재생 중인 곡을 확인할 수 있습니다.\n"
                + (home == null ? "배경화면과 시계 설정은 주차한 뒤 변경해 주세요." : "업데이트하면 배경화면과 시계 설정이 초기화될 수 있습니다."), HOME_NAME, HOME, warning);
    }

    /** Our NEMESIS versions 1.0.99.N are 1.1.0-beta.N (NEMESIS compares numbers only). */
    static String shown(String v) {
        return v.startsWith("1.0.99.") ? "1.1.0-beta." + v.substring(7) : v;
    }

    /** A package to install, or to update when an older one is there: the row says which, and so does the button. */
    private static Step put(String title, String have, String want, String what, String name, String pkg, String warning) {
        String action = have == null ? " 설치" : " 업데이트";
        String version = have == null ? "" : "현재 버전 " + shown(have) + "에서 " + shown(want) + " 버전으로 업데이트합니다.\n";
        return new Step(have == null ? title : title + action, Kind.TODO, numbered(1, "‘" + name + action + "’ 버튼을 눌러 주세요.\n" + version + what) + "\n\n" + warning,
                A_INSTALL, name + action, pkg);
    }

    private static boolean currentCarplay(Facts f) {
        return CARPLAY_VER.equals(f.pkgs.get(CARPLAY)) && CARPLAY_NAME.equals(f.carplayName) && needsHmgapi(f);
    }

    /** Our package needs HMG-API 1.1.0 (rc.10); HMG-API's own listing of the mod only says hmgapi@>=1.0 (the setup checks HMG-API itself). */
    private static boolean needsHmgapi(Facts f) {
        return f.carplaySynced || hasDependency(f, HMGAPI + "@>=" + HMGAPI_VER);
    }

    private static boolean hasDependency(Facts f, String token) {
        return f.carplayDepends != null && Arrays.asList(f.carplayDepends.split(",")).contains(token);
    }

    private static boolean legacyCarplay(Facts f) {
        String version = f.pkgs.get(CARPLAY);
        // The 2026 rc8 release already used the same ID and version as the new stable package.
        if (RC8_CARPLAY.equals(f.carplayName)) {
            return "1.0.1".equals(version) && hasDependency(f, "k5dl3.usbap.sync") && hasDependency(f, "usbwifi.hotspot");
        }
        return OLD_CARPLAY.equals(f.carplayName) && Arrays.asList(
                "1.5.3", "1.9", "1.9.1", "1.98.1", "1.98.2", "1.98.3", "2.0.0").contains(version);
    }

    /** beta3-beta7: beta2's to beta5's CarPlay + AA (1.0.99.2-1.0.99.5), same id and signer, update in place (Claude, 2026-11-30, 12-01). */
    private static boolean betaCarplay(Facts f) {
        return Arrays.asList(CARPLAY_BETA2, CARPLAY_BETA3, CARPLAY_BETA4, CARPLAY_BETA5, CARPLAY_BETA6, "1.0.99.7").contains(f.pkgs.get(CARPLAY)) && CARPLAY_NAME.equals(f.carplayName)
                && needsHmgapi(f);
    }

    /** 1.0.1 and 1.0.2 have the same signer as CarPlay + AA: NEMESIS updates them in place (Claude, 1.0.3, beta2). */
    private static boolean currentSignerCarplay(Facts f) {
        return CARPLAY_NAME_102.equals(f.carplayName) && Arrays.asList("1.0.1", "1.0.2").contains(f.pkgs.get(CARPLAY))
                && hasDependency(f, HOTSPOT + "@>=1.0.1") && hasDependency(f, HMGAPI + "@>=1.0.99.10");
    }

    private static boolean legacyHotspot(Facts f) {
        if (HOTSPOT_NAME.equals(f.hotspotName))   // beta6, beta7 (Claude, 2026-12-01)
            return Arrays.asList(HOTSPOT_STABLE, HOTSPOT_BETA1, HOTSPOT_BETA2, HOTSPOT_BETA3, "1.0.99.3.1", "1.1.0").contains(f.pkgs.get(HOTSPOT));
        return OLD_HOTSPOT.equals(f.hotspotName)
                && Arrays.asList("1.5.12", "1.5.14", "1.5.15", "1.5.16").contains(f.pkgs.get(HOTSPOT));
    }

    private static boolean legacyHome(Facts f) {
        return HOME_NAME.equals(f.homeName) && Arrays.asList("0.8", "0.9", "0.9.1", "0.10", "0.11", "1.0.1", "1.0.2", "1.0.3", "1.0.4", "1.0.99.1", "1.0.99.2", "1.0.99.3", "1.0.99.4", "1.0.99.5", "1.0.99.6", "1.0.99.7", "1.0.99.8", "1.0.99.10", "1.0.99.12", "1.0.5", "1.0.6", "1.0.7", "1.0.8", "1.1.0").contains(f.pkgs.get(HOME));
    }

    /** beta7 (Claude, 2026-12-01): beta2's Stock AP, same id and signer, updates in place. */
    private static boolean legacyStock(Facts f) {
        return STOCK_NAME.equals(f.stockName) && Arrays.asList(STOCK_BETA2, "1.0.99.3").contains(f.pkgs.get(STOCK));
    }

    private static Step unsupported(String title, String installedVersion, String warning) {
        return new Step(title, Kind.BLOCKED, "설치된 버전 " + installedVersion
                + "은 이 설치본으로 변경할 수 없습니다. 설치된 패키지의 버전과 배포처를 확인해 주세요.\n\n" + warning, A_NONE, null);
    }

    static String updates(Facts f) {
        List<String> updates = new ArrayList<String>();
        if (legacyHotspot(f)) updates.add(HOTSPOT_NAME + " " + shown(f.pkgs.get(HOTSPOT)) + " → " + shown(HOTSPOT_VER));
        String home = f.pkgs.get(HOME);
        if (currentSignerCarplay(f)) updates.add(CARPLAY_NAME_102 + " " + f.pkgs.get(CARPLAY) + " → " + CARPLAY_NAME + " " + shown(CARPLAY_VER));
        if (betaCarplay(f)) updates.add(CARPLAY_NAME + " " + shown(f.pkgs.get(CARPLAY)) + " → " + shown(CARPLAY_VER));
        if (legacyStock(f)) updates.add(STOCK_NAME + " " + shown(f.pkgs.get(STOCK)) + " → " + shown(STOCK_VER));
        if (legacyHome(f)) updates.add("드라이브 홈 " + home + " → " + shown(HOME_VER));
        if (updates.isEmpty()) return null;
        StringBuilder text = new StringBuilder();
        for (String u : updates) text.append(text.length() == 0 ? "" : "\n").append(u);
        return text.toString();
    }

    /** Remove: the reverse, one press each. HMG-API and NEMESIS stay: removing HMG-API has left a unit stuck at boot. */
    static Screen removal(Facts f) {
        Screen unknown = pending(f, true);
        if (unknown != null) return unknown;
        Screen s = new Screen();
        if (!ready(f)) {
            s.current = missing(f);
            return s;
        }
        Screen installed = screen(f);
        if (installed.current.kind == Kind.BLOCKED && !A_RETRY.equals(installed.current.action)) return installed;

        String t;
        for (String id : new String[]{OLD_STOCK, STOCK}) {
            if (!f.pkgs.containsKey(id)) continue;
            s.steps.add(new Step((OLD_STOCK.equals(id) ? OLD_STOCK_NAME : STOCK_NAME) + " 제거", Kind.TODO,
                    numbered(1, "‘내장 Wi-Fi 패키지 제거’를 눌러 주세요.\n차량 내장 Wi-Fi로 만든 AP가 꺼집니다."),
                    A_UNINSTALL, "내장 Wi-Fi 패키지 제거", id));
        }
        if (stock(f) && !f.pkgs.containsKey(STOCK) && !f.pkgs.containsKey(OLD_STOCK)) s.steps.add(done(STOCK_NAME + " 제거"));
        t = CARPLAY_NAME + " 제거";
        if (!f.pkgs.containsKey(CARPLAY)) s.steps.add(done(t));
        else s.steps.add(new Step(t, Kind.TODO, numbered(1, "‘CarPlay 제거’를 눌러 주세요.\n무선 CarPlay와 Android Auto, 계기판 길안내가 꺼집니다."),
                A_UNINSTALL, "CarPlay 제거", CARPLAY));
        t = HOTSPOT_NAME + " 제거";
        if (!f.pkgs.containsKey(HOTSPOT)) s.steps.add(done(t));
        else s.steps.add(new Step(t, Kind.TODO, numbered(1, "‘핫스팟 제거’를 눌러 주세요.\nUSB 동글로 만든 차량용 Wi-Fi가 꺼집니다."),
                A_UNINSTALL, "핫스팟 제거", HOTSPOT));
        t = "드라이브 홈 제거";
        if (!f.pkgs.containsKey(HOME)) s.steps.add(done(t));
        else s.steps.add(new Step(t, Kind.TODO, numbered(1, "‘드라이브 홈 제거’를 눌러 주세요.\n저장한 배경화면과 시계 설정도 함께 지워집니다."),
                A_UNINSTALL, "드라이브 홈 제거", HOME));
        t = "CarPlay 연결 허용 해제";
        if (!Boolean.TRUE.equals(f.allowNetwork) && !Boolean.TRUE.equals(f.allowStock)) s.steps.add(done(t));
        else s.steps.add(new Step(t, Kind.TODO, numbered(1, "‘허용 해제’를 눌러 주세요.\n설치할 때 허용한 CarPlay의 Wi-Fi 연결을 해제합니다."), A_UNNETWORK, "허용 해제"));
        s.current = pick(f, s.steps, true, false);
        return s;
    }

    /** True when something of this setup is on the unit, so there is something to remove. */
    static boolean removable(Facts f) {
        return f.pkgs.containsKey(CARPLAY) || f.pkgs.containsKey(HOTSPOT) || f.pkgs.containsKey(HOME) || f.pkgs.containsKey(STOCK) || f.pkgs.containsKey(OLD_STOCK)
                || Boolean.TRUE.equals(f.allowNetwork) || Boolean.TRUE.equals(f.allowStock);
    }

    /** The prerequisites: HMG-API 1.1.0 or newer (1.1.0-rc.10 too) and NEMESIS 1.17.1, both installed by the owner. */
    static boolean ready(Facts f) {
        String hm = f.pkgs.get(HMGAPI);
        return hm != null && cmp(hm, HMGAPI_VER) >= 0 && f.nemesis != null && cmp(f.nemesis, NEMESIS_MIN) >= 0;
    }

    private static String versions(Facts f) {
        return "현재 버전  HMG-API " + hmgapiName(f.pkgs.get(HMGAPI)) + " / NEMESIS " + f.nemesis;
    }

    private static Screen pending(Facts f, boolean removing) {
        if (f.queueBusy && !f.queueUnknown) {
            Screen s = new Screen();
            // pkg names the package being worked on, so the screen marks its row in the list it keeps (Setup.show)
            s.current = new Step(removing ? "제거하는 중" : "설치하는 중", Kind.BUSY,
                    "NEMESIS 작업이 끝나면 설치 상태를 확인합니다.\n이 화면을 닫아도 설치·제거 작업은 계속됩니다.", A_NONE, null, f.queueBusyId);
            return s;
        }
        String reason;
        if (f.queueUnknown) {
            reason = "NEMESIS 설치 대기열을 확인할 수 없습니다.";
        } else if (f.pkgs == null || f.pkgs.isEmpty()) {
            reason = "NEMESIS 등록 목록과 패키지 폴더를 확인할 수 없습니다.";
        } else if (!numericVersion(f.pkgs.get(HMGAPI))) {
            reason = "NEMESIS 패키지 목록에서 HMG-API 버전을 확인할 수 없습니다.";
        } else if (!numericVersion(f.nemesis)) {
            reason = "NEMESIS 버전을 확인할 수 없습니다.";
        } else {
            return null;
        }
        Screen s = new Screen();
        s.current = new Step("설치 상태 확인", Kind.BLOCKED, reason + "\n‘다시 조회’를 누르면 현재 상태를 확인합니다.", A_REFRESH, "다시 조회");
        return s;
    }

    /** What stands in for every step while a prerequisite is missing: what to install, and where. */
    private static Step missing(Facts f) {
        String hm = f.pkgs.get(HMGAPI);
        List<String> steps = new ArrayList<String>();
        steps.add(versions(f));
        if (cmp(hm, HMGAPI_VER) < 0)
            steps.add("HMG-API " + HMGAPI_NAME + " 이상을 설치한 뒤 내비게이션을 다시 시작해 주세요.\n기존 HMG-API는 지우지 말고 덮어 설치해 주세요.");
        if (f.nemesis == null || cmp(f.nemesis, NEMESIS_MIN) < 0)
            steps.add("NEMESIS 매니저를 열어 주세요.\nSettings에서 Check for updates를 눌러 " + NEMESIS_MIN + " 이상으로 업데이트해 주세요.");
        steps.add("‘DL3 통합 설치’를 다시 열어 주세요.");
        return new Step("설치 준비", Kind.BLOCKED, WARNING + "\n\n" + numbered(1, steps.toArray(new String[steps.size()])), A_MANAGER, MANAGER);
    }

    /** What the app shows when it opens: the requirements, a start button, and 제거 when there is something to remove. */
    static Screen first(Facts f) {
        Screen s = screen(f);
        if (s.current.kind == Kind.BUSY || s.current.kind == Kind.BLOCKED || CHOOSE.equals(s.current.title)) return s;
        if (ready(f)) {
            String pending = updates(f);
            boolean installing = A_INSTALL.equals(s.current.action) || A_UNINSTALL.equals(s.current.action);
            String label = installing ? "설치 시작" : "설치 상태 확인";
            String preparation = !installing ? "모든 패키지가 이미 설치되어 있습니다."
                    : !stock(f) ? "설치 USB를 빼 주세요.\n" + DONGLE_OFF
                    : WIFI_SEEN.equals(f.wifi) ? "설치 USB를 빼 주세요.\n이 차량에서 내장 Wi-Fi를 찾았습니다. 내장 Wi-Fi로 설치합니다."
                    : "설치 USB를 빼 주세요.\n이 차량에는 내장 Wi-Fi가 있을 수 있습니다. 먼저 내장 Wi-Fi로 설치합니다.\n"
                            + "다시 시작한 뒤 내장 Wi-Fi가 인식되지 않으면 무선랜카드(AX900mini) 설치로 넘어갑니다."
                            + (A_DONGLE.equals(s.altAction) && !removable(f) ? "\n무선랜카드를 쓸 차량이면 ‘무선랜카드로 설치’를 눌러 주세요." : "");
            s.current = new Step("설치 준비", Kind.TODO, (stock(f) ? STOCK_WARNING : WARNING) + "\n\n" + numbered(1, preparation, HOOK_FIRST,
                    "‘" + label + "’ 버튼을 눌러 주세요.\n" + versions(f) + (pending == null ? "" : "\n업데이트할 항목\n" + pending)), A_START, label);
        }
        if (ready(f) && removable(f)) {
            s.altLabel = "제거";
            s.altAction = A_REMOVE;
        }
        return s;
    }

    private static Step pick(Facts f, List<Step> steps, boolean removing, boolean stock) {
        if (f.queueFailed != null) return new Step(removing ? "제거가 중단됐습니다" : "설치가 중단됐습니다", Kind.BLOCKED,
                numbered(1, "아래 오류 내용을 확인해 주세요.\n작업 번호 및 항목  " + f.queueFailed, "‘다시 확인’을 눌러 주세요."), A_RETRY, "다시 확인");
        for (int i = 0; i < steps.size(); i++) if (steps.get(i).kind != Kind.DONE) return steps.get(i);
        if (f.rebootFor != null) return new Step(removing ? "제거 마무리" : "설치 완료", Kind.TODO,
                removing ? numbered(1, "‘다시 시작’을 눌러 주세요.\n내비게이션이 다시 켜지면 제거가 끝납니다.")
                        : stock ? INSTALLED + numbered(1, "‘다시 시작’을 눌러 주세요.\n다시 시작하면 내장 Wi-Fi가 켜집니다.", PICK_HOME, HOOK_AFTER,
                                "3분쯤 지난 뒤 ‘DL3 통합 설치’를 다시 열어 주세요.\n내장 Wi-Fi가 인식됐는지 확인합니다.")
                        : INSTALLED + numbered(1, REBOOT_FIRST, PICK_HOME, HOOK_AFTER, DONGLE_IN, CONNECT_CARPLAY)
                                + "\n\n드라이브 홈 사용법\n" + numbered(1, ANTENNA_TIP, CLOCK_TIP),
                A_REBOOT, "다시 시작");
        if (removing) return new Step("제거 완료", Kind.DONE,
                numbered(1, "설치 도구도 지우려면 NEMESIS 매니저의 My Packages에서 ‘DL3 통합 설치’를 선택해 주세요.",
                        "Uninstall을 눌러 주세요."), A_NONE, null);
        if (stock) return new Step("설치 완료", Kind.DONE, INSTALLED + "내장 Wi-Fi가 인식됐습니다.\n" + numbered(1, "홈 화면 선택 창이 뜨면 ‘드라이브 홈’을 고르고 ‘항상’을 눌러 주세요.", HOOK_DONE, CONNECT_PHONE)
                + "\n\n드라이브 홈 사용법\n" + numbered(1, STOCK_ANTENNA_TIP, CLOCK_TIP), A_NONE, null);
        return new Step("설치 완료", Kind.DONE, INSTALLED + numbered(1, "홈 화면 선택 창이 뜨면 ‘드라이브 홈’을 고르고 ‘항상’을 눌러 주세요.", HOOK_DONE, "AX900mini를 아직 꽂지 않았다면 " + DONGLE_IN, CONNECT_CARPLAY) + "\n\n드라이브 홈 사용법\n" + numbered(1, ANTENNA_TIP, CLOCK_TIP), A_NONE, null);
    }

    private static Step packageRow(String id, Step row) {
        return new Step(row.title, row.kind, row.guide, row.action, row.button, id);
    }

    static String key(Step row) {
        return row.pkg == null ? row.title : row.pkg;
    }

    /** Inspect any row. Only Home is independent of the AP/CarPlay installation order. */
    static Screen view(Facts f, String mode, String selected) {
        boolean removing = A_REMOVE.equals(mode);
        Screen s = mode == null ? first(f) : removing ? removal(f) : screen(f);
        if (selected == null || pending(f, removing) != null || !ready(f) || f.queueFailed != null) return s;
        Step row = null;
        for (Step candidate : s.steps) if (selected.equals(key(candidate))) row = candidate;
        if (row == null || CHOOSE.equals(row.title)) return s;
        Step next = (removing ? removal(f) : screen(f)).current;
        boolean independentHome = !removing && HOME.equals(row.pkg);
        if (row.kind == Kind.DONE) {
            String version = row.pkg == null ? null : f.pkgs.get(row.pkg);
            boolean restart = independentHome && f.rebootFor != null;
            row = new Step(row.title, Kind.DONE,
                    (version == null ? "완료된 항목입니다." : "현재 버전 " + shown(version) + "\n설치되어 있습니다.")
                            + (restart ? "\n변경 사항을 적용하려면 다시 시작해 주세요." : "")
                            + (independentHome ? "\n다른 패키지도 설치하려면 ‘뒤로’를 눌러 계속해 주세요. 모두 마친 뒤 다시 시작해도 됩니다." : ""),
                    restart ? A_REBOOT : A_NONE, restart ? "다시 시작" : null, row.pkg);
        } else if (row.kind != Kind.BLOCKED && !key(row).equals(key(next)) && !independentHome) {
            row = new Step(row.title, row.kind, "먼저 ‘" + next.title + "’ 단계를 완료해 주세요.\n\n" + row.guide,
                    A_NONE, null, row.pkg);
        }
        if (mode == null && !independentHome && A_START.equals(s.current.action)
                && (A_INSTALL.equals(row.action) || A_UNINSTALL.equals(row.action)
                    || A_NETWORK.equals(row.action) || A_UNNETWORK.equals(row.action))) {
            row = new Step(row.title, row.kind, s.current.guide, A_START, s.current.button, row.pkg);
        }
        s.current = row;
        s.altLabel = s.altAction = null;
        return s;
    }

    /** The selected row, including completed packages; busy rows match their package ID. */
    static boolean isAt(Step row, Step current) {
        return row.title.equals(current.title) || (current.kind == Kind.BUSY && row.pkg != null && row.pkg.equals(current.pkg));
    }

    /** HMG-API's NEMESIS package versions 1.0.99.N are its 1.1.0-rc.N. */
    static String hmgapiName(String v) {
        return v.startsWith("1.0.99.") ? "1.1.0-rc." + v.substring(7) : v;
    }

    private static Step done(String title) {
        return new Step(title, Kind.DONE, "", A_NONE, null);
    }

    private static Step blocked(String title, String warning, String guide) {
        return new Step(title, Kind.BLOCKED, warning + "\n\n" + guide, A_MANAGER, MANAGER);
    }

    private static String removeGuide(String what) {
        String remove = "기존 항목을 지워야 설치를 계속할 수 있습니다.\nNEMESIS 매니저의 My Packages에서 ‘" + what + "’ 항목을 선택하고 Uninstall을 눌러 주세요.\nHMG-API는 지우지 마세요.";
        String resume = "내비게이션을 다시 시작한 뒤 ‘DL3 통합 설치’를 열어 주세요.";
        return numbered(1, remove, resume);
    }

    private static String installed(Facts f, String[] ids) {
        for (int i = 0; i < ids.length; i++) if (f.pkgs.containsKey(ids[i])) return ids[i];
        return null;
    }

    /** Dotted numbers, as NEMESIS compares them (1.2 == 1.2.0). A part that isn't a number sorts lowest. */
    static int cmp(String a, String b) {
        String[] x = a.trim().split("\\."), y = b.trim().split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            long p = i < x.length ? num(x[i]) : 0, q = i < y.length ? num(y[i]) : 0;
            if (p != q) return p < q ? -1 : 1;
        }
        return 0;
    }

    private static long num(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    static boolean numericVersion(String version) {
        if (version == null || !version.matches("[0-9]+(\\.[0-9]+)*")) return false;
        for (String part : version.split("\\.")) if (num(part) < 0) return false;
        return true;
    }

    /** registry.sh emits the matching database only after checking the directories; require its end marker. */
    static Map<String, String> parseRegistry(int rc, String text) {
        if (rc != 0 || text == null || !text.endsWith("@end\n")) return null;
        String rows = text.substring(0, text.length() - 5);
        if (!rows.endsWith("\n")) return null;
        Map<String, String> registered = new HashMap<String, String>();
        for (String line : rows.split("\n")) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] fields = line.split("\\|", -1);
            if (fields.length != 4 || !fields[0].matches("[A-Za-z0-9_.-]+")
                    || !("0".equals(fields[2]) || "1".equals(fields[2]))
                    || registered.put(fields[0], "") != null) return null;
        }
        return registered.containsKey(SELF) ? registered : null;
    }

    static String installedVersion(Facts f, String id, int rc, String text) {
        if (rc != 0 || text == null) return null;
        String version = null, packageId = null, installed = null, name = null, depends = null;
        for (String line : text.split("\n")) {
            if (line.startsWith("package-version=")) {
                if (version != null) return null;
                version = line.substring("package-version=".length());
            } else if (line.startsWith("name=")) {
                if (name != null) return null;
                name = line.substring(5);
            } else if (line.startsWith("depends=")) {
                if (depends != null) return null;
                depends = line.substring(8);
            } else if (line.startsWith("id=")) {
                if (packageId != null) return null;
                packageId = line.substring(3);
            } else if (line.startsWith("installed=")) {
                if (installed != null) return null;
                installed = line.substring("installed=".length());
            }
        }
        if (!id.equals(packageId) || !"1".equals(installed) || !numericVersion(version)) return null;
        String synced = syncedVersion(id, version, depends);
        if (synced != null) version = synced;
        if (HOTSPOT.equals(id)) f.hotspotName = name;
        if (HOME.equals(id)) f.homeName = name;
        if (STOCK.equals(id)) f.stockName = name;
        if (CARPLAY.equals(id)) {
            f.carplayName = name;
            f.carplayDepends = depends;
            f.carplaySynced = synced != null || (CARPLAY_VER.equals(version) && CARPLAY_NAME.equals(name)
                    && hasDependency(f, HMGAPI + "@>=1.0"));
        }
        return version;
    }

    /**
     * HMG-API 1.1.0's NEMESIS sync (engine NemesisSync) re-lists every mod HMG-API has installed, at
     * boot and after each HMG-API install, whenever the row's package-version isn't its own
     * mapping of the mod's version: 1.1.0-beta.N becomes 1.0.98.N there, while our packages use
     * 1.0.99.N. So after a restart our CarPlay + AA or Stock AP row is HMG-API's: package-version
     * 1.0.98.N, depends "hmgapi@>=1.0", "listed here by HMG-API". The mod in it is still ours (HMG-API
     * lists only what it installed, an update takes only the same author key), so read it as our
     * 1.0.99.N (Claude, 2026-12-01). Null if the row isn't such a listing.
     */
    static String syncedVersion(String id, String version, String depends) {
        if (!id.startsWith(HMGAPI + ".") || depends == null || !Arrays.asList(depends.split(",")).contains(HMGAPI + "@>=1.0")
                || !version.matches("1\\.0\\.98\\.[1-9][0-9]{0,3}")) return null;
        return "1.0.99." + version.substring(7);
    }

    /** A failed or malformed queue reply cannot authorize a new operation. */
    static void readQueue(Facts f, int rc, String out) {
        f.queueBusy = false;
        f.queueBusyId = null;
        f.queueFailed = null;
        f.queueUnknown = rc != 0 || out == null;
        if (f.queueUnknown) return;
        for (String line : out.split("\n")) {
            if (line.trim().isEmpty() || "reboot requested".equals(line)) continue;
            String[] p = line.trim().split("\\s+");
            if (p.length < 6 || !p[0].matches("[0-9]{1,8}")
                    || !p[1].matches("queued|running|failed|interrupted")
                    || !p[4].matches("rc=-?[0-9]+") || !p[5].matches("unclean=[01]")) {
                f.queueUnknown = true;
                return;
            }
            if (p[1].equals("queued") || p[1].equals("running")) {
                f.queueBusy = true;
                if (f.queueBusyId == null && ours(p[3])) f.queueBusyId = p[3];
            }
            else if (f.queueFailed == null && ours(p[3])) f.queueFailed = p[0] + " " + p[3];
        }
    }

    private static boolean ours(String id) {
        return id.equals(HOTSPOT) || id.equals(CARPLAY) || id.equals(HOME) || id.equals(STOCK) || id.equals(OLD_STOCK);
    }
}
