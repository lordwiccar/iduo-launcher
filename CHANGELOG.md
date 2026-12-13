# Changelog

## 1.2.1

Google Play release (version code 14).

### New features
- After an update, Home shows once at the top which version is now installed; tapping the notice opens this changelog, the cross closes it. It replaces the update notification, which needed the notification permission and rarely appeared. iDuo no longer asks for that permission.

### Look and feel
- Smoother from the first swipe after an install or update: the app now ships a Baseline Profile, so Android compiles the code Home uses ahead of time. On a Galaxy Z Fold 7 at 120 Hz, page swipes dropped about half as many frames.
- Home's own scrolling while an icon is held at its top or bottom edge follows the display's refresh rate, so it is as smooth at 120 Hz as at 60 Hz.

### Fixes
- Home no longer crashes when a photo set as the wallpaper in iDuo covers the screen exactly in width or height.

## 1.2.0

Google Play release (version code 13).

### New features
- Apps in a Home folder can be put in any order: hold one and drag it onto another app's place. Dragging it out of the folder still puts it on Home.
- Home search suggests as you type, worked out on the phone: earlier searches by how often and how recently they were made, the word usually searched next, and names from the news headlines already downloaded. The best suggestion appears in grey in the field; the arrow beside the field, Tab or the right arrow key accepts it. Settings → Gestures & search → Search history turns the news names off and clears the history.
- Tinted icons take their colors from the wallpaper's palette (Material You, or Samsung's color palette): light on dark in dark mode, dark on light otherwise. Apps without a single-color icon get one made from their picture.
- Accent from the wallpaper, under Glass style, gives the dock and folders darker glass with a hint of the wallpaper's colors in dark mode.

### Look and feel
- A widget being moved shows at its full size, with its whole footprint on the grid: white where it fits, red where it cannot go.

### Fixes
- A widget dragged low on a Home with fewer rows now stays within the visible rows.

## 1.1.9

Google Play release (version code 12).

### New features
- Apps cloned with Samsung's Dual Messenger (Android's clone profile) appear in All apps next to their originals, with Android's badge, and can be put on Home, in the dock and in folders.

### Fixes
- Samsung foldables: folding or unfolding the phone no longer makes iDuo forget a wallpaper it set. Liquid glass kept bending the wallpaper only until then, and Home could lose the photo's chosen position.

## 1.1.8

Google Play release (version code 11).

### New features
- Home can have as few as one row of apps below the widget band, and a short grid rests on the bottom of the page, above the page dots.
- Widgets resize freely: a long press opens a frame with a handle on each corner, and apps in the way move aside.
- Tapping a widget in the picker places it straight away and opens its frame.
- Tapping the status ring offers Battery, Wi-Fi and Mobile network settings.

### Look and feel
- The widget menu and the Add to Home menu are small floating windows with icons. A widget's exact size folds away inside its menu.
- Customize launcher is now called Customize & settings.
- Search has the Liquid glass style, and small folders bend the wallpaper like the dock and large folders.
- Choosing Liquid glass explains that the wallpaper has to be set again in iDuo for all its effects.

### Fixes
- With six or more dock apps, the dock no longer runs into the status ring: the ring moves up to make room.
- The dock height slider now moves a tall dock.
- A short press on a clock or date widget no longer opens its menu, and holding a widget responds a little sooner.
- The resize frame and placement preview are no longer shifted down on screens with a camera cutout.

## 1.1.7

Second public release on Google Play (version code 10).

### New features
- Simplified Chinese, Japanese and Korean, following the system language or chosen in Settings.
- The left page can be an extra Home page for apps, folders and widgets instead of news, under Settings → Left page.
- Liquid glass style for the dock, folders, news and All apps, under Settings → Wallpaper & appearance. Its edges bend a wallpaper set in iDuo.
- The dock's background can be turned off, so its icons float on the wallpaper.

### Look and feel
- The status ring is redrawn: a slimmer ring, a narrower opening with square ends for the battery level, and a new Wi-Fi symbol. Without Wi-Fi it shows four signal bars with the network, such as 5G, in the bottom opening.
- The second SIM's signal dots stay visible when they are unlit.

### Fixes
- Galaxy Z Fold 8: opening the phone could leave Home stuck in a narrow strip in the middle of the inner screen. Home now tells the screens apart by the display itself, and restarts its window if it stays that narrow.
- The folding animation no longer stays blurred while the phone is left half open.

## 1.1.6

First public release on Google Play (version code 9).

