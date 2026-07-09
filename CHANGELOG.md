# MazeMob — Changelog

All notable changes to MazeMob are documented here.  
Format: `[Date] — Description · Files Changed`

---

## [2026-07-07] — Session 7: Fix Adventure "Next" navigation; remove silhouette shapes

### Fixes
- **Adventure "Next" sent the player home.** `MainActivity` hardcoded `20` as the
  max level (leftover from the 20-level era), so any level ≥ 20 fell through to
  the "all complete → home" branch. Now uses `AdventureLevels.maxLevel` (50).

### Removed
- **Duck / heart / star silhouettes** removed entirely per design decision:
  - Deleted `data/ShapeMasks.kt`; removed `MazeShape.Outline` and `OutlineKind`.
  - `AdventureLevels` Tier 2 is now Square (was Square → outlines); Master tier
    rotates Square/Circle/Diamond. Renamed the five outline-themed level labels.
  - `GameViewModel.CLASSIC_SHAPES` is now Square/Circle/Diamond.
  - Removed the outline unit test; `MazeShape.Silhouette` retains `Square` (and is
    still open for new masked shapes later).

**Files changed:** `MainActivity.kt`, `data/MazeShape.kt`, `data/ShapeMasks.kt` *(deleted)*,
`data/AdventureLevels.kt`, `viewmodel/GameViewModel.kt`,
`app/src/test/java/.../MazeEngineTest.kt`, `DOCUMENTATION.md`, `CHANGELOG.md`

---

## [2026-07-07] — Session 6: Topology-Agnostic Engine, Maze Shapes & 50-Level Rebalance

> **Branch:** `feature-maze-complexity-upgrade`

### Overview

Rebuilt the maze engine around the **"Mazes for Programmers" (Jamis Buck) graph model** so a single generator drives every shape, added **concentric (circular / diamond) mazes** whose passages follow the ring geometry, added **procedural silhouette shapes** (duck / heart / star), and **rebalanced Adventure to 50 levels** with a monotonic difficulty ramp. Fixed a latent bug where the level `shape` was never passed to the generator (all mazes rendered as rectangles regardless of the level definition).

### Architecture

- **New graph core** `engine/graph/Graph.kt` — `Node`, `Topology`, `GrowingTree`, `Braider`, `Distances`. Geometry-free: all generation runs on the abstract graph.
- **GrowingTree** replaces the old DFS/Prim's carver. Its `bias` parameter (**riverBias**) tunes continuously from Recursive-Backtracker (long winding rivers, bias 1.0) to Prim-like (bushy, bias 0.0) — a single, principled difficulty knob.
- **Braider** (**braidFactor**) opens a fraction of dead ends into loops, defeating the wall-follower strategy.
- Two topologies plug into the same core:
  - `engine/topology/OrthogonalTopology.kt` — square grid + silhouette masks.
  - `engine/topology/PolarTopology.kt` — concentric rings with outward subdivision.

### Maze shapes

- **New** `data/MazeShape.kt` — sealed hierarchy replacing the old `enum { RECTANGULAR, CIRCULAR, PLUS }` (PLUS removed):
  - `Silhouette`: `Square`, `Outline(DUCK | HEART | STAR)`
  - `Concentric`: `Circle` (arcs), `Diamond` (4-gon rings) — extensible to hexagon/octagon via `ringSides`.
- **New** `data/ShapeMasks.kt` — procedural silhouette masks; keeps the largest connected component so no unreachable pockets.
- **New** `data/Maze.kt` (sealed supertype) and `data/PolarMazeData.kt` (ring/sector model with passages, centre goal).

### Rendering & input

- **New** `PolarMazeCanvas.kt` — renders concentric mazes: ring boundaries as circular arcs or regular-polygon edges (`ringSides`), radial spokes, centre goal; polar touch→(ring, sector) input that steps between open adjacent cells. Passages/trail follow the rings.
- `MazeCanvas.kt` — added active-mask guard (`if (!maze.active[r][c]) continue`) so silhouettes render without a box grid around the shape.
- `Screens.kt` — `GameScreen` selects `MazeCanvas` vs `PolarMazeCanvas` by maze runtime type.

### Difficulty rebalance

- `data/AdventureLevels.kt` — **20 → 50 levels**, all derived from a single monotonic model (`buildLevels()` interpolates `size`/`riverBias`/`braidFactor` per tier). `AdventureLevel` now carries `size`, `riverBias`, `braidFactor`, `shape` (was `complexityFactor`, fixed 13×12).
- `GameViewModel.kt` — `maze` flow is now `Maze?`; passes `shape`/knobs to the generator; Classic pinned to an easy tier (`riverBias 0.70`, `braidFactor 0.12`) so it is no longer harder than early Adventure.

### Testing

