# Relay TV

Control Android TV from a phone, tablet or PC on the same local network. The TV hosts the remote in a browser. No companion app is required on the controller.

[**Download Relay TV 2.4**](https://github.com/ilyesbrh/relay-tv/releases/latest/download/RelayTV.apk) · Android 7.0 or newer · Package `tv.lan.relay`

[Connect](#connect-to-the-tv) · [Controls](#controls) · [Windows setup](#windows-setup) · [Troubleshooting](#troubleshooting) · [Build](#build-from-source)

## Connect to the TV

1. Install a trusted, signed `RelayTV.apk` on your Android TV. Use a USB drive, a local file manager or Downloader with the publisher's direct APK URL. For a Downloader numeric code, submit the public APK URL to [AFTVnews](https://go.aftvnews.com/). Anyone can see submitted URLs. Never submit the private remote link from your TV.
2. Allow installation from your chosen source only if you trust it. Keep Play Protect enabled. If installation is blocked, verify the publisher and signature before continuing.
3. Open **Relay TV** in Apps. If using a shortcut launcher, select `tv.lan.relay/.Main`.
4. Select **Open Accessibility → Relay TV → Enable**. Review the system prompt. Relay TV uses this access to inspect controls, interact with apps, type in supported fields and display the dimmer. If the switch turns itself off, see [Windows setup](#windows-setup).
5. Return to Relay TV. The local server starts automatically by default. Choose **Start** if it is stopped. Wait for the TV to show a QR code and address.
6. Connect the phone or PC to the same trusted network. Scan the QR code or type the complete address including `http://`, port and the digits after `#`. If you open just the address, enter the eight-digit code when prompted.
7. Press **Home** to use other apps. Open Relay TV and press **Stop** to disconnect every browser. Stop revokes saved sessions. The browser remembers its access token across restarts at the same address and port. Use **Forget this browser** in Tools on shared devices. A fresh code is needed after clearing storage or changing the address.

### Privacy and network access

- Use private Wi-Fi or Ethernet with IPv4. Port 8080 is preferred. Use the actual port on screen if it changes. Guest networks with client isolation can block access.
- The LAN remote uses unencrypted HTTP. Anyone with the current link on the network can control the TV. Never forward the port to the internet or enter sensitive information through the remote.
- Paired browsers can see launcher apps, recent app names and paired Bluetooth device labels. Relay TV does not stream the display. Pinned shortcuts are stored on the TV. The recent list lasts for the server session.
- The setup script is a static download available without pairing. It contains no TV-specific code or credentials. Prefer a trusted HTTPS copy when possible.
- **TV tools → Start with TV** controls startup when Android reconnects the Accessibility service. Stop pauses automatic startup for the current boot. Switch startup off and press Stop to stay offline after a reboot.

## Controls

| Task | Phone or desktop |
| --- | --- |
| Navigate | Use the directional wheel and OK. Hold an arrow to repeat. On a PC use the arrow keys, Enter, Esc for Back and Home for the launcher. |
| Point and click | Open **Touchpad**. Drag one finger or move the mouse to position the pointer. Tap or use **Click**. Hold for a long press. Use the wheel or the scroll buttons. Right-click goes back. |
| Type | Focus a text field on the TV, open **Keyboard**, enter a phrase and select **Send**. **Enter** submits supported fields. **Clear TV** erases the entire focused field. Password fields are excluded. |
| Change apps | Open **Apps**, search and select a launcher entry. **Refresh** rescans installed apps. The two-arrow button returns to the previous detected app after two apps have been used. |
| Save shortcuts | Star up to 12 apps. Tap a star again to unpin. Use **To front** to reorder. Scroll the shortcut strip horizontally. Other browsers can reopen Apps to refresh their list. |
| PC shortcuts | Alt+A opens Apps. Alt+1 through Alt+9 launch the first nine pins. Alt+backtick switches back. Some browser or OS shortcuts take priority. |
| Playback | Drag Volume to adjust media audio. Tap the speaker to mute. Fixed outputs require the external audio controls. |
| One-handed remote | Tap the compact D-pad near the bottom of the screen. Buttons flash and request a short vibration on supported browsers. |
| Quick dimming | Drag Dimmer on the phone remote or tap the moon to restore the previous level. Desktop shows Night dimmer beside the remote. |

### Night dimmer

Open **TV tools** on the TV or phone, or use the desktop side panel. Adjust the overlay from 0 to 85%, choose **50%**, toggle **Warm**, or use **Off**. The overlay darkens the picture without changing the panel backlight. Some protected content or external inputs may ignore it. If you lose the browser connection, use **TV tools → Dimmer off** on the TV.

### Bluetooth

1. Open **TV tools → Allow Nearby devices** on Android 12 or later and approve on the TV.
2. Pair new devices through **TV Bluetooth settings**, then refresh the device list.
3. Use **Reconnect** or **Disconnect** for supported paired Bluetooth audio devices. These actions keep the pairing. Wait for the status to change.

The optional A2DP controls depend on the TV firmware and may be rejected. Check that the headphones or speaker are powered on and free from other connections. Use system settings for keyboards, mice, remotes, gamepads and other unsupported accessories. The standard Android 14 Bluetooth shell commands only toggle the entire adapter. Turning it off can disconnect your TV remote.

## Windows setup

Use this section only on a TV you own or administer. The local web server requires Accessibility, so save a copy of the script before troubleshooting.

### If the Accessibility switch turns itself off

Check **Settings → Apps → See all apps → Relay TV → More → Allow restricted settings**, then try enabling Accessibility again. Some Android TV 14 builds, including some Toshiba configurations, omit this menu. An installation block, a restricted setting and the Accessibility switch are three different checks. The steps below apply to an already installed app.

### Pair the PC

1. Get [Android SDK Platform Tools for Windows](https://developer.android.com/tools/releases/platform-tools) and extract them.
2. Download [RelayTV-Setup.ps1](app/src/main/assets/RelayTV-Setup.ps1) from this repository using **Download raw file**, or select **Windows setup** below Bluetooth in the paired browser. Review the script and place it beside `adb.exe`.
3. On the TV, go to **Settings → System → About**. Select **Android TV OS build** seven times to enable Developer options, then enable **Wireless debugging**. Use a trusted network.
4. Open PowerShell in the extracted folder. Run the first command for a read-only permission check or the second for interactive setup.

```powershell
.\RelayTV-Setup.ps1 -CheckOnly
.\RelayTV-Setup.ps1
```

5. Choose the active TV by number. If it is missing, choose **P**, open **Pair device with pairing code** on the TV and enter its IP and pairing port. Enter the pairing code when ADB prompts. Return to the main Wireless debugging screen. Choose **C** with its connection address if needed, then **R** to refresh. The two ports usually differ.
6. Verify the selected model and address. The script skips offline entries and targets only the selected device. If Android reports a restriction, type `ALLOW` only if you trust this installation. The script changes the restricted-settings permission for Relay TV only and rechecks the result.
7. On the TV, confirm **Accessibility → Relay TV → Enable** yourself. Return to Relay TV. Turn off Wireless debugging when finished. You can also forget the PC in the TV's paired debugging devices.

If PowerShell policy blocks the script, use the manual commands below. If platform-tools is elsewhere, provide the full path with `-AdbPath 'C:\platform-tools\adb.exe'`.

### Manual ADB commands

Replace both example addresses with the current values on your TV. Skip pairing if already paired. For multiple devices, use the first column of an active `device` row, never an `offline` row.

```powershell
.\adb.exe pair 192.168.1.25:41005
.\adb.exe connect 192.168.1.25:41235
.\adb.exe devices -l
$tv = '192.168.1.25:41235'
.\adb.exe -s $tv shell appops get tv.lan.relay ACCESS_RESTRICTED_SETTINGS
```

If the result is `deny` and you have verified the app, allow the per-app setting, verify it, and open the TV's Accessibility screen.

```powershell
.\adb.exe -s $tv shell appops set tv.lan.relay ACCESS_RESTRICTED_SETTINGS allow
.\adb.exe -s $tv shell appops get tv.lan.relay ACCESS_RESTRICTED_SETTINGS
.\adb.exe -s $tv shell am start -a android.settings.ACCESSIBILITY_SETTINGS
```

Confirm Enable on the TV. To withdraw access, first disable the service in Accessibility. If the initial setting was `deny`, you can restore it with `.\adb.exe -s $tv shell appops set tv.lan.relay ACCESS_RESTRICTED_SETTINGS deny`.

## Updates

Open **Relay TV → Updates → Check & update** on a build configured with an update server. Grant **Install permission** to Relay TV only if you trust the publisher. On Android 12 and later, **Auto updates** opts into periodic checks while the service runs. Successful checks normally occur once a day. An update may interrupt your session and Android may require confirmation.

The updater checks the HTTPS download, SHA-256, package name, higher version code and matching signing certificate. Install over the existing app to preserve data. After an update, verify Accessibility, recheck Nearby devices and reconnect using the current QR code. If permissions changed, use **Updates → App info** and **Accessibility**, or run the Windows check again.

Version 2.1 can install 2.3 through its original feed. From 2.3 onward, update checks use [GitHub Releases](https://github.com/ilyesbrh/relay-tv/releases/latest). Hold an arrow to accelerate scrolling. Long presses select text only in editable fields.

## Troubleshooting

| Symptom | Next step |
| --- | --- |
| Package parsing error | Verify Android 7.0+, remove the partial download and download the actual APK again. Compare its SHA-256 using `Get-FileHash .\RelayTV.apk` with the publisher's checksum. |
| App not installed | Check for a Play Protect warning, a different signing key, a downgrade or insufficient space. Keep the existing installation until you understand the cause. |
| Setting off / No connection yet | Close the settings panel before reading the status. Check restricted settings and confirm the service is enabled. |
| Setting on but disconnected | Reopen Relay TV, wait for Android to bind the service and restart the TV if necessary. |
| More than one device/emulator | Select one active serial using `-s`. A wireless TV may appear under both an IP address and a service name. |
| Browser cannot connect | Check both devices are on the same LAN and enter the current HTTP address. Stop and start Relay TV to issue a fresh code. Six failed attempts trigger a 30-second delay. |
| Pointer moves but clicks fail | Try the dedicated Click button or directional controls. Some TV apps ignore touch and custom fields can reject text. Android 7–12 uses focus navigation where global D-pad actions are unavailable. |

## Build from source

Use JDK 17, Android SDK Platform 35, Android SDK Build Tools 34.0.0 and the included Gradle 8.9 wrapper. Open the root folder in Android Studio or configure `ANDROID_HOME` and run the appropriate command.

```powershell
.\gradlew.bat :app:assembleDebug
```

```sh
./gradlew :app:assembleDebug
```

Find the APK in `app/build/outputs/apk/debug/app-debug.apk`. Debug builds typically use a different signing certificate from distributed releases. Test them on a separate device or emulator. Uninstalling an existing build erases its settings and pins.

### Publish a signed build

1. Increase both version fields in [app/build.gradle](app/build.gradle). The TV label follows the build version. Override the default GitHub Releases URL with the Gradle property `relayUpdateUrl` for a separate distribution.
2. Push to main. GitHub Actions builds the unsigned APK. Sign the unsigned artifact offline with the existing key and keep all signing credentials outside the repository.
3. Add the signed file with `git add -f distribution/RelayTV-2.4.apk` using the matching version number. Commit and push. Actions compares the package contents to its build, verifies the signing certificate and publishes the APK, Windows setup and SHA-256 manifest to Releases. Never replace an existing release tag.
4. To serve older clients, also publish the same signed APK and manifest at their original HTTPS address without redirects. Each APK must be under 16 MiB.

```json
{"versionCode": 7, "versionName": "2.4", "sha256": "<replace with the signed APK digest>"}
```

### Test the browser remote

Use a JDK and Python 3 with Playwright. From the project root run the following commands.

```sh
python -m pip install playwright
python -m playwright install chromium
python tests/browser.py
```

The test starts the Java HTTP server on loopback with a simulated TV. It checks pairing, rejected commands, script delivery, shortcuts, typing, tapping, dimming, Bluetooth requests and disconnection. To use an existing Chromium binary, set `CHROMIUM_PATH`. Physical TV testing is still needed for boot, permission prompts, app-specific gestures, firmware-dependent Bluetooth controls and installation of updates.

### Project files

- [Android service and TV UI](app/src/main/java/tv/lan/relay/)
- [Browser remote](app/src/main/assets/index.html)
- [Setup script](app/src/main/assets/RelayTV-Setup.ps1)
- [Android manifest](app/src/main/AndroidManifest.xml)
- [ZXing Core 3.5.3 license](app/src/main/assets/LICENSE-ZXing.txt) for QR code generation
