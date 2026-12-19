package app.weatherfrog;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

final class Forecast {
    final ZoneId zone;
    final Reading now;
    final List<Day> days = new ArrayList<>();
    final List<Reading> hours = new ArrayList<>();
    final long fetchedAt;
    static final long UPDATE_MS = 15 * 60_000L;

    static final class Reading {
        final LocalDateTime time;
        final double temperature, feels, humidity, dew, pressure, uv, visibility;
        final double precipitation, chance, speed, direction;
        final int code, type;
        final String description;
        final boolean daylight;

        private static double get(JSONObject data, int i, String field) {
            if (i < 0) return data.optDouble(field);
            JSONArray values = data.optJSONArray(field);
            return values == null ? Double.NaN : values.optDouble(i);
        }

        Reading(JSONObject data, int i) throws JSONException {
            time =
                    LocalDateTime.parse(
                            i < 0
                                    ? data.getString("time")
                                    : data.getJSONArray("time").getString(i));
            temperature = get(data, i, "temperature_2m");
            feels = get(data, i, "apparent_temperature");
            humidity = get(data, i, "relative_humidity_2m");
            dew = get(data, i, "dew_point_2m");
            pressure = get(data, i, "pressure_msl");
            uv = get(data, i, "uv_index");
            visibility = get(data, i, "visibility");
            precipitation = get(data, i, "precipitation");
            chance = get(data, i, "precipitation_probability");
            speed = get(data, i, "wind_speed_10m");
            direction = get(data, i, "wind_direction_10m");
            daylight = get(data, i, "is_day") == 1;
            double wmo = get(data, i, "weather_code");
            code = Double.isFinite(wmo) ? (int) wmo : -1;
            type = Conditions.type(code, daylight, get(data, i, "cloud_cover"), speed);
            description = Conditions.label(type, code);
        }
    }

    static final class Day {
        final LocalDate date;
        final double high, low, chance, rain, maxUV, wind;
        final int code, type;
        final String description;
        final LocalTime sunrise, sunset;
        final List<Reading> hours = new ArrayList<>();

        private static LocalTime event(JSONObject data, String name, int index)
                throws JSONException {
            JSONArray a = data.getJSONArray(name);
            if (a.isNull(index)) return null;
            return LocalDateTime.parse(a.getString(index)).toLocalTime();
        }

        Day(JSONObject data, int i) throws JSONException {
            date = LocalDate.parse(data.getJSONArray("time").getString(i));
            high = data.getJSONArray("temperature_2m_max").optDouble(i);
            low = data.getJSONArray("temperature_2m_min").optDouble(i);
            chance = data.getJSONArray("precipitation_probability_max").optDouble(i);
            rain = data.getJSONArray("precipitation_sum").optDouble(i);
            maxUV = data.getJSONArray("uv_index_max").optDouble(i);
            wind = data.getJSONArray("wind_speed_10m_max").optDouble(i);
            code = data.getJSONArray("weather_code").optInt(i, -1);
            type = Conditions.type(code, true, Double.NaN, wind);
            description = Conditions.label(type, code);
            sunrise = event(data, "sunrise", i);
            sunset = event(data, "sunset", i);
        }

        boolean normalDay() {
            return sunrise != null && sunset != null && sunset.isAfter(sunrise);
        }

        String rainNotice(LocalDateTime from, boolean includeLow) {
            double today = -1, tonight = -1;
            for (Reading h : hours) {
                if (from != null && h.time.isBefore(from.withMinute(0))) continue;
                if (Double.isNaN(h.chance)) continue;
                if (h.time.getHour() < 18) today = Math.max(today, h.chance);
                else tonight = Math.max(tonight, h.chance);
            }
            double p = from == null ? chance : Math.max(today, tonight);
            if (!(p > 0) || (!includeLow && p < 30)) return "";
            String period = from == null ? "" : tonight > today ? " tonight" : " today";
            if (p < 30)
                return "Low chance of precipitation" + period + " (" + Conditions.number(p) + "%)";
            return Conditions.number(p) + "% chance of precipitation" + period;
        }
    }

    Forecast(String json, long fetchedAt) throws JSONException {
        JSONObject data = new JSONObject(json);
        this.fetchedAt = fetchedAt;
        zone = ZoneId.of(data.getString("timezone"));
        now = new Reading(data.getJSONObject("current"), -1);
        JSONObject daily = data.getJSONObject("daily"), hourly = data.getJSONObject("hourly");
        for (int i = 0; i < daily.getJSONArray("time").length(); i++) days.add(new Day(daily, i));
        for (int i = 0; i < hourly.getJSONArray("time").length(); i++) {
            Reading h = new Reading(hourly, i);
            hours.add(h);
            for (Day day : days) if (day.date.equals(h.time.toLocalDate())) day.hours.add(h);
        }
        if (days.size() != 10 || !Double.isFinite(now.temperature) || now.type == 0)
            throw new JSONException("Incomplete forecast");
        for (Day d : days) if (d.hours.isEmpty()) throw new JSONException("Missing hourly data");
    }

    List<Reading> upcoming() {
        int first = 0;
        while (first < hours.size() && !hours.get(first).time.isAfter(now.time)) first++;
        return hours.subList(first, Math.min(hours.size(), first + 24));
    }

    boolean fresh() {
        long age = System.currentTimeMillis() - fetchedAt;
        // A download just before a model update should not delay the next interval.
        return age >= 0
                && age < UPDATE_MS
                && fetchedAt / UPDATE_MS == System.currentTimeMillis() / UPDATE_MS
                && days.get(0).date.equals(LocalDate.now(zone));
    }
}
