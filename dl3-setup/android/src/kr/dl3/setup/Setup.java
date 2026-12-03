package kr.dl3.setup;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * DL3 통합 설치: one screen, the steps on the left and the current one on the right.
 * Every press reads the head unit again, so the screen picks up where it left off after a restart.
 * Claude (Anthropic), 2026-11-28.
 */
public class Setup extends Activity {
    private static final String SETTINGS = "/data/hmgapi/settings/hmgapi.json";
    private static final String HMGAPID = "/system/bin/hmgapid";
    // the built-in Wi-Fi as HMG-API's SystemCheck reads it (Stock AP + AA beta1, Claude, 2026-11-29)
    private static final String SDIO = "/sys/bus/sdio/devices", CHIP_SEEN = "/data/hmgapi/public/wifi-chip";
    private static final String[] DRIVER = {"/system/wifi/bcmdhd.ko", "/system/wifi/fw_bcmdhd.bin",
            "/system/etc/permissions/com.hkmc.software.wifi.module.xml"};
    private static final String HOTSPOT_FEATURE = "/system/etc/permissions/com.hkmc.software.wifihotspot.xml";

    private final Handler main = new Handler();
    // A recreated Activity must wait for the previous instance's NEMESIS command.
    private static final ExecutorService work = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private LinearLayout list;
    private TextView title, guide, log;
    private ProgressBar spinner;
    private Button primary, secondary, back, close;
    private int primaryMax = -1;
    private boolean secondaryFilled;
    private GuideScroll guideScroll;
    private ScrollView logBox;
    private Plan.Facts facts;
    private Plan.Step current;
    private List<Plan.Step> shownSteps;   // the list last shown, kept while NEMESIS works (the busy screen has none)
    private boolean running, reading, resumed;
    private String mode;   // null: the first screen; A_START: installing; A_REMOVE: removing (chosen since the app opened)
    private String selected;   // package ID (or a non-package step's title), never its position in the list

