package app.weatherfrog;

import static app.weatherfrog.Ui.*;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Icon;
import android.location.*;
import android.os.*;
import android.text.*;
import android.text.style.RelativeSizeSpan;
import android.text.style.SuperscriptSpan;
import android.util.Log;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;

import app.weatherfrog.Places.Place;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService network = Executors.newFixedThreadPool(3);
    private final ExecutorService geocoding = Executors.newSingleThreadExecutor();
    private final Runnable refreshCheck =
            new Runnable() {
                @Override
                public void run() {
                    if (!loading && weather != null && !weather.fresh()) refresh(false);
                    main.postDelayed(this, 60000);
                }
            };
    private Ui ui;
    private Ui.Header header;
    private Ui.Pager pager;
    private FrameLayout root;
    private LinearLayout content;
    private View savePrompt;
    private boolean offerSave;
    private ProgressBar progress;
    private TextView status;
    private Places places;
    private Artwork art;
    private Forecast weather;
    private ForecastViews pages;
    private boolean loading;
    private int requestId, detail = -1, searchId;
    private int restoreY;
    private LocationListener listener;
    private Dialog searchDialog;
    private Runnable locationTimeout;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        places = new Places(this);
        ui = new Ui(this);
        art = new Artwork(this);
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        else
            getWindow()
                    .getDecorView()
                    .setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                    | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
                                    | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        if (Build.VERSION.SDK_INT >= 29) getWindow().setNavigationBarContrastEnforced(true);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.WHITE);
        content = ui.column();
        root.addView(content, MATCH, MATCH);
        header = ui.new Header(this::openSearch, this::settings, this::switchTab);
        content.addView(header, MATCH, WRAP);
        status = ui.label("", 13, 0xff603b00);
        status.setBackgroundColor(0xffffefce);
        status.setGravity(Gravity.CENTER);
        ui.pad(status, 14, 10, 14, 10);
        status.setVisibility(View.GONE);
        ui.tap(status, () -> refresh(true));
        content.addView(status, MATCH, WRAP);
        pager = ui.new Pager(header);
        pager.setBackgroundColor(Color.WHITE);
        content.addView(pager, new LinearLayout.LayoutParams(MATCH, 0, 1));
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        root.addView(progress, MATCH, ui.dp(4));
        header.addOnLayoutChangeListener(
                (v, l, t, r, b, ol, ot, or, ob) -> progress.setTranslationY(b - ui.dp(3)));
        root.setOnApplyWindowInsetsListener(
                (v, insets) -> {
                    int left = insets.getSystemWindowInsetLeft(),
                            right = insets.getSystemWindowInsetRight();
                    int bottom = insets.getSystemWindowInsetBottom(),
                            top = insets.getSystemWindowInsetTop();
                    if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) {
                        DisplayCutout cut = insets.getDisplayCutout();
                        left = Math.max(left, cut.getSafeInsetLeft());
                        right = Math.max(right, cut.getSafeInsetRight());
                        top = Math.max(top, cut.getSafeInsetTop());
                    }
                    content.setPadding(left, 0, right, bottom);
                    header.setPadding(0, top, 0, 0);
                    // Three-button navigation needs a contrasting background on AOSP.
                    boolean buttons = bottom > ui.dp(32) || Math.max(left, right) > ui.dp(35);
                    root.setBackgroundColor(buttons ? Color.BLACK : Color.WHITE);
                    if (Build.VERSION.SDK_INT >= 30) {
                        int nav = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                        getWindow()
                                .getInsetsController()
                                .setSystemBarsAppearance(buttons ? 0 : nav, nav);
                    } else {
                        View decor = getWindow().getDecorView();
                        int flags = decor.getSystemUiVisibility();
                        int nav = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                        decor.setSystemUiVisibility(buttons ? flags & ~nav : flags | nav);
                    }
                    return insets.consumeSystemWindowInsets();
                });
        pager.addOnLayoutChangeListener(
                (v, l, t, r, b, ol, ot, or, ob) -> {
                    if ((b - t != ob - ot || r - l != or - ol) && weather != null)
                        pager.post(() -> render(true));
                });
        if (state != null) {
            pager.page = state.getInt("page");
            detail = state.getInt("detail", -1);
            restoreY = state.getInt("scroll");
        }
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher()
                    .registerOnBackInvokedCallback(
                            android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::back);
        }
        setTitleForPlace();
        refresh(false);
    }

    private void setTitleForPlace() {
        header.place.setText(places.selected.label());
        header.bar.setContentDescription("Search locations. " + places.selected.label());
    }

    private void switchTab(int which) {
        if (weather == null) return;
        if (which == pager.page && pager.track.getChildCount() > which) {
            ((ScrollView) pager.track.getChildAt(which)).smoothScrollTo(0, 0);
            if (detail >= 0 && which == 2) openDay(-1);
        } else pager.go(which, true);
    }

    private void openDay(int day) {
        detail = day == detail ? -1 : day;
        if (pages != null) pages.expandDay(detail, true);
    }

    @Override
    public void onBackPressed() {
        back();
    }

    private void back() {
        if (detail >= 0 && pager.page == 2) openDay(-1);
        else if (pager.page > 0) pager.go(0, true);
        else if (!moveTaskToBack(true)) finish();
    }

    private void render(boolean preserve) {
        if (weather == null || isDestroyed() || pager.getHeight() == 0) return;
        int height = pager.getHeight();
        int[] positions = new int[3];
        if (preserve)
            for (int i = 0; i < pager.track.getChildCount(); i++)
                positions[i] = pager.track.getChildAt(i).getScrollY();
        if (restoreY > 0) {
            positions[pager.page] = restoreY;
            restoreY = 0;
        }
        pages = new ForecastViews(ui, weather, places, art, height);
        header.showForecastTabs(true);
        header.colours[0] = Conditions.colour(weather.now.type, 2);
        header.colours[1] = Conditions.colour(weather.days.get(1).type, 2);
        header.colours[2] = 0xff2b5366;
        pager.track.removeAllViews();
        for (int i = 0; i < 3; i++) {
            PageScroll scroll = new PageScroll();
            View page = i == 0 ? pages.today(scroll)
                    : i == 1 ? pages.tomorrow() : pages.tenDays(detail, this::openDay);
            scroll.addView(page, MATCH, WRAP);
            pager.track.addView(scroll, pager.getWidth(), MATCH);
            int y = positions[i];
            if (y > 0) scroll.post(() -> scroll.scrollTo(0, y));
        }
        pager.go(pager.page, false);
        // Until the replacement track is laid out it may still be one page wide.
        pager.post(() -> pager.go(pager.page, false));
        if (offerSave) {
            offerSave = false;
            showSavePrompt();
        }
    }

    private final class PageScroll extends ScrollView {
        float x, y;
        boolean top;

        PageScroll() {
            super(MainActivity.this);
            setVerticalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        }

        @Override
        public boolean dispatchTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
                x = e.getX();
                y = e.getY();
                top = getScrollY() == 0;
            }
            if (e.getActionMasked() == MotionEvent.ACTION_UP
                    && top
                    && getScrollY() == 0
                    && e.getY() - y > ui.dp(94)
                    && Math.abs(e.getX() - x) < ui.dp(70)
                    && !loading) refresh(true);
            return super.dispatchTouchEvent(e);
        }
    }

    private void select(Place place, boolean currentLocation) {
        if (searchDialog != null) searchDialog.dismiss();
        cancelLocation();
        hideSavePrompt();
        places.choose(place, currentLocation);
        offerSave = !currentLocation && !places.isSaved(place);
        setTitleForPlace();
        weather = null;
        pages = null;
        detail = -1;
        pager.go(0, false);
        pager.track.removeAllViews();
        refresh(false);
    }

    private void hideSavePrompt() {
        if (savePrompt == null) return;
        root.removeView(savePrompt);
        savePrompt = null;
    }

    private void savePlace() {
        hideSavePrompt();
        if (places.saveSelected()) toast("Location added");
        else toast("Remove a saved place before adding another.");
    }

    private void showSavePrompt() {
        LinearLayout bar = ui.row();
        bar.setBackgroundColor(0xff323232);
        bar.setElevation(ui.dp(6));
        bar.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ui.pad(bar, 16, 0, 4, 0);
        bar.addView(ui.label("Add this location to your list?", 14, Color.WHITE), weight(WRAP));
        TextView add = ui.label("ADD", 14, 0xff8ab4f8);
        add.setTypeface(ui.medium);
        add.setGravity(Gravity.CENTER);
        ui.tap(add, this::savePlace);
        bar.addView(add, ui.dp(72), ui.dp(52));
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.BOTTOM);
        params.setMargins(content.getPaddingLeft(), 0, content.getPaddingRight(),
                content.getPaddingBottom());
        root.addView(bar, params);
        savePrompt = bar;
        bar.postDelayed(() -> {
            if (savePrompt == bar) hideSavePrompt();
        }, 8000);
    }

    private void refresh(boolean force) {
        final int id = ++requestId;
        final Place place = places.selected;
        boolean showCache = weather == null;
        loading = true;
        progress.setVisibility(View.VISIBLE);
        if (showCache) {
            status.setVisibility(View.GONE);
            LinearLayout wait = ui.column();
            wait.setGravity(Gravity.CENTER);
            wait.addView(new ProgressBar(this), ui.dp(34), ui.dp(34));
            TextView msg = ui.label("Getting the forecast…", 15, GREY);
            ui.pad(msg, 16, 18, 16, 0);
            wait.addView(msg);
            pager.track.removeAllViews();
            pager.track.addView(wait, Math.max(1, pager.getWidth()), MATCH);
        }
        network.execute(
                () -> {
                    Forecast saved = showCache ? places.cached(place) : null;
                    if (saved != null) {
                        boolean useSaved = !force && saved.fresh();
                        main.post(
                                () -> {
                                    if (id != requestId || isDestroyed()) return;
                                    weather = saved;
                                    render(false);
                                    if (useSaved) stopSpinner();
                                    else stale("Refreshing");
                                });
                        if (useSaved) return;
                    }
                    try {
                        Forecast result = places.load(place);
                        main.post(
                                () -> {
                                    if (id != requestId || isDestroyed()) return;
                                    boolean preserve = weather != null;
                                    weather = result;
                                    stopSpinner();
                                    status.setVisibility(View.GONE);
                                    render(preserve);
                                    if (force) toast("Forecast updated");
                                });
                    } catch (Exception e) {
                        Log.w(
                                "WeatherFrog",
                                "Forecast unavailable: " + e.getClass().getSimpleName());
                        main.post(
                                () -> {
                                    if (id != requestId || isDestroyed()) return;
                                    stopSpinner();
                                    if (weather != null) stale("Couldn’t update");
                                    else unavailable();
                                });
                    }
                });
    }

    private void stale(String reason) {
        status.setText(
                reason
                        + " · Saved forecast from "
                        + weather.now.time.format(
                                DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.UK))
                        + " · Tap to retry");
        status.setVisibility(View.VISIBLE);
    }

    private void unavailable() {
        header.colours[0] = Conditions.colour(0, 2);
        header.showForecastTabs(false);
        PageScroll scroll = new PageScroll();
        scroll.setFillViewport(true);
        FrameLayout error = new FrameLayout(this);
        error.setBackgroundColor(0xff4e696f);
        ImageView picture = new ImageView(this);
        picture.setImageBitmap(art.scene(null, false));
        picture.setScaleType(ImageView.ScaleType.FIT_END);
        error.addView(picture, MATCH, MATCH);
        LinearLayout message = ui.column();
        message.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView title = ui.label("Unable to show weather info for this location.", 16, Color.WHITE);
        title.setGravity(Gravity.CENTER);
        ui.pad(title, 20, 36, 20, 4);
        message.addView(title);
        TextView retry = ui.label("Try again", 14, Color.WHITE);
        retry.setTypeface(ui.medium);
        ui.pad(retry, 24, 14, 24, 14);
        ui.tap(retry, () -> refresh(true));
        message.addView(retry, WRAP, WRAP);
        error.addView(message, MATCH, WRAP);
        scroll.addView(error, MATCH, WRAP);
        pager.go(0, false);
        pager.track.removeAllViews();
        pager.track.addView(scroll, pager.getWidth(), MATCH);
    }

    private void stopSpinner() {
        loading = false;
        progress.setVisibility(View.GONE);
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!loading && weather != null && !weather.fresh()) refresh(false);
        main.postDelayed(refreshCheck, 60000);
    }

    @Override
    protected void onPause() {
        main.removeCallbacks(refreshCheck);
        super.onPause();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        out.putInt("page", pager.page);
        out.putInt("detail", detail);
        if (pager.track.getChildCount() > pager.page)
            out.putInt("scroll", pager.track.getChildAt(pager.page).getScrollY());
        super.onSaveInstanceState(out);
    }

    @Override
    protected void onDestroy() {
        ++requestId;
        ++searchId;
        cancelLocation();
        if (searchDialog != null) searchDialog.dismiss();
        network.shutdownNow();
        geocoding.shutdownNow();
        main.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void openSearch() {
        hideSavePrompt();
        Dialog dialog =
                searchDialog = new Dialog(this, android.R.style.Theme_Material_Light_NoActionBar);
        Window win = dialog.getWindow();
        win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout layout = ui.column();
        layout.setBackgroundColor(Color.WHITE);
        layout.setOnApplyWindowInsetsListener(
                (v, windows) -> {
                    v.setPadding(
                            windows.getSystemWindowInsetLeft(),
                            windows.getSystemWindowInsetTop(),
                            windows.getSystemWindowInsetRight(),
                            windows.getSystemWindowInsetBottom());
                    return windows;
                });
        LinearLayout field = ui.row();
        field.setElevation(ui.dp(3));
        field.setBackgroundColor(Color.WHITE);
        View back = ui.glyph("back");
        back.setContentDescription("Close search");
        ui.tap(back, dialog::dismiss);
        field.addView(back, ui.dp(56), MATCH);
        EditText input = new EditText(this);
        input.setTextSize(17);
        input.setTypeface(ui.sans);
        input.setBackground(null);
        input.setHint("Search places");
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.addView(input, Ui.weight(MATCH));
        View clear = ui.glyph("close");
        ui.tap(clear, () -> input.setText(""));
        clear.setContentDescription("Clear search");
        clear.setVisibility(View.GONE);
        field.addView(clear, ui.dp(52), MATCH);
        layout.addView(field, MATCH, ui.dp(60));
        ScrollView scroll = new ScrollView(this);
        LinearLayout results = ui.column();
        scroll.addView(results, MATCH, WRAP);
        layout.addView(scroll, MATCH, WRAP);
        // The keyboard search action may arrive before the geocoder finishes.
        Place[] firstMatch = new Place[1];
        boolean[] submit = new boolean[1];
        input.addTextChangedListener(
                new TextWatcher() {
                    public void beforeTextChanged(CharSequence s, int i, int n, int a) {}

                    public void onTextChanged(CharSequence s, int i, int before, int count) {}

                    public void afterTextChanged(Editable s) {
                        String query = s.toString().trim();
                        firstMatch[0] = null;
                        submit[0] = false;
                        clear.setVisibility(s.length() > 0 ? View.VISIBLE : View.GONE);
                        int generation = ++searchId;
                        results.removeAllViews();
                        scroll.scrollTo(0, 0);
                        if (query.length() < 2) {
                            savedPlaces(results);
                            return;
                        }
                        message(results, "Searching…");
                        main.postDelayed(
                                () -> {
                                    if (generation != searchId || isDestroyed()) return;
                                    network.execute(
                                            () -> {
                                                try {
                                                    List<Place> matches = Places.search(query);
                                                    main.post(
                                                            () -> {
                                                                if (generation != searchId
                                                                        || isDestroyed()) return;
                                                                results.removeAllViews();
                                                                if (matches.isEmpty())
                                                                    message(
                                                                            results,
                                                                            "No matches. Try a"
                                                                                + " nearby town.");
                                                                if (!matches.isEmpty()) {
                                                                    firstMatch[0] = matches.get(0);
                                                                    if (submit[0]) {
                                                                        select(firstMatch[0], false);
                                                                        return;
                                                                    }
                                                                }
                                                                for (Place p : matches)
                                                                    searchRow(results, p);
                                                            });
                                                } catch (Exception e) {
                                                    main.post(
                                                            () -> {
                                                                if (generation != searchId
                                                                        || isDestroyed()) return;
                                                                results.removeAllViews();
                                                                message(
                                                                        results,
                                                                        "Couldn’t search. Check"
                                                                            + " your connection.");
                                                                savedPlaces(results);
                                                            });
                                                }
                                            });
                                },
                                320);
                    }
                });
        input.setOnEditorActionListener(
                (v, action, event) -> {
                    if (action != EditorInfo.IME_ACTION_SEARCH) return false;
                    getSystemService(InputMethodManager.class)
                            .hideSoftInputFromWindow(v.getWindowToken(), 0);
                    if (firstMatch[0] != null) select(firstMatch[0], false);
                    else submit[0] = true;
                    return true;
                });
        savedPlaces(results);
        dialog.setContentView(layout);
        dialog.setOnDismissListener(
                d -> {
                    ++searchId;
                    searchDialog = null;
                    cancelLocation();
                });
        dialog.show();
        if (Build.VERSION.SDK_INT >= 30) {
            win.setDecorFitsSystemWindows(false);
            win.getInsetsController()
                    .setSystemBarsAppearance(
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        }
        input.requestFocus();
        input.post(
                () ->
                        getSystemService(InputMethodManager.class)
                                .showSoftInput(input, InputMethodManager.SHOW_IMPLICIT));
    }

    private void message(LinearLayout results, String message) {
        TextView name = ui.label(message, 14, GREY);
        ui.pad(name, 22, 18, 18, 14);
        results.addView(name, MATCH, WRAP);
    }

    private void savedPlaces(LinearLayout results) {
        savedPlaces(results, false);
    }

    private void savedPlaces(LinearLayout results, boolean managing) {
        results.removeAllViews();
        if (places.usingLocation) {
            locationRow(results, places.selected, true, false, false);
        } else {
            LinearLayout here = ui.row();
            here.addView(ui.glyph("gps"), ui.dp(52), ui.dp(58));
            here.addView(ui.label("Use current location", 16, BLUE));
            ui.tap(here, this::useLocation);
            results.addView(here, MATCH, WRAP);
            results.addView(ui.line());
            if (!places.isSaved(places.selected))
                locationRow(results, places.selected, false, true, false);
        }
        for (Place place : places.saved) {
            if (!managing && places.usingLocation && place.key().equals(places.selected.key())) continue;
            locationRow(results, place, false, false, managing);
        }
        if (places.saved.isEmpty()) return;
        TextView manage = ui.label(managing ? "Done" : "Manage", 14, BLUE);
        manage.setTypeface(ui.medium);
        manage.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
        ui.pad(manage, 20, 0, 20, 0);
        ui.tap(manage, () -> savedPlaces(results, !managing));
        results.addView(manage, MATCH, ui.dp(48));
    }

    private void locationRow(LinearLayout list, Place place, boolean here, boolean unsaved,
            boolean managing) {
        LinearLayout row = ui.row();
        ui.pad(row, 16, 0, 10, 0);
        LinearLayout names = ui.column();
        TextView name = ui.label(place.label(), 15, INK);
        ui.oneLine(name);
        names.addView(name);
        TextView time = ui.label(here ? "Your location" : "", 13, GREY);
        ui.oneLine(time);
        LinearLayout subtitle = ui.row();
        if (here) subtitle.addView(ui.glyph("gps"), ui.dp(22), ui.dp(18));
        subtitle.addView(time);
        names.addView(subtitle);
        row.addView(names, weight(WRAP));
        if (here) ui.tap(row, this::useLocation);
        else ui.tap(row, () -> select(place, false));
        LinearLayout forecast = ui.row();
        row.addView(forecast, WRAP, MATCH);
        if (unsaved) {
            TextView add = ui.label("Add", 14, BLUE);
            add.setGravity(Gravity.CENTER);
            ui.tap(add, () -> {
                savePlace();
                savedPlaces(list);
            });
            row.addView(add, ui.dp(52), MATCH);
        } else if (managing) {
            View remove = ui.glyph("close");
            remove.setContentDescription("Remove " + place.name + " from your places");
            ui.tap(remove, () -> {
                places.remove(place);
                savedPlaces(list, true);
            });
            row.addView(remove, ui.dp(48), MATCH);
        }
        list.addView(row, MATCH, ui.dp(76));
        View divider = ui.line();
        LinearLayout.LayoutParams line = (LinearLayout.LayoutParams) divider.getLayoutParams();
        line.setMargins(ui.dp(16), 0, ui.dp(16), 0);
        list.addView(divider);

        // Reuse the last forecast. Opening search must not send every saved location
        // to the weather service or parse ten days of hourly data on the UI thread.
        int generation = searchId;
        network.execute(() -> {
            Forecast cached = places.cached(place);
            if (cached == null) return;
            main.post(() -> {
                if (generation != searchId || isDestroyed() || row.getParent() != list) return;
                if (!here) time.setText(ZonedDateTime.now(cached.zone)
                        .format(DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.UK)));
                if (System.currentTimeMillis() - cached.fetchedAt > 60 * 60_000L) return;
                boolean fahrenheit = places.prefs.getBoolean("fahrenheit", false);
                String digits = Conditions.temperature(cached.now.temperature, fahrenheit);
                SpannableString reading = new SpannableString(digits + (fahrenheit ? "°F" : "°C"));
                reading.setSpan(new SuperscriptSpan(), digits.length(), reading.length(), 0);
                reading.setSpan(new RelativeSizeSpan(.5f), digits.length(), reading.length(), 0);
                TextView value = ui.label("", 24, GREY);
                value.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
                value.setText(reading);
                ui.pad(value, 4, 0, 12, 0);
                forecast.addView(value);
                forecast.addView(new Artwork.Symbol(this, cached.now.type, cached.now.code,
                        cached.now.daylight), ui.dp(28), ui.dp(28));
            });
        });
    }

    private void searchRow(LinearLayout list, Place place) {
        LinearLayout row = ui.row();
        row.addView(ui.glyph("pin"), ui.dp(56), MATCH);
        LinearLayout names = ui.column();
        TextView name = ui.label(place.name, 16, INK);
        ui.oneLine(name);
        names.addView(name);
        if (!place.region.isEmpty()) {
            TextView region = ui.label(place.region, 13, GREY);
            ui.oneLine(region);
            ui.pad(region, 0, 2, 0, 0);
            names.addView(region);
        }
        row.addView(names, weight(WRAP));
        ui.tap(row, () -> select(place, false));
        list.addView(row, MATCH, ui.dp(64));
    }

    private void useLocation() {
        if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.ACCESS_COARSE_LOCATION}, 17);
            return;
        }
        LocationManager manager = getSystemService(LocationManager.class);
        if (!manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            toast("Network location is off or unavailable. Search for a town instead.");
            return;
        }
        cancelLocation();
        toast("Finding your location…");
        listener =
                new LocationListener() {
                    @Override
                    public void onLocationChanged(Location l) {
                        if (listener != this) return;
                        cancelLocation();
                        double lat = Math.round(l.getLatitude() * 100) / 100.0,
                                lon = Math.round(l.getLongitude() * 100) / 100.0;
                        int generation = searchId;
                        geocoding.execute(
                                () -> {
                                    String town = "Current location";
                                    try {
                                        List<Address> result =
                                                new Geocoder(MainActivity.this, Locale.UK)
                                                        .getFromLocation(lat, lon, 1);
                                        if (result != null && !result.isEmpty()) {
                                            Address a = result.get(0);
                                            if (a.getLocality() != null) town = a.getLocality();
                                            else if (a.getSubAdminArea() != null)
                                                town = a.getSubAdminArea();
                                        }
                                    } catch (Exception ignored) {
                                    }
                                    Place place = new Place(town, "", lat, lon);
                                    main.post(
                                            () -> {
                                                if (generation == searchId && !isDestroyed())
                                                    select(place, true);
                                            });
                                });
                    }

                    @Override
                    public void onStatusChanged(String s, int status, Bundle b) {}

                    @Override
                    public void onProviderEnabled(String s) {}

                    @Override
                    public void onProviderDisabled(String s) {
                        cancelLocation();
                        toast("Location unavailable");
                    }
                };
        locationTimeout =
                () -> {
                    cancelLocation();
                    toast("Couldn’t find you. Try searching for a town.");
                };
        main.postDelayed(locationTimeout, 15000);
        try {
            Location recent = manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            if (recent != null
                    && SystemClock.elapsedRealtimeNanos() - recent.getElapsedRealtimeNanos()
                            < 600_000_000_000L) listener.onLocationChanged(recent);
            else
                manager.requestSingleUpdate(
                        LocationManager.NETWORK_PROVIDER, listener, Looper.getMainLooper());
        } catch (SecurityException ex) {
            cancelLocation();
            toast("Location permission unavailable");
        }
    }

    private void cancelLocation() {
        if (locationTimeout != null) main.removeCallbacks(locationTimeout);
        if (listener != null) {
            getSystemService(LocationManager.class).removeUpdates(listener);
            listener = null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == 17 && searchDialog != null) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED)
                useLocation();
            else toast("You can still search by town.");
        }
    }

    private boolean nightMenu() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    private View menuDivider() {
        View line = ui.line();
        if (nightMenu()) line.setBackgroundColor(0xff48494e);
        return line;
    }

    private void settings() {
        hideSavePrompt();
        int ink = nightMenu() ? 0xffe8eaed : INK;
        Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout body = ui.column();
        body.setBackground(ui.surface(nightMenu() ? 0xff2d2e30 : Color.WHITE, 8));
        LinearLayout title = ui.row();
        View close = ui.glyph("close", ink);
        close.setContentDescription("Close");
        ui.tap(close, d::dismiss);
        title.addView(close, ui.dp(56), MATCH);
        TextView brand = ui.label("Weather Frog", 22, ink);
        brand.setGravity(Gravity.CENTER);
        brand.setTypeface(ui.medium);
        title.addView(brand, weight(MATCH));
        title.addView(ui.profile(), ui.dp(56), MATCH);
        body.addView(title, MATCH, ui.dp(56));
        body.addView(menuDivider());
        setting(
                body,
                "temperature",
                "Temperature units",
                places.prefs.getBoolean("fahrenheit", false) ? "Fahrenheit" : "Celsius",
                () -> {
                    d.dismiss();
                    unitChoice(
                            "Temperature units",
                            "fahrenheit",
                            new String[] {"Celsius (°C)", "Fahrenheit (°F)"});
                });
        body.addView(menuDivider());
        ShortcutManager shortcuts = getSystemService(ShortcutManager.class);
        if (shortcuts != null && shortcuts.isRequestPinShortcutSupported())
            setting(
                    body,
                    "shortcut",
                    "Add to homescreen",
                    "",
                    () -> {
                        d.dismiss();
                        ShortcutInfo info =
                                new ShortcutInfo.Builder(this, "weather")
                                        .setShortLabel("Weather")
                                        .setIcon(
                                                Icon.createWithResource(this, R.mipmap.ic_launcher))
                                        .setIntent(
                                                new Intent(this, MainActivity.class)
                                                        .setAction(Intent.ACTION_VIEW))
                                        .build();
                        try {
                            shortcuts.requestPinShortcut(info, null);
                        } catch (IllegalStateException e) {
                            toast("Open the launcher to add a shortcut.");
                        }
                    });
        setting(
                body,
                "wind",
                "Wind speed",
                places.prefs.getBoolean("mph", false) ? "mph" : "km/h",
                () -> {
                    d.dismiss();
                    unitChoice(
                            "Wind speed",
                            "mph",
                            new String[] {"Kilometres per hour", "Miles per hour"});
                });
        setting(
                body,
                "effects",
                "Weather effects",
                places.prefs.getBoolean("effects", true) ? "On" : "Off",
                () -> {
                    d.dismiss();
                    weatherEffects();
                });
        setting(
                body,
                "refresh",
                "Refresh weather",
                "",
                () -> {
                    d.dismiss();
                    refresh(true);
                });
        body.addView(menuDivider());
        TextView about = ui.label("About this app", 13, nightMenu() ? 0xffbdc1c6 : GREY);
        about.setGravity(Gravity.CENTER);
        ui.tap(
                about,
                () -> {
                    d.dismiss();
                    new AlertDialog.Builder(this)
                            .setTitle("Weather Frog")
                            .setMessage(
                                    "A personal recreation of the three-tab weather screen.\n\n"
                                        + "Original Froggy illustrations © Google. This independent"
                                        + " app is not affiliated with Google.\n\n"
                                        + "Forecasts by Open-Meteo. Place search uses Open-Meteo"
                                        + " and GeoNames. Search terms and selected coordinates go"
                                        + " to Open-Meteo. Using current location also uses the"
                                        + " phone’s location services.\n\n"
                                        + "Pull down to refresh."
                                        + (weather == null ? "" : "\n\nForecast for "
                                                + weather.now.time.format(DateTimeFormatter.ofPattern(
                                                        "d MMM, HH:mm", Locale.UK))
                                                + " · " + weather.zone.getId().replace('_', ' ')))
                            .setPositiveButton("OK", null)
                            .show();
                });
        body.addView(about, MATCH, ui.dp(48));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(body, MATCH, WRAP);
        d.setContentView(scroll);
        Window window = d.getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setDimAmount(.60f);
        window.setGravity(Gravity.TOP);
        WindowManager.LayoutParams params = window.getAttributes();
        params.y = ui.dp(64);
        params.width = Math.min(content.getWidth() - ui.dp(32), ui.dp(420));
        window.setAttributes(params);
        d.show();
    }

    private void setting(LinearLayout list, String glyph, String name, String value,
            Runnable callback) {
        int ink = nightMenu() ? 0xffe8eaed : INK;
        int secondary = nightMenu() ? 0xffbdc1c6 : GREY;
        LinearLayout item = ui.row();
        ui.pad(item, 0, 0, 16, 0);
        item.addView(ui.glyph(glyph, ink), ui.dp(64), MATCH);
        TextView label = ui.label(name, 14, ink);
        label.setTypeface(ui.medium);
        item.addView(label, weight(WRAP));
        item.addView(ui.label(value, 14, secondary));
        ui.tap(item, callback);
        list.addView(item, MATCH, ui.dp(52));
    }

    private void weatherEffects() {
        boolean initial = places.prefs.getBoolean("effects", true);
        WeatherPreview preview = new WeatherPreview(this, initial);
        AlertDialog dialog =
                new AlertDialog.Builder(this)
                        .setView(preview.content())
                        .setPositiveButton("Done", null)
                        .create();
        dialog.setOnDismissListener(
                ignored -> {
                    if (initial == preview.enabled() || isDestroyed()) return;
                    places.prefs.edit().putBoolean("effects", preview.enabled()).apply();
                    View layer = pager.findViewById(R.id.weather_effects);
                    if (layer != null) layer.setVisibility(preview.enabled() ? View.VISIBLE : View.GONE);
                });
        dialog.show();
    }

    private void unitChoice(String title, String key, String[] names) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setSingleChoiceItems(
                        names,
                        places.prefs.getBoolean(key, false) ? 1 : 0,
                        (dialog, i) -> {
                            places.prefs.edit().putBoolean(key, i == 1).apply();
                            dialog.dismiss();
                            render(true);
                        })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
