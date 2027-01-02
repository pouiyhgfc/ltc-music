# LTC Music: full guide

[← Back to the download](../README.md)

A simple music player for the music on your phone. Songs, folders, artists and playlists, and nothing you don't need.

## What it does

- **Songs, Folders, Artists, Playlists.** Four tabs at the bottom. Search by song, artist or album.
- **Only music.** Ringtones, recordings and WhatsApp are off by default. Choose yourself under **Settings**.
- **Queue.** Press and hold a song for **Play next**, **Add to queue** or **Add to playlist**.
- **Favourites.** Tap the heart on the player.
- **Sleep timer**, shuffle and repeat.
- **Remembers where you were**, also after a restart. Play from the lock screen or with your earphones.

## Install

1. On your phone, tap [this download link](https://github.com/pouiyhgfc/ltc-music/releases/latest/download/LTC-Music.apk). Your browser may warn about `.apk` files: choose to download anyway.
2. Open the file. Android asks once whether your browser may install apps: allow it, go back and tap **Install**.
3. Open LTC Music. Tap **Allow access** so it can see your music.

You need Android 13 or newer and a 64-bit (arm64) phone, which is nearly every phone from recent years.

### Updates

When there's a new version, a line appears at the top the next time you open the app. Tap **View** to see what's new and **Update** to install it. Your settings stay.

The first time, Android asks whether LTC Music may install apps. Allow it, go back and tap **Update** again. Android then shows its own install screen.

**Settings** shows your version at the top, with the button **Check for updates**. Turn off **Check automatically** if you only want to check yourself. Version 1.1.1 and older can't do this yet: install the new version once from the download link.

## If the music stops with the screen off

Some phones close apps to save battery. Turn that off for LTC Music in the app's info screen (press and hold the app icon, then **App info**). Names differ a little per Android version:

- **Xiaomi, Redmi, POCO:** Battery saver → **No restrictions**, and turn on **Autostart**.
- **Samsung:** Battery → **Unrestricted**.
- **OnePlus, Oppo, realme:** Battery usage → **Allow background activity**.
- **Pixel and others:** App battery usage → **Unrestricted**.

Other brands: see [dontkillmyapp.com](https://dontkillmyapp.com).

## Good to know

- Playlists remember a song by its folder and file name. Move or rename the file and it disappears from the playlist.
- It doesn't show lyrics, change song details or stream music.
- Tested on an emulator, not yet on many real phones. The battery settings above come from the phone makers' own menus and may be named differently on yours.

## Privacy

The app uses the internet for one thing: looking on GitHub for a new version, at most once a day, and downloading it if you tap **Update**. Nothing about you or your music is sent. As with any website, GitHub does see your IP address. You can turn it off in **Settings**. No account, no ads, no tracking. If you have Android's own backup turned on, that backup also holds what this app remembers, such as your settings, what you opened and where you stopped.

## Build it yourself

You need JDK 21 and the Android SDK (platform 37).

```
./gradlew testDebugUnitTest :app:assembleRelease
```

The app ends up in `app/build/outputs/apk/release/`. Without the signing key you get a test version, signed with Android's own debug key. Android won't install that over the version from the Download button: remove that one first, which also removes its settings and playlists.

Notes on how it's built (in Dutch): [techniek.md](techniek.md). Sources used: [referenties.md](referenties.md).

## Credits and licence

- [AndroidX Media3](https://github.com/androidx/media), Apache 2.0
- [nextlib](https://github.com/anilbeesetti/nextlib) with FFmpeg, GPL 3.0: plays sound and video your phone can't play by itself
- [Jetpack Compose and AndroidX](https://developer.android.com/jetpack/androidx), Apache 2.0
- [Figtree](https://github.com/erikdkennedy/figtree) typeface, SIL Open Font License 1.1 ([text](../deel/src/main/assets/OFL-Figtree.txt))

This app is free software under the [GNU GPL 3.0](../LICENSE). You may use, change and share it, as long as you share the source code under the same licence.
