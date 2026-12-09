# YT Extractor (YT Metadata Extractor)

Android app built with Kotlin & Jetpack Compose to extract YouTube video thumbnails (MaxRes, HD, Medium), titles, channel names, descriptions, and SEO tags using YouTube's oEmbed API and Firebase AI Logic with Google Search grounding.

## Direct APK Download Options

### Option 1: Directly from Google AI Studio
Use the AI Studio **Settings / Build APK** menu option to generate and download the APK directly without GitHub.

### Option 2: Enable 1-Click APK Download on GitHub
Because GitHub OAuth exports do not allow pushing `.github/workflows/*` files from external tools without the `workflow` scope, create `.github/workflows/build-apk.yml` directly on GitHub (`Add file` → `Create new file`) with the following content:

```yaml
name: Build APK & Publish 1-Click Release

on:
  push:
    branches: [ main, master ]
  workflow_dispatch:

permissions:
  contents: write

jobs:
  build-apk:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'
      - uses: android-actions/setup-android@v3
      - uses: gradle/actions/setup-gradle@v4
      - name: Accept Android SDK licenses & install SDK 36.1
        run: |
          yes | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses || true
          "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "platforms;android-36" "build-tools;36.0.0" || true
      - name: Prepare keystore & Gradle wrapper
        run: |
          chmod +x gradlew
          if [ -f debug.keystore.base64 ]; then
            base64 -d debug.keystore.base64 > debug.keystore
          elif [ ! -f debug.keystore ]; then
            keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
          fi
      - name: Build Debug APK
        run: ./gradlew assembleDebug
      - name: Rename APK
        run: cp app/build/outputs/apk/debug/app-debug.apk YT-Extractor.apk
      - uses: actions/upload-artifact@v4
        with:
          name: YT-Extractor-APK
          path: YT-Extractor.apk
      - uses: softprops/action-gh-release@v2
        with:
          tag_name: v1.0.${{ github.run_number }}
          name: YT Extractor v1.0.${{ github.run_number }}
          make_latest: true
          files: YT-Extractor.apk
        env:
          GITHUB_TOKEN: ${{ secrets.GITHUB_TOKEN }}
```

Once added on GitHub, every build creates a **1-click download link** at:
`https://github.com/<YOUR_USERNAME>/<YOUR_REPO>/releases/latest/download/YT-Extractor.apk`
