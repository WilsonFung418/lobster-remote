# LobsterRemote 🦐

Android universal remote control app that lets Wilson control his phone via OpenClaw.

## Features

- **WebSocket Client** - Connects to OpenClaw gateway for command reception
- **Accessibility Service** - Tap, scroll, and type on any app
- **MediaProjection** - Screen capture capability
- **Notification Listener** - Read and reply to notifications
- **Task Queue** - Sequential command execution
- **Kill Switch** - Shake phone 5 times to disconnect
- **Self-Update** - Automatic updates via GitHub releases

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                    OpenClaw Gateway                         │
│                    (WebSocket Server)                        │
└─────────────────────┬───────────────────────────────────────┘
                      │ JSON Commands
                      ▼
┌─────────────────────────────────────────────────────────────┐
│                 LobsterRemote Android App                    │
├─────────────────────────────────────────────────────────────┤
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────────────┐ │
│  │ WebSocket   │  │ Task Queue  │  │ Command Executor     │ │
│  │ Client      │──▶│ (Sequential)│──▶│ (tap/scroll/type)   │ │
│  └─────────────┘  └─────────────┘  └─────────────────────┘ │
│         │                                        │          │
│         ▼                                        ▼          │
│  ┌─────────────┐                       ┌─────────────────┐  │
│  │ Auth        │                       │ Accessibility   │  │
│  │ Validation  │                       │ Service         │  │
│  └─────────────┘                       └─────────────────┘  │
│         │                                        │          │
│         │                                        ▼          │
│         │                              ┌─────────────────┐ │
│         │                              │ MediaProjection │ │
│         │                              │ (Screenshot)    │ │
│         │                              └─────────────────┘  │
│         │                                        │          │
│         ▼                                        ▼          │
│  ┌─────────────────────────────────────────────────────┐    │
│  │ Notification Listener Service                        │    │
│  └─────────────────────────────────────────────────────┘    │
└─────────────────────────────────────────────────────────────┘
```

## Command Protocol

Commands are sent as JSON over WebSocket:

```json
{"action": "open_app", "package": "com.foodpanda.android"}
{"action": "tap", "x": 500, "y": 300}
{"action": "type", "text": "pizza"}
{"action": "scroll", "direction": "down"}
{"action": "screenshot"}
{"action": "notification", "title": "Reminder", "text": "Meeting at 3pm"}
{"action": "dial", "number": "+85261234567"}
```

### Response Format

```json
{"id": "cmd_123", "success": true, "data": {"action": "tap"}}
{"id": "cmd_124", "success": false, "error": "App not found"}
```

## Installation

### Prerequisites

- Android Studio Arctic Fox or newer
- Android SDK 34 (Target) / 26 (Min)
- Kotlin 1.9.20
- Gradle 8.4

### Build APK

```bash
# Clone / download project
cd lobster-remote

# Make gradlew executable
chmod +x gradlew

# Build debug APK
./gradlew assembleDebug

# Build release APK (requires signing config)
./gradlew assembleRelease
```

The APK will be at: `app/build/outputs/apk/debug/app-debug.apk`

### Manual Installation

1. Transfer `app-debug.apk` to your Android device
2. Enable "Install from unknown sources" in Settings
3. Install the APK
4. Open Lobster Remote app

### Permissions Required

1. **Accessibility Service** - Required for tap/scroll/type actions
   - Settings > Accessibility > Lobster Remote > Enable

2. **Notification Listener** - Required to read notifications
   - Settings > Apps > Special access > Notification access > Enable

3. **Screen Capture** - Required for screenshots (requested on first connection)

4. **Phone** - Required for dial action (optional)

### Configuration

1. Open Lobster Remote app
2. Enter your OpenClaw gateway URL (e.g., `ws://192.168.1.100:18789/ws`)
3. Enter your auth token
4. Click "Save & Connect"
5. Grant all required permissions

## Security

- All commands validated against OpenClaw auth token
- Only accepts commands when authenticated
- Shows persistent notification when active
- **Kill Switch**: Shake phone 5 times rapidly to disconnect

## Auto-Start

Enable "Auto-start on boot" to have the app reconnect automatically after device restart.

## Self-Update

The app checks for updates every 12 hours from GitHub releases. To enable:

1. Create a GitHub release at `https://github.com/YOUR_USERNAME/lobster-remote/releases`
2. Upload the APK as a release asset
3. Update the `UPDATE_CHECK_URL` in `UpdateChecker.kt`

## Project Structure

```
lobster-remote/
├── app/
│   └── src/main/
│       ├── java/com/lobsterremote/
│       │   ├── LobsterRemoteApp.kt        # Application class
│       │   ├── MainActivity.kt            # Settings UI
│       │   ├── model/
│       │   │   └── RemoteCommand.kt       # Command models
│       │   ├── service/
│       │   │   ├── RemoteService.kt       # Foreground service
│       │   │   ├── LobsterAccessibilityService.kt
│       │   │   └── NotificationInterceptorService.kt
│       │   ├── receiver/
│       │   │   ├── ShakeDetectorReceiver.kt
│       │   │   └── BootReceiver.kt
│       │   └── util/
│       │       ├── PermissionHelper.kt
│       │       └── UpdateChecker.kt
│       └── res/
│           ├── layout/activity_main.xml
│           ├── xml/accessibility_service_config.xml
│           └── values/
├── build.gradle.kts
├── settings.gradle.kts
└── gradle/wrapper/
```

## Troubleshooting

### "Accessibility service not enabled"
Go to Settings > Accessibility > Lobster Remote > Enable

### "Notification listener not enabled"
Go to Settings > Apps > Special access > Notification access > Enable

### "Screen capture permission denied"
Reconnect and grant the media projection permission when prompted

### Connection keeps dropping
Check network connectivity and ensure the gateway URL is correct

## License

MIT License - See LICENSE file