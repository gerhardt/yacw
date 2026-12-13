# YACW Clock – Yet Another Clock Widget

A privacy-friendly digital clock and weather widget for Android.

* **No ads, no analytics, no crash reporting, no tracking.** Google Play Services, Firebase, AdMob and billing libraries are not used.
* **Free and complete.** No paid tier, no in-app purchases.
* **Install as many fonts as you like.** Load your own `.ttf` / `.otf` files, 20 open-licensed fonts are bundled, and the Android system fonts are also available.
* **Font effects:** 38 ready-made looks (gold, chrome, neon, pop art, rainbow outlines, 3D, fog, …) and every part adjustable: fill (36 gradients, 11 patterns, metals, contour lines, spiral, your own image, or none), outlines, light and depth, glow, fog, blur, distortions. You choose which elements get them.
* **Back up and restore** all settings, your fonts and the effect image in one file.
* **12 languages:** English, German, French, Italian, Spanish, Portuguese, Dutch, Polish, Swedish, Danish and Czech.
* **Several weather sources**, three of them keyless: Open-Meteo, MeteoSwiss ICON-CH (through Open-Meteo) and MET Norway. OpenWeatherMap, Tomorrow.io and Weather.com work with your own API key.
* **Weather without internet or location:** with the [Breezy Weather](https://github.com/breezy-weather/breezy-weather) app as the source, YACW receives the forecast from that app on the phone and makes no network request and no location query of its own.
* **Licensed under the GNU GPL v3.**

<p>
<img src="docs/screenshots/04_home_widgets.png" width="260" alt="Big, Tall, Small and Wide clock widgets">
<img src="docs/screenshots/20_forecast_popup.png" width="260" alt="Forecast window">
<img src="docs/screenshots/30_main_top.png" width="260" alt="Settings page with section tabs">
</p>
<p>
<img src="docs/screenshots/37_time_font.png" width="260" alt="Time font chooser with all fonts">
<img src="docs/screenshots/38_widget_elements.png" width="260" alt="Widget elements, with separate switches for alarms and calendar reminders">
<img src="docs/screenshots/41_text_colors.png" width="260" alt="Text colors">
</p>
<p>
<img src="docs/screenshots/47_clock_size_maximal.png" width="260" alt="Clock size: Maximal">
<img src="docs/screenshots/45_german_settings.png" width="260" alt="German">
<img src="docs/screenshots/48_french_settings.png" width="260" alt="French">
</p>
<p>
<img src="docs/screenshots/50_font_effects_looks.png" width="260" alt="Font effects: choose a look">
<img src="docs/screenshots/51_font_effects_widgets.png" width="260" alt="Widgets with the Pop art look">
</p>

---

## Contents

1. [Installation](#installation)
2. [Usage](#usage)
3. [Features and menu paths](#features-and-menu-paths)
4. [Weather sources](#weather-sources)
5. [Permissions and privacy](#permissions-and-privacy)
6. [Building and project layout](#building-and-project-layout)
7. [Fastlane / F-Droid metadata](#fastlane--f-droid-metadata)
8. [Assumptions and limitations](#assumptions-and-limitations)
9. [License](#license)

---

## Installation

Requirements: Android 8.0 (API 26) or newer on the phone.

**Ready-made APK:** download `yacw-<version>.apk` from the [Releases](https://github.com/gerhardt/yacw/releases) page and open it on the phone (allow "Install unknown apps" for your browser or file manager when asked). Later releases install over it and keep your settings. A version from F-Droid is signed with F-Droid's key; to switch between the two, uninstall first.

**Building it yourself** needs JDK 17 or newer and the Android SDK (platform 37).

### Option A: command line (`gradlew`)

```bash
git clone https://github.com/gerhardt/yacw.git
cd yacw
# Tell Gradle where the Android SDK is (Android Studio writes this file automatically):
echo "sdk.dir=$HOME/Android/Sdk" > local.properties

# Connect the phone with USB debugging enabled, then check that it is listed:
adb devices

# Build and install the debug version:
./gradlew installDebug
# With more than one device or emulator attached, choose one:
ANDROID_SERIAL=<serial from adb devices> ./gradlew installDebug
```

`./gradlew assembleDebug` only builds the APK, without installing it. The file is at `app/build/outputs/apk/debug/app-debug.apk`.

### Option B: Android Studio

1. *File → Open…* and select the cloned `yacw` folder.
2. Wait for the Gradle sync to finish.
3. Select your phone or an emulator in the device bar and press **Run ▶**.

### Release build

```bash
./gradlew assembleRelease          # minified: app/build/outputs/apk/release/
```

The release APK is signed when `~/.gradle/gradle.properties` names a keystore (`YACW_STORE_FILE`, `YACW_STORE_PASSWORD`, `YACW_KEY_ALIAS`, `YACW_KEY_PASSWORD`); otherwise it stays unsigned (`app-release-unsigned.apk`) and can be signed by hand:

```bash
apksigner sign --ks my.keystore --out yacw-release.apk app/build/outputs/apk/release/app-release-unsigned.apk
```

---

## Usage

1. Open **YACW Clock** from the app drawer. On the first start a short tutorial explains the widget in four pages (*Next* / *Done*).
2. Add a widget from the home screen: long-press an empty spot, choose *Widgets*, find *YACW Clock* and drag the widget you like to the home screen. Resize it there. (While no widget is placed, the app shows a hint whose **How?** button explains this.)
3. All settings are on one long page and take effect on your widgets immediately. The **section tabs** below the title show where you are; tap one to jump to that section, or swipe the tab bar sideways to see all of them.
4. Weather needs either location access or a city. Tap **More info** in the yellow warning bar, or go to *Weather → Location → Select city*.
5. Tap the widget:
   * the **time** opens the alarm app,
   * the **date** opens the calendar,
   * the **weather** opens the forecast window.

   Each of these can be changed under *Tap actions*, including *Open another app…*.

### Widget types

| Type | Default size | Content |
|---|---|---|
| Small | 2×2 | time, date, next alarm, battery, weather line |
| Wide | 4×1 | time and date on the left, weather (icon, temperature, condition, location) on the right |
| Big | 4×3 | like Small, larger |
| Tall | 2×3 | hours above minutes, date, weather |
| Forecast | 4×2 | current conditions plus a daily or hourly forecast; tapping the bottom switches between them |

**Resizing.** The clock widgets keep the configured text sizes as long as everything fits. When you make a widget smaller than its content, the widget shrinks the content so that nothing is cut off, in this order:

With *Font settings → Clock size → Maximal* the time first grows to fill the widget; with *Small* … *Bigger* it starts at that share of the configured size.

1. The time shrinks, down to twice the size of the other texts.
2. The *Item vertical padding* shrinks.
3. The time and the other texts shrink together.

The widget checks this separately for portrait and landscape (and for both screens of a foldable).

**Spacing around the time.** The gap between the time and the date is as large as the gap between the date and the weather line, and it shrinks together with the time when the widget is resized. Above the digits only a small gap is kept (the font's own space above the digits is cut off), so the widget frame can be made just as high as its content without the clock shrinking. Seconds and AM/PM sit on the same baseline as the hours and minutes.

### Installing your own fonts

*Font settings → Time font* → **Install fonts…** → select one or more `.ttf`/`.otf` files.

* Installed fonts appear with a **MY FONT** badge. Long-press one to rename or remove it.
* **Show all** / **Only SYSTEM** switches between all fonts and the SYSTEM fonts only. The note below the list scrolls when it is longer than three lines.
* **SYSTEM** fonts are drawn by the launcher and never show a wrong time.
* Bundled fonts and your own fonts are drawn by the app as a bitmap. The minute is updated by an exact alarm, so grant *Alarms & reminders* when the warning bar asks for it. Alternatively, enable *General → Time sync service*.

---

## Features and menu paths

The main screen is a single scrolling settings page. At the top is the title **YACW – Yet Another Clock Widget** and below it a row of section tabs. The tabs are not separate pages: they follow the scroll position (the section at the top of the list is highlighted, and the tab bar slides along), and tapping a tab scrolls the page to that section. There is no widget preview.

Below the tabs, a **hint card** appears when no widget is placed yet, or when location, *Alarms & reminders* or notification permission is missing; its button explains and requests it.

**Section tabs:** General, Font settings, Font effects, Weather, Tap actions, About. Swipe the bar sideways to reach the ones on the right.

The sections follow in this order. Each has a large header with an icon.

### General

| Menu path | Function / values |
|---|---|
| General → App theme | Dark / Light / System default |
| General → Widget elements | Show date, Show alarm time, Show calendar reminders, Show battery level, Show weather information, Show backplate. Buttons: **Seconds**, **Tap actions** |
| General → Widget elements → Show alarm time / Show calendar reminders | Android reports one "next alarm", and calendar or reminder apps can set it too. Entries from an alarm app (clock icon) and from any other app (calendar icon) are switched separately. Android reports only the very next entry: while a hidden reminder comes first, no alarm is shown until it has passed |
| General → Widget elements → Seconds | Show seconds, Seconds: time alignment (Left / Center), Seconds color, Separator between minutes and seconds (Colon / Apostrophe / Space / None) |
| General → Dynamic wallpaper-based colors | Off / On (Android 12+, Material You). Also Show backplate, Show text shadow, Backplate transparency |
| General → Time format | System time format / 12-hour / 24-hour. Show AM / PM, Show leading zero |
| General → Date format | 32 formats, e.g. "Sat, December 5", "SAT, DEC 5", "2026-12-05" |
| General → Xiaomi: apply next alarm time fix | Workaround for MIUI/HyperOS, which reports a wrong next alarm (shown on Xiaomi devices only) |
| General → Battery level sync service | Foreground service that keeps the battery level exact |
| General → Time sync service | Foreground service that updates bitmap-drawn fonts every minute without exact alarms |
| General → Widget displaying method | Automatic / TextClock (rendered by the launcher) / Bitmap (rendered by the app) |
| General → Backplate color and transparency | Colour picker with alpha |
| General → Backplate rounded corners | on / off |
| General → Alignment and padding | Horizontal alignment (Left / Center / Right), Wide widget: vertical alignment (Top / Center / Bottom), Additional vertical padding |
| General → Back up and restore → Back up settings | Saves all settings, the installed fonts and the picture of the image fill as one ZIP file (`yacw-settings-<date>.zip`) wherever you choose with the system file picker |
| General → Back up and restore → Restore settings | Choose a backup file; after a confirmation all settings are replaced by those of the backup and its fonts are added. A font with the same file name is replaced; installed fonts that are not in the backup stay. The chosen fonts therefore work on a new phone too. |

### Font settings

| Menu path | Function / values |
|---|---|
| Font settings → Time font | Font chooser: SYSTEM fonts (Roboto Thin … Noto Serif), installed fonts (MY FONT) and bundled fonts. *Show all* / *Only SYSTEM*, **Install fonts…** |
| Font settings → Apply *font* to all elements | Use the time font for the date, alarm and weather lines too |
| Font settings → Text colors | Dynamic wallpaper-based colors, Hours color, Use single color, Minutes, Seconds, AM/PM, Date, Next alarm time, Battery level, Weather info. While font effects are on, each element has an **Effect** checkbox |
| Font settings → Text transparency | 0–100 % |
| Font settings → Font size: small & wide widget / big widget / tall widget | Sliders for time and date/alarm size, with *Use defaults* |
| Font settings → **Clock size** | Small (80 %) / Normal / Big (125 %) / Bigger (150 %) of the configured time size, or **Maximal**: the time grows until it fills the widget's width or height. The other texts keep their size. New in this app |
| Font settings → Bold hours, Bold minutes, Show colon, Bold colon | on / off (Bold colon draws the colon in the bold weight of the font, to match bold hours and minutes) |
| Font settings → Small minutes, Small minutes alignment | Minutes at half size, aligned Top / Center / Bottom |
| Font settings → Show text shadow | on / off (always off while dynamic colours are on) |
| Font settings → AM PM / am pm | Capitalisation of the AM/PM marker |
| Font settings → System fonts: AM/PM position | Time area / Date area ("PM - Sat, December 5") |

### Font effects

The section shows only the switch while the effects are off. With effects off the widgets look exactly as without this feature.

| Menu path | Function / values |
|---|---|
| Font effects → Use font effects | on / off. Elements with effects are drawn by the app as a picture and redrawn every minute; seconds are hidden while the time has effects |
| Font effects → (sample) | "12:34" in the time font with the current effects |
| Font effects → Choose a look | 38 ready-made combinations with pictures: Plain, Gold, Chrome, Metallic, Brushed metal, Copper, Neon, Neon flicker, Comic, Pop art, Retro, Rainbow, Rainbow outline, Rainbow rings, Rainbow lines inward, Lines inward, Contour lines, Zebra, Spiral, Fire, Ice, Candy stripes, Rainbow waves, Checkerboard, Mosaic, Melting, Brush, Pixel, Glitch, Dizzy, Fog, Cut-out, 3D, Long shadow, Embossed, Shiny, Motion, Soft focus. Every part can then be changed below |
| Font effects → Elements with effects | Opens *Text colors* with an **Effect** checkbox per element: hours (with the colon), minutes, AM/PM, date, next alarm, battery, weather. Default: hours, minutes, AM/PM |
| Font effects → Fill → Fill | None (only outline, shadows, glow) / Own text color / Gradient / Pattern / Metal / Contour lines / Spiral / Image |
| Font effects → Fill → Gradient | 35 gradients (rainbow, pastel, sunset, fire, ice, ocean, aurora, neon, …, gold, silver, black & white) or your own 2–4 colors; Direction (left to right, top to bottom, both diagonals, circular, around the center); Repetitions 1–8 |
| Font effects → Fill → Pattern | Checkerboard, Bayer filter, Tiles, Bricks, Stripes, Wavy lines, Zigzag, Triangles, Dots, Diamonds, Grid; Direction (horizontal, vertical, both diagonals); Colors (color 1 and 2 / rainbow / color 1 and transparent); Line and pattern size |
| Font effects → Fill → Metal | Gold, Rose gold, Silver, Chrome, Steel, Brushed metal, Copper, Bronze, Retro chrome |
| Font effects → Fill → Contour lines / Spiral | Bands that follow the outline of the letters inwards (a spiral gets smaller towards the middle); colors and line size as for patterns |
| Font effects → Fill → Image | Any picture from the device, shown through the letters |
| Font effects → Fill → Cut-out, Plate size | A plate with the fill, the letters punched out so the wallpaper shows through; the plate size goes up to covering the whole widget |
| Font effects → Outline → Outline | None / Around the letters / Outline only / Several outlines (rings from the letters outwards) / Lines inward (an outline, the next line directly inside it, and so on until the letter is full) |
| Font effects → Outline → Line thickness, Outline colors, Outline color, Length of one rainbow color, Number of outlines | Thickness 1–40; colors: one color / rainbow (changing along the outline) / rainbow in steps / like the fill |
| Font effects → Light and depth | None / Shine (gloss and sparkles) / Emboss / 3D / 3D shadow / Soft shadow / Hard shadow; Strength, Direction, Shadow and 3D color |
| Font effects → Glow, fog and blur | Glow strength and color, Fog strength and color, Glow and fog strength (grows with the line thickness / same for thin and thick lines), Blur, Motion blur |
| Font effects → Distortion | None / Pixelated / Dizzy / Melting / Brush / Flicker (whole letters dim like a broken neon sign, changes every minute) / Glitch; Strength |

Effects never change the size or position of the text. Glow, fog, blur and the cut-out plate may spread over the rest of the widget. Where they would reach its border they fade out softly just before it, so no hard edge appears (Android 12 or newer); the letters themselves never fade. Whatever is clearly visible above or below the letters (the plate, outlines, shadows, strong glow) is measured in the finished picture and keeps its room, so the next line moves down by that much and nothing collides; only faint parts such as the outer glow or fog may overlap it.

### Weather

| Menu path | Function / values |
|---|---|
| Weather → Show weather information | on / off |
| Weather → Forecast widget settings | Text and backplate colors (clock widget colours / app theme), Show backplate, Text transparency, Weather icons, Show "Feels like", Show wind info, Show humidity level, Show atmospheric pressure, Show air quality index. *Tap actions*: Top area tap action, Bottom area tap action |
| Weather → Weather source | Open-Meteo, MeteoSwiss ICON-CH, MET Norway, OpenWeatherMap, Tomorrow.io, Weather.com, Breezy Weather app (offline). Key-based sources ask for the API key; choosing Breezy Weather explains how to switch it on there |
| Weather → Update interval | Manual / 30 min / 1 h / 2 h / 4 h / 6 h / 12 h |
| Weather → Location | Select city (search) / Automatic (geolocation). Not needed (greyed out) with the Breezy Weather app as the source |
| Weather → Units | Temperature °F/°C, wind mph / km/h / m/s / kn, pressure inHg / mmHg / mbar / hPa, precipitation in / mm |
| Weather → Weather icons | Monochromatic / Color / **Emoji (Unicode symbols)** |
| Weather → Show air quality index | US AQI in the forecast window |
| Weather → Invert low/high temperature | Order of the daily temperatures |
| Weather → Show current condition text | e.g. "(Cloudy)" after the temperature on the clock widgets |
| Weather → Wide widget: show location / show last update time | on / off |
| Weather → Semi-transparent forecast window | on / off |
| Weather → Show unit settings button | *Units* button in the forecast window |
| Weather → Notifications → Weather notifications | Show weather notification, Status bar icon type (temperature / condition), Show forecast, Persistent notification, Priority |
| Weather → Notifications → Severe weather alert notifications | Severe weather alert notifications, Warning icon in the forecast window, Alert description language |

The **forecast window** (opened by tapping the weather) shows the current conditions, wind, humidity, pressure, precipitation, sunrise and sunset, an hourly and a daily forecast, alerts and AQI. It has a **Units** button and a link to the provider's website. **Pull the window down** (swipe down at its top) to refresh the weather.

### Tap actions

| Menu path | Choices (default in **bold**) |
|---|---|
| Tap actions → Time tap action | **Open alarm app** / Open calendar app / Open widget settings / Do nothing / Open another app… |
| Tap actions → Date / alarm time tap action | Open alarm app / **Open calendar app** / Open widget settings / Do nothing / Open another app… |
| Tap actions → Battery level tap action | **Show power usage information** / Open alarm app / Open calendar app / Open widget settings / Do nothing / Open another app… |
| Tap actions → Weather tap action | **Show weather forecast** / Refresh weather info / Open custom weather app / Open widget settings / Do nothing / Open another app… |
| Tap actions → Highlight tap area | Ripple feedback on the widget |
| Tap actions → Set alarm app / Set calendar app / Set custom weather app | App picker; *System default* resets it |

### About

| Menu path | Function |
|---|---|
| About → About | Version and project link |
| About → Help | Shows the tutorial again |
| About → Contact technical support | Opens the GitHub issue tracker |
| About → Privacy settings | What is sent where (see below) |
| About → Rate | Opens the GitHub repository (star it!) |
| About → Licenses | Third-party licences |

All screenshots are in [`docs/screenshots/`](docs/screenshots).

---

## Weather sources

| Source | Key | Notes |
|---|---|---|
| **Open-Meteo** (default) | – | worldwide, best-match model; also used for city search and air quality |
| **MeteoSwiss ICON-CH** | – | Open-Meteo's `meteoswiss_icon_seamless` model (1–2 km over the Alps, ICON global elsewhere) |
| **MET Norway** | – | `api.met.no` locationforecast 2.0 |
| **OpenWeatherMap** | your key | https://home.openweathermap.org/api_keys – uses the free 2.5 `weather` + `forecast` endpoints (3-hourly steps) |
| **Tomorrow.io** | your key | https://app.tomorrow.io/development/keys |
| **Weather.com** | your key | The Weather Company API v3 key (e.g. the free key you get as a Weather Underground PWS owner) |
| **Breezy Weather app** | – | Offline: the [Breezy Weather](https://github.com/breezy-weather/breezy-weather) app sends its current weather, hourly and daily forecast to YACW (in Breezy Weather: Settings → External modules → “Send Gadgetbridge data” → YACW Clock). YACW then uses no network and no location for the weather; the place and the update times are Breezy Weather's. Weather alerts and the air quality index are not available with this source |

Severe-weather alerts come from the **US National Weather Service** (USA) and **MeteoAlarm** (Europe); not with the Breezy Weather app as the source.

---

## Permissions and privacy

The app contains **no** advertising, analytics, crash-reporting or tracking code, and it does not use Google Play Services. `AD_ID` is explicitly removed from the manifest.

| Permission | Why |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | Download weather (only when weather is enabled; never with the Breezy Weather app as the source) |
| `ACCESS_COARSE/FINE_LOCATION`, `ACCESS_BACKGROUND_LOCATION` | Only for *Location → Automatic*; coordinates are rounded to 0.01° (~1 km) before they leave the phone |
| `SCHEDULE_EXACT_ALARM` | Minute updates for bitmap-drawn (non-SYSTEM) fonts |
| `POST_NOTIFICATIONS` | Weather / alert notifications and the optional sync services |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Optional *Time sync* / *Battery level sync* services |
| `RECEIVE_BOOT_COMPLETED` | Reschedule updates after a reboot |

With the Breezy Weather app as the weather source the app makes no network requests at all. Otherwise network requests go only to:

* the selected weather source;
* `geocoding-api.open-meteo.com` and `air-quality-api.open-meteo.com`;
* `nominatim.openstreetmap.org`, for the place name in automatic mode;
* `api.weather.gov` and `feeds.meteoalarm.org`, for alerts.

The User-Agent is `YACW-Clock/<version> (+https://github.com/gerhardt/yacw)`.

---

## Building and project layout

```
yacw/
├── app/src/main/java/ch/gerhardt/yacw/
│   ├── App.java, Prefs.java          application, notification channels, preference keys
│   ├── fonts/FontManager.java        SYSTEM / bundled / user fonts (install, rename, remove)
│   ├── service/                      TimeSyncService, BatterySyncService (optional foreground services)
│   ├── ui/                           MainActivity, settings fragments, dialogs, font/colour pickers,
│   │                                 forecast window, tutorial, app picker
│   ├── weather/                      providers, repository/cache, JobService, icons, notifications, geocoding
│   └── widget/                       AppWidgetProviders, RemoteViews builder, bitmap renderer, tap actions
│       └── fx/                       font effects: parameters, gradients/metals, patterns, looks, renderer
├── app/src/main/res/                 layouts (wt_*/wd_* are generated), preference XMLs, strings, fonts
├── tools/gen_widget_layouts.py       generates the per-font TextClock layouts and WidgetLayouts.java
├── tools/gen_fx_strings.py           generates strings_fx.xml (font effects) in all languages
├── tools/gen_backup_strings.py       generates strings_backup.xml (back up and restore) in all languages
├── fastlane/                         store / F-Droid metadata
├── docs/                             screenshots
└── LICENSE, LICENSES/                GPL-3.0; SIL OFL 1.1 for the bundled fonts
```

After you change the widget layouts or the list of SYSTEM font families, regenerate the layouts:

```bash
python3 tools/gen_widget_layouts.py
```

Toolchain: Gradle 9.9 wrapper, Android Gradle Plugin 9.5, compileSdk/targetSdk 37, minSdk 26, Java 17. Dependencies: AndroidX AppCompat, Preference, RecyclerView, SwipeRefreshLayout and Material Components; nothing else.

---

## Fastlane / F-Droid metadata

`fastlane/metadata/android/en-US/` and `de-DE/` contain the listing texts in the layout that F-Droid and `fastlane supply` expect: title, short and full description, a changelog per `versionCode`; `en-US/images/` holds the icon, the feature graphic and the phone screenshots. The F-Droid build recipe and the steps for submitting the app are in [`fdroid/`](fdroid/README.md).

```bash
gem install bundler && bundle install      # once
bundle exec fastlane android build         # = ./gradlew clean assembleRelease
bundle exec fastlane android metadata      # upload texts/images to Google Play (needs fastlane/play-store-key.json)
```

For a new version:

1. Raise `versionCode` / `versionName` in `app/build.gradle.kts`.
2. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` (and `de-DE`).
3. Tag the commit, e.g. `git tag v1.0.0`, push the tag and create the GitHub release with the signed APK. F-Droid picks up new tags.

---

## Assumptions and limitations

* **Languages:** English, German, French, Italian, Spanish, Portuguese, Dutch, Polish, Swedish, Danish and Czech. The app follows the system language; on Android 13+ it can also be set per app (*Settings → Apps → YACW Clock → Language*). If the app's language differs from the system language, day and month names in the widgets still follow the system language, because the launcher draws them.
* **Seconds** are shown only with SYSTEM fonts, because only the launcher can redraw every second. With bitmap fonts the seconds are hidden, and the *Seconds* screen says so. The *Show seconds* setting is kept, so switching from a bitmap font to a SYSTEM font shows the seconds again; a short notice says so.
* **Weather icons, Color style:** grey and white icons (clouds, fog, night sky, snow) take the weather text color, so they match colored text; sun, rain, lightning and wind keep their own colors. *Monochromatic* draws every icon in the text color. Unicode text symbols are not used for this, because Android draws most weather symbols with the color emoji font, which ignores the text color.
* **targetSdk 37 (Android 17).** Apps that use the internet and target an older Android version get *Nearby devices → local network access* granted automatically on Android 17, and revoking it shows a warning that the app was made for an older Android version. YACW does not use the local network, so it targets Android 17 and never receives that permission.
* With SYSTEM fonts, the AM/PM text and its capitalisation follow the locale (TextClock limitation).
* **OpenWeatherMap, Tomorrow.io and Weather.com** are implemented from their public API documentation but have not been tested with real keys.
* **Severe-weather alerts** cover the USA (NWS) and Europe (MeteoAlarm). MeteoAlarm areas are matched by place name as a best effort.
* There are no ads and no in-app purchases.
* Widgets are added only from the launcher's widget list; the app has no *Add widget* button.
* The settings are one long page with section headers and no live widget preview; the tabs at the top only navigate within that page.
* The default **time tap** opens the installed clock app directly (Samsung, Google, AOSP, Huawei, OnePlus, Oppo, Asus, LG, Motorola, Sony, HTC). The generic "show alarms" intent is used only if none of these is found, because some phones route it to an invisible stub. The **date tap** works the same way for calendar apps, but sends the "show today" intent to the app.
* minSdk 26 (Android 8.0).
* **Fitting to the widget size:** the texts shrink when the widget is too small, so the bottom lines are not cut off. The fit is measured with an off-screen layout pass, so it can differ by a pixel or two from the launcher. Clock texts are measured with their widest digits, so the following minutes fit as well. The tighter gap below the time needs Android 12 or newer; older versions keep the font's full descent below SYSTEM-font times. The smallest sizes are 30 % of the configured time size and 60 % of the configured text size. Below that, content can still be cut off.
* The bundled fonts are open-licensed (SIL OFL) Google Fonts, not proprietary fonts.
* *Contact technical support* opens the GitHub issue tracker, and *Rate* opens the repository, instead of e-mail or a store page.
* *Seconds: time alignment → Left* places the seconds after the minutes, on the baseline.
* **Font effects** are pictures drawn by the app once per minute (about 10–100 ms per picture). They are not animated, seconds are hidden while the time has effects, and the forecast widget has none. Letting effects reach beyond their text without making the text smaller needs Android 12 or newer; on older versions the text is a little smaller while effects are on.
* **Backups** contain all settings, including the weather location and any weather API keys you entered, so keep the file private. Restoring adds the backup's fonts and keeps fonts you installed since.
* Bitmap-drawn fonts need *Alarms & reminders*, or the *Time sync service*, to update every minute. Without either, Android may delay the minute change by up to about a minute.

---

## License

YACW Clock is free software: you can redistribute it and/or modify it under the terms of the **GNU General Public License version 3** as published by the Free Software Foundation. See [`LICENSE`](LICENSE).

The bundled fonts are licensed under the SIL Open Font License 1.1 ([`LICENSES/OFL-1.1.txt`](LICENSES/OFL-1.1.txt)). The Material Symbols icons are under the Apache License 2.0.

Weather data:

* Open-Meteo (CC BY 4.0)
* MeteoSwiss via Open-Meteo (CC BY 4.0)
* MET Norway (CC BY 4.0)
* place names © OpenStreetMap contributors (ODbL)
