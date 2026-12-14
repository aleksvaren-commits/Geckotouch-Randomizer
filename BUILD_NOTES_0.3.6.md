# Geckotouch Randomizer 0.3.6

## Fix for voice-pack downloads
- GitHub Releases asset redirects are now followed explicitly, including cross-host HTTPS redirects.
- Download errors now include the HTTP status and final host to help diagnose network/CDN issues.
- Added explicit GET, identity encoding, and connection-close headers for Android device compatibility.
- Voice-pack release remains `tts-models-v0.3.5`; existing published model archives are reused.
- Android versionCode: 9; versionName: 0.3.6.

Build with the existing GitHub Actions workflow. This source update has not been compiled on a physical Android device in this environment.
