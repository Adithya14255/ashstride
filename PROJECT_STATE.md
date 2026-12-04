# Astride - project state (renamed from Ashstride in 0.9.1)

Paste SPEC.md and this file at the start of every new session.

## Done
- **Session 1 (build 0.1.0):** Gradle project, version catalog, ash/ember Compose theme, Room schema (day_entry, xp_event, challenge_week, badge_unlock, inventory, mend_log), one-time seed of 505 days, placeholder streak counter on Home, fixed debug keystore, GitHub Actions workflow producing the APK.
- **Session 2 (build 0.2.0):** pure-Kotlin rules engine in `com.ashstride.app.domain` plus JUnit tests. No UI or database changes; Home still uses the Session 1 `SimpleStreak` and looks identical.
- **Session 3 (build 0.3.0, written; compile errors fixed, CI green, verified on device):** Health Connect sync in `com.ashstride.app.sync`: aggregate-API daily steps + distance, manual entries subtracted, changes token, WorkManager every 30 min, permission flow + rationale screen, Health Connect card on Home. `SimpleStreak` still drives Home. CI unit tests are now a hard gate (continue-on-error removed). 16 new tests in `SyncPlannerTest` (expected total 88).

- **Session 4 (build 0.4.0, compiled, CI green, verified on device):** navigation shell (Home, Streak, Stats, Badges bottom bar), `AppModel` wiring the ledger to `Progress.compute`, drawn flame / step ring / tier emblem, Streak calendar + mend flow, Stats, Badges list, goal selector. `SimpleStreak` removed. 7 new tests in `StatsEngineTest` (expected total 95).

- **Session 5 (build 0.5.0, written, not yet compiled):** new flame art (layered tongue flame, hooked right tail, swaying from the tip, rising embers, glow) shared by the Home hero, app icon, nav icon, badges and profile card; Shrine + weekly challenges (offers stored in `challenge_week.offersJson`, pick locks, rewards paid once, shards -> Menders); 15-minute step buckets from Health Connect for Continuous Run; Journey + `assets/story.json`; Profile (name, generated avatar, titles, equipped emblem, 3-badge showcase, career, profile card export); per-tier emblem shapes; badge art (flame / peaks / star, gold / silver stitched / bronze / prismatic rims); celebrations (level up, flame change, waypoint, trial won); redesigned Home and navigation. DB version 2 with a safe migration. 33 new tests (expected total **128**).

## Verified
- Session 1 build compiles in GitHub Actions and installs on the OnePlus 12. Home shows the seeded history.
- Session 2 build (`0.2.0`) compiles in GitHub Actions, installs on the OnePlus 12, and launches cleanly with the expected baseline on Home.
- Session 2 unit test suite (`testDebugUnitTest`, Gradle 8.9, 2026-11-21): **72/72 tests passed** (`0` failures, `0` errors, `0` skipped) across `BadgeEvaluatorTest` (9), `ChallengeGeneratorTest` (24), `FlameEngineTest` (6), `StreakEngineTest` (15), and `XpLevelTest` (18).
- CI fixes already applied: removed android-actions/setup-android (replaced by an sdkmanager licenses step),
  workflow uses checkout@v5 and setup-java@v5, gradle/libs.versions.toml added by hand.
- Repo: github.com/Adithya14255/ashstride (public).

## To verify after pushing Session 3
- CI green with 88 tests (72 old + 16 `SyncPlannerTest`). Paste red lines into the next session if not. No compiler was available when this was written, so a first-build compile error is possible.
- Install over 0.2.0 (same key, data kept). Home shows the old numbers plus a Health Connect card. Tap Allow access, grant all four, card should say Synced and today's row appears (days loaded 506, steps rise by today's count).

