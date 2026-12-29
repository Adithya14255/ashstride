# Astride - product spec (v1.1; formerly Ashstride)

Android step-tracking game for one person (OnePlus 12, OxygenOS). Offline, no account, no ads, no cloud.
A traveler walks out of the ashes toward a far destination; every step feeds the fire.

## 1. Stack
Kotlin, Jetpack Compose (Material 3), Room, WorkManager, DataStore, Health Connect client, home-screen widget (plain RemoteViews; Glance was dropped in Session 6, see PROJECT_STATE).
minSdk 29, targetSdk 35. Debug-signed APK built by GitHub Actions. All art (stars, emblems, badges) is drawn in code: no image assets.

## 2. Data and architecture
- **Ledger** (`day_entry`): one row per date: steps, distanceKm, source (IMPORTED | HEALTH_CONNECT), goal that applied that day, mended flag.
- New installs start with an empty ledger until Health Connect sync or a backup/CSV import. The reference history lives only under `app/src/test/resources/seed_steps.json` for unit tests (505 days, 2025-07-04 to 2026-11-20).
- Streaks, XP, levels, badges are **computed from the ledger + event tables**, never kept as counters, so mends and imports can never leave them inconsistent. Badge evaluation is idempotent.
- Pure-Kotlin `domain` package (StreakEngine, XpEngine, ChallengeGenerator, BadgeEvaluator) with unit tests. UI never contains rules.
- Health Connect: read steps + distance via aggregate API (it de-duplicates across sources); manual-entry records are excluded. Sync via WorkManager + change tokens. Needs history permission for data older than 30 days and a permission-rationale screen.
- Write-back of imported history to Health Connect: optional, **off by default** (double-count risk).
- Imported history is daily-only. Hourly challenges only count data recorded after install.

## 3. Goal
Daily goal defaults to **10,000**, selectable. Shown on every screen header and on the ring.
Each ledger day stores the goal active that day; changing it never rewrites history.
XP and rewards scale by goal / 10,000, clamped 0.5x to 2x. Weekly challenge targets scale with the goal. Mend floor = 25% of goal (2,500 at 10k).

## 4. Levels, tiers, XP
- XP sources: steps (1 XP per 100, max 30,000 steps counted per day, times goal multiplier); daily streak bonus; challenge XP (Easy 300, Medium 700, Hard 1,500, Legendary 3,000, times goal multiplier); badge XP.
- Streak bonus per day = min(20 + 2 x stage, 60), where stage = Total streak / 5. Pure-streak days pay 100%, days that exist only because of a mend pay 60%.
- Levels 1-100 then **Immortal: uncapped**, flat XP per level, new rank (aura) every 25 levels (Immortal I, II, III...).
- Curve tuned in Session 2 so the imported history lands around **Lv 80-85** (Paragon). The exact landing level is printed before install.
- Tiers: Wanderer 1-9, Pathfinder 10-19, Ranger 20-34, Trailblazer 35-49, Vanguard 50-64, Warden 65-79, Paragon 80-99, Immortal 100+.
- Each tier has a drawn emblem that gains gems within the tier. Any earned badge can be equipped as the profile emblem.

