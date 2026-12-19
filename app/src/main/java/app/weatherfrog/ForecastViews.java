package app.weatherfrog;

import static app.weatherfrog.Conditions.*;

import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.*;
import android.widget.*;

import app.weatherfrog.Forecast.Day;
import app.weatherfrog.Forecast.Reading;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

final class ForecastViews extends Ui {
    private static final int HOURLY = 0, PRECIPITATION = 1, WIND = 2, COMPACT = 3;
    final Forecast weather;
    final Places places;
    final Artwork art;
    final boolean fahrenheit, mph;
    final int screen;
    private final DateTimeFormatter clock = DateTimeFormatter.ofPattern("HH:mm", Locale.UK);
    private final int aqua = 0xff67f5ff;
    private final Typeface thin = Typeface.create("sans-serif-light", Typeface.NORMAL);
    private final Typeface regular = Typeface.create("sans-serif", Typeface.NORMAL);
    private final Typeface emphasis = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    ForecastViews(Ui ui, Forecast forecast, Places places, Artwork art, int height) {
        super(ui.context);
        this.weather = forecast;
        this.places = places;
        this.art = art;
        screen = height;
        fahrenheit = places.prefs.getBoolean("fahrenheit", false);
        mph = places.prefs.getBoolean("mph", false);
    }

    private String temp(double value) {
        return temperature(value, fahrenheit) + "°";
    }

    private String speedUnit() {
        return mph ? "mph" : "km/h";
    }

    private String distance(double metres) {
        return mph ? number(metres / 1609.344) + " mi" : number(metres / 1000) + " km";
    }

    private abstract class Drawing extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        float w, h;

        Drawing(String description) {
            super(ForecastViews.this.context);
            setContentDescription(description);
        }

        @Override
        protected final void onDraw(Canvas canvas) {
            canvas.save();
            canvas.scale(density, density);
            w = getWidth() / density;
            h = getHeight() / density;
            p.reset();
            p.setAntiAlias(true);
            p.setSubpixelText(true);
            drawWeather(canvas);
            canvas.restore();
        }

        abstract void drawWeather(Canvas canvas);

        void text(
                Canvas c,
                String s,
                float x,
                float baseline,
                float size,
                int colour,
                Paint.Align align,
                Typeface font) {
            p.setStyle(Paint.Style.FILL);
            p.setTextSize(size);
            p.setTextAlign(align);
            p.setColor(colour);
            p.setTypeface(font);
            c.drawText(s, x, baseline, p);
        }

        void left(Canvas c, String s, float x, float y, float size, int colour) {
            text(c, s, x, y, size, colour, Paint.Align.LEFT, regular);
        }

        void centre(Canvas c, String s, float x, float y, float size, int colour) {
            text(c, s, x, y, size, colour, Paint.Align.CENTER, regular);
        }

        void shadow() {
            p.setShadowLayer(1.5f, 0, 1, 0x66000000);
        }