- **New** `app/src/test/java/.../MazeEngineTest.kt` (7 tests, all passing via `:app:testDebugUnitTest`):
  - Square, all silhouettes, Circle and Diamond mazes are fully connected & solvable.
  - Concentric mazes reach the centre goal from an outer-ring entrance.
  - Braiding reduces dead ends; higher river bias lengthens the solution path.
  - Seeded generation is deterministic.
  - Polar rings subdivide outward correctly.

**Files changed:**
- `engine/graph/Graph.kt` *(new)*
- `engine/topology/OrthogonalTopology.kt` *(new)*
- `engine/topology/PolarTopology.kt` *(new)*
- `engine/MazeGenerator.kt` *(rewritten as topology dispatcher)*
- `data/MazeShape.kt` *(rewritten as sealed hierarchy)*
- `data/ShapeMasks.kt` *(new)*
- `data/Maze.kt` *(new)*
- `data/PolarMazeData.kt` *(new)*
- `data/MazeData.kt` *(implements `Maze`; default shape `Square`)*
- `data/AdventureLevels.kt` *(50-level model rebalance)*
- `PolarMazeCanvas.kt` *(new)*
- `MazeCanvas.kt` *(active-mask guard)*
- `Screens.kt` *(canvas selection by topology)*
- `viewmodel/GameViewModel.kt` *(Maze flow, shape/knobs, Classic pin)*
- `app/src/test/java/com/shaulakelo/mazemob/MazeEngineTest.kt` *(new)*
- `DOCUMENTATION.md`, `CHANGELOG.md`

---

## [2026-07-06] — Ignore Android Studio `.idea` directory

### Change
Replaced partial `.idea` path ignores with a single `.idea/` entry in `.gitignore` and removed previously tracked IDE config files from the repository. Local Android Studio settings remain on disk but are no longer versioned.

**Files changed:**
- `.gitignore`
- `.idea/` *(removed from git tracking)*

---

## [2026-07-06] — Session 5: AdMob Interstitial Ads + UMP Privacy Consent

> **Branch:** `ads-feature`

### Overview

Integrated Google AdMob full-screen interstitial ads between every level completion, plus Google User Messaging Platform (UMP) for GDPR (EEA/UK) and US state privacy consent. Ads show when the user taps **Next →** in the win dialog (Classic and Adventure). If no ad is loaded, gameplay proceeds without blocking.

### Ad configuration

| Setting | Value |
|---------|-------|
| Ad network | Google AdMob |
| Format | Interstitial |
| Trigger | WinDialog **Next →** after every level solve |
| Frequency | Every level (no cap) |
| Production App ID | `ca-app-pub-5747363774831713~5130602397` |
| Production interstitial unit | `ca-app-pub-5747363774831713/4735850721` |
| Debug IDs | Google official test IDs (auto in debug builds) |

### Code changes

#### New: `ads/ConsentManager.kt`
- `gatherConsent()` — requests UMP consent info on launch; shows GDPR/US initial consent form when required
- `isPrivacyOptionsRequired()` — checks if in-app privacy options entry point is needed
- `showPrivacyOptionsForm()` — opens privacy options form from Settings

#### New: `ads/InterstitialAdManager.kt`
- Preloads interstitial after `MobileAds.initialize()`
- `showIfReady(activity, onComplete)` — shows ad or proceeds immediately if not cached
- Reloads next ad after dismiss or show failure (fail-open design)

#### Updated: `MainActivity.kt`
- Creates `InterstitialAdManager` and passes it to `MazeApp`
- Initialization order: UI → `ConsentManager.gatherConsent()` → `MobileAds.initialize()` → `loadAd()`

#### Updated: `Screens.kt`
- `GameScreen` accepts `adManager` parameter; hooks WinDialog **Next →** to `showIfReady()`
- New `SettingsDialog` composable with **Privacy choices** button (UMP privacy options entry point)
- Settings dialog wired on HomeScreen and GameScreen
- Fixed HomeScreen settings icon alignment (top-right, was incorrectly centered)

#### Build & manifest
- `gradle/libs.versions.toml` — added `play-services-ads` (24.4.0) and `user-messaging-platform` (3.2.0)
- `app/build.gradle.kts` — ad dependencies, `buildConfig = true`, test IDs in `debug`, production IDs in `release`
- `AndroidManifest.xml` — AdMob App ID via `${admobAppId}` meta-data placeholder

#### Documentation & policy
- **New:** `ADMOB_SETUP.md` — comprehensive AdMob, UMP, Play Console, testing, and troubleshooting guide
- **Updated:** `DOCUMENTATION.md` — Section 15 (Advertising & Monetization), directory structure, architecture diagram, screen details
- **Updated:** `PRIVACY_POLICY.md` — interstitial ads between levels, UMP consent for EEA/UK, Google ad settings opt-out link

