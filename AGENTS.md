# AGENTS.md

## Project

IndoorAssist is a university capstone Android app for a 2.5D indoor map, AR indoor navigation, and blind-assist navigation system.

This is not a general map app. Navigation safety, positioning confidence, voice-first operation, and fail-safe behavior are core requirements.

## Development Rules

- Use native Android.
- Use Java for app code.
- Use XML layouts for UI.
- Do not use Kotlin.
- Do not use Jetpack Compose.
- Do not migrate the project to Flutter.
- Do not introduce large frameworks unless a phase explicitly needs them.
- Keep Activities thin. Core navigation, speech, haptic, location, AR, and resource-pack logic must live outside Activities.
- Do not make safety-critical navigation decisions directly inside UI code.

## Safety Rules

- The app is an assistive navigation system only.
- Never describe or design the app as guaranteeing absolute user safety.
- Never present it as a replacement for a white cane, guide dog, or other mobility aids.
- If position or heading cannot be reliably confirmed, do not guess navigation.
- When confidence is LOW or LOST, stop giving movement instructions such as go straight, turn left, or turn right.
- On LOW or LOST confidence, use TTS to tell the user to stop, attempt relocalization, and resume only after confidence recovers.
- Navigation safety must not depend on the user looking at the screen.

## Architecture Targets

Recommended packages:

- `activity/`
- `model/`
- `map/`
- `navigation/`
- `location/`
- `marker/`
- `ar/`
- `speech/`
- `haptic/`
- `vision/`
- `resource/`
- `repository/`
- `utils/`

Expected core classes over later phases:

- Map and resource: `MapNode`, `MapEdge`, `IndoorMap`, `POI`, `MarkerInfo`, `Venue`, `ResourcePack`, `ResourcePackManager`, `ResourcePackParser`
- Path and navigation: `Graph`, `AStarPathFinder`, `Route`, `NavigationEngine`, `NavigationInstruction`, `NavigationConfig`
- Location: `LocationState`, `LocationConfidence`, `IndoorLocationManager`, `GPSVenueDetector`, `MarkerLocationProvider`, `ARLocationTracker`, `LocationConfidenceManager`, `RouteDeviationDetector`
- AR and markers: `ARSessionManager`, `MarkerTrackingManager`, `MapArTransform`, `ARAnchorManager`, `ARNavigationRenderer`
- User feedback: `TTSManager`, `SpeechInputManager`, `HapticManager`

## Technology Plan

- AR: Google ARCore
- Marker localization: ARCore Augmented Images with wall-mounted visual markers
- Map: JSON + PNG 2.5D floor plans
- Pathfinding: Java A*
- Speech output: Android `TextToSpeech`
- Speech input: Android `SpeechRecognizer`
- Haptic: Android vibration / haptic APIs
- Backup positioning: NFC in later phases
- Object detection: YOLOv8n in later phases only
- Backend: Spring Boot in later phases
- Database: MySQL or PostgreSQL in later phases
- Website: React in later phases

## AR Coordinate Rules

- Do not assume map X/Y equals ARCore X/Z.
- Marker `heading` is required and safety-critical.
- Use marker map pose plus ARCore marker pose to build a `MapArTransform`.
- Transform between map coordinates and ARCore world coordinates using translation and rotation.
- Avoid permanent anchors for every node. Add anchors only when needed.
- ARCore owns the camera. Later computer vision work must read frames from ARCore or a compatible shared-camera architecture.

## Map Rules

- Use a 2.5D indoor map.
- Each floor uses a 2D floor-plan image.
- Do not build a full building 3D mesh.
- Map coordinates use meters.
- Example convention: Entrance `(0, 0)`, `+X` to the right of the map, `+Y` upward on the map.
- POIs and navigation nodes are separate concepts.
- Multi-floor navigation must connect floors through elevator or stairs edges.

## Error Handling

Any positioning, AR, speech, map, or resource-pack error must not crash the app. Handle at least:

- ARCore unsupported
- Google Play Services for AR unavailable
- camera permission denied
- microphone permission denied
- location permission denied
- marker not detected
- marker tracking lost
- AR tracking paused or stopped
- location confidence LOW
- location LOST
- invalid JSON
- map missing
- POI not found
- no route
- TTS unavailable
- STT unavailable
- NFC unavailable
- corrupt resource pack

## Phase Discipline

Work one phase at a time. Do not automatically start the next phase.

After each phase:

- Build the project.
- Run relevant tests.
- Fix compile or test errors.
- Summarize files changed.
- Explain architecture decisions.
- List known limitations.
- Stop and wait for the next instruction.

If a dependency, API, or ARCore implementation detail may be outdated, check current official documentation before choosing versions or APIs.

