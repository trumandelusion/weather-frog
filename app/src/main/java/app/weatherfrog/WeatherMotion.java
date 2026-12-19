package app.weatherfrog;

/** Relative intensities for the transparent layer, based on current conditions only. */
final class WeatherMotion {
    final int type;
    final float rain, snow, sunshine, stars, haze, wind, crosswind;
    final boolean gusts;
    final int intervalMs;

    WeatherMotion(int type, int code, double kmh, double bearing) {
        this.type = type;
        wind = Double.isFinite(kmh) ? clamp((float) kmh / 55) : 0;
        // Meteorological bearings describe where the wind comes from.
        crosswind = Double.isFinite(bearing) ? -wind * (float) Math.sin(Math.toRadians(bearing)) : 0;
        float drops = 0, flakes = 0;
        switch (type) {
            case 10: drops = code == 51 ? .20f : code == 55 ? .38f : .28f; break;
            case 11: drops = code == 61 || code == 80 ? .44f : .64f; break;
            case 12: drops = 1; break;
            case 13: flakes = .32f; break;
            case 14: case 15: flakes = .58f; break;
            case 16: flakes = .76f; break;
            case 17: flakes = 1; break;
            case 18: case 19: drops = .42f; flakes = .18f; break;
            case 20: drops = .28f; flakes = .30f; break;
            case 21: case 22: drops = .64f; break;
            case 23: drops = .78f; break;
            case 24: drops = 1; break;
        }
        rain = drops;
        snow = flakes;
        sunshine = type == 1 ? 1 : type == 2 ? .77f : type == 3 ? .42f : 0;
        stars = type == 5 ? 1 : type == 6 ? .82f : type == 7 ? .4f : 0;
        haze = type == 26 ? 1 : type == 9 ? .61f : type == 4 || type == 8 ? .43f : 0;
        gusts = type == 25 || (type > 0 && type <= 9 && wind >= 25f / 55);
        intervalMs = rain > 0 || snow > 0 || gusts ? 33 : 66;
    }

    static float clamp(float f) {
        return Math.max(0, Math.min(1, f));
    }

    static float wrap(float f, float period) {
        return f - period * (float) Math.floor(f / period);
    }

    // Use dp area, with limits for tiny previews and large tablets.
    static int count(float strength, float area) {
        if (strength <= 0) return 0;
        return Math.round((16 + clamp(strength) * 106) * Math.min(1.65f, Math.max(.38f, area / 260000)));
    }
}
