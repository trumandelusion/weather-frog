package app.weatherfrog;

import static app.weatherfrog.Conditions.*;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class ConditionsTest {
    private static int checks;

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    public static void main(String[] args) throws Exception {
        int[][] wmo = {
            {0, 1}, {1, 2}, {2, 3}, {3, 9}, {45, 26}, {48, 26}, {51, 10}, {53, 10}, {55, 10},
            {56, 20}, {57, 20}, {61, 11}, {63, 11}, {65, 12}, {66, 19}, {67, 19}, {71, 13},
            {73, 15}, {75, 17}, {77, 13}, {80, 11}, {81, 11}, {82, 12}, {85, 13}, {86, 15},
            {95, 22}, {96, 23}, {99, 24}, {-1, 0}
        };
        Set<Integer> groups = new TreeSet<>();
        for (int[] row : wmo) {
            int code = row[0];
            check(type(code, true, 98, 8) == row[1], "Unexpected type for " + code);
            for (boolean day : new boolean[] {true, false}) {
                for (int wind : new int[] {0, 20, 43}) {
                    for (int cloud : new int[] {20, 82, 100}) {
                        int type = type(code, day, cloud, wind);
                        groups.add(type);
                        check(!label(type, code).isEmpty(), "Label missing for " + code);
                        check((colour(type, 0) >>> 24) == 255, "Sky not opaque");
                    }
                }
            }
        }
        check(type(0, false, 0, 2) == 5, "Clear night");
        check(type(2, false, 45, 0) == 7, "Partly cloudy night");
        check(type(3, false, 85, 0) == 8, "Mostly cloudy night");
        check(type(3, true, 80, 0) == 4, "Mostly cloudy day");
        check(type(0, true, 0, 55) == 25, "Windy day");
        check(type(73, true, 90, 47) == 16, "Blowing snow");
        check(type(95, true, 100, 72) == 22, "Storm priority");
        check(temperature(-40, true).equals("-40"), "Negative temperature");
        check(temperature(0, true).equals("32"), "Freezing");
        check(temperature(12.3, false).equals("12"), "Celsius");
        check(!number(Double.NaN).equals("0"), "Missing data");
        check(speed(16.09344, true).equals("10"), "Wind conversion");
        check(compass(360, true).equals("north") && compass(225, false).equals("SW"), "Compass");
        check(uv(2.7).equals("Moderate, 3"), "UV");
        check(volume(.03).equals("<0.1"), "Trace rain");
        check(hourlyVolume(0).equals("–"), "Dry hour");
        check(hourlyVolume(Double.NaN).equals("–"), "Missing hourly rain");
        check(hourlyVolume(.005).equals("<0.01"), "Trace hourly rain");
        check(hourlyVolume(.01).equals("0.01"), "Hundredth of a millimetre");
        check(hourlyVolume(.8).equals("0.8") && hourlyVolume(1).equals("1"), "Hourly amounts");
        check(displayedTemperature(11.9, false) == displayedTemperature(12.4, false),
                "Equal temperature labels have equal chart heights");
        check(displayedTemperature(0, true) == 32, "Fahrenheit chart scale");
        LocalDate summer = LocalDate.of(2026, 6, 21);
        check(twilight(summer, 78) == -1, "Polar day");
        check(twilight(summer, 51.5) > 40 && twilight(summer, 51.5) < 55, "London twilight");
        File[] images =
                new File("app/src/main/assets/scenes")
                        .listFiles((folder, name) -> name.endsWith(".png"));
        check(images != null && images.length == 106, "Expected the full 106-image set");
        Set<Integer> available = new TreeSet<>();
        try (ZipFile apk = new ZipFile("dist/Weather-Frog.apk")) {
            for (File art : images) {
                available.add(Integer.parseInt(art.getName().substring(0, 2)));
                ZipEntry entry = apk.getEntry("assets/scenes/" + art.getName());
                check(
                        entry != null
                                && Arrays.equals(
                                        Files.readAllBytes(art.toPath()),
                                        apk.getInputStream(entry).readAllBytes()),
                        "APK illustration mismatch: " + art.getName());
            }
            Set<Integer> wide = new TreeSet<>();
            apk.stream()
                    .map(ZipEntry::getName)
                    .filter(n -> n.startsWith("assets/landscape/") && n.endsWith(".webp"))
                    .forEach(
                            n -> {
                                String file = n.substring("assets/landscape/".length());
                                wide.add(Integer.parseInt(file.substring(0, 2)));
                                check(
                                        apk.getEntry(
                                                        "assets/scenes/"
                                                                + file.replace(".webp", ".png"))
                                                != null,
                                        "Unpaired landscape file " + n);
                            });
            check(wide.equals(available), "Missing landscape weather groups");
            check(apk.getEntry("classes.dex") != null, "Missing Android classes");
        }
        check(
                groups.equals(available),
                "Mismatch between scene groups and conditions: " + groups + " / " + available);
        System.out.printf(
                Locale.UK,
                "%d checks passed, including %d scene groups and %d original illustrations.%n",
                checks,
                groups.size(),
                images.length);
    }
}
