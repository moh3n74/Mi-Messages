package com.opensms.mimessages;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Simple stroked vector icons drawn in code (HyperOS-like line icons). */
public class Icon extends Drawable {
    public static final int COMPOSE = 1, FILTER = 2, SEARCH = 3, PLUS = 4, ARROW_UP = 5, CHEVRON_LEFT = 6,
            CHEVRON_RIGHT = 7, BELL_SLASH = 8, PHONE = 9, INFO = 10, TRASH = 11, CHECK = 12, CAMERA = 13,
            BUBBLE = 14, CLOSE = 15, PIN = 16, CLOCK = 17, PERSON = 18, SHARE = 19, BLOCK = 20, DOTS = 21,
            STAR = 22, STAR_FILLED = 23, MORE_V = 24, GALLERY = 25, LOCATION = 26, TEMPLATE = 27, CARD = 28, GEAR = 29,
            SEND = 30, COPY = 31, FORWARD = 32, TEXT_SELECT = 33, BELL = 34, READ = 35, SHIELD = 36, BACK = 37, PALETTE = 38;

    private final int type;
    private final int size;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float stroke;

    public Icon(Context c, int type, int color, int sizeDp) {
        this.type = type;
        this.size = Ui.dp(c, sizeDp);
        this.stroke = Math.max(1.5f, size / 12f);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        setBounds(0, 0, size, size);
    }

    @Override public int getIntrinsicWidth() { return size; }
    @Override public int getIntrinsicHeight() { return size; }

