package app.weatherfrog;

import static app.weatherfrog.WeatherMotion.clamp;
import static app.weatherfrog.WeatherMotion.count;
import static app.weatherfrog.WeatherMotion.wrap;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewTreeObserver;

import java.util.Random;

/** Transparent, non-interactive drawing surface. All positions and velocities are in dp. */
final class WeatherOverlay extends View {
    private final WeatherMotion weather;
    private final boolean preview;
    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect viewport = new Rect();
    private final ViewTreeObserver.OnScrollChangedListener visibility = this::checkVisibility;
    private final Runnable nextFrame = this::invalidate;
    private boolean running;
    private long previous;
    private float seconds;
    private float w, h, readout, horizon, scale;
    private int drops, flakes;
    private static final int PARTICLES = count(1, Float.MAX_VALUE);
    private final float[] u = new float[PARTICLES], v = new float[PARTICLES], z = new float[PARTICLES];
    private final Path curl = new Path();
    private final Path leaf = new Path();
    private final Shader light, beams, haze;

    WeatherOverlay(Context context, WeatherMotion weather, boolean preview) {
        super(context);
        this.weather = weather;
        this.preview = preview;
        density = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setClickable(false);
        setFocusable(false);
        paint.setStrokeCap(Paint.Cap.ROUND);
        Random random = new Random(8803L + weather.type);
        for (int i = 0; i < u.length; i++) {
            u[i] = random.nextFloat();
            v[i] = random.nextFloat();
            z[i] = random.nextFloat();
        }
        light = weather.sunshine > 0 ? glow(0x66fff2ad, 0x20fff3b7) : null;
        beams = light == null ? null : sunbeams();
        haze = weather.haze > 0 ? glow(0x52effaff, 0x33effaff) : null;
        if (weather.gusts) {
            curl.moveTo(-77, 1);
            curl.cubicTo(-42, 10, -30, -11, -11, -5);
            curl.cubicTo(1, -1, -12, 6, -14, 0);
            curl.cubicTo(-17, -8, 0, -10, 15, -5);
            leaf.moveTo(-5, 0);
            leaf.quadTo(-1, -5, 5, 0);
            leaf.quadTo(0, 4, -5, 0);
        }
    }

    // Normalised shaders are built once. Only their canvas transforms change each frame.
    private static Shader glow(int centre, int middle) {
        return new RadialGradient(0, 0, 1, new int[] {centre, middle, 0x00ffffff},
                new float[] {0, .46f, 1}, Shader.TileMode.CLAMP);
    }

    private static Shader sunbeams() {
        int clear = 0x00fff7d6, warm = 0x30fff7d6, soft = 0x1efff7d6;
        Shader fan = new SweepGradient(0, 0,
                new int[] {clear, clear, soft, clear, clear, warm, soft, clear, clear,
                        soft, clear, clear, warm, clear, clear, soft, clear, clear},
                new float[] {0, .197f, .21f, .221f, .237f, .244f, .265f, .273f, .293f,
                        .306f, .319f, .331f, .352f, .365f, .384f, .397f, .41f, 1});
        Shader fade = new RadialGradient(0, 0, 1,
                new int[] {0, 0xeeffffff, 0xb0ffffff, 0x00ffffff},
                new float[] {0, .15f, .52f, 1}, Shader.TileMode.CLAMP);
        return new ComposeShader(fan, fade, PorterDuff.Mode.DST_IN);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnScrollChangedListener(visibility);
        checkVisibility();
    }

