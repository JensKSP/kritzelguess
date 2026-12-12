# Awards and player statistics plan

Status: phase 1 (statistics, badge rules, storage and recording) done; phase 2 (the profile
page) in review, without the reset.
Date: 2026-12-12.

KritzelGuess keeps local statistics and awards badges for the person who owns the
device. Nothing leaves the device. This document records the agreed design; sections
marked **Confirmed** were decided with the maintainer, other details are
implementation proposals.

## 1. Whose statistics

**Confirmed**

- Statistics belong to Player 1. Player 1 is also this device's name in nearby games,
  so the same person is assumed in solo, pass-and-play and nearby play.
- Local games count only results with `playerIndex == 0`. Nearby games count only the
  results of the lobby's `selfId`. Players 2–4 in pass-and-play earn nothing.
- Statistics are tied to the device, not to the name. Renaming Player 1 keeps them.
- Games with the demo classifier (`isDemo`) do not count.
- Backup is disabled (`allowBackup="false"`), so statistics end with the installation.

## 2. Play modes and game settings

| Statistic dimension | Values |
|---|---|
| Play mode | Solo, pass-and-play, nearby. "Multiplayer" means pass-and-play plus nearby; both are stored apart so the screen can show or combine them. |
| Format | Points challenge, All you can draw |
| Round difficulty | Easy, Medium, Difficult (the model that judged the round) |
| Game mode | Easy, Medium, Difficult, Increasing, Random (chosen when the game starts). All you can draw allows only the three fixed difficulties. |

A round always has one difficulty. Increasing and Random games mix difficulties, so
round statistics use the round's difficulty and game statistics use the game mode.

## 3. Round statistics

Kept per play mode × format × round difficulty:

- rounds played
- recognized
- not recognized, split into ran out of time, skipped, writing detected and left
  early (nearby connection lost or forfeited)
- recognition time: total, count, fastest and slowest (recognized rounds only)

Success rate and average time are derived. Recognition is checked only at fixed
moments (first after 3 / 4 / 5 s on Easy / Medium / Difficult, then every 3 s), and the
round limit can be 30–120 s, so time statistics are shown per difficulty.

## 4. Game statistics

Kept per play mode × format × game mode:

- games finished and games ended early
- wins (multiplayer) and perfect games (solo Points challenge)
- Points challenge: total, best and worst game score of Player 1
- All you can draw: best and total streak
- drawings recognized in finished games (for "2.4 / 3" averages)

**Confirmed** win rules

- Multiplayer: first place in the final ranking, ties included. A forfeited nearby
  player cannot win. A win needs at least three played rounds, because nearby hosts can
  choose 1–12 rounds.
- Solo Points challenge: every round recognized ("perfect game").
- Solo All you can draw: no win; the streak is the record.
- Games ended early count their finished rounds but not the game.
- Nothing is back-filled from the high score tables; everyone starts at zero.

## 5. Drawing statistics

**Confirmed**

- The three catalogs are disjoint: 150 Easy, 300 Medium and 500 Difficult drawings,
  950 in total, each with a reference picture.
- Per drawing ID: times drawn, times recognized and the fastest recognition time.
  Only counts and times are stored, never drawings.
- The Drawings tab shows never-drawn drawings as "?".

## 6. Badges

**Confirmed** 24 badges and 46 pins. Names are working titles.

### Bronze, silver and gold

| Badge | Counts | Bronze | Silver | Gold |
|---|---|---|---|---|
| Regular | games finished | 10 | 50 | 250 |
| Lightning | drawings recognized at the first possible check | 1 | 10 | 50 |
| Photo Finish | drawings recognized with 3 s or less left | 1 | 5 | 25 |
| Perfectionist | solo games with every round recognized | 5 | 15 | 50 |
| On a Roll | longest All you can draw streak in one game | 5 | 10 | 20 |
| Champion | multiplayer wins | 3 | 10 | 25 |
| Easy Expert | drawings recognized on Easy | 10 | 50 | 200 |
| Medium Expert | drawings recognized on Medium | 10 | 50 | 200 |
| Difficult Expert | drawings recognized on Difficult | 10 | 50 | 200 |
| Collector | different drawings recognized | 25 | 100 | 400 |
| Misunderstood Artist | drawings that ran out of time | 10 | 50 | 200 |

### One-time badges

| Badge | Condition |
|---|---|
| First Doodle | first recognized drawing |
| First Win | first multiplayer win |
| First Perfect Game | first solo game with every round recognized |
| Speed Sweep | every round of a finished Points challenge game (at least three) recognized within 10 s |
| Full House | win a match with four players |
| Comeback (secret) | win a Points challenge match after being strictly last after round 1 |
| All-Rounder | a perfect game or a win on each of Easy, Medium and Difficult |
| Specialist | recognize the same drawing five times |
| Nemesis Defeated (secret) | recognize a drawing that was missed at least three times before |
| Easy Collection | all 150 Easy drawings recognized at least once |
| Medium Collection | all 300 Medium drawings recognized at least once |
| Difficult Collection | all 500 Difficult drawings recognized at least once |
| Master Collector | all 950 drawings recognized at least once |

