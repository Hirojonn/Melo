# Melo

Melo is an Android music player for local files, YouTube Music discovery and compatible online audio sources.

## Current features

- Browse and search audio files stored on the device.
- Play, pause, and skip through the local music queue, with repeat, seek, and a queue view.
- Apple Music/Spotify-style crossfade between tracks (Settings → Playback: off, 3s, 6s, or 12s; short tracks fade less, manual skips and repeat-one never fade), built on the same two-player standby handoff as the lossless upgrade swap.
- Spotify-style Smart Shuffle and related queues: Melo learns plays/skips per song, then mixes familiar favourites with discovery, rests recently played artists, and demotes tracks you skip.
- Endless Autoplay (Settings → Playback): when a queue is about to end, Melo appends more related songs (deduped against everything already heard this session) and keeps going indefinitely, like Spotify Autoplay. Repeat-all/one still loop the written queue.
- An artwork-adaptive now-playing screen: the poster fills the screen and its dominant colours tint the backdrop, progress bar, and controls (falling back to the default teal palette when a track has no artwork).
- A floating bottom bar: labelled tabs with the mini-player docked on top (artwork as a disc that spins while playing, progress, play/pause, next). Tap it or swipe up to open the player; swipe down to stop.
- Lyrics, source and queue controls directly on the player. Light, dark and system themes. Adjust local audio access in Settings.

## Canvas and audio

- **Canvas** is enabled in Settings → Appearance. In Now Playing, tap Canvas to use a video from your device for the current song. Melo disables the video's audio track, loops the picture and releases its decoder in the background. Use animated artwork to return to the eight-second color loop. System reduced-motion settings take priority.
- **Settings → Audio pipeline** shows the source format, decoder, effects, Android AudioTrack format and active route reported during playback. Equal rates at AudioTrack cannot establish bit-perfect output. Android can mix or resample further.
- **Auto** prefers USB and returns to Standard on disconnect. **Standard** clears Melo’s device preference. Android may still choose USB. **USB DAC** keeps a USB preference for reconnection. **Exact** prefers your chosen device while available. These modes all use Android audio.
- **Online sources** accepts an HTTPS BitChord server or its `manifest.json` URL. Check the manifest, choose the requested quality, then save. Imports accept JSON source lists or one address per line. A source must provide search and stream endpoints and return a playable unencrypted HTTPS stream. A streaming service’s website or subscription login alone won’t work as a manifest. Only use trusted providers you have access to. Source links and settings are stored in app preferences.
- **Switching** keeps the current recording audible while a second player prepares a matching copy. Automatic upgrades check the decoded format. Manual switches also allow returning to YouTube. Search results from a specific provider try that provider first.

### Finding lossless music

- For a personal online library, the [self-hosted BitChord add-on](https://github.com/rairulyle/bitchord-selfhosted-addon) serves original files from Jellyfin, Plex or Navidrome. Supply the private HTTPS manifest from your server. Melo supports ordinary HTTP add-on resources over TLS. Servers that require BitChord-specific app authentication are incompatible.
- For files to keep on the phone, [Bandcamp](https://get.bandcamp.help/en/articles/15263234-in-which-formats-can-i-download-my-purchases) and the [Qobuz download store](https://help.qobuz.com/en/articles/10167-what-are-the-different-audio-formats-available-for-download) offer FLAC purchases. Extract the files into the device’s Music folder and allow library access.
- [Apple Music](https://support.apple.com/en-us/118295) offers subscription lossless streaming in its own Android app. This is separate from Melo’s source picker.

## YouTube account setup

Melo uses [Google Identity Services](https://developer.android.com/identity/authorization) and the [YouTube Data API](https://developers.google.com/youtube/v3/docs/channels/list) to verify the selected channel and show recent music likes on Home. Account access is separate from stream resolution. Signing in does not unlock Premium playback or lossless audio.

1. In Google Cloud, enable YouTube Data API v3. Configure the OAuth consent screen for `https://www.googleapis.com/auth/youtube.readonly` and add test users if the project is in testing.
2. Run `gradlew.bat :app:signingReport`. [Register an Android OAuth client](https://developers.google.com/workspace/guides/create-credentials#android) for `com.hiro.melomelo` with the SHA-1 of each signing certificate used to install Melo.
3. On an Android device with Google Play services, open Settings → YouTube Music → Sign in. Confirm the verified channel. Melo stores its ID and rechecks authorization on launch. Sign out removes the local link. Manage Google permissions in your Google Account.

## Code layout

Everything is in `app/src/main/java/com/hiro/melomelo`. Playback, search and storage are at the top level; the interface is in `ui/`, one file per screen:

- `MeloApp.kt` is the shell (theme, tabs, system bars), and `PlayerState.kt` holds the state and actions it passes down.
- `MeloTheme.kt` holds colours, type and spacing. `MeloComponents.kt` holds the shared buttons, rows, cards and sheets. Build new screens from these.

## Build

Run `gradlew.bat :app:testDebugUnitTest` for playback, source, account and Compose UI tests. The UI tests write local screenshots under `app/build/reports/screens`.

Open the project in Android Studio and let Gradle sync, or run `gradlew.bat :app:assembleDebug` from Windows (requires a JDK 17 on `JAVA_HOME` or `PATH`). This generates separate `arm64-v8a` and `armeabi-v7a` APKs plus a universal APK under `app/build/outputs/apk/debug/`.

### Local API keys

Before syncing or building, add these values to the root `local.properties` file. Keep this file local; it is ignored by Git.

```properties
MELO_YOUTUBE_API_KEY=your-key
MELO_YOUTUBE_PO_TOKEN_API_KEY=your-key
MELO_YOUTUBE_VR_IOS_API_KEY=your-key
MELO_YOUTUBE_VR_QUEST_API_KEY=your-key
MELO_PO_TOKEN_REQUEST_KEY=your-key
```

These keys are bundled into the APK so the app can make its YouTube requests. Moving them out of source prevents accidental publication in this repository, but does not make them secret from someone who can inspect the APK. Restrict the keys with the provider and rotate any key that has already been exposed.

The app requests audio-library permission to list local music. Playback runs through a Media3 `MediaSessionService`, so system/media controls can drive it while the app is in the background.