### AdMob console setup (external, documented in ADMOB_SETUP.md)

- App registered manually in AdMob (closed testing — not publicly searchable on Play Store)
- Interstitial ad unit created
- European regulations (GDPR) message — configure and publish in Privacy & messaging
- US states message — configure and publish; requires in-app privacy options entry point (implemented in Settings)
- App status "Requires review" is expected during closed testing

### Play Console (already configured)

- Privacy policy URL
- Ads declaration (contains ads)
- Data safety form updated for AdMob

### Testing notes

- **Debug (Android Studio Run):** Uses Google test ad IDs automatically; solve maze → tap Next → to see test interstitial
- **Release (signed AAB):** Uses production IDs; register device as AdMob test device before clicking real ads
- New ad units may take up to 1 hour before fill stabilizes

**Files changed:**
- `gradle/libs.versions.toml`
- `app/build.gradle.kts`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/shaulakelo/mazemob/ads/ConsentManager.kt` *(new)*
- `app/src/main/java/com/shaulakelo/mazemob/ads/InterstitialAdManager.kt` *(new)*
- `app/src/main/java/com/shaulakelo/mazemob/MainActivity.kt`
- `app/src/main/java/com/shaulakelo/mazemob/Screens.kt`
- `PRIVACY_POLICY.md`
- `ADMOB_SETUP.md` *(new)*
- `DOCUMENTATION.md`
- `CHANGELOG.md`

---

## [2026-06-26] — Session 4: Maze Padding / Spacing to the Sides

### Problem Identified
The maze grid filled the entire available screen width and height, causing its outer walls to touch the left and right edges of the phone display, making the layout feel cramped.

### Fix
Added 16.dp of horizontal and vertical padding to the `MazeCanvas` modifier in `GameScreen` (inside `Screens.kt`). This naturally shrinks the drawing area and adds clean margins to all sides of the maze, keeping it visually detached from both the screen borders and top/bottom HUD bars. The sizing and touch coordinate scaling of the custom Canvas view automatically adapts to the padded layout.

**Files changed:**
- `Screens.kt` — updated `MazeCanvas` instance to use `.padding(horizontal = 16.dp, vertical = 16.dp)`

---

## [2026-06-23] — Session 3: True Maze Complexity via Hybrid Algorithm

### Problem Identified
Despite previous changes (Session 2), mazes were still too simple. Investigation revealed:

**Phase 3 (`extendDeadEnds`) was completely non-functional.**

Root cause: After the DFS carver (Phase 1) runs, it visits *every single cell* in the grid. The `walledNeighbours()` helper only returns cells where ALL 4 walls are still intact — i.e., cells that have never been touched. Since DFS touches every cell, `walledNeighbours` always returns an empty list. Phase 3 therefore did zero work in every single maze generation run.

This meant mazes were pure raw DFS output — one long river corridor with almost no branching.

### Root Cause: DFS vs Prim's Structure

| Algorithm | Picks next cell from… | Maze shape |
|---|---|---|
| Pure DFS | Most recent (stack top) | One long river, short stubs |
| Pure Prim's | Any random frontier cell | Bush: many branches, many junctions |
| **Hybrid (new)** | Blend of both via `complexityFactor` | Tunable from corridor to complex |

### Fix: Complete Rewrite of Phase 1 to Hybrid DFS/Prim's

**New algorithm:**
1. Maintain a `frontier` list of in-maze cells that still have unvisited neighbours
2. On each step:
   - With probability `(1 - complexityFactor)` → pick the **last** frontier cell (DFS behaviour: extends deep corridors)
   - With probability `complexityFactor` → pick a **random** frontier cell (Prim's behaviour: opens branches anywhere)
3. Carve to a random unvisited neighbour of the chosen cell
4. Retire cells from the frontier when they have no unvisited neighbours left

**Effect on each mode:**

| Mode | complexityFactor | Behaviour |
|---|---|---|
| Classic | 0.5 | 50% random picks → many junctions, confusing branches |
| Adventure Lvl 1 | 0.10 | 90% DFS → mostly corridor, gentle |
| Adventure Lvl 10 | 0.60 | 60% Prim's → clearly branchy |
| Adventure Lvl 20 | 1.00 | 100% Prim's → maximum complexity |

### Changes
- **Removed:** Phase 3 dead-end extension (was a no-op — `walledNeighbours` always returned empty)
- **Removed:** Phase 4 junction enrichment (was removed in Session 2 — confirms removal)
- **Removed:** `walledNeighbours()` helper (no longer needed)
- **Removed:** `unvisitedNeighbours()` helper (replaced by `getUnvisited()`)
- **Removed:** `weightedPick()` helper (directional bias replaced by frontier selection)
- **Removed:** `java.util.Stack` import (replaced by frontier list)
- **Added:** `getUnvisited(r, c, visited, rows, cols)` — returns unvisited grid neighbours using a separate `visited` boolean array (not `MazeCell.visited`)
- **Rewritten:** `generate()` — uses hybrid frontier algorithm
- **Retained:** Phase 2 (BFS end-cell selection, top 35% most distant)
- **Retained:** `pickEngagingEnd()`, `bfsDist()`, `openBoundaryWall()`, `removeWall()`

**Files changed:**
- `engine/MazeGenerator.kt` — complete rewrite of carving algorithm

---

## [2026-06-23] — Session 2: Maze Variety + Single Solution Path

### Problem 1: All Mazes Looked the Same
The original DFS had a hard-coded **upward + centre-column bias** (`biasMagnitude` up to 3.5×). Every maze rushed to the top row and the exit always appeared on the right side.

**Fix (Phase 1 rewrite):**
- Replaced fixed upward bias with a **randomly chosen primary direction** per generation (`listOf(0,1,2,3).shuffled(rng)`)
- Reduced `biasMagnitude` from 1.5–3.5× to 1.1–1.8×
- Added a secondary direction with a smaller boost
- Spread junction enrichment across the whole maze (was: middle third only)

### Problem 2: Classic Mode Too Simple
Classic mode used `complexityFactor = 0f`, which bypassed both Phase 3 (dead-end extensions) and Phase 4 (junction enrichment).

**Fix:** Changed `complexityFactor` to `0.5f` in `loadClassicMaze()`.

### Problem 3: Multiple Solution Paths
Phase 4 (`addStrategicJunctions`) removed walls between **already-connected cells**, creating loops (multiple solution routes).

**Fix:** Removed Phase 4 entirely. DFS + dead-end extensions maintain a spanning tree (exactly one path between any two cells).

**Files changed:**
- `engine/MazeGenerator.kt` — randomised bias, removed Phase 4
- `viewmodel/GameViewModel.kt` — classic complexityFactor 0f → 0.5f

---

## [2026-06-23] — Session 1: System Bar & Content Padding

### Problem 1: Content Overlapping Status Bar
`enableEdgeToEdge()` makes the app draw behind the system status bar and navigation bar, but no padding was applied to push content clear of them. The maze and HUD were hidden behind the top taskbar.

**Fix:** Added `.systemBarsPadding()` to the root layout modifier of every screen composable in `Screens.kt`:
- `SplashScreen` → `Box.systemBarsPadding()`
- `HomeScreen` → `Box.systemBarsPadding()`
- `AdventureLevelSelectedScreen` → `Column.systemBarsPadding()`
- `AchievementsScreen` → `Column.systemBarsPadding()`
- `GameScreen` → `Column.systemBarsPadding()`

### Problem 2: Status Bar Icons Invisible (White on White)
`enableEdgeToEdge()` defaults to light (white) status bar icons. The game screen uses a cream/white background (`#F5F5F0`), making the clock, battery, and signal icons completely invisible.

