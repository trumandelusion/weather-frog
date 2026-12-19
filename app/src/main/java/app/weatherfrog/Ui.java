package app.weatherfrog;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.function.IntConsumer;

class Ui {
    static final int MATCH = -1, WRAP = -2, INK = 0xff202124, GREY = 0xff757575, BLUE = 0xff1a73e8;
    final Context context;
    final float density;
    final Typeface sans, medium;

    Ui(Context context) {
        this.context = context;
        density = context.getResources().getDisplayMetrics().density;
        sans =
                new Typeface.Builder(context.getAssets(), "GoogleSans.ttf")
                        .setFontVariationSettings("'wght' 400")
                        .build();
        medium =
                new Typeface.Builder(context.getAssets(), "GoogleSans.ttf")
                        .setFontVariationSettings("'wght' 500")
                        .build();
    }

    int dp(float value) {
        return Math.round(value * density);
    }

    LinearLayout column() {
        LinearLayout v = new LinearLayout(context);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    LinearLayout row() {
        LinearLayout v = new LinearLayout(context);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    TextView label(String s, float sp, int colour) {
        TextView t = new TextView(context);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(colour);
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER_VERTICAL);
        return t;
    }

    void pad(View v, int l, int t, int r, int b) {
        v.setPadding(dp(l), dp(t), dp(r), dp(b));
    }

    View line() {
        View v = new View(context);
        v.setBackgroundColor(0xffdadce0);
        v.setLayoutParams(new LinearLayout.LayoutParams(MATCH, dp(1)));
        return v;
    }

    static LinearLayout.LayoutParams weight(int h) {
        return new LinearLayout.LayoutParams(0, h, 1);
    }

    GradientDrawable surface(int colour, int radius) {
        GradientDrawable result = new GradientDrawable();
        result.setColor(colour);
        result.setCornerRadius(dp(radius));
        return result;
    }

    void tap(View v, Runnable callback) {
        v.setForeground(
                new RippleDrawable(
                        ColorStateList.valueOf(0x20000000), null, new ColorDrawable(Color.WHITE)));
        v.setOnClickListener(clicked -> callback.run());
    }

    void oneLine(TextView v) {
        v.setMaxLines(1);
        v.setSingleLine();
        v.setEllipsize(TextUtils.TruncateAt.END);
    }

    View glyph(String name) {
        return glyph(name, 0xff5f6368);
    }

    View glyph(String name, int colour) {
        return new View(context) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(Canvas c) {
                c.translate(getWidth() / 2f, getHeight() / 2f);
                c.scale(density, density);
                p.setColor(colour);
                p.setStrokeWidth(2);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeCap(Paint.Cap.SQUARE);
                switch (name) {
                    case "temperature":
                        p.setStrokeWidth(1.7f);
                        c.drawArc(-6, -8, -2, -4, 180, 180, false, p);
                        c.drawLine(-6, -6, -6, 2, p);
                        c.drawLine(-2, -6, -2, 2, p);
                        c.drawArc(-8, 1, 0, 9, -60, 300, false, p);
                        c.drawLine(2, -7, 8, -7, p);
                        c.drawLine(2, -3, 5, -3, p);
                        c.drawLine(2, 1, 8, 1, p);
                        break;
                    case "shortcut":
                        p.setStrokeWidth(1.7f);
                        c.drawRect(-8, -8, -2, -2, p);
                        c.drawRect(-8, 2, -2, 8, p);
                        c.drawRect(2, 2, 8, 8, p);
                        c.rotate(45, 5, -5);
                        c.drawRect(2, -8, 8, -2, p);
                        break;
                    case "wind":
                        p.setStrokeWidth(1.8f);
                        c.drawLine(-8, -3, 1, -3, p);
                        c.drawArc(-2, -9, 4, -3, 90, -200, false, p);
                        c.drawLine(-8, 1, 6, 1, p);
                        c.drawArc(3, 1, 9, 7, -90, 200, false, p);
                        c.drawLine(-6, 5, 0, 5, p);
                        break;
                    case "effects":
                        p.setStrokeWidth(1.6f);
                        c.drawCircle(0, 0, 4, p);
                        for (int i = 0; i < 8; i++) {
                            c.drawLine(7, 0, 9, 0, p);
                            c.rotate(45);
                        }
                        break;
                    case "refresh":
                        c.drawArc(-7, -7, 7, 7, 20, 295, false, p);
                        c.drawLine(1, -4, 6, -4, p);
                        c.drawLine(6, -9, 6, -4, p);
                        break;
                    case "search":
                        c.drawCircle(-2, -2, 5.7f, p);
                        c.drawLine(2.4f, 2.4f, 8, 8, p);
                        break;
                    case "back":
                        c.drawLine(-8, 0, 8, 0, p);
                        c.drawLine(-8, 0, -1, -7, p);
                        c.drawLine(-8, 0, -1, 7, p);
                        break;
                    case "gps":
                        p.setColor(BLUE);
                        c.drawCircle(0, 0, 7, p);
                        for (int i = 0; i < 4; i++) {
                            c.drawLine(7, 0, 10, 0, p);
                            c.rotate(90);
                        }
                        p.setStyle(Paint.Style.FILL);
                        c.drawCircle(0, 0, 4, p);
                        break;
                    case "pin":
                        p.setStyle(Paint.Style.FILL);
                        c.rotate(180);
                        c.drawPath(Artwork.drop(0, 0, 7), p);
                        p.setColor(Color.WHITE);
                        c.drawCircle(0, 2, 2.5f, p);
                        break;
                    case "close":
                        c.drawLine(-6, -6, 6, 6, p);
                        c.drawLine(-6, 6, 6, -6, p);
                        break;
                }
            }
        };
    }

