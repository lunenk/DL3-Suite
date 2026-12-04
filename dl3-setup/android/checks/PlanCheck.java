package kr.dl3.setup;

/** JVM check of the step logic (Claude, 2026-11-28). Run: see dl3-setup/README.md. */
public final class PlanCheck {
    private static int ok, bad;

    private static void eq(String what, Object want, Object got) {
        if (want == null ? got == null : want.equals(got)) ok++;
        else {
            bad++;
            System.out.println("FAIL " + what + ": want " + want + ", got " + got);
        }
    }

    private static Plan.Facts unit(String nemesis, String... pkgs) {
        Plan.Facts f = new Plan.Facts();
        f.nemesis = nemesis;
        f.pkgs = new java.util.HashMap<String, String>();
        for (int i = 0; i + 1 < pkgs.length; i += 2) f.pkgs.put(pkgs[i], pkgs[i + 1]);
        f.hotspotName = Plan.HOTSPOT_NAME;
        f.carplayName = Plan.CARPLAY_NAME;
        f.carplayDepends = Plan.HOTSPOT + "@>=1.0.1," + Plan.HMGAPI + "@>=" + Plan.HMGAPI_VER;
        f.homeName = Plan.HOME_NAME;
        f.allowNetwork = Boolean.FALSE;
        f.wifiPath = Plan.PATH_DONGLE;   // the owner's first choice; choice() is checked on its own
        return f;
    }

    private static Plan.Step cur(Plan.Facts f) {
        return Plan.screen(f).current;
    }

    private static String marked(Plan.Screen s) {
        for (Plan.Step st : s.steps) if (Plan.isAt(st, s.current)) return st.title;
        return null;
    }

    private static int count(Plan.Screen s) {
        int n = 0;
        for (Plan.Step st : s.steps) if (Plan.isAt(st, s.current)) n++;
        return n;
    }

    private static void checkUnconfirmed(String what, Plan.Facts f) {
        f.queueFailed = "12 " + Plan.HOME;
        f.allowNetwork = true;
        f.rebootFor = Plan.A_INSTALL;
        for (Plan.Screen s : new Plan.Screen[]{Plan.first(f), Plan.screen(f), Plan.removal(f)}) {
            eq(what + " is unconfirmed", Plan.Kind.BLOCKED, s.current.kind);
            eq(what + " retries reads only", Plan.A_REFRESH, s.current.action);
            eq(what + " offers no second action", null, s.altAction);
            eq(what + " returns no package steps", 0, s.steps.size());
            eq(what + " never claims missing", false, s.current.guide.contains("미설치"));
            eq(what + " never advises reinstall", false, s.current.guide.contains("설치해"));
        }
    }

    private static void notice(String what, Plan.Step step) {
        String warning = "이 패키지는 K5 DL3와 Apple CarPlay 조합에서만 동작을 확인했습니다.\n"
                + "무선 랜카드는 ipTIME AX900mini 모델만 테스트했습니다.\n\n"
                + "설치나 사용 중 발생하는 문제는 사용자 본인의 책임입니다.";
        eq(what + " exact warning block", true, step.guide.startsWith(warning + "\n\n") || step.guide.endsWith("\n\n" + warning));
    }

    private static void disconnectedDuringInstall(String what, Plan.Step step) {
        // the unplug notice is on the start screen only (owner, 2026-11-28), not repeated on every step
        eq(what + " no repeated unplug notice", false, step.guide.contains("AX900mini가 꽂혀 있으면 뽑아 주세요."));
        eq(what + " numbering starts at 1", false, step.guide.contains("\n2. ") && !step.guide.contains("1. "));
        eq(what + " no premature plug", false, step.guide.contains("AX900mini를 꽂아 주세요."));
    }

    private static void carplayAfterInstall(String what, Plan.Step step) {
        int complete = step.guide.indexOf("모든 패키지의 설치가 끝났습니다.");
        int connect = step.guide.indexOf("AX900mini를 꽂아 주세요.");
        int wait = step.guide.indexOf("연결되면 그 상태를 2분 이상 유지해 주세요.");
        eq(what + " connect and wait in order", true, complete >= 0 && connect > complete && wait > connect);
        eq(what + " interruption restarts CarPlay wait", true, step.guide.contains("연결이 끊기면 다시 연결된 때부터 2분"));
        eq(what + " check the hooks", true, step.guide.contains("‘Hooks on’"));
        eq(what + " no duplicate unplug/reinstall", false, step.guide.contains("뽑아") || step.guide.contains("재설치"));
    }

    private static void protectedPackage(String what, Plan.Facts f) {
        for (Plan.Screen s : new Plan.Screen[]{Plan.first(f), Plan.screen(f), Plan.removal(f)}) {
            eq(what + " blocked", Plan.Kind.BLOCKED, s.current.kind);
            eq(what + " cannot change packages", Plan.A_NONE, s.current.action);
            eq(what + " no alternate action", null, s.altAction);
        }
    }

    private static void noDongleWords(String what, Plan.Step step) {
        eq(what + ": no dongle", false, (step.title + step.guide).contains("AX900mini를 꽂아") || step.guide.contains("ipTIME"));
    }

