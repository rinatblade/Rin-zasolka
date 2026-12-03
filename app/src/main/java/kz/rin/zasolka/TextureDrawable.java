package kz.rin.zasolka;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import java.util.Random;

/**
 * Фактурный фон, который рисуется программно: карбон, шлифованная сталь,
 * гранит, кожа, лён. Плитка 128x128 повторяется по всему экрану,
 * сверху лёгкая виньетка.
 */
public class TextureDrawable extends Drawable {

    public static final int CARBON = 0;
    public static final int STEEL = 1;
    public static final int GRANITE = 2;
    public static final int LEATHER = 3;
    public static final int LINEN = 4;

    private static final int TILE = 128;

    private final Paint fill = new Paint();
    private final Paint vignette = new Paint();
    private int lastW = -1;
    private int lastH = -1;

    public TextureDrawable(int type, int base) {
        Bitmap tile = makeTile(type, base);
        fill.setShader(new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.width() <= 0 || b.height() <= 0) {
            return;
        }
        canvas.drawRect(b, fill);
        if (b.width() != lastW || b.height() != lastH) {
            lastW = b.width();
            lastH = b.height();
            float r = (float) Math.hypot(b.width(), b.height()) / 1.5f;
            vignette.setShader(new RadialGradient(
                    b.exactCenterX(), b.exactCenterY(), r,
                    new int[]{0x00000000, 0x00000000, 0xB8000000},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP));
        }
        canvas.drawRect(b, vignette);
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }

    // ---------------------------------------------------------------- плитки

    private static Bitmap makeTile(int type, int base) {
        Bitmap bm = Bitmap.createBitmap(TILE, TILE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bm);
        c.drawColor(base);
        Random r = new Random(7000 + type);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        switch (type) {
            case CARBON:
                carbon(c, p);
                break;
            case STEEL:
                steel(c, p, r);
                break;
            case GRANITE:
                granite(c, p, r);
                break;
            case LEATHER:
                leather(c, p, r);
                break;
            default:
                linen(c, p, r);
                break;
        }
        return bm;
    }

    /** Плетение карбона: клетки 8x8 с чередующимся направлением блика. */
    private static void carbon(Canvas c, Paint p) {
        int cell = 8;
        for (int y = 0; y < TILE; y += cell) {
            for (int x = 0; x < TILE; x += cell) {
                boolean vertical = (((x / cell) + (y / cell)) % 2) == 0;
                LinearGradient g;
                if (vertical) {
                    g = new LinearGradient(x, y, x, y + cell, 0x34FFFFFF, 0x44000000, Shader.TileMode.CLAMP);
                } else {
                    g = new LinearGradient(x, y, x + cell, y, 0x26FFFFFF, 0x44000000, Shader.TileMode.CLAMP);
                }
                p.setShader(g);
                c.drawRect(x + 0.5f, y + 0.5f, x + cell - 0.5f, y + cell - 0.5f, p);
            }
        }
        p.setShader(null);
    }

    /** Шлифованная сталь: тонкие горизонтальные риски. */
    private static void steel(Canvas c, Paint p, Random r) {
        for (int y = 0; y < TILE; y++) {
            int a = r.nextInt(30);
            if (r.nextBoolean()) {
                p.setColor(Color.argb(a, 255, 255, 255));
            } else {
                p.setColor(Color.argb(a + 6, 0, 0, 0));
            }
            c.drawRect(0, y, TILE, y + 1, p);
        }
        for (int i = 0; i < 360; i++) {
            int y = r.nextInt(TILE);
            int x0 = r.nextInt(TILE);
            int len = 10 + r.nextInt(70);
            int a = 10 + r.nextInt(36);
            if (r.nextBoolean()) {
                p.setColor(Color.argb(a, 255, 255, 255));
            } else {
                p.setColor(Color.argb(a, 0, 0, 0));
            }
            c.drawRect(x0, y, Math.min(TILE, x0 + len), y + 1, p);
            if (x0 + len > TILE) {
                c.drawRect(0, y, x0 + len - TILE, y + 1, p);
            }
        }
    }

    /** Гранит: мелкая крапинка. */
    private static void granite(Canvas c, Paint p, Random r) {
        for (int i = 0; i < 2600; i++) {
            int x = r.nextInt(TILE);
            int y = r.nextInt(TILE);
            int k = r.nextInt(4);
            int a;
            if (k == 0) {
                a = 40 + r.nextInt(55);
                p.setColor(Color.argb(a, 255, 255, 255));
            } else if (k == 1) {
                a = 60 + r.nextInt(70);
                p.setColor(Color.argb(a, 0, 0, 0));
            } else if (k == 2) {
                a = 40 + r.nextInt(40);
                p.setColor(Color.argb(a, 150, 150, 155));
            } else {
                a = 30 + r.nextInt(40);
                p.setColor(Color.argb(a, 90, 90, 95));
            }
            int sz = r.nextInt(5) == 0 ? 2 : 1;
            c.drawRect(x, y, x + sz, y + sz, p);
        }
    }

    /** Кожа: мелкие "поры" со светом и тенью. */
    private static void leather(Canvas c, Paint p, Random r) {
        for (int i = 0; i < 430; i++) {
            float x = r.nextFloat() * TILE;
            float y = r.nextFloat() * TILE;
            float rad = 2.4f + r.nextFloat() * 2.6f;
            for (int dx = -TILE; dx <= TILE; dx += TILE) {
                for (int dy = -TILE; dy <= TILE; dy += TILE) {
                    float cx = x + dx;
                    float cy = y + dy;
                    if (cx < -8 || cx > TILE + 8 || cy < -8 || cy > TILE + 8) {
                        continue;
                    }
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(Color.argb(24, 255, 235, 210));
                    c.drawCircle(cx - 0.7f, cy - 0.7f, rad, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1f);
                    p.setColor(Color.argb(105, 0, 0, 0));
                    c.drawCircle(cx, cy, rad, p);
                }
            }
        }
        p.setStyle(Paint.Style.FILL);
    }

    /** Лён: сетка нитей. */
    private static void linen(Canvas c, Paint p, Random r) {
        for (int y = 0; y < TILE; y += 2) {
            int a = 10 + r.nextInt(34);
            p.setColor(r.nextBoolean() ? Color.argb(a, 255, 255, 255) : Color.argb(a, 0, 0, 0));
            c.drawRect(0, y, TILE, y + 1, p);
        }
        for (int x = 0; x < TILE; x += 2) {
            int a = 10 + r.nextInt(34);
            p.setColor(r.nextBoolean() ? Color.argb(a, 255, 255, 255) : Color.argb(a, 0, 0, 0));
            c.drawRect(x, 0, x + 1, TILE, p);
        }
    }
}
