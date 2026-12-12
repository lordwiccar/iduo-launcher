<p align="center">
  <img src="docs/images/iduo-feature.png" width="100%" alt="iDuo Launcher: made for foldables, but perfect for all">
</p>

# iDuo Launcher

A native Android launcher built around a right-side dock and a home screen that makes room when you unfold your phone.

**Version 1.2.0 · Android 12 or later.** Built and tested on the Galaxy Z Fold 7 (cover and inner displays) and a matching emulator. The left page shows Google News headlines, your own RSS feeds or an extra Home page.

<p>
  <img src="docs/images/iduo-cover.png" width="49%" alt="Home on the cover screen with large folders and the right-side dock, beside Wallpaper and appearance settings">
  <img src="docs/images/iduo-unfolded.png" width="49%" alt="Home unfolded, with widgets, folders and the dock">
  <img src="docs/images/iduo-news-all-apps.png" width="49%" alt="Google News on the left page, and All apps as a library of folders beside Home">
  <img src="docs/images/iduo-folder-search.png" width="49%" alt="An open folder over the blurred Home screen, and search with the keyboard">
  <img src="docs/images/iduo-settings.png" width="49%" alt="Home and dock settings, with a live preview for the cover or inner screen">
</p>

**Start here:** [User guide](docs/user-guide.md) · [Troubleshooting](docs/troubleshooting.md) · [Release notes](docs/releases/1.2.0.md) · [Privacy policy](docs/privacy-policy.md)

## Features

- A persistent right-side dock and vertical Home status indicators.
- Overlapping unfolded page pairs: an extra workspace beside Home 1, then Home 1 beside Home 2, and so on.
- Android widgets, visual widget selection, resizing, native scrolling, and drag-and-drop between pages.
- App dragging, pages created during an edge drag, Home folders made by dropping one app onto another and arranged in any order, and separate personal/work catalogs where device policy permits, and apps cloned with Samsung's Dual Messenger beside their originals.
- All apps as an alphabetical list, a paged grid or right on the Home pages, Home search for apps and Google with a swipe up, with suggestions worked out on the phone, and a left news page with Google News or your own RSS feeds.
- Full-screen Settings with search, a live Home preview, and a list beside the open section on the inner screen.
- A Home grid of one to six rows of apps, widgets you resize freely by their corners, and four to eight dock apps; on the cover screen the dock can slide in from the edge or hide.
- One Home for both screens, or a separate cover Home with its own apps, folders, widgets and up to five columns.
- Android's own wallpaper on Home, set from a photo or the bundled dunes; third-party icon packs or icons tinted from the wallpaper's palette; light/dark/system or sunrise/sunset appearance; and layout export/import.
- Frosted or Liquid glass for the dock, folders, news and All apps, with an optional accent from the wallpaper in dark mode.
- English, Czech, Slovak, Polish, German, Simplified Chinese, Japanese, and Korean, following the system language or chosen in **Language**.

Android still controls the lock screen, notification panels, recents, and system app transitions.

## Install and try it

1. Install iDuo Launcher from Google Play, or download the signed APK from this repository's Releases section.
2. Open the APK, allow installation from that source if Android asks, and open **iDuo Launcher**.
3. Try the layout before choosing **Set as home app**. Select iDuo Launcher in Android's Home app settings when ready.
4. Long press any empty Home space, including the wallpaper around and below the grid, to add widgets or **Customize & settings** for Settings. Help is under **Help & information**.

To switch back, open Android **Settings → Apps → Default apps → Home app** and select your previous launcher. Vendor labels may differ. Installing iDuo does not automatically select it as Home.

Updates install over the existing app when they are signed with the same key. Uninstalling or clearing storage removes the saved layout and widget bindings, so export a layout backup first. A differently signed developer/debug build cannot be updated directly by the public APK; see [release and update notes](docs/public-release.md).

## Everyday controls

