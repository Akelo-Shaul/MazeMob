# Firebase setup — leaderboards

The app builds **only after** `app/google-services.json` exists. Until then every
build fails with:

```
File google-services.json is missing. The Google Services Plugin cannot function without it.
```

Work through the steps below once; nothing here needs repeating per machine except
step 3 (the file itself, if you don't commit it).

---

## 1. Create the Firebase project

1. Go to <https://console.firebase.google.com> and click **Add project**.
2. Name it (e.g. `MazeMob`). Google Analytics is optional — you can disable it;
   the leaderboards don't use it.
3. Wait for provisioning, then **Continue**.

## 2. Register the Android app

1. On the project overview, click the **Android** icon ("Add app").
2. **Android package name** — must match exactly:
   ```
   com.shaulakelo.mazemob
   ```
3. Nickname/debug signing cert are optional — **anonymous auth and Firestore do not
   need the SHA-1**, so you can skip it.
4. Click **Register app**.

## 3. Download `google-services.json`

1. Download the file Firebase offers.
2. Put it at exactly:
   ```
   app/google-services.json
   ```
   (i.e. next to `app/build.gradle.kts`, **not** the repo root.)
3. The Gradle plugin and dependencies are already wired, so **skip** the Gradle
   snippets Firebase shows you and just click through to finish.

> **Committing it?** Google's position is that `google-services.json` holds
> identifiers, not secrets — your real security boundary is the rules in step 6.
> This repo is public, so commit it only if you're comfortable with that; otherwise
> add `app/google-services.json` to `.gitignore` and each machine drops in its own.

## 4. Enable Anonymous Authentication

Every player needs a stable id without a login screen.

1. **Build → Authentication → Get started**.
2. **Sign-in method** tab → **Anonymous** → enable → **Save**.

If you skip this, submitting a score fails and the boards show an error.

## 5. Create the Firestore database

1. **Build → Firestore Database → Create database**.
2. Start in **production mode** (rules come next).
3. Pick a location close to your players — **this cannot be changed later**.

## 6. Security rules

**Firestore → Rules**, replace everything with the following, then **Publish**.
Reads are public (the boards are visible to everyone); each player may only write
their own row.

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {

    // Daily Challenge: dailyScores/{yyyyMMdd}/entries/{uid}
    match /dailyScores/{date}/entries/{uid} {
      allow read: if true;
      allow create, update: if request.auth != null
        && request.auth.uid == uid
        && request.resource.data.uid == uid
        && request.resource.data.name is string
        && request.resource.data.name.size() > 0
        && request.resource.data.name.size() <= 16
        && request.resource.data.timeSeconds is int
        && request.resource.data.timeSeconds >= 0
        && request.resource.data.turns is int
        && request.resource.data.turns >= 0
        && request.resource.data.stars is int
        && request.resource.data.stars >= 0
        && request.resource.data.stars <= 3;
      allow delete: if false;
    }

    // Adventure: adventureScores/{uid}
    match /adventureScores/{uid} {
      allow read: if true;
      allow create, update: if request.auth != null
        && request.auth.uid == uid
        && request.resource.data.uid == uid
        && request.resource.data.name is string
        && request.resource.data.name.size() > 0
        && request.resource.data.name.size() <= 16
        && request.resource.data.levelsCompleted is int
        && request.resource.data.levelsCompleted >= 0
        && request.resource.data.levelsCompleted <= 50
        && request.resource.data.totalStars is int
        && request.resource.data.totalStars >= 0
        && request.resource.data.totalTimeSeconds is int
        && request.resource.data.totalTimeSeconds >= 0;
      allow delete: if false;
    }
  }
}
```

> **Honest limit:** these rules enforce *"only your own row, well-formed values"* —
> they cannot verify a submitted time is genuine. A modified client can still post a
> fake score. Server-side validation would need Cloud Functions (Blaze plan).

## 7. Composite index (Adventure board only)

The Adventure query orders by three fields, which Firestore needs an index for.
The Daily board is a single-field sort and needs nothing.

**Easiest path:** run the app, open the Leaderboard once, and watch Logcat — Firestore
prints a direct "create index" URL. Click it, then **Create**. (Building takes a
minute; until then the Adventure board shows an error.)

**Manual path:** Firestore → **Indexes → Composite → Add index**
- Collection ID: `adventureScores`
- Fields, in this order:
  1. `levelsCompleted` — **Descending**
  2. `totalStars` — **Descending**
  3. `totalTimeSeconds` — **Ascending**
- Query scope: **Collection**

## 8. Build

```
./gradlew :app:assembleDebug
```

---

## Data model

| Path | Written when | Fields |
| --- | --- | --- |
| `dailyScores/{yyyyMMdd}/entries/{uid}` | first daily completion of the day | `uid, name, timeSeconds, turns, stars, completedAt` |
| `adventureScores/{uid}` | every Adventure level completion | `uid, name, levelsCompleted, totalStars, totalTimeSeconds, totalTurns, updatedAt` |

- **Identity:** anonymous auth uid. Uninstalling loses the identity (and the row).
- **Nickname:** auto-assigned `userNNNN` on first use, editable in **Settings**.
  Publicly visible.
- **Daily board** is shown inside the Daily Challenge screen after completing it.
- **Adventure board** is the Leaderboard entry on Home.

## Cost

Spark (free) covers 50k reads / 20k writes per day. This app reads a board only when
one is opened and writes one row per daily + one per Adventure level, so a small
player base sits well inside the free tier.
