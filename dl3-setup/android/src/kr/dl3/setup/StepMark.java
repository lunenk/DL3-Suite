package kr.dl3.setup;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

/** The state mark in front of a step: drawn, so it needs no glyph from the system font. */
final class StepMark extends View {
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG),
            ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float dp;
    private Plan.Kind kind = Plan.Kind.TODO;
    private boolean current;
    private int number;

    StepMark(Context c, Typeface face) {
        super(c);
        dp = c.getResources().getDisplayMetrics().density;
        ring.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(2 * dp);
        ink.setStrokeWidth(2.5f * dp);
        ink.setStrokeCap(Paint.Cap.ROUND);
        ink.setStrokeJoin(Paint.Join.ROUND);
        ink.setTextAlign(Paint.Align.CENTER);
        ink.setTypeface(face);
        ink.setTextSize(15 * c.getResources().getDisplayMetrics().scaledDensity);
    }

    void set(int number, Plan.Kind kind, boolean current) {
        this.number = number;
        this.kind = kind;
        this.current = current;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) - 2 * dp;
        if (kind == Plan.Kind.DONE) {
            fill.setColor(Ui.DONE);
            canvas.drawCircle(cx, cy, r, fill);
            ink.setColor(Ui.GROUND);
            ink.setStyle(Paint.Style.STROKE);
            path.reset();
            path.moveTo(cx - r * 0.42f, cy + r * 0.02f);
            path.lineTo(cx - r * 0.1f, cy + r * 0.34f);
            path.lineTo(cx + r * 0.45f, cy - r * 0.3f);
            canvas.drawPath(path, ink);
            return;
        }
        int color = kind == Plan.Kind.BLOCKED ? Ui.ATTENTION : current ? Ui.ACCENT : Ui.MUTED_LINE;
        if (current) {
            fill.setColor(color);
            canvas.drawCircle(cx, cy, r, fill);
        } else {
            ring.setColor(color);
            canvas.drawCircle(cx, cy, r, ring);
        }
        ink.setStyle(Paint.Style.FILL);
        ink.setColor(current ? Ui.GROUND : Ui.MUTED);
        if (kind == Plan.Kind.BLOCKED) {
            // an exclamation mark: a stroke and a dot
            ink.setStyle(Paint.Style.STROKE);
            ink.setColor(current ? Ui.GROUND : Ui.ATTENTION);
            canvas.drawLine(cx, cy - r * 0.42f, cx, cy + r * 0.12f, ink);
            canvas.drawPoint(cx, cy + r * 0.42f, ink);
            return;
        }
        Paint.FontMetrics m = ink.getFontMetrics();
        canvas.drawText(Integer.toString(number), cx, cy - (m.ascent + m.descent) / 2, ink);
    }
}
