package com.tuxlarped;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/**
 * Векторные иконки для кнопок управления. Все глифы нарисованы в единичном квадрате [-1..1]
 * и масштабируются, поэтому не нужны никакие картинки.
 */
public final class Icons {
    private Icons() {}

    public static final int FIRE = 0;
    public static final int RELOAD = 1;
    public static final int GUN = 2;
    public static final int GRENADE_SWAP = 3;
    public static final int THROW = 4;
    public static final int ROLL = 5;
    public static final int SPRINT = 6;
    public static final int CROUCH = 7;
    public static final int AIM = 8;
    public static final int EXECUTE = 9;
    public static final int USE = 10;
    public static final int CAR = 11;
    public static final int EXIT = 12;
    public static final int GAS = 13;
    public static final int BRAKE = 14;
    public static final int LEFT = 15;
    public static final int RIGHT = 16;
    public static final int HANDBRAKE = 17;
    public static final int SKIP = 18;
    public static final int PAUSE = 19;
    public static final int TOUCH = 20;
    public static final int GAMEPAD = 21;
    public static final int FILM = 22;

    private static final Path P = new Path();
    private static final RectF R = new RectF();

    /**
     * @param s     половина размера глифа в пикселях
     * @param line  кисть-обводка (толщина будет выставлена здесь)
     * @param fill  кисть-заливка
     */
    public static void draw(Canvas c, int id, float cx, float cy, float s, Paint line, Paint fill) {
        float oldWidth = line.getStrokeWidth();
        c.save();
        c.translate(cx, cy);
        c.scale(s, s);
        line.setStrokeWidth(0.16f);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        glyph(c, id, line, fill);
        c.restore();
        line.setStrokeWidth(oldWidth);
    }