**Fix:** Added to `MainActivity.onCreate()`:
```kotlin
WindowCompat.getInsetsController(window, window.decorView).apply {
    isAppearanceLightStatusBars = true      // dark icons on status bar
    isAppearanceLightNavigationBars = true  // dark icons on nav bar
}
```

**Files changed:**
- `Screens.kt` — added `systemBarsPadding()` to all screen roots + import
- `MainActivity.kt` — added `WindowCompat` icon colour setup + imports

---

## How Maze Generation Works (Summary for Reference)

> Superseded 2026-07-07 (Session 6). The DFS/Prim's + `complexityFactor` pipeline
> below was replaced by the topology-agnostic graph engine. Current model:

```
generate(rows, cols, seed?, riverBias, braidFactor, shape) : Maze
│
├── Build a Topology from `shape`
│   ├── Silhouette  → OrthogonalTopology(mask)   ⇒ MazeData
│   └── Concentric  → PolarTopology(ringCount)    ⇒ PolarMazeData
│
├── GrowingTree.carve(topology, bias = riverBias)
│   ├── bias 1.0 → newest frontier node  (Recursive Backtracker, long rivers)
│   └── bias 0.0 → random frontier node  (Prim-like, bushy)
│   └── Result: a spanning tree over the shape's cells
│
├── Braider.braid(topology, fraction = braidFactor)
│   └── opens that fraction of dead ends into loops (multiple routes)
│
└── Place start/end via Distances (BFS)
    ├── Orthogonal: start on lowest boundary row; end = farthest boundary cell
    └── Concentric: goal = centre; entrance = farthest outer-ring cell
```

**Guarantees (unit-tested):** the carved graph is always fully connected (every
maze is solvable), and seeded generation is deterministic. Braiding intentionally
adds loops — `braidFactor` controls how many — so higher tiers have multiple
routes rather than a single wall-followable path.