    @Override protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnScrollChangedListener(visibility);
        pause();
        super.onDetachedFromWindow();
    }

    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        checkVisibility();
        if (focus && !running) invalidate();
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (visible) checkVisibility();
        else pause();
    }

    private void pause() {
        running = false;
        previous = 0;
        removeCallbacks(nextFrame);
    }

    private void checkVisibility() {
        if (isAttachedToWindow() && isShown() && hasWindowFocus()
                && getWindowVisibility() == VISIBLE && getGlobalVisibleRect(viewport)
                && ValueAnimator.areAnimatorsEnabled()) {
            if (!running) {
                running = true;
                invalidate();
            }
        } else if (running) pause();
    }

    @Override protected void onSizeChanged(int width, int height, int oldW, int oldH) {
        w = width / density;
        h = height / density;
        scale = preview ? .70f : 1;
        readout = preview ? 0 : w > h ? 96 : 216;
        horizon = preview ? h * .95f : h - Math.min(w * .36f, h * .38f);
        drops = count(weather.rain, w * h);
        flakes = count(weather.snow, w * h);
        checkVisibility();
    }

    @Override protected void onDraw(Canvas c) {
        if (!running || !ValueAnimator.areAnimatorsEnabled()) {
            pause();
            return;
        }
        long tick = SystemClock.uptimeMillis();
        if (previous != 0) seconds += Math.min(96, tick - previous) / 1000f;
        previous = tick;
        c.save();
        c.scale(density, density);
        if (beams != null) sunlight(c);
        if (weather.stars > 0) starlight(c);
        if (haze != null) mist(c);
        if (weather.gusts) breeze(c);
        if (drops > 0) rain(c);
        if (flakes > 0) snow(c);
        c.restore();
        removeCallbacks(nextFrame);
        postOnAnimationDelayed(nextFrame, weather.intervalMs - 10);
    }

    // Fade precipitation near the forecast, with full detail across the open sky.
    private float visibilityAt(float y) {
        if (preview) return 1;
        return (.12f + .88f * clamp((y - readout + 48) / 90))
                * (.45f + .55f * clamp((h - y) / 70));
    }

    private static float sin(float x) { return (float) Math.sin(x); }

    private void rain(Canvas c) {
        float slope = .62f * weather.crosswind;
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xffd4f6ff);
        for (int i = 0; i < drops; i++) {
            float depth = z[i];
            float distance = seconds * (155 + 215 * depth + 190 * weather.rain) * scale;
            float y = wrap(v[i] * (h + 34) + distance, h + 34) - 8;
            float x = wrap(u[i] * (w + 40) + distance * slope, w + 40) - 20;
            float length = (4 + 8 * depth) * (.75f + weather.rain) * scale;
            int alpha = (int) ((47 + depth * 79) * visibilityAt(y));
            paint.setStrokeWidth((.66f + depth * .78f) * scale);
            paint.setAlpha(alpha / 2);
            c.drawLine(x - length * slope, y - length, x - length * slope * .48f,
                    y - length * .48f, paint);
            paint.setAlpha(alpha);
            c.drawLine(x - length * slope * .48f, y - length * .48f, x, y, paint);
        }
    }

    private void snow(Canvas c) {
        paint.setColor(Color.WHITE);
        for (int i = 0; i < flakes; i++) {
            // An offset sequence avoids pairing flakes with raindrops during sleet.
            float depth = z[(i + 27) % z.length];
            float t = seconds * (.56f + depth * .64f);
            float y = wrap(u[i] * (h + 14) + t * (32 + depth * 43) * scale, h + 14) - 7;
            float drift = weather.crosswind * (114 * t + 13 * sin(t * .9f));
            float x = wrap(v[i] * (w + 18) + drift + 11 * sin(t + 23 * v[i])
                    + 4 * sin(.5f * t + i), w + 18) - 9;
            float size = (.72f + depth * 1.55f) * scale;
            paint.setAlpha((int) ((88 + depth * 147) * visibilityAt(y)));
            if (depth > .8f && i % 3 == 0) {
                c.save();
                c.translate(x, y);
                c.rotate(t * 29 + 30 * v[i]);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.08f * scale);
                for (int j = 0; j < 3; j++) {
                    c.drawLine(-1.58f * size, 0, 1.58f * size, 0, paint);
                    c.rotate(60);
                }
                c.restore();
            } else {
                paint.setStyle(Paint.Style.FILL);
                c.drawCircle(x, y, size, paint);
            }
        }
    }

    private void sunlight(Canvas c) {
        float x = preview ? w - 54 : w > h ? w - 65 : w - Math.min(80, w * .21f);
        float y = preview ? 37 : w > h ? 40 : 123;
        float radius = Math.min(w * 1.4f, h * .91f);
        float pulse = .88f + .12f * sin(.71f * seconds);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setAlpha((int) (255 * weather.sunshine * pulse));
        c.save();
        c.translate(x, y);
        c.scale(radius, radius);
        c.rotate(5 * sin(.34f * seconds) + (w > h ? 18 : 0));
        paint.setShader(beams);
        c.drawCircle(0, 0, 1, paint);
        paint.setShader(light);
        c.scale(.41f, .41f);
        c.drawCircle(0, 0, 1, paint);
        c.restore();
        paint.setShader(null);
        // A few drifting flecks of light between the sun and the horizon.
        paint.setColor(0xfffff5b1);
        for (int i = 0; i < 14; i++) {
            float phase = wrap(v[i] + seconds * (.055f + z[i] * .07f), 1);
            float px = w * (.06f + u[i] * .88f) + 9 * sin(seconds * .47f + i);
            float py = horizon - (horizon - readout) * (phase * .64f + .24f * z[i]);
            paint.setAlpha((int) (136 * weather.sunshine * sin(phase * 3.14159f)));
            c.drawCircle(px, py, (.65f + z[i] * .94f) * scale, paint);
        }
    }

    private void starlight(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xfffffbec);
        int n = preview ? 21 : 37;
        for (int i = 0; i < n; i++) {
            float x = w * (.03f + .94f * u[i]);
            float y = readout + (horizon - readout) * v[i];
            float phase = .5f + .5f * sin(seconds * (.82f + z[i] * 1.13f) + 22 * u[i]);
            float peak = phase * phase * phase;
            float radius = (.52f + z[i] * .72f) * scale;
            paint.setAlpha((int) ((58 + 174 * peak) * weather.stars));
            c.drawCircle(x, y, radius, paint);
            if (i % 5 == 0) {
                float r = radius * (1 + 2.6f * peak);
                paint.setAlpha((int) (184 * weather.stars * peak));
                c.drawOval(x - r, y - .5f, x + r, y + .5f, paint);
                c.drawOval(x - .5f, y - r, x + .5f, y + r, paint);
            }
        }
    }

    private void mist(Canvas c) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(haze);
        paint.setColor(Color.WHITE);
        float velocity = weather.crosswind * 20 + (weather.crosswind < 0 ? -5 : 5);
        float bottom = weather.type == 26 ? h * .9f : horizon;
        for (int i = 0; i < 8; i++) {
            float r = w * (.30f + .21f * z[i]);
            float x = wrap((w + 2 * r) * u[i] + seconds * velocity * (.5f + z[i]), w + 2 * r) - r;
            float y = readout + (bottom - readout) * v[i] + 4 * sin(seconds * .44f + i);
            paint.setAlpha((int) (225 * weather.haze));
            c.save();
            c.translate(x, y);
            c.scale(r, (21 + 25 * z[i]) * scale);
            c.drawCircle(0, 0, 1, paint);
            c.restore();
        }
        paint.setShader(null);
    }

    private void breeze(Canvas c) {
        float direction = weather.crosswind < 0 ? -1 : 1;
        float intensity = weather.type == 25 ? 1 : .58f;
        float width = w + 190;
        for (int i = 0; i < (weather.type == 25 ? 7 : 3); i++) {
            // Stagger the three gusts across the sky, with faster leaves in front.
            float t = seconds * (51 + 95 * weather.wind) * (i < 3 ? .86f : 1 + .35f * z[i]);
            float start = i < 3 ? .16f + i / 3f : u[i];
            float level = i < 3 ? .2f + .29f * i : .07f + .86f * v[i];
            float x = wrap(width * start + direction * t, width) - 95;
            float y = readout + (horizon - readout) * level + 8 * sin(t * .021f + i);
            float fade = clamp(Math.min(x + 25, w + 25 - x) / 92);
            if (fade == 0) continue;
            c.save();
            c.translate(x, y);
            c.scale(direction * scale, scale);
            if (i < 3) {
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.36f);
                paint.setColor(0xffeffbff);
                paint.setAlpha((int) (119 * intensity * fade));
                c.drawPath(curl, paint);
                paint.setAlpha((int) (65 * intensity * fade));
                c.drawLine(-58, 9, -34, 9, paint);
            } else {
                c.rotate(52 * sin(t * .028f + i));
                c.scale(1, .8f * sin(t * .039f + i));
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(i % 2 == 0 ? 0xffffd26c : 0xffc8e987);
                paint.setAlpha((int) (209 * fade));
                c.drawPath(leaf, paint);
                paint.setColor(0xff96703d);
                paint.setAlpha((int) (89 * fade));
                paint.setStrokeWidth(.7f);
                c.drawLine(-6, 0, 1, 0, paint);
            }
            c.restore();
        }
    }
}
