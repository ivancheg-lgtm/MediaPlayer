# Media Player

Android video player for MP4 and MKV, built with AndroidX Media3 (ExoPlayer).

## Features
- Compact portrait interface.
- Open local videos through Android's file picker.
- Play videos directly from SMB network shares (SMB2/SMB3 via jcifs-ng).
- Username/password authentication for SMB servers.

## Open a video from SMB
1. Make sure the phone and the SMB server/NAS are reachable on the same network (or through your VPN).
2. In the app, tap **Сетевой SMB**.
3. Enter the full file URL, for example: `smb://192.168.1.10/Video/movie.mkv`.
4. Enter the SMB username and password, then tap **Открыть**.
5. If the share allows guest access, leave username and password blank.

Use a direct path to a video file, not just the share folder. Encode spaces in the URL as `%20`.

## Build APK
Every push to `main` starts GitHub Actions. You can also run it manually from **Actions → Build Android APK → Run workflow**.

When the workflow completes, download **MediaPlayer-debug-apk** from the run's Artifacts section.

## Notes
- MKV and MP4 support depends on the audio/video codecs supported by the Android device.
- SMB access requires the server to be reachable and SMB credentials/permissions to be valid. Do not expose SMB port 445 directly to the public internet; use a trusted LAN or VPN.
