package kr.dl3.setup;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.LeadingMarginSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.TextView;

/** Design tokens (DESIGN.md) and the two button kinds. */
final class Ui {
    // Night cabin palette from the Drive Home "Blue Horizon" world
    static final int GROUND = 0xFF0E1726;      // screen
    static final int RAIL = 0xFF13213A;        // step list panel, one tonal level up
    static final int TEXT = 0xFFE4EBF4;
    static final int MUTED = 0xFFA3B3C8;       // secondary text, tinted from the ground's hue (7.9:1 on GROUND)
    static final int MUTED_LINE = 0xFF5B6E88;  // rings of steps not reached yet
    static final int ACCENT = 0xFF9CC8FF;      // the primary action and the current step only
    static final int ACCENT_DOWN = 0xFF7FB2F0;
    static final int DONE = 0xFF7FCFAA;
    static final int ATTENTION = 0xFFEDBC6A;   // a step that waits on the owner (Drive Home's AP yellow)

    // type scale, ratio about 1.2, in sp
    static final float BODY = 20, STEP = 20, TITLE = 28, HEAD = 24, NOTE = 17, LOG = 15;

    static Typeface regular, semibold;

    static void fonts(Context c) {
        if (regular != null) return;
        try {
            regular = Typeface.createFromAsset(c.getAssets(), "Pretendard-Regular.otf");
            semibold = Typeface.createFromAsset(c.getAssets(), "Pretendard-SemiBold.otf");
        } catch (RuntimeException e) {
            regular = Typeface.DEFAULT;
            semibold = Typeface.DEFAULT_BOLD;
        }
    }

    /** The app's Pretendard in a system dialog too: title, message and buttons (the stock font may lack Hangul). */
    static void fonts(android.app.AlertDialog d) {
        int title = d.getContext().getResources().getIdentifier("alertTitle", "id", "android");
        android.view.View t = title == 0 ? null : d.findViewById(title);
        if (t instanceof TextView) ((TextView) t).setTypeface(semibold);
        android.view.View m = d.findViewById(android.R.id.message);
        if (m instanceof TextView) ((TextView) m).setTypeface(regular);
        for (int which : new int[]{android.app.AlertDialog.BUTTON_POSITIVE, android.app.AlertDialog.BUTTON_NEGATIVE}) {
            Button b = d.getButton(which);
            if (b != null) b.setTypeface(semibold);
        }
    }

    static float dp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    static TextView text(Context c, float sp, int color, Typeface face) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setIncludeFontPadding(false);
        return t;
    }

    /** Align wrapped lines and follow-up sentences with the text after the step number. */
    static void setGuide(TextView view, String guide) {
        SpannableStringBuilder text = new SpannableStringBuilder();
        int indent = 0;
        for (String line : guide.split("\n")) {
            int start = text.length();
            int first = 0;
            if (line.startsWith(" ")) {
                line = line.trim();
                first = indent;
            } else {
                int prefix = line.indexOf(". ") + 2;
                indent = prefix > 1 && Character.isDigit(line.charAt(0))
                        ? (int) Math.ceil(view.getPaint().measureText(line, 0, prefix)) : 0;
            }
            text.append(line).append('\n');
            if (indent > 0) text.setSpan(new LeadingMarginSpan.Standard(first, indent), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (text.length() > 0) text.delete(text.length() - 1, text.length());
        view.setText(text);
    }

    /** Filled: the one action of the screen. Outlined: a way out (open another app). */
    static Button button(Context c, boolean filled) {
        Button b = new Button(c);
        b.setAllCaps(false);
        b.setTypeface(semibold);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, BODY);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight((int) dp(c, 64));
        b.setMinimumHeight((int) dp(c, 64));
        b.setPadding((int) dp(c, 28), 0, (int) dp(c, 28), 0);
        style(c, b, filled);
        return b;
    }

    /** The colours of button(); the choice of the first screen shows both of its answers filled (user request, 2026-11-29). */
    static void style(Context c, Button b, boolean filled) {
        b.setTextColor(new android.content.res.ColorStateList(
                new int[][]{{-android.R.attr.state_enabled}, {}},
                new int[]{filled ? 0x990E1726 : 0x66E4EBF4, filled ? GROUND : TEXT}));
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{-android.R.attr.state_enabled}, shape(c, filled ? 0x669CC8FF : 0, 0x335B6E88));
        bg.addState(new int[]{android.R.attr.state_pressed}, shape(c, filled ? ACCENT_DOWN : 0x225B6E88, filled ? 0 : MUTED));
        bg.addState(new int[]{android.R.attr.state_focused}, shape(c, filled ? ACCENT : 0, TEXT));
        bg.addState(new int[]{}, shape(c, filled ? ACCENT : 0, filled ? 0 : MUTED_LINE));
        b.setBackground(bg);
    }

    static StateListDrawable rowBackground(Context c, boolean selected) {
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed}, shape(c, 0x335B6E88, 0));
        bg.addState(new int[]{android.R.attr.state_focused}, shape(c, 0x225B6E88, ACCENT));
        bg.addState(new int[]{}, shape(c, selected ? 0x225B6E88 : 0, 0));
        return bg;
    }

    private static GradientDrawable shape(Context c, int fill, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(c, 12));
        d.setColor(fill);
        if (stroke != 0) d.setStroke((int) dp(c, 2), stroke);
        return d;
    }
}