## 5. Streak and the star cycle
- Two counters: **Pure** (natural days only) and **Total** (including mends). A day counts if steps >= that day's goal, or it is mended.
- The streak is shown as a **star** that evolves with the streak (the old flame was replaced in 0.9.0). Sixteen stars, drawn in code (`StarArt.kt`): nine tiers of stellar life, then tier 10, the **black hole cycle**, in seven forms.
- Tiers, one every 10 days of Total streak: 1 Protostar (day 0), 2 Brown Dwarf (10), 3 Red Dwarf (20), 4 Yellow Dwarf (30), 5 Blue Giant (40), 6 Red Supergiant (50), 7 Supernova (60), 8 White Dwarf (70), 9 Pulsar / Neutron Star (80), 10 Black Hole (90).
- Black hole forms, unlocked by longer streaks (0.9.2: five forms, each a lone black hole in the Kurzgesagt size-comparison style, no companions): Collapse (90), V723 Mon (100), Sagittarius A* (170), M87* (250), TON 618 (365). `FlameEngine.FORM_UNLOCK_DAYS` is the single source for these days. Each hole is the Interstellar / Gargantua look: a circular shadow and photon ring, a thin near-side disk crossing in front, and the far side of the disk gravitationally bent into a bright lobe over the top and a smaller lobe under the bottom, with long thin wings. Colour blends from white-hot at the photon ring to the form's colour at the rim. The forms differ in size, colour, how open the Home steps ring is, and M87*'s jet. Drawn as one filled annulus, not a stack of rings, so it stays renderable.
- **Indicator:** every star you have unlocked stays yours. In Profile > Stars & ranks you pick which one represents you (Home, Shrine altar, profile card and export, widget, celebrations of the showcase). Default is "always the newest". A pick that is no longer unlocked (broken streak) falls back to the newest. Stored in `UiPrefs` (`indicator_star`, -1 = newest; `indicator_pure` = worn in its unmended form).
- **Unmended forms (0.11.0):** every star also has an *unmended* form. It unlocks on the same day as the star but counted on the **pure** streak, and the best pure run ever reached counts (an achievement: once earned it stays yours, even if the streak later breaks). It can be previewed and worn from the star's page (Standard / Unmended switch). On the newest star it shows by itself while the current pure run has reached it. An unmended form never carries the gold mend thread. Look: the nine stars get a clean pale ring with four glints; the black hole stages (Collapse to TON 618) get one small white shining star at the middle of the shadow (`unmendedBlackHole` in StarArt.kt). `FlameEngine.pureUnlockDay / isPureUnlocked / resolve`.
- The newest star grows a little every day across its own span; older stars show fully grown. Within a tier the 5-day `stage` (Total / 5) still drives the daily streak bonus.
- A celebration plays when a new star (or black hole form) unlocks. Stored mark = newest star index, 0..15.
- A run containing a mend shows a thin gold ring orbiting the star.
- Calendar view (0.11.0): only the day numbers. A met day is a bright bold number on a soft band, runs of met days join into one band along the week, mended days are the same in gold, missed days a dim number, today a thin ring, and a dashed gold line under a number marks a missed day a Mender can still repair. (The star chart keeps its stars.) "At risk" evening alert (configurable time). Streak history and best run.
- Milestone badges (7, 14, 30, 50, 100, 150, 200, 365...) in two variants: **Pure** (gold, full XP) and **Mended** (silver-stitched, about 60% XP). Existing milestones are granted retroactively at import with their real dates.

## 6. Streak Mender
- Resource chain: **3 Mender Shards -> 1 Mender**. **No limit** on how many Menders are held (0.11.0; shards that waited behind the old cap of 2 convert on launch).
- Shards come only from Hard (1) and Legendary (2) weekly challenges.
- A Mender fixes **one** day: it must be below goal and at or above the floor, in the past (**look-back unlimited**) or today. Two-day gaps need two Menders.
- Before confirming, the app previews the result (e.g. "Total streak 118 -> 251"). A Mender can be **taken back** off a mended day (Streak > tap the day) and used on another missed day. The day then stops counting, so the mended streak (and best) shrinks by what that mend held together; the app previews it ("Total streak 251 -> 118"). If the day was walked past its goal anyway, taking it back costs nothing.
- A mended day counts for streak and badges only: no steps, no XP.
- Reference on the imported data: Jul 25 2026 mend -> 251; all five gaps back to Sep 20 2025 (5 Menders) -> 427.