    private static void glyph(Canvas c, int id, Paint l, Paint f) {
        switch (id) {
            case FIRE:
                c.drawCircle(0, 0, 0.62f, l);
                c.drawLine(0, -1f, 0, -0.38f, l);
                c.drawLine(0, 0.38f, 0, 1f, l);
                c.drawLine(-1f, 0, -0.38f, 0, l);
                c.drawLine(0.38f, 0, 1f, 0, l);
                c.drawCircle(0, 0, 0.13f, f);
                break;
            case RELOAD:
                R.set(-0.68f, -0.68f, 0.68f, 0.68f);
                P.reset();
                P.arcTo(R, 40f, 280f, true);
                c.drawPath(P, l);
                head(c, 0.52f, -0.44f, 0.64f, 0.77f, 0.42f, l);
                c.drawRect(-0.16f, -0.28f, 0.16f, 0.28f, l);
                break;
            case GUN:
                c.drawRect(-0.95f, -0.42f, 0.8f, 0.0f, l);
                poly(c, l, false, -0.55f, 0f, -0.72f, 0.82f, -0.26f, 0.82f, -0.14f, 0f);
                poly(c, l, false, 0.05f, 0f, 0.05f, 0.26f, 0.36f, 0.26f, 0.36f, 0f);
                c.drawRect(0.55f, -0.62f, 0.78f, -0.42f, f);
                break;
            case GRENADE_SWAP:
                c.drawCircle(-0.3f, 0.2f, 0.5f, l);
                c.drawRect(-0.5f, -0.5f, -0.1f, -0.28f, l);
                c.drawLine(-0.1f, -0.4f, 0.22f, -0.12f, l);
                c.drawLine(0.55f, -0.55f, 0.98f, -0.55f, l);
                head(c, 0.98f, -0.55f, 1f, 0f, 0.3f, l);
                c.drawLine(0.98f, -0.1f, 0.55f, -0.1f, l);
                head(c, 0.55f, -0.1f, -1f, 0f, 0.3f, l);
                break;
            case THROW:
                c.drawCircle(-0.5f, 0.5f, 0.34f, l);
                c.drawRect(-0.62f, 0.05f, -0.38f, 0.2f, l);
                P.reset();
                P.moveTo(-0.2f, 0.22f);
                P.quadTo(0.2f, -1.0f, 0.95f, -0.4f);
                c.drawPath(P, l);
                head(c, 0.95f, -0.4f, 0.75f, 0.6f, 0.34f, l);
                break;
            case ROLL:
                R.set(-0.72f, -0.72f, 0.72f, 0.72f);
                P.reset();
                P.arcTo(R, 100f, 290f, true);
                c.drawPath(P, l);
                head(c, 0.62f, 0.36f, -0.5f, 0.87f, 0.42f, l);
                c.drawCircle(0f, 0.02f, 0.22f, f);
                break;
            case SPRINT:
                poly(c, l, false, -0.85f, -0.62f, -0.25f, 0f, -0.85f, 0.62f);
                poly(c, l, false, -0.05f, -0.62f, 0.55f, 0f, -0.05f, 0.62f);
                c.drawLine(0.75f, -0.4f, 0.98f, -0.4f, l);
                c.drawLine(0.75f, 0.4f, 0.98f, 0.4f, l);
                break;
            case CROUCH:
                c.drawLine(-0.85f, 0.85f, 0.85f, 0.85f, l);
                c.drawLine(0f, -0.85f, 0f, 0.45f, l);
                poly(c, l, false, -0.48f, 0.02f, 0f, 0.5f, 0.48f, 0.02f);
                break;
            case AIM:
                c.drawCircle(0, 0, 0.82f, l);
                c.drawLine(0, -0.82f, 0, -0.14f, l);
                c.drawLine(0, 0.14f, 0, 0.82f, l);
                c.drawLine(-0.82f, 0, -0.14f, 0, l);
                c.drawLine(0.14f, 0, 0.82f, 0, l);
                break;
            case EXECUTE:
                c.drawCircle(0f, -0.15f, 0.66f, l);
                c.drawRect(-0.36f, 0.38f, 0.36f, 0.88f, l);
                c.drawLine(-0.12f, 0.42f, -0.12f, 0.88f, l);
                c.drawLine(0.12f, 0.42f, 0.12f, 0.88f, l);
                c.drawCircle(-0.26f, -0.2f, 0.17f, f);
                c.drawCircle(0.26f, -0.2f, 0.17f, f);
                poly(c, f, true, -0.09f, 0.14f, 0.09f, 0.14f, 0f, 0.0f);
                break;
            case USE:
                poly(c, l, false, 0.15f, -0.82f, 0.82f, -0.82f, 0.82f, 0.82f, 0.15f, 0.82f);
                c.drawLine(-0.9f, 0f, 0.42f, 0f, l);
                head(c, 0.42f, 0f, 1f, 0f, 0.42f, l);
                break;
            case EXIT:
                poly(c, l, false, -0.15f, -0.82f, -0.82f, -0.82f, -0.82f, 0.82f, -0.15f, 0.82f);
                c.drawLine(-0.2f, 0f, 0.9f, 0f, l);
                head(c, 0.9f, 0f, 1f, 0f, 0.42f, l);
                break;
            case CAR:
                poly(c, l, true, -0.95f, 0.38f, -0.95f, -0.04f, -0.6f, -0.1f, -0.35f, -0.56f, 0.45f, -0.56f, 0.7f, -0.1f, 0.95f, 0f, 0.95f, 0.38f);
                c.drawLine(-0.08f, -0.5f, -0.08f, -0.1f, l);
                c.drawCircle(-0.5f, 0.42f, 0.23f, f);
                c.drawCircle(0.5f, 0.42f, 0.23f, f);
                break;
            case GAS:
                poly(c, l, false, -0.72f, 0.12f, 0f, -0.55f, 0.72f, 0.12f);
                poly(c, l, false, -0.72f, 0.8f, 0f, 0.13f, 0.72f, 0.8f);
                break;
            case BRAKE:
                poly(c, l, false, -0.72f, -0.12f, 0f, 0.55f, 0.72f, -0.12f);
                poly(c, l, false, -0.72f, -0.8f, 0f, -0.13f, 0.72f, -0.8f);
                break;
            case LEFT:
                poly(c, l, false, 0.35f, -0.82f, -0.4f, 0f, 0.35f, 0.82f);
                poly(c, l, false, 0.98f, -0.82f, 0.23f, 0f, 0.98f, 0.82f);
                break;
            case RIGHT:
                poly(c, l, false, -0.35f, -0.82f, 0.4f, 0f, -0.35f, 0.82f);
                poly(c, l, false, -0.98f, -0.82f, -0.23f, 0f, -0.98f, 0.82f);
                break;
            case HANDBRAKE:
                c.drawCircle(0, 0, 0.85f, l);
                c.drawLine(0, -0.5f, 0, 0.12f, l);
                c.drawCircle(0, 0.5f, 0.1f, f);
                break;
            case SKIP:
                poly(c, f, true, -0.85f, -0.62f, -0.1f, 0f, -0.85f, 0.62f);
                poly(c, f, true, -0.05f, -0.62f, 0.7f, 0f, -0.05f, 0.62f);
                c.drawLine(0.92f, -0.62f, 0.92f, 0.62f, l);
                break;
            case PAUSE:
                c.drawRect(-0.5f, -0.62f, -0.15f, 0.62f, f);
                c.drawRect(0.15f, -0.62f, 0.5f, 0.62f, f);
                break;
            case TOUCH:
                poly(c, l, true, -0.55f, -0.85f, -0.55f, 0.62f, -0.2f, 0.28f, 0.08f, 0.9f, 0.34f, 0.78f, 0.06f, 0.18f, 0.55f, 0.14f);
                break;
            case GAMEPAD:
                R.set(-0.98f, -0.55f, 0.98f, 0.6f);
                c.drawRoundRect(R, 0.45f, 0.45f, l);
                c.drawLine(-0.6f, -0.02f, -0.18f, -0.02f, l);
                c.drawLine(-0.39f, -0.23f, -0.39f, 0.19f, l);
                c.drawCircle(0.3f, -0.1f, 0.1f, f);
                c.drawCircle(0.58f, 0.12f, 0.1f, f);
                break;
            case FILM:
                c.drawRect(-0.92f, -0.62f, 0.92f, 0.62f, l);
                c.drawLine(-0.56f, -0.62f, -0.56f, 0.62f, l);
                c.drawLine(0.56f, -0.62f, 0.56f, 0.62f, l);
                for (int i = 0; i < 3; i++) {
                    float y = -0.46f + i * 0.34f;
                    c.drawRect(-0.82f, y, -0.66f, y + 0.18f, f);
                    c.drawRect(0.66f, y, 0.82f, y + 0.18f, f);
                }
                poly(c, f, true, -0.14f, -0.26f, 0.26f, 0f, -0.14f, 0.26f);
                break;
            default:
                break;
        }
    }

    private static void poly(Canvas c, Paint p, boolean close, float... pts) {
        P.reset();
        P.moveTo(pts[0], pts[1]);
        for (int i = 2; i + 1 < pts.length; i += 2) P.lineTo(pts[i], pts[i + 1]);
        if (close) P.close();
        c.drawPath(P, p);
    }

    private static void head(Canvas c, float px, float py, float dx, float dy, float size, Paint p) {
        float len = (float)Math.sqrt(dx * dx + dy * dy);
        dx /= len;
        dy /= len;
        float qx = -dy;
        float qy = dx;
        P.reset();
        P.moveTo(px - dx * size + qx * size * 0.8f, py - dy * size + qy * size * 0.8f);
        P.lineTo(px, py);
        P.lineTo(px - dx * size - qx * size * 0.8f, py - dy * size - qy * size * 0.8f);
        c.drawPath(P, p);
    }
}