        void caption(Canvas c, String s, float x, float y, Paint.Align align) {
            text(c, s, x, y, 14, Color.WHITE, align, emphasis);
        }
    }

    View today(ScrollView scroll) {
        LinearLayout body = column();
        LinearLayout panel = column();
        Day day = weather.days.get(0);
        Reading now = weather.now;
        String notice = day.rainNotice(now.time, true);
        boolean pinNotice = !day.rainNotice(now.time, false).isEmpty();
        panel.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {colour(now.type, 0), colour(now.type, 1)}));
        String timestamp = now.time.format(DateTimeFormatter.ofPattern("d MMMM, HH:mm", Locale.UK));
        String units = fahrenheit ? "°F" : "°C";
        String feels = "Feels like " + temp(now.feels);
        // Keep the effects on a separate layer between the illustration and the readout.
        FrameLayout scene = new FrameLayout(context);
        FrameLayout artwork = new FrameLayout(context);
        scene.addView(artwork, MATCH, MATCH);
        Drawing illustration =
                new Drawing(null) {
                    @Override
                    void drawWeather(Canvas c) {
                        Artwork.drawScene(c, p, art.scene(now, w > h), w, h);
                    }
                };
        artwork.addView(illustration, MATCH, MATCH);
        WeatherMotion motion = new WeatherMotion(now.type, now.code, now.speed, now.direction);
        WeatherOverlay effects = new WeatherOverlay(context, motion, false);
        effects.setId(R.id.weather_effects);
        if (!places.prefs.getBoolean("effects", true)) effects.setVisibility(View.GONE);
        artwork.addView(effects, MATCH, MATCH);
        Drawing readout =
                new Drawing(
                        timestamp
                                + ". "
                                + temp(now.temperature)
                                + " "
                                + now.description
                                + ". "
                                + feels
                                + ". High "
                                + temp(day.high)
                                + ", low "
                                + temp(day.low)
                                + "."
                                + (notice.isEmpty() ? "" : " " + notice + ".")) {
                    @Override
                    void drawWeather(Canvas c) {
                        boolean wide = w > h;
                        if (wide) {
                            left(c, timestamp, 24, 29, 16, 0xcf10151e);
                            shadow();
                            left(c, range(day), 24, 53, 14, Color.WHITE);
                            left(c, feels, 24, 76, 14, Color.WHITE);
                            text(
                                    c,
                                    temperature(now.temperature, fahrenheit) + units,
                                    w / 2,
                                    71,
                                    Math.min(66, w / 13),
                                    Color.WHITE,
                                    Paint.Align.CENTER,
                                    thin);
                            Artwork.icon(c, p, w - 65, 40, 65, now.type, now.code, false, now.daylight);
                            shadow();
                            centre(c, now.description, w - 77, 87, 14, Color.WHITE);
                            p.clearShadowLayer();
                            return;
                        }
                        left(c, timestamp, 24, 31, 16, 0xcf10151e);
                        float x = w - Math.min(80, w * .21f);
                        Artwork.icon(
                                c, p, x, 123, Math.min(92, w * .24f), now.type, now.code, false,
                                now.daylight);
                        shadow();
                        caption(c, range(day), 24, 65, Paint.Align.LEFT);
                        String digits = temperature(now.temperature, fahrenheit);
                        p.setTypeface(thin);
                        p.setTextSize(96);
                        float scale = Math.min(1, (x - 78) / (p.measureText(digits) + 54));
                        text(c, digits, 21, 156, 96 * scale, Color.WHITE, Paint.Align.LEFT, thin);
                        float end = 21 + p.measureText(digits);
                        left(c, units, end - 3 * scale, 156 - 34 * scale, 48 * scale, Color.WHITE);
                        caption(c, feels, 24, 193, Paint.Align.LEFT);
                        String label = now.description;
                        float area = 2 * (w - x) - 18;
                        if (p.measureText(label) > area && label.contains(" ")) {
                            int split = label.lastIndexOf(' ');
                            caption(c, label.substring(0, split), x, 193, Paint.Align.CENTER);
                            caption(c, label.substring(split + 1), x, 210, Paint.Align.CENTER);
                        } else caption(c, label, x, 193, Paint.Align.CENTER);
                        p.clearShadowLayer();
                    }
                };
        scene.addView(readout, MATCH, MATCH);
        boolean landscape =
                context.getResources().getConfiguration().orientation
                        == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        int height = Math.max(screen, dp(landscape ? 246 : 395));
        panel.addView(scene, MATCH, height);
        HorizontalScrollView hourly = strip(weather.upcoming(), HOURLY, 160);
        panel.addView(hourly, MATCH, dp(160));
        View rainBar = notice.isEmpty() ? null : notice(notice);
        if (rainBar != null) panel.addView(rainBar, MATCH, dp(48));
        pad(panel, 0, 0, 0, rainBar == null ? 20 : 8);
        body.addView(panel);
        // The first part of the swipe reveals the chart under the current reading.
        // Once they meet, the chart and the reading scroll away together.
        int reveal = height - dp(landscape ? 104 : 224);
        int travel = dp(160 + 48) + height - screen;
        Rect visibleChart = new Rect();
        IntConsumer showForecast = y -> {
            float fraction = Math.max(0, Math.min(1f, y / (float) Math.min(reveal, dp(150))));
            artwork.setAlpha(1 - fraction);
            artwork.setVisibility(fraction < 1 ? View.VISIBLE : View.INVISIBLE);
            readout.setTranslationY(Math.min(y, reveal));
            hourly.setAlpha(fraction);
            if (pinNotice && rainBar != null) {
                int offset = Math.min(0, y - travel);
                rainBar.setTranslationY(offset);
                rainBar.setBackgroundColor(Color.argb(Math.round(86 * (1 - fraction)), 0, 0, 0));
                // Keep chart text and icons out of the pinned notice during a slow swipe.
                visibleChart.set(0, 0, hourly.getWidth(), Math.max(0, hourly.getHeight() + offset));
                hourly.setClipBounds(offset < 0 ? visibleChart : null);
            }
        };
        scroll.setOnScrollChangeListener((v, x, y, oldX, oldY) -> showForecast.accept(y));
        showForecast.accept(0);
        details(body, now, day, true);
        charts(body, day, weather.upcoming(), now, true);
        return body;
    }

    private String range(Day day) {
        return "Day " + temp(day.high) + "↑ · Night " + temp(day.low) + "↓";
    }

    private static void umbrella(Canvas c, Paint p, float x, float y) {
        c.save();
        c.translate(x, y);
        p.setColor(Color.WHITE);
        p.setStyle(Paint.Style.FILL);
        p.setShadowLayer(2, 0, 1, 0x60000000);
        c.drawArc(-10, -9, 10, 10, 180, 180, true, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);
        p.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(0, -10, 0, 7, p);
        c.drawArc(-6, 4, 0, 10, 0, 180, false, p);
        p.clearShadowLayer();
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }

    private View notice(String msg) {
        return new Drawing(msg) {
            @Override
            void drawWeather(Canvas c) {
                umbrella(c, p, 36, h / 2);
                shadow();
                p.setTypeface(emphasis);
                p.setTextSize(14);
                text(c, msg, 56, h / 2 + 5, 14 * Math.min(1, (w - 70) / p.measureText(msg)),
                        Color.WHITE, Paint.Align.LEFT, emphasis);
            }
        };
    }

    View tomorrow() {
        Day day = weather.days.get(1);
        LinearLayout body = column();
        LinearLayout panel = column();
        panel.setBackground(
                new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[] {colour(day.type, 0), colour(day.type, 1), colour(day.type, 0)}));
        String date = day.date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.UK));
        Drawing summary =
                new Drawing(
                        date
                                + ". "
                                + day.description
                                + ", high "
                                + temp(day.high)
                                + ", low "
                                + temp(day.low)) {
                    @Override
                    void drawWeather(Canvas c) {
                        left(c, date, 24, 32, 16, 0xcf10151e);
                        Artwork.icon(c, p, w - 48, 80, 62, day.type, day.code, false);
                        shadow();
                        caption(c, range(day), 24, 69, Paint.Align.LEFT);
                        left(
                                c,
                                day.description,
                                24,
                                105,
                                Math.min(24, (w - 108) / 9.5f),
                                Color.WHITE);
                        if (day.chance >= 30)
                            centre(c, number(day.chance) + "%", w - 48, 48, 14, aqua);
                    }
                };
        String msg = day.rainNotice(null, true);
        int bottom = msg.isEmpty() ? dp(20) : dp(64);
        panel.addView(
                summary,
                MATCH,
                Math.max(dp(155), screen - dp(184) - bottom));
        HorizontalScrollView chart = strip(day.hours, HOURLY, 184);
        panel.addView(chart, MATCH, dp(184));
        chart.post(() -> chart.scrollTo(dp(7 * 48), 0));
        if (!msg.isEmpty()) panel.addView(notice(msg), MATCH, bottom);
        else panel.setPadding(0, 0, 0, bottom);
        body.addView(panel);
        Reading noon = day.hours.get(day.hours.size() / 2);
        details(body, noon, day, false);
        charts(body, day, day.hours, noon, false);
        return body;
    }

    private final TextView[] dateLabels = new TextView[10];
    private final LinearLayout[] dayRows = new LinearLayout[10];
    private int expandedDay = -1;

    View tenDays(int selected, IntConsumer choose) {
        LinearLayout body = column();
        body.setBackgroundColor(Color.WHITE);
        DateTimeFormatter date = DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.UK);
        for (int i = 0; i < weather.days.size(); i++) {
            final int index = i;
            Day day = weather.days.get(i);
            LinearLayout entry = dayRows[i] = column();
            LinearLayout item = row();
            pad(item, 24, 10, 24, 10);
            item.setMinimumHeight(dp(68));
            LinearLayout labels = column();
            dateLabels[i] = label(i == 0 ? "Today" : day.date.format(date), 14, INK);
            labels.addView(dateLabels[i]);
            TextView forecast = label(day.description, 14, GREY);
            pad(forecast, 0, 2, 0, 0);
            labels.addView(forecast);
            item.addView(labels, weight(WRAP));
            if (day.chance >= 30) item.addView(label(number(day.chance) + "%", 12, 0xff23bdcd));
            item.addView(new Artwork.Symbol(context, day.type, day.code), dp(48), dp(48));
            LinearLayout temps = column();
            temps.setGravity(Gravity.END);
            temps.addView(label(temp(day.high), 14, INK), WRAP, WRAP);
            TextView low = label(temp(day.low), 14, GREY);
            pad(low, 0, 2, 0, 0);
            temps.addView(low, WRAP, WRAP);
            item.addView(temps, dp(39), WRAP);
            tap(item, () -> choose.accept(index));
            entry.addView(item, MATCH, WRAP);
            body.addView(entry, MATCH, WRAP);
            if (i < weather.days.size() - 1) body.addView(line());
        }
        source(body);
        body.addView(line());
        if (selected >= 0) expandDay(selected, false);
        return body;
    }

    void expandDay(int index, boolean reveal) {
        if (expandedDay >= 0) {
            LinearLayout old = dayRows[expandedDay];
            old.removeViewAt(1);
            old.getChildAt(0).setSelected(false);
            dateLabels[expandedDay].setTypeface(regular);
        }
        expandedDay = index;
        if (index < 0) return;
        Day day = weather.days.get(index);
        LinearLayout entry = dayRows[index];
        dateLabels[index].setTypeface(emphasis);
        entry.getChildAt(0).setSelected(true);
        LinearLayout detail = column();
        Reading noon = day.hours.get(day.hours.size() / 2);
        field(detail, "Wind", strength(noon.speed) + ", " + speed(noon.speed, mph)
                + " " + speedUnit() + " " + compass(noon.direction, false));
        field(detail, "Humidity", number(noon.humidity) + "%");
        field(detail, "UV index", uv(day.maxUV));
        field(detail, "Sunrise/sunset", daylightTimes(day));
        List<Reading> samples = new ArrayList<>();
        for (Reading hour : weather.hours) {
            int h = hour.time.getHour();
            if (h % 2 == 1 && (hour.time.toLocalDate().equals(day.date)
                    || (h < 6 && hour.time.toLocalDate().equals(day.date.plusDays(1)))))
                samples.add(hour);
        }
        HorizontalScrollView chart = strip(samples, COMPACT, 100);
        detail.addView(chart, MATCH, dp(100));
        entry.addView(detail, MATCH, WRAP);
        chart.post(() -> chart.scrollTo(dp(3 * 44), 0));
        if (reveal) entry.post(() -> entry.requestRectangleOnScreen(
                new Rect(0, 0, entry.getWidth(), entry.getHeight())));
    }

    private String daylightTimes(Day day) {
        return day.normalDay() ? clock.format(day.sunrise) + ", " + clock.format(day.sunset) : "–";
    }

    private void source(LinearLayout body) {
        TextView link = label("Open-Meteo", 12, GREY);
        link.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        pad(link, 16, 0, 16, 0);
        tap(
                link,
                () -> {
                    Intent intent =
                            new Intent(Intent.ACTION_VIEW, Uri.parse("https://open-meteo.com/"));
                    try {
                        context.startActivity(intent);
                    } catch (android.content.ActivityNotFoundException ignored) {
                        Toast.makeText(context, "Forecast by Open-Meteo", Toast.LENGTH_SHORT)
                                .show();
                    }
                });
        body.addView(link, MATCH, dp(44));
    }

    private void section(LinearLayout body, String title) {
        TextView name = label(title, 14, INK);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        pad(name, 24, 25, 24, 20);
        body.addView(name, MATCH, WRAP);
    }

    private void field(LinearLayout body, String name, String value) {
        LinearLayout row = row();
        pad(row, 24, 3, 24, 3);
        row.addView(label(name, 14, GREY), weight(WRAP));
        row.addView(label(value, 14, INK), weight(WRAP));
        body.addView(row, MATCH, WRAP);
    }

    private void details(LinearLayout body, Reading h, Day d, boolean current) {
        section(body, current ? "Current details" : "Details");
        if (current) {
            field(body, "Humidity", number(h.humidity) + "%");
            field(body, "Dew point", temp(h.dew) + (fahrenheit ? "F" : "C"));
            field(
                    body,
                    "Pressure",
                    Double.isFinite(h.pressure)
                            ? String.format(Locale.UK, "%,d mBar", Math.round(h.pressure))
                            : "–");
            field(body, "UV index", uv(h.uv));
            field(body, "Visibility", distance(h.visibility));
        } else {
            field(body, "Humidity", number(h.humidity) + "%");
            field(body, "UV index", uv(d.maxUV));
            field(body, "Chance of rain", number(d.chance) + "%");
            field(body, "Sunrise/sunset", daylightTimes(d));
        }
        source(body);
        body.addView(line());
    }

    private void charts(
            LinearLayout body, Day d, List<Reading> hours, Reading sample, boolean current) {
        section(body, "Precipitation");
        LinearLayout row = row();
        pad(row, 24, 0, 0, 0);
        LinearLayout labels = column();
        labels.addView(label("Chance", 11, GREY), MATCH, dp(24));
        TextView volume = label("Volume\n(mm)", 11, GREY);
        pad(volume, 0, 17, 0, 0);
        labels.addView(volume, MATCH, dp(52));
        row.addView(labels, dp(56), dp(108));
        row.addView(strip(hours, PRECIPITATION, 108), weight(dp(108)));
        body.addView(row);
        LinearLayout total = row();
        pad(total, 24, 13, 24, 32);
        total.addView(label("Total daily volume  ", 14, GREY));
        total.addView(label(volume(d.rain) + " mm", 14, INK));
        body.addView(total);
        body.addView(line());
        section(body, "Wind");
        Drawing wind =
                new Drawing(
                        speed(sample.speed, mph)
                                + " "
                                + speedUnit()
                                + " from "
                                + compass(sample.direction, true)) {
                    @Override
                    void drawWeather(Canvas c) {
                        String value = speed(sample.speed, mph);
                        text(
                                c,
                                value,
                                24,
                                54,
                                50,
                                windColour(sample.speed),
                                Paint.Align.LEFT,
                                regular);
                        float x = 24 + p.measureText(value) + 7;
                        arrow(c, x + 15, 24, 14, sample.direction);
                        left(c, speedUnit(), x, 54, 14, GREY);
                        left(c, strength(sample.speed), x + 59, 31, 23, INK);
                        left(
                                c,
                                (current ? "Now" : "Noon")
                                        + " · From "
                                        + compass(sample.direction, true),
                                x + 59,
                                54,
                                14,
                                GREY);
                    }
                };
        body.addView(wind, MATCH, dp(74));
        LinearLayout speedStrip = row();
        pad(speedStrip, 18, 0, 0, 24);
        speedStrip.addView(strip(hours, WIND, 113), weight(dp(113)));
        body.addView(speedStrip);
        body.addView(line());
        section(body, "Sunrise & sunset");
        if (d.normalDay()) {
            body.addView(sunPlot(d, current), MATCH, dp(210));
            int length = minutes(d.sunset) - minutes(d.sunrise);
            durationRow(body, "Length of day", duration(length));
            if (current)
                durationRow(
                        body,
                        "Remaining daylight",
                        duration(
                                Math.max(
                                        0,
                                        Math.min(
                                                length,
                                                minutes(d.sunset)
                                                        - minutes(
                                                                weather.now.time.toLocalTime())))));
        } else {
            TextView polar = label("No complete sunrise and sunset pair for this day", 14, GREY);
            pad(polar, 24, 4, 24, 12);
            body.addView(polar);
        }
        View spacer = new View(context);
        body.addView(spacer, MATCH, dp(30));
    }

    private void durationRow(LinearLayout body, String title, String value) {
        LinearLayout row = row();
        pad(row, 24, 4, 24, 4);
        row.addView(label(title, 14, GREY));
        TextView time = label(value, 14, INK);
        pad(time, 8, 0, 0, 0);
        row.addView(time);
        body.addView(row);
    }

    private int windColour(double kmh) {
        return kmh >= 50
                ? 0xffef9739
                : kmh >= 34 ? 0xffa7ad48 : kmh >= 20 ? 0xff51a399 : 0xff489adb;
    }

    private final class Strip extends HorizontalScrollView {
        private float downX, downY;

        Strip() {
            super(ForecastViews.this.context);
            setHorizontalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent event) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                downX = event.getX();
                downY = event.getY();
                getParent().requestDisallowInterceptTouchEvent(true);
            } else if (event.getActionMasked() == MotionEvent.ACTION_MOVE
                    && Math.abs(event.getY() - downY) > Math.abs(event.getX() - downX)
                    && Math.abs(event.getY() - downY) > dp(5)) {
                getParent().requestDisallowInterceptTouchEvent(false);
            }
            return super.dispatchTouchEvent(event);
        }
    }

    private HorizontalScrollView strip(List<Reading> hours, int mode, int height) {
        HorizontalScrollView scroll = new Strip();
        int cell = mode == HOURLY ? 48 : 44;
        double min = Double.POSITIVE_INFINITY, max = Double.NEGATIVE_INFINITY;
        StringBuilder description = new StringBuilder();
        for (Reading h : hours) {
            if (Double.isFinite(h.temperature)) {
                double t = displayedTemperature(h.temperature, fahrenheit);
                min = Math.min(min, t);
                max = Math.max(max, t);
            }
            description
                    .append(clock.format(h.time))
                    .append(" ")
                    .append(
                            mode == HOURLY || mode == COMPACT
                                    ? temp(h.temperature) + " " + h.description
                                    : mode == PRECIPITATION
                                            ? number(h.chance) + "% rain, " + hourlyVolume(h.precipitation) + " mm"
                                            : speed(h.speed, mph) + " " + speedUnit())
                    .append(". ");
        }
        final double low = min, range = Math.max(max - min, 5);
        Drawing chart =
                new Drawing(description.toString()) {
                    final float[] points = new float[hours.size()];

                    @Override
                    protected void onMeasure(int widthSpec, int heightSpec) {
                        // HorizontalScrollView measures its child with an unbounded width.
                        setMeasuredDimension(dp(cell * hours.size()), dp(height));
                    }

                    @Override
                    void drawWeather(Canvas c) {
                        if (hours.isEmpty()) return;
                        if (mode == HOURLY) {
                            Path path = new Path();
                            path.moveTo(0, h - 29);
                            for (int i = 0; i < hours.size(); i++) {
                                double t = displayedTemperature(hours.get(i).temperature, fahrenheit);
                                points[i] =
                                        h
                                                - 102
                                                - (float)
                                                                (Double.isFinite(t)
                                                                        ? (t - low) / range
                                                                        : 0)
                                                        * (h - 134);
                                if (i == 0) path.lineTo(0, points[i]);
                                path.lineTo((i + .5f) * cell, points[i]);
                            }
                            path.lineTo(w, points[hours.size() - 1]);
                            path.lineTo(w, h - 29);
                            path.close();
                            p.setShader(
                                    new LinearGradient(
                                            0,
                                            h - 110,
                                            0,
                                            h - 29,
                                            0x44ffffff,
                                            0x03ffffff,
                                            Shader.TileMode.CLAMP));
                            c.drawPath(path, p);
                            p.setShader(null);
                            p.setColor(0x22000000);
                            p.setStrokeWidth(1);
                            c.drawLine(0, h - 29, w, h - 29, p);
                        }
                        for (int i = 0; i < hours.size(); i++) {
                            Reading hour = hours.get(i);
                            float x = (i + .5f) * cell;
                            if (mode == COMPACT) {
                                centre(c, temp(hour.temperature), x, 28, 14, INK);
                                Artwork.icon(c, p, x, 49, 32, hour.type, hour.code, true, hour.daylight);
                                centre(c, clock.format(hour.time), x, 80, 12, GREY);
                            } else if (mode == HOURLY) {
                                centre(
                                        c,
                                        temp(hour.temperature),
                                        x,
                                        points[i] - 8,
                                        14,
                                        Color.WHITE);
                                if (hour.chance >= 30) {
                                    shadow();
                                    centre(c, number(hour.chance) + "%", x, h - 71, 12, aqua);
                                    p.clearShadowLayer();
                                }
                                Artwork.icon(c, p, x, h - 49, 32, hour.type, hour.code, false, hour.daylight);
                                centre(c, clock.format(hour.time), x, h - 8, 12, 0xb9000000);
                            } else if (mode == PRECIPITATION) {
                                centre(c, number(hour.chance) + "%", x, 17, 13, INK);
                                Path drop = Artwork.drop(x, 44, 10);
                                float amount = Double.isFinite(hour.precipitation)
                                        && hour.precipitation >= .01
                                        ? (float) Math.min(1, hour.precipitation / 2.5) : 0;
                                c.save();
                                c.clipPath(drop);
                                p.setColor(0xff64dfe9);
                                c.drawRect(x - 12, 56 - 26 * amount, x + 12, 58, p);
                                c.restore();
                                p.setColor(0xffd8dce1);
                                p.setStyle(Paint.Style.STROKE);
                                p.setStrokeWidth(1);
                                c.drawPath(drop, p);
                                centre(
                                        c,
                                        hourlyVolume(hour.precipitation),
                                        x,
                                        77,
                                        11,
                                        amount > 0 ? 0xff008799 : GREY);
                                centre(c, clock.format(hour.time), x, h - 5, 11, GREY);
                            } else {
                                float bar =
                                        (float)
                                                Math.min(
                                                        50,
                                                        Double.isFinite(hour.speed)
                                                                ? hour.speed * 1.2
                                                                : 0);
                                arrow(c, x, 17, 15, hour.direction);
                                centre(c, speed(hour.speed, mph), x, h - 32 - bar, 13, INK);
                                p.setColor(windColour(hour.speed));
                                c.drawRect(x - 16, h - 28 - bar, x + 16, h - 28, p);
                                centre(c, clock.format(hour.time), x, h - 8, 11, GREY);
                            }
                        }
                    }
                };
        chart.setOnTouchListener(
                new View.OnTouchListener() {
                    float start;

                    @Override
                    public boolean onTouch(View v, MotionEvent event) {
                        if (event.getActionMasked() == MotionEvent.ACTION_DOWN)
                            start = event.getX();
                        if (event.getActionMasked() == MotionEvent.ACTION_UP
                                && Math.abs(start - event.getX()) < dp(10)) {
                            int i = (int) (start / dp(cell));
                            if (i >= 0 && i < hours.size()) hourInfo(hours.get(i));
                        }
                        return true;
                    }
                });
        scroll.addView(chart, dp(cell * hours.size()), dp(height));
        return scroll;
    }

    private void hourInfo(Reading hour) {
        LinearLayout body = column();
        pad(body, 0, 12, 0, 0);
        field(body, "Temperature", temp(hour.temperature) + (fahrenheit ? "F" : "C"));
        field(body, "Feels like", temp(hour.feels));
        field(
                body,
                "Precipitation",
                number(hour.chance) + "% · "
                        + (hour.precipitation == 0 ? "0" : hourlyVolume(hour.precipitation)) + " mm");
        field(body, "Humidity", number(hour.humidity) + "%");
        field(
                body,
                "Wind",
                speed(hour.speed, mph) + " " + speedUnit() + " " + compass(hour.direction, false));
        new android.app.AlertDialog.Builder(context)
                .setTitle(
                        hour.time.format(DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.UK))
                                + "\n"
                                + hour.description)
                .setView(body)
                .setPositiveButton("OK", null)
                .show();
    }

    private void arrow(Canvas c, float x, float y, float size, double degrees) {
        if (!Double.isFinite(degrees)) return;
        c.save();
        c.translate(x, y);
        c.rotate((float) degrees + 180);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xff9ba6ab);
        Path shape = new Path();
        shape.moveTo(0, -size / 2);
        shape.lineTo(-size * .39f, size / 2);
        shape.lineTo(0, size * .2f);
        shape.lineTo(size * .39f, size / 2);
        shape.close();
        c.drawPath(shape, paint);
        c.restore();
    }

    private View sunPlot(Day day, boolean current) {
        final int rise = minutes(day.sunrise), set = minutes(day.sunset), mid = (rise + set) / 2;
        final int twilight = twilight(day.date, places.selected.latitude);
        final String dawn = twilight < 0 ? "–" : clock.format(day.sunrise.minusMinutes(twilight));
        final String dusk = twilight < 0 ? "–" : clock.format(day.sunset.plusMinutes(twilight));
        return new Drawing(
                "Sunrise "
                        + clock.format(day.sunrise)
                        + ", sunset "
                        + clock.format(day.sunset)
                        + ", dawn "
                        + dawn
                        + ", dusk "
                        + dusk) {
            @Override
            void drawWeather(Canvas c) {
                float l = 24, r = w - 24, span = r - l;
                float mark =
                        current
                                ? (minutes(weather.now.time.toLocalTime()) - rise)
                                        / (float) (set - rise)
                                : 1;
                float progress = Math.max(0, Math.min(1, .2f + mark * .6f));
                left(c, "Sunrise", l + 4, 15, 12, GREY);
                text(c, "Sunset", r, 15, 12, GREY, Paint.Align.RIGHT, regular);
                text(c, clock.format(day.sunrise), l, 47, 24, INK, Paint.Align.LEFT, thin);
                text(c, clock.format(day.sunset), r, 47, 24, INK, Paint.Align.RIGHT, thin);
                Path area = new Path();
                area.moveTo(l, 123);
                for (int i = 0; i <= 180; i++) {
                    float f = i / 180f, y = heightAt(f);
                    area.lineTo(l + span * f, y);
                }
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1);
                p.setColor(0xffe2e5e7);
                c.drawPath(area, p);
                c.drawLine(l, 123, r, 123, p);
                area.lineTo(r, 123);
                area.close();
                c.save();
                c.clipRect(l, 45, l + span * progress, 160);
                p.setStyle(Paint.Style.FILL);
                p.setShader(
                        new LinearGradient(
                                l,
                                0,
                                r,
                                0,
                                new int[] {
                                    0xff303770,
                                    0xff424683,
                                    0xff84b9ec,
                                    0xffc5dff5,
                                    0xff84b9ec,
                                    0xff424683,
                                    0xff303770
                                },
                                new float[] {0, .198f, .2f, .5f, .8f, .802f, 1},
                                Shader.TileMode.CLAMP));
                c.drawPath(area, p);
                p.setShader(null);
                c.restore();
                if (current && mark >= 0 && mark <= 1) {
                    p.setColor(0xfffbd659);
                    c.drawCircle(l + span * progress, heightAt(progress), 11, p);
                }
                text(c, "Horizon", r, 118, 12, GREY, Paint.Align.RIGHT, regular);
                String[] labels = {"Dawn", "Solar noon", "Dusk"};
                String[] values = {dawn, clock.format(LocalTime.of(mid / 60, mid % 60)), dusk};
                for (int i = 0; i < 3; i++) {
                    float x = l + span * (1 + 2 * i) / 6;
                    centre(c, labels[i], x, 173, 12, GREY);
                    centre(c, values[i], x, 194, 14, INK);
                }
            }

            float heightAt(float f) {
                if (f < .2f || f > .8f)
                    return 123 + 30 * (float) Math.cos(Math.min(f, 1 - f) * Math.PI / .4);
                return 123 - 64 * (float) Math.sin((f - .2) * Math.PI / .6);
            }
        };
    }
}