    private final Runnable poll = new Runnable() {
        public void run() {
            refresh(null);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Ui.fonts(this);
        prefs = getSharedPreferences("setup", MODE_PRIVATE);
        String path = getIntent().getStringExtra("wifi_path");   // tests/screens.sh picks the first branch
        if (path != null) prefs.edit().putString("wifi_path", path).commit();
        setContentView(layout());
        if (getIntent().getBooleanExtra("started", false)) mode = Plan.A_START;   // tests/screens.sh skips the first screen
        if (getIntent().getBooleanExtra("removing", false)) mode = Plan.A_REMOVE;
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        refresh(null);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        main.removeCallbacks(poll);
    }

    // ---- layout: 1280×456 landscape, also 800×480 ----

    private View layout() {
        int pad = (int) Ui.dp(this, 28);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setBackgroundColor(Ui.GROUND);

        LinearLayout rail = new LinearLayout(this);
        rail.setOrientation(LinearLayout.VERTICAL);
        rail.setBackgroundColor(Ui.RAIL);
        rail.setPadding(pad, pad, pad, pad);
        TextView name = Ui.text(this, Ui.HEAD, Ui.TEXT, Ui.semibold);
        name.setText("DL3 통합 설치");
        rail.addView(name);
        TextView park = Ui.text(this, Ui.NOTE, Ui.MUTED, Ui.regular);
        park.setText("안전한 곳에 주차한 뒤 진행해 주세요");
        park.setPadding(0, (int) Ui.dp(this, 8), 0, (int) Ui.dp(this, 20));
        rail.addView(park);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView listScroll = new ScrollView(this);
        listScroll.addView(list);
        rail.addView(listScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout navigation = new LinearLayout(this);
        back = Ui.button(this, false);
        back.setText("뒤로");
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { onBackPressed(); }
        });
        close = Ui.button(this, false);
        close.setText("닫기");
        close.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { if (!running) finish(); }
        });
        navigation.addView(back, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1);
        cp.leftMargin = (int) Ui.dp(this, 12);
        navigation.addView(close, cp);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = (int) Ui.dp(this, 16);
        rail.addView(navigation, np);
        root.addView(rail, new LinearLayout.LayoutParams(0, -1, 0.4f));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding((int) Ui.dp(this, 40), pad, (int) Ui.dp(this, 40), pad);
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        title = Ui.text(this, Ui.TITLE, Ui.TEXT, Ui.semibold);
        title.setText("설치 상태 확인");
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        spinner = new ProgressBar(this);
        spinner.setIndeterminate(true);
        int s = (int) Ui.dp(this, 28);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(s, s);
        sp.leftMargin = (int) Ui.dp(this, 16);
        head.addView(spinner, sp);
        panel.addView(head);

        guide = Ui.text(this, Ui.BODY, Ui.TEXT, Ui.regular);
        guide.setLineSpacing(0, 1.25f);
        guide.setMaxEms(30);   // about 60 Korean characters a line
        guide.setPadding(0, 0, (int) Ui.dp(this, 24), 0);   // room for the scroll bar
        guideScroll = new GuideScroll(this);
        guideScroll.addView(guide);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, 0, 1);
        gp.topMargin = (int) Ui.dp(this, 16);
        panel.addView(guideScroll, gp);

        log = Ui.text(this, Ui.LOG, Ui.MUTED, Typeface.MONOSPACE);   // command output: code, so monospace
        log.setLineSpacing(0, 1.2f);
        logBox = new ScrollView(this);
        logBox.addView(log);
        logBox.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, (int) Ui.dp(this, 96));
        lp.topMargin = (int) Ui.dp(this, 12);
        panel.addView(logBox, lp);

        // The second button keeps its full label; a long first label wraps instead.
        LinearLayout buttons = new LinearLayout(this) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                int room = View.MeasureSpec.getSize(widthSpec), max = Integer.MAX_VALUE;
                if (secondary.getVisibility() != View.GONE && room > 0) {
                    secondary.measure(View.MeasureSpec.makeMeasureSpec(room, View.MeasureSpec.AT_MOST),
                            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
                    int margin = ((LinearLayout.LayoutParams) secondary.getLayoutParams()).leftMargin;
                    max = Math.max(room / 2, room - secondary.getMeasuredWidth() - margin);
                }
                if (max != primaryMax) primary.setMaxWidth(primaryMax = max); // setMaxWidth relayouts, so only on change
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        buttons.setGravity(Gravity.CENTER_VERTICAL);
        primary = Ui.button(this, true);
        secondary = Ui.button(this, false);
        primary.setVisibility(View.GONE);
        secondary.setVisibility(View.GONE);
        buttons.addView(primary, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
        bp.leftMargin = (int) Ui.dp(this, 16);
        buttons.addView(secondary, bp);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = (int) Ui.dp(this, 20);
        panel.addView(buttons, bl);
        root.addView(panel, new LinearLayout.LayoutParams(0, -1, 0.6f));
        return root;
    }

    private void show(Plan.Screen screen, String output) {
        list.removeAllViews();
        // While a queue job runs the head unit isn't read, so keep the rows from before it (Claude, 1.0.4)
        List<Plan.Step> steps = screen.steps.isEmpty() && screen.current.kind == Plan.Kind.BUSY && shownSteps != null
                ? shownSteps : screen.steps;
        shownSteps = steps.isEmpty() ? shownSteps : steps;
        Plan.Step cur = screen.current;
        for (int i = 0; i < steps.size(); i++) {
            Plan.Step st = steps.get(i);
            list.addView(row(i + 1, st, Plan.isAt(st, cur)));
        }
        boolean changedStep = current == null || current.kind != cur.kind
                || !current.title.equals(cur.title) || !current.action.equals(cur.action);
        if (changedStep || !current.guide.equals(cur.guide)) Ui.setGuide(guide, cur.guide);
        if (changedStep) guideScroll.scrollTo(0, 0);
        current = cur;
        title.setText(cur.title);
        spinner.setVisibility(cur.kind == Plan.Kind.BUSY || running ? View.VISIBLE : View.GONE);
        if (output != null) {
            log.setText(output.trim());
            logBox.setVisibility(output.trim().length() > 0 ? View.VISIBLE : View.GONE);
        }
        setButton(primary, cur.button, cur.action);
        boolean manager = cur.kind != Plan.Kind.BUSY && !Plan.A_REFRESH.equals(cur.action) && !Plan.A_MANAGER.equals(cur.action)
                && !Plan.A_START.equals(cur.action) && cur.kind != Plan.Kind.DONE;
        // the first branch: two answers of equal weight, so both buttons look the same
        boolean choice = Plan.CHOOSE.equals(cur.title) && screen.altLabel != null;
        if (choice != secondaryFilled) Ui.style(this, secondary, secondaryFilled = choice);
        if (screen.altLabel != null) setButton(secondary, screen.altLabel, screen.altAction);
        else setButton(secondary, manager ? "NEMESIS 매니저로 돌아가기" : null, Plan.A_MANAGER);
        back.setEnabled(!running);
        close.setEnabled(!running);
        if (cur.kind == Plan.Kind.BUSY && resumed) main.postDelayed(poll, 2000);
    }

    private View row(int n, final Plan.Step st, boolean here) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setMinimumHeight((int) Ui.dp(this, 52));
        StepMark mark = new StepMark(this, Ui.semibold);
        mark.set(n, st.kind, here);
        int m = (int) Ui.dp(this, 32);
        r.addView(mark, new LinearLayout.LayoutParams(m, m));
        TextView t = Ui.text(this, Ui.STEP, st.kind == Plan.Kind.DONE ? Ui.MUTED : Ui.TEXT, here ? Ui.semibold : Ui.regular);
        t.setText(st.title);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, -2, 1);
        tp.leftMargin = (int) Ui.dp(this, 16);
        r.addView(t, tp);
        r.setContentDescription(st.title + (st.kind == Plan.Kind.DONE ? ", 완료" : st.kind == Plan.Kind.BLOCKED ? ", 확인 필요" : ""));
        r.setBackground(Ui.rowBackground(this, here));
        r.setSelected(here);
        r.setFocusable(true);
        r.setEnabled(!running && !reading && facts != null && !facts.queueBusy);
        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (running || reading || facts.queueBusy) return;
                selected = Plan.key(st);
                refresh("");
            }
        });
        return r;
    }

    private void setButton(Button b, String label, final String action) {
        if (label == null) {
            b.setVisibility(View.GONE);
            return;
        }
        b.setVisibility(View.VISIBLE);
        b.setText(label);
        b.setEnabled(!running);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                act(action);
            }
        });
    }

    // ---- reading the head unit ----

    private void refresh(final String output) {
        main.removeCallbacks(poll);
        if (running || reading || isFinishing() || isDestroyed()) return;
        reading = true;
        primary.setEnabled(false);
        secondary.setEnabled(false);
        for (int i = 0; i < list.getChildCount(); i++) list.getChildAt(i).setEnabled(false);
        work.execute(new Runnable() {
            public void run() {
                final Plan.Facts f = read();
                final String out = output != null ? output : f.queueFailed != null ? jobOutput(f.queueFailed) : null;
                main.post(new Runnable() {
                    public void run() {
                        reading = false;
                        if (isFinishing() || isDestroyed()) return;
                        facts = f;
                        show(Plan.view(f, mode, selected), out);
                    }
                });
            }
        });
    }

    private Plan.Facts read() {
        Plan.Facts f = new Plan.Facts();
        Nemesis.Result queue = Nemesis.run("queue", "list");
        Plan.readQueue(f, queue.rc, queue.out);
        if (f.queueBusy && !f.queueUnknown) return f;
        Nemesis.Result v = Nemesis.run("version");
        f.nemesis = v.rc == 0 ? v.out.trim() : null;
        if (f.queueUnknown) {
            // Pre-1.17 releases lack the queue API. Only show how to update NEMESIS.
            if (!Plan.numericVersion(f.nemesis) || Plan.cmp(f.nemesis, "1.17") >= 0) return f;
            f.queueUnknown = false;
        }
        f.pkgs = Nemesis.installedPackages(f);
        String settings = readSettings();
        f.allowNetwork = allowNetwork(settings, Plan.CARPLAY_MOD);
        f.allowStock = allowNetwork(settings, Plan.OLD_STOCK_MOD);
        f.wifi = builtInWifi();
        f.wifiModule = sdioModule();
        f.wifiOn = new File(HOTSPOT_FEATURE).exists();
        f.uptime = SystemClock.elapsedRealtime() / 1000L;
        f.wifiPath = prefs.getString("wifi_path", null);
        // beta1's Stock AP + AA comes off first: remember the built-in way past that step
        if (f.wifiPath == null && f.pkgs.containsKey(Plan.OLD_STOCK)) {
            f.wifiPath = Plan.PATH_STOCK;
            prefs.edit().putString("wifi_path", f.wifiPath).commit();
        }
        String why = prefs.getString("reboot_for", null);
        if (why != null && bootId().equals(prefs.getString("reboot_boot", ""))) f.rebootFor = why;
        return f;
    }

    /** hmgapi.json as text, "" when there is none yet, null when it can't be read. */
    private static String readSettings() {
        Nemesis.Result r = Nemesis.root("if [ -f " + SETTINGS + " ]; then cat " + SETTINGS + "; else echo __NONE__; fi");
        if (r.rc != 0) return null;
        return r.out.trim().equals("__NONE__") ? "" : r.out;
    }

    /** Plan.WIFI_SEEN when the chip is on SDIO (or HMG-API saw it), WIFI_UNPOWERED when only its driver is there, else null. */
    private static String builtInWifi() {
        String[] devices = new File(SDIO).list();
        if ((devices != null && devices.length > 0) || new File(CHIP_SEEN).exists()) return Plan.WIFI_SEEN;
        for (String file : DRIVER) if (!new File(file).exists()) return null;
        return Plan.WIFI_UNPOWERED;
    }

    /** The first Wi-Fi function on SDIO as "<vendor>:<device>" (02d0 is Broadcom), or null. */
    private static String sdioModule() {
        String[] devices = new File(SDIO).list();
        if (devices == null || devices.length == 0) return null;
        java.util.Arrays.sort(devices);
        String vendor = line(SDIO + "/" + devices[0] + "/vendor"), device = line(SDIO + "/" + devices[0] + "/device");
        if (vendor == null || device == null) return devices[0];
        return vendor.replaceFirst("^0x", "") + ":" + device.replaceFirst("^0x", "");
    }

    private static String line(String path) {
        try {
            java.io.BufferedReader in = new java.io.BufferedReader(new java.io.FileReader(path));
            String l = in.readLine();
            in.close();
            return l == null ? null : l.trim();
        } catch (Exception e) {
            return null;
        }
    }

    private static Boolean allowNetwork(String text, String mod) {
        if (text == null) return null;
        if (text.trim().length() == 0) return Boolean.FALSE;
        try {
            JSONObject o = new JSONObject(text);
            JSONObject ov = o.optJSONObject("overrides");
            JSONArray a = ov == null ? null : ov.optJSONArray("allow_network");
            if (a != null) for (int i = 0; i < a.length(); i++) if (mod.equals(a.optString(i))) return Boolean.TRUE;
            return Boolean.FALSE;
        } catch (Exception e) {
            return null;
        }
    }

    private static String jobOutput(String failed) {
        String seq = failed.split(" ")[0];
        String out = Nemesis.root("cat /data/nemesis/queue/" + String.format("%08d", Integer.parseInt(seq)) + ".out").out;
        return out.length() > 2400 ? out.substring(out.length() - 2400) : out;
    }

    private static String bootId() {
        try {
            FileInputStream in = new FileInputStream("/proc/sys/kernel/random/boot_id");
            byte[] b = new byte[64];
            int n = in.read(b);
            in.close();
            return n > 0 ? new String(b, 0, n, "US-ASCII").trim() : "";
        } catch (Exception e) {
            return "";
        }
    }

    private void owesReboot(String why) {
        prefs.edit().putString("reboot_for", why).putString("reboot_boot", bootId()).apply();
    }

    // ---- actions ----

    private void act(String action) {
        if (running || reading) return;
        if (Plan.A_REFRESH.equals(action)) {
            refresh(null);
            return;
        }
        if (Plan.A_START.equals(action)) {
            mode = Plan.A_START;
            selected = null;
            refresh(null);
            return;
        }
        // which Wi-Fi this car uses: only the saved choice changes here, the next screen does the rest
        if (Plan.A_DONGLE.equals(action) || Plan.A_NOCHIP.equals(action) || Plan.A_STOCK.equals(action)) {
            SharedPreferences.Editor e = prefs.edit();
            e.putString("wifi_path", Plan.A_STOCK.equals(action) ? Plan.PATH_STOCK
                    : Plan.A_DONGLE.equals(action) ? Plan.PATH_DONGLE : Plan.PATH_NOCHIP);
            e.commit();
            if (mode == null) mode = Plan.A_START;
            selected = null;
            refresh(null);
            return;
        }
        if (Plan.A_REMOVE.equals(action)) {
            String message = Plan.numbered(1, "‘제거 시작’을 눌러 주세요.\n무선 CarPlay와 Android Auto, USB 핫스팟, 드라이브 홈과 CarPlay 연결 설정을 제거할 수 있습니다.\nHMG-API와 NEMESIS는 계속 사용할 수 있습니다.");
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle("설치한 기능을 제거할까요?")
                    .setMessage(message)
                    .setPositiveButton("제거 시작", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            mode = Plan.A_REMOVE;
                            selected = null;
                            refresh(null);
                        }
                    })
                    .setNegativeButton("취소", null)
                    .show();
            Ui.fonts(dialog);
            Ui.setGuide((TextView) dialog.findViewById(android.R.id.message), message);
            return;
        }
        if (Plan.A_MANAGER.equals(action)) {
            Intent i = new Intent(Intent.ACTION_MAIN).setClassName("com.nemesis.manager", "com.nemesis.manager.MainActivity");
            try {
                startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e) {
                refresh("NEMESIS 매니저를 열 수 없습니다.\n1. 앱 목록에서 NEMESIS 매니저를 열어 주세요.\n" + e.getMessage());
            }
            return;
        }
        if (Plan.A_REBOOT.equals(action)) {
            String parked = "차가 안전한 곳에 주차돼 있는지 확인해 주세요.";
            String restart = "‘다시 시작’을 눌러 주세요.\n화면과 소리가 잠시 꺼집니다.";
            String message = Plan.A_REMOVE.equals(mode) ? Plan.numbered(1, parked, restart)
                    : Plan.numbered(1, parked, Plan.UNPLUGGED, restart);
            AlertDialog dialog = new AlertDialog.Builder(this)
                    .setTitle("내비게이션을 다시 시작할까요?")
                    .setMessage(message)
                    .setPositiveButton("다시 시작", new DialogInterface.OnClickListener() {
                        public void onClick(DialogInterface d, int w) {
                            background(Plan.A_REBOOT);
                        }
                    })
                    .setNegativeButton("취소", null)
                    .show();
            Ui.fonts(dialog);
            Ui.setGuide((TextView) dialog.findViewById(android.R.id.message), message);
            return;
        }
        background(action);
    }

    private void background(final String action) {
        if (running || reading) return;
        final Plan.Step step = current;
        final String selectedMode = mode;
        final String selectedRow = selected;
        final String failedJob = facts.queueFailed;
        running = true;
        spinner.setVisibility(View.VISIBLE);
        primary.setEnabled(false);
        secondary.setEnabled(false);
        back.setEnabled(false);
        close.setEnabled(false);
        for (int i = 0; i < list.getChildCount(); i++) list.getChildAt(i).setEnabled(false);
        work.execute(new Runnable() {
            public void run() {
                final String out = perform(action, step, selectedMode, selectedRow, failedJob);
                main.post(new Runnable() {
                    public void run() {
                        running = false;
                        refresh(out);
                    }
                });
            }
        });
    }

    /** Runs on the work thread; returns what goes in the log. */
    private String perform(String action, Plan.Step step, String selectedMode, String selectedRow, String failedJob) {
        Plan.Facts f = read();
        Plan.Step next = Plan.view(f, selectedMode == null ? Plan.A_START : selectedMode, selectedRow).current;
        if (!action.equals(next.action) || !step.guide.equals(next.guide)
                || (step.pkg != null && !step.pkg.equals(next.pkg))
                || (Plan.A_RETRY.equals(action) && !f.queueFailed.equals(failedJob))) {
            return "설치 상태가 바뀌었습니다. 현재 단계를 다시 확인해 주세요.";
        }
        if (Plan.A_INSTALL.equals(action)) {
            Nemesis.Result r = Nemesis.run("queue", "add", Nemesis.PAYLOAD + step.pkg + ".zip");
            if (r.rc == 0) owesReboot(Plan.A_INSTALL);
            return r.out;
        }
        if (Plan.A_UNINSTALL.equals(action)) {
            Nemesis.Result r = Nemesis.run("queue", "uninstall", step.pkg);
            if (r.rc == 0) owesReboot(Plan.A_UNINSTALL);
            return r.out;
        }
        if (Plan.A_UNNETWORK.equals(action)) return setNetwork(null);
        if (Plan.A_NETWORK.equals(action)) return setNetwork(Plan.networkMod(f));
        if (Plan.A_RETRY.equals(action) && f.queueFailed != null)
            return Nemesis.run("queue", "delete", f.queueFailed.split(" ")[0]).out;
        if (Plan.A_REBOOT.equals(action)) {
            prefs.edit().remove("reboot_for").apply();
            return Nemesis.run("reboot", "dl3-setup").out;
        }
        return null;
    }

    /** Puts this car's mod in overrides.allow_network (null: neither), taking out the other of our two, keeping everything else, then Apply changes. */
    private String setNetwork(String mod) {
        boolean on = mod != null;
        String text = readSettings();
        if (text == null) return "HMG-API 설정을 불러올 수 없습니다.\n1. HMG-API 앱에서 설정을 확인해 주세요.";
        try {
            JSONObject o = text.trim().length() == 0 ? new JSONObject() : new JSONObject(text);
            JSONObject ov = o.optJSONObject("overrides");
            if (ov == null) {
                ov = new JSONObject();
                o.put("overrides", ov);
            }
            JSONArray a = ov.optJSONArray("allow_network");
            if (a == null) {
                a = new JSONArray();
                ov.put("allow_network", a);
            }
            JSONArray b = new JSONArray();
            for (int i = 0; i < a.length(); i++) {
                String id = a.optString(i);
                if (!Plan.CARPLAY_MOD.equals(id) && !Plan.OLD_STOCK_MOD.equals(id)) b.put(a.get(i));
            }
            if (on) b.put(mod);
            ov.put("allow_network", b);
            File tmp = new File(getFilesDir(), "hmgapi.json");
            FileOutputStream w = new FileOutputStream(tmp);
            w.write((o.toString(2) + "\n").getBytes("UTF-8"));
            w.close();
            // cat into the existing file keeps its owner and mode; a new one gets HMG-API's 0600
            Nemesis.Result c = Nemesis.root("F=" + SETTINGS + "; [ -f $F ] && cp $F $F." + (on ? "dl3-setup.bak" : "dl3-setup-remove.bak") + "; new=; [ -f $F ] || new=1; "
                    + "cat " + tmp.getAbsolutePath() + " > $F && { [ -z \"$new\" ] || chmod 600 $F; }");
            tmp.delete();
            if (c.rc != 0) return "HMG-API 설정을 저장하지 못했습니다.\n" + c.out;
        } catch (Exception e) {
            return "HMG-API 설정을 변경하지 못했습니다.\n1. 아래 오류 내용을 확인해 주세요.\n" + e.getMessage();
        }
        Nemesis.Result r = Nemesis.root(HMGAPID + " ping >/dev/null 2>&1 || " + HMGAPID + " daemon >/dev/null 2>&1; " + HMGAPID + " engine apply");
        owesReboot(on ? Plan.A_NETWORK : Plan.A_UNNETWORK);
        if (r.rc != 0) return "설정을 저장했지만 적용하지 못했습니다.\n1. HMG-API 앱에서 Apply changes를 눌러 주세요.\n" + r.out;
        return r.out;
    }

    @Override
    public void onBackPressed() {
        if (running) return;
        if (selected != null) selected = null;
        else if (mode != null) mode = null;
        else {
            finish();
            return;
        }
        refresh("");
    }

    @Override
    protected void onDestroy() {
        main.removeCallbacks(poll);
        // The process-wide executor also serves a newly created Activity.
        super.onDestroy();
    }
}
