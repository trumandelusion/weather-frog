package app.weatherfrog;

import android.content.Context;
import android.graphics.*;
import android.view.View;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Original weather scenes, backed by their condition-specific sky. */
final class Artwork {
    private final Context context;
    private final String[] square, landscape;
    private String current;
    private Bitmap cached;

    Artwork(Context context) {
        this.context = context;
        try {
            square = context.getAssets().list("scenes");
            landscape = context.getAssets().list("landscape");
            Arrays.sort(square);
            Arrays.sort(landscape);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    Bitmap scene(Forecast.Reading reading, boolean wide) {
        String[] files = wide ? landscape : square;
        int type = reading == null ? 0 : reading.type;
        List<String> matches = new ArrayList<>();
        for (String name : files) {
            if (Integer.parseInt(name.substring(0, 2)) != type) continue;
            if (reading != null
                    && reading.temperature < 16
                    && (name.contains("swimming")
                            || name.contains("sunbathing")
                            || name.contains("sunscreen")
                            || name.contains("sandcastle"))) continue;
            matches.add(name);
        }
        // Keep a scene stable across refreshes. A new activity appears every
        // three local hours or immediately when the conditions change.
        int seed =
                reading == null
                        ? 0
                        : (int) reading.time.toLocalDate().toEpochDay() * 11
                                + reading.time.getHour() / 3;
        String file = matches.isEmpty() ? files[0] : matches.get(Math.floorMod(seed, matches.size()));
        if (!file.equals(current)) {
            try (InputStream stream =
                    context.getAssets().open((wide ? "landscape/" : "scenes/") + file)) {
                cached = BitmapFactory.decodeStream(stream);
                current = file;
            } catch (IOException e) {
                return null;
            }
        }
        return cached;
    }

    static void drawScene(Canvas canvas, Paint paint, Bitmap image, float width, float height) {
        if (image == null) return;
        paint.setFilterBitmap(true);
        if (image.getWidth() > image.getHeight()) {
            float size = Math.max(width, height * 2.7f);
            float x = (width - size) * .28f;
            float y = size * image.getHeight() / image.getWidth();
            drawLandscape(canvas, paint, image, new RectF(x, height - y, x + size, height));
        } else {
            // The portrait view shows the middle seven ninths of the square, anchored at its base.
            float size = width * 9f / 7f;
            float x = (width - size) / 2;
            canvas.drawBitmap(image, null, new RectF(x, height - size, x + size, height), paint);
        }
    }

    private static void drawLandscape(Canvas canvas, Paint paint, Bitmap image, RectF bounds) {
        // The panoramic PNGs fade to transparent at the bottom. Continue the
        // ground colour behind that fade without stretching individual pixels.
        int edge = image.getHeight() * 72 / 100;
        int r = 0, g = 0, b = 0;
        for (int i = 0; i < 24; i++) {
            int sample = image.getPixel(image.getWidth() * (2 * i + 1) / 48, edge);
            r += Color.red(sample);
            g += Color.green(sample);
            b += Color.blue(sample);
        }
        paint.setColor(Color.rgb(r / 24, g / 24, b / 24));
        canvas.drawRect(
                bounds.left,
                bounds.top + bounds.height() * .72f,
                bounds.right,
                bounds.bottom,
                paint);
        canvas.drawBitmap(image, null, bounds, paint);
    }

    static void sky(Canvas c, Paint p, float w, float h, int type) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(
                new LinearGradient(
                        0,
                        0,
                        0,
                        h,
                        Conditions.colour(type, 0),
                        Conditions.colour(type, 1),
                        Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    /** Flat 2016-era weather symbols, on a 100-unit grid. */
    static void icon(
            Canvas c,
            Paint p,
            float cx,
            float cy,
            float size,
            int type,
            int code,
            boolean onWhite) {
        icon(c, p, cx, cy, size, type, code, onWhite, true);
    }

    static void icon(
            Canvas c,
            Paint p,
            float cx,
            float cy,
            float size,
            int type,
            int code,
            boolean onWhite,
            boolean daylight) {
        c.save();
        c.translate(cx - size / 2, cy - size / 2);
        c.scale(size / 100, size / 100);
        p.setStyle(Paint.Style.FILL);
        p.clearShadowLayer();
        int cloud = onWhite ? 0xffe9e9e9 : Color.WHITE;
        boolean night = type >= 5 && type <= 8;
        if (type >= 1 && type <= 8) {
            int cover = night ? type - 4 : type;
            if (cover == 4) {
                orb(c, p, 64, 34, 24, night);
                cloud(c, p, 50, 51, 94, cloud);
            } else {
                orb(c, p, 50, 50, night ? 40 : 42.5f, night);
                if (cover == 2) cloud(c, p, 21, 72, 36, cloud);
                if (cover == 3) cloud(c, p, 39, 59, 72, cloud);
            }
        } else if (type == 25 || type == 16) {
            wind(c, p, type == 16, cloud);
        } else if (type == 26) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.BUTT);
            p.setStrokeWidth(4);
            p.setColor(onWhite ? 0xffb0bec5 : Color.WHITE);
            Path mist = new Path();
            for (int y = 27; y <= 72; y += 15) {
                mist.moveTo(12, y);
                for (int i = 0; i < 4; i++) mist.rCubicTo(8, -10, 11, 10, 19, 0);
            }
            c.drawPath(mist, p);
        } else if (type >= 10 && type <= 24) {
            // Showers share a condition number across day and night.
            boolean shower = (code >= 80 && code <= 82) || code == 85 || code == 86;
            if (shower || type == 22 || type == 23) orb(c, p, 62, 19, 16, !daylight);
            cloud(c, p, 50, 31, 80, cloud);
            precipitation(c, p, type, shower, onWhite);
        } else {
            cloud(c, p, 50, 51, 94, cloud);
        }
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }

    private static void orb(Canvas c, Paint p, float x, float y, float r, boolean moon) {
        p.setColor(moon ? 0xffc6dafc : 0xfffdd835);
        if (!moon) c.drawCircle(x, y, r, p);
        else {
            Path shape = new Path(), cut = new Path();
            shape.addCircle(x, y, r, Path.Direction.CW);
            cut.addCircle(x + r * .96f, y - r * .58f, r * 1.12f, Path.Direction.CW);
            shape.op(cut, Path.Op.DIFFERENCE);
            c.drawPath(shape, p);
        }
    }

    private static void cloud(Canvas c, Paint p, float x, float y, float width, int colour) {
        c.save();
        c.translate(x, y);
        c.scale(width / 64, width / 64);
        p.setColor(colour);
        c.drawCircle(-10, 0, 22, p);
        c.drawCircle(17, 7, 15, p);
        c.drawRect(-10, 7, 17, 22, p);
        c.restore();
    }

    private static void precipitation(Canvas c, Paint p, int type, boolean shower, boolean onWhite) {
        int water = onWhite ? 0xff00e5ff : 0xff18ffff;
        int snow = onWhite ? 0xffa7c5d9 : Color.WHITE;
        p.setColor(water);
        if (type == 10) {
            c.drawPath(drop(50, 70, 6.3f), p);
        } else if (type == 11 || type == 12) {
            for (int x = 31; x <= 69; x += 19) {
                if (type == 12 || x != 50) c.drawPath(drop(x, 70, 6.3f), p);
                if (type == 12 || x == 50) c.drawPath(drop(x, 89, 6.3f), p);
            }
        } else if (type <= 17) {
            p.setColor(snow);
            if (type == 17) {
                flake(c, p, 31, 77, 13);
                flake(c, p, 54, 70, 7);
                flake(c, p, 71, 70, 7);
                flake(c, p, 54, 89, 7);
                flake(c, p, 71, 89, 7);
            } else if (type == 13 && !shower) {
                flake(c, p, 50, 77, 13);
            } else {
                flake(c, p, 40, 77, 13);
                flake(c, p, 66, 70, 7);
            }
        } else if (type <= 20) {
            // Ice pellets are diamond-shaped, with a flake for a wintry mix.
            c.drawPath(drop(67, 70, 6.3f), p);
            p.setColor(snow);
            if (type == 20) flake(c, p, 38, 77, 13);
            c.save();
            c.translate(type == 20 ? 67 : 38, 89);
            if (type != 20) {
                p.setStrokeWidth(10);
                p.setStrokeCap(Paint.Cap.BUTT);
                p.setAlpha(100);
                c.drawLine(0, 0, 7, -28, p);
                p.setColor(snow);
            }
            c.rotate(45);
            c.drawRect(-4.5f, -4.5f, 4.5f, 4.5f, p);
            c.restore();
        } else {
            c.drawPath(drop(69, 70, 6.3f), p);
            c.drawPath(drop(50, 89, 6.3f), p);
            p.setColor(0xffffab40);
            Path bolt = new Path();
            bolt.moveTo(37, 28);
            bolt.lineTo(16, 62);
            bolt.lineTo(29, 62);
            bolt.lineTo(29, 84);
            bolt.lineTo(50, 49);
            bolt.lineTo(37, 49);
            bolt.close();
            c.drawPath(bolt, p);
        }
    }

    private static void flake(Canvas c, Paint p, float x, float y, float r) {
        c.save();
        c.translate(x, y);
        p.setStrokeWidth(2.2f);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 6; i++) {
            c.drawLine(0, 0, 0, -r, p);
            if (r > 8) {
                c.drawLine(0, -7, -3, -10, p);
                c.drawLine(0, -7, 3, -10, p);
            }
            c.rotate(60);
        }
        c.restore();
    }

    private static void wind(Canvas c, Paint p, boolean snowy, int flakeColour) {
        p.setColor(0xffdddddd);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(8);
        p.setStrokeCap(Paint.Cap.BUTT);
        c.drawLine(12, 37, 46, 37, p);
        c.drawArc(38, 21, 54, 37, 90, -180, false, p);
        c.drawLine(12, 50, 76, 50, p);
        c.drawArc(68, 50, 84, 66, -90, 180, false, p);
        if (snowy) {
            p.setColor(flakeColour);
            flake(c, p, 74, 31, 11);
        } else {
            c.drawLine(12, 63, 35, 63, p);
            c.drawArc(27, 63, 43, 79, -90, 180, false, p);
        }
    }

    static Path drop(float x, float y, float r) {
        Path d = new Path();
        d.moveTo(x, y - 1.4f * r);
        d.cubicTo(x - r * .4f, y - r * .9f, x - r, y - r * .45f, x - r, y + r * .2f);
        d.cubicTo(x - r, y + r * 1.55f, x + r, y + r * 1.55f, x + r, y + r * .2f);
        d.cubicTo(x + r, y - r * .45f, x + r * .4f, y - r * .9f, x, y - 1.4f * r);
        d.close();
        return d;
    }

    static final class Symbol extends View {
        final int type, code;
        final boolean daylight;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Symbol(Context context, int type, int code) {
            this(context, type, code, true);
        }

        Symbol(Context context, int type, int code, boolean daylight) {
            super(context);
            this.type = type;
            this.code = code;
            this.daylight = daylight;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        @Override
        protected void onDraw(Canvas c) {
            icon(
                    c,
                    p,
                    getWidth() / 2f,
                    getHeight() / 2f,
                    Math.min(getHeight(), getWidth()),
                    type,
                    code,
                    true, daylight);
        }
    }
}
