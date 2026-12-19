# Weather Frog 1.2 compared with Google Weather

The reference is the [September 2021 Android release](https://9to5google.com/2021/09/09/google-weather-redesign-android/), with its three tabs and weather-coloured header. The [UK screenshots from 2022](https://www.mozillion.com/resources/best-weather-apps/) show the date, units and charts. Earlier captures help establish interactions that are hard to infer from a still image. This comparison covers the interface and behaviour. The forecasts come from different providers.

## What changed

| Screen in Weather Frog 1.2 | Behaviour and visual details | Original reference |
| --- | --- | --- |
| [Today](dist/screenshots/1.2/Today.png) and [night](dist/screenshots/1.2/Starlight.png) | Taps leave the illustration alone. Froggy is larger in portrait. The time, temperatures, weather symbol and rain notice sit over the scene. | [UK Today screen](https://res.cloudinary.com/mozillion/image/upload/f_auto%2Cq_auto/v1670237718/Weather%20app%20article%20photos/Android_GoogleWeather_gc8a4m.png) and [Diana Tran’s design notes](https://dianatran.com/weather.html) |
| [Hourly forecast](dist/screenshots/1.2/Hourly.png) | The picture fades on the first upward swipe. The current reading stays in place until the chart reaches it. Equal displayed temperatures sit level. Rain percentages and amounts are separate. | [Google’s demonstration](https://blog.google/products-and-platforms/products/search/prepare-for-next-storm-with-new-weather/) and [UK detail screen](https://res.cloudinary.com/mozillion/image/upload/f_auto%2Cq_auto/v1670237718/Weather%20app%20article%20photos/Android_GoogleWeather_detail_wkprsz.png) |
| [Wind and daylight](dist/screenshots/1.2/Daylight.png) | Day length and remaining daylight appear next to their labels. Forecast time and time zone are available in **About this app**. | [UK daylight chart](https://res.cloudinary.com/mozillion/image/upload/f_auto%2Cq_auto/v1670237718/Weather%20app%20article%20photos/Android_GoogleWeather_Wind_Sun_mljduw.png) |
| [Tomorrow](dist/screenshots/1.2/Tomorrow.png) | The forecast starts with the date, high, low and condition. The chart initially shows the morning. The details below include humidity, UV index, rain chance and sunrise and sunset. | [Tomorrow chart](https://stackoverflow.com/questions/58503297/line-graph-like-google-weather-graph) and [forecast details](https://i.blogs.es/390e7e/app-del-tiempo-google/1366_2000.jpg) |
| [10 days](dist/screenshots/1.2/TenDays.png) and [expanded date](dist/screenshots/1.2/Expanded.png) | Tap any date to reveal wind, humidity, UV index, sunrise and sunset, and a two-hourly forecast. Other dates remain in view. Tap again or use Back to close it. | [Original list](https://res.cloudinary.com/mozillion/image/upload/f_auto%2Cq_auto/v1670237718/Weather%20app%20article%20photos/Android_GoogleWeather_forecast_kllib4.png) and [expanded row](https://i.blogs.es/390e7e/app-del-tiempo-google/1366_2000.jpg) |
| [Places](dist/screenshots/1.2/Places.png) | Choose **Add** to save the town you just opened. The list shows local times and recent cached conditions. **Manage** reveals the removal controls. | [Google’s instructions](https://blog.google/products-and-platforms/products/search/prepare-for-next-storm-with-new-weather/) and [2021 search screen](https://www.huaweicentral.com/wp-content/uploads/2021/05/google-weather-redesign-4.jpg) |
| [Profile menu](dist/screenshots/1.2/Menu.png) | Temperature units and the home screen shortcut appear first on supported launchers. The panel follows Android’s light or dark setting. | [2021 menu and tabs](https://media.canalnet.tv/2021/05/google-tiempo-ahora.jpg) |

## Where it still differs

- The [weather animations and seven previews](dist/screenshots/1.2/Effects.png) remain available, as do [landscape mode](dist/screenshots/1.2/Landscape.png), wind units and the extra detail available by tapping an hour. The effects are on by default and respect Android’s reduced motion setting.
- [Open-Meteo](https://open-meteo.com/) supplies the weather. The original used [weather.com](https://9to5google.com/2021/09/09/google-weather-redesign-android/). Temperatures, conditions and rain probabilities can differ. Daily detail rows use the forecast near noon for wind and humidity.
- The three-hour local scene rotation, sky colours, symbol geometry, fade timing and rain-drop fill scale are estimates. The app uses its own profile and stores places on the phone. It has no Google account connection.
- If the first forecast fails, the retry screen uses the bundled indoor illustration. [The original showed Froggy shrugging](https://9to5google.com/2022/07/15/google-weather-outage-assistant-zero/). If a forecast is already available, it stays visible with its timestamp.

## Verification

The Android 16 emulator retained saved places during the upgrade. Checks covered scrolling, changing tabs, expanding and closing dates, search, saving places, the dark menu, all seven effects, rotation, a smaller display and offline recovery.

With animations paused, [the tap test](tests/SceneTapTest.java) found no click action and no pixel changes after three taps in each orientation. It compared the 720 × 1334 portrait forecast and the 1600 × 454 landscape forecast, excluding the system bars. Animations were restored afterwards.
