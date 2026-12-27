# Dual Home emulator test

**Both PINs worked. Decoy mode left other apps and notifications accessible.** Treat the launcher as a home screen, never as a secure boundary for someone using an unlocked phone.

## Test conditions

The installed base APK matched the original DualHome-debug.apk byte for byte by SHA-256 (see [APK checksum](evidence/installed-sha256.txt)). Android resolved the default HOME activity to dev.dualhome/.HomeActivity. I used the Android SDK's stock Android 9 x86 emulator (API 28, PSR1.180720.012/4923214), 480 × 854, software emulation, with no personal accounts or device credential. All test data was synthetic. I used Android input events and UI Automator to inspect the screens. Secure windows did not produce usable screenshot files. The XML evidence contains text and control labels from the UI hierarchy.

The initial launch timed out while the emulator was busy. I selected Wait for an Android System UI warning and retried UI reads when Android returned no root node. PIN checks took minutes without hardware acceleration. This does not predict performance on a phone. An Android 11 emulator was unstable and restarted system services during installation, so it yielded no usable app test. Samsung One UI was not tested.

## Steps and findings

| Action | Observation | Evidence |
|---|---|---|
| Enroll and confirm two different six-digit PINs | Both confirmations completed and the launcher showed “PINs saved” | [setup.xml](evidence/setup.xml), [first.xml](evidence/first.xml), [now.xml](evidence/now.xml), [second.xml](evidence/second.xml), [saved.xml](evidence/saved.xml) |
| Submit a third PIN | “Incorrect PIN” and no drawer | [wrong.xml](evidence/wrong.xml) |
| Enter primary PIN, open Settings and press Home | Real apps appeared, Settings opened, then the launcher asked for its PIN | [primary.xml](evidence/primary.xml), [settings.xml](evidence/settings.xml), [returned.xml](evidence/returned.xml) |
| Enter secondary PIN and open Messages | Four shortcuts appeared. Messages showed the fictional conversations. Back restored the decoy | [decoy.xml](evidence/decoy.xml), [messages.xml](evidence/messages.xml), [again.xml](evidence/again.xml) |
| Deliver an emulated incoming SMS to Android Messaging, then expand the system shade with Android's status bar test command | The system showed (202) 555-0145, TEST ONLY 483921 and a Reply action. Closing the shade returned to the decoy. No reply was sent | [notice.xml](evidence/notice.xml), [closed.xml](evidence/closed.xml) |
| From the decoy, press Overview and select the Settings card | The Settings preview was readable. Tapping it reopened system Settings without either launcher PIN | [beforeOverview.xml](evidence/beforeOverview.xml), [tasks.png](evidence/tasks.png), [reopened.xml](evidence/reopened.xml), [reopened.png](evidence/reopened.png) |
| Repeat from the decoy using a downward touch swipe from the status bar | The same sender, message text and Reply control appeared. A shorter swipe had failed to open the panel on this slow emulator | [realStart.xml](evidence/realStart.xml), [gesture1700.xml](evidence/gesture1700.xml) |
| Swipe down again, then tap the Quick Settings gear | Android showed the Wi-Fi network, tiles and notification sender. The gear opened system Settings without the primary PIN | [quickTwo.xml](evidence/quickTwo.xml), [viaGear.xml](evidence/viaGear.xml) |

These tests demonstrate exposure through Android system surfaces. They do not demonstrate access to personal records by any mock app. The emulator contained no personal records. The tests did not cover incoming calls, assistants, app links, Samsung Edge panels, the five-failure cooldown or a secure device unlock. No APK changes were made.

## Galaxy M56 5G

[Samsung India M56 manuals](https://www.samsung.com/in/support/model/SM-M566BZKAINS/) describe “Editing shortcuts” on page 19 of the Android 15 manual and page 31 of the Android 16 manual. Wake the locked display, touch and hold, authenticate if prompted, tap a bottom shortcut, select Dual Home if listed and tap Done. Use the shortcut by dragging it toward the middle of the screen. This is a launch shortcut. The phone's secure lock and the launcher PIN remain separate. This app cannot route Samsung unlock credentials or guarantee it will appear on each unlock.

The Android 16 manual describes Secure Folder on page 118 under Settings → Security and privacy → More security settings → Secure Folder. Use a separate credential, restrict notifications from private apps, and use Lock and exit before sharing. Check for originals outside Secure Folder and for existing task previews. Hiding lock-screen notifications alone cannot protect the shade after device unlock.
