# MazeMob — Engagement, Retention & Virality Roadmap

> **Living document.** Reference this as we build, tick items off, and edit freely as
> priorities change. Nothing here is built until a phase is chosen to start.
>
> **Status legend:** `[ ]` not started · `[~]` in progress · `[x]` shipped
>
> Last updated: 2026-07-09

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

- [ ] No daily challenge / streak / return hook (push).
- [ ] No FTUE — level 1 is a normal maze; no guided teach or early reward.
- [ ] No economy — no gems, cards, shop, or sinks.
- [ ] No game feel — `UserPreferences` exposes `isSoundMuted` / `isMusicMuted` but **no
  audio is ever played**; no haptics; win screen is a plain dialog.
- [x] ~~No mastery signal~~ — **done (P0.2):** 1–3 stars per level from `targetSeconds` /
  `maxTurns`, shown on the grid and win screen.
- [ ] Monetization = interstitial on every "Next" (retention risk); no rewarded ads.
- [ ] Achievements stale (say "20 levels", cap at lvl20) and thin.
- [ ] No virality — no share, no leaderboard, no collection to show off.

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

### Phase 1 — First-time experience (D1 ceiling)  🚧 in progress
- [~] **1.1 Interactive onboarding.** A guided FTUE tutorial that runs **once, right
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
- [ ] **2.1 Daily Challenge.** One deterministic maze per date — reuse
  `MazeGenerator.generate(seed = yyyymmdd)` (already deterministic), rotate shape by day.
  Single scored attempt (time + turns → stars). New nav route + Home entry.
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
- [ ] **4.3 Daily-challenge leaderboard + friends compare.** Low-effort path = **Google
  Play Games Services** leaderboards (no custom backend).
- [ ] **4.4** *(Later)* referral rewards (gems for invites); card gifting / trading.

### Phase 5 — Difficulty & retention polish (flow) + measurement
- [ ] **5.16 Adaptive help.** After N failures on a level, offer a hint (rewarded ad or
  gems) to keep challenge ≈ skill (flow) and prevent rage-quit churn.
- [ ] **5.17 Analytics (pull forward).** Firebase Analytics: FTUE completion, D1/D7/D30,
  per-level attempts & quit points, solve times, daily participation, ad views, gem/card
  economy flow. Find difficulty spikes; A/B where possible.
- [ ] **5.18 Refresh achievements.** Scale to 50 levels + add gem/card/streak/daily/share
  achievements in `data/Achievements.kt`.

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
- `Screens.kt` / `MainActivity.kt` — new routes/screens (Onboarding, Daily, Collection,
  Shop), HUD gem counter, WinDialog stars/confetti/card-reward/share.
- Sound/music mute prefs exist but are unused → new `SoundManager` wires them up.

**New modules to add:** `audio/SoundManager`, `ads/RewardedAdManager`, `data/Cards.kt` +
`CardRepository`, `notifications/` (WorkManager), `analytics/` (Firebase), and Compose
screens for Onboarding / DailyChallenge / Collection / Shop.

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
