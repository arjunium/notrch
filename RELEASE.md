# notrch releases

The release package is `com.notrch.app` (`versionCode` 1, `versionName` `0.1.0` at first publication).
Debug and release builds share the package name `com.notrch.app` but use different signing keys:
debug builds use `%USERPROFILE%\.android\debug.keystore`, while release builds use the key below.

Because signatures differ, `adb install -r` cannot install a release APK over a debug install
(it fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`). Uninstalling a debug build **deletes all
notes and images stored on the device** — never uninstall a debug build that holds user data.

## Protect the signing key

Future updates must be signed with the same private key, or Android will reject them as updates.

- Original PKCS#12 keystore: `%LOCALAPPDATA%\Notrch\AndroidSigning\notrch-release.p12` (alias `notrch`).
- Password file: `%LOCALAPPDATA%\Notrch\AndroidSigning\password.dpapi`, containing a random
  password encrypted with Windows DPAPI for the current Windows user account.

Copying those two files to another computer or another Windows user account is **not a portable
backup**: DPAPI will not decrypt `password.dpapi` there.

Before changing computers or reinstalling Windows, make a portable backup. In Windows PowerShell
at the repository root, replace `E:` with a secure offline drive:

```powershell
.\release.ps1 -BackupTo 'E:\notrch-release-backup.p12'
```

The script decrypts the local password in memory to open a copy of the keystore, then asks you to
choose a new password for the portable backup and enter it twice. It verifies the backup by
listing the `notrch` alias with the new password and removes the copy if any step fails. The
original keystore and `password.dpapi` are unchanged.

Store the backup password in a password manager, separate from the drive. Keep both the original
and portable keystores and their passwords out of Git, build artifacts, chat, and public downloads.
Publish only the signed APK and its checksum. (`.gitignore` ignores `/artifacts/`, `*.p12`, and
`*.dpapi`.)

## Build and verify

Requirements:

- Windows PowerShell with a JDK 17+ on `PATH` (`keytool` is located from `java.home`; tested on JDK 27).
- Android SDK with platform 37 (minor API 2) and Build Tools `37.0.0`. The script reads `sdk.dir`
  from `local.properties`, or uses `-Sdk <path>` / `ANDROID_HOME` if set.

For every update, increase `versionCode` and set `versionName` in `app/build.gradle.kts`, then run:

```powershell
.\release.ps1
```

The script:

1. Decrypts `password.dpapi` into `NOTRCH_STORE_PASSWORD` in the child process environment only and
   clears it afterwards (never writing it to `gradle.properties` or the repository).
2. Passes `NOTRCH_KEYSTORE_FILE`, `NOTRCH_KEY_ALIAS`, and `NOTRCH_KEY_PASSWORD` to
   `gradlew.bat assembleRelease lintRelease`. `app/build.gradle.kts` creates `signingConfigs.release`
   only when all four variables are present. Running plain `gradlew assembleRelease` without them
   produces an unsigned APK.
3. Verifies the APK with `apksigner.bat verify --print-certs` and checks that the signer certificate
   SHA-256 matches the expected release fingerprint below (so a misconfigured key fails loudly).
4. Copies the APK to `artifacts\notrch-<version>.apk` and writes `artifacts\notrch-<version>.apk.sha256`
   containing `<lowercase sha256>  notrch-<version>.apk`.

The release signing certificate (self-signed RSA 4096) has SHA-256 fingerprint:

```
0fc4c91ee59f85b897555467c3aacc08c557058d5e7163569026769fe508d484
```

This certificate fingerprint is different from the APK file's SHA-256 checksum.

To build using a portable backup on a different Windows account or computer (note the script still
expects Windows PowerShell and prompts for the keystore password without echoing it):

```powershell
.\release.ps1 -KeyStore 'E:\notrch-release-backup.p12'
```

For a portable `.p12` backup whose store password and key password differ, the script uses the
entered password for both (Java PKCS12 keystores use one password for the store and private keys).

## Real-phone check (release builds)

Install the release APK only on a device that does not have a debug-signed `com.notrch.app`
installed, or use a device/emulator dedicated to release testing. Do **not** uninstall a
debug build that contains real notes.

With USB debugging authorized on a clean test device:

```powershell
adb install -r .\artifacts\notrch-0.1.0.apk
adb shell am start -W -n com.notrch.app/.MainActivity
```

Check creating and editing notes, checklists, pinning, labels, Trash restore/undo, adding photos,
creating a whiteboard, drawing on a photo, rotating the screen, and reopening saved strokes.

## Publish a GitHub release

After committing and pushing the source changes to `https://github.com/arjunium/notrch`:

1. Update the `Download APK` link in `README.md` so `releases/latest/download/notrch-<version>.apk`
   points at the new filename, and commit that change before tagging.
2. Tag and push `v<version>` (for example `v0.1.0`).
3. Create the GitHub release with the signed APK and its `.apk.sha256` file, including the APK
   SHA-256 checksum in the release notes:

```powershell
$version = '0.1.0'
$sha = (Get-FileHash ".\artifacts\notrch-$version.apk" -Algorithm SHA256).Hash.ToLowerInvariant()
$notes = @"
## notrch $version

Signed, installable APK for Android 8.0+ (API 26).

- ``notrch-$version.apk`` — release build signed with the notrch release key
- SHA-256: ``$sha``
"@

gh release create "v$version" `
  ".\artifacts\notrch-$version.apk" `
  ".\artifacts\notrch-$version.apk.sha256" `
  --repo arjunium/notrch `
  --title "notrch $version" `
  --notes $notes
```

Verify afterwards with `gh release view v0.1.0 --repo arjunium/notrch` and confirm the repository
is public with `gh repo view arjunium/notrch --json visibility`.
