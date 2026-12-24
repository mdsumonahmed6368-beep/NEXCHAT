# NEXCHAT GitHub Actions APK Build

1. Create a private GitHub repository named `NEXCHAT` under your account.
2. Upload/extract the contents of this ZIP to the repository root and push to `main`.
3. Open the repository's Actions tab and enable Actions if GitHub asks.
4. The workflow builds a debug-signed APK and uploads it as an artifact.
5. To create a GitHub Release, create and push a tag such as `v1.0.0`. The workflow attaches the debug APK to that release.

Important:
- This workflow intentionally builds a debug APK because this ZIP does not include a release signing keystore. Do not publish a debug-signed APK to production.
- For a production release, configure a private upload keystore and GitHub Actions secrets before distributing.
- Never commit keystores, passwords, Agora App Certificate, or other private secrets.
