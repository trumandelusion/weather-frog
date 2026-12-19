package app.weatherfrog;

import static app.weatherfrog.WeatherMotion.*;

final class WeatherMotionTest {
    private static int passed;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        passed++;
    }

    private static WeatherMotion sample(int code, boolean day, double wind, double bearing) {
        return new WeatherMotion(Conditions.type(code, day, 98, wind), code, wind, bearing);
    }

    private static WeatherMotion sample(int code) {
        return sample(code, true, 12, 270);
    }

    public static void main(String[] args) {
        int[] codes = {0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73,
                75, 77, 80, 81, 82, 85, 86, 95, 96, 99};
        for (int code : codes) {
            for (boolean day : new boolean[] {false, true}) {
                for (int speed : new int[] {0, 12, 27, 46, 100}) {
                    WeatherMotion m = sample(code, day, speed, 270);
                    check(m.sunshine + m.stars + m.haze + m.rain + m.snow > 0 || m.gusts,
                            "No motion for " + code);
                    check(day ? m.stars == 0 : m.sunshine == 0, "Sun or stars at wrong time");
                    check(m.crosswind >= 0 && m.crosswind <= 1, "Invalid westerly");
                    check(m.intervalMs >= 33, "Too many frames");
                    check((m.rain > 0 || m.snow > 0) == (code >= 51), "Precipitation mismatch");
                }
            }
        }
        check(sample(51).rain < sample(55).rain && sample(55).rain < sample(61).rain
                && sample(61).rain < sample(63).rain && sample(63).rain < sample(65).rain,
                "Rain intensity");
        check(sample(71).snow < sample(73).snow && sample(73).snow < sample(75).snow,
                "Snow intensity");
        check(sample(0).sunshine > sample(2).sunshine && sample(3).sunshine == 0, "Sun intensity");
        check(sample(0, false, 0, 0).stars > 0 && sample(45).haze > 0, "Night and mist");
        check(sample(67).rain > 0 && sample(67).snow > 0, "Mixed precipitation");
        check(sample(95).rain > 0 && sample(95).snow == 0, "Thunderstorm");
        check(sample(0, true, 30, 90).crosswind < 0, "Wind from the east");
        WeatherMotion missing = sample(0, true, Double.NaN, Double.NaN);
        check(missing.crosswind == 0 && missing.wind == 0 && !missing.gusts, "Unknown wind");
        check(count(0, 260000) == 0, "Clear skies");
        check(count(.2f, 260000) < count(.8f, 260000), "Density");
        check(count(1, 10000000) == count(1, Float.MAX_VALUE), "Tablet particle cap");
        check(wrap(-1, 100) == 99 && wrap(100, 100) == 0 && wrap(155, 100) == 55,
                "Position wrapping");
        System.out.println(passed + " weather overlay checks passed.");
    }
}
