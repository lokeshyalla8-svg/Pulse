# ESP Monitor — Native Offline Android BLE Measurement App

**ESP Monitor** is a native Kotlin & Jetpack Compose Android application (`minSdk = 26`) that communicates directly with an **ESP32-MONITOR** physical measurement device over Bluetooth Low Energy (BLE) with 100% offline runtime operation.

---

## Architecture & Key Modules

- **UI & Theme (`com.example.ui.*`)**: Material Design 3 white-and-green interface (`#15803D`, `#22C55E`, `#14532D`, `#FFFFFF`, `#F0FDF4`) with adaptive NavigationBar / NavigationRail layouts:
  - `SplashScreen`: Branded launch splash with automatic transition.
  - `PinLockScreen`: Local 4-digit access lock requiring PIN `1234` (no account or internet required).
  - `DashboardScreen`: Connection status, latest measurement card, `RUNNING` indeterminate progress, `DEMO — NOT A REAL MEASUREMENT` banner, error reporting, `Start Measurement`, and `Refresh Status`.
  - `DevicesScreen`: BLE scanning, `ESP32-MONITOR` detection (by advertised name and Service UUID), RSSI signal strength, permission prompts, Bluetooth enable system dialog, and bounded reconnection.
  - `HistoryScreen`: Room-backed local measurement log with deduplicated `RUNNING -> RESULT` capture and clear-history confirmation.
  - `SettingsScreen`: Device info, reconnect/disconnect, lock app, clear history, Android version-aware BLE permission status, and protocol summary.
- **BLE Layer (`com.example.ble.*`)**:
  - `BleDeviceManager`: Serialized GATT operation queue (`Mutex` + `CompletableDeferred` with explicit timeouts), CCCD descriptor subscription, `STATUS` sync on connect/reconnect, and bounded auto-reconnection while active.
  - `BleProtocolParser`: Pure UTF-8 parser enforcing `<= 20` byte messages (`IDLE`, `RUNNING`, `RESULT:<num>`, `DEMO:<num>`, `ERROR:NO_SENSOR`, `ERROR:READ_FAILED`).
  - `MeasurementStateMachine`: Deterministic state reducer ensuring `ESP32-MONITOR` remains the single source of truth and deduplicating repeated `STATUS` notifications.
- **Persistence (`com.example.data.*`)**:
  - Room SQLite database (`AppDatabase`, `MeasurementDao`, `MeasurementRepository`) + DataStore Preferences (`DevicePreferencesRepository`) — zero cloud dependencies and zero `INTERNET` permission.
- **Centralized Customization (`com.example.config.MeasurementConfig`)**:
  - Edit `MEASUREMENT_NAME` and `MEASUREMENT_UNIT` in `app/src/main/java/com/example/config/MeasurementConfig.kt` to adapt the UI to your sensor's physical quantity.

---

## ESP32-MONITOR BLE GATT Protocol

- **Advertised Device Name**: `ESP32-MONITOR`
- **Service UUID**: `6e400001-b5a3-f393-e0a9-e50e24dcca9e`
- **RX Characteristic UUID** (Write With Response): `6e400002-b5a3-f393-e0a9-e50e24dcca9e`
- **TX Characteristic UUID** (Notify / Read): `6e400003-b5a3-f393-e0a9-e50e24dcca9e`
- **CCCD UUID**: `00002902-0000-1000-8000-00805f9b34fb`
- **Commands (UTF-8)**: `START`, `STATUS`
- **Responses (UTF-8, <= 20 bytes)**: `IDLE`, `RUNNING`, `RESULT:<value>`, `DEMO:<value>`, `ERROR:NO_SENSOR`, `ERROR:READ_FAILED`

---

## Access PIN

The numeric access screen requires the 4-digit PIN **`1234`** to unlock the application. Any other 4-digit code is rejected and keeps the workspace locked.

---

## Download & Install APK

The pre-built Android APK is stored directly in this repository at [`releases/esp-monitor-debug.apk`](releases/esp-monitor-debug.apk?raw=true):

**[Download ESP Monitor APK](releases/esp-monitor-debug.apk?raw=true)**

- **Direct shareable URL (after pushing to GitHub):**  
  `https://github.com/lokeshyalla8-svg/Pulse/raw/main/releases/esp-monitor-debug.apk`
- **Access PIN:** `1234`
- **Installation note:** Clicking the link on an Android device downloads `esp-monitor-debug.apk` in the browser; open the downloaded file to launch Android's Package Installer (allow **Install unknown apps** for your browser/files app if prompted).

---

## Building the APK & Running Tests

### Build Debug APK
Using Android Studio or Gradle CLI:
```bash
gradle :app:assembleDebug
```
Output APK path:
`app/build/outputs/apk/debug/app-debug.apk`

### Build Release APK
```bash
gradle :app:assembleRelease
```

### Run Unit & Robolectric Tests
```bash
gradle :app:testDebugUnitTest
```

---

## Physical ESP32 Device Testing Guide

1. **Power on ESP32-MONITOR**: Ensure your ESP32 firmware is advertising as `ESP32-MONITOR` with BLE Service `6e400001-b5a3-f393-e0a9-e50e24dcca9e`.
2. **Install APK**: Install `app-debug.apk` on a physical Android 8.0+ (`API 26+`) device with Bluetooth LE hardware (Android emulators do not support physical BLE radio scanning).
3. **Unlock**: Enter any 4-digit PIN on the access lock screen and tap **Unlock**.
4. **Grant Permissions & Connect**:
   - Open the **Devices** tab.
   - Grant **Nearby Devices** (`BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT` on Android 12+, or **Location** on Android 8–11).
   - Tap **Scan Devices** and connect to **ESP32-MONITOR**.
   - The app automatically discovers services, enables TX notifications via CCCD, and sends `STATUS` to sync state.
5. **Verify Dual-Trigger Synchronization**:
   - Tap **Start Measurement** in the app and verify `RUNNING` transitions to `RESULT:<value>` (or `DEMO:<value>`).
   - Press the physical **START** button on the ESP32 while connected and verify the app reflects `Measurement in progress` and captures the final reading.
   - Disconnect Bluetooth, trigger a measurement physically on the ESP32, then reconnect; the app sends `STATUS` and synchronizes the latest volatile result.
