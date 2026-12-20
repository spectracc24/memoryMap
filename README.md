# Memory Map

**Turn meaningful places and personal memories into beautiful, shareable map art.**
No account, no login, no ads, no analytics. Photos and projects stay on your phone.

* Android app in Kotlin + Jetpack Compose (min Android 8.0 / API 26)
* Maps from **OpenStreetMap** data, drawn as stylised vector art (9 map styles, custom colors)
* 18 templates, photo editor, text editor, undo/redo, autosaved drafts
* Export **PNG / JPEG / vector PDF**, 14 presets (Instagram, Story, Pinterest, wallpapers, 4K, A5/A4/A3) + custom size
* English and Bahasa Indonesia (in-app language switch), light/dark theme
* Builds an installable APK entirely on **GitHub Actions** - no Android Studio needed

> **Honest status:** all code, resources, docs and the workflow are written, but the project could not be compiled where it was
> authored (no access to Google/Maven repositories). Your first Actions run is its first real compile. If it fails, see
> [If the build fails](#if-the-build-fails): the fixes are normally one-line changes.

---

## 1. Put the project on GitHub (web interface only)

1. Create a GitHub account, then **New repository** (name: `memory-map`). A **private** repository is recommended while you set up signing.
2. Unzip `MemoryMap.zip` on your computer. In the new repository choose **Add file > Upload files** and drag in **everything
   inside the unzipped folder** (including the hidden `.github` folder, `gradle`, `app`, `docs`, `gradlew`...).
   Commit to the `main` branch. (Browsers on phones cannot upload folders; use a computer, or `github.dev` / Codespaces.)
3. **Important - edit one line:** open `app/src/main/java/com/memorymap/app/map/Net.kt`, click the pencil icon and replace
   `https://github.com/YOUR-NAME/memory-map` in `USER_AGENT` with your real repository URL. OpenStreetMap's servers require
   apps to identify themselves. Commit.

## 2. Build the APK

1. Open the **Actions** tab. If asked, enable workflows.
2. The workflow **Build Android APK** starts automatically after each commit. You can also open it and press **Run workflow**.
3. Wait ~5-10 minutes (first run is slower). A green check means success.
4. Open the finished run and scroll to **Artifacts**. Download **MemoryMap-debug-apk** (a ZIP containing `app-debug.apk`).
5. Install it: see [docs/INSTALL.md](docs/INSTALL.md).

The workflow checks out the code, sets up JDK 17 and the Android SDK, runs unit tests and lint, builds the debug APK and uploads it
(reports are uploaded too, even on failure).

## 3. Signed release APK and GitHub Release (optional)

A debug APK is fine for personal use. For a properly signed build (needed for seamless updates and Google Play):

1. Create a keystore once (never commit it). On any computer with Java, or in a free GitHub Codespace terminal:
   ```
   keytool -genkeypair -v -keystore release.jks -alias memorymap -keyalg RSA -keysize 2048 -validity 10000
   base64 -w0 release.jks      # macOS: base64 -i release.jks
   ```
   **Back up `release.jks` and its passwords somewhere safe. If you lose them you can never update the app under the same identity.**
2. In your repository: **Settings > Secrets and variables > Actions > New repository secret**. Add:
   `KEYSTORE_BASE64` (the base64 text), `KEYSTORE_PASSWORD`, `KEY_ALIAS` (`memorymap`), `KEY_PASSWORD`.
3. **Actions > Build Android APK > Run workflow**: the `release` job builds `MemoryMap-release-apk`.
   Without the secrets, that job simply skips the signing steps; nothing secret is ever in the code.
4. **GitHub Release:** create and push a tag such as `v1.0.0` (**Releases > Draft a new release > choose a new tag `v1.0.0` > Publish**).
   The workflow then builds the signed APK and attaches it to the release automatically.

## 4. Preparing for Google Play (future)

* Create a Google Play developer account and an app entry; Play requires an **Android App Bundle (.aab)**:
  add a step `./gradlew bundleRelease` and upload `app/build/outputs/bundle/release/*.aab`. Use Play App Signing.
* Keep `targetSdk` at the level Play currently requires (raise `compileSdk`/`targetSdk` in `app/build.gradle.kts` when needed).
* Change the application id (`com.memorymap.app`) to one you own **before** the first upload; it cannot change afterwards.
* Fill in the Data safety form truthfully using [docs/PRIVACY_POLICY.md](docs/PRIVACY_POLICY.md) (location: optional, used once;
  data sent: map area and place search to OpenStreetMap services; no data collected by you). Host the privacy policy at a public URL
  (e.g. GitHub Pages) and link it in the listing.
* Prepare store assets: 512x512 icon, feature graphic, screenshots (English + Indonesian).

## 5. Free resources, licensing and limits

| Need | Solution | Notes |
|---|---|---|
| Map data | OpenStreetMap via **Overpass API** (2 public endpoints) | ODbL; credit "(c) OpenStreetMap contributors" is drawn on artwork by default |
| Place search | **Nominatim** (OSM Foundation) | only on explicit search; <= 1 request/second; identifying User-Agent (edit it!) |
| Rendering | own Canvas renderer | no tile servers, no API keys, no billing |
| Fonts | Android system fonts | no redistribution issues; OFL fonts planned |
| Icons/art | Material icons (Apache 2.0), everything else drawn in code | |

Limits: the public Overpass/Nominatim servers are community resources. Heavy use by many users could be rate-limited; for a large
audience run your own Overpass instance or pay a provider and change `NetConfig` in `Net.kt`. See
[docs/TECHNICAL_NOTES.md](docs/TECHNICAL_NOTES.md) for the reasoning and other limitations.

## 6. Documentation

* [User guide (English)](docs/USER_GUIDE_EN.md) | [Panduan pengguna (Indonesia)](docs/USER_GUIDE_ID.md)
* [Privacy Policy](docs/PRIVACY_POLICY.md) | [Terms of Use](docs/TERMS_OF_USE.md) | [Permissions](docs/PERMISSIONS.md)
* [Open-source licenses and attributions](docs/THIRD_PARTY_LICENSES.md)
* [Testing](docs/TESTING.md) | [Install the APK](docs/INSTALL.md) | [Roadmap](docs/ROADMAP.md) | [Technical notes](docs/TECHNICAL_NOTES.md)

The same legal and help texts are shown inside the app (Settings) in both languages.

## 7. Project layout

```
app/src/main/java/com/memorymap/app/
  data/     Project model + JSON, repository (local files), preferences
  map/      Overpass + Nominatim clients, parser, map cache format, map styles
  render/   LayoutEngine, ArtworkRenderer (preview + export), templates, fonts, photo cache
  export/   Presets, PNG/JPEG/PDF writers, save/share/wallpaper
  ui/       Compose screens: Home, Onboarding, Location, Editor, Export, Settings, Docs
app/src/main/res/values(-in)/strings.xml   English / Indonesian (all UI text)
```

Add a language: copy `values/strings.xml` to `values-xx/strings.xml`, translate, and add `<locale android:name="xx"/>` to
`res/xml/locales_config.xml` and a row in `SettingsScreens.kt`.

## If the build fails

Open the failed run, expand the red step and read the first `e: file.kt: (line, col): ...` message (Kotlin) or the
`error:` line (resources). Typical causes and fixes:

* A Kotlin compile error: edit that line on GitHub (pencil icon) and commit; the workflow reruns. If you paste me the log
  excerpt, I can give the exact fix.
* "SDK location not found" / license errors: the workflow uses `android-actions/setup-android`, which accepts licenses; rerun once.
* Version mismatches after a long time: update the versions in `build.gradle.kts` / `app/build.gradle.kts` (AGP, Kotlin, Compose BOM).

## License

Choose a license for your own code before publishing (for example MIT or Apache-2.0) and add a `LICENSE` file.
Third-party components keep their own licenses (see docs/THIRD_PARTY_LICENSES.md).

---

## Panduan singkat (Bahasa Indonesia)

1. Buat repositori GitHub, unggah **seluruh isi** folder proyek ini (termasuk folder `.github`).
2. Ubah `USER_AGENT` di `map/Net.kt` dengan URL repositorimu.
3. Buka tab **Actions** > **Build Android APK**. Tunggu sampai hijau, lalu unduh **MemoryMap-debug-apk** di bagian *Artifacts*.
4. Ekstrak ZIP-nya, pasang `app-debug.apk` di ponsel (izinkan "pasang dari sumber ini").
5. Untuk APK bertanda tangan resmi dan GitHub Release, ikuti bagian 3 di atas.
6. Jika build gagal, salin pesan error pertama dari log Actions; biasanya perbaikannya hanya satu baris.
