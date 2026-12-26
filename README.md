<div align="center">
  <h1>🎧 Melo</h1>
  <p><strong>Your music, your way.</strong></p>
  <p>A native Android player for your personal library, music discovery, and compatible online sources.</p>
  <p>
    <img alt="Android 8.0 and newer" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white">
    <img alt="Version 1.2" src="https://img.shields.io/badge/Version-1.2-171717?style=for-the-badge">
  </p>
  <p>
    <a href="#features">Features</a> ·
    <a href="#getting-started">Getting started</a> ·
    <a href="#online-sources">Online sources</a> ·
    <a href="#build-from-source">Build from source</a>
  </p>
</div>

Melo brings local music, discovery, and playback controls together in one Android app. Play audio stored on your device, explore YouTube Music, or connect a compatible online source. Melo is a player, not a music service: it does not provide tracks or bypass a provider's access requirements.

## Features

| | |
|---|---|
| 🎵 **Your library**<br>Browse, search, and play audio files on your device. | 🔀 **A queue that keeps moving**<br>Smart Shuffle, related tracks, and Endless Autoplay. |
| 🎨 **Personal playback**<br>Artwork-adaptive Now Playing, lyrics, queue controls, and Canvas. | 🌊 **Smoother listening**<br>Optional crossfade and lossless-source switching. |
| 🎚️ **Audio controls**<br>Equalizer, bass boost, output selection, and playback pipeline details. | 🌐 **More ways to listen**<br>YouTube Music discovery and compatible online sources. |
| 🌓 **Your preferred look**<br>Light, dark, and system themes. | 📱 **Made for Android**<br>Background playback and system media controls. |

### What's new in 1.2

- Artwork-adaptive Now Playing and video Canvas.
- Equalizer, bass boost, audio pipeline details, and output-device selection.
- Crossfade, smarter shuffle, and Endless Autoplay.
- More reliable playback and smoother source switching.

## Getting started

Melo runs on **Android 8.0 (API 26) or newer**. Allow audio access when prompted to browse music stored on your device. You can use local playback without connecting a Google account or an online source.

## Online sources

1. Open **Settings → Online sources** and choose **Add source**.
2. Enter the HTTPS address of a compatible BitChord add-on or its `manifest.json`.
3. Check the manifest, choose a quality, and save.

The add-on must provide search and stream endpoints and return a playable, unencrypted stream over HTTPS. A streaming service's website or subscription login is not an add-on manifest. Use only sources you trust; source addresses and settings are stored in app preferences.

For a personal library hosted on Plex, Jellyfin, or Navidrome, try the [self-hosted BitChord add-on](https://github.com/rairulyle/bitchord-selfhosted-addon). Melo supports ordinary add-on requests over TLS; add-ons that require BitChord-specific app authentication are not compatible.

## Playback and audio

### Queue and transitions

- **Smart Shuffle** learns from plays and skips, mixing familiar tracks with discovery.
- **Endless Autoplay** adds related songs as the current queue runs low. Repeat modes continue to apply to the written queue.
- **Crossfade** is available under **Settings → Playback**: off, 3, 6, or 12 seconds. Short tracks fade less; manual skips and repeat-one do not crossfade.
- **Source switching** prepares the next player while keeping the current track audible. Automatic upgrades check the decoded format; you can also switch sources manually.

### Canvas

Enable Canvas in **Settings → Appearance**, then open Canvas in Now Playing to use a video from your device. Melo mutes the video's audio, loops its picture, and releases the video decoder in the background. Animated artwork returns to the short color loop; system reduced-motion settings take priority.

For tracks with a YouTube ID, choose **Watch this track on YouTube**, or paste a YouTube watch, Shorts, or share link. Melo remembers the selection per track and opens it in the official YouTube player. YouTube playback pauses Melo; close the player and press Play to resume. If embedding is restricted, use **Open in YouTube**.

### Audio output

**Settings → Audio pipeline** reports playback's source format, decoder, effects, Android AudioTrack format, and active route. Equal rates at AudioTrack do not prove bit-perfect output; Android may mix or resample audio further.

Output modes use Android audio routing:

- **Auto** prefers USB and returns to Standard when the device disconnects.
- **Standard** clears Melo's device preference; Android may still choose USB.
- **USB DAC** keeps a USB preference for reconnection.
- **Exact** prefers a selected device while it is available.

The equalizer and bass boost apply to the phone speaker, leaving headphones and DACs untouched.

### Finding lossless music

- For a personal online library, use a compatible [self-hosted BitChord add-on](https://github.com/rairulyle/bitchord-selfhosted-addon) connected to your own server.
- For files to keep on your phone, [Bandcamp](https://get.bandcamp.help/en/articles/15263234-in-which-formats-can-i-download-my-purchases) and the [Qobuz download store](https://help.qobuz.com/en/articles/10167-what-are-the-different-audio-formats-available-for-download) offer FLAC purchases. Put downloaded files in your device's Music folder and allow library access.
- [Apple Music lossless](https://support.apple.com/en-us/118295) is available in Apple's Android app; it is separate from Melo's source picker.

## YouTube Music account

Connecting an account is optional. Melo uses Google sign-in to verify a YouTube channel and show recent music likes on Home. This does not unlock Premium playback or lossless audio.

To configure sign-in for your own build:

1. In Google Cloud, enable the YouTube Data API v3. Configure the OAuth consent screen for `https://www.googleapis.com/auth/youtube.readonly`; add test users if the project is in testing.
2. Run `gradlew.bat :app:signingReport` and register an [Android OAuth client](https://developers.google.com/workspace/guides/create-credentials#android) for package `com.hiro.melomelo`, using the SHA-1 for the signing certificate you install with.
3. On a device with Google Play services, open **Settings → YouTube Music → Sign in** and confirm the verified channel.

Melo stores the channel ID locally and rechecks authorization on launch. Signing out removes the local link; Google permissions can be managed in your Google Account. If sign-in reports Google error 10 or closes without connecting, check the OAuth client certificate and consent-screen test-user configuration.

## Build from source

You need **JDK 17** and the Android SDK. Open the project in Android Studio and let Gradle sync, or build from Windows:

```powershell
.\gradlew.bat :app:assembleDebug
```

The build produces `arm64-v8a`, `armeabi-v7a`, and universal APKs under `app/build/outputs/apk/debug/`.

Run the unit and UI tests with:

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

UI test screenshots are written to `app/build/reports/screens`.

### YouTube API keys

Before syncing or building, add the following values to the root `local.properties` file. Keep this file local; it is ignored by Git.

```properties
MELO_YOUTUBE_API_KEY=your-key
MELO_YOUTUBE_PO_TOKEN_API_KEY=your-key
MELO_YOUTUBE_VR_IOS_API_KEY=your-key
MELO_YOUTUBE_VR_QUEST_API_KEY=your-key
MELO_PO_TOKEN_REQUEST_KEY=your-key
```

These values are bundled into the APK for YouTube requests. Keeping them out of source control prevents accidental publication, but does not make them secret from someone who can inspect the APK. Restrict the keys with their provider and rotate any key that has already been exposed.

## Project layout

The app's Kotlin sources are in `app/src/main/java/com/hiro/melomelo/`. Playback, search, and storage code live at the package root; Compose screens and shared UI components are in `ui/`. `MeloApp.kt` provides the app shell and `PlayerState.kt` defines the UI state and actions.

Playback runs through a Media3 `MediaSessionService`, so system media controls continue to work when Melo is in the background.
