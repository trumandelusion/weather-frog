package app.weatherfrog;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Locale;

/** The numbers correspond to the folders in the classic square illustration set. */
final class Conditions {
    private static final String[] LABELS = {
        "Unavailable",
        "Sunny",
        "Mostly sunny",
        "Partly cloudy",
        "Mostly cloudy",
        "Clear",
        "Mostly clear",
        "Partly cloudy",
        "Mostly cloudy",
        "Cloudy",
        "Drizzle",
        "Rain",
        "Heavy rain",
        "Snow flurries",
        "Snow showers",
        "Snow",
        "Blowing snow",
        "Heavy snow",
        "Sleet",
        "Sleet",
        "Wintry mix",
        "Thunderstorms",
        "Isolated thunderstorms",
        "Scattered thunderstorms",
        "Thunderstorms",
        "Windy",
        "Fog"
    };

    // Top of the sky, horizon, pinned toolbar. The original PNGs have transparent skies.
    private static final int[][] PALETTE = {
        {0x678599, 0xadc6ce, 0x486b80}, {0x499bdc, 0x5bb6e1, 0x3c80ae},
        {0x5aabe1, 0x75c8e4, 0x478cb5}, {0x69a9d5, 0x82bcde, 0x5c87a9},
        {0x73a6ce, 0x9bc5d4, 0x59839e}, {0x7453f2, 0x9d8ced, 0x5e41ba},
        {0x8269e1, 0x9a96df, 0x6655b1}, {0x9290de, 0x7e8bcc, 0x7374b1},
        {0x858dcc, 0x7084b0, 0x636f9f}, {0x8093a9, 0x98a7bd, 0x697d99},
        {0x68a7c4, 0x83b9d0, 0x50859f}, {0x5897b7, 0x75acc8, 0x477a96},
        {0x587fa5, 0x7a99b5, 0x416587}, {0x8aaac4, 0xc4d4e1, 0x66869e},
        {0x86a4ba, 0xb0c4d0, 0x63829b}, {0x789ebc, 0xc0d5e0, 0x587c96},
        {0x7395b5, 0xbccbd6, 0x507595}, {0x6e89a5, 0xa5b9cc, 0x536d88},
        {0x6586a5, 0x99aebc, 0x486a86}, {0x688ba5, 0x98b1c3, 0x4d6c83},
        {0x7896ae, 0xacc0cc, 0x57758d}, {0x8f527d, 0xb0759c, 0x713a62},
        {0x8c618f, 0xb67b9e, 0x704972}, {0x955a87, 0xb4779c, 0x744268},
        {0x914976, 0xb47598, 0x71375d}, {0x7a9eb7, 0xa2bccc, 0x5c7d97},
        {0x9f9690, 0xc2af9e, 0x796f6b}
    };

    static int colour(int type, int index) {
        return 0xff000000 | PALETTE[type][index];
    }

    static int type(int code, boolean day, double cloud, double wind) {
        if (code >= 0 && code <= 3) {
            if (wind >= 39) return 25;
            if (code == 3 && !(cloud < 94)) return 9;
            return 1 + code + (day ? 0 : 4);
        }
        switch (code) {
            case 45:
            case 48:
                return 26;
            case 51:
            case 53:
            case 55:
                return 10;
            case 56:
            case 57:
                return 20;
            case 61:
            case 63:
            case 80:
            case 81:
                return 11;
            case 65:
            case 82:
                return 12;
            case 66:
            case 67:
                return 19;
            case 71:
            case 77:
            case 85:
                return wind >= 39 ? 16 : 13;
            case 73:
            case 86:
                return wind >= 39 ? 16 : 15;
            case 75:
                return 17;
            case 95:
                return 22;
            case 96:
                return 23;
            case 99:
                return 24;
            default:
                return 0;
        }
    }

    static String label(int type, int code) {
        switch (code) {
            case 48:
                return "Freezing fog";
            case 56:
            case 57:
                return "Freezing drizzle";
            case 61:
                return "Light rain";
            case 66:
            case 67:
                return "Freezing rain";
            case 80:
                return "Scattered showers";
            case 81:
                return "Showers";
            case 82:
                return "Heavy showers";
            case 85:
            case 86:
                return "Snow showers";
            case 95:
            case 96:
                return "Thunderstorms";
            default:
                return LABELS[type];
        }
    }

    static String number(double n) {
        return Double.isFinite(n) ? Long.toString(Math.round(n)) : "–";
    }

    static double displayedTemperature(double c, boolean fahrenheit) {
        return Double.isFinite(c) ? Math.round(fahrenheit ? c * 1.8 + 32 : c) : Double.NaN;
    }

    static String temperature(double c, boolean fahrenheit) {
        return number(displayedTemperature(c, fahrenheit));
    }

    static String speed(double kmh, boolean mph) {
        return number(mph ? kmh / 1.609344 : kmh);
    }

    static String compass(double angle, boolean full) {
        if (!Double.isFinite(angle)) return "–";
        String[] labels =
                full
                        ? new String[] {
                            "north",
                            "north-east",
                            "east",
                            "south-east",
                            "south",
                            "south-west",
                            "west",
                            "north-west"
                        }
                        : new String[] {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return labels[Math.floorMod((int) Math.round(angle / 45), 8)];
    }

    static String strength(double speed) {
        if (!Double.isFinite(speed)) return "–";
        if (speed < 1) return "Calm";
        if (speed < 12) return "Light";
        if (speed < 20) return "Gentle";
        if (speed < 29) return "Moderate";
        if (speed < 39) return "Fresh";
        if (speed < 62) return "Strong";
        if (speed < 89) return "Gale";
        return "Storm";
    }

    static String uv(double uv) {
        if (!Double.isFinite(uv)) return "–";
        long u = Math.round(uv);
        return (u < 3
                        ? "Low"
                        : u < 6 ? "Moderate" : u < 8 ? "High" : u < 11 ? "Very high" : "Extreme")
                + ", "
                + u;
    }

    static String volume(double mm) {
        if (!Double.isFinite(mm)) return "–";
        if (mm > 0 && mm < 0.1) return "<0.1";
        return String.format(Locale.UK, "%.1f", mm);
    }

    static String hourlyVolume(double mm) {
        if (!Double.isFinite(mm) || mm <= 0) return "–";
        if (mm < .01) return "<0.01";
        return java.math.BigDecimal.valueOf(mm)
                .setScale(2, java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString();
    }

    static int minutes(LocalTime t) {
        return t.getHour() * 60 + t.getMinute();
    }

    static String duration(int m) {
        return m / 60 + "h " + m % 60 + "m";
    }

    // Civil twilight begins/ends with the sun six degrees below the horizon.
    // Estimate its duration relative to the API's sunrise and sunset, allowing
    // for polar daylight when the sun never crosses the twilight boundary.
    static int twilight(LocalDate date, double latitude) {
        double dec = 0.4091 * Math.sin(2 * Math.PI * (date.getDayOfYear() - 81) / 365.2422);
        double lat = Math.toRadians(latitude);
        double a = Math.sin(lat) * Math.sin(dec), b = Math.cos(lat) * Math.cos(dec);
        double civil = (Math.sin(Math.toRadians(-6)) - a) / b;
        double sun = (Math.sin(Math.toRadians(-0.833)) - a) / b;
        if (Math.abs(civil) > 1 || Math.abs(sun) > 1) return -1;
        return (int) Math.round(4 * Math.toDegrees(Math.acos(civil) - Math.acos(sun)));
    }

    private Conditions() {}
}
