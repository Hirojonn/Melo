# Melo

Melo is an Android music player for audio stored on your device.

## Current features

- Browse and search audio files stored on the device.
- Play, pause, and skip through the local music queue, with repeat, seek, and a queue view.
- Apple Music/Spotify-style crossfade between tracks (Settings → Playback: off, 3s, 6s, or 12s; short tracks fade less, manual skips and repeat-one never fade), built on the same two-player standby handoff as the lossless upgrade swap.
- Spotify-style Smart Shuffle and related queues: Melo learns plays/skips per song, then mixes familiar favourites with discovery, rests recently played artists, and demotes tracks you skip.
- Endless Autoplay (Settings → Playback): when a queue is about to end, Melo appends more related songs (deduped against everything already heard this session) and keeps going indefinitely, like Spotify Autoplay. Repeat-all/one still loop the written queue.
- An artwork-adaptive now-playing screen: the poster fills the screen and its dominant colours tint the backdrop, progress bar, and controls (falling back to the default teal palette when a track has no artwork).
- A floating navigation bar with a mini-player (artwork, progress, play/pause, next) and a raised centre player button that shows the current track's artwork — spinning like a disc while playing — and opens the now-playing screen. Adjust local audio access in Settings.

## Build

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
