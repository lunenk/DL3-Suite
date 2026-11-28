package kr.dl3.setup;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.widget.ScrollView;

/**
 * The guide's scroll view with a scroll bar you can see in a car: a 6dp track and a solid thumb that
 * stay on screen while the guide runs past the bottom, and nothing when it fits.
 * KitKat has no API to restyle the stock bar (thin, and it fades away), so this one is drawn here.
 * Claude (Anthropic), 2026-11-28, finishing the change ChatGPT started.
 */
final class GuideScroll extends ScrollView {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), thumb = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float width, inset, minThumb;

    GuideScroll(Context c) {
        super(c);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        width = Ui.dp(c, 6);
        inset = Ui.dp(c, 2);
        minThumb = Ui.dp(c, 48);
        track.setColor(Ui.MUTED_LINE & 0x66FFFFFF);
        thumb.setColor(Ui.MUTED);
    }

    /** True when the guide is longer than the view, so the bar is showing. */
    boolean overflows() {
        View child = getChildCount() > 0 ? getChildAt(0) : null;
        return child != null && child.getHeight() > getHeight();
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (!overflows()) return;
        float view = getHeight(), content = getChildAt(0).getHeight(), top = getScrollY();   // canvas is in scrolled coordinates
        float left = getWidth() - width, radius = width / 2, span = view - 2 * inset;
        r.set(left, top + inset, left + width, top + inset + span);
        canvas.drawRoundRect(r, radius, radius, track);
        float th = Math.max(minThumb, span * view / content);
        float pos = (span - th) * getScrollY() / (content - view);
        r.set(left, top + inset + pos, left + width, top + inset + pos + th);
        canvas.drawRoundRect(r, radius, radius, thumb);
    }
}
