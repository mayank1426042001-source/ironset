---
description: Automatically version and upload IronSet release APKs to Google Drive after every app change/build.
---

# IronSet Build & Google Drive Release Rule

After every app change or build in this workspace (`workout-app`):

1. **Bump version (when code/UI/feature changes were made since the last uploaded build):**
   - Increment `versionCode` by `+1` and bump `versionName` (e.g., `1.0.0` -> `1.0.1` for fixes/tweaks, `1.1.0` for new features) in `app/build.gradle.kts`.
2. **Build & verify release APK:**
   - Run `./gradlew testDebugUnitTest assembleRelease --no-daemon` and confirm tests and R8 release build pass.
3. **Upload `app-release.apk` to Google Drive under `ironset/<versionName>/`:**
   - Root Drive folder: `ironset` (Folder ID: `1udFwE4MY7Kgqe3s_F0NWHnwXOghFR2Z3`).
   - Check `gdrive readonly ls 1udFwE4MY7Kgqe3s_F0NWHnwXOghFR2Z3 --json` for an existing `v<versionName>` subfolder; if missing, create it with:
     `gdrive mutate mkdir "v<versionName>" --parent 1udFwE4MY7Kgqe3s_F0NWHnwXOghFR2Z3`
   - Copy `app/build/outputs/apk/release/app-release.apk` to a temporary path named `IronSet-v<versionName>-release.apk` (outside the workspace, e.g., in the conversation scratch directory).
   - Upload (or update in place if `IronSet-v<versionName>-release.apk` already exists in that version folder) using:
     `gdrive mutate upload <scratch>/IronSet-v<versionName>-release.apk --parent <VERSION_FOLDER_ID> --mime-type "application/vnd.android.package-archive"`
   - Include the Google Drive link and version in the final response.
