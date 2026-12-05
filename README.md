# Riven Amethyst Android

A modern Minecraft launcher for Android combining:
- **Amethyst's native Minecraft engine** (LWJGL 3, SDL, OpenGL ES/Vulkan)
- **Riven Launcher's beautiful web UI** (responsive, touch-friendly)
- **Cracked/offline login support** (play without Microsoft account)

## Features

### Core Features
- ✅ Native Minecraft rendering on Android (OpenGL ES 3.0+, Vulkan)
- ✅ Fabric, Forge, OptiFine, Vanilla support
- ✅ Multiple instances with isolated mods/worlds/settings
- ✅ Microsoft account authentication (skins, capes, realms)
- ✅ **Offline/cracked mode** - play with any username
- ✅ Modrinth & CurseForge integration for mods/resource packs/shaders
- ✅ Touch controls with customizable layout
- ✅ Gyroscope aiming, virtual mouse, gamepad support
- ✅ Beautiful responsive UI (works on phones & tablets)

### Android-Specific
- ✅ Native ARM64/ARM32 support
- ✅ Notch/display cutout handling
- ✅ Battery optimization awareness
- ✅ Foreground service for background downloads
- ✅ Notification support for download progress
- ✅ File picker for mod/modpack imports
- ✅ Immersive fullscreen mode for gameplay

## Architecture

```
RivenAmethystAndroid/
├── app/
│   ├── src/main/
│   │   ├── java/com/riven/amethyst/
│   │   │   ├── MainActivity.kt          # WebView + Local HTTP server
│   │   │   ├── GameActivity.kt          # Native Minecraft rendering
│   │   │   ├── SettingsActivity.kt      # Native settings UI
│   │   │   ├── NativeLoader.kt          # Load LWJGL/SDL native libs
│   │   │   ├── LocalHttpServer.kt       # Serves Riven web UI
│   │   │   ├── RivenApplication.kt      # App entry point
│   │   │   ├── data/                    # Room database (instances, accounts, settings)
│   │   │   ├── services/                # GameService, DownloadService
│   │   │   ├── utils/                   # FileUtils, DownloadUtils, etc.
│   │   │   ├── customcontrols/          # Touch controls (joystick, buttons, etc.)
│   │   │   ├── lifecycle/               # ContextExecutor, LifecycleAwareAlertDialog
│   │   │   ├── prefs/                   # LauncherPreferences
│   │   │   └── value/                   # Data models
│   │   ├── assets/web/                  # Riven web UI (HTML/CSS/JS)
│   │   ├── jniLibs/                     # Native libraries (ARM64, ARM32)
│   │   └── res/                         # Android resources
├── build.gradle
├── settings.gradle
└── gradle.properties
```

## Building

### Prerequisites
- Android Studio Arctic Fox or later
- Android SDK 34 (API 34)
- NDK 25.2.9519653
- JDK 17
- Amethyst source at `../Amethyst/Amethyst-Android/` (for native libs)

### Steps
1. Open project in Android Studio
2. Sync Gradle
3. Run `./gradlew assembleDebug` or click "Run"

### Native Libraries
The build automatically copies native libraries from the Amethyst project:
- LWJGL 3.3.3 / 3.4.1 natives
- SDL 3
- OpenAL Soft
- Vulkan/Zink/ANGLE
- Zstd, SPIRV-Cross, etc.

If Amethyst is not at the expected path, modify `pojavlauncher.path` in `gradle.properties`.

## Configuration

### First Run
1. Grant storage permission
2. Choose theme color
3. Add account (Microsoft or Offline)
4. Create your first instance

### Accounts
- **Microsoft**: Full skin/cape/realm support, OAuth2 device code flow
- **Offline**: Any username, generates offline UUID, no skins

### Instances
Each instance has:
- Own Minecraft version
- Own mod loader (Fabric/Forge/OptiFine/Vanilla)
- Own RAM allocation (512MB - 16GB)
- Own game directory
- Own mods/resource packs/shaders/worlds/servers

## Web UI (Riven)

The web UI is served from `assets/web/` by a local HTTP server. Key files:
- `index.html` - Main entry point
- `app.js` - Main application logic
- `style.css` + `polish.css` + `liquid.css` + `mobile.css` - Styling
- `android-bridge.js` - Native communication bridge

### API Endpoints (Local HTTP Server)
- `GET /api/state` - Launcher state
- `GET /api/instances` - List instances
- `POST /api/instances` - Create instance
- `POST /api/instances/{id}/launch` - Launch instance
- `GET /api/account` - Current account
- `GET /api/versions` - Available MC versions
- `GET /api/forge/supported` - Forge-supported versions

## Customization

### Themes
6 built-in themes: Aqua, Green, Blue, Purple, Pink, Orange, Red
Custom accent color supported

### Touch Controls
- Drag to reposition joystick/buttons
- Save/load custom layouts
- Gyroscope sensitivity adjustment

### Graphics
- Renderer: Auto, OpenGL ES 3, Vulkan, ANGLE
- ANGLE backend: Vulkan, OpenGL
- Force OpenGL ES option

## Troubleshooting

### Common Issues
1. **"Storage not accessible"** - Grant storage permission in Android settings
2. **Game crashes on launch** - Check RAM allocation, try lower version
3. **Native libs not found** - Ensure Amethyst path is correct in gradle.properties
4. **Microsoft auth fails** - Check internet, try device code flow
5. **Low FPS** - Reduce render distance, disable shaders, try different renderer

### Logs
- App logs: `logcat -s RivenAmethyst`
- Game logs: Stored in instance directory `crash-reports/`
- Web UI console: Available in "Konsol" tab

## License

Based on:
- [Amethyst](https://github.com/AmetistDev/Amethyst) - GPL-3.0
- [Riven Launcher](https://github.com/rivendeniz/Riven-Launcher) - MIT
- [PoJavLauncher](https://github.com/PojavLauncherTeam/PojavLauncher) - GPL-3.0

This project is licensed under GPL-3.0.

## Credits

- **Amethyst Team** - Native Minecraft engine for Android
- **Riven Launcher** - Beautiful web UI design
- **PoJavLauncher Team** - Foundation for Android Minecraft launchers
- **LWJGL/SDL/OpenAL Teams** - Native libraries
- **Modrinth/CurseForge** - Content APIs