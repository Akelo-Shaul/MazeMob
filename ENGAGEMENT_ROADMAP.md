# MazeMob — Engagement, Retention & Virality Roadmap

> **Living document.** Reference this as we build, tick items off, and edit freely as
> priorities change. Nothing here is built until a phase is chosen to start.
>
> **Status legend:** `[ ]` not started · `[~]` in progress · `[x]` shipped
>
> Last updated: 2026-07-15

---

## 1. Vision & goal

Raise engagement and pull in new players (**growth / virality prioritized**), built
around the owner's economy vision:

- **Classic mode → earns Gems** (utility currency: skip ads, hints, card packs, cosmetics).
- **Adventure mode → awards Collectible Cards**, a **Pokémon-style set** to complete and
  show off (the core long-term + viral hook).

MazeMob already has a strong puzzle core: 50-level Adventure (square / circle / diamond),
random Classic, 12 achievements, per-level best times, interstitial ads. What's missing is
a **daily loop, onboarding, reward economy, game-feel "juice", and any viral surface.**

---

## 2. Research findings (why these bets)

- **Retention is the scoreboard, and it's brutal.** Industry avg ≈ **D1 28% (median ~22%),
  D7 13%, D30 6%**; "good" targets **D1 45%+, D7 20%+, D30 10%+**. ~95% of installs churn
  by D30. Puzzle / board / card are the **best genres for long-term retention** — high
  ceiling if the loop is right.
- **Daily loops are the #1 retention lever.** Daily rewards → **+25–30% D30 DAU**;
  streaks / loss-aversion → **+35% DAU**; multi-layered daily systems → up to **+45% D30**.
- **Onboarding sets the ceiling.** Strong FTUE can lift retention **up to +50%**; D1 caps
  all downstream metrics. Teach one mechanic in <10s, give an early guaranteed win, reward it.
- **Rewarded ads *raise* retention** (watch one in week 1 → ~**3.5–4× D30**; ~53% vs 12–13%)
  — the opposite of interstitials, which can hurt it. Tie rewards to friction moments.
- **Puzzle "addictiveness" = flow + dopamine + immediate feedback + mastery.** Gradual
  "steep-but-fair" curve, frequent small wins, instant feedback.
- **Virality (Wordle model):** a shareable *daily* result plus collectible rare-pull shares
  are the cheapest install drivers for a puzzle / collection game.

Sources in §7.

---

## 3. Current-state gaps

- [~] ~~No daily challenge~~ — **done (P2.1)**. Still missing: **streaks (2.2)** and
  **push return hooks (2.3)**.
- [x] ~~No FTUE~~ — **done (P1.1):** guided tutorial before Home, guaranteed win, 💎10.
- [~] ~~No economy~~ — **partially:** gems earn (Classic 💎+1, daily 💎5, FTUE 💎10) +
  first sink (💎50 → 24h ad-free). Still missing: **cards (3.2)**, shop, rewarded-ad
  sources (3.3).
- [x] ~~No game feel~~ — **done (P0.3):** turn haptics, win chime, confetti.
  *Caveat:* `isMusicMuted` still unused (needs a bundled audio asset).
- [x] ~~No mastery signal~~ — **done (P0.2):** 1–3 stars per level from `targetSeconds` /
  `maxTurns`, shown on the grid and win screen.
- [ ] Monetization = **interstitial on every "Next"** (retention risk — still unfixed, see
  3.4); no rewarded ads (3.3).
- [ ] Achievements stale (say "20 levels", cap at lvl20) and thin.
- [~] ~~No virality~~ — **partially:** public Daily + Adventure **leaderboards (4.3)** now
  exist. Still missing: **share (4.1 / 4.2)**, cards to show off, friends compare.
- [ ] **No analytics at all** (5.17) — nothing built so far is measurable; deliberately
  deferred until the leaderboard is tested.

---

## 4. Roadmap (phased by impact ÷ effort)

