# Weather Frog

<p align="center">
  <picture>
    <source media="(prefers-reduced-motion: reduce)" srcset="docs/froggy-still.webp">
    <img src="docs/froggy.gif" width="600" alt="Froggy chases butterflies, spins a pinwheel, shelters from the rain, skates in the snow and watches a lantern rise at dusk.">
  </picture>
</p>

I made Weather Frog for fun to bring back Froggy and the three-tab Google Weather screen from 2021. It runs on Android 8.0 and later, with live forecasts and optional animated weather effects.

The clip above comes from the Weather Frog short film. In the app, rain falls, snow drifts and stars twinkle over the original still illustrations.

**This is an unofficial fan project.** I don’t own the rights to Google Weather, Froggy or the original illustrations. They belong to Google. Google has no involvement in this project.

## Install

[Download Weather Frog 1.2 for Android](https://github.com/trumandelusion/weather-frog/raw/refs/tags/v1.2/dist/Weather-Frog.apk) and open the APK on your phone. You can verify the download with the [SHA-256 checksum](https://github.com/trumandelusion/weather-frog/blob/v1.2/dist/Weather-Frog.apk.sha256).

Version 1.2 installs over 1.0 and 1.1 with the same signing identity. Choose **Update** to keep your places and settings. If Android asks, allow your file manager to install the APK. You can switch this permission off again after installation.

London is the starting forecast. Tap the search bar to switch towns or select **Use current location** for a one-off approximate fix. After a search, tap **Add** to save the town. You can also do this later from the search screen while that forecast is open. Up to 20 places are kept on your phone in the order you saved them. To remove one, tap **Manage** and then the cross beside its name. Removing a town leaves its forecast open until you choose another place.

## Use

<p align="center">
  <img src="dist/screenshots/1.2/Today.png" width="29%" alt="Froggy with today’s forecast">
  <img src="dist/screenshots/1.2/Tomorrow.png" width="29%" alt="Tomorrow’s hourly forecast">
  <img src="dist/screenshots/1.2/Starlight.png" width="29%" alt="Froggy under the stars">
</p>

- Swipe between **Today**, **Tomorrow** and **10 days**. In **10 days**, tap any date to expand its details and two-hourly forecast. Tap again to collapse it.
- Tapping the illustration leaves it unchanged. The weather and local time determine which scene appears.
- Swipe up on **Today** to fade the illustration and reveal the hourly forecast. Keep scrolling for precipitation, wind and daylight. Swipe sideways on a chart to browse hours or tap an hour for the numbers.
- Pull down from the top to update. The app also checks for a new quarter-hour while in use. The last forecast remains available if a refresh fails.
- Tap the round Froggy picture to change temperature and wind units, refresh or add a shortcut on supported launchers.
- Open **Weather effects** in that menu to switch the overlays on or off. The arrows cycle through seven previews. Trying one leaves your location and live forecast unchanged.

See the [version 1.2 screenshots and comparison with the original](COMPARISON.md).

## How it works

[Open-Meteo](https://open-meteo.com/en/docs) supplies weather model data. Temperatures are stored in Celsius and wind in km/h, then converted locally. The forecast uses each place’s local time and daylight. Sunrise and sunset are supplied by the forecast. Civil dawn, dusk and solar noon are estimates. Sunrise charts need both events on the same day.

The original square illustrations are still images. Weather code, cloud cover, wind, temperature and daylight determine the available scenes. The choice rotates every three local hours. Both the selection rules and the Android interface are independently implemented. The forecast, colours, symbols, profile menu and exact timing can differ from Google's original. There is no Google account connection.

On Today, a separate transparent layer draws rain, snow, sleet, sunlight, wind, mist or twinkling stars between the static picture and the forecast text. The current weather determines the effect. Wind influences the direction of falling rain and snow, and nearer particles travel faster. The layer pauses off screen and respects Android’s setting to remove animations. No new permissions or downloads are needed for the effects.

Search terms go to [Open-Meteo’s geocoder](https://open-meteo.com/en/docs/geocoding-api), which uses GeoNames. Forecast requests send the selected coordinates to Open-Meteo. Choosing current location uses Android’s network location provider and geocoder. Coordinates from the phone are rounded to two decimal places before lookup. Manual search works without location access. A current location is a snapshot. Select it again after travelling.

## Build and verify

The standalone build uses JDK 17, Android SDK Platform 36, Android Build Tools 36.0.0, Bash, OpenSSL, shasum and zip. Set `ANDROID_HOME` and `JAVA_HOME` before running the commands from this directory.

```sh
./build.sh
./tests/run.sh
```

The build creates and verifies `dist/Weather-Frog.apk` and writes a SHA-256 checksum alongside it. On the first build, the script creates your own signing key and password in `~/.android/weather-frog-release`. To use a different private folder, set `WEATHER_FROG_SIGNING_DIR` to an absolute path outside the project. Keep the folder private and back it up for future updates.

You can also open the Gradle project in Android Studio. Android requires the same key for updates. Switching between a GitHub release, a self-signed build and a debug build may require uninstalling the existing app, which removes saved places and settings.

The tests exercise condition mapping, conversions, rainfall amounts, daylight estimates, packaged artwork, weather effects, wind direction and particle limits. The [comparison](COMPARISON.md) records the Android 16 emulator checks.

To repeat the illustration test, open the top of **Today** on a test emulator, turn off **Weather effects** and wait until the forecast is stable. With `adb` on your path and `ANDROID_SERIAL` set to the emulator serial, run `java tests/SceneTapTest.java`. The test checks the accessibility action and compares the forecast pixels after three taps. Run it again in landscape, then restore your effects preference.

## Credits

- Froggy illustrations © Google. The [artwork archive](https://github.com/bignutty/google-weather-icons/tree/2eda1bf326449b1d46ca5f3cc4830a79975b4d59/froggie) includes the 106 square PNGs under `v1/square` and 94 matching panoramas from `v2/mobile`. Panoramas are packaged as WebP.
- The [2021 Android layout](https://9to5google.com/2021/09/09/google-weather-redesign-android/) and [UK forecast screenshots](https://www.mozillion.com/resources/best-weather-apps/) informed the tabs and charts.
- [Google Sans](https://github.com/google/fonts/tree/main/ofl/googlesans) is bundled with its [SIL Open Font Licence](app/src/main/assets/GoogleSans-OFL.txt).
- Weather data by [Open-Meteo](https://open-meteo.com/) and place data by [GeoNames](https://www.geonames.org/), provided under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Labels, units, charts and scene selection are calculated in the app.
