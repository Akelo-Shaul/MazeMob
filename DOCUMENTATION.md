# MazeMob — Project Documentation

> **Platform:** Android (Kotlin + Jetpack Compose)  
> **Package:** `com.shaulakelo.mazemob`  
> **Architecture:** MVVM (ViewModel + StateFlow + Compose UI)

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Architecture](#2-architecture)
3. [Directory Structure](#3-directory-structure)
4. [Screens & Navigation](#4-screens--navigation)
5. [Game Modes](#5-game-modes)
6. [Maze Generation Engine](#6-maze-generation-engine)
7. [Data Layer](#7-data-layer)
8. [ViewModel](#8-viewmodel)
9. [Maze Canvas (Rendering & Input)](#9-maze-canvas-rendering--input)
10. [Achievements System](#10-achievements-system)
11. [Adventure Levels](#11-adventure-levels)
12. [User Preferences (Persistence)](#12-user-preferences-persistence)
13. [UI Theme & Design System](#13-ui-theme--design-system)
14. [Edge-to-Edge & System Bar Handling](#14-edge-to-edge--system-bar-handling)

---

## 1. Project Overview

**MazeMob** is a maze puzzle game for Android. Players navigate a character from a start cell (bottom row) to an exit cell (top, left, or right edge). The game offers two modes:

- **Classic** — random maze every round, no progression
- **Adventure** — 20 fixed levels with increasing difficulty and scoring targets

Core design goals:
- Every maze has **exactly one solution path** (perfect maze / spanning tree)
- Mazes feel varied each game — no two look the same
- Complexity scales smoothly from beginner to expert
- Clean edge-to-edge UI with a HUD, timer, and turn counter

---

## 2. Architecture

```
┌─────────────────────────────────────┐
│          Compose UI Layer           │
│  Screens.kt · MazeCanvas.kt        │
└────────────────┬────────────────────┘
                 │ collectAsStateWithLifecycle
┌────────────────▼────────────────────┐
│         GameViewModel               │
│  StateFlow · coroutines · timer     │
└────────────────┬────────────────────┘
                 │ suspend / Default dispatcher
┌────────────────▼────────────────────┐
│       Engine & Data Layer           │
│  MazeGenerator · MazeData          │
│  AdventureLevels · UserPreferences  │
└─────────────────────────────────────┘
```

**Pattern:** MVVM  
**State management:** `StateFlow` exposed from `GameViewModel`, collected in Compose via `collectAsStateWithLifecycle()`  
**Threading:** Maze generation runs on `Dispatchers.Default` via `viewModelScope.launch { withContext(...) }` to avoid blocking the main thread

---

## 3. Directory Structure

```
app/src/main/java/com/shaulakelo/mazemob/
├── MainActivity.kt          — App entry point, NavHost setup
├── Screens.kt               — All Compose screens and UI components
├── MazeCanvas.kt            — Custom Canvas maze renderer + gesture input
│
├── data/
│   ├── MazeCell.kt          — Cell model (walls, visited flag, helpers)
│   ├── MazeData.kt          — Full maze grid model + movement helpers
│   ├── AdventureLevels.kt   — 20 fixed level definitions
│   ├── Achievements.kt      — Achievement definitions
│   └── UserPreferences.kt   — SharedPreferences wrapper
│
├── engine/
│   ├── MazeGenerator.kt     — Maze generation algorithm
│   └── PathTracker.kt       — Player path recording / solution tracking
│
└── viewmodel/
    └── GameViewModel.kt     — Central state + game logic
```

---

## 4. Screens & Navigation

Navigation is handled by **Jetpack Navigation Compose** with a `NavHost` defined in `MainActivity.kt`.

### Routes

| Route | Screen | Description |
|---|---|---|
| `splash` | `SplashScreen` | 2-second animated intro |
| `home` | `HomeScreen` | Mode selection (Adventure / Classic) |
| `adventure_select` | `AdventureLevelSelectedScreen` | Level grid with lock/unlock state |
| `achievements` | `AchievementsScreen` | Unlocked badges + best times |
| `classic_game` | `GameScreen(mode="classic")` | Random maze gameplay |
| `adventure_game/{level}` | `GameScreen(mode="adventure", level=N)` | Level-based gameplay |

### Navigation Flow

```
Splash → Home ─┬─ Classic Game (loops on Next)
               ├─ Adventure Select → Adventure Game → (next level / Home)
               └─ Achievements → Home
```

### Screen Details

#### SplashScreen
- Animated fade-in + spring scale of logo and title
- Auto-navigates to Home after 2 seconds via `LaunchedEffect`
- Dark gradient background (#0D0D1A → #1A1A2E)

#### HomeScreen
- Centered logo + two mode buttons (Adventure filled, Classic outlined)
- Settings icon button — opens settings state (wired for future settings dialog)

#### AdventureLevelSelectedScreen
- 4-column grid of level cells colour-coded by difficulty:
  - EASY (green), MEDIUM (orange), HARD (red), EXPERT (purple)
- Locked levels show lock icon
- Resume banner shown if player has progress
- Best times shown inside completed cells

#### GameScreen
- Top HUD: Home icon, level label / "Classic", timer (gold), Replay, Settings
- Centre: Maze canvas (fills available space)
- Bottom bar (Adventure only): Target time, max turns, turns used
- Win dialog on solve (shows time, turns, vs targets)
- Achievement toast on unlock (3-second auto-dismiss)

#### AchievementsScreen
- Best times grid (3-column)
- Full achievement list with unlock status

---

## 5. Game Modes

### Classic Mode
- Grid size: **13 rows × 12 columns**
- Seed: random (new maze every game)
- Complexity factor: **0.5** (moderate branches, varied paths)
- No progression — completing a maze loads a new random one
- Achievements: completion count, speed, no-mistakes, first solve, night owl

### Adventure Mode
- Grid size: **13 rows × 12 columns** (fixed — difficulty comes from complexity, not size)
- 20 levels with fixed seeds (reproducible mazes)
- Complexity factor ranges from **0.10** (Level 1) to **1.00** (Level 20)
- Each level has a target time and max turns (shown as challenge hints, not enforced)
- Progress is persisted — levels unlock sequentially
- Best times saved per level

---

## 6. Maze Generation Engine

**File:** `engine/MazeGenerator.kt`

### Overview

Generates a **perfect maze** — a spanning tree where there is **exactly one path** between any two cells, including start and end. This is guaranteed by the algorithm: the DFS carver and dead-end extension only ever connect previously disconnected cells, never creating cycles.

### Algorithm (3 Phases)

#### Phase 1 — Randomised DFS Carving

1. Start at a random cell on the **bottom row** (excluding corners)
2. Maintain a stack; repeatedly visit unvisited neighbours
3. Pick next cell using **weighted random selection**:
   - A **primary direction** (up/down/left/right) is chosen randomly each generation and gets a `biasMagnitude` weight boost
   - A **secondary direction** gets a smaller boost
   - All other directions have weight 1.0

**Bias magnitude** (inversely scaled with complexity):

| complexityFactor | biasMagnitude |
|---|---|
| < 0.2 | 1.8× |
| 0.2–0.4 | 1.6× |
| 0.4–0.7 | 1.3× |
| ≥ 0.7 | 1.1× |

The randomised direction means each maze feels unique — sometimes snaking left first, looping downward, or zigzagging.

#### Phase 2 — End Cell Selection (BFS)

1. Candidate cells: all non-corner cells on top, left, and right edges
2. BFS from start measures actual maze-path distance to every cell
3. Candidates sorted by distance (descending)
4. Exit picked **randomly from top 35%** most-distant candidates
5. Boundary wall at exit cell is opened

#### Phase 3 — Dead-End Extensions

Extends short DFS dead-end stubs into long **false corridors**:
1. Collect all dead-end cells (1 open wall)
2. Shuffle and extend each into fully-walled (unvisited) neighbours
3. Extension up to `rows / 3` steps, minimum 2

Tree property is preserved: extensions only carve into fully-walled cells — no cycles possible.

**Extension count** = `max(3, rows × max(complexityFactor, 0.35) × 1.2)`

### Why Exactly One Solution Path

- DFS spanning tree = no cycles by construction
- Dead-end extensions only carve into unvisited cells = still a tree
- **Phase 4 (junction enrichment) was removed** — it was the only phase that removed walls between already-connected cells, which created loops

---

## 7. Data Layer

### MazeCell

| Field | Type | Description |
|---|---|---|
| `row`, `col` | Int | Grid position |
| `wallTop/Bottom/Left/Right` | Boolean | Wall flags |
| `visited` | Boolean | Generation-only flag (reset after) |

Helpers: `isDeadEnd()`, `isJunction()`, `isCorner()`, `isWayPoint()`

### MazeData

| Field | Description |
|---|---|
| `rows`, `cols` | Grid dimensions |
| `grid` | 2D array of MazeCell |
| `startRow`, `startCol` | Player start |
| `endRow`, `endCol` | Exit cell |

Movement helpers: `canMoveUp/Down/Left/Right(row, col)`

---

## 8. ViewModel

**File:** `viewmodel/GameViewModel.kt`

### State Flows

| Flow | Type | Description |
|---|---|---|
| `maze` | `MazeData?` | Current maze (null while generating) |
| `adventureLevel` | `AdventureLevel?` | Current level spec |
| `isGenerating` | `Boolean` | Loading indicator |
| `solved` | `Boolean` | Win flag |
| `elapsedSeconds` | `Int` | Timer |
| `turnCount` | `Int` | Direction changes made |
| `isSoundMuted` | `Boolean` | Sound pref |
| `isMusicMuted` | `Boolean` | Music pref |
| `newAchievement` | `Achievement?` | Toast target |

### Key Methods

| Method | Description |
|---|---|
| `loadAdventureLevel(n)` | Load fixed-seed adventure level |
| `loadClassicMaze()` | Generate random maze (complexity 0.5) |
| `onMazeSolved()` | Stop timer, save progress, check achievements |
| `resetSolvedFlag()` | Clear win state before navigation |
| `incrementTurnCount()` | Called by MazeCanvas per direction change |
| `clearNewAchievement()` | Dismiss achievement toast |

---

## 9. Maze Canvas (Rendering & Input)

**File:** `MazeCanvas.kt`

Renders the maze using Compose `Canvas`. Input via drag gestures:
- Direction from dominant swipe axis
- `canMoveUp/Down/Left/Right` checked before moving
- `onTurn` fires per valid direction change
- `onSolved` fires when player reaches exit cell
- Player path rendered via `PathTracker`
- Spacing/margins on the sides are handled by adding `.padding(horizontal = 16.dp, vertical = 16.dp)` to the `MazeCanvas` modifier where it is placed in `GameScreen`. `onSizeChanged` calculations automatically adapt coordinates and sizing to these padded bounds.

---

## 10. Achievements System

**File:** `data/Achievements.kt`

| ID | Condition |
|---|---|
| `first_solve` | Complete any maze |
| `classic_5` | Complete 5 Classic mazes |
| `classic_20` | Complete 20 Classic mazes |
| `speed_60` | Solve in ≤ 60 seconds |
| `speed_30` | Solve in ≤ 30 seconds |
| `no_mistakes` | Complete without wrong turns |
| `lvl5_complete` | Complete Adventure Level 5 |
| `lvl10_complete` | Complete Adventure Level 10 |
| `lvl15_complete` | Complete Adventure Level 15 |
| `lvl20_complete` | Complete Adventure Level 20 |
| `night_owl` | Play between midnight and 4am |

---

## 11. Adventure Levels

**File:** `data/AdventureLevels.kt`

All 20 levels use a 13×12 grid. Difficulty from `complexityFactor` only.

| Tier | Levels | complexityFactor |
|---|---|---|
| EASY | 1–5 | 0.10 – 0.30 |
| MEDIUM | 6–10 | 0.38 – 0.60 |
| HARD | 11–15 | 0.65 – 0.82 |
| EXPERT | 16–20 | 0.86 – 1.00 |

Each level: `seed`, `targetSeconds`, `maxTurns`, `label`, `difficulty`

---

## 12. User Preferences (Persistence)

**File:** `data/UserPreferences.kt` — backed by `SharedPreferences`

| Key | Type | Description |
|---|---|---|
| `last_completed_level` | Int | Highest completed adventure level |
| `best_time_{N}` | Int | Best time in seconds for level N |
| `classic_completed_count` | Int | Total classic mazes solved |
| `achievement_{id}` | Boolean | Whether achievement is unlocked |
| `sound_muted` | Boolean | Sound preference |
| `music_muted` | Boolean | Music preference |

---

## 13. UI Theme & Design System

### Colour Palette

| Token | Hex | Usage |
|---|---|---|
| `BgDark` | #0D0D1A | Dark backgrounds |
| `BgCream` | #F5F5F0 | Game screen |
| `NavyDark` | #1A1A2E | HUD bars |
| `Blue` | #2196F3 | Adventure / accents |
| `Gold` | #FFC107 | Timer / achievements |
| `Green` | #4CAF50 | Completed / success |
| `Orange` | #FF9800 | Classic / medium |
| `Red` | #F44336 | Hard / over-limit |
| `Purple` | #9C27B0 | Expert |

---

## 14. Edge-to-Edge & System Bar Handling

`enableEdgeToEdge()` — background extends behind status/nav bars.

**Status bar icons** set to dark via:
```kotlin
WindowCompat.getInsetsController(window, window.decorView).apply {
    isAppearanceLightStatusBars = true
    isAppearanceLightNavigationBars = true
}
```

**Content padding** — each screen root uses `.systemBarsPadding()` to avoid content being hidden under system bars.