### New features
- Icon shape: square, squircle or circle for app icons, under Settings → Wallpaper & appearance.
- Icon style: Dark puts each app's picture on a dark background, Tinted draws it in one light color; either always or only while iDuo is dark.

### Fixes
- Work apps' icons follow the chosen shape and keep their work badge.

## 1.1.5

Seventh release on Google Play (version code 8).

### New features
- Large folders: any folder on Home can be made large from its menu. It takes four places, its first three apps open with one tap, and the small icons in its corner open the whole folder.
- Folder shape: square, squircle or circle, under Settings → Wallpaper & appearance.

### Look and feel
- The Wi-Fi symbol in the status ring is drawn with thinner lines.

### Fixes
- Home keeps its place when the phone is folded, unfolded or rotated, or the display size changes, so All apps no longer stays cut off between two pages, as seen on the Galaxy Z Fold 8.

## 1.1.4

Sixth release on Google Play (version code 7).

### New features
- Notification badges: an optional red badge with the number of waiting notifications on apps on Home, in the dock and inside folders, and a red dot on a folder's small icons. Turn it on under Settings → Home; it needs notification access.
- Add apps to Home from the empty-space menu: tick any number of apps, they fill the page from the place you held, and the list shows how many new pages that adds.
- A letter index along the All apps list: touch or slide along it to jump to a letter.

### Look and feel
- The status ring keeps the battery level in its top opening; without Wi-Fi or mobile data its middle shows a cell tower.
- With two SIMs, the first SIM's dots keep their usual place and the second SIM's signal is a smaller curve of dots inside the ring.
- Dragging an app past the last page waits a little over a second before opening a new Home page, so pages are not added by accident.

### Fixes
- On a Galaxy Z Fold 8 cover set to a smaller display size, Home keeps the cover's one-page layout instead of the inner screen's two panes, and the folding animation no longer stays frosted.
- Turning Wi-Fi off with no other network removes its symbol from the status ring at once.

## 1.1.3

Fifth release on Google Play (version code 6).

### New features
- A folding animation: as you fold or unfold the phone, the half that swings tilts away, blurs and darkens, and Home comes into focus on the other screen. Switch it off under Settings → Home → Screen (Android 13 and later).
- With two SIMs in use, the second SIM's signal shows as a second row of dots, below the status ring above the dock and in the cover screen's top corner (Android 14 and later).

### Look and feel
- Without Wi-Fi, the mobile network (5G, 4G) is back in the middle of the status ring, with four signal dots below.
- Menus, text fields and dialogs have rounded corners and iDuo's blue-grey colours instead of Material's lilac.
- On the inner screen the news page takes one half, beside Home 1, and pages sliding out to the left fade away smoothly.

### Fixes
- Home no longer stays stuck between two pages when the phone is folded, unfolded or rotated while a swipe is settling.
- Renaming a folder puts the cursor after its name.

## 1.1.2

Fourth release on Google Play (version code 5).

### New features
- Add apps to a folder by ticking them in a list, or choose all of its apps at once, from the folder's menu.
- A picture beside each Google News article.
- The status ring shows the mobile network (5G, 4G) and, without Wi-Fi, airplane mode or the battery level in its middle.

### Look and feel
- The battery ring turns green while charging and yellow in battery saver.
- A short line in the dock parts your own apps from the recently opened ones.

### Fixes
- Widgets from other apps come back by themselves after the app is updated; if Android lets one go, iDuo reconnects it or offers Reconnect.
- Turning Wi-Fi off removes its symbol from the status ring.

## 1.1.1

Third release on Google Play (version code 4).

### New features
- A separate Home for the cover screen: mirror the inner screen or give the cover its own pages, with up to five columns when its dock slides in or hides.
- Three ways to show the cover screen's dock: always, sliding in from the right edge, or hidden.
- Two new All apps views: Library sorts apps into folders by purpose, like on iPhone, and On Home places every app on Home pages.
- A menu on a long-pressed app with its shortcuts, Remove, Uninstall, Icon and App info.
- Icon packs from Google Play, for all apps or a single one.
- Move and zoom your own photo wallpaper, separately for each screen.
- Folders in the dock, and recently opened apps in its empty places.
- A notification after each update that opens this changelog.

### Look and feel
- A redesigned status ring, at the top or above the dock on the cover screen.
- A blurred wallpaper behind All apps, the news page and folders, and a frosted dock that blurs exactly the wallpaper behind it.
- The cover screen stays upright; rotating it is an experimental option.