    /** Stock AP + AA beta1 (Claude, 2026-11-29): the built-in Wi-Fi way, and the switch to the dongle when there is no chip. */
    private static void stockAp() {
        eq("beta shown", "1.1.0-beta.1", Plan.shown("1.0.99.1"));
        eq("release shown as is", "1.0.4", Plan.shown("1.0.4"));
        eq("no driver: the dongle way", false, Plan.stock(unit("1.17.1", "hmgapi", "1.1.0")));
        eq("no driver: AP first", Plan.HOTSPOT, cur(unit("1.17.1", "hmgapi", "1.1.0")).pkg);
        eq("dongle first: check the hooks", true, Plan.first(unit("1.17.1", "hmgapi", "1.1.0")).current.guide.contains("‘Hooks on’"));
        eq("no driver: no Wi-Fi choice", null, Plan.screen(unit("1.17.1", "hmgapi", "1.1.0")).altAction);

        // a new install asks first: the car's Wi-Fi module or an AX900mini (user request, 2026-11-29)
        Plan.Facts n = unit("1.17.1", "hmgapi", "1.1.0");
        n.wifiPath = null;
        n.wifi = Plan.WIFI_SEEN;
        n.wifiModule = "02d0:4339";
        Plan.Screen c = Plan.first(n);
        eq("choice: asked first", Plan.CHOOSE, c.current.title);
        eq("choice: one row", 1, c.steps.size());
        eq("choice: built-in button", Plan.A_STOCK, c.current.action);
        eq("choice: dongle button", Plan.A_DONGLE, c.altAction);
        eq("choice: same while installing", Plan.CHOOSE, cur(n).title);
        eq("choice: hooks", true, c.current.guide.contains("‘Hooks on’"));
        eq("choice: module shown", true, c.current.guide.contains("Module Version: 02d0:4339 (Broadcom)\nWi-Fi 모듈을 찾았습니다."));
        n.wifi = Plan.WIFI_UNPOWERED;
        n.wifiModule = null;
        eq("choice: none", true, Plan.first(n).current.guide.contains("Module Version: NONE\n차량의 Wi-Fi 모듈이 NONE 입니다. 시도는 가능하지만 실패할 수 있습니다."));
        eq("choice: none can still try", Plan.A_STOCK, Plan.first(n).current.action);
        n.wifi = null;
        eq("choice: no driver, dongle only", Plan.A_DONGLE, Plan.first(n).current.action);
        eq("choice: no driver, one button", null, Plan.first(n).altAction);
        eq("choice: no driver says why", true, Plan.first(n).current.guide.contains("드라이버가 없어"));
        n.nemesis = "1.17.0";
        eq("choice: prerequisites first", Plan.Kind.BLOCKED, Plan.first(n).current.kind);
        n = unit("1.17.1", "hmgapi", "1.1.0", "usbwifi.hotspot", "1.5.16");
        n.wifiPath = null;
        n.wifi = Plan.WIFI_SEEN;
        eq("earlier dongle user: not asked", false, Plan.choosing(n));
        n = unit("1.17.1", "hmgapi", "1.1.0", Plan.STOCK, Plan.STOCK_VER);
        n.wifiPath = null;
        eq("beta1 stock user: not asked", false, Plan.choosing(n));
        eq("beta1 stock user: built-in way", true, Plan.stock(n));

        Plan.Facts f = unit("1.17.1", "hmgapi", "1.1.0");
        f.wifiPath = Plan.PATH_STOCK;
        f.wifi = Plan.WIFI_UNPOWERED;
        Plan.Screen s = Plan.screen(f);
        eq("driver only: the built-in way", true, Plan.stock(f));
        eq("driver only: Stock AP first, no extra restart", Plan.STOCK, s.current.pkg);
        Plan.Screen st = Plan.first(f);
        eq("stock first: start", Plan.A_START, st.current.action);
        eq("stock first: check the hooks", true, st.current.guide.contains("‘Hooks on’"));
        eq("stock first: may have the chip", true, st.current.guide.contains("내장 Wi-Fi가 있을 수 있습니다"));
        eq("stock first: names the dongle button", true, st.current.guide.contains("‘무선랜카드로 설치’"));
        eq("stock first: dongle button there", Plan.A_DONGLE, st.altAction);
        eq("stock first: no unplug notice", false, st.current.guide.contains("AX900mini가 꽂혀 있으면"));
        f.wifi = Plan.WIFI_SEEN;
        s = Plan.screen(f);
        eq("stock rows", 5, s.steps.size());
        eq("check row not done before install", Plan.Kind.TODO, s.steps.get(4).kind);
        eq("stock row", "DL3 Stock AP 1.1.0", s.steps.get(0).title);
        eq("CarPlay + AA row second", "DL3 Wireless CarPlay + AA 1.1.0", s.steps.get(1).title);
        eq("check row last", Plan.WIFI_CHECK, s.steps.get(4).title);
        eq("stock 1: Stock AP", Plan.STOCK, s.current.pkg);
        eq("stock 1: install", Plan.A_INSTALL, s.current.action);
        eq("stock 1: says no dongle needed", true, s.current.guide.contains("무선랜카드(AX900mini)는 필요 없습니다"));
        eq("stock 1: makes the AP", true, s.current.guide.contains("AP를 만듭니다"));
        eq("CarPlay + AA row: Android Auto named", true, s.steps.get(1).guide.contains("Android Auto"));
        eq("stock 1: the dongle way offered", Plan.A_DONGLE, s.altAction);
        f.queueFailed = "5 " + Plan.STOCK;
        eq("stock refused: the error first", Plan.A_RETRY, cur(f).action);
        eq("stock refused: the dongle way offered", Plan.A_DONGLE, Plan.screen(f).altAction);
        f.queueFailed = null;
        for (Plan.Step row : s.steps) noDongleWords("stock row " + row.title, row);
        eq("chip seen: says found", true, Plan.first(f).current.guide.contains("내장 Wi-Fi를 찾았습니다"));
        eq("chip seen: check row not done before install", Plan.Kind.TODO, Plan.screen(f).steps.get(4).kind);
        for (String old : Plan.OLD_DONGLE) {
            f.pkgs.put(old, "1.0");
            eq("earlier dongle " + old + ": the dongle way", false, Plan.stock(f));
            f.pkgs.remove(old);
        }
        for (String other : Plan.HOTSPOT_CONFLICTS) {
            boolean dongle = java.util.Arrays.asList(Plan.OLD_DONGLE).contains(other);
            f.pkgs.put(other, "1.0");
            if (!dongle) eq("other hotspot " + other + ": blocked on the built-in way", Plan.Kind.BLOCKED, Plan.screen(f).steps.get(0).kind);
            f.pkgs.remove(other);
        }
        f.wifi = Plan.WIFI_UNPOWERED;

        f.pkgs.put(Plan.STOCK, Plan.STOCK_VER);
        f.stockName = Plan.STOCK_NAME;
        f.rebootFor = Plan.A_INSTALL;
        eq("stock 2: CarPlay + AA, no restart in between", Plan.CARPLAY, cur(f).pkg);
        eq("stock 2: no way back once on", null, Plan.screen(f).altAction);
        noDongleWords("stock 2", cur(f));
        f.pkgs.put(Plan.CARPLAY, Plan.CARPLAY_VER);
        f.carplayDepends = Plan.HMGAPI + "@>=" + Plan.HMGAPI_VER;
        eq("stock 3: Drive Home", Plan.HOME, cur(f).pkg);
        f.pkgs.put(Plan.HOME, Plan.HOME_VER);
        eq("stock 4: firewall", Plan.A_NETWORK, cur(f).action);
        eq("stock 4: for CarPlay + AA", Plan.CARPLAY_MOD, Plan.networkMod(f));
        f.allowNetwork = Boolean.TRUE;
        f.allowStock = Boolean.TRUE;   // beta1's mod left allowed
        eq("beta1's mod still allowed: the firewall again", Plan.A_NETWORK, cur(f).action);
        f.allowStock = Boolean.FALSE;
        f.rebootFor = Plan.A_NETWORK;
        eq("stock 4: restart before the check", Plan.A_REBOOT, cur(f).action);
        eq("stock 4: check the hooks after the restart", true, cur(f).guide.contains("‘Hooks on’"));
        eq("stock 4: come back after 3 minutes", true, cur(f).guide.contains("3분쯤 지난 뒤"));
        noDongleWords("stock 4", cur(f));
        eq("stock 4: check row not marked", false, Plan.isAt(Plan.screen(f).steps.get(4), cur(f)));

        f.rebootFor = null;
        f.wifiOn = true;
        f.uptime = 60;
        eq("check early: refresh", Plan.A_REFRESH, cur(f).action);
        eq("check early: title", Plan.WIFI_CHECK, cur(f).title);
        eq("check early: dongle still offered", Plan.A_DONGLE, Plan.screen(f).altAction);
        eq("check early: first screen opens status", "설치 상태 확인", Plan.first(f).current.button);
        f.uptime = Plan.WIFI_WAIT_SECONDS;
        eq("no chip after the wait: to the dongle", Plan.A_NOCHIP, cur(f).action);
        eq("no chip: says so", true, cur(f).guide.startsWith("내장 Wi-Fi를 켜지 못했습니다.\n원인: "));
        eq("no chip: buy a dongle", true, cur(f).guide.contains("AX900mini 무선랜카드를 구매해 주세요"));
        eq("no chip: one button", null, Plan.screen(f).altAction);
        f.wifiOn = false;
        eq("feature off: not blamed on the car", Plan.A_REFRESH, cur(f).action);
        eq("feature off: Apply changes", true, cur(f).guide.contains("Apply changes"));
        f.wifiOn = true;
        f.wifi = Plan.WIFI_SEEN;
        eq("chip seen: done", Plan.Kind.DONE, cur(f).kind);
        eq("chip seen: check the hooks", true, cur(f).guide.contains("‘Hooks on’"));
        eq("done: phones", true, cur(f).guide.contains("무선 Android Auto"));
        eq("done: Wi-Fi display tip", true, cur(f).guide.contains("‘순정 AP’"));
        noDongleWords("stock done", cur(f));

        // removal on the built-in way: Stock AP + AA, then Drive Home, then the firewall
        eq("stock removable", Plan.A_REMOVE, Plan.first(f).altAction);
        eq("remove stock first", Plan.STOCK, Plan.removal(f).current.pkg);
        eq("remove stock says the AP goes off", true, Plan.removal(f).current.guide.contains("AP가 꺼집니다"));
        f.pkgs.remove(Plan.STOCK);
        eq("remove: CarPlay + AA next", Plan.CARPLAY, Plan.removal(f).current.pkg);
        eq("remove CarPlay + AA says Android Auto", true, Plan.removal(f).current.guide.contains("Android Auto"));
        f.pkgs.put(Plan.STOCK, Plan.STOCK_VER);
        Plan.Facts r = unit("1.17.1", "hmgapi", "1.1.0", Plan.HOME, Plan.HOME_VER);
        r.wifi = Plan.WIFI_SEEN;
        r.allowStock = Boolean.TRUE;
        eq("remove: home next", Plan.HOME, Plan.removal(r).current.pkg);
        r.pkgs.remove(Plan.HOME);
        eq("remove: stock firewall", Plan.A_UNNETWORK, Plan.removal(r).current.action);
        eq("stock firewall alone is removable", true, Plan.removable(r));

        // the check found no chip: take Stock AP + AA off, then the dongle way as before
        f.wifi = Plan.WIFI_UNPOWERED;
        f.wifiPath = Plan.PATH_NOCHIP;
        eq("no chip: dongle way", false, Plan.stock(f));
        s = Plan.screen(f);
        eq("no chip 1: remove Stock AP + AA", Plan.STOCK, s.current.pkg);
        eq("no chip 1: uninstall", Plan.A_UNINSTALL, s.current.action);
        eq("no chip: five rows", 5, s.steps.size());
        eq("no chip: no way back", null, s.altAction);
        f.pkgs.remove(Plan.STOCK);
        f.rebootFor = Plan.A_UNINSTALL;
        eq("no chip 2: AP right after, one restart at the end", Plan.HOTSPOT, cur(f).pkg);
        eq("no chip 2: no way back", null, Plan.screen(f).altAction);
        notice("no chip 2", cur(f));
        f.pkgs.put(Plan.HOTSPOT, Plan.HOTSPOT_VER);
        eq("no chip: CarPlay + AA and its firewall stay, restart", Plan.A_REBOOT, cur(f).action);
        eq("no chip: the same mod", Plan.CARPLAY_MOD, Plan.networkMod(f));
        eq("dongle packages keep the dongle way", false, Plan.stock(f));
        f.wifiPath = null;
        eq("... even with the choice gone", false, Plan.stock(f));
        eq("dongle removal has no stock row", 4, Plan.removal(f).steps.size());

        // the owner picked the dongle: the dongle way, with the built-in way offered until a package is on
        f = unit("1.17.1", "hmgapi", "1.1.0");
        f.wifi = Plan.WIFI_UNPOWERED;
        f.wifiPath = Plan.PATH_DONGLE;
        eq("dongle chosen: AP", Plan.HOTSPOT, cur(f).pkg);
        eq("dongle chosen: way back", Plan.A_STOCK, Plan.screen(f).altAction);
        f.pkgs.put(Plan.HOTSPOT, Plan.HOTSPOT_VER);
        eq("AP on: no way back", null, Plan.screen(f).altAction);

        // the built-in way refuses what the stock package's depends refuses
        f = unit("1.17.1", "hmgapi", "1.1.0", "hmgapi.wireless-carplay-aa", "2.2.0");
        f.wifiPath = Plan.PATH_STOCK;
        f.wifi = Plan.WIFI_SEEN;
        eq("upstream CarPlay blocks CarPlay + AA on the stock way", Plan.Kind.BLOCKED, Plan.screen(f).steps.get(1).kind);
        noDongleWords("stock conflict", cur(f));
        f = unit("1.17.1", "hmgapi", "1.1.0", Plan.STOCK, "1.0.99.4");
        f.wifiPath = null;
        f.stockName = Plan.STOCK_NAME;
        protectedPackage("future Stock AP", f);
        // beta7 (Claude, 2026-12-01): beta2's Stock AP updates in place to beta3 (depends usb-handler@>=1.17.1)
        f = unit("1.17.1", "hmgapi", "1.1.0", Plan.STOCK, "1.0.99.2", Plan.CARPLAY, Plan.CARPLAY_VER, Plan.HOME, Plan.HOME_VER);
        f.wifiPath = Plan.PATH_STOCK;
        f.wifi = Plan.WIFI_SEEN;
        f.stockName = Plan.STOCK_NAME;
        f.carplayName = Plan.CARPLAY_NAME;
        f.carplayDepends = "usb-handler@>=1.17.1,hmgapi@>=1.0.99.10,!hmgapi.dl3-stock-ap-aa";
        eq("Stock AP beta2 listed", "DL3 Stock AP 1.1.0-beta.2 → 1.1.0", Plan.updates(f));
        eq("Stock AP beta2 update row", "DL3 Stock AP 1.1.0 업데이트", cur(f).title);
        eq("Stock AP beta2 update says why", true, cur(f).guide.contains("NEMESIS 1.17.1 이상에서만"));
        f.stockName = "Other";
        eq("Stock AP beta2 under another name: unsupported", Plan.Kind.BLOCKED, Plan.screen(f).steps.get(0).kind);

        // beta1's Stock AP + AA: off first, then Stock AP and CarPlay + AA, one restart at the end
        f = unit("1.17.1", "hmgapi", "1.1.0", Plan.OLD_STOCK, "1.0.99.1", Plan.HOME, "1.0.99.1");
        f.wifiPath = Plan.PATH_STOCK;   // Setup saves it while beta1's package is on
        f.wifi = Plan.WIFI_SEEN;
        f.allowStock = Boolean.TRUE;
        f.homeName = Plan.HOME_NAME;
        eq("beta1: not asked", false, Plan.choosing(f));
        eq("beta1: built-in way", true, Plan.stock(f));
        eq("beta1 1: take the old package off", Plan.OLD_STOCK, cur(f).pkg);
        eq("beta1 1: uninstall", Plan.A_UNINSTALL, cur(f).action);
        eq("beta1 1: no dongle offer", null, Plan.screen(f).altAction);
        f.pkgs.remove(Plan.OLD_STOCK);
        f.rebootFor = Plan.A_UNINSTALL;
        eq("beta1 2: Stock AP right after", Plan.STOCK, cur(f).pkg);
        f.pkgs.put(Plan.STOCK, Plan.STOCK_VER);
        f.stockName = Plan.STOCK_NAME;
        eq("beta1 3: CarPlay + AA", Plan.CARPLAY, cur(f).pkg);
        f.pkgs.put(Plan.CARPLAY, Plan.CARPLAY_VER);
        eq("beta1 3: beta1's Home is updated", Plan.HOME, cur(f).pkg);
        f.pkgs.put(Plan.CARPLAY, Plan.CARPLAY_VER);
        f.pkgs.put(Plan.HOME, Plan.HOME_VER);
        eq("beta1 4: firewall moves to CarPlay + AA", Plan.A_NETWORK, cur(f).action);
        f = unit("1.17.1", "hmgapi", "1.1.0", Plan.OLD_STOCK, "1.0.99.1");
        f.wifiPath = Plan.PATH_NOCHIP;
        eq("beta1 on the dongle way: old package off first", Plan.OLD_STOCK, cur(f).pkg);
        eq("beta1 removal: its row", Plan.OLD_STOCK, Plan.removal(f).current.pkg);
        Plan.Facts q = unit("1.17.1");
        Plan.readQueue(q, 0, "6 failed uninstall " + Plan.OLD_STOCK + " rc=1 unclean=0\n");
        eq("beta1 queue failure is ours", "6 " + Plan.OLD_STOCK, q.queueFailed);
        q = unit("1.17.1");
        Plan.readQueue(q, 0, "5 failed install " + Plan.STOCK + " rc=1 unclean=0\n");
        eq("stock queue failure is ours", "5 " + Plan.STOCK, q.queueFailed);
        String info = "id=" + Plan.STOCK + "\nname=" + Plan.STOCK_NAME + "\npackage-version=1.0.99.1\ninstalled=1\n";
        eq("stock version", "1.0.99.1", Plan.installedVersion(q, Plan.STOCK, 0, info));
        eq("stock name", Plan.STOCK_NAME, q.stockName);
    }

