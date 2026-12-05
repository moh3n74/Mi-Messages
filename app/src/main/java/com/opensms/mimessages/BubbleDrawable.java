package com.opensms.mimessages;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Message bubble: a soft rounded rectangle (20dp). Inside a run of consecutive messages from the
 * same side the corners facing the neighbour get a smaller radius; the run ends in a small tail corner.
 */
public class BubbleDrawable extends Drawable {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float radius, small;
    private boolean end, joinTop, joinBottom, dashed;
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public BubbleDrawable(Context c, int color) {
        radius = Ui.dp(c, 20);
        small = Ui.dp(c, 6);
        p.setColor(color);
    }

    /** Kept for layout code shared with older versions: Xiaomi bubbles have no tail. */
    public static int tailWidth(Context c) { return 0; }

    /**
     * @param end        bubble sits on the end side (outgoing)
     * @param joinTop    previous bubble is from the same side and close in time
     * @param joinBottom next bubble is from the same side and close in time
     */
    public BubbleDrawable set(int color, boolean end, boolean joinTop, boolean joinBottom, boolean dashed) {
        p.setColor(color);
        this.end = end;
        this.joinTop = joinTop;
        this.joinBottom = joinBottom;
        this.dashed = dashed;
        if (dashed) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(radius / 9f);
            p.setPathEffect(new DashPathEffect(new float[]{radius / 3f, radius / 4f}, 0));
        } else {
            p.setStyle(Paint.Style.FILL);
            p.setPathEffect(null);
        }
        invalidateSelf();
        return this;
    }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        rect.set(b);
        if (dashed) rect.inset(p.getStrokeWidth(), p.getStrokeWidth());
        float r = Math.min(radius, rect.height() / 2f);
        float s = Math.min(small, r);
        // The "end" side is right in LTR; the caller passes end already resolved to the physical side.
        float tl = r, tr = r, br = r, bl = r;
        // Corners facing a neighbour in the same run shrink; the last bubble of a run keeps a small
        // "tail" corner at its outer bottom (v1.5), so a run reads as one block anchored to its side.
        if (end) { if (joinTop) tr = s; br = s; }
        else { if (joinTop) tl = s; bl = s; }
        if (dashed) { if (end) br = r; else bl = r; }
        path.reset();
        path.addRoundRect(rect, new float[]{tl, tl, tr, tr, br, br, bl, bl}, Path.Direction.CW);
        c.drawPath(path, p);
    }

    @Override public void setAlpha(int a) { p.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