### Fixes
- Text in Settings is readable in dark mode again.
- The news page help points to Settings → News page.

## 1.1.0

Second release on Google Play (version code 3).

### Settings
- Redesign Settings. It opens over the whole screen, groups its sections into Customization, Controls and System & support, shows each section's current setting, and finds any setting by name. The inner screen shows the list beside the open section.
- Home keeps a live preview and the Cover or Inner screen choice at the top, the dock has its own section, each Home gesture has its own switch next to the status of the Home gestures service, and the news page is set up directly in Settings. Cards at the top point out when iDuo is not the Home app or Home gestures are off.
- Animate Settings: it rises from the bottom and slides away when closed, pages slide in from the right on the cover screen and cross-fade beside the list on the inner screen, and the predictive back gesture shrinks the page as you swipe.
- Add About, with the version, the developer, the original Duo Launcher project and the licences; an in-app Changelog; and Send feedback, which opens a Google form. They sit under Help & information.

### Search and gestures
- Add Home search: swipe up on Home, find apps as you type (ignoring accents), and send the phrase to Google with the search key or the magnifier.
- The app-search choice of the search button opens Home search instead of All apps.
- Lock the screen with a double tap on empty Home space, through the optional accessibility service (now "Home gestures"), so fingerprint and face unlock stay available.
- Swipe down, double tap and swipe up can each be turned off.

### News page
- Replace Google Discover on the left page with Google News. Discover could not work in Play builds, because Google only lets allow-listed launchers embed it. The news page shows Google News headlines for a chosen edition and sections, or your own RSS feeds.
- Offer 86 Google News editions from around the world, each checked to serve its own headlines, in a searchable list named in the app's language.
- Show each article's publisher and drop summaries that only repeat the headline.
- Remove the Discover host activities, the Google app overlay connection and the AndroidX Window dependency.

## 1.0.0

First release of iDuo Launcher, and the first release on Google Play.

- Rename the app to iDuo Launcher with the package `media.whitewhale.iduo`. Android installs it as a new app beside earlier Duo Launcher builds.
- Translate the app into Czech, Slovak, Polish and German, with a Language setting that follows the system language by default.
- Group Home icons into folders by dropping one onto another. Open folders size to their content up to 6 × 6 icons, page beyond that, grow out of their Home icon, blur Home behind them, and offer rename, move to page and ungroup.
- Add adjustable folder background transparency.
- Show Android's wallpaper on Home, including live wallpapers. A photo or the bundled iDuo dunes chosen in iDuo are set as the Android wallpaper on the Home screen, lock screen or both.
- Offer an RSS reader as an alternative to Google Discover on the left page, with source management behind a settings icon. The reader adds the internet permission; it only contacts the sources you add.
- Add a paged grid view for All apps, selectable under Home layout.
- Fix app search and other text fields: the keyboard opens and typing reaches the field while Discover is ready in the background.
- Keep Home, dock and folder shortcuts of apps that change their icon by switching launch activities.
- Allow four to eight dock apps and a Home grid of 4 × 4, 4 × 5 or 4 × 6 apps chosen on a scrolling wheel; long press on Home opens settings.

## Before iDuo

The entries below describe Duo Launcher, the project iDuo Launcher grew from. Those versions used another package name and cannot be updated to iDuo.

### 0.15.0-beta01

First public-beta preparation release. Tested scope and APK checksums accompany the release package.

- Add a skippable introduction for fresh installations and help through customization; existing layouts open directly.
- Improve recovery choices when Google Discover is unavailable.
- Show distinct Wi-Fi levels across the dot and three arcs.
- Preserve the current wallpaper when photo selection is canceled or fails, and improve interrupted preview recovery and temporary permission cleanup.
- Prepare optimized release builds, external signing, public-source export, and automated build checks.
- Add installation, update, permission, contribution, and compatibility documentation.

### 0.14.7

- Restore long-press pickup in scrollable Android widgets while preserving native vertical scrolling.

### 0.14.6

- Preserve the selected Home page or unfolded pair when returning from an app.

### 0.14.5

- Allow vertical scrolling inside native Android widgets.

## Earlier development

Home/All apps paging; right-side dock; overlapping unfolded pages and an unfolded-only workspace; native widgets and visual selection; cross-page dragging and temporary pages; work/personal profiles; Home folders; local wallpapers and daylight appearance; layout backup; Google search/Discover; long-press customization; and motion/recovery refinements.