## 7. Weekly challenges (story: the weekend shrine)
- Week runs **Saturday to Friday**. The traveler reaches the shrine on Saturday: last week's result is settled, three sealed cards appear, you **pick one** and it locks. Progress counts from the start of the cycle.
- Cards: Easy, Medium, Hard. Every 4th week Hard becomes **Legendary**.
- Targets adapt to the last 8 weeks and the current goal. At goal 10k, roughly (re-balanced in Session 6 so every card of a tier is about as hard as its siblings, measured against the imported history): Easy 66k week, or 5 days at goal, or a 20k weekend; Medium 80k, or 5 days of 11k+, or 62 km; Hard 88k, or 3 days of 13k+, or one 18k day; Legendary 102k or a 23k day. Each card shows how often it would have been cleared in your last 26 weeks.
- Challenge types: weekly total, days above a threshold, single-day peak, distance, weekend-only, and **Continuous Run** (most steps in a sliding window): Easy 4k/1h, Medium 5k/1h, Hard 10k/2h, Legendary 15k/3h.
- Rewards: Easy/Medium = badge + XP. Hard = badge + XP + 1 shard. Legendary = prismatic badge + XP + 2 shards. Badge rim: bronze, silver, gold, prismatic.

## 8. Story layer
- `story.json` (data-driven): chapters, waypoints by cumulative km, shrine scenes. Lore is written later with no code changes.
- Placeholder premise: a wanderer walks out of the ashes toward a far destination. Route length is tuned so the imported 4,932 km lands partway along, not at the end.

## 9. Screens
Home (steps ring around the star, XP bar, tier emblem), Streak (calendar + mend flow), Shrine (weekly cards), Journey, Badges, Stats (day-of-week, monthly, records, distance), Profile, Settings.
Profile (on-device only): name, generated avatar, earned titles, equipped emblem and aura, 3-badge showcase, career stats, optional export of a profile card image.

## 10. Notifications, widget, data
At-risk alert, shrine-open (Saturday), milestone alerts, quiet hours. Notification of today's steps that always stays. Home-screen widgets (steps and star, star, heat map) and a live wallpaper. CSV/JSON export and import, local backup. OxygenOS battery-optimization guide for reliable background sync.

## 11. Decisions log
10k default goal, selectable | one challenge per week | mend floor 25% of goal | write-back off by default | unlimited mend look-back | name Astride (renamed from Ashstride in 0.9.1; applicationId stays com.ashstride.app so data survives) | a new star every 10 days, black hole from day 90 | pure pays more than mended | no real-world comparison or percentile ranking | story framing with weekend shrine.

## 12. Build plan
1 skeleton + seed + CI (done) | 2 rules engine + tests (done) | 3 Health Connect (done) |
4 navigation shell, Home (ring, flame, XP bar, tier emblem), Streak calendar + Mend flow, Stats, Badges list, goal selector |
5 Shrine + weekly challenges, Journey + story.json, Profile, emblem/tier/badge art, animations |
6 notifications, widget, settings, export/import, OxygenOS battery guide, polish + release.

## 13. Session 8 additions (0.7.0)
- Steps come from one primary Health Connect source only (chosen in Settings, default Auto = most steps in 14 days).
- Tier map screen (now "Stars & ranks") for the star cycle and rank tiers. Star showcase on tap.
- Great feats (day steps, day distance, week steps ladders), honor with diminishing repeat payouts and a guaranteed floor, redeemed 100 honor per shard at the shrine (max 2 per week).
- Mender Shards also come from long pure streaks, lifetime steps and distance destinations (5,000 km = a whole Mender). History is paid once as a backlog.
- The challenge week is Monday to Sunday midnight from 30 Nov 2026 (the week running then is stretched to Sunday 29 Nov).

## 14. Redesign brief (Ember Night, 0.9.x): what is still to do
The design system and the star cycle are in. The per-screen redesign is not; see PROJECT_STATE "Redesign handoff" for the screen-by-screen instructions. Principles every screen must follow:
- One card (`AshCard`), one header (`ScreenHeader` / `BackHeader`), one section label (`SectionLabel`), one primary button (`AshButton`), one secondary (`AshGhostButton`), one progress bar (`HairBar`), one tab control (`Segmented`). No screen draws its own chrome.
- Colours only from `Ui` (Tokens.kt). Text only `DisplaySerif` (titles, big numbers, lore) and `LabelSans` (everything else); weights are real instances of the variable fonts.
- Gold means honour (feats, honor, rank). Ember is progress and the primary action. Star blue is the cool accent. Nothing else is saturated.
- Touch targets at least 44dp; body text at least 14sp; every list ends with 88dp of space above the nav bar.