| Action | Gesture or control |
| --- | --- |
| Change pages | Swipe horizontally across Home, the dock, or right rail; one page per gesture |
| All apps | Swipe past the last Home page or tap its page control |
| News page | Swipe right from the first Home page or tap the news icon |
| Return from the news page | Swipe left, use the right-pointing arrow, or press Back |
| Rearrange apps/widgets | Hold, then drag; pause at the screen edge to change or create a page |
| Add to the dock | Drag into a vacancy; move an app out first when the dock is full |
| Scroll a widget | Swipe vertically inside its content; hold still to pick it up |
| Customize | Long press any empty Home space or bare wallpaper |
| Search | Swipe up on Home, type to find apps; the search key or the magnifier searches Google |
| Notifications / Quick Settings | Swipe down from Home's left 70% / right 30%, after enabling optional Home gestures |
| Lock the screen | Double-tap empty space on Home, after enabling optional Home gestures |

The surrounding status ring shows battery. On Wi-Fi the middle shows Wi-Fi strength and the lower dots show cellular strength; on mobile data the middle shows signal bars with the network, such as 5G, below them. Unknown readings are not displayed as full signal. Tap it for Battery, Wi-Fi and Mobile network settings. This rail applies to Home only.

## Optional access and privacy

No launcher account, server, advertising, analytics, or automatic crash-upload service is used. Layouts stay on the device unless explicitly exported or shared. The app connects to the internet only for the optional RSS reader, directly to the sources you add.

- **Widgets:** Android asks to allow binding; providers may have their own setup.
- **Home gestures:** the optional accessibility service opens notifications and Quick Settings and locks the screen. It cannot read window contents or inject gestures.
- **Sunrise/sunset:** manually enter coordinates or explicitly request approximate location. There is no background location request.
- **Photos:** the system picker grants access to chosen images, without whole-library access.
- **News:** Google News headlines are fetched from news.google.com over HTTPS, and your own RSS feeds directly from their websites. Articles open in your browser.

Read [data and permissions](PRIVACY.md) before sharing backups or diagnostics.

## Known limits

- Google News headlines come from Google's public RSS feeds, which carry no pictures; your own feeds show pictures when they provide them.
- Work apps/widgets remain subject to administrator policy. Private Space is not supported.
- Icon packs and notification dots are not implemented. Folders cannot nest or occupy dock slots.
- Imported Android widgets require binding again. Cross-installation work entries may require manual placement. Backups exclude photo backgrounds and system widget capabilities.
- Secure lock-screen replacement and hinge-driven cross-display animation are not part of the launcher.

## Build

Use JDK 17 or Android Studio's bundled JDK, Android SDK 36, and the included Gradle wrapper. Set `ANDROID_HOME` or a local `sdk.dir` in `local.properties`.

```sh
./scripts/gradle.sh :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`. Release builds use R8 and resource shrinking; private signing material stays outside the repository. Follow [release instructions](docs/public-release.md) for signing and public-source export.

The project uses Kotlin, Jetpack Compose, and native widget hosting. Instrumentation runs on disposable emulators. Some integration fixtures require Google, Clock, Chrome, and a configured emulator; they are not commands for your everyday phone.

The [contributor code map](docs/architecture.md) explains the main components, data ownership and gesture/widget constraints.

## Feedback and contributions

Use issue templates with version, phone model, Android version, folded/unfolded state, and reproduction steps. Review screenshots and logs for personal/work information. See [contributing](CONTRIBUTING.md) and [changes](CHANGELOG.md).

iDuo Launcher builds on [Duo Launcher](https://github.com/jakesgoodapps/DuoLauncher) by Jake's Good Apps. Source is under the [MIT license](LICENSE); dependency notices are in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md). This independent project is unaffiliated with Apple, Google, or Samsung. The bundled dunes wallpaper ships with the app; app icons come from installed apps. Apple research media and Google application code are excluded from the public source and APK.