    View profile() {
        Bitmap picture;
        try (InputStream stream =
                context.getAssets().open("scenes/03-partly-cloudy-day-field-biking.png")) {
            BitmapRegionDecoder decoder = BitmapRegionDecoder.newInstance(stream, false);
            picture = decoder.decodeRegion(new Rect(91, 440, 242, 591), null);
            decoder.recycle();
        } catch (IOException e) {
            picture = null;
        }
        Bitmap avatar = picture;
        return new View(context) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            final int[] colours = {0xff4285f4, 0xff34a853, 0xfffbbc04, 0xffea4335};

            @Override
            protected void onDraw(Canvas c) {
                c.translate(getWidth() / 2f, getHeight() / 2f);
                c.scale(density, density);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2);
                for (int i = 0; i < 4; i++) {
                    p.setColor(colours[i]);
                    c.drawArc(-19.5f, -19.5f, 19.5f, 19.5f, -44 + 90 * i, 90.5f, false, p);
                }
                Path circle = new Path();
                circle.addCircle(0, 0, 16, Path.Direction.CW);
                c.clipPath(circle);
                c.drawColor(0xff83c9eb);
                if (avatar != null) c.drawBitmap(avatar, null, new RectF(-16, -16, 16, 16), p);
            }
        };
    }

    final class Header extends LinearLayout {
        final TextView place = label("", 16, INK);
        final LinearLayout bar = row();
        final TextView[] names = new TextView[3];
        final int[] colours = {0xff3c80ae, 0xff3c80ae, 0xff2b5366};
        final View indicator = new View(context);
        float position;

        Header(Runnable search, Runnable menu, IntConsumer changePage) {
            super(Ui.this.context);
            setOrientation(VERTICAL);
            setElevation(dp(4));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH, dp(48));
            params.setMargins(dp(16), dp(8), dp(16), 0);
            bar.setBackground(surface(Color.WHITE, 8));
            bar.setElevation(dp(2));
            View glass = glyph("search");
            bar.addView(glass, dp(52), MATCH);
            place.setTypeface(sans);
            oneLine(place);
            bar.addView(place, weight(MATCH));
            View avatar = profile();
            avatar.setContentDescription("Weather settings");
            tap(avatar, menu);
            bar.addView(avatar, dp(52), MATCH);
            tap(bar, search);
            bar.setContentDescription("Search locations");
            addView(bar, params);
            FrameLayout tabs = new FrameLayout(context);
            LinearLayout line = row();
            String[] titles = {"Today", "Tomorrow", "10 days"};
            for (int i = 0; i < 3; i++) {
                final int index = i;
                TextView name = names[i] = label(titles[i], 14, Color.WHITE);
                name.setTypeface(medium);
                name.setGravity(Gravity.CENTER);
                oneLine(name);
                tap(name, () -> changePage.accept(index));
                line.addView(name, weight(MATCH));
            }
            tabs.addView(line, MATCH, MATCH);
            indicator.setBackground(surface(Color.WHITE, 3));
            tabs.addView(indicator, new FrameLayout.LayoutParams(dp(40), dp(6), Gravity.BOTTOM));
            addView(tabs, MATCH, dp(48));
            position(0);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            post(() -> position(position));
        }

        void showForecastTabs(boolean available) {
            names[1].setVisibility(available ? VISIBLE : GONE);
            names[2].setVisibility(available ? VISIBLE : GONE);
            indicator.setVisibility(available ? VISIBLE : INVISIBLE);
        }

        void position(float page) {
            position = Math.max(0, Math.min(2, page));
            int i = (int) position, j = Math.min(2, i + 1);
            float f = position - i;
            int start = colours[i], end = colours[j];
            int background =
                    Color.rgb(
                            Math.round(Color.red(start) * (1 - f) + Color.red(end) * f),
                            Math.round(Color.green(start) * (1 - f) + Color.green(end) * f),
                            Math.round(Color.blue(start) * (1 - f) + Color.blue(end) * f));
            setBackgroundColor(background);
            boolean light = Color.luminance(background) > .18f;
            if (android.os.Build.VERSION.SDK_INT >= 30 && getWindowInsetsController() != null) {
                int flag = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS;
                getWindowInsetsController().setSystemBarsAppearance(light ? flag : 0, flag);
            }
            float width = 0;
            for (int n = 0; n < 3; n++) {
                TextView title = names[n];
                title.setSelected(Math.round(position) == n);
                width +=
                        Math.max(0, 1 - Math.abs(n - position))
                                * title.getPaint().measureText(title.getText().toString());
            }
            indicator.setPivotX(0);
            indicator.setScaleX(width / dp(40));
            indicator.setTranslationY(dp(3));
            indicator.setTranslationX(getWidth() * (position + .5f) / 3 - width / 2);
        }
    }

    /** Only pages, never fractions of pages, can be the resting position. */
    final class Pager extends HorizontalScrollView {
        final LinearLayout track = row();
        final Header header;
        int page;
        int pageWidth;
        private float downX;
        private long downAt;

        Pager(Header header) {
            super(Ui.this.context);
            this.header = header;
            setOverScrollMode(OVER_SCROLL_NEVER);
            setHorizontalScrollBarEnabled(false);
            setFillViewport(true);
            addView(track, WRAP, MATCH);
        }

        @Override
        protected void onMeasure(int w, int h) {
            int width = MeasureSpec.getSize(w);
            for (int i = 0; i < track.getChildCount(); i++) {
                View v = track.getChildAt(i);
                if (v.getLayoutParams().width != width) {
                    v.getLayoutParams().width = width;
                    v.requestLayout();
                }
            }
            super.onMeasure(w, h);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (pageWidth != getWidth()) {
                pageWidth = getWidth();
                scrollTo(page * getWidth(), 0);
            }
        }

        void go(int n, boolean smooth) {
            page = Math.max(0, Math.min(2, n));
            if (smooth) smoothScrollTo(page * getWidth(), 0);
            else scrollTo(page * getWidth(), 0);
            if (getWidth() == 0 || !smooth) header.position(page);
        }

        @Override
        protected void onScrollChanged(int x, int y, int oldX, int oldY) {
            super.onScrollChanged(x, y, oldX, oldY);
            if (getWidth() > 0) header.position(x / (float) getWidth());
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent ev) {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
                downX = ev.getX();
                downAt = ev.getEventTime();
            }
            return super.dispatchTouchEvent(ev);
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            int action = ev.getActionMasked();
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                float dx = downX - ev.getX();
                int next = page;
                if (action == MotionEvent.ACTION_UP) {
                    if (Math.abs(dx) > getWidth() * .28f
                            || (Math.abs(dx) > dp(32) && ev.getEventTime() - downAt < 300))
                        next += dx > 0 ? 1 : -1;
                    else next = Math.round(getScrollX() / (float) getWidth());
                }
                MotionEvent end = MotionEvent.obtain(ev);
                end.setAction(MotionEvent.ACTION_CANCEL);
                super.onTouchEvent(end);
                end.recycle();
                go(next, true);
                return true;
            }
            return super.onTouchEvent(ev);
        }

        @Override
        public void fling(int velocityX) {
            go(page + Integer.signum(velocityX), true);
        }
    }
}