Rule details:

- "First possible check" means recognized before the second scheduled check:
  elapsed time below the difficulty's first delay plus one interval (6 / 7 / 8 s).
- Misunderstood Artist counts only rounds that ran out of time, not skips or writing.
- Secret badges show as "?" until earned.
- Earned levels never decrease. Each badge that rises waits as unseen at its new level
  until the ceremony shows it. A badge that crosses several levels before its ceremony
  shows only the highest, matching the one pin per badge on the hat.

## 7. Badge ceremony

**Confirmed**

- Badges are Bavarian hat pins on Player 1's felt hat. The hat shows one pin per
  badge at its highest level; bronze, silver and gold for levelled badges and a
  blue-and-white enamel finish for one-time badges.
- During a game, a round that earns a badge shows only a silent rosette on its result
  card. The ceremony runs after the game, once the final results and the result cue
  are done, on this device only. Missed ceremonies replay on Home.
- Sequence, synced to the ceremony cue (120 BPM): the pencil sketches the badge during
  the drum roll (0–3.1 s); colour, confetti and a haptic tap on the first brass hit
  (3.08 s); name and reason during the staccato chords (4.06–6.0 s); the pin lifts off on
  the closing hits (6.51 s, 6.995 s) and lands on the final note (7.495 s). Tapping skips
  after 1 s.
- Several badges share one ceremony: the first gets the full cue, each further badge and
  each level-up gets the short hit; more than three end with "and N more".
- Music off plays the animation silently; reduced motion fades instead of flying;
  TalkBack announces the badge.

### Music

Two cues, both from one ACE-Step 1.5 render, will be added in phase 3 as
`res/raw/badge_ceremony.mp3` (8.78 s) and `res/raw/badge_hit.mp3` (2.30 s, the three
closing hits cut at 6.485 s). Format: MP3, 48 kHz, stereo, 192 kbps, like the round cues.
Processing: trimmed after the ring-out, 0.6 s fade, two-pass loudnorm to −13 LUFS with a
−2 dBTP ceiling.

Render settings: text2music, seed 261212021 (first of a batch of two), 12 s requested,
F major, 120 BPM, 4/4, lyrics `[Instrumental]`, 50 steps, guidance 7.0, Think on.
Caption:

> A brief complete instrumental musical sting for a funny drawing game, played when a
> player receives a small medal. A crisp snare drum roll builds for two seconds, then a
> small Bavarian brass band plays a short jaunty three-note trumpet pickup into a bright
> definitive final major chord with trombones and a bouncy round tuba, topped by a
> shimmering cymbal crash that rings out naturally. Playful, proud and slightly comical,
> cartoon charm, smaller and quicker than a victory fanfare. Warm acoustic instruments.
> F major, 120 BPM, four-quarter time. No vocals, no singing, no cheering or crowd, no
> speech.

## 8. Implementation

| Part | Location |
|---|---|
| Played game and round records, statistics reducer | `game/PlayerStats.kt` |
| Badge rules and levels | `game/Badges.kt` |
| Recording once per game, local observer | `game/PlayerStatsRecorder.kt` |
| Nearby match conversion and observer | `game/multiplayer/MultiplayerPlayerStats.kt` |
| Text codec | `data/PlayerStatsCodec.kt` |
| SharedPreferences storage | `data/PlayerStatsRepository.kt` |

- Local games are observed through `GameViewModel.state`: a finished game is recorded
  when all turns are finished; a game that returns Home unfinished is recorded as ended
  early. Nearby matches are observed through `MultiplayerViewModel.state`: a committed
  final outcome records the match; a match that disappears uncommitted counts as ended
  early.
- Every record carries a key (`localSessionId` or `matchId`). The last 32 keys are kept,
  so a restored result never counts twice.
- Storage is one versioned text value in the private `player_stats` preferences file.
  Unknown or damaged lines are skipped.

## 9. Phases

1. Statistics, badge rules, storage, recording and unit tests. Nothing visible.
2. Awards screen: hat and badge grid, statistics filters, Drawings tab, reset with
   confirmation, Home entry with an unseen-badge dot. It became the profile page
   ([profile plan](profile-plan.md), part B); the reset is deferred.
3. Ceremony on the result screens, cue playback after the result cue, badge artwork.
4. Translations for all 11 locales, privacy policy wording ("statistics and badges") in
   every locale and the online version, screenshots.
