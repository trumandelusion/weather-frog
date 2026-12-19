package app.weatherfrog;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

/** A separate sample sky so trying an effect can never change the live forecast. */
final class WeatherPreview extends Ui {
    private static final String[] NAMES = {
        "Rain", "Snow", "Sunshine", "Wind", "Starlight", "Fog", "Sleet"
    };
    private static final int[] CODES = {63, 73, 0, 2, 0, 45, 67};
    private final FrameLayout sample = new FrameLayout(context);
    private final TextView name = label("", 16, INK);
    private final Switch toggle = new Switch(context);
    private int index;

    WeatherPreview(Context context, boolean initial) {
        super(context);
        toggle.setChecked(initial);
        toggle.setText("Weather effects");
        toggle.setTextSize(19);
        toggle.setTextColor(INK);
        toggle.setTypeface(medium);
        toggle.setOnCheckedChangeListener((button, checked) -> show(index));
    }

    boolean enabled() {
        return toggle.isChecked();
    }

    View content() {
        LinearLayout box = column();
        pad(toggle, 22, 8, 20, 0);
        box.addView(toggle, MATCH, dp(58));
        String note = ValueAnimator.areAnimatorsEnabled()
                ? "Effects on Today follow the current weather."
                : "Animations are paused by Android.";
        TextView hint = label(note, 14, 0xff5f6368);
        pad(hint, 22, 0, 22, 18);
        box.addView(hint, MATCH, WRAP);
        box.addView(sample, MATCH, dp(164));
        LinearLayout choices = row();
        name.setGravity(Gravity.CENTER);
        name.setTypeface(medium);
        name.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        choices.addView(arrow(-1), dp(60), MATCH);
        choices.addView(name, weight(MATCH));
        choices.addView(arrow(1), dp(60), MATCH);
        box.addView(choices, MATCH, dp(52));
        show(0);
        ScrollView scroll = new ScrollView(context);
        scroll.addView(box, MATCH, WRAP);
        return scroll;
    }

    private View arrow(int direction) {
        View button = glyph("back");
        button.setContentDescription(direction < 0 ? "Previous effect" : "Next effect");
        if (direction > 0) button.setScaleX(-1);
        tap(button, () -> show(index + direction));
        return button;
    }

    private void show(int position) {
        index = Math.floorMod(position, CODES.length);
        name.setText(NAMES[index] + " preview");
        int code = CODES[index];
        int wind = index == 3 ? 46 : 17;
        int type = Conditions.type(code, index != 4, 20, wind);
        sample.removeAllViews();
        sample.addView(new View(context) {
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                Artwork.sky(c, paint, getWidth(), getHeight(), type);
                Artwork.icon(c, paint, getWidth() - dp(54), dp(37), dp(49), type, code, false);
            }
        }, MATCH, MATCH);
        if (enabled()) {
            WeatherMotion motion = new WeatherMotion(type, code, wind, 70);
            sample.addView(new WeatherOverlay(context, motion, true), MATCH, MATCH);
        }
    }
}
