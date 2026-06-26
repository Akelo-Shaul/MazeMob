# MazeMob — Changelog

All notable changes to MazeMob are documented here.  
Format: `[Date] — Description · Files Changed`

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

```
generate(rows, cols, seed?, complexityFactor)
│
├── Phase 1: Hybrid DFS/Prim's carving
│   ├── Start: random cell on bottom row (not corner)
│   ├── Maintain frontier list of in-maze cells with unvisited neighbours
│   ├── Each step: pick frontier cell
│   │   ├── (1 - complexityFactor) chance → last cell (DFS, deep corridors)
│   │   └── complexityFactor chance → random cell (Prim's, bushy branches)
│   ├── Carve wall to random unvisited neighbour
│   └── Result: perfect spanning tree (one path between every pair of cells)
│
└── Phase 2: BFS end-cell selection
    ├── BFS from start cell measures actual maze-path distance to all cells
    ├── Candidate exits: non-corner cells on top / left / right edges
    ├── Sort by distance descending
    └── Pick randomly from top 35% → ensures exit is far and varies position
```

**Guarantee:** Exactly one solution path — the spanning tree property is never violated because:
- Phase 1 only connects unvisited cells → no cycles
- Phase 2 only opens a boundary wall → no internal cycles added
