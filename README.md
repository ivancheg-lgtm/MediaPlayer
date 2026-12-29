# Media Player

A simple Android video player for MP4 and MKV files, built with AndroidX Media3 (ExoPlayer).

## Features
- Select videos using Android's system file picker.
- Playback controls: play, pause, seek.
- MP4 and Matroska (MKV) container support where the Android device supports the contained audio/video codecs.

## Build APK
Every push to `main` starts the GitHub Actions workflow. You can also run it manually from **Actions → Build Android APK → Run workflow**.

When the workflow completes, download **MediaPlayer-debug-apk** from the run's Artifacts section.

## Notes
MKV is a container, not a codec. Playback depends on the codecs supported by the Android device and the specific file.
