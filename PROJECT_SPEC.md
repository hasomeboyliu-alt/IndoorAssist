# IndoorAssist Project Spec

## Goal

Build a native Android Java application for:

- 2.5D indoor maps
- AR indoor navigation
- blind-assist navigation

The first end-to-end milestone is:

1. User scans the entrance marker.
2. App displays and announces current location.
3. User selects destination `A101`.
4. A* calculates a route.
5. ARCore continues tracking.
6. Navigation engine generates instructions.
7. AR arrow and TTS guide the user.
8. A second marker recalibrates location.
9. User arrives at `A101`.
10. If tracking is lost, the app enters `STOP_FOR_SAFETY`, asks the user to stop, relocalizes, and only resumes after recovery.

## Non-Goals

- This app does not guarantee absolute safety.
- This app does not replace white canes, guide dogs, or professional mobility aids.
- MVP does not include YOLO, NFC, backend, database, or React website.
- MVP does not build a full 3D building mesh.

## Map Model

The system uses 2.5D indoor maps:

- one building
- one floor in early phases
- one 2D floor-plan PNG per floor
- JSON map data
- coordinates in meters

`MapNode` fields:

- `id`
- `name`
- `x`
- `y`
- `floor`
- `type`

Node types:

- `entrance`
- `turn`
- `intersection`
- `room`
- `elevator`
- `stairs`
- `restroom`
- `exit`
- `information`
- `landmark`

`MapEdge` fields:

- `from`
- `to`
- `distance`
- `type`
- `accessible`

Edge types:

- `hallway`
- `elevator`
- `stairs`
- `ramp`

`POI` fields:

- `id`
- `name`
- `aliases`
- `nodeId`
- `floor`
- `category`

## Marker Model

Markers are wall-mounted visual markers detected by ARCore Augmented Images. The user should not be required to actively aim at markers.

`MarkerInfo` fields:

- `markerId`
- `nodeId`
- `floor`
- `mapX`
- `mapY`
- `heading`
- `height`
- `locationType`

Example:

```json
{
  "markerId": "M001",
  "nodeId": "N001",
  "floor": 1,
  "mapX": 0.0,
  "mapY": 0.0,
  "heading": 90.0,
  "height": 1.35,
  "locationType": "wall"
}
```

## Positioning Levels

Level 1: GPS / venue detection

- only confirms that the user is near a venue
- never used as precise indoor positioning

Level 2: visual marker

- provides known absolute indoor position and orientation

Level 3: ARCore motion tracking

- tracks relative movement after marker initialization

Level 4: marker recalibration

- recalibrates accumulated drift when another marker is detected

Level 5: NFC backup

- later phase only

## Location Confidence

`LocationConfidence`:

- `HIGH`
- `MEDIUM`
- `LOW`
- `LOST`

`LocationState`:

- `position`
- `heading`
- `floor`
- `confidence`
- `lastMarkerId`
- `lastMarkerTimestamp`
- `trackingState`

Confidence must not be based only on time. It should eventually combine:

- ARCore tracking state
- marker recency
- pose stability
- position jump
- heading stability
- distance since last calibration

First implementation can use simplified rules, but must allow extension.

## Navigation

`NavigationConfig` owns configurable thresholds, including route-deviation threshold.

`NavigationEngine` input:

- `LocationState`
- `Route`
- current route segment
- destination

`NavigationEngine` output:

- `NavigationInstruction`

Instruction types:

- `START`
- `GO_STRAIGHT`
- `TURN_LEFT`
- `TURN_RIGHT`
- `TAKE_ELEVATOR`
- `TAKE_STAIRS`
- `ARRIVAL`
- `OFF_ROUTE`
- `RELOCALIZING`
- `STOP_FOR_SAFETY`

When route deviation exceeds the configured threshold:

- enter `OFF_ROUTE`
- TTS: `您可能已偏離導航路線，請停止前進，正在重新定位。`

`NavigationEngine` must not directly operate UI.

## Pathfinding

Use Java A*.

Input:

- graph
- start node
- destination node
- accessibility preferences

Output:

- route

Must handle:

- normal route
- no route
- start equals destination
- multiple possible routes
- inaccessible edge
- stairs
- elevator
- multi-floor route

First heuristic:

- Euclidean distance

## Speech

Use `TTSManager` for TextToSpeech output.

Locale:

- Traditional Chinese / Taiwan when available

Required prompts include:

- `定位成功，目前位於一樓入口。`
- `開始導航。`
- `請直走約八公尺。`
- `前方右轉。`
- `前方左轉。`
- `即將抵達電梯。`
- `您可能已偏離導航路線。`
- `目前無法確認您的位置，請停止前進，正在重新定位。`
- `定位已恢復。`
- `已抵達目的地。`

TTS must support cooldown / deduplication to avoid repeated frame-by-frame announcements.

Use `SpeechInputManager` for speech input.

First version does not need an LLM. Destination matching should support:

- `A301`
- `A三零一`
- `301教室`
- `我要去A301`

Matching strategy:

- normalization
- aliases
- exact match
- contains match

## Haptics

Use `HapticManager`.

Patterns must be centrally managed:

- `TURN_LEFT`
- `TURN_RIGHT`
- `ARRIVAL`
- `WARNING`
- `LOCALIZATION_LOST`

## Resource Pack

Expected package:

```text
venue.zip
manifest.json
venue.json
maps/
  floor_1.json
  floor_2.json
poi/
  poi.json
markers/
  markers.json
assets/
  floor_1.png
  floor_2.png
  marker images
```

`ResourcePackManager` must:

- validate
- unzip
- install
- load
- update
- delete

Requirements:

- prevent Zip Slip
- check version
- check required files
- check JSON validity
- checksum later

## Phase Plan

Phase 1: Android Java project + XML UI

Phase 2: `MapNode` / `MapEdge` / `POI` / `MarkerInfo` models

Phase 3: JSON map parser

Phase 4: Graph + A*

Phase 5: A* unit tests

Phase 6: destination search

Phase 7: TTS

Phase 8: STT

Phase 9: ARCore hello-world proof of concept

Phase 10: Augmented Images marker proof of concept

Phase 11: marker to known `MapNode` localization

Phase 12: `MapArTransform`

Phase 13: ARCore continuous tracking

Phase 14: `LocationConfidence`

Phase 15: `RouteDeviationDetector`

Phase 16: `NavigationEngine`

Phase 17: AR arrow navigation

Phase 18: blind mode UI + TTS + haptic

Phase 19: multiple marker recalibration

Phase 20: multi-floor support

Phase 21: resource pack

Phase 22: GPS venue detection

Phase 23: NFC backup positioning

Phase 24: YOLO proof of concept

Phase 25: ARCore + YOLO integration

Phase 26: performance optimization

Phase 27: backend

Phase 28: resource website

## Current Phase 1 Scope

Phase 1 only confirms:

- native Android app module exists
- Java source is used
- XML layouts are used
- project builds in Android Studio / Gradle
- basic Activities can be launched

Do not add ARCore, A*, resource packs, backend, or website work during Phase 1.