    @Override
    public void draw(Canvas c) {
        Rect b = getBounds();
        float s = Math.min(b.width(), b.height());
        float ox = b.left + (b.width() - s) / 2f, oy = b.top + (b.height() - s) / 2f;
        c.save();
        c.translate(ox, oy);
        float u = s / 24f; // design on a 24 grid
        Path path = new Path();
        p.setStyle(Paint.Style.STROKE);
        switch (type) {
            case COMPOSE:
                path.moveTo(13 * u, 4 * u); path.lineTo(6 * u, 4 * u);
                path.quadTo(3.5f * u, 4 * u, 3.5f * u, 6.5f * u); path.lineTo(3.5f * u, 18 * u);
                path.quadTo(3.5f * u, 20.5f * u, 6 * u, 20.5f * u); path.lineTo(17.5f * u, 20.5f * u);
                path.quadTo(20 * u, 20.5f * u, 20 * u, 18 * u); path.lineTo(20 * u, 11 * u);
                c.drawPath(path, p);
                c.drawLine(10 * u, 14 * u, 20.5f * u, 3.5f * u, p);
                c.drawLine(9.3f * u, 14.7f * u, 9 * u, 15 * u, p);
                break;
            case FILTER:
                c.drawCircle(12 * u, 12 * u, 10 * u, p);
                c.drawLine(7 * u, 9 * u, 17 * u, 9 * u, p);
                c.drawLine(8.8f * u, 12.5f * u, 15.2f * u, 12.5f * u, p);
                c.drawLine(10.6f * u, 16 * u, 13.4f * u, 16 * u, p);
                break;
            case SEARCH:
                c.drawCircle(10.5f * u, 10.5f * u, 6.5f * u, p);
                c.drawLine(15.3f * u, 15.3f * u, 20.5f * u, 20.5f * u, p);
                break;
            case PLUS:
                c.drawLine(12 * u, 5 * u, 12 * u, 19 * u, p);
                c.drawLine(5 * u, 12 * u, 19 * u, 12 * u, p);
                break;
            case ARROW_UP:
                p.setStrokeWidth(stroke * 1.4f);
                c.drawLine(12 * u, 19 * u, 12 * u, 5.5f * u, p);
                path.moveTo(6 * u, 11 * u); path.lineTo(12 * u, 5 * u); path.lineTo(18 * u, 11 * u);
                c.drawPath(path, p);
                p.setStrokeWidth(stroke);
                break;
            case CHEVRON_LEFT:
                p.setStrokeWidth(stroke * 1.3f);
                path.moveTo(15 * u, 3.5f * u); path.lineTo(6.5f * u, 12 * u); path.lineTo(15 * u, 20.5f * u);
                c.drawPath(path, p);
                p.setStrokeWidth(stroke);
                break;
            case CHEVRON_RIGHT:
                path.moveTo(9 * u, 5 * u); path.lineTo(16 * u, 12 * u); path.lineTo(9 * u, 19 * u);
                c.drawPath(path, p);
                break;
            case BELL_SLASH:
                path.moveTo(5 * u, 17 * u); path.lineTo(19 * u, 17 * u);
                path.moveTo(6.5f * u, 17 * u); path.lineTo(6.5f * u, 11 * u);
                path.cubicTo(6.5f * u, 4 * u, 17.5f * u, 4 * u, 17.5f * u, 11 * u);
                path.lineTo(17.5f * u, 17 * u);
                c.drawPath(path, p);
                c.drawLine(10 * u, 20 * u, 14 * u, 20 * u, p);
                c.drawLine(4 * u, 4 * u, 20 * u, 20 * u, p);
                break;
            case PHONE:
                p.setStyle(Paint.Style.FILL);
                path.moveTo(6.6f * u, 3 * u);
                path.lineTo(9.6f * u, 3.4f * u); path.lineTo(10.6f * u, 7.8f * u); path.lineTo(8.6f * u, 9.6f * u);
                path.cubicTo(9.8f * u, 12 * u, 12 * u, 14.2f * u, 14.4f * u, 15.4f * u);
                path.lineTo(16.2f * u, 13.4f * u); path.lineTo(20.6f * u, 14.4f * u); path.lineTo(21 * u, 17.4f * u);
                path.cubicTo(21 * u, 19.6f * u, 19.6f * u, 21 * u, 17.6f * u, 21 * u);
                path.cubicTo(9.6f * u, 20.4f * u, 3.6f * u, 14.4f * u, 3 * u, 6.4f * u);
                path.cubicTo(3 * u, 4.4f * u, 4.4f * u, 3 * u, 6.6f * u, 3 * u);
                path.close();
                c.drawPath(path, p);
                break;
            case INFO:
                c.drawCircle(12 * u, 12 * u, 9.5f * u, p);
                c.drawLine(12 * u, 11 * u, 12 * u, 17 * u, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(12 * u, 7.6f * u, 1.2f * u, p);
                break;
            case TRASH:
                c.drawLine(4 * u, 6 * u, 20 * u, 6 * u, p);
                path.moveTo(9 * u, 6 * u); path.lineTo(9 * u, 3.5f * u); path.lineTo(15 * u, 3.5f * u); path.lineTo(15 * u, 6 * u);
                path.moveTo(6 * u, 6 * u); path.lineTo(7 * u, 20.5f * u); path.lineTo(17 * u, 20.5f * u); path.lineTo(18 * u, 6 * u);
                c.drawPath(path, p);
                c.drawLine(10 * u, 10 * u, 10 * u, 17 * u, p);
                c.drawLine(14 * u, 10 * u, 14 * u, 17 * u, p);
                break;
            case CHECK:
                p.setStrokeWidth(stroke * 1.3f);
                path.moveTo(5 * u, 12.5f * u); path.lineTo(10 * u, 17.5f * u); path.lineTo(19 * u, 7 * u);
                c.drawPath(path, p);
                p.setStrokeWidth(stroke);
                break;
            case CAMERA:
                c.drawRoundRect(new RectF(2.5f * u, 7 * u, 21.5f * u, 20 * u), 3 * u, 3 * u, p);
                path.moveTo(8 * u, 7 * u); path.lineTo(9.5f * u, 4 * u); path.lineTo(14.5f * u, 4 * u); path.lineTo(16 * u, 7 * u);
                c.drawPath(path, p);
                c.drawCircle(12 * u, 13.5f * u, 3.8f * u, p);
                break;
            case BUBBLE:
                c.drawOval(new RectF(3 * u, 4 * u, 21 * u, 18 * u), p);
                path.moveTo(7 * u, 16 * u); path.lineTo(5 * u, 21 * u); path.lineTo(10.5f * u, 17.8f * u);
                c.drawPath(path, p);
                break;
            case CLOSE:
                c.drawLine(6 * u, 6 * u, 18 * u, 18 * u, p);
                c.drawLine(18 * u, 6 * u, 6 * u, 18 * u, p);
                break;
            case PIN:
                path.moveTo(9 * u, 3.5f * u); path.lineTo(15 * u, 3.5f * u); path.lineTo(14 * u, 9.5f * u);
                path.lineTo(17.5f * u, 13.5f * u); path.lineTo(6.5f * u, 13.5f * u); path.lineTo(10 * u, 9.5f * u); path.close();
                c.drawPath(path, p);
                c.drawLine(12 * u, 13.5f * u, 12 * u, 21 * u, p);
                break;
            case CLOCK:
                c.drawCircle(12 * u, 12 * u, 9.5f * u, p);
                path.moveTo(12 * u, 6.5f * u); path.lineTo(12 * u, 12 * u); path.lineTo(16 * u, 14 * u);
                c.drawPath(path, p);
                break;
            case PERSON:
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(12 * u, 8 * u, 4.5f * u, p);
                c.drawArc(new RectF(3.5f * u, 14 * u, 20.5f * u, 30 * u), 180, 180, true, p);
                break;
            case SHARE:
                path.moveTo(8 * u, 9 * u); path.lineTo(5 * u, 9 * u); path.lineTo(5 * u, 21 * u);
                path.lineTo(19 * u, 21 * u); path.lineTo(19 * u, 9 * u); path.lineTo(16 * u, 9 * u);
                c.drawPath(path, p);
                c.drawLine(12 * u, 3 * u, 12 * u, 14 * u, p);
                Path a = new Path();
                a.moveTo(8 * u, 7 * u); a.lineTo(12 * u, 3 * u); a.lineTo(16 * u, 7 * u);
                c.drawPath(a, p);
                break;
            case BLOCK:
                c.drawCircle(12 * u, 12 * u, 9 * u, p);
                c.drawLine(5.6f * u, 18.4f * u, 18.4f * u, 5.6f * u, p);
                break;
            case STAR:
            case STAR_FILLED: {
                if (type == STAR_FILLED) p.setStyle(Paint.Style.FILL_AND_STROKE);
                for (int i = 0; i < 10; i++) {
                    double ang = Math.PI / 2 + i * Math.PI / 5;
                    float rr = (i % 2 == 0 ? 9.5f : 4.2f) * u;
                    float x = 12 * u + (float) (rr * Math.cos(ang)) * -1f, y = 12.8f * u - (float) (rr * Math.sin(ang));
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                c.drawPath(path, p);
                break;
            }
            case MORE_V:
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(12 * u, 5.5f * u, 1.9f * u, p);
                c.drawCircle(12 * u, 12 * u, 1.9f * u, p);
                c.drawCircle(12 * u, 18.5f * u, 1.9f * u, p);
                break;
            case GALLERY:
                c.drawRoundRect(new RectF(3 * u, 4.5f * u, 21 * u, 19.5f * u), 3 * u, 3 * u, p);
                c.drawCircle(8.5f * u, 9.5f * u, 1.7f * u, p);
                path.moveTo(3.5f * u, 17 * u); path.lineTo(9 * u, 12.5f * u); path.lineTo(13 * u, 16 * u);
                path.lineTo(16 * u, 13.5f * u); path.lineTo(20.5f * u, 17.5f * u);
                c.drawPath(path, p);
                break;
            case LOCATION:
                path.moveTo(12 * u, 21.5f * u);
                path.cubicTo(6 * u, 15 * u, 4.5f * u, 12 * u, 4.5f * u, 9.5f * u);
                path.cubicTo(4.5f * u, 5.3f * u, 7.8f * u, 2.5f * u, 12 * u, 2.5f * u);
                path.cubicTo(16.2f * u, 2.5f * u, 19.5f * u, 5.3f * u, 19.5f * u, 9.5f * u);
                path.cubicTo(19.5f * u, 12 * u, 18 * u, 15 * u, 12 * u, 21.5f * u);
                path.close();
                c.drawPath(path, p);
                c.drawCircle(12 * u, 9.5f * u, 2.7f * u, p);
                break;
            case TEMPLATE:
                c.drawRoundRect(new RectF(3.5f * u, 3.5f * u, 20.5f * u, 20.5f * u), 3.5f * u, 3.5f * u, p);
                c.drawLine(7.5f * u, 9 * u, 16.5f * u, 9 * u, p);
                c.drawLine(7.5f * u, 12.5f * u, 16.5f * u, 12.5f * u, p);
                c.drawLine(7.5f * u, 16 * u, 12.5f * u, 16 * u, p);
                break;
            case CARD:
                c.drawRoundRect(new RectF(2.5f * u, 5 * u, 21.5f * u, 19 * u), 3 * u, 3 * u, p);
                c.drawCircle(8.5f * u, 10.5f * u, 2.2f * u, p);
                path.moveTo(5 * u, 16.5f * u); path.quadTo(8.5f * u, 12.5f * u, 12 * u, 16.5f * u);
                c.drawPath(path, p);
                c.drawLine(14.5f * u, 10 * u, 18.5f * u, 10 * u, p);
                c.drawLine(14.5f * u, 14 * u, 18.5f * u, 14 * u, p);
                break;
            case GEAR:
                c.drawCircle(12 * u, 12 * u, 3.2f * u, p);
                for (int i = 0; i < 8; i++) {
                    double ang = i * Math.PI / 4;
                    c.drawLine(12 * u + (float) (6.2f * u * Math.cos(ang)), 12 * u + (float) (6.2f * u * Math.sin(ang)),
                            12 * u + (float) (8.8f * u * Math.cos(ang)), 12 * u + (float) (8.8f * u * Math.sin(ang)), p);
                }
                c.drawCircle(12 * u, 12 * u, 6.2f * u, p);
                break;
            case SEND:
                p.setStyle(Paint.Style.FILL);
                path.moveTo(3 * u, 4 * u); path.lineTo(21.5f * u, 12 * u); path.lineTo(3 * u, 20 * u);
                path.lineTo(5.5f * u, 12.8f * u); path.lineTo(13 * u, 12 * u); path.lineTo(5.5f * u, 11.2f * u); path.close();
                c.drawPath(path, p);
                break;
            case COPY:
                c.drawRoundRect(new RectF(8 * u, 8 * u, 20.5f * u, 20.5f * u), 2.5f * u, 2.5f * u, p);
                path.moveTo(16 * u, 5 * u); path.lineTo(16 * u, 4.5f * u); path.quadTo(16 * u, 3.5f * u, 15 * u, 3.5f * u);
                path.lineTo(5 * u, 3.5f * u); path.quadTo(3.5f * u, 3.5f * u, 3.5f * u, 5 * u); path.lineTo(3.5f * u, 15 * u);
                path.quadTo(3.5f * u, 16 * u, 4.5f * u, 16 * u); path.lineTo(5 * u, 16 * u);
                c.drawPath(path, p);
                break;
            case FORWARD:
                path.moveTo(13 * u, 5 * u); path.lineTo(20 * u, 11.5f * u); path.lineTo(13 * u, 18 * u);
                path.moveTo(20 * u, 11.5f * u); path.lineTo(10 * u, 11.5f * u);
                path.quadTo(4 * u, 11.5f * u, 4 * u, 18 * u); path.lineTo(4 * u, 19.5f * u);
                c.drawPath(path, p);
                break;
            case TEXT_SELECT:
                c.drawLine(5 * u, 6 * u, 19 * u, 6 * u, p);
                c.drawLine(12 * u, 6 * u, 12 * u, 19 * u, p);
                c.drawLine(9 * u, 19 * u, 15 * u, 19 * u, p);
                break;
            case BELL:
                path.moveTo(5 * u, 17 * u); path.lineTo(19 * u, 17 * u);
                path.moveTo(6.5f * u, 17 * u); path.lineTo(6.5f * u, 11 * u);
                path.cubicTo(6.5f * u, 4 * u, 17.5f * u, 4 * u, 17.5f * u, 11 * u);
                path.lineTo(17.5f * u, 17 * u);
                c.drawPath(path, p);
                c.drawLine(10 * u, 20 * u, 14 * u, 20 * u, p);
                break;
            case READ:
                path.moveTo(3.5f * u, 10 * u); path.lineTo(12 * u, 4 * u); path.lineTo(20.5f * u, 10 * u);
                path.lineTo(20.5f * u, 20 * u); path.lineTo(3.5f * u, 20 * u); path.close();
                path.moveTo(3.5f * u, 10 * u); path.lineTo(12 * u, 15 * u); path.lineTo(20.5f * u, 10 * u);
                c.drawPath(path, p);
                break;
            case SHIELD:
                path.moveTo(12 * u, 2.5f * u); path.lineTo(20 * u, 5.5f * u); path.lineTo(20 * u, 11 * u);
                path.cubicTo(20 * u, 16 * u, 16.5f * u, 19.5f * u, 12 * u, 21.5f * u);
                path.cubicTo(7.5f * u, 19.5f * u, 4 * u, 16 * u, 4 * u, 11 * u);
                path.lineTo(4 * u, 5.5f * u); path.close();
                c.drawPath(path, p);
                break;
            case BACK:
                p.setStrokeWidth(stroke * 1.2f);
                path.moveTo(11 * u, 5 * u); path.lineTo(4 * u, 12 * u); path.lineTo(11 * u, 19 * u);
                path.moveTo(4.5f * u, 12 * u); path.lineTo(20 * u, 12 * u);
                c.drawPath(path, p);
                p.setStrokeWidth(stroke);
                break;
            case PALETTE:
                // painter's palette: open ring with a thumb notch and three paint dots
                path.addArc(new RectF(3 * u, 3 * u, 21 * u, 21 * u), 60, 280);
                path.quadTo(16 * u, 13 * u, 14.5f * u, 15.5f * u);
                path.quadTo(13.5f * u, 18 * u, 16.5f * u, 19.8f * u);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(8 * u, 10 * u, 1.5f * u, p);
                c.drawCircle(12 * u, 7.5f * u, 1.5f * u, p);
                c.drawCircle(8.5f * u, 15 * u, 1.5f * u, p);
                p.setStyle(Paint.Style.STROKE);
                break;
            case DOTS:
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(5.5f * u, 12 * u, 1.8f * u, p);
                c.drawCircle(12 * u, 12 * u, 1.8f * u, p);
                c.drawCircle(18.5f * u, 12 * u, 1.8f * u, p);
                break;
        }
        c.restore();
    }

    @Override public void setAlpha(int alpha) { p.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
