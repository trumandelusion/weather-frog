package app.weatherfrog;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

final class Places {
    static final class Place {
        final String name, region;
        final double latitude, longitude;

        Place(String name, String region, double latitude, double longitude) {
            this.name = name;
            this.region = region;
            this.latitude = latitude;
            this.longitude = longitude;
        }

        String key() {
            return String.format(Locale.ROOT, "%.4f,%.4f", latitude, longitude);
        }

        String label() {
            return name + (region.isEmpty() ? "" : ", " + region);
        }

        String encode() {
            return new JSONArray()
                    .put(name)
                    .put(region)
                    .put(Double.toString(latitude))
                    .put(Double.toString(longitude))
                    .toString();
        }

        static Place decode(String value) throws JSONException {
            JSONArray a = new JSONArray(value);
            return new Place(a.getString(0), a.getString(1), a.getDouble(2), a.getDouble(3));
        }
    }

    private static final Place LONDON = new Place("London", "UK", 51.50853, -0.12574);
    private static final String FIELDS =
            "temperature_2m,apparent_temperature,relative_humidity_2m,"
                + "dew_point_2m,weather_code,is_day,wind_speed_10m,wind_direction_10m,pressure_msl,"
                + "cloud_cover,precipitation,uv_index,visibility";
    private static final String DAILY =
            "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max,precipitation_sum,uv_index_max,wind_speed_10m_max";

    final SharedPreferences prefs;
    private final SharedPreferences cache;
    Place selected;
    boolean usingLocation;
    final List<Place> saved = new ArrayList<>();

    Places(Context context) {
        prefs = context.getSharedPreferences("preferences", Context.MODE_PRIVATE);
        cache = context.getSharedPreferences("forecasts", Context.MODE_PRIVATE);
        selected = LONDON;
        try {
            selected = Place.decode(prefs.getString("selected", LONDON.encode()));
            usingLocation = prefs.getBoolean("usingLocation", false);
            JSONArray places = new JSONArray(prefs.getString("places", "[]"));
            for (int i = 0; i < places.length(); i++) saved.add(Place.decode(places.getString(i)));
        } catch (JSONException ignored) {
        }
    }

    boolean isSaved(Place p) {
        String key = p.key();
        for (Place place : saved) if (place.key().equals(key)) return true;
        return false;
    }

    synchronized void choose(Place p, boolean currentLocation) {
        if (!selected.key().equals(p.key()) && !isSaved(selected)) forgetForecast(selected);
        selected = p;
        usingLocation = currentLocation;
        persist();
    }

    boolean saveSelected() {
        if (isSaved(selected)) return true;
        if (saved.size() >= 20) return false;
        saved.add(selected);
        persist();
        return true;
    }

    void remove(Place p) {
        saved.remove(p);
        if (!selected.key().equals(p.key())) forgetForecast(p);
        persist();
    }

    private void forgetForecast(Place p) {
        cache.edit().remove(p.key()).remove(p.key() + "/at").apply();
    }

    private void persist() {
        JSONArray list = new JSONArray();
        for (Place p : saved) list.put(p.encode());
        prefs.edit()
                .putString("selected", selected.encode())
                .putBoolean("usingLocation", usingLocation)
                .putString("places", list.toString())
                .apply();
    }

    Forecast cached(Place place) {
        String body = cache.getString(place.key(), null);
        if (body == null) return null;
        try {
            return new Forecast(body, cache.getLong(place.key() + "/at", 0));
        } catch (Exception badCache) {
            return null;
        }
    }

    Forecast load(Place p) throws IOException, JSONException {
        String url =
                "https://api.open-meteo.com/v1/forecast?latitude="
                        + p.latitude
                        + "&longitude="
                        + p.longitude
                        + "&timezone=auto&forecast_days=10&current="
                        + FIELDS
                        + "&hourly="
                        + FIELDS
                        + ",precipitation_probability&daily="
                        + DAILY;
        String json = request(url);
        Forecast weather = new Forecast(json, System.currentTimeMillis());
        synchronized (this) {
            // A slow response for a town left behind must not recreate its cache.
            if (p.key().equals(selected.key()))
                cache.edit().putString(p.key(), json).putLong(p.key() + "/at", weather.fetchedAt).apply();
        }
        return weather;
    }

    static List<Place> search(String query) throws IOException, JSONException {
        String town = query.split(",", 2)[0].trim();
        String json =
                request(
                        "https://geocoding-api.open-meteo.com/v1/search?name="
                                + URLEncoder.encode(town, "UTF-8")
                                + "&count=15&language=en&format=json");
        JSONArray results = new JSONObject(json).optJSONArray("results");
        List<Place> places = new ArrayList<>();
        if (results == null) return places;
        for (int i = 0; i < results.length(); i++) {
            JSONObject obj = results.getJSONObject(i);
            String country = obj.optString("country_code");
            if (country.equals("GB")) country = "UK";
            String region = obj.optString("admin1");
            if (country.equals("UK") && obj.has("admin2")) region = obj.getString("admin2");
            String name = obj.getString("name");
            if (region.isEmpty() || region.equals(name) || region.equals("Greater " + name))
                region = country;
            else if (!country.isEmpty()) region += ", " + country;
            Place p =
                    new Place(name, region, obj.getDouble("latitude"), obj.getDouble("longitude"));
            if (query.contains(",")
                    && !region.toLowerCase(Locale.ROOT)
                            .contains(query.split(",", 2)[1].trim().toLowerCase(Locale.ROOT)))
                continue;
            places.add(p);
        }
        return places;
    }

    private static String request(String url) throws IOException {
        HttpsURLConnection conn = (HttpsURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(9000);
        conn.setReadTimeout(12000);
        conn.setRequestProperty("Accept", "application/json");
        conn.setRequestProperty("User-Agent", "WeatherFrog/1.2 (Android personal weather)");
        try {
            if (conn.getResponseCode() != 200)
                throw new IOException("HTTP " + conn.getResponseCode());
            try (BufferedReader reader =
                    new BufferedReader(new InputStreamReader(conn.getInputStream(), "UTF-8"))) {
                StringBuilder data = new StringBuilder();
                char[] buffer = new char[8192];
                int count;
                while ((count = reader.read(buffer)) != -1) {
                    data.append(buffer, 0, count);
                    if (data.length() > 2_000_000) throw new IOException("Unexpected data");
                }
                return data.toString();
            }
        } finally {
            conn.disconnect();
        }
    }
}
