# Dual Home

[Download 3.2 APK](https://raw.githubusercontent.com/sreeganesh08/Dual-Home/main/downloads/v3.2/DualHome-3.2.apk) · [Android Studio source ZIP](https://raw.githubusercontent.com/sreeganesh08/Dual-Home/main/downloads/v3.2/DualHome-3.2-source.zip) · [Checksums](downloads/v3.2/SHA256SUMS.txt)

Version 3.2 is a debug build. Android installation prompts, Samsung One UI and camera hardware still need device testing.

Dual Home is a Kotlin and Jetpack Compose HOME activity for Android 9 and newer. Android unlocks the phone first. Dual Home then checks a separate launcher PIN when its activity is displayed.

> **Privacy limitation** — On an Android 9 emulator, both PINs worked, but the notification shade exposed an incoming test SMS in decoy mode. Recents and Quick Settings both reopened Android Settings without the primary PIN. Keep sensitive data in a separately secured profile. Samsung One UI has not been tested.

## Shizuku compatibility in 3.2

1. Start [Shizuku](https://shizuku.rikka.app/guide/setup/) with wireless debugging. Dual Home also works without Shizuku.
2. Select **Dual Home controls** before entering your primary PIN. Open **Shizuku compatibility**.
3. **Request Shizuku access** is optional. It grants broad shell access to this debug APK. Only authorize a build you trust. If Android pauses Dual Home for the permission dialog, unlock the controls again.
4. Tap **Refresh checks**. The screen reports the service identity, shell permissions, current user restrictions and Android multi-user support. Revoke Dual Home in Shizuku’s authorized apps after the check.
5. Tap **Copy diagnostic results** to put the displayed checks and Android API level on the clipboard. The report excludes PINs, account names, device identifiers and raw service output. Only copy when ready to share. Keyboards can retain clipboard history.

With authorization, a temporary Shizuku service queries Android's maximum user count, multi-user UI configuration, full secondary user type, type quota and remaining slots. The type quota can allow more users even when the device-wide limit is exhausted. A missing Settings shortcut alone does not establish a firmware block. Some Android releases omit these APIs or restrict access. Unknown results are inconclusive.

The diagnostic reads these values locally. It never executes shell commands, lists accounts, creates users or switches users. An unavailable service or a failed permission read leaves the result inconclusive. A grant cannot establish that One UI allows a second user. The secondary PIN still requests screen pinning for the existing lending session.

The app uses [Shizuku API and provider 13.1.5](https://github.com/RikkaApps/Shizuku-API) under the [MIT license](app/src/main/assets/Shizuku-API-LICENSE.txt).

## Samsung One UI Home in 2.11

Enter the primary launcher PIN normally to request Samsung’s original home screen. Dual Home resolves an enabled, exported HOME activity from the system package `com.sec.android.app.launcher`. If it is missing or Android rejects the launch, the primary drawer remains available. A silent refusal by Samsung may return you to the PIN screen.

**For Updates, Layout, camera setup or guided lending, tap Dual Home controls on the keypad before entering your primary PIN.** This selection lasts one unlock. The secondary PIN always goes to the pinned lending flow. Pending layout imports return to their review screen after primary unlock.

Keep Dual Home as the default launcher. After a successful handoff, Home intents can return to Samsung without another launcher PIN while the screen stays on. Opening Dual Home from its icon, turning the screen off, or losing the process clears the temporary routing. Quick redirects back to Dual Home stop forwarding to avoid a loop. This cannot lock One UI itself or force Android to show Dual Home when waking into the last app. To lend, open Dual Home explicitly and use your secondary PIN.

On session close, the lending screen reports the current Do Not Disturb status. Dual Home releases only the rule it activated. A manual setting or a separate schedule can keep DND on.

## Lending camera

Grant camera permission before lending. Open **Dual Home controls → Primary PIN → Unpinned decoy → Camera → Allow camera** and select **While using the app**. If already granted, skip this step. Lock Dual Home and start lending with your secondary PIN.

Camera uses CameraX inside the pinned task. The borrower can view only bundled pictures and shots from this session. Lending photos are temporary. Dual Home removes the private session cache folder on normal exit and cleans up interrupted sessions the next time a lending home opens. After a crash, temporary files may remain in private cache until cleanup. Android may also reclaim cache space early. No pictures are added to Samsung Gallery.

## Screen pinning setup

The **Request screen pinning** button now works before the first unpin test. The page explains missing prerequisites beside the button. If you see **Waiting for Android**, the app has sent the request. If no system prompt appears, cancel and keep the phone. The [Galaxy M56 manuals](https://www.samsung.com/in/support/model/SM-M566BZKAINS/) describe More security settings but do not establish that every One UI build exposes a Pin app toggle.

## Automatic Do Not Disturb

On Android 10 or later, open **Dual Home controls → Primary PIN → Allow automatic DND for second PIN**, select Dual Home in Android settings and grant Do Not Disturb access. The settings screen locks the launcher. This optional access lets the app manage a DND rule. It does not grant notification-reading access. Revoking the permission restores manual setup. Android 9 uses manual DND.

When the secondary PIN starts lending with a secure device lock, Dual Home requests priority DND if DND was off. It only signals its own **Dual Home lending** rule. Existing DND modes remain under their original control. Other schedules and exceptions can still affect alerts. The primary drawer’s guided lending button keeps manual DND.

Cancel inside Dual Home, end the session, interrupt it or let it expire to release the lending rule. If you dismiss Android’s prompt, tap Cancel in Dual Home or wait up to 60 seconds. Initial setup with automatic DND times out after three minutes. If Android kills the process, an inexact cleanup alarm and the next launcher resume provide best-effort recovery. Check DND manually after a force stop, permission change or crash. Automatic cleanup can be delayed or blocked. Confirm that calls and notifications behave as expected on your phone.

Android requires confirmation for normal screen pinning. [Managed lock task mode](https://developer.android.com/work/dpc/dedicated-devices/lock-task-mode) requires a device policy controller to allowlist the app. Dual Home does not provision device management.

## Lending a phone in 3.2

**Enter the secondary launcher PIN to start lending.** It locks the launcher and opens the separate lending task directly. The first successful guided session in 2.9 or later enables automatic requests. Later, when the device lock and Do Not Disturb are ready, accept Android’s screen pinning prompt to start the 15-minute session. Wait for the lending home before handing over the phone.

Use **Dual Home controls → Primary PIN → Lend phone** to repeat the guided checks, especially after changing device settings. **Dual Home controls → Primary PIN → Unpinned decoy** opens the original camera, saved Gallery, wallpaper and installed icons. This unpinned option is unsuitable for lending.

A declined or missing system prompt leaves lending inactive. Tap Cancel to return to the locked launcher or wait for the 60-second timeout and close the session. The secondary PIN never falls back to the unpinned decoy.

Only use lending with someone who does not know your device credential.

1. Set a device PIN, password or pattern. On Samsung, look under **Settings → Security and privacy → More security settings** for screen pinning and require a device lock when unpinning if offered. Menu labels vary. You can request a test from Dual Home even if you cannot find a switch.
2. Enable automatic or manual **Do Not Disturb**, hide visual notifications and check exceptions for people, calls, apps and alarms. Hide lock-screen notification content separately. Lock Secure Folder if you use it.
3. On first use, enter the secondary PIN, check the prerequisites and request screen pinning. Accept Android’s prompt. A cancelled or missing prompt never starts lending.
4. Once Android confirms pinning, keep the phone and test unpinning using the system gesture below. Verify that Android requires your device credential. If it does, return to the guided flow, request pinning again and check the confirmation box after reviewing notification exceptions. If it does not, do not lend the phone. Try Home, Recents and both notification shade gestures. Check that Settings is unreachable and test an incoming message and call using harmless data. Start the 15-minute session only if these checks pass. Keep the device if anything leaks.
5. Back on the lending home or the lock button closes the session. Use the system unpin gesture (swipe up and hold, or hold Back and Recents) and follow Android’s authentication prompt. Close the session screen and check that Do Not Disturb returned to the expected state.

The lending activity runs in a separate, non-exported task. It keeps the saved layout with built-in icons, a neutral background and a session-only camera roll. Camera permission must be granted before lending. There are no outgoing app launches in the lending UI. Interruption, expiry or detected loss of pinning, device security or Do Not Disturb closes the lending content. The app never unpins itself. The timer closes the session inside Dual Home and does not lock Android.

Android controls pinning and unpinning. Dual Home checks the reported pinning and interruption filter states. It cannot enforce the credential requirement, inspect individual notification exceptions, suppress every system alert, or guarantee the behavior of One UI. This version does not provision a work profile or isolate the rest of the phone. Keep sensitive accounts and files in separately locked storage. See [Android pinning instructions](https://support.google.com/android/answer/9455138) and [Samsung Secure Folder](https://www.samsung.com/uk/support/mobile-devices/what-is-the-secure-folder-and-how-do-i-use-it/).

## Installed icons in the regular decoy

The decoy home, dock, folders and Android desktop layout preview use matching launcher icons from the phone by default. Dual Home checks supported packages locally after unlock. It prefers supported default Phone and Messages apps and looks for Samsung Camera, Gallery and Weather. Chrome, Instagram and WhatsApp use their own installed icons. Missing icons fall back to built-in artwork.

Only the icon changes. Taps stay inside Dual Home. The app does not read messages, call history or notifications to display icons. Icons stay in memory and are never added to exported JSON. One UI icon packs, themed colors, dynamic effects and notification badges may differ. Matching artwork can give clues about installed apps. The laptop editor continues to use sample artwork.

To disable matching, select **Dual Home controls**, enter the primary PIN, open **Layout** and turn off **Use installed app icons**. The switch applies immediately. Use Back to leave without saving a new grid.

## Desktop layouts

1. Open [Layout Studio](https://sreeganesh08.github.io/Dual-Home/) on your laptop or extract the [offline editor ZIP](https://raw.githubusercontent.com/sreeganesh08/Dual-Home/main/downloads/v3.2/DualHome-3.2-editor.zip) and open index.html.
2. Choose a portrait screenshot. Drag icons over it and use the arrow keys for small adjustments. Group up to four apps with **Group with**. Dock icons have no labels. **Preview** hides the reference and shows sample wallpaper.
3. Select **Export layout**. Keep the JSON to reopen in the editor. Send a copy to your phone. The screenshot stays in the tab. The export contains shortcut IDs, coordinates, icon size and grouping.
4. Install 3.2. Select **Dual Home controls** → primary PIN → **Layout → Import desktop layout**. Select the JSON and enter your primary PIN again. Review the layout and tap **Save**. Cancel leaves the previous layout intact.
5. Use **Dual Home controls → Primary PIN → Unpinned decoy** to preview the layout or enter the secondary PIN for lending. Press Back on the home screen to lock. To return to grid mode, save a grid through the primary Layout screen.

This editor places the eight built-in shortcuts on one portrait screen. Coordinates refer to the whole display, including system bars. Screen ratios, font scaling and landscape orientation can affect the result. Use a screenshot from the same phone. The launcher uses Android wallpaper and never displays the reference screenshot. The editor does not recreate widgets or add real apps.

## Screenshot import on Android

Select **Dual Home controls**, enter the primary PIN and choose **Layout → Import screenshot**. Select an uncropped portrait home screen with several visible icons. The picker locks Dual Home and discards unsaved edits. Enter the primary PIN again to review the suggested layout. Tap two cells to move or swap shortcuts. **Save** applies the layout and **Cancel** leaves your saved grid unchanged.

Dual Home estimates the spacing of repeated icon outlines and guesses shortcut identities from colors. It fills unmatched positions with the remaining supported shortcuts. Sparse pages, themed icons, badges, busy wallpapers and widgets can cause mistakes. Check the preview before saving. The grid matches logical cells, so spacing may differ from One UI.

Analysis runs locally. Dual Home saves only grid settings and shortcut positions. It never uploads or saves the screenshot, copies notification badges or recreates real apps, folders or widgets.

## Manual layout

Android displays the current home wallpaper automatically. One UI Home keeps its grid, folders, widgets and icon locations private. Dual Home can reproduce a single page manually without new permissions.

1. On Samsung, open **Settings → Home screen → Home screen grid** and note the columns and rows.
2. In Dual Home select **Dual Home controls**, enter the primary PIN and open **Layout**. Choose 4–6 columns, 5–7 rows and 3–6 dock slots.
3. Tap one of the eight shortcuts and then an empty space to move it. Tap an occupied space to swap. The clock appears when the top two rows are empty.
4. Tap **Save**, then **Unpinned decoy** to preview. Changes stay on this device. Cancel or Back discards unsaved changes.

Resizing keeps rows aligned to the bottom. Shortcuts that no longer fit move to free spaces on the page. Reset layout restores the original arrangement after you save.

## Updating from the primary drawer

On version 2.3 or newer, open Updates in the primary drawer. On earlier versions install 3.2 over the existing app using the APK above. Keep the existing installation to preserve PINs and Gallery photos. Then select **Dual Home controls**, enter the primary PIN and tap **Updates** next to **Lock** in All apps. Opening Updates checks this repository for the latest published test build and shows the changelog. Tap **Download & install** when a newer build is available.

Android may require permission to install apps from Dual Home. Opening Settings or the installer locks the launcher. Return via **Dual Home controls** and your primary PIN and reopen Updates after changing permissions. Samsung Auto Blocker or device policies can still block installation. Android handles the final confirmation. No silent or background installs occur.

Only this screen connects to GitHub. GitHub receives normal HTTPS request data such as your IP address. Dual Home sends no PINs or photos. It downloads only from the fixed project path, compares the file size and SHA-256, checks the package, version and signing certificates against the installed app, and shares the APK with Android through a temporary read grant. The checksum comes from the same repository and is an integrity check. Android performs final signature verification.

### Publishing a new update

Keep the original signing key private and increment both the numeric version name and version code. Place the signed APK at `downloads/vVERSION/DualHome-VERSION.apk`. With Android build tools on PATH, run `python3 tools/update-feed.py VERSION "Short release notes"` from the repository checkout. Commit the APK, source archive, checksums and `downloads/latest.properties` together to main. The feed includes prereleases. Creating a GitHub release by itself does not change the feed.

## Regular home wallpaper

The decoy home automatically shows the current Android home wallpaper. Change it in the phone’s wallpaper settings. No import, photo access or setup is needed. A personal photo used as wallpaper will also be visible to anyone who enters the decoy PIN.

Android renders the wallpaper behind the shortcuts. Dual Home never reads or copies the image. The clock and dock have a dark gradient for contrast. One UI cropping, scrolling and live wallpaper effects can differ. The PIN screen, primary drawer and individual apps keep their own backgrounds.

## Apps in the regular decoy

The decoy has eight shortcuts. Instagram, WhatsApp and Chrome are offline simulations with fictional content. They never connect to those services or ask for a login.

- **Instagram** shows a photo feed with story previews and likes.
- **WhatsApp** has four conversations with preset replies. Nothing is sent.
- **Camera** uses CameraX for real photos. Open Camera, tap Allow camera, grant access while using the app, and press the shutter. Wait for “Saved to Gallery”. Flip and zoom controls depend on the device.
- **Chrome** opens three offline articles with tabs and bookmarks.
- **Weather** shows a fictional forecast with a temperature unit switch.
- **Phone and Messages** use local sample data. **Gallery** also shows bundled pictures and wallpapers. [Photo sources](docs/photos.md)

**Photos from the unpinned decoy persist after locking.** Only the primary drawer’s unpinned decoy displays these saved photos. Open Gallery, select a camera photo and tap Delete to remove it permanently. Dual Home saves JPEGs in its internal no-backup directory. It does not import the phone’s photos or publish captures to Samsung Gallery. Clearing app data or uninstalling removes these photos. Keep the installed app when upgrading if you want to preserve its data.

You can deny camera access and continue using the other shortcuts. If Android stops showing the prompt, open Settings → Apps → Dual Home → Permissions → Camera.

Likes, replies, tabs and bookmarks live only in the decoy session. The Android 9 emulator report below covers alpha 1.

## Previous test build (alpha 1)

[Download the debug APK](https://raw.githubusercontent.com/sreeganesh08/Dual-Home/main/downloads/v1.0.0-alpha.1/DualHome-debug.apk) · [Downloads and checksums](downloads/v1.0.0-alpha.1) · [Emulator results and evidence](docs/emulator/Results.md) · [Galaxy M56 setup](docs/emulator/Results.md#galaxy-m56-5g)

Use a test device or emulator running Android 9 or newer. This prerelease is debuggable. Keep real credentials and personal data off the test device.

## Developer whiteboard

[Open the whiteboard](WHITEBOARD.txt) to suggest ideas, pick up a task, or record a decision. Edit the file directly or propose a change through a pull request.

## Try it

1. Open this folder in Android Studio with JDK 17, SDK Platform 35 and Android Build Tools 34.0.0. Build with `./gradlew testDebugUnitTest assembleDebug` or use Run. The debug APK is under `app/build/outputs/apk/debug/`.
2. Install on a test phone or emulator. Open Dual Home from the existing launcher. Create and confirm two different six-digit PINs. Keep both distinct from the device credential. Enrollment runs on first use, so set it up yourself before handing over a device.
3. Try both PINs before choosing **Settings → Apps → Default apps → Home app → Dual Home**. Device menus vary. To revert, select the original launcher in that menu.
4. Select **Dual Home controls** and enter the primary PIN for the current user's launchable apps. This is a new app drawer and does not import the previous launcher's widgets, folders or layout. Enter the secondary PIN for lending. Use Back within a mock app to return, or the lock button to end a session.

## Data boundaries

- `HomeActivity.kt` registers the keypad and chooses one UI branch. Primary unlock can launch Samsung One UI Home. The primary drawer also launches real apps. The regular decoy can query supported launcher icons. The lending activity uses built-in icons.
- `Decoy.kt` reads fictional contacts and conversations from `app/src/main/assets/everyday.txt`. Each line contains a name, two messages and a fictional phone number separated by pipes. Articles and sample photos are bundled with the app. Gallery wallpaper samples are drawn locally. The dial pad keeps digits in memory. Calls always display an unavailable message. Messages and articles are read-only. There is no WebView, network request, SMS operation, media picker or outgoing intent in this branch. Never add private data to assets, which anyone can extract from the APK.
- `Pins.kt` derives a verifier per PIN using PBKDF2-HMAC-SHA256 with 600,000 iterations and a shared random 16-byte enrollment salt so one derivation can be checked against both records. A non-exportable Android Keystore HMAC key signs the result. Both fixed-size comparisons run before choosing a mode. No PIN is intentionally persisted. Managed strings can remain in memory until garbage collection.
- `Gate.kt` stores only the salt and two verifiers in internal no-backup storage. A separate preferences file counts failures. Five failures trigger a 30-second delay, repeated on each further failure until success. This local wall-clock limit is best effort. Clearing app data resets enrollment. Lost keys require resetting app data and enrolling again.
- The two screens share one Android UID. Both modes share app storage. The two Gallery views use separate directories. For real separation, use a secondary Android user or guest where supported. Switch users through Android's own controls. A normal launcher cannot silently switch users by PIN.

## Lock screen and escape routes

An ordinary HOME app cannot intercept the system PIN, choose a profile based on it, or replace secure Keyguard. Android can resume the last foreground app on device unlock without ever displaying Home. The launcher discards its session on pause, recreation, or a new activity intent. The camera permission prompt can briefly pause the launcher without ending the session. Leaving the app during the prompt still locks it when the activity stops. FLAG_SECURE requests capture protection for the launcher window only.

Notifications, Quick Settings, Recents, Settings, assistants, external links, other tasks and changing the default launcher can still expose real information or open apps. Configure notification privacy separately. Do not rely on this prototype for coercion resistance, concealing private data, or emergency calling. Use Android's emergency dialer. For dedicated managed devices, evaluate device-owner lock task mode with an explicit allowlist and recovery procedure.

## Device checks

- Confirm Updates is absent on the PIN screen and in the decoy. Check for updates from the primary drawer with and without connectivity. Leave during download and verify no installer starts. Test approval, cancellation and an upgrade with a newer signed build.

- Use different images for the home and lock screens. Check that only the home image appears behind the decoy shortcuts. Change it in Android settings and reopen the decoy. Try a live wallpaper and verify the PIN screen and app backgrounds remain opaque.

- Test the camera permission prompt with denial and approval. Confirm that leaving the activity during the prompt locks the launcher.
- Try both lenses, zoom and portrait and landscape shots. Check the photos in Dual Home after locking and reopening. Verify they do not appear in the system gallery. Test cancelling and confirming deletion.

- Confirm duplicate PINs and mismatched confirmations are rejected. Verify wrong PINs and cooldown across restarts.
- Launch a real app from the primary drawer. Return Home and check the PIN prompt.
- Open all eight apps, navigate details and press Back. Confirm dialing does not start a call. Re-enter after locking and check that digits are cleared.
- Rotate, background, lock and resume the phone in both modes. Check Recents and notifications for what the system still exposes. Verify the original launcher can be restored.