> Recommended order: **0 → 1 → 2 → 3 → 4**, with **Analytics (Phase 5.17) pulled forward**
> to run alongside Phase 0 so every later change is measurable. Each phase ships independently.

### Phase 0 — Foundations & game-feel quick wins  ✅ shipped 2026-07-09
- [x] **0.1 Data layer — stars.** Added star persistence to `data/UserPreferences.kt`
  (`getStars` / `updateStars`, keep-best). *Deferred to their consuming phases to avoid
  dead code:* `gems` (P3), `streakCount` / `lastDailyPlayedDate` (P2), owned-card map (P3),
  `interstitialsSinceLastAd` (P3).
- [x] **0.2 Star ratings (mastery).** New pure `data/StarRating.kt` (3★ = beat time &
  turns, 2★ = one, 1★ = solved) with unit tests. Computed + persisted in
  `GameViewModel.onMazeSolved()` (`lastStars` StateFlow); shown as an animated pop in
  `WinDialog` and as a compact ★★★ row on each `AdventureLevelCell`.
- [x] **0.3 Game-feel / juice.** New `feedback/GameFeedback.kt` — haptics on turn, and a
  win chime (system `ToneGenerator`, **asset-free**, gated by the existing sound-mute
  pref) + success vibration; wired via `GameViewModel` (`incrementTurnCount`,
  `onMazeSolved`). New `Confetti.kt` one-shot burst over `GameScreen` on win. Added
  `VIBRATE` permission. *Deferred:* looping background music (needs a bundled audio
  asset) — `isMusicMuted` stays unused until then.

### Phase 1 — First-time experience (D1 ceiling)  ✅ built (⏳ not device-verified)
- [x] **1.1 Interactive onboarding.** A guided FTUE tutorial that runs **once, right
  after Splash and before Home** (the Adventure/Classic menu) — not as Adventure level 1.
  Tiny fixed square maze, coaching text teaches drag-to-trace, guaranteed early win, then
  **starter gems** (💎10) awarded and shown in a reward panel. Skippable (marks
  never-again, no reward). Gated by `UserPreferences.hasSeenOnboarding`. New
  `Onboarding.kt` composable + `onboarding` nav route in `MainActivity`.
  *Gems economy pulled forward here:* `UserPreferences.gems` + `GameViewModel.gems`
  StateFlow + a 💎 counter on the Home bar and in-game top bar. **First card pull deferred
  to Phase 3** (no card model yet).
- [x] **Gem earning + first sink (early slices of P3.1 / P3.4).** Classic solve now pays
  **💎+1** (`CLASSIC_REWARD_GEMS`), shown in the win dialog. First gem **sink**: spend
  **💎50** in Settings to turn off interstitial ads for **24h** (`AD_FREE_COST` /
  `AD_FREE_DURATION_HOURS`, stored as `UserPreferences.adsFreeUntil`; the win-flow
  interstitial is skipped while active, and the window can be extended). Full card economy
  and rewarded-ad gem sources still Phase 3.

### Phase 2 — Daily loop + return hooks (D30 lever + viral surface)
- [x] **2.1 Daily Challenge.** ✅ One deterministic maze per date via
  `MazeGenerator.generate(seed = yyyyMMdd)`; shape rotates by day (square/circle/diamond).
  **Single scored attempt** — the first completion of the day locks in stars (`StarRating`
  with daily thresholds `DAILY_TARGET_SECONDS` 120 / `DAILY_MAX_TURNS` 45) + time and pays
  **💎5** (`DAILY_REWARD_GEMS`); re-entering the same day shows the result, not a new maze.
  New `DailyChallenge.kt` (reuses the maze canvases), `daily` nav route, Home entry showing
  done/not-done. Persisted as `dailyCompletedDate` / `dailyStars` / `dailyTimeSeconds`.
  *Targets are hidden during play (stars revealed at the end) — deliberate "mystery".*
  *The old post-completion result card was **removed** in favour of the daily leaderboard
  (see 4.3), whose highlighted own-row is the result readout.*