## Expected on first install (0.3.0)
Before granting access: same as 0.2.0 (streak 118, days 505, steps 6,406,335, 4,932 km, Goal 10,000) plus the Health Connect card. After granting: days loaded becomes 506 (today's row, source HEALTH_CONNECT) and total steps grow by today's steps. The streak on Home may read 119 once today passes 10,000 steps (SimpleStreak counts today).

## Session 2 results on the imported history (as of 2026-11-21)
- Streaks: pure 118, total 118, best pure 132, best total 132.
- Mend Jul 25 2026: total 118 -> 251 (pure stays 118). Five mends (Oct 16 2025, Feb 8, Feb 9, Mar 14, Jul 25 2026) -> 427.
- XP: steps 63,417 + streak bonus 18,016 + badges 8,700 = **90,133 XP**.
- **Level 82, Paragon** (304 / 2,093 XP into the level). Landing target was Lv 80-85.
- Badges retroactively earned (11): streak 7 (2025-09-05), 14 (2025-09-12), 30 (2025-11-15), 50 (2025-12-05), 100 (2026-01-24), all Pure; lifetime steps 100k, 250k, 500k, 1M, 2.5M, 5M.
- Flame at 118: Solar, 3 layers.

## Domain API (all in app/src/main/java/com/ashstride/app/domain/)
- `LedgerDay` (+ `DayEntry.toLedgerDay()`, `List<DayEntry>.toLedger()`): UI/DB rows to pure model.
- `StreakEngine`: `timeline`, `summary(days, today)` -> `StreakSummary(pure, total, bestPure, bestTotal, runHasMend, atRisk)`, `checkMend`, `previewMend` -> `MendPreview(check, totalBefore, totalAfter)`, `withMend`, `mendFloor(goal)`, `statusOf`.
- `MenderRules` / `MenderStash`: 3 shards -> 1 Mender, cap 2, `addShards`, `use`.
- `FlameEngine.info(total, runHasMend)` -> `FlameInfo` (stage, `FlameLook`, growth, solarLayers, hueShiftDegrees, hasMendSeam).
- `XpEngine`: `stepsXp`, `streakBonus`, `scaled`, `goalMultiplier`, `dayXp`, `ledgerXp`, `breakdown`.
- `LevelCurve.infoFor(totalXp)` -> `LevelInfo` (level, tier, gems, immortalRank, rankTitle, progress); `Tier`.
- `BadgeEvaluator`: `evaluate(days)`, `newlyEarned(days, unlockedKeys)`; `BadgeVariant` PURE / MENDED / STANDARD, `BadgeKey`.
- `ChallengeGenerator`: `weekStartFor`, `offersFor(weekStart, days, goal, hourlyAvailable)`; `ChallengeProgressEngine.evaluate` and `bestWindow` (continuous run).
- `Progress.compute(days, today, otherXp)` -> `ProgressSnapshot`: one call for everything the Home screen needs.

## Rule decisions made in Session 2 (not spelled out in SPEC.md; change here if you disagree)
- Pure counter resets on a mended day and restarts from natural days; Total keeps counting. Flame seam shows when Total != Pure.
- Today in progress never breaks a streak: if today is not done yet the streak carries from yesterday and is flagged `atRisk`. A date with no ledger row breaks a run like a missed day.
- Mend floor uses that day's own stored goal (goal / 4). Mending is allowed on a past day or today, and only on a day that is below goal, at or above floor, and not already mended.
- Streak bonus = min(20 + 2 x stage, 60), not scaled by goal. Natural days that sit on top of a mend (Pure < Total) pay 60%, rounded down; the mended day itself pays 0 XP.
- Steps XP and challenge XP scale by goal / 10,000 clamped 0.5x-2x using integer maths (rounded down).
- Level curve: level L costs 125 + 24 x L XP up to level 100 (Lv 100 starts at 131,175 XP); every level from 100 costs a flat 2,600 XP, uncapped; Immortal rank changes every 25 levels (Immortal I = 100-124, II = 125-149 ...). Gems on a tier emblem = (level - tier start) / 5, max 4.
- Badge catalog so far: streak milestones 7, 14, 30, 50, 100, 150, 200, 300, 365, 500, 730, 1000 (Pure XP 100, 200, 500, 800, 1,500, 2,000, 2,500, 3,500, 5,000, 6,500, 9,000, 12,000; Mended = 60% rounded) and lifetime step milestones 100k, 250k, 500k, 1M, 2.5M, 5M, 10M (XP 150, 250, 400, 800, 1,500, 2,500, 4,000; variant STANDARD). Challenge badges arrive with Session 5. A Mended badge and a Pure badge for the same milestone can both be earned.
- Weekly cards: week is Saturday-Friday, anchor Saturday 2025-07-05, every 4th week (index % 4 == 3) the Hard card is Legendary. Targets = spec defaults x goal scale x an adaptation factor from the last 8 full weeks (average / 85,000, clamped 0.9-1.15), rounded to 1,000. Card type rotates week by week; Continuous Run is only offered when hourly data exists. Distance target = step target x 0.00075 km.
- Offers are deterministic for the same inputs, so reopening never reshuffles; Session 5 must still store them in `challenge_week.offersJson`.

## Session 3 decisions (not in SPEC.md; change here if you disagree)
- Imported history wins: HC writes only days after the newest IMPORTED day (2026-11-21 onward today), never overwrites an IMPORTED row, never changes a row's goal or mended flag. New rows get the current goal (`SyncPrefs.goal`, default 10,000; no UI to change it yet, Session 7 settings).
- Manual entries: aggregate total minus manual-entry records, attributed to the record's start day. Approximation if a manual record overlaps a real one.
- Token taken before reading. Any deletion re-reads the trailing 30 days (deletions carry no date). Expired token or first run = full window resync. Quiet days still get a 0-step row.
- Permissions requested together: steps, distance, history, background. Only steps + distance are required; history is floored to 30 days if missing; the 30-minute WorkManager job skips unless background permission is granted, and Home syncs on every open.
- Distance: sums HC distance, so a day's km comes from whatever app writes distance.
- Hourly data is not stored yet (needed for Continuous Run in Session 5; ChallengeGenerator gets `hourlyAvailable=false` until then).
- Write-back to Health Connect not built (stays off).

## Session 4 notes (decisions not in SPEC.md)
- Navigation is a plain state-based bottom bar (no navigation library). Profile and Settings screens are not tabs yet (Sessions 5/6).
- Goal selector: tap the goal chip on any screen. Choices 5,000 / 7,500 / 10,000 / 12,500 / 15,000 / 20,000. Applies to today and future days only (`UPDATE day_entry SET goal ... WHERE date >= today`); stored in `SyncPrefs`.
- Mend flow: tap a day on the Streak calendar. Preview ("Total streak 118 -> 251") shows for any mendable day; **Use Mender** is only enabled with at least 1 Mender, which cannot be earned until Session 5 (weekly challenges). So the confirm path cannot be tried on device yet. The transaction (`AppModel.mend`) re-checks all rules, marks the day, writes `mend_log`, updates inventory.
- Home: ring, flame (animated sway), streak Total/Pure/Best, at-risk note, tier emblem + XP bar. Calendar marks: met = ember, mended = gold ring, missed = dark, today = light ring.
- Stats: lifetime, day-of-week average (completed days only), last 12 months, records (best day/week/month, longest walk). Weeks are Saturday-Friday.
- Badges: earned (newest first, Pure gold / Mended silver stitched / Lifetime bronze) and locked with progress. Rims are placeholder art. `badge_unlock` is not written yet (Session 6 notifications need it).
- Seeder now checks for IMPORTED rows instead of any row, so a Health Connect row written first cannot block the seed.
- Expected on first launch after install: Home shows level 82 Paragon (304 / 2,093 XP), streak 118 Solar flame with 3 layers, ring shows today's steps. Streak screen: pure 118, total 118, best 132. Badges: 11 earned.

## Session 5 decisions (not in SPEC.md; change here if you disagree)
- **Navigation:** bottom bar is Home, Streak, Shrine, Journey, Profile (drawn icons, no icon library). Stats and Badges are no longer tabs: open them from Profile (back button works). Home cards for Shrine, Road and Level are tappable shortcuts.
- **Database:** version 2 adds `step_bucket(startMs, steps)`; `MIGRATION_1_2` only creates that table, so history, streaks and XP are untouched. Never use destructive migration.
- **Week lifecycle** (`challenge_week.status`): OPEN (cards shown) -> ACTIVE (picked) -> WON / LOST; a week that ends with no pick is SKIPPED. A complete card wins immediately (reward paid at once, not on Friday); an incomplete one is LOST only once Friday has passed. Settlement runs on every ledger / bucket / date change, in one transaction, and `XpEvent(type="CHALLENGE", ref=challenge id)` is checked first so a reward can never be paid twice.
- **Pick window:** any day of the week (spec: progress counts from Saturday). Side effect: a late pick can lock in a card already satisfied. If you want a cut-off, change `ShrineEngine.PICK_WINDOW_DAYS` (2 = Saturday and Sunday only).
- No retroactive weeks: only the week containing today gets cards, starting with the first launch of 0.5.0. Offers are generated once with the goal and `hourlyAvailable` of that moment and never regenerated. If you open the Shrine before the first Health Connect sync on a fresh install, that week has no Continuous Run card.
- **Hourly data:** every sync re-reads 15-minute buckets for the previous and current challenge weeks (Saturday to now) via `aggregateGroupByDuration`, subtracts manual-entry records from the bucket they start in, and prunes buckets older than 14 days before the previous week. Imported history stays daily-only. Continuous Run uses a window shorter than the target (60 min = four buckets), so it is accurate to about 15 minutes.
- **Rewards:** challenge XP goes in `xp_event`, so it flows through the existing level maths. Shards use `MenderRules.addShards` (3 -> 1 Mender, cap 2). Challenge badges are not stored in `badge_unlock`; the Badges list builds them from WON weeks (`BadgeCatalog`). `badge_unlock` is still unwritten (Session 6 notifications will need it).
- **Journey:** `assets/story.json`, route 12,000 km, 7 chapters, 24 waypoints, one shrine scene per chapter. Imported 4,932 km = 41%, in The Glass Hills, 13 waypoints passed, next "The Glass Overlook" in 218 km. Lore is placeholder; edit the JSON freely (a unit test checks it stays consistent). Distance walked = sum of ledger km.
- **Profile:** prefs in a second DataStore (`ui_state`): name, worn title, equipped badge, showcase, plus "seen" markers. Titles are computed (`TitleEngine`, 21 titles). Export writes a PNG to Pictures/Astride via MediaStore (no permission needed on API 29+).
- **Celebrations:** compared against "seen" markers. The first launch of 0.5.0 records the current level, flame stage, waypoint count and time silently, so your existing history does not replay. After that: level increase, flame stage increase, a new waypoint, a won trial. Queued, shown one at a time.
- Flame geometry lives in `FlameShapes` (unit coordinates; the app icon vector uses the same numbers).

## Expected on first install (0.5.0, installed over 0.4.0)
- Opens straight to the new Home: Solar flame still 118 days, Pure 118, Best 132; ring shows today's steps; week strip; Shrine card says "Three sealed cards wait"; Road card says "218 km to The Glass Overlook"; level 82 Paragon (304 / 2,093 XP).
- No celebration pop-ups on first launch.
- Shrine: week of 21 Nov - 27 Nov with three cards (Easy, Medium, Hard). Pick one; it locks. Mender stash 0/3 shards, 0/2 Menders.
- Journey: 4,932 km, 41%, Chapter "The Glass Hills".
- Profile: Wanderer name, Paragon Lv 82, 14 titles earned, 11 badges.
- CI: 128 tests green (95 + 33). Paste red lines into the next session if not; no compiler was available, so a first-build compile error is possible.

## Session 6 (0.6.0)
Changes (UNVERIFIED until the first CI run: this session was written without a compiler. If the build fails, paste the first error and it is a one-line fix):
- **Quest balance fix.** Old Easy weekly 80k cleared 81% of your past weeks but Medium "5 days at goal" 90%, so Easy was harder. New targets in `ChallengeGenerator` (see SPEC 7), calibrated on the 72 imported weeks to roughly Easy 90%+, Medium ~65%, Hard ~30%, Legendary ~10% for every card type. `GENERATOR_VERSION = 2`: an OPEN (unpicked) current week is regenerated once on first launch; picked weeks are never touched. `ChallengeOdds` replays a card over the last 26 weeks and the Shrine shows "Cleared in N% of your recent weeks". `tiersGetHarderOnTheImportedHistoryWhateverTheCardType` guards the ordering from 2026-01 onward (the first weeks of history are lower than the 0.9 adaptation floor can follow). Distance now uses 0.00077 km/step, the real ratio of your data.
- **Flame redesign** (`FlameShapes`, `FlameView`): slim S-curve body with a sweeping tip, up to three side tongues (scaled and mirrored copies), nested layers, flowing energy streaks, neon edge, pulsing halo, embers with sparkles, rotating Solar corona. New launcher icon generated from the same geometry.
- **Profile card** (`ProfileCard.kt`): gilded trading card with a live flame, rainbow foil, sheen and sparkles that follow a finger resting on the card (idle sway otherwise); foil strength rises with tier, Immortal gets a prismatic border. Shows streak (pure/best), journey %, steps/km, trials, Menders, XP bar, showcase badges, goal. PNG export uses the same painter.
- **Contrast**: lighter surfaces, `Smoke`/`Dim` text colours (all at least 4.5:1), `Cinder` is strokes only, `EmberLight` for orange text, larger small type, M3 surfaceContainer roles set so dialogs match.
- **Notifications** (`NotificationRules` pure and tested, `NotificationEngine`, `ReminderWorker` every 15 min plus after each sync): streak at risk (once per evening), shrine open (Saturday), milestones (writes `badge_unlock`; first run backfills silently), quiet hours. Needs the notification permission (Settings has the button).
- **Widget**: `AshWidgetProvider` on RemoteViews, not Glance. Reason: no compiler available, RemoteViews adds no dependency and no version risk. The ring and flame are drawn into a bitmap with the app's own flame painter.
- **Settings** (Profile > Settings): goal, alert times, quiet hours, widget help, JSON backup/restore, CSV export/import (safety copy kept in app storage before any overwrite), OxygenOS background-sync guide. Health Connect write-back stays off by design (double counting); no toggle was built.

Known quirks carried over: picking a card late in the week can lock in progress already made (a Weekend card picked on Monday).

## Session 7 (design pass 1: flame and card only; UNVERIFIED, written without a compiler)
- **Flame is now ten crystal tiers** from the concept art (`FlameShapes` = five traced shards with facets, `CrystalFlame.kt` = drawing, `FlameView.kt` = palettes and names). Domain untouched (`FlameEngine`, 128 tests unchanged). UI mapping in `flameStyle()`: tier = stage / 2, so a new tier every 10 days (X from day 90), inside a tier a visible step every 5 days (`heat`) and daily growth. Tiers: I Dull Spark, II Kindled Ember, III Ignited Flame, IV White Heat, V Cobalt Blaze, VI Wildfire, VII Shadowfire, VIII Dragonfire, IX Celestial Flame, X Eternal Singularity. From 100 days: extra orbit rings and rays (old Solar layers); from 200: hue cycle. "Solar flame" name retired.
- Animations: shards drift/tilt out of step, facet shimmer, sweeping glint, pulsing glow, rising embers, per-tier ornaments (wisps, lightning, thorn ring, smoke, crystals, claws, wings, halo, crown, orbit rings).
- **Card** redone after the concept sheet: `drawCardFace` (gilded chamfered frame, name plate, rank ribbon with stars = gems+1, arched window with live flame, flame plate, flavour, worn title) and `drawStatPanel` (banner + Streak / Road / Steps / Trials / EXP rows, showcase medallions, footer). Profile shows card then panel. Export PNG is a 2048x1152 sheet with both side by side.
- Small icons (nav, badges, avatar, journey, mender slot, launcher, status) use the crystal silhouette.
- Design tokens live in `ui/theme/Gilt.kt`.
- **Whole-app theme (same session, second request):** old colour names in `Color.kt` now point at the gilded night palette (page/cards/text), Material primary is gold, `Panel`, header chips, `SectionTitle`, `SoftBar`, Shrine cards and the Health Connect card use `ChamferShape` + `giltBorder`, screens get a gold divider under the title (`GiltDivider`), nav bar has a gold top line and gold selection, widget, launcher background and window background match. Ember stays as the progress/met accent. Not done: dialogs and buttons keep Material's rounded shapes.

## Session 8 (0.7.0: tier maps, showcase, great feats, shard rewards, primary source; UNVERIFIED, written without a compiler)
- Primary source: steps and distance are read from ONE app only (Settings > Health Connect > Choose primary source). Auto = the app with the most steps in the last 14 days, remembered. Changing it drops the changes token so recent days are re-read. If the source writes no distance, km is estimated at 0.00077 km/step (SyncPlanner.kmOrEstimate).
- Tier map (new sub screen, SubScreen.TIERS): "Flame" and "Rank" tabs, highest tier on top, opens scrolled to your tier. Entry points: tap the flame (showcase > Tier map), "Flame tiers >" and "Rank map >" on Home, Profile > Tier map.
- Flame showcase: tapping the flame on Home or Shrine opens a full-screen showcase (rays, light rings, drifting embers, tap-burst), with the tier description and progress.
- Week is now MONDAY to SUNDAY midnight (ChallengeGenerator.WEEK_CUTOVER = 2026-11-30). Older weeks keep their Saturday-to-Friday shape. The week running at the switch (Sat 21 Nov) is stretched to end Sun 29 Nov (a 9-day bridge week) so there is no 2-day gap. weekStartFor/weekEndFor/weekendDays are the single source of truth; the weekend (Weekend Pilgrim) is the Saturday and Sunday inside the week. The shrine notification fires on the first day of a week (Monday). Shrine label reads "Mon 30 Nov > Sun 6 Dec".
- Great feats (domain/Feats.kt): 3 ladders x 4 rungs (day steps 20k/30k/40k/50k, day km 15/15mi/35/marathon, week steps 100k/120k/140k/170k). Ledger-derived, so history counts. Badge kind FEAT. First time pays full honor (10/25/60/150); repeats halve each time, floor = 1/5 of full. Only the highest rung of a day pays a repeat.
- Honor: 100 honor = 1 shard at the shrine, max 2 per challenge week (Monday to Sunday from 30 Nov 2026). Spends are stored as xp_event rows type HONOR_REDEEM (amount 0, ref = cost), so backups carry them.
- Shard rewards (domain/Rewards.kt): pure streak 100/200 = 1, 365/500 = 2, 730/1000 = 3 (mended pays half, rounded down); lifetime steps 2.5M = 1, 5M = 2, 10M = 3; road distance 2200 = 1, 3800 = 1, 5000 = 3 (a Mender), 7600 = 2, 9800 = 2, 11400 = 3, 12000 = 3. Paid once each (xp_event type SHARD_REWARD, ref = reward id). Rewards already earned are PAID ONCE as a backlog (RewardRules.PAY_BACKLOG = true; reward claims use xp_event type SHARD_REWARD_V2). Menders cap at 2, extra shards wait behind the cap. Great feats are ledger-derived, so every past feat and its honor is already registered.
- Flavour line "The flame learned thy name long ago." is now "The fire follows wherever you lead." (ProfileCard.kt).
- Tests added: FeatEngineTest, RewardRulesTest, one SyncPlannerTest case.
- To verify on device: Settings source picker lists your apps; Home steps equal the primary app's number; Tier map scrolls to your tier; showcase opens from the flame; Shrine shows Great feats panel with your retroactive honor; Badges shows feats earned and locked.

## Session 8b (0.7.2: test fixes, Singularity colour stages, card export flame)
- Test report: 4 failures, all caused by the Monday week and the 9-day bridge week (old Sat 21 Nov week now ends Sun 29 Nov). Fixed the tests; ShrineEngine.daysLeft before the week starts now returns the week length. Legendary test now picks a real Monday-week start.
- Eternal Singularity colour stages (FlameEngine.singularityStageIndex): Golden White 90-99, Solar 100-199, then six colours of 20 days from day 200 (Crimson, Amber, Emerald, Azure, Sapphire, Orchid), repeating every 120 days from day 320. hueShiftDegrees is now stepped (0/60/120/180/240/300), not continuous. SingularityStrip shows the stages in the showcase and on the Tier X row of the tier map.
- The gold dashed line through the flame is the mend seam (streak was repaired with a Mender). The showcase now says so.
- Card export fix: drawCardFace used inset() from the scope size, which in the export sheet is the whole sheet, so the flame was drawn off the card. It now insets from the card's own box.

## Session 8c (0.7.3: distance source fix, great-feat celebration)
- Bug: the primary-source filter was applied to distance as well as steps. If the step app writes no distance (or another app does), distance read as 0 and fell back to steps x 0.00077, so distance goals and the road lagged. Distance now has its own source (HealthSync.resolveDistanceOrigins): the primary source if it writes at least 60% of the top distance writer's km over 14 days, else the top distance writer, else no filter + estimate. One source only, never added. Recomputed once a day; a change of source forces one full re-read of Health Connect days. Settings shows "Distance: from X / estimated from steps".
- New: Celebration.FeatEarned when a NEW great feat rung is reached (UiPrefs.seenFeats; first run records existing feats silently). Done in AppModel.settleRewards.

## Session 8d (0.7.4: distance never below the step app's stride)
- Health Connect showed ~37 km for a day the step app shows as 44.4 km (the step app writes less distance to HC than it displays). The 500 imported days give a tight 0.00077 km/step, so SyncPlanner.kmOrEstimate is now max(HC distance, steps x 0.00077): HC can raise a day but never undercut the step app's model. Recent HC days are re-read once on install via the distance-source change.

## Session 8e (0.7.5: jog-aware distance)
- A 10 km jog was the cause of the 44.4 vs 37 km gap on a day. SyncPlanner.modelKm: steps in 15-minute buckets of >= 2,100 steps (140/min) count at 1.0 m, all other steps at 0.77 m; distance = max(HC distance, model). Buckets only exist for the current and previous week, so older re-read days stay at the plain 0.77 m. HealthSync now reads the buckets BEFORE the days. Constants fitted in 0.7.6 to two days of the step app: JOG_KM_PER_STEP = 0.0013 (1.3 m), JOG_BUCKET_STEPS = 1,950 (130 steps/min); walking stays 0.00077. Day 2025-11-03 (51,764 steps, 5 km jog) = 42.05 km and 2026-11-26 (52,651 steps, 10 km jog) = 44.4 km are both reproduced within 0.3 km (test modelMatchesTheStepAppOnTwoKnownDays).

## Session 9 (0.7.7: audit pass; UNVERIFIED, written without a compiler)
Spec and state were re-read against the code. All six build-plan sessions plus Sessions 7-8 are in the tree; this pass fixed defects found by reading, nothing new was added to the spec.
- **0.7.6 (already in the zip, now recorded here):** jog-aware distance constants fitted (JOG_KM_PER_STEP 0.0013, JOG_BUCKET_STEPS 1,950; see 8e), buckets are read before the days in HealthSync, distance source logic from 8c/8d, great-feat celebration. versionCode 13.
- **Shrine alert fix.** The Monday "shrine is open" notification needed this week's `challenge_week` row to exist, but that row is only written when the app itself is opened (AppModel.settleWeeks), and the background workers never touch AppModel. So the alert could only fire after you had already opened the app. `NotificationRules.shouldAlertShrine` now treats a missing row (null) as "still sealed". A picked or settled week still suppresses it. New test `shrineAlertStillFiresWhenTheWeekRowDoesNotExistYet`.
- **Bridge week no longer counts as one week for records.** The challenge bridge week (Sat 21 to Sun 29 Nov 2026) is 9 days, and `StatsEngine.bestWeek` and the Feats week-steps ladder grouped by `weekStartFor`, so a 9-day total could read as "steps in one week" (a false Wayfarer's/Iron Week feat, honor and best-week record). New `ChallengeGenerator.statWeekStartFor(date)`: Saturday-to-Friday before 30 Nov (so Sat 21 to Fri 27 is a normal record week), a 2-day stub for Sat 28 and Sun 29 Nov, then Monday-to-Sunday. Used by `FeatEngine.evaluate` and `StatsEngine.weekStart`. Challenge weeks themselves still use `weekStartFor` / `weekEndFor`. New tests: `recordWeeksNeverUseTheNineDayBridge`, `theNineDayBridgeWeekIsNotOneFeatWeek`. If a false week feat was already recorded on a build before this one, it simply disappears from the computed list (feats are ledger-derived); honor already spent stays spent.
- **Dialog corners.** `AshShapes` in `Theme.kt` gives `extraLarge` (all AlertDialogs) a cut-corner shape. Buttons keep Material's pill shape on purpose (their shape is not theme-driven in this Material version).
- Tests added: 3 (expected total = previous total + 3; the previous total was not recorded after Session 8, so read it from the CI report and note it here).
- Audit notes, no change needed: honor week limit and the shrine notification already use the Monday week; backups carry HONOR_REDEEM and SHARD_REWARD_V2 events (both live in xp_event); HealthSync bucket window (previous Monday to now) is right for the Monday weeks; the 9-day bridge challenge week itself only counts its first Saturday and Sunday (21 and 22 Nov) for a Weekend card, which matters only for the card already issued.
- Known small gap: first sync after a Monday cutover is the first real test of the Monday week on device. Check on Mon 30 Nov: Shrine label reads "Mon 30 Nov > Sun 6 Dec", three new cards, shrine alert arrives after 09:00 even if the app was not opened.

## Session 10 (0.8.0: Cosmic Lantern batch 1; UNVERIFIED, written without a compiler)
First batch of the redesign in REDESIGN.md (build order step 1). Domain rules untouched; no DB changes. If CI is red, paste the first error lines.
- **Tokens.** `Gilt.kt` gains `object Sky` (Zenith/Mid/Horizon night gradient, Dust gold, Silver/Bright, Muted, Fire). `Color.kt` old names now hold night-sky values (Ash 070A17, AshRaised 0F1428, AshHigh 1A2040, Smoke C9D0E6, Dim 9AA3BD, Parchment F1F4FF), so screens not yet redesigned follow the new palette. `Theme.kt`: tertiary = Fire, lighter surfaceContainerHighest. `colors.xml` window background 070A17. Gilt/card colours untouched (profile card unchanged).
- **Starfield** (`components/Starfield.kt`): `StarfieldBackground` behind every screen (gradient, 64 specks, 9 s twinkle, still when system animations are off via `rememberReduceMotion`), plus shared `sparklePath`.
- **Text helpers** (`components/SkyText.kt`): `TrackedLabel`, `SerifNumber` (system serif at Light weight; no bundled font, ask if you want one TTF), `SkyHair`, `HairBar`.
- **Nav** (`ui/ConstellationNav.kt`): five stars on a thin line, active one a lit sparkle with glow, replaces the Material NavigationBar. `AppRoot` rewritten around it.
- **Headers** (`Common.kt`): `ScreenHeader` = light serif title, "GOAL 10,000" as tracked gold text with underline (no chip), hairline; `BackHeader` is a plain "< BACK" link. `Panel` is unchanged and still used by Shrine, Journey, Profile, Stats, Badges, Settings until their batches.
- **Home** (`HomeScreen.kt` rewritten): real `FlameView` (170x222) unboxed inside an orbit ring (two tilted ellipses; far half behind the flame, near half in front). Cosmic Fire arc = today's steps / goal, ends in a bright star; faint gold second ring. Under it: steps line, streak in light serif, "DAYS - <tier name>", phase line ("Sapphire phase. The colour turns in 12 days." from `FlameEngine.singularityDaysToNext`; "N days to <next tier>" below day 90), quote, at-risk line, three open stats (Pure, Best, Road km), week as seven small stars, thin EXP line, Shrine and Road as open rows, "Flame tiers >" / "Rank map >" links (still open the old Tier map), Health Connect card unchanged.
- **Star chart** (Streak tab, `ui/streak/StarAtlas.kt` + `domain/StarChart.kt`): each month is one beast (`Constellations.ALL`, Jan Wolf ... Dec Dragon), each day one star. Beasts are one-stroke outlines (about 11-19 hand-placed points in the unit square); `starsFor(beast, n)` places n stars at equal distances along it, so every month has exactly one star per day (the plan said "at least 31 points per beast"; resampling replaces that). Met = lit star with a line to the previous lit day; missed = outline; mended = gold star + gold thread; today pulses; future = faint dot. Magnitude (`StarChart.magnitude`): >= 1.5 x that day's goal large, >= 2 x brilliant with a sparkle; the month's top met day gets "alpha"; grid, dashed ecliptic, ticks, day numbers every 5th day; finished months show the whole beast faintly. Tap a star = the old day dialog (mend flow unchanged). Month/Year switch: Year = planisphere of 12 mini beasts round a ring (Jan on top, clockwise), tap a month to open it. Headline: Total / Pure / Best, "Last mended 25 Jul", Menders and shards.
- **Tests:** `StarChartTest` (10): beast mapping, one star per day for 28-31 days inside the unit square with distinct neighbours, magnitude thresholds, states, month stars, links and gold threads, brightest star, finished month, February length. Expected CI total = previous total + 10 (the previous total was still not recorded: read it from CI and write it here).
- **Not done yet (REDESIGN.md build order):** 2 Shrine star sigils, 3 Flame gallery, 4 Journey panoramas and waypoint scenes, 5 Profile surround / Badges / Stats / Settings / widget / celebrations. Dialog buttons keep Material shapes. `GiltDivider` and `NavIcon` are now unused by the main flow but kept.
- **To check on device:** nav constellation sits above the system bar on the OnePlus 12; orbit ring reads cleanly around the flame and the arc end matches steps/goal; day 29 Nov (today) pulses on the Nov 2026 chart (Great Hound); Jul 2025 to Nov 2026 months are filled; Jul 25 2026 shows a gold star and thread; tapping a star opens the day dialog; Year view opens months; Goal text opens the goal dialog.

## Session 11 (0.8.1: Cosmic Lantern batch 2, the star shrine; UNVERIFIED, written without a compiler)
Second batch of REDESIGN.md (build order step 2). Rules untouched (`ShrineEngine`, pick window, one card per week, honor, shards); no DB changes. If CI is red, paste the first error lines.
- **Domain (new, tested):** `domain/ShrineSky.kt`. `plan(challenge, progress)` -> `TrialSkyPlan(shape, total, lit, partial)`: DAYS_ABOVE = one star per target day, WEEKLY_TOTAL / DISTANCE / WEEKEND_ONLY = an 8-star arc, SINGLE_DAY_PEAK = one star that brightens, CONTINUOUS_RUN = a 6-star streak of light; the next star glows by `partial`. Also `markOf(status)` (won lit / lost cold / skipped empty), `sceneIndex(chapterId)` (c1..c7 -> 0..6), `ladderLit(summary, ladder)` (rungs reached) and `skyPoints(n)` (stable positions for the trial sky: adding a win never moves old stars).
- **Scenes** (`ui/shrine/ShrineScenes.kt`): seven code-drawn shrines that follow the chapter you are in: ring of cold stones, charred beams, salt-white altar, shards of glass, shrine on pillars above the waterline, the Long Dark lit only by your flame, golden stair. Mood: won = brighter glow plus rising embers, lost last week = cold and dim. The scenes fade into the night page (no box). Your real `FlameView` sits on the altar (tap = flame showcase, as before). Story lines from `story.json` appear under it in italic serif.
- **Star sigils** (`ui/shrine/StarSigils.kt`, `ShrineScreen.kt`): the three weekly cards float above the altar as sealed star sigils (dim star under wax) in the rim colours: Easy bronze, Medium silver, Hard gold, Legendary prismatic. Touching a sigil (or its row below) opens the confirm dialog ("Ignite this sigil?"). After the pick the chosen sigil ignites, slides to the centre and grows; the other two fade and drift up (2.2 s, replays when you open the tab). The details of each card (title, text, reward, "Cleared in N% of your recent weeks") are open rows under the scene, no boxes.
- **Progress** is a small constellation (`TrialConstellation`) plus the same progress text line as before. Past weeks use small stars (won lit in the card colour, lost cold, skipped empty ring). A "Your trial sky" section at the bottom shows one star per won trial (`TrialSky`, public so Profile can reuse it in batch 5).
- **Great feats** (`HonorPanel.kt` rewritten): honor in light serif, hair bar to the next shard, the redeem button is unchanged (100 honor = 1 shard, max 2 a week), and each of the three ladders is a row of four stars joined by a line (lit in the rung's rim colour, glyph under each star), plus "Next: ..." with a hair bar. Mender stash: three shard stars lead to a lantern spark, Menders are the small flames on the right.
- Removed: the torii art, `ChallengeCard`, `ShardSlot`, `MenderSlot` (Shrine no longer uses `Panel`/chamfer). `Panel` is still used by Journey, Profile, Stats, Badges, Settings.
- **Tests:** `ShrineSkyTest` (8). Expected CI total = previous total + 8 (the total after Session 8 was still never recorded: read it from CI and write it here).
- **To check on device:** the scene for your chapter (The Glass Hills, shards at the sides) with your flame on the altar; sigils sit above it without covering the flame; on a Monday with fresh cards the three sigils tap to the dialog; after Ignite the other two drift away; the trial constellation lights the right number of stars for the card type; Great feats ladders show your reached rungs lit; the trial sky shows 1 star (1 trial won).
- **Not done yet (REDESIGN.md build order):** 3 Flame gallery, 4 Journey panoramas and waypoint scenes, 5 Profile surround / Badges / Stats / Settings / widget / celebrations (the trial sky also moves onto Profile there).

## Session 12 (0.8.2: Cosmic Lantern batches 3–5 + polish; UNVERIFIED, written without a compiler)
Completes the redesign plan except fine art tuning on device. Domain rules and DB untouched. If CI is red, paste the first error lines.
- **Flame gallery** (`ui/tiers/FlameGallery.kt`): Tier map tab 0 is now **Gallery** — every tier heat step, all Singularity colour stages, lit stars + tap for `FlameShowcase`; silhouettes when locked. Rank tab unchanged.
- **Flame (cosmic lantern):** `CrystalFlame.drawFlame` halo blends tier glow with `Sky.Fire`, faint gold tilt ring from tier III+, night depth in the radial gradient.
- **Month beasts:** `StarAtlas.drawBeastInk` — miter joints, cool `Sky.Fire` outer stroke, silver inner, vertex glints (planisphere uses the same).
- **Journey** (`JourneyArt.kt`, `JourneyScreen.kt` rewritten): chapter panoramas (all seven), scrolling road strip, waypoint glyphs, fogged unseen places, lore dialog on tap; header matches the plan.
- **Profile surround:** trial sky (`TrialSky`), open `SkySection` career + links; gilded card unchanged.
- **Badges / Stats / Settings:** Badges and Stats drop chamfer boxes for open rows and `SkySection`; Settings unchanged in structure (still panels) but inherits palette via theme.
- **Singularity strip:** coloured stars in a row (replaces wrapping chips).
- **Celebrations:** shooting-star starfall instead of radial ember burst.
- **Widget:** orbit ring uses `Sky.Mid` / `Sky.Fire` / `Sky.Dust`.
- **Common:** `SkySection`, `SectionTitle` on `Sky.Bright`, `StatRow` on sky colours.
- **Not done / device tune:** Settings panels still chamfered; Journey waypoint art is schematic (batch 4 depth can grow); constellation path data not redrawn (sharpness is mostly ink styling). Rank tab of tier map still old ladder UI.
- **To check on device:** Gallery scrolls to Sapphire; beasts look angular on Streak; Journey chapter banner matches Glass Hills; profile trial sky shows 1 star; celebration starfall; widget colours.

## Session 14 (0.8.7: deep visual polish; UNVERIFIED)
- **Star chart:** animal **shadow** fill (no wireframe); bundled fonts on chart labels; year view only draws streaks between lit days; softer grid.
- **Flame:** night starfield inside every tier, stronger cosmic halos and night-tinted facets; Home hero `halo = true`.
- **Fonts:** `AppFonts` + replace system `FontFamily.Serif` with bundled **DisplaySerif** on Journey, Shrine, Streak, Profile avatar, badges, showcase, celebrations.
- **Profile card:** `AshProfileSuite` + **unified export plate** (one chamfered slab, soft bridge, `suite` frames); card/panel softer borders in suite mode.
- **Journey:** richer panoramas (moon, mist, lightning); softer waypoint thumbs; chapter c4 glass hills glow.
- **Shrine scenes:** starfield backdrop behind altar art.
- **Tier maps:** rank emblems slightly larger; gallery/rank list **88dp** bottom scroll padding.
- **Celebrations / showcase / trial sky:** (from 0.8.6) streaks, scroll, gap fixes carried forward.

## Session 13e (no bundled seed for new installs; UNVERIFIED)
- Removed `Seeder` and the `AppModel` one-time import. Fresh installs stay empty until Health Connect or backup/CSV. `seed_steps.json` moved to `app/src/test/resources/` for unit tests only (~20 KB out of the APK). Existing phones keep their Room data unchanged.

## Session 13d (CI fixes + week-step feat cutover; UNVERIFIED)
- **SyncPlannerTest** `modelMatchesTheStepAppOnTwoKnownDays`: fixture buckets now sum the ~4,135 jog steps the model expects (prior partial buckets under-counted vs 1,950-step threshold).
- **Iron Week / 140k week:** stat weeks split at the Nov bridge and Mon cutover, so seven strong days could fall below 140k per stat bucket while still being 140k in seven calendar days. `FeatEngine` now adds one rolling 7-consecutive-day peak observation when it beats every stat week (`bestRolling7ConsecutiveDays`); the 9-day bridge false-positive guard is unchanged.

## Session 13c (0.8.5: card illustrations + export fonts; UNVERIFIED)
- **PNG export** uses `CardFonts` (Cormorant + Work Sans) via `ProfileCard.render(context, d)`; export sheet gets star backdrop, dashed gold thread linking card and stats, sparkles between them.
- **Illustrations:** lantern pilasters flanking the arch; constellation garland under the rank ribbon; tier vignettes on the margins; stat-panel road strip to journey %; banner star wash; chapter line in italic under footer; richer row icons.

## Session 13b (0.8.4: majestic profile card; UNVERIFIED)
- **Profile card** (`ProfileCard.kt`): double gold rail frame, corner brackets, cosmic arch (zenith gradient, twinkling field, orbit rings, nine light beams, crown above keystone), Cormorant name + flavour on device, cosmic halo behind card, gentle breathe scale, stronger foil. Stat panel banner picks up night-sky tint.

## Session 13 (0.8.3: fonts, text fit, remaining reskin; UNVERIFIED)
- **Fonts:** bundled Cormorant Garamond + Work Sans variable TTFs in `res/font/`; `DisplaySerif` and `LabelSans` in `Type.kt`; full Material typography remap. `SkyText` uses them with ellipsis and line limits.
- **Text:** `SerifNumber` auto-shrinks for long counts; `TrackedLabel`/`SkyBody`/`SkyLore` default overflow handling. Home, Streak month header, gallery rows, Singularity strip (horizontal scroll, fixed column width), nav labels, screen headers adjusted.
- **Finished leftovers:** Settings and Health Connect use open `SkySection` (no chamfer). Rank tab reskinned (star rail, hair bar, no boxes). Profile panels except the card use `SkySection`. Journey: 24 distinct waypoint glyphs. Dead flame ladder removed from tier map.
- **To check on device:** serif headlines render; "Eternal Singularity" and long shrine lines ellipsize instead of wrapping badly; Singularity colours scroll on one row; Rank tab matches gallery look.

## Session 15 (0.9.0: the star cycle replaces the flame)
Compiled and unit-tested locally this time (Gradle 8.9 + SDK 35 in `~/.ashstride-toolchain`, `local.properties` points there; JDK 17 at `/Library/Java/JavaVirtualMachines/temurin-17.jdk`). Run `JAVA_HOME=... ~/.ashstride-toolchain/gradle-8.9/bin/gradle :app:assembleDebug :app:testDebugUnitTest --no-daemon`. Robolectric/Roborazzi screenshot rendering was tried and abandoned: the Compose test hangs in the Robolectric main looper. Screens have not been seen rendered by the agent.
- **Domain:** `FlameEngine` rewritten. `FlameInfo` now = stage, dayInStage, growth, hasMendSeam, **total**, **star**. 16 stars: 0..8 tiers 1-9 (every 10 days), 9..15 the black hole forms (`FORM_UNLOCK_DAYS` 90, 100, 130, 170, 220, 280, 365). Helpers: `autoStar`, `isUnlocked`, `starUnlockDay`, `unlockedStars`, `formsUnlocked`, `nextUnlock`, `heatFor`, `info(total, mend, choice)`, `withChoice`. `FlameLook`, hue stages, solar layers and the Singularity colour stages are gone. `FlameEngineTest` rewritten; `XpLevelTest` asserts star 10 at day 118.
- **Indicator:** `UiPrefs.indicator` (`indicator_star`, -1 = newest), `AppModel.indicator` and `AppModel.flame` (chosen star applied to the snapshot). Home, Shrine altar, Profile card, Showcase and the widget read the chosen star. Celebration compares the newest star index with the stored mark (`seen_stage`); old installs stored streak/5, which is never lower, so the first run only lowers the mark silently.
- **Art:** `ui/components/StarArt.kt` (new, replaces `CrystalFlame.kt`): `drawStar(info, sway, dance, flicker, rise, spin, halo)`, one function per star, all inside a square of half-side `u` so nothing spills. `FlameView.kt` keeps the old public names (`FlameView`, `crystalPalette`, `flameName`, `flameTierLabel`, `flameColors`) but now holds `STAR_NAMES`, `BLACK_HOLE_FORMS`, `STAR_DESCRIPTIONS`, `starPalette`, `starPreviewInfo`. `FlameShapes` is now a four-point star mark (square) for every small icon. `BlackHoleStrip.kt` replaces `SingularityStrip.kt`.
- **Screens touched:** Home (hero is a 224dp square inside the orbit rings, new lines "Your star burns bright", "N days to <next star>", "Star gallery"), Shrine altar, Profile link text, celebration ("A new star has lit" / "A new form of the black hole"), `FlameShowcase` (rewritten: wear-this-star button, black hole form strip, ghost buttons), `FlameGallery` (16 cards, "Your star" header, tap to open, "Always show the newest"), Tier map ("Stars & ranks", tab "Stars"). Notification and rationale text say star instead of flame/fire.
- **Design system (from the earlier part of this session):** `ui/theme/Tokens.kt` (`Ui`), new `Color.kt`, `Theme.kt`, `Type.kt` (variable-font weights registered as real instances; `Paint.weigh` in `AppFonts.kt` for canvas text), `Common.kt` (AshCard, GoalChip, ScreenHeader, BackHeader, SectionLabel, StatTile, ListRow, Pill, Chevron, AshButton, AshGhostButton, Segmented, GoalDialog), `SkyText.kt` (HairBar is now a rounded gradient bar). Legacy names (`Panel`, `SkySection`, `Sky.*`, `Gilt.*`, `Ash*`) still compile and now map to the new look.
- **Known leftovers from this session:** launcher icon (`ic_launcher_foreground.xml`, `ic_stat_flame.xml`) is still the old flame shape; `ProfileCard` still has gilt chrome, lantern pilasters and tier vignettes; per-screen layouts are unchanged. Version bumped to 0.9.0 (code 23).
- **To check on device first:** each of the 16 stars (use the gallery; locked ones show dimmed): are rays and jets inside the box, does Singularity read as a dark disc with a thin ring, does the Accretion Disk front/back overlap look right, does Pulsar's beam sweep look too fast (`rise` is 3.4 s per turn, change in `pulsar()`), is the white dwarf spike too long. Sizes are the `RADII` array in `StarArt.kt`; colours are `PALETTES` in `FlameView.kt`.

## Session 24 (0.9.8: month animals drawn like the user's reference picture; UNVERIFIED, not built or run here)
- The user sent a picture of twelve glowing constellation animals (wolf, whale, ram, bull, lion, swan, scorpion, winged horse, eagle, great bear, great hound, dragon) and asked for the month animals to look like it. Hand-drawn vector outlines were tried first and were far too crude, so **the animals are now cut out of that picture**: each one became a 640x640 white-on-transparent PNG (`res/drawable-nodpi/beast_<key>.png`, about 1 MB in all), alpha from brightness, label text removed, the corner watermark of the dragon removed, and the baked-in stars dimmed (soft knee) so the lit day stars are the bright ones. Files were produced offline by a script (crop per animal, `smoothstep(60..175)` of brightness, 7% margin, unsharp mask).
- `Beast` got a `key` (the picture name). Each beast's `path` (the constellation line the day stars sit on) is now one line through the bright stars of its picture, found by local-contrast peak detection and ordered as the shortest path through the 13 strongest, in the same unit square the picture fills; the swan got two extra points to reach the 8 the test wants. Order and spacing of the stars on the figures may need hand tuning once seen on the phone.
- `StarAtlas.kt`: `drawBeastArt` draws the picture (tinted soft blue-white, 92% when the month is reached, 45% when not) under the stars, in both the month chart and the year planisphere (twelve small bitmaps are loaded for the year view). The stardust code of session 22 is gone. The rest of the chart (grid, ecliptic, ticks, day numbers, lit stars, links) is the original, unchanged.
- To check: pictures sit in the chart box without being cut off; stars lie on or near the animal; no label scraps at the edges; the year view loads without a hitch.

## Session 23 (plan rewritten, no code changes)
- The old redesign handoff is replaced by "Design plan: the starry sky" above, built from the user's preferences (open layout on the sky, amber sparingly, stardust animals). Each old step is marked dropped, not needed, already in place or done; nothing else needed changing in the screens, so this session changed documentation only.

## Session 22 (0.9.7: redesign steps 1-3 reverted, starry-sky look kept; UNVERIFIED, syntax-checked only)
- **Decision (user):** the card/pill redesign looked worse. Keep the starry-sky theme as it was: the open, see-through layout on the starfield, the old bottom navigation and the 64-star background, amber used sparingly. **Do not continue the REDESIGN.md handoff (steps 4-10 are dropped, step 1-3 undone).** The `Ui` tokens and shared components (`AshCard`, `StatTile`, `Pill`, ...) stay in the code but are not to be used to box up the screens again.
- Restored from the 0.9.0 upload: `ConstellationNav.kt`, `StarfieldBackground` (`Starfield.kt`), `HomeScreen.kt`, `StreakScreen.kt`, `StarAtlas.kt`; only the name Astride and "all fourteen" texts re-applied. Everything else from sessions 16-19 stays (renamed app, new stars and black holes, widget fixes, logo).
- **Month animals** (`StarAtlas.kt`, `drawBeastSilhouette`): the dark filled shadow is gone. The beast is now a faded illusion made of stardust: no outline or fill, a mist of fine specks (white, dust-gold, muted) scattered by a point-in-polygon test inside the figure, thicker toward the middle and fading out at the edges, plus a dozen very soft clouds of light; dimmer for months not yet reached. Deterministic noise (`dust`), so it does not shimmer between frames. The lit stars sit on top.
- Not built or run here; if CI is red, paste the first lines.

## Session 21 (0.9.6: redesign step 3, Streak screen and star chart; UNVERIFIED, syntax-checked only)
- `StreakScreen.kt` rebuilt: one stats card (Total in ember, Pure, Best as `StatTile`s, `Pill`s for Menders and shards, the last-mended line), a `Segmented` Month/Year control, the month chart inside one `AshCard` with chevron arrows, the month's beast name, the chart and "N of M stars lit", then a legend of three `Pill`s (Met ember, Mended gold, Missed grey) and a hint line. The year planisphere sits in a card the same way.
- Mend flow: the old `AlertDialog` is now `DaySheet`, a card rising from the bottom (a `Dialog` with `usePlatformDefaultWidth = false`, tap outside closes it) with the date, a status `Pill`, the steps, the mend question and an `AshButton` "Use Mender" (disabled without a Mender) plus `AshGhostButton`. Rules unchanged (`StreakEngine.previewMend`, `AppModel.mend`).
- `StarAtlas.kt`: the animal is a flat white silhouette at 10% (5% for months not reached) with no gradients or outline; removed the grid, the dashed ecliptic, the edge tick marks and the day numbers (the grid was not in the handoff, I dropped it as well); links were already only between two lit days; lit stars are an ember glow with a warm-white core, mended gold, missed hollow grey, today ringed in ember and pulsing. The Greek letter on the brightest star stays. Colours now come from `Ui`.
- Checked only with the Kotlin parser; the remaining parser errors are missing Compose libraries here. If CI is red, paste the first lines.
- Next in the handoff: step 4 (Shrine).

## Session 20 (0.9.5: redesign step 2, Home; UNVERIFIED, syntax-checked only)
- `HomeScreen.kt` body rebuilt from the shared components, spacing `Ui.Gap` inside groups and `Ui.SectionGap` before the Shrine/Road group, no loose hairlines: header, orbit hero (unchanged), one streak card (`SerifNumber` 64sp, "Day streak - star name", "N days to <next star>", today's steps line, the at-risk warning in ember), one card with three `StatTile`s (Pure, Best, Road km) split by `TileDivider`, the week as seven dots in one card (`WeekDot`: met = ember 85%, mended = gold, missed/open = hollow, future = speck, today ringed in ember), one level card (`HairBar`, taps to Profile), then The Shrine and The Road as two `AshCard`s (`SectionLabel`, `ListRow`, `HairBar`), and a last card with Star gallery and Rank map as `ListRow`s. The lore line "Every star was a spark once." is gone from Home (not in the handoff). Orbit ring code is untouched.
- Checked only with the Kotlin parser (no syntax errors); the Gradle build was not run. If CI is red, paste the first lines.
- Next in the handoff: step 3 (Streak screen and star chart).

## Session 19 (0.9.4: redesign step 1 of the handoff, nav + shell; UNVERIFIED, not compiled here)
- `ConstellationNav.kt` rewritten as the floating pill bar from the handoff: `Ui.Card` at 94%, 1dp `Ui.StrokeHi` edge, 64dp tall, 16dp from the bottom and the sides (plus the system navigation inset), selected tab in an ember-tinted pill (16% ember) with a filled icon and lit label, unselected `Ui.Text3`. Function name and `Tab` enum unchanged, so `AppRoot` needed no edit; `Scaffold` still pads every screen by the bar height.
- `StarfieldBackground`: gradient is now `Ui.BgTop/BgMid/BgBottom`, 40 stars (was 64), alpha 0.10 to 0.35.
- Next in the handoff: step 2 (Home layout).

## Session 18 (0.9.3: jet, widget lag, logo)
- **M87\* jet:** now perpendicular to its disk (`tilt - 90`), it was a fixed -64 degrees and looked slanted.
- **Widget lag, cause:** the widget only redraws what is in the database, and the 15-minute `ReminderWorker` redrew it without syncing, so steps only appeared after the 30-minute sync (which OxygenOS can stretch). In the app, Home only got fresh steps when Settings was opened. **Fixes:** `ReminderWorker` syncs before redrawing; `MainActivity.onResume` calls `AppModel.syncNow()` (throttled to 20 s) and the 60-second tick syncs while the app is on screen (`inForeground`); `AppModel` redraws the widget 1.5 s after any change to the ledger or the date; `HealthSync.sync` is serialised with a mutex so the app and both jobs cannot overlap. Limit that remains: with the app closed, Android allows a background job at most every 15 minutes, and OxygenOS battery settings can delay it further (keep Astride unrestricted in battery settings).
- **Logo:** new adaptive icon, a black hole with a tilted accretion disk (`ic_launcher_foreground.xml`, `ic_launcher_background.xml` with a few stars) and a matching white notification icon (`ic_stat_flame.xml`, name kept). Previewed only as an SVG copy of the vector, not on a device.
- Not built or run here; `StarArt.kt` type-checked against stubs only.

## Session 17 (0.9.2: feedback on the redraw)
- Black holes are now **five forms** (was seven): Collapse 90, V723 Mon 100, Sagittarius A* 170, M87* 250, TON 618 365. `FORM_COUNT = 5`, `FORM_UNLOCK_DAYS` changed; tests updated (FlameEngineTest numbers). Star indices: 9 Collapse, 10 V723 Mon, 11 Sagittarius A*, 12 M87*, 13 TON 618 (`STAR_COUNT` = 14). A saved indicator choice of 12+ now points at a different form or falls back to the newest star if locked.
- Removed everything that accompanied a hole: the corner comparison holes, the giant stars, the gas stream, S-stars, the orbiting companion hole, the outer rings.
- The disk is one smooth radial colour blend (no separate rings, no streak lines), squashed and tilted per hole (`Hole.ry`, `Hole.tilt`), far half behind the dark body, near half in front. M87* keeps its jet. A glowing knot swings round the disk.
- Red Dwarf and Yellow Dwarf: the flare loops, the planet and its orbit line are gone (they read as odd bumps and rings); now just a smooth ball, soft surface patches and a glow shell.
- Compile status as in Session 16: `StarArt.kt` type-checked against stubs only; the Gradle build and tests were not run here.

## Session 16 (0.9.1: Astride rename, star redraw, black holes after the size comparison; type-checked, not rendered)
Compile status: `StarArt.kt` was type-checked with kotlinc 2.0.21 against hand-written stubs of the Compose APIs it uses (no errors). The full Gradle build was NOT run and nothing was seen rendered: if CI is red, paste the first error lines. Tests unchanged (only comments); domain rules and DB untouched.
- **Rename:** the app is now **Astride** (strings.xml `app_name`, UI texts, notification, README, SPEC, workflow artifact `astride-apk`, export folder Pictures/Astride, card footer). Deliberately NOT changed: package / applicationId `com.ashstride.app` (changing it would install as a second app and lose the Room data), class names (`AshstrideApp`, `AshstrideTheme`), the GitHub repo name and the backup file `FORMAT` string (old backups still import).
- **Stars 0-8 redrawn** (`StarArt.kt` rewritten): spikes and wobbly outlines are gone. Every star is a smooth lit ball with limb darkening, soft surface patches that turn with the star (`spot`), smooth prominence loops (`loop`) and glow shells. Protostar = cloud + dust disk + polar outflows; Brown Dwarf = soft banded ball; Red Dwarf = spots + two flare loops; Yellow Dwarf = granulation, loops, a small planet on its orbit; Blue Giant = wind particles + four slow glints; Red Supergiant = a round ball with huge soft convection cells and a hazy atmosphere (the asteroid look came from the wobbly outline and hard circles); Supernova = ten fading beams + shock rings; White Dwarf = faint planetary-nebula ring, shorter glints (0.66u); Pulsar = field loops, lighthouse beams (two turns per 16 s, slower than before), pulse rings.
- **Black hole forms replaced** (same 7 slots, same unlock days, so `FlameEngine` and its tests are unchanged): 9 Collapse (unchanged art), 10 V723 Mon, 11 M33 X-7, 12 Sagittarius A*, 13 M87*, 14 OJ 287, 15 TON 618. Hawking Decay and Micro / Reset are gone. Look = the Kurzgesagt flat style: big tilted disk (rOut 2.95-3.4 x the hole radius, was about 2.1x) in 5-6 colour bands with a Doppler-bright side and flowing streaks, dark body with a lit rim, the lensed far side of the disk over the top and under the bottom, hot spot orbiting. Extras: V723 Mon has a red giant beside it, M33 X-7 a blue giant with a stream of gas, Sagittarius A* orbiting stars, M87* a jet, OJ 287 an orbiting companion black hole, TON 618 faint outer violet rings. Up to three smaller earlier holes are drawn in the lower left corner as the size comparison (`ghosts`).
- Hole sizes are `RADII[10..15]` (0.18 to 0.30 of the box), disk width and band colours are `HOLES` in `StarArt.kt`, palettes for the UI are `PALETTES` in `FlameView.kt`. Names in `BLACK_HOLE_FORMS`, text in `STAR_DESCRIPTIONS` (facts from the video: V723 Mon hole about 17 km wide, M33 X-7 eating a 70-sun blue giant, Sagittarius A* about 4 million suns, OJ 287 with a companion about 40x larger than Sagittarius A*, TON 618 about 66 billion suns).
- At day 118+ the indicator shows V723 Mon (day 100), M33 X-7 unlocks on day 130.
- **To check on device first:** Star gallery, all 16: smooth, no clipped glows at the box edge; Red Supergiant no longer lumpy; the disk of each hole reads as one tilted ellipse crossing in front of the lower half of the dark body; corner holes do not overlap the main disk; OJ 287 companion passes behind and in front; M33 X-7 stream ends on the disk. Colours and proportions are tuned by eye on a phone next.

## Design plan: the starry sky (rewritten in session 23 from the user's preferences; replaces the old paid-app redesign handoff)
**Rules for every screen.** Keep the starry-sky theme as it is: content sits open on the twinkling starfield, see-through, with hairlines and glass only where a dialog needs it. No boxed cards, no pills, no floating tab bar. Amber is for progress only (today's ring and bars, the active tab, the at-risk line); gold is for honours; headings and labels stay starlight white or blue-grey. Month animals are stardust. The gilded profile card stays (the user asked for it in sessions 6-7). Do not use `AshCard`, `Pill`, `ListRow` etc. to box screens up again.

Disposition of the old handoff steps after reading the current code:
1. Nav + shell: DROPPED (pill bar rejected); the original five-star nav and the 64-star sky stay.
2. Home: DROPPED (cards rejected); original open Home stays.
3. Streak: DROPPED, but the month animals are now stardust (done in session 22).
4. Shrine: NOT NEEDED. It is already open on the sky: scene, sigils with the ignite animation, trial constellation, honor, mender stash, past weeks. No change.
5. Journey: NOT NEEDED. It already has the panorama and a trail with waypoint nodes. No change.
6. Profile: DROPPED (stripping the card contradicts the gilded card the user asked for).
7. Stats, Badges, Settings, Tier map: ALREADY IN PLACE (BackHeader, bar charts with the best bar in gold, badge grid with a detail dialog, rank tab). No change.
8. Overlays: ALREADY IN PLACE (streak lines only above 42% of the height, one Continue action). No change.
9. Icons and widget: DONE in a different way (black hole launcher icon and white notification icon, session 18; the widget redraws with the data).
10. Finish: DONE for this plan (versions 0.9.7 and up; docs updated).
Audit done in session 23: no text uses a colour dimmer than `Ui.Text3` except the disabled month arrow, so nothing is hidden on the sky.

What is left is tuning from real use (see below), not new layouts: tell the assistant which screen looks wrong on the phone and what to change.

## Remaining plan
- Install 0.8.3 over the previous build. If CI is red, paste the first error lines.
- Watch Monday 30 Nov (first Monday week) and report anything odd in the Shrine, honor limit or notification.
- Then real-world polish from daily use: card layout on your screen, widget size, alert timing, flame colours and proportions.

## Open items
- Stars (14: nine stars and five black hole forms, see Sessions 16-17), tier emblems and badge art are all drawn now; tune colours and proportions on device after looking at them.
- Verify on device: the flame sway/embers look, celebration overlays (hard to trigger: easiest is winning an Easy trial), and the Continuous Run bucket sync (first appears in the Shrine on a week generated after the first sync).
