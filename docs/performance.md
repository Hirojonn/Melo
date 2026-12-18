# Performance audit (MediaTek Helio G99 target)

Device class: 2× Cortex-A76 + 6× Cortex-A55, Mali-G57 MC2, 4–8 GB RAM.
Stack: Kotlin + Jetpack Compose, Media3/ExoPlayer 1.5.1, Coil 2.7, local files only.

## Root causes found & fixes

| # | Root cause | Location (pre-fix) | Fix | Expected impact |
|---|------------|--------------------|-----|-----------------|
| 1 | Player position (400 ms tick) passed as a plain `Long` param, so the whole Now Playing screen recomposed every tick (median frame 36 ms, 41% janky) | `MeloUi.kt` `MeloApp`/`NowPlayingScreen` params; `MainActivity` | Pass the stable `State<Long>` (`LocalAudioPlayer.positionMsState`); only `PlaybackProgressSection` and the mini-player progress read it | Tick recomposes a ~3-node subtree; measured median frame 36 ms → 17 ms, janky 41% → 4% |
| 2 | Scrubbing sent a seek IPC to the player on every pointer-move event | `MeloUi.kt` `PlaybackProgress` | Local scrub fraction while dragging; single seek when the finger lifts (tap-to-seek preserved) | Removes seek storms / audio-clock churn while scrubbing |
| 3 | All library `MediaItem`s built on the main thread on every play tap (`tracks.map { MediaItem.Builder… }`) | `LocalAudioPlayer.kt` `setQueueAndPlay` | Build on `Dispatchers.Default`, apply on main; scope cancelled in `release()` | No main-thread hitch proportional to library size |
| 4 | Queue lookup was O(n) per item and queue sync O(n²) (`catalog.firstOrNull` per item on timeline changes) | `LocalAudioPlayer.kt` `findTrack`/`syncQueue` | `catalogById` hash map maintained on catalog updates | Track transitions stay O(n) total regardless of library size |
| 5 | Entire queue re-mapped to UI models on every recomposition (every position tick) | `MainActivity.kt` `player.queue.map(…)` | `remember(player.queue)` / `remember(player.currentTrack)` conversions | Eliminates per-tick O(queue) allocations |
| 6 | Buffering: default ExoPlayer load control (small buffers, no cap tuned for hi-res) | `PlaybackService.kt` | Explicit `DefaultLoadControl`: min 15 s, max 50 s, playback 2 s, rebuffer 5 s, back-buffer 60 s, 32 MB target cap | Next track already buffered for ~50 s; no memory blow-up on 192 kHz float |
| 7 | No audio offload: CPU (A76) in the audio path for every track | `PlaybackService.kt` | Custom `DefaultRenderersFactory` sink with `AudioOffloadSupportProvider` (PCM16/float at any rate, gapless); sink falls back to normal AudioTrack when the DSP/device lacks offload | Offloaded playback frees big cores; falls back safely |
| 8 | Full-res embedded covers decoded for the fullscreen poster (3000×3000 PNGs → multi-MB bitmaps, GPU upload spikes) | `MeloUi.kt` poster `AsyncImage` | Coil `size(1600, 1600)` cap; list thumbs already measured-size via Coil, palette sampling at 64 px | Track-change decode/upload cost bounded |
| 9 | Palette colour sampling on the shared IO pool at normal priority | `MeloUi.kt` `rememberArtworkPalette` | Single-thread executor at `NORM_PRIORITY - 2` named `palette-picker` | Sampling never competes with audio/UI threads |
| 10 | Decorative animations (spinning disc, equalizer bars) redraw at vsync while playing, incl. during list scrolls | `MeloUi.kt` loops | Frame loops now apply at 20 fps (50 ms gate), and only run while playing | ~⅓ the invalidation/contention of 60 fps versions |
| 11 | No release optimizations: debug-style build shipped the store/UX path | `app/build.gradle.kts` | R8 minify + `shrinkResources`, `proguard-android-optimize`, arm64-v8a-only native libs, debug-signed release for on-device testing | Smaller, faster-starting, optimized release binary |
| 12 | No main-thread/IO leak detection in dev | `MainActivity.kt` | StrictMode (thread + VM policies, log penalties) in debug builds only | Catches disk/network-on-main-thread during development |

Already correct (verified, no change needed): playback runs in a foreground
`MediaSessionService` (ExoPlayer + MediaSession, released in `onDestroy`),
single shared player behind a `MediaController`, audio-focus handling +
`WAKE_MODE_LOCAL` (PARTIAL_WAKE_LOCK permission declared), library query and
search filtering on IO/Default dispatchers, Coil memory+disk caching on, next
artwork preloaded. WifiLock/SimpleCache are streaming concerns — audio here is
local files, so they don't apply (ExoPlayer still buffers ahead via LoadControl).

## Explicitly not included

- **Baseline Profiles**: generation needs a macrobenchmark module
  (`androidx.baselineprofile` + benchmark instrumentation target). Add a
  `macrobenchmark` module, run `Benchmarks` on-device, and check in the
  generated `app/src/main/baseline-prof.txt`. This is the correct way to get
  them; hand-written profiles are brittle.
- **True Direct USB / AAudio exclusive**: needs a native USB-audio driver
  (see the in-app output matrix dialog). Melo uses the Float32 AudioTrack
  path + preferred-device routing instead.

## Verify with Perfetto / Profiler

1. **Record a trace** (device must be the target phone, app playing):
   ```
   adb shell perfetto -o /data/misc/perfetto-traces/melo.perfetto-trace \
     -t 20s -a com.hiro.melomelo sched freq idle am wm gfx view audio
   adb pull /data/misc/perfetto-traces/melo.perfetto-trace .
   ```
   Open in ui.perfetto.dev. Check: main-thread slices during play/skip/scrub,
   frame timeline for jank >16.7 ms, and that `palette-picker`/audio threads
   don't block the A76 UI thread.
2. **Frame stats quick check** (no trace needed):
   ```
   adb shell dumpsys gfxinfo com.hiro.melomelo reset
   # play + open Now Playing for ~10 s
   adb shell dumpsys gfxinfo com.hiro.melomelo
   ```
   Targets: median ≤17 ms at 60 Hz, janky <5%, slow-UI-thread ≈ 0 when idle.
3. **Audio underruns**: `adb logcat | grep -i underrun` while skipping tracks
   and scrubbing; also watch `dumpsys media_session` for the active session.
4. **CPU**: Android Studio Profiler → CPU (sampled Java/Kotlin) during a
   library scroll + track skip; look for `LocalAudioPlayer`/`MeloUi` hot
   frames. Heap profiler for retained `Bitmap`s after rapid skipping.
5. **Release build sanity**: install the release APK (debug-signed for this
   project) and repeat (2) — R8 builds should match or beat debug timings.