    public static void main(String[] a) {
        // versions as NEMESIS compares them
        eq("cmp equal pad", 0, Plan.cmp("1.2", "1.2.0"));
        eq("cmp rc8 < rc10", -1, Plan.cmp("1.0.99.8", "1.0.99.10"));
        eq("cmp 1.17 < 1.17.1", -1, Plan.cmp("1.17", "1.17.1"));
        eq("NEMESIS 1.17.2 meets the minimum", 1, Plan.cmp("1.17.2", Plan.NEMESIS_MIN));
        eq("NEMESIS 1.17.2 unit can start", Plan.A_START, Plan.first(unit("1.17.2", "hmgapi", "1.1.0")).current.action);
        eq("cmp test > beta", 1, Plan.cmp("2.0.0", "1.98.3"));

        String self = "dl3.setup|DL3 통합 설치|0|application\n";
        String hmg = "hmgapi|HMG-API|0|application\n";
        String raw = self + hmg + "@end\n";
        eq("four-column registry", true, Plan.parseRegistry(0, raw).containsKey("hmgapi"));
        eq("CLI failure", null, Plan.parseRegistry(1, raw));
        eq("truncated output", null, Plan.parseRegistry(0, raw.substring(0, raw.length()-2)));
        eq("duplicate id", null, Plan.parseRegistry(0, self + raw));
        eq("invalid lock", null, Plan.parseRegistry(0, raw.replace("|0|", "|?|")));
        eq("extra columns", null, Plan.parseRegistry(0, raw.replace("|application", "|application|1.0")));
        Plan.Facts meta = unit("1.17.1");
        String info = "id=hmgapi\nname=HMG-API\npackage-version=1.0.99.10\ninstalled=1\n";
        eq("installed version", "1.0.99.10", Plan.installedVersion(meta, "hmgapi", 0, info));
        eq("not installed", null, Plan.installedVersion(meta, "hmgapi", 0, info.replace("installed=1", "installed=0")));
        eq("wrong metadata", null, Plan.installedVersion(meta, "kr.drive.home", 0, info));
        eq("version unreadable", null, Plan.installedVersion(meta, "hmgapi", 0, info.replace("1.0.99.10", "?")));
        eq("info command failed", null, Plan.installedVersion(meta, "hmgapi", 1, info));
        String descriptor = "id=" + Plan.CARPLAY + "\ninstalled=1\npackage-version=" + Plan.CARPLAY_VER + "\nname="
                + Plan.CARPLAY_NAME + "\ndepends=" + meta.carplayDepends + "\n";
        meta.carplayName = meta.carplayDepends = null;
        eq("current descriptor version", Plan.CARPLAY_VER, Plan.installedVersion(meta, Plan.CARPLAY, 0, descriptor));
        eq("installed descriptor name", "DL3 Wireless CarPlay + AA", meta.carplayName);
        eq("installed descriptor dependencies", true, meta.carplayDepends.contains("dl3.carplay.hotspot@>=1.0.1"));
        eq("ambiguous name", null, Plan.installedVersion(meta, Plan.CARPLAY, 0, descriptor + "name=extra\n"));
        eq("ambiguous dependencies", null, Plan.installedVersion(meta, Plan.CARPLAY, 0, descriptor + "depends=extra\n"));
        // HMG-API 1.1.0's NEMESIS sync re-lists our mods as 1.0.98.N (its -beta.N), depends hmgapi@>=1.0 (Claude, 2026-12-01)
        String synced = "id=" + Plan.CARPLAY + "\ninstalled=1\npackage-version=1.0.98.7\nname=" + Plan.CARPLAY_NAME
                + "\ndepends=hmgapi@>=1.0,!wireless.projection\n";
        Plan.Facts sy = unit("1.17.1", "hmgapi", "1.1.0", Plan.HOTSPOT, Plan.HOTSPOT_VER, Plan.HOME, Plan.HOME_VER);
        sy.carplayName = sy.carplayDepends = null;
        sy.pkgs.put(Plan.CARPLAY, Plan.installedVersion(sy, Plan.CARPLAY, 0, synced));
        eq("HMG-API listing: our beta7", "1.0.99.7", sy.pkgs.get(Plan.CARPLAY));
        eq("HMG-API listing: marked", true, sy.carplaySynced);
        eq("HMG-API listing: CarPlay row updates", Plan.Kind.TODO, Plan.screen(sy).steps.get(1).kind);
        eq("HMG-API listing: beta7 updates to stable", Plan.CARPLAY_NAME + " 1.1.0-beta.7 → 1.1.0", Plan.updates(sy));
        sy.pkgs.put(Plan.CARPLAY, Plan.installedVersion(sy, Plan.CARPLAY, 0, synced.replace("1.0.98.7", "1.0.98.5")));
        eq("HMG-API listing of beta5: update", Plan.CARPLAY, cur(sy).pkg);
        eq("HMG-API listing of beta5: update row", Plan.CARPLAY_NAME + " 1.1.0 업데이트", cur(sy).title);
        eq("HMG-API listing of beta5: listed", Plan.CARPLAY_NAME + " 1.1.0-beta.5 → 1.1.0", Plan.updates(sy));
        sy.pkgs.put(Plan.CARPLAY, Plan.installedVersion(sy, Plan.CARPLAY, 0, synced.replace("hmgapi@>=1.0,", "hmgapi@>=1.0.99.10,")));
        eq("1.0.98.7 that isn't HMG-API's listing", "1.0.98.7", sy.pkgs.get(Plan.CARPLAY));
        eq("1.0.98.6 that isn't HMG-API's listing: not marked", false, sy.carplaySynced);
        eq("1.0.98.6 that isn't HMG-API's listing: unsupported", Plan.Kind.BLOCKED, Plan.screen(sy).steps.get(1).kind);
        eq("HMG-API's own row keeps its version", null, Plan.syncedVersion("hmgapi", "1.1.0", "hmgapi@>=1.0"));
        eq("HMG-API's own row: not a mod listing", null, Plan.syncedVersion("hmgapi", "1.0.98.6", "hmgapi@>=1.0"));
        eq("stable mod version: unchanged", null, Plan.syncedVersion(Plan.CARPLAY, "1.0.2", "hmgapi@>=1.0"));
        sy.pkgs.put(Plan.CARPLAY, Plan.installedVersion(sy, Plan.CARPLAY, 0, synced.replace("1.0.98.7", "1.1.0")));
        eq("stable HMG-API listing: keeps version", "1.1.0", sy.pkgs.get(Plan.CARPLAY));
        eq("stable HMG-API listing: row done", Plan.Kind.DONE, Plan.screen(sy).steps.get(1).kind);
        eq("stable HMG-API listing: no repeat install", null, Plan.updates(sy));
        String stockSynced = "id=" + Plan.STOCK + "\nname=" + Plan.STOCK_NAME + "\npackage-version=1.0.98.3\ninstalled=1\ndepends=hmgapi@>=1.0\n";
        eq("HMG-API listing: Stock AP beta3", "1.0.99.3", Plan.installedVersion(sy, Plan.STOCK, 0, stockSynced));
        eq("HMG-API listing: Stock AP beta2", Plan.STOCK_BETA2, Plan.installedVersion(sy, Plan.STOCK, 0, stockSynced.replace("1.0.98.3", "1.0.98.2")));
        Plan.Facts unknown = unit("1.17.1");
        unknown.pkgs = null;
        checkUnconfirmed("unreadable or inconsistent registry", unknown);
        checkUnconfirmed("missing HMG-API entry", unit("1.17.1", Plan.SELF, "1.0.4"));
        checkUnconfirmed("unreadable NEMESIS version", unit("", Plan.HMGAPI, "1.1.0"));
        Plan.Facts q = unit("1.17.1");
        Plan.readQueue(q, 0, "12 running install dl3.carplay.hotspot rc=0 unclean=0\n");
        eq("queue busy", true, q.queueBusy);
        eq("busy package", Plan.HOTSPOT, q.queueBusyId);
        Plan.readQueue(q, 0, "13 failed install hmgapi.k5-dl3-usb-carplay rc=1 unclean=0\nreboot requested\n");
        eq("queue failed", "13 hmgapi.k5-dl3-usb-carplay", q.queueFailed);
        eq("queue idle", false, q.queueBusy);
        Plan.readQueue(q, 0, "14 failed install some.other rc=1 unclean=0\n");
        eq("queue other failure ignored", null, q.queueFailed);
        Plan.readQueue(q, 1, "");
        checkUnconfirmed("queue command failed", q);
        Plan.readQueue(q, 0, "bad response");
        checkUnconfirmed("malformed queue", q);

        // HMG-API and NEMESIS are prerequisites: not rows, and nothing goes on until both are there
        Plan.Facts f = unit("1.16.9", "hmgapi", "1.0.99.8");
        eq("rows are the four steps", 4, Plan.screen(f).steps.size());
        eq("rc8: blocked on prerequisites", Plan.Kind.BLOCKED, cur(f).kind);
        eq("rc8: Manager, no install", Plan.A_MANAGER, cur(f).action);
        eq("rc8: says HMG-API", true, cur(f).guide.contains("기존 HMG-API는 지우지 말고 덮어 설치"));
        eq("rc8: first screen has no start", Plan.A_MANAGER, Plan.first(f).current.action);
        eq("rc8: no row marked", 0, count(Plan.screen(f)));
        eq("rc8: asks for HMG-API 1.1.0", true, cur(f).guide.contains("HMG-API 1.1.0 이상을 설치"));
        f.pkgs.put("hmgapi", "1.0.99.9");
        f.nemesis = "1.17.1";
        eq("rc9: blocked", Plan.Kind.BLOCKED, cur(f).kind);
        f.pkgs.put("hmgapi", "1.0.99.10");
        eq("rc10 (same code as 1.1.0): can start", Plan.A_START, Plan.first(f).current.action);
        eq("rc10: shown as rc10", true, Plan.first(f).current.guide.contains("HMG-API 1.1.0-rc.10 / NEMESIS 1.17.1"));
        f.nemesis = "1.16.9";
        f.pkgs.put("hmgapi", "1.1.0");
        eq("1.1.0, old NEMESIS: still blocked", Plan.Kind.BLOCKED, cur(f).kind);
        eq("only NEMESIS asked", false, cur(f).guide.contains("덮어 설치"));
        eq("NEMESIS asked", true, cur(f).guide.contains("Check for updates"));

        // NEMESIS 1.17.1 and HMG-API 1.1.0: one press per package, in order
        f.nemesis = "1.17.1";
        eq("1: hotspot", Plan.HOTSPOT, cur(f).pkg);
        eq("1: install", Plan.A_INSTALL, cur(f).action);
        eq("AP function and caution", true, cur(f).guide.contains("차량용 Wi-Fi를 만듭니다") && cur(f).guide.startsWith("1. "));
        eq("1: only its row marked", 1, count(Plan.screen(f)));
        f.queueBusy = true;
        eq("busy has no button", null, cur(f).button);
        eq("busy first screen cannot start", Plan.Kind.BUSY, Plan.first(f).current.kind);
        eq("busy skips inventory", 0, Plan.screen(f).steps.size());
        f.queueBusyId = Plan.HOTSPOT;
        Plan.Step hotspotRow = Plan.screen(unit("1.17.1", "hmgapi", "1.1.0")).steps.get(0);
        eq("busy names its package", Plan.HOTSPOT, cur(f).pkg);
        eq("busy marks that package's kept row", true, Plan.isAt(hotspotRow, cur(f)));
        f.queueBusyId = null;
        eq("busy hides removal", null, Plan.first(f).altAction);
        f.queueBusy = false;
        f.pkgs.put(Plan.HOTSPOT, Plan.HOTSPOT_VER);
        f.rebootFor = Plan.A_INSTALL;
        eq("2: CarPlay", Plan.CARPLAY, cur(f).pkg);
        eq("CarPlay function and caution", true, cur(f).guide.contains("계기판에 다음 회전 안내") && cur(f).guide.contains("주차한 뒤"));
        f.pkgs.put(Plan.CARPLAY, Plan.CARPLAY_VER);
        eq("3: Drive Home", Plan.HOME, cur(f).pkg);
        eq("home function and caution", true, cur(f).guide.contains("현재 재생 중인 곡") && cur(f).guide.contains("주차한 뒤"));
        f.pkgs.put(Plan.HOME, Plan.HOME_VER);
        eq("4: firewall", Plan.A_NETWORK, cur(f).action);
        eq("4: connection permission", "연결 허용", cur(f).button);
        f.allowNetwork = Boolean.TRUE;
        f.rebootFor = Plan.A_NETWORK;
        eq("hotspot help before reboot", true, cur(f).guide.contains("안테나 아이콘"));
        carplayAfterInstall("before restart", cur(f));
        String g = cur(f).guide;
        eq("restart before the dongle", true, g.indexOf("꽂지 않은 상태에서 ‘다시 시작’") >= 0
                && g.indexOf("꽂지 않은 상태에서 ‘다시 시작’") < g.indexOf("‘항상’")
                && g.indexOf("‘항상’") < g.indexOf("안테나 아이콘을 눌러")
                && g.indexOf("안테나 아이콘을 눌러") < g.indexOf("AX900mini를 꽂아 주세요."));
        eq("no return-to-app line", false, g.contains("돌아와"));
        eq("restart confirmation checks USB and dongle are out", true, Plan.UNPLUGGED.contains("설치 USB와 무선랜 동글"));
        eq("then restart", Plan.A_REBOOT, cur(f).action);
        f.rebootFor = null;
        eq("done", Plan.Kind.DONE, cur(f).kind);
        carplayAfterInstall("done", cur(f));
        eq("finished setup can open status", "설치 상태 확인", Plan.first(f).current.button);
        eq("finished setup does not ask to unplug", false, Plan.first(f).current.guide.contains("뽑아"));
        eq("clock menu help after install", true, cur(f).guide.contains("시계를 길게") && cur(f).guide.contains("런처 메뉴"));
        eq("done has no button", null, cur(f).button);

        // An older CarPlay has a different author and can still require the old AP.
        // The dedicated Manager prompt takes precedence over the AP update on every entry point.
        f = unit("1.17.1", Plan.HMGAPI, Plan.HMGAPI_VER, Plan.HOTSPOT, "1.5.16", Plan.CARPLAY, "1.98.3", Plan.HOME, "0.11");
        f.hotspotName = Plan.OLD_HOTSPOT;
        f.carplayName = Plan.OLD_CARPLAY;
        f.carplayDepends = Plan.HOTSPOT + "@>=1.5.16";
        for (Plan.Screen migration : new Plan.Screen[]{Plan.first(f), Plan.screen(f), Plan.removal(f)}) {
            eq("old CarPlay blocks AP updates", Plan.Kind.BLOCKED, migration.current.kind);
            eq("only manual Manager action", Plan.A_MANAGER, migration.current.action);
            eq("old package can be inspected", Plan.CARPLAY, migration.current.pkg);
            eq("no automatic uninstall", false, Plan.A_UNINSTALL.equals(migration.current.action));
            eq("no alternative removal", null, migration.altAction);
            eq("identify old package by its name", true, migration.current.guide.contains(Plan.OLD_CARPLAY + "’만"));
            notice("beta migration", migration.current);
            disconnectedDuringInstall("beta migration", migration.current);
        }
        f.pkgs.remove(Plan.CARPLAY);
        eq("install AP only after old CarPlay removed", Plan.HOTSPOT, cur(f).pkg);
        eq("old AP update", "DL3 Wireless LAN AP 업데이트", cur(f).button);
        f.pkgs.put(Plan.HOTSPOT, Plan.HOTSPOT_VER);
        f.hotspotName = Plan.HOTSPOT_NAME;
        eq("install new CP on stable AP", Plan.CARPLAY, cur(f).pkg);

        // 1.0.1 already existed in an rc8 package with the same ID.
        f.pkgs.put(Plan.CARPLAY, "1.0.1");
        f.carplayName = Plan.RC8_CARPLAY;
        f.carplayDepends = "k5dl3.usbap.sync,usbwifi.hotspot";
        eq("historical 1.0.1 needs manual removal", Plan.A_MANAGER, cur(f).action);
        eq("identify old 1.0.1 by name", true, cur(f).guide.contains(Plan.RC8_CARPLAY));
        f.carplayDepends = null;
        protectedPackage("rc8 with missing dependencies", f);
        f.carplayName = Plan.CARPLAY_NAME;
        f.carplayDepends = Plan.HOTSPOT + "@>=1.5.16";
        protectedPackage("unverified package with current name and version", f);
        f.pkgs.put(Plan.CARPLAY, "2.1.0");
        f.carplayName = Plan.OLD_CARPLAY;
        protectedPackage("future CarPlay", f);
        f.pkgs.remove(Plan.CARPLAY);
        f.pkgs.put(Plan.HOTSPOT, "2.0.0");
        f.hotspotName = Plan.OLD_HOTSPOT;
        protectedPackage("future AP", f);
        f.pkgs.put(Plan.HOTSPOT, "1.5.16");
        f.hotspotName = "another package";
        protectedPackage("unknown AP using a previous version", f);
        f.pkgs.remove(Plan.HOTSPOT);
        f.pkgs.put(Plan.HOME, "9.9.9");
        protectedPackage("future home takes priority over fresh AP", f);
        f.pkgs.put(Plan.HOME, Plan.HOME_VER);
        f.homeName = "another package";
        protectedPackage("unknown home using target version", f);
        f.pkgs.remove(Plan.HOME);

        f.pkgs.put(Plan.HOTSPOT, Plan.HOTSPOT_VER);
        f.hotspotName = Plan.HOTSPOT_NAME;
        f.pkgs.put("hmgapi.wireless-carplay-aa", "2.2.0");
        eq("upstream CarPlay: remove first", Plan.Kind.BLOCKED, cur(f).kind);
        disconnectedDuringInstall("conflict while AP already installed", cur(f));
        eq("no CarPlay wait while another package is missing", false, cur(f).guide.contains("2분"));
        f.pkgs.remove("hmgapi.wireless-carplay-aa");
        f.pkgs.remove(Plan.HOTSPOT);
        f.pkgs.put("k5dl3.usbap.sync", "0.2.0");
        eq("1.0.1 AP sync blocks the hotspot", Plan.Kind.BLOCKED, cur(f).kind);
        f = unit("1.17.1", Plan.HMGAPI, Plan.HMGAPI_VER, Plan.HOTSPOT, Plan.HOTSPOT_VER, Plan.CARPLAY, Plan.CARPLAY_VER, Plan.HOME, Plan.HOME_VER);
        f.allowNetwork = null;
        eq("settings unreadable: the app still tries", Plan.A_NETWORK, cur(f).action);

        // a failed queue job comes before everything else
        f = unit("1.17.1", "hmgapi", "1.1.0");
        f.queueFailed = "3 dl3.carplay.hotspot";
        f.rebootFor = Plan.A_INSTALL;
        eq("failure first", Plan.A_RETRY, cur(f).action);

        // which rows the right side is about
        Plan.Screen sc = Plan.screen(unit("1.17.1", Plan.HMGAPI, Plan.HMGAPI_VER, Plan.HOTSPOT, Plan.HOTSPOT_VER, Plan.CARPLAY, "2.1.0"));
        eq("blocked CarPlay row is the one marked", "DL3 Wireless CarPlay + AA 1.1.0", marked(sc));
        sc = Plan.screen(unit("1.17.1", "hmgapi", "1.1.0"));
        eq("install marks one package", 1, count(sc));

        // removal: CarPlay, hotspot, Drive Home, firewall, one press each; HMG-API and NEMESIS stay
        f = unit("1.17.1", "hmgapi", "1.1.0", Plan.HOTSPOT, Plan.HOTSPOT_VER, Plan.CARPLAY, Plan.CARPLAY_VER, Plan.HOME, Plan.HOME_VER);
        f.allowNetwork = Boolean.TRUE;
        eq("first screen offers 제거", Plan.A_REMOVE, Plan.first(f).altAction);
        eq("remove 1: CarPlay before the hotspot", Plan.CARPLAY, Plan.removal(f).current.pkg);
        eq("removal explains the effect", true, Plan.removal(f).current.guide.contains("계기판 길안내"));
        eq("remove 1: uninstall", Plan.A_UNINSTALL, Plan.removal(f).current.action);
        f.pkgs.remove(Plan.CARPLAY);
        eq("remove 2: hotspot", Plan.HOTSPOT, Plan.removal(f).current.pkg);
        f.pkgs.remove(Plan.HOTSPOT);
        eq("remove 3: Drive Home", Plan.HOME, Plan.removal(f).current.pkg);
        f.pkgs.remove(Plan.HOME);
        eq("remove 4: firewall", Plan.A_UNNETWORK, Plan.removal(f).current.action);
        f.allowNetwork = Boolean.FALSE;
        f.rebootFor = Plan.A_UNINSTALL;
        eq("no AX wait on removal", false, Plan.removal(f).current.guide.contains("2분"));
        eq("remove: restart", Plan.A_REBOOT, Plan.removal(f).current.action);
        f.rebootFor = null;
        eq("remove: done", Plan.Kind.DONE, Plan.removal(f).current.kind);
        eq("remove: HMG-API never a row", 4, Plan.removal(f).steps.size());
        for (Plan.Step r : Plan.removal(f).steps) eq("no HMG-API row: " + r.title, -1, r.title.indexOf("HMG-API"));
        eq("nothing left: no 제거", null, Plan.first(f).altAction);
        eq("rc name", "1.1.0-rc.8", Plan.hmgapiName("1.0.99.8"));

        // updates are named on the row, the button and the first screen
        f = unit("1.17.1", "hmgapi", "1.1.0", Plan.HOTSPOT, Plan.HOTSPOT_VER, Plan.CARPLAY, Plan.CARPLAY_VER, Plan.HOME, "0.9.1");
        Plan.Facts previousRelease = unit("1.17.2", "hmgapi", "1.1.0", Plan.HOTSPOT, "1.1.0", Plan.CARPLAY, Plan.CARPLAY_VER, Plan.HOME, "1.1.0");
        eq("1.1.0 AP can update", Plan.HOTSPOT, cur(previousRelease).pkg);
        eq("1.1.0 AP and Home updates", "DL3 Wireless LAN AP 1.1.0 → 1.1.1\n드라이브 홈 1.1.0 → 1.1.1", Plan.updates(previousRelease));
        previousRelease.pkgs.put(Plan.HOTSPOT, Plan.HOTSPOT_VER);
        eq("Home-only update after AP", Plan.HOME, cur(previousRelease).pkg);
        eq("Home-only update allowed", Plan.Kind.TODO, cur(previousRelease).kind);
        eq("home update row", "드라이브 홈 1.1.1 업데이트", cur(f).title);
        eq("home update button", "드라이브 홈 업데이트", cur(f).button);
        eq("home update function and caution", true, cur(f).guide.contains("현재 재생 중인 곡") && cur(f).guide.contains("설정이 초기화될 수 있습니다"));
        eq("home update says from what", true, cur(f).guide.contains("현재 버전 0.9.1에서 1.1.1 버전으로"));
        eq("first screen lists it", true, Plan.first(f).current.guide.contains("업데이트할 항목\n   드라이브 홈 0.9.1 → 1.1.1"));
        f.pkgs.put(Plan.HOTSPOT, "1.5.16");
        f.hotspotName = Plan.OLD_HOTSPOT;
        eq("two updates", "DL3 Wireless LAN AP 1.5.16 → 1.1.1\n드라이브 홈 0.9.1 → 1.1.1", Plan.updates(f));
        f = unit("1.17.1", "hmgapi", "1.1.0", Plan.HOTSPOT, Plan.HOTSPOT_VER, Plan.CARPLAY, Plan.CARPLAY_VER, Plan.HOME, "1.0.1");
        eq("home 1.0.1 updates to 1.1.0", "드라이브 홈 1.0.1 → 1.1.1", Plan.updates(f));
        eq("home 1.0.1 update row", "드라이브 홈 1.1.1 업데이트", cur(f).title);
        // 1.0.2, the standalone 1.0.3 (os widened, same app), 1.0.4 and the betas 1.0.99.1-1.0.99.7 are updated to 1.1.0, not reported as unsupported.
        for (String v : new String[]{"1.0.2", "1.0.3", "1.0.4", "1.0.99.1", "1.0.99.2", "1.0.99.3", "1.0.99.4", "1.0.99.5", "1.0.99.6", "1.0.99.7", "1.0.99.8", "1.0.99.10", "1.0.99.12", "1.0.5", "1.0.6", "1.0.7", "1.0.8"}) {
            f = unit("1.17.1", "hmgapi", "1.1.0", Plan.HOTSPOT, Plan.HOTSPOT_VER, Plan.CARPLAY, Plan.CARPLAY_VER, Plan.HOME, v);
            eq("home " + v + " updates", "드라이브 홈 " + v + " → 1.1.1", Plan.updates(f));
            eq("home " + v + " update row", "드라이브 홈 1.1.1 업데이트", cur(f).title);
        }
        // beta6 (Claude, 2026-12-01): LAN AP 1.0.1 updates in place to 1.1.0-beta.3 (fast start); beta.3 installed is current
        f = unit("1.17.1", "hmgapi", "1.1.0", Plan.HOTSPOT, "1.0.1", Plan.CARPLAY, Plan.CARPLAY_VER, Plan.HOME, Plan.HOME_VER);
        eq("LAN AP 1.0.1 listed", "DL3 Wireless LAN AP 1.0.1 → 1.1.1", Plan.updates(f));
        eq("LAN AP 1.0.1 update row", "DL3 Wireless LAN AP 1.1.1 업데이트", cur(f).title);
        eq("LAN AP 1.0.1 update says from what and why", true, cur(f).guide.contains("현재 버전 1.0.1에서 1.1.1 버전으로")
                && cur(f).guide.contains("더 빨리 연결"));
        f.pkgs.put(Plan.HOTSPOT, Plan.HOTSPOT_VER);
        eq("LAN AP beta3 installed: nothing to update", null, Plan.updates(f));
        eq("LAN AP beta3 installed: row done", Plan.Kind.DONE, Plan.screen(f).steps.get(0).kind);
        // beta7 (Claude, 2026-12-01): LAN AP beta.1 and beta.2 update in place to beta.3
        for (String[] v : new String[][]{{"1.0.99.1", "1.1.0-beta.1", "우선순위"}, {"1.0.99.2", "1.1.0-beta.2", "NEMESIS 1.17.1 이상에서만"}, {"1.0.99.3", "1.1.0-beta.3", "반복 조회"}}) {
            f.pkgs.put(Plan.HOTSPOT, v[0]);
            eq("LAN AP " + v[1] + " listed", "DL3 Wireless LAN AP " + v[1] + " → 1.1.1", Plan.updates(f));
            eq("LAN AP " + v[1] + " update row", "DL3 Wireless LAN AP 1.1.1 업데이트", cur(f).title);
            eq("LAN AP " + v[1] + " update says why", true, cur(f).guide.contains(v[2]));
        }
        for (String v : new String[]{"1.0.2", "1.5.16"}) {
            f.pkgs.put(Plan.HOTSPOT, v);
            eq("LAN AP " + v + " under the new name: unsupported", Plan.Kind.BLOCKED, Plan.screen(f).steps.get(0).kind);
            eq("LAN AP " + v + " under the new name: not listed", null, Plan.updates(f));
        }
        // CarPlay 1.0.1 and 1.0.2 (hmgapi@>=1.0.99.10, the same signer) are updated in place to CarPlay + AA.
        for (String v : new String[]{"1.0.2", "1.0.1"}) {
            f = unit("1.17.1", "hmgapi", "1.1.0", Plan.HOTSPOT, Plan.HOTSPOT_VER, Plan.CARPLAY, v, Plan.HOME, Plan.HOME_VER);
            f.carplayName = Plan.CARPLAY_NAME_102;
            f.carplayDepends = Plan.HOTSPOT + "@>=1.0.1,hmgapi@>=1.0.99.10,!wireless.projection";
            eq("CarPlay " + v + " update row", "DL3 Wireless CarPlay + AA 1.1.0 업데이트", cur(f).title);
            eq("CarPlay " + v + " update button", "DL3 Wireless CarPlay + AA 업데이트", cur(f).button);
            eq("CarPlay " + v + " update says from what", true, cur(f).guide.contains("현재 버전 " + v + "에서 1.1.0 버전으로"));
            eq("CarPlay " + v + " listed", "DL3 Wireless CarPlay " + v + " → DL3 Wireless CarPlay + AA 1.1.0", Plan.updates(f));
        }
        // beta3-beta5 (Claude, 2026-11-30): beta2's, beta3's and beta4's CarPlay + AA (1.0.99.2-1.0.99.4) update in place to beta6 (beta7's Suite), on both ways
        for (String[] v : new String[][]{{"1.0.99.2", "1.1.0-beta.2"}, {"1.0.99.3", "1.1.0-beta.3"}, {"1.0.99.4", "1.1.0-beta.4"}}) {
            Plan.Facts b = unit("1.17.1", "hmgapi", "1.1.0", Plan.HOTSPOT, Plan.HOTSPOT_VER, Plan.CARPLAY, v[0], Plan.HOME, Plan.HOME_VER);
            b.carplayName = Plan.CARPLAY_NAME;
            b.carplayDepends = "hmgapi@>=1.0.99.10,!hmgapi.dl3-stock-ap-aa";
            eq(v[1] + " CarPlay + AA update row", "DL3 Wireless CarPlay + AA 1.1.0 업데이트", cur(b).title);
            eq(v[1] + " CarPlay + AA update says from what", true, cur(b).guide.contains("현재 버전 " + v[1] + "에서 1.1.0 버전으로"));
            eq(v[1] + " CarPlay + AA update says why (TBT phrases)", true, cur(b).guide.contains("고가도로"));
            eq(v[1] + " CarPlay + AA update says the speed setting goes only from beta4", "1.0.99.4".equals(v[0]), cur(b).guide.contains("계기판 속도 시험 설정은 빠집니다"));
            eq(v[1] + " CarPlay + AA update mentions AA ramps only from beta2", "1.0.99.2".equals(v[0]), cur(b).guide.contains("Android Auto"));
            eq(v[1] + " CarPlay + AA listed", "DL3 Wireless CarPlay + AA " + v[1] + " → 1.1.0", Plan.updates(b));
            b.carplayDepends = "!hmgapi.dl3-stock-ap-aa";
            eq(v[1] + " without the HMG-API floor: not this package's update", null, Plan.updates(b));
            b.carplayDepends = "hmgapi@>=1.0.99.10,!hmgapi.dl3-stock-ap-aa";
            b.pkgs.put(Plan.CARPLAY, Plan.CARPLAY_VER);
            eq("beta6 CarPlay + AA installed: nothing to update", null, Plan.updates(b));
            eq("beta6 CarPlay + AA installed: row done", Plan.Kind.DONE, Plan.first(b).steps.get(1).kind);
        }
        f.pkgs.put(Plan.HOME, "1.0.2");
        f.hotspotName = Plan.OLD_HOTSPOT;
        f.pkgs.put(Plan.HOTSPOT, "1.5.16");
        eq("three updates", "DL3 Wireless LAN AP 1.5.16 → 1.1.1\nDL3 Wireless CarPlay 1.0.1 → DL3 Wireless CarPlay + AA 1.1.0\n드라이브 홈 1.0.2 → 1.1.1", Plan.updates(f));
        f = unit("1.17.1", "hmgapi", "1.1.0", Plan.HOTSPOT, Plan.HOTSPOT_VER, Plan.CARPLAY, "1.0.1", Plan.HOME, Plan.HOME_VER);
        f.carplayName = Plan.OLD_CARPLAY;
        eq("1.0.1 under another name: not updated", null, Plan.updates(f));
        eq("fresh unit: nothing to update", null, Plan.updates(unit("1.17.1", "hmgapi", "1.1.0")));
        // beta7 (Claude, 2026-12-01): beta5's CarPlay + AA updates in place to beta6, only the NEMESIS condition is new
        f = unit("1.17.1", "hmgapi", "1.1.0", Plan.HOTSPOT, Plan.HOTSPOT_VER, Plan.CARPLAY, "1.0.99.5", Plan.HOME, Plan.HOME_VER);
        f.carplayName = Plan.CARPLAY_NAME;
        f.carplayDepends = "hmgapi@>=1.0.99.10,!hmgapi.dl3-stock-ap-aa";
        eq("beta5 CarPlay + AA listed", "DL3 Wireless CarPlay + AA 1.1.0-beta.5 → 1.1.0", Plan.updates(f));
        eq("beta5 CarPlay + AA update row", "DL3 Wireless CarPlay + AA 1.1.0 업데이트", cur(f).title);
        eq("beta5 CarPlay + AA update says why", true, cur(f).guide.contains("NEMESIS 1.17.1 이상에서만") && cur(f).guide.contains(Plan.RESUME) && !cur(f).guide.contains("고가도로"));
        // beta9 (Claude, 2026-12-01): beta6's CarPlay + AA (also as HMG-API's 1.0.98.6 listing) updates in place to beta7
        f.pkgs.put(Plan.CARPLAY, "1.0.99.6");
        eq("beta6 CarPlay + AA listed", "DL3 Wireless CarPlay + AA 1.1.0-beta.6 → 1.1.0", Plan.updates(f));
        eq("beta6 CarPlay + AA update row", "DL3 Wireless CarPlay + AA 1.1.0 업데이트", cur(f).title);
        eq("beta6 CarPlay + AA update says why", true, cur(f).guide.contains(Plan.RESUME) && !cur(f).guide.contains("NEMESIS 1.17.1 이상에서만"));
        sy.pkgs.put(Plan.CARPLAY, Plan.installedVersion(sy, Plan.CARPLAY, 0, synced.replace("1.0.98.7", "1.0.98.6")));
        eq("HMG-API listing of beta6: update", "DL3 Wireless CarPlay + AA 1.1.0-beta.6 → 1.1.0", Plan.updates(sy));

        // the first screen: requirements and a start button, nothing marked, nothing run
        Plan.Screen st = Plan.first(unit("1.17.1", "hmgapi", "1.0.99.8"));
        eq("first: rc8 has no start", Plan.Kind.BLOCKED, st.current.kind);
        notice("prerequisites", st.current);
        st = Plan.first(unit("1.17.1", "hmgapi", "1.1.0"));
        eq("first: start button", Plan.A_START, st.current.action);
        eq("AP label", "DL3 Wireless LAN AP 1.1.1", st.steps.get(0).title);
        eq("CarPlay label", "DL3 Wireless CarPlay + AA 1.1.0", st.steps.get(1).title);
        eq("Drive Home label", "드라이브 홈 1.1.1", st.steps.get(2).title);
        notice("before installation", st.current);
        for (int i = 0; i < 3; i++) notice("package " + i, st.steps.get(i));
        eq("first: says what the unit has", true, st.current.guide.contains("HMG-API 1.1.0 / NEMESIS 1.17.1"));
        eq("first: no row marked", 0, count(st));
        eq("first: installation USB can be removed", true, st.current.guide.contains("설치 USB를 빼 주세요"));
        eq("first screen: unplug the dongle", true, st.current.guide.contains("AX900mini가 꽂혀 있으면 뽑아 주세요."));
        eq("first screen: no premature plug", false, st.current.guide.contains("AX900mini를 꽂아 주세요."));
        for (int i = 0; i < 3; i++) disconnectedDuringInstall("package " + i, st.steps.get(i));


        eq("numbered continuation with version intact", "9. 순서.\n   버전 1.0.99.10.\n10. 다음.\n    설명.",
                Plan.numbered(9, "순서.\n버전 1.0.99.10.", "다음.\n설명."));

        // copy stays free of template tells: no middle-dot joins, no arrows in steps
        for (Plan.Step s : Plan.screen(unit("1.16.9", "hmgapi", "1.0.99.8")).steps) {
            eq("no middle dot: " + s.title, -1, (s.title + s.guide).indexOf('·'));
            eq("no arrow: " + s.title, -1, (s.title + s.guide).indexOf('→'));
        }

        stockAp();
        packageSelection();

        System.out.println("PlanCheck: " + ok + " ok, " + bad + " failed");
        if (bad > 0) System.exit(1);
    }