- [ ] **2.2 Streaks w/ loss aversion.** Consecutive daily days; flame counter; milestone
  rewards (gems + **guaranteed rare card** at 7 / 30). Store in prefs.
- [ ] **2.3 Return hooks (push).** Local notifications via WorkManager: "streak about to
  break" + "new daily challenge". New `notifications/` module + POST_NOTIFICATIONS perm.

### Phase 3 — Economy: Gems (Classic) + Collectible Cards (Adventure)  *(owner's vision)*
- [ ] **3.1 Gems (soft currency).** Earned in Classic per solve (scaled by speed /
  no-mistakes) + daily + achievements + streak milestones + rewarded ads. Awarded centrally
  in `GameViewModel.onMazeSolved()`. HUD gem counter. **Sinks:** skip/suppress interstitial
  ("Spend N gems to skip ad"), hints, card packs, cosmetics.
- [ ] **3.2 Collectible Cards — the Pokémon meta.** Themed set with rarities
  (Common/Rare/Epic/Legendary). Earn a **pack on level completion**, **guaranteed rare on
  tier/milestone clears and 3★**, packs buyable with gems. **Collection screen** (owned vs
  locked-silhouette, rarity colors, set-completion %). **Dupe protection** → shards/gems.
  New `data/Cards.kt` (catalog + drop tables), `CardRepository`, `CollectionScreen`,
  pack-open reveal animation.
- [ ] **3.3 Rewarded ads.** New `ads/RewardedAdManager` (AdMob rewarded): watch → gems /
  hint (briefly reveal solution path) / bonus card pack. Tie to friction (missed target /
  stuck) and to pack-opening.
- [ ] **3.4 Interstitial hygiene.** Stop interstitial-on-every-level — cap/space it (e.g.
  every 3rd level or time-gated) via `InterstitialAdManager`; let gems skip it.

### Phase 4 — Virality & social  *(primary audience: growth)*
- [ ] **4.1 Shareable daily result (Wordle model).** Share image/text: date, time, stars,
  streak, path thumbnail/emoji, + Play Store link. One-tap Android share sheet.
- [ ] **4.2 Shareable card pulls & collection.** "I pulled a ⭐Legendary!" share card and
  "collection X% complete" flex.
- [x] **4.3 Public leaderboards.** ✅ **Decision: Firebase (Firestore + anonymous auth)
  instead of the Play Games Services path originally sketched here** — PGS would have meant
  Play Console config + Google's own off-brand UI, whereas Firestore gives full control of
  an on-brand in-app board and reuses infrastructure we'd want for Analytics (5.17) anyway.
  Two boards, both world-readable:
  - **Daily** — `dailyScores/{yyyyMMdd}/entries/{uid}`, ranked by fastest time (single-field
    sort, no index needed). **Lives inside the Daily Challenge screen**, shown once the day's
    maze is done (fresh win or a later visit); the player's own highlighted row *is* their
    result readout — this replaced the old result card.
  - **Adventure** — `adventureScores/{uid}`, ranked by levels completed → total stars →
    fastest total time. Reached from the Home **Leaderboard** entry. *Needs a 3-field
    composite index (see `FIREBASE_SETUP.md`).*
  - **Identity:** anonymous auth uid (stable per install, no login; **lost on uninstall**).
    Nickname auto-assigned `userNNNN`, editable in Settings, **publicly visible**.
  - New `leaderboard/` package (`LeaderboardRepository`, models), `Leaderboard.kt`.
    Repository is lazy + every call wrapped, so unconfigured/offline Firebase degrades to an
    error row and never breaks gameplay. Added `INTERNET` / `ACCESS_NETWORK_STATE`.
  - Supporting: per-level **best turns** now tracked (`getBestTurns` / `updateBestTurns`) to
    feed the Adventure turn total.
  - ⏳ **Not yet verified on a device** — leaderboard testing is the next action.
