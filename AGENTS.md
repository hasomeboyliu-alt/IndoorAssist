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

## Current Repository Snapshot (2026-11-10)

### Canonical Project

- Work in `/Users/PaulLiu/AndroidStudioProjects/IndoorAssist` (branch `main`).
- The repository has no `README.md`; `PROJECT_SPEC.md` and this file are the project handoff documents.
- The codebase is native Android: Java 11, XML layouts, AGP 9.0.1, minSdk 24, target/compile SDK 36.
- Main dependencies: ARCore, OpenCV, Google Code Scanner, Android TextToSpeech/SpeechRecognizer, JSON, JUnit.
- Do not confuse this project with `/Users/PaulLiu/Desktop/IndoorAssist`, which is a separate working copy.

### Implemented Architecture

- `activity/`: Android UI entry points. `MainActivity` opens prototype/diagnostic screens.
- `map/`: JSON resource-pack parser and loader, node/edge graph, A* (`AStarPathFinder`), route model, NB B2 map view and advisory geometry reviewer.
- `navigation/`: `NavigationEngine` converts a supplied static route into preview instructions. It does not track a user or enforce live safety states.
- `location/`: `QrLocationResolver` resolves QR IDs in a loaded package to a node.
- `ar/` and AR activities: ARCore camera preview, Augmented Image marker scan, and relative pose/heading diagnostic. There is no `MapArTransform`, marker-to-map localization, recalibration, or AR route-arrow renderer yet.
- `vision/`: local-only landmark teaching/recognition storage plus ORB descriptors, BF matching, Lowe ratio filter and RANSAC homography. Recognition is an offline visual-object candidate; it is not localization.
- `speech/`: singleton `TtsManager`, Traditional Chinese/Taiwan preferred. `BlindNavigationActivity` uses Android `SpeechRecognizer` for a destination/confirmation voice flow, currently against the `home_test` package.

### Map Resource Packages

- `app/src/main/assets/maps/home_test/`: simple floor-1 test package; it is still used by the QR/voice/general-navigation prototype flows.
- `app/src/main/assets/maps/nb2f/`: the current NB B2 floor-plan package despite the legacy internal package ID/name `nb2f`/`NB 二樓`. It contains `manifest.json`, `map.json`, `map.png`, `qr_points.json`, `source-floorplan.json`, and `source-floorplan.svg`.
- NB B2 coordinate system: metres; origin at the north-west main-wall corner; `+x` east and `+y` south. The map is 92.3 m × 13.96 m.
- `MapImageCoordinateMapper` maps those metres to the NB B2 PNG using SVG viewBox `-2 -5.5 97 22`; retain this mapping when adding points or overlays.
- NB B2 `qr_points.json` is currently empty. Classroom door metadata is deliberately `UNVERIFIED` and must not be promoted into a live-navigation graph without measurement.

### NB B2 Latest Requirement and Current Change

Source reference: `/Users/PaulLiu/Downloads/第14組_A112280038_劉丞凱.pdf`, first-page “成果 A”.

- Required default route: west elevator (`elevator_w`, 0.0, 1.7) to water dispenser (`water`, 90.84, 2.285), along the north-wall / pillar-row corridor.
- The project team has confirmed that corridor is walkable. Pillars and walls remain obstacles. This confirmation does **not** certify blind-navigation safety.
- Current uncommitted NB B2 implementation adds `north_corridor_w` (1.5, 1.7), `north_corridor_mid` (67.4, 1.7), and `north_corridor_e` (89.4, 1.7), with data-driven graph edges to `water`.
- A* selects this primary route because it is 90.954 m, versus the retained south-corridor fallback route of 92.507 m (1.553 m shorter). Do not replace A* with a hard-coded route.
- `Nb2fMapActivity` defaults to those endpoints and `Nb2fMapView` draws the primary route in a yellow/orange line with a dark outline. The base PNG already depicts the pillar row, elevator and water dispenser.
- `Nb2fRouteSafetyReviewer` checks the measured pillar, stair and wall rectangles only. The current route does not geometrically intersect its modeled obstacles, but its final approach has only 0.26 m minimum modeled clearance to the east wall. `fieldSafetyStatus` is therefore `PENDING_ON_SITE_VALIDATION`.
- The current NB B2 worktree modifications must be reviewed and committed deliberately; do not discard them when beginning the next task.

### Test Status and Verification

- Run JVM tests with `./gradlew testDebugUnitTest` from the canonical project root. The NB B2 changes last passed all 45 unit tests.
- NB B2 tests cover package parsing, the A* primary route, retained-route distance comparison, modeled-obstacle non-intersection, and coordinate-to-image mapping.
- Tests do not validate real corridor width, dynamic obstacles, AR accuracy, physical accessibility, or safe independent travel.

### Known Gaps / Next Work (Do Not Claim Complete)

1. Perform on-site NB B2 measurements: corridor clear width, final approach/turn space at the water dispenser, dynamic-obstacle behavior, QR/marker locations, and coordinate/heading calibration.
2. Connect NB B2 to actual localization. Add measured QR points or AR markers; current NB B2 has no QR mapping and AR marker names are not mapped to NB B2 nodes.
3. Implement the safety state model from `PROJECT_SPEC.md`: confidence, relocalization, route deviation, and `STOP_FOR_SAFETY`; do not issue movement commands when confidence is LOW/LOST.
4. Add `MapArTransform`, marker recalibration and AR route guidance only after measured marker poses/headings are available.
5. Replace prototype flows that still load `home_test` before presenting NB B2 as a live navigation workflow.
6. Do not add classroom-door nodes until their geometry and accessibility status are field-verified.

