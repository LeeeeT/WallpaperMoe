# Wallpaper Moe / ウォールペーパー萌え

**English** · [日本語](README.ja.md) · [简体中文](README.zh-CN.md)

> A new wallpaper waits for you each time the screen turns on ♡ (◕‿◕✿)

[![Android 14+](https://img.shields.io/badge/Android-14%2B-3DDC84?logo=android&logoColor=white)](#install)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

Wallpaper Moe is a live wallpaper that changes itself. It gets wallpapers from online collections, from a folder on your device, or from your favorites. A change occurs when the screen goes off: each time, or at most each hour, each 6 hours or each day.

| Today | Home screen settings | Add a source | pixiv | Wallhaven |
| :---: | :---: | :---: | :---: | :---: |
| ![Today screen with the current wallpaper and history](fastlane/metadata/android/en-US/images/phoneScreenshots/1.png) | ![Home screen settings with brightness, contrast, blur and parallax](fastlane/metadata/android/en-US/images/phoneScreenshots/2.png) | ![List of the source types that you can add](fastlane/metadata/android/en-US/images/phoneScreenshots/3.png) | ![Settings of a pixiv source](fastlane/metadata/android/en-US/images/phoneScreenshots/4.png) | ![Settings of a Wallhaven source](fastlane/metadata/android/en-US/images/phoneScreenshots/5.png) |

## Features

- **Home and lock screen.** Both screens can use one source, or each screen can have its own source and frequency. Choosing a source, changing the wallpaper or changing the frequency on the lock screen separates it from the home screen. Each screen has its own brightness, contrast and blur. At unlock, the wallpaper changes smoothly from the lock look to the home look.
- **Sources that you build.** A source can use other sources. You configure a source one time and use it in many places.
- **History and favorites.** The last 20 wallpapers stay on the device at full size. Tap a heart to keep a wallpaper. You can put favorites in order.
- **Viewer.** Swipe and zoom through the history or the favorites. Set an image as the wallpaper, save it to the gallery, share it, or open its source page.
- **Next wallpaper tile and shortcut.** Add the tile to Quick Settings, or touch and hold the app icon, to change the wallpaper from anywhere.
- **Wallpaper colors.** The app gives the colors of the current wallpaper to Android, so the system theme can follow the wallpaper.
- **Ready in advance.** For each screen, the app downloads the next 3 wallpapers before they are necessary. Thus a change is immediate.
- **Unmetered networks only.** Downloads in the background can wait for Wi‑Fi.
- **Backup.** Export the sources, settings and favorites to one file, and import them on a different device.

## Sources

| Source | What it does |
| --- | --- |
| **Combine** | Uses two or more sources at random, in turn, or as fallbacks. |
| **Nekos.best** | Gets anime artwork from the kinds that you select, at random or in turn. |
| **pixiv** | Gets illustrations from a ranking, from the artists that you follow, from your bookmarks, from your recommendations, from one artist or from a tag search. You select the content levels and the aspect ratio, and you can hide AI-generated works. You must sign in to pixiv. |
| **Wallhaven** | Searches wallhaven.cc by text, category, purity, aspect ratio and order. |
| **Unsplash** | Gets random photos for a search or from the Wallpapers topic, in the aspect ratio that you select. |
| **Pandora** | Gets images from Xiaomi's public wallpaper channels. |
| **Save for later** | Saves wallpapers from a different source and uses them again, also when you are offline. |
| **Favorites** | Uses the wallpapers that you marked with a heart, at random or in your order. |
| **Device folder** | Uses the images in a folder on your device and in its subfolders. |
| **Picsum** | Gets photos from picsum.photos, at random or in turn. |
| **Bing** | Gets the Bing picture of the day in the resolution that you select. |
| **Wikipedia** | Gets the Wikipedia picture of the day, newest first or at random. |
| **NASA** | Gets the NASA Astronomy Picture of the Day, newest first or at random. |
| **Spotlight** | Gets Microsoft Spotlight pictures for a country, in portrait, landscape or both. |
| **Google Pixel** | Gets wallpapers from the Google Pixel wallpaper collection, from one category or all categories. |
| **OWalls** | Gets light or dark pictures from the OWalls collection. |
| **Lemmy** | Gets pictures from a Lemmy community that you name, in the sort order and post type that you select. |
| **Pixabay** | Searches Pixabay photos, illustrations or vectors by text, aspect ratio, color and content type. |

## Install

Wallpaper Moe requires **Android 14 or newer**.

[![Get it on F-Droid](https://f-droid.org/badge/get-it-on.png)](https://f-droid.org/packages/dev.leeeet.wallpapermoe/)

[![Get it on Obtainium](https://github.com/ImranR98/Obtainium/raw/main/assets/graphics/badge_obtainium.png)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22dev.leeeet.wallpapermoe%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FLeeeeT%2FWallpaperMoe%22%2C%22author%22%3A%22LeeeeT%22%2C%22name%22%3A%22Wallpaper%20Moe%22%7D)

1. Download the latest APK from [GitHub Releases](../../releases).
2. Install it. Android can ask you to allow installs from the app that opened the APK.
3. On **Today**, tap **Activate Wallpaper Moe**. In the Android preview, apply the wallpaper to the home screen and the lock screen.

## Privacy

Wallpaper Moe has no ads, no analytics and no tracking. All data stays on the device. Android cloud backup does not include it.

The app connects only to the providers of the sources that you configure:

- Wallhaven requests contain your filters. The app sends your API key only for searches that include NSFW images.
- pixiv requests contain your feed, your filters and the sign-in token of your account. The token stays on the device.
- Unsplash requests contain your search and the aspect ratio.
- Nekos.best requests contain the kind of artwork.
- Pandora requests contain the app version, the language, the screen width, the time and a random identifier for this installation.
- Picsum, Bing, Wikipedia, NASA, Spotlight, Google Pixel, OWalls and Pixabay requests contain your filters. Pixabay requests also contain your search text.
- Lemmy requests contain the community name, the sort order and the post type, and go to the lemmy.ml instance.
- The device folder source reads only the folder that you choose.

The backup file does not contain the Wallhaven API key or the pixiv sign-in. After you import a backup on a different device, add them again.

## For contributors

The repository has a Nix development environment:

```bash
nix develop --command ./gradlew :app:installDebug
```

The debug build has the application ID `dev.leeeet.wallpapermoe.debug`, so it installs next to the release build.

To start an emulator with the host GPU:

```bash
nix run .#emulator
```

To make a release, read [RELEASING.md](RELEASING.md).

## Credits

- Wallpaper Moe is made by [LeeeeT](https://github.com/LeeeeT). This work builds on that project.
- The new sources follow the source coverage of [WallYou](https://github.com/you-apps/WallYou) by You Apps. The implementations in this repository are original. No code from WallYou is included.
- The services and trademarks belong to their owners.

## License and services

Wallpaper Moe is available under the [MIT license](LICENSE).

Wallpaper Moe has no connection with wallhaven.cc, pixiv, Unsplash, Nekos.best, Xiaomi, Picsum, Microsoft, Wikipedia, NASA, Google, Lemmy or Pixabay, and they do not endorse it. The terms of the creators and providers apply to the wallpaper images.

Made with ♡ for everyone who loves moe. (ﾉ◕ヮ◕)ﾉ*:･ﾟ✧