- [ ] **4.3b Anti-cheat / server-side validation.** *(New — known gap.)* Scores are
  **client-submitted**: the security rules enforce "only your own row, well-formed values"
  but **cannot prove a submitted time is genuine**. A modified client can post a fake score.
  Real validation needs **Cloud Functions** (Blaze/paid). Acceptable at launch; revisit if
  the boards get griefed. Cheap interim mitigations: sanity-clamp implausible times in the
  rules, and a way to report/remove a row.
- [ ] **4.3c Leaderboard polish.** *(New — deferred from 4.3.)* Friends compare; all-time /
  weekly boards; pagination beyond the top 50 (`PAGE_SIZE`); "your rank" when outside the
  top 50; nickname profanity filtering (names are public and currently unmoderated).
- [ ] **4.4** *(Later)* referral rewards (gems for invites); card gifting / trading.

### Phase 5 — Difficulty & retention polish (flow) + measurement
- [ ] **5.16 Adaptive help.** After N failures on a level, offer a hint (rewarded ad or
  gems) to keep challenge ≈ skill (flow) and prevent rage-quit churn.
- [ ] **5.17 Analytics + AdMob↔Firebase link (pull forward).** *(Expanded after the
  monetization discussion; **explicitly deferred — leaderboard testing comes first**.)*
  Firebase Analytics: FTUE completion, D1/D7/D30, per-level attempts & quit points, solve
  times, daily participation, ad views, gem economy flow. Find difficulty spikes; A/B where
  possible. Work needed:
  - Add the **`firebase-analytics` dependency** (not present — the project currently pulls
    only Firestore + Auth) and a thin `analytics/` wrapper.
  - **Instrument custom events** — nothing about *our game* is automatic: FTUE complete,
    level solve/quit, daily play, gem earn/spend, **ad-free purchase**, ad view.
  - **Console-side (owner, not code): link AdMob ↔ Firebase** (AdMob → Settings → Linked
    services). This is what yields `ad_impression` **impression-level revenue** and AdMob
    **user metrics** (ARPU / ARPDAU / retention cohorts / LTV).
  - ⚠️ **Prerequisite: Google Analytics must be enabled on the Firebase project.** It was
    skipped during leaderboard setup (it isn't needed for Firestore) — check Firebase →
    Project settings → **Integrations**, and enable it before expecting any reporting.
  - **Known limits (set expectations):** reporting is **aggregate + pseudonymous** — the
    console never shows "user X did Y"; per-user analysis needs **BigQuery export** (free
    tier is ample here) keyed on `user_pseudo_id`. Geography is **country-level**. The
    existing **UMP consent** flow means EEA users who decline yield limited/no data.
  - **Specifically measure:** whether the **💎50 ad-free sink** (which deliberately removes
    ad revenue) cannibalizes earnings or pays for itself in retention; and whether capping
    interstitials (3.4) nets out ahead.
- [ ] **5.18 Refresh achievements.** Scale to 50 levels + add gem/card/streak/daily/share
  achievements in `data/Achievements.kt`.
- [ ] **5.19 Housekeeping / known issues.** *(New — small gaps noticed while building.)*
  - The `GameViewModel` timer keeps running after leaving a game via Home/back (only
    `generateMaze` stops it). Harmless today, but it should stop on exit.
  - `isMusicMuted` is still wired to nothing (background music needs a bundled asset).
  - `SettingsDialog` has a pre-existing "condition is always true" warning
    (`showPrivacyChoices && activity != null`).

---

## 5. Technical anchors (reuse existing code)

- `engine/MazeGenerator.kt` — `generate(seed=…)` already deterministic → daily challenge by
  date seed; no engine change needed.
- `data/AdventureLevels.kt` — `targetSeconds` / `maxTurns` already exist → drive star logic.
- `viewmodel/GameViewModel.kt` — `onMazeSolved()` is the single hook to award gems / cards /
  stars / streak / achievements and trigger juice.
- `data/UserPreferences.kt` — extend for new persistent state (migrate to DataStore only if
  it grows).
- `ads/InterstitialAdManager.kt` — add spacing/cap; add sibling `RewardedAdManager`.
  *(The ad-free window is currently gated at the call site in `GameScreen`, not inside the
  manager.)*
- `Screens.kt` / `MainActivity.kt` — new routes/screens (Onboarding, Daily, Collection,
  Shop), HUD gem counter, WinDialog stars/confetti/card-reward/share.
- Sound/music mute prefs exist but are unused → new `SoundManager` wires them up.

**Already built (reuse these):** `Onboarding.kt` (FTUE), `DailyChallenge.kt` (daily +
embedded daily board), `Leaderboard.kt` + `leaderboard/` (`LeaderboardRepository`, models),
`data/StarRating.kt`, `feedback/GameFeedback.kt`, `Confetti.kt`, `DragMath.kt`,
`MazeMarkers.kt`, `DoubleBackHandler.kt` (two-press back gate, no UI).
**Firebase is wired** (Firestore + anonymous auth, `google-services.json` committed) — see
**`FIREBASE_SETUP.md`** for console setup, security rules and the Adventure composite index.

**New modules still to add:** `audio/SoundManager`, `ads/RewardedAdManager`, `data/Cards.kt` +
`CardRepository`, `notifications/` (WorkManager), `analytics/` (Firebase Analytics — the
dependency isn't added yet), and Compose screens for Collection / Shop.

---

## 6. Verification (per phase)

- **Unit tests** (headless, extend the `MazeEngineTest` pattern): daily seed stable per date
  & rotates shape; star thresholds; gem awards; card drop-table probabilities & dupe
  conversion; streak increment/break across date boundaries.
- **Build:** `./gradlew :app:assembleDebug` and `./gradlew :app:testDebugUnitTest`.
- **Manual (device):** FTUE → early win + starter rewards; Classic solve → gems + HUD;
  Adventure clear → stars + card pack reveal; open Collection; Daily → streak + notification
  scheduled; rewarded-ad hint path; share sheet produces valid image; interstitials spaced.
- **Analytics smoke-check:** FTUE-complete, level-solve, daily-play, ad-view, and gem/card
  events fire in Firebase DebugView.

### 6a. Leaderboard test plan  ⬅ **next action** (nothing below is verified yet)

Prereqs in `FIREBASE_SETUP.md`: rules **published**, **Anonymous Auth enabled**,
`app/google-services.json` in place (done — build is green).

1. **Daily submit → board.** Play today's daily to completion → the result card is gone;
   today's board appears with **your own row highlighted green** (name / time / turns / ★).
   Confirm the row is present immediately (submit is sequenced before the refresh).
2. **Re-entry.** Home → Daily again → board shows straight away, no new maze, no re-score,
   gems unchanged (single scored attempt).
3. **Firestore console.** `dailyScores/{today}/entries/{uid}` exists with the right fields.
4. **Adventure board.** Complete an Adventure level → Home → Leaderboard. **Expect an error
   first run** → check **Logcat for the composite-index URL**, click it, wait for the index
   to build, retry → ranks appear.
5. **Nickname.** Settings → change name → Save → reopen a board; the new name shows on your
   existing rows (`updateNickname` patches both).
6. **Degrade safely.** Airplane mode → boards show the error state, **gameplay unaffected**
   (no crash) — the whole point of the lazy/wrapped repository.
7. **Multi-user.** A second device/emulator (fresh install = new anon uid) should appear as a
   separate row and rank correctly against the first.
8. **Auth check.** If submits silently fail, the usual cause is **Anonymous Auth not
   enabled**.

---

## 7. Sources

- Mistplay — https://business.mistplay.com/resources/mobile-game-retention-benchmarks
- Business of Apps — https://www.businessofapps.com/data/mobile-game-retention-rates/
- AppAgent — https://appagent.com/blog/mobile-game-retention-benchmarks/
- GameAnalytics 2025 — https://gamedevreports.substack.com/p/gameanalytics-mobile-gaming-benchmarks
- Kite Metric (rewards) — https://kitemetric.com/blogs/master-mobile-game-rewards-boost-engagement-with-advanced-strategies
- StriveCloud (gamification) — https://www.strivecloud.io/blog/10-ways-to-drive-engagement
- DesignTheGame (daily rewards/streaks) — https://www.designthegame.com/learning/tutorial/daily-rewards-streaks-battle-passes-player-retention
- Keewano (FTUE) — https://keewano.com/blog/first-time-user-experience-ftue-mobile-games/
- Udonis (FTUE + rewarded) — https://www.blog.udonis.co/mobile-marketing/mobile-games/first-time-user-experience
- Chartboost (rewarded video) — https://www.chartboost.com/resources/blog/exploring-rewarded-videos-a-comparative-analysis-of-hypercasual-games-and-other-genres/
- MAF (rewarded ads 2026) — https://maf.ad/en/blog/rewarded-ads-stats/
- fools-errand (puzzle psychology) — https://www.fools-errand.com/2024/06/03/the-psychology-behind-puzzle-game-addiction/
- weareaffective (addictive vs boring) — https://weareaffective.com/learning-centre/what-makes-some-mobile-games-addictive-and-others-boring

---

## 8. Change log / notes

- 2026-07-08 — Initial roadmap created from engagement research + owner economy vision
  (gems from Classic, Pokémon-style collectible cards from Adventure; growth/virality focus).
- 2026-07-09 — **Phase 0 shipped:** star ratings (persist + compute + grid/win display,
  unit-tested), game-feel juice (turn haptics, win chime + vibration, confetti). Gems/cards/
  streak data-layer fields deferred to their consuming phases; background music deferred
  (needs an audio asset).
- 2026-07-09 — **Phase 1.1 in progress:** onboarding tutorial runs once after Splash,
  before Home; teaches drag-to-trace on a tiny fixed maze, grants 💎10 starter gems.
  Gems economy (persist + VM StateFlow + Home/in-game 💎 counter) pulled forward. First
  card pull still deferred to Phase 3.
- 2026-07-09 — **Gem earning + first sink:** Classic solve pays 💎+1; new gem sink in
  Settings spends 💎50 to disable interstitials for 24h (extendable), gating the win-flow
  ad. Fixed the polar/circle maze player-dot detaching from the traced path (trail tip now
  tracks the dot; dot re-syncs on finger-up).
- 2026-07-09 — **Phase 2.1 shipped:** Daily Challenge — deterministic maze per date, shape
  rotates by day, single scored attempt (stars + time), 💎5 first completion of the day.
- 2026-07-14 — **UX:** two back presses now required to exit a game (`DoubleBackHandler`,
  functional only — no toast/dialog by request). Applied to Classic, Adventure and Daily.
- 2026-07-15 — **Phase 4.3 shipped — Firebase leaderboards.** *Decision: Firestore +
  anonymous auth over the Play Games path originally planned* (on-brand in-app UI, full
  control, reuses infra needed for 5.17). Daily board **moved inside the Daily Challenge
  screen** and the post-completion **result card was deleted** — the highlighted own-row is
  now the result readout; the Leaderboard screen is **Adventure-only** (daily tab removed).
  Nicknames auto-assigned `userNNNN`, editable in Settings, publicly visible. Added
  per-level best-turns tracking, `INTERNET` permission, and `FIREBASE_SETUP.md`. Enlarged
  the circle/diamond tracing dot ~20%. **Build green with `google-services.json` (committed
  — public repo; rules are the security boundary). Not yet device-verified → see §6a.**
- 2026-07-15 — **Deferred by decision:** Analytics/AdMob linking (5.17) **not** started —
  leaderboard testing takes priority. Discussion captured in 5.17: AdMob↔Firebase linking
  yields ad revenue + country data but **no game-action data without custom events**, and
  **Google Analytics must be enabled on the Firebase project** (it was skipped at setup).
  New backlog items recorded: **4.3b** anti-cheat/server validation (scores are
  client-submitted and spoofable), **4.3c** leaderboard polish (friends, weekly/all-time,
  pagination, profanity filter), **5.19** housekeeping (VM timer keeps running after exit).