    private static void packageSelection() {
        Plan.Facts f = unit("1.17.1", Plan.HMGAPI, "1.1.0", Plan.HOTSPOT, Plan.HOTSPOT_VER,
                Plan.CARPLAY, "9.9", Plan.HOME, "1.0.8");
        eq("unknown CP remains blocked", Plan.Kind.BLOCKED, cur(f).kind);
        for (String mode : new String[]{null, Plan.A_START}) {
            Plan.Screen selected = Plan.view(f, mode, Plan.HOME);
            eq("Home can update past unknown CP", Plan.A_INSTALL, selected.current.action);
            eq("only Home is the target", Plan.HOME, selected.current.pkg);
            eq("Home status includes installed version", true, selected.current.guide.contains("현재 버전 1.0.8"));
            eq("only selected Home is marked", 1, count(selected));
            eq("selection has no automatic second action", null, selected.altAction);
        }
        eq("selected unknown CP cannot update", Plan.A_NONE, Plan.view(f, Plan.A_START, Plan.CARPLAY).current.action);
        eq("Back restores automatic blocked step", Plan.CARPLAY, Plan.view(f, Plan.A_START, null).current.pkg);
        f.pkgs.put(Plan.HOTSPOT, "9.9");
        eq("Home independent of unsupported AP too", Plan.A_INSTALL, Plan.view(f, null, Plan.HOME).current.action);
        f.pkgs.put(Plan.HOME, "9.9");
        eq("unsupported Home cannot be overwritten", Plan.A_NONE, Plan.view(f, null, Plan.HOME).current.action);
        f.pkgs.put(Plan.HOME, Plan.HOME_VER);
        Plan.Screen done = Plan.view(f, null, Plan.HOME);
        eq("installed Home selectable", Plan.Kind.DONE, done.current.kind);
        eq("installed Home status has version", true, done.current.guide.contains("현재 버전 1.1.1"));
        eq("installed Home not reinstalled", Plan.A_NONE, done.current.action);
        eq("installed Home selection visible", 1, count(done));
        f.rebootFor = Plan.A_INSTALL;
        eq("Home-only update can finish with restart", Plan.A_REBOOT, Plan.view(f, null, Plan.HOME).current.action);
        f.queueUnknown = true;
        eq("unknown queue blocks selected restart", Plan.A_REFRESH, Plan.view(f, null, Plan.HOME).current.action);
        f.queueUnknown = false;
        f.queueBusy = true;
        eq("busy queue blocks any selection", Plan.Kind.BUSY, Plan.view(f, null, Plan.HOME).current.kind);
        f.queueBusy = false;
        f.queueFailed = "12 " + Plan.CARPLAY;
        eq("failed queue does not bypass recovery", Plan.A_RETRY, Plan.view(f, Plan.A_START, Plan.HOME).current.action);
        f.queueFailed = null;
        f.pkgs.put(Plan.HOME, "1.0.8");
        f.nemesis = "1.16.9";
        eq("Home still requires NEMESIS minimum", Plan.Kind.BLOCKED, Plan.view(f, null, Plan.HOME).current.kind);
        f.nemesis = "1.17.1";
        f.pkgs.put(Plan.HMGAPI, "1.0.99.8");
        eq("Suite prerequisite preserved", Plan.Kind.BLOCKED, Plan.view(f, null, Plan.HOME).current.kind);
        f.pkgs = null;
        eq("unreadable registry blocks selection", Plan.A_REFRESH, Plan.view(f, null, Plan.HOME).current.action);

        f = unit("1.17.1", Plan.HMGAPI, "1.1.0");
        Plan.Step preparation = Plan.view(f, null, Plan.HOTSPOT).current;
        eq("selecting AP does not bypass preparation", Plan.A_START, preparation.action);
        eq("AP selection keeps unplug instruction", true, preparation.guide.contains("AX900mini가 꽂혀 있으면 뽑아 주세요."));
        eq("AP selection keeps Hooks on instruction", true, preparation.guide.contains("‘Hooks on’"));
        eq("CarPlay cannot skip AP install", Plan.A_NONE, Plan.view(f, Plan.A_START, Plan.CARPLAY).current.action);
        eq("network cannot skip packages", Plan.A_NONE, Plan.view(f, Plan.A_START, Plan.FIREWALL).current.action);
        eq("Home is independent on fresh install", Plan.A_INSTALL, Plan.view(f, Plan.A_START, Plan.HOME).current.action);
        f.wifiPath = Plan.PATH_STOCK;
        f.wifi = Plan.WIFI_SEEN;
        preparation = Plan.view(f, null, Plan.STOCK).current;
        eq("stock AP selection keeps preparation", Plan.A_START, preparation.action);
        eq("stock AP preparation has no dongle demand", false, preparation.guide.contains("AX900mini가 꽂혀 있으면"));
        eq("Home independent on stock AP path", Plan.A_INSTALL, Plan.view(f, Plan.A_START, Plan.HOME).current.action);
        eq("stock AP chosen by stable package key", Plan.STOCK, Plan.view(f, Plan.A_START, Plan.STOCK).current.pkg);
        f.wifiPath = null;
        eq("selecting choice preserves Wi-Fi options", Plan.A_DONGLE, Plan.view(f, null, Plan.CHOOSE).altAction);

        f = unit("1.17.1", Plan.HMGAPI, "1.1.0", Plan.HOTSPOT, Plan.HOTSPOT_VER,
                Plan.CARPLAY, Plan.CARPLAY_VER, Plan.HOME, Plan.HOME_VER);
        f.allowNetwork = true;
        eq("AP cannot be removed before CarPlay", Plan.A_NONE, Plan.view(f, Plan.A_REMOVE, Plan.HOTSPOT).current.action);
        eq("Home removal keeps order", Plan.A_NONE, Plan.view(f, Plan.A_REMOVE, Plan.HOME).current.action);
        eq("current removal allowed", Plan.A_UNINSTALL, Plan.view(f, Plan.A_REMOVE, Plan.CARPLAY).current.action);
        f.queueFailed = "12 " + Plan.HOME;
        eq("failed queue recovery takes priority", Plan.A_RETRY, Plan.view(f, Plan.A_START, Plan.HOME).current.action);
        f.queueFailed = null;
        f.allowNetwork = false;
        eq("network selection cannot skip start", Plan.A_START, Plan.view(f, null, Plan.FIREWALL).current.action);
        eq("network allowed after start", Plan.A_NETWORK, Plan.view(f, Plan.A_START, Plan.FIREWALL).current.action);
        f = unit("1.17.1", Plan.HMGAPI, "1.1.0", Plan.STOCK, Plan.STOCK_VER);
        f.stockName = Plan.STOCK_NAME;
        Plan.Step off = Plan.view(f, null, Plan.STOCK).current;
        eq("AP switch removal cannot skip preparation", Plan.A_START, off.action);
        eq("AP switch keeps unplug instruction", true, off.guide.contains("AX900mini가 꽂혀 있으면 뽑아 주세요."));
        eq("AP switch removal allowed after start", Plan.A_UNINSTALL, Plan.view(f, Plan.A_START, Plan.STOCK).current.action);
    }
}
