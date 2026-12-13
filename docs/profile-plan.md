# Player profile plan

Status: part A (profile, first start, fixed Player 1) and part B (profile page) in review.
Date: 2026-12-12.

Statistics and badges belong to Player 1, the person who owns the device
([awards plan](awards-plan.md)). The profile makes that person visible: a nickname and
a symbol that every game, lobby and badge uses.

## Decisions

- **First start.** Before Home, a page asks for a nickname and one of the eight
  Bavarian symbols. The name is required. Installs from before the page see it once,
  filled in with the name and symbol they already had.
- **Storage.** The name and symbol keep their old keys in the `players` preferences
  (`name_0`, `nearby_symbol`), so nothing is lost. The `profile` preferences file
  records only that the first-start page was answered.
- **Starting a game.** Player 1 is fixed. All you can draw is solo and starts straight
  from Play. Points challenge asks for the number of players and the guests' nicknames;
  Player 1 is shown with their symbol but not edited there.
- **Nearby play.** The lobby shows the profile read-only, with a hint to change it on
  Home. Name, symbol and lobby name stay fixed for the whole session. When another
  player in a joined lobby wears the same symbol, the host still hands out a free one
  for that lobby only; the saved symbol does not change. Devices on older versions may
  still send renames, so the host keeps accepting them.
- **Editing.** Home shows Player 1's symbol and name beside About at the bottom of
  the menu card, where they cost no height: Home must still fit a phone without
  scrolling. Tapping them opens the profile page; its Edit button opens the same
  editor dialog. A dot on the symbol shows while badges are unseen.
- **Guests** (players 2–4) have names only and earn no statistics.

## Parts

| Part | Content |
|---|---|
| A | Profile storage, first-start page, Home edit dialog, fixed Player 1 in the setup dialog and the lobby, tests. |
| B | Profile page: a top row with symbol, name and edit above three tabs (badges with the hat and a pin grid, drawings, statistics), each fitting a Galaxy S25 without scrolling, the statistics also with counts of up to four digits (larger histories may scroll on the S25, with no word broken and nothing cut off); Home entry with an unseen-badge dot. |
| C (optional) | Symbols for pass-and-play guests. Local players are plain names in `GameState`, the saved local game and the game header, so this touches the checkpoint format. |
| D | Privacy policy wording (symbol used in all games), store screenshots and listing text. |

## Tests

Every instrumentation test starts with the profile marked as set up:
`KritzelGuessTestRunner` writes the mark before the app starts. `ProfileSetupTest`
clears it to test the first-start page, editing on the profile page and how games start.
`ProfilePageTest` and `ProfileLayoutTest` cover the badges, statistics, drawings and
layouts on phones and tablets; `ProfileLayoutTest` fails if a tab scrolls on the S25 or a
tablet, except the statistics of a history with five-digit counts on the S25.
