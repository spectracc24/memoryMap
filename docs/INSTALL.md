# Installing the APK

1. Download the APK (see README: GitHub Actions artifact or GitHub Release) on your phone, or transfer it from a computer.
   Artifacts are downloaded as a ZIP: unzip it first (most file managers can do this).
2. Open the `.apk` file. Android will ask to allow installs from that source (your browser or file manager).
   Turn on "Allow from this source" for that app only.
3. Tap Install. If Play Protect warns about an unknown developer, choose "Install anyway" - this is normal for APKs you built yourself.
4. To update later, install the newer APK over the old one. This works only if both are signed with the same key:
   debug APKs from GitHub Actions use a per-run debug key, so uninstall the old debug build first (this deletes its drafts),
   or use the signed release build (see README) for seamless updates.
5. After installing, you may switch "install unknown apps" off again.
