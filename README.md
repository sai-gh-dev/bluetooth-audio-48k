# BT 48k

A small Android app that forces the Bluetooth A2DP codec sample rate to **48 kHz**
whenever a Bluetooth device connects — instead of the 96 kHz some devices negotiate.

## How it works

- On Android 13+ the `BluetoothA2dp.setCodecConfigPreference()` API is public. This app
  uses it to write a codec preference with `SAMPLE_RATE_48000` for the codec currently
  in use (LDAC, aptX HD, aptX, AAC, SBC — whatever the link negotiated).
- A manifest-declared `BroadcastReceiver` listens for
  `ACTION_ACL_CONNECTED` and `ACTION_CONNECTION_STATE_CHANGED` (A2DP), so the
  preference is re-applied automatically every time a device connects — even if the
  app is not open.
- The main screen shows the connected device, the negotiated codec and sample rate,
  has a toggle to enable/disable enforcement, and an "Apply now" button.

## Requirements / limits

- **Android 13 (API 33) or newer** — `BluetoothCodecConfig.Builder` and the public
  `setCodecConfigPreference` require it. No root needed.
- Only codecs that support 48 kHz can be switched (LDAC and aptX variants do; SBC
  already runs at 44.1/48). If the connected codec cannot do 48 kHz the app logs and
  shows why instead of forcing anything.
- The first launch asks for the **Nearby devices** (`BLUETOOTH_CONNECT`) permission.
  Denying it disables everything.

## Building

Open the project in Android Studio (it will fetch Gradle 8.4 and the Android Gradle
Plugin; if the wrapper jar is missing, run `gradle wrapper` or let Studio fix it),
or:

```bash
./gradlew assembleDebug   # APK at app/build/outputs/apk/debug/
```

## Project layout

```
app/src/main/java/com/sai/bt48k/
  MainActivity.kt       UI: toggle, status, apply-now
  BtConnectReceiver.kt  Auto-apply on ACL/A2DP connect events
  RateEnforcer.kt       A2DP codec-config logic
  Prefs.kt              Enable/disable toggle persistence
```
