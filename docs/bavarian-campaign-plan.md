# Bavarian campaign

**Design draft · 19 December 2026** · [Roadmap](roadmap.md)

The campaign is the first development priority. The design below is a proposal
for discussion. The route, rules, artwork, release version and scope are open.
Start with a paper walkthrough of one farm before writing game code.

[First visit](#a-first-visit-screen-by-screen) · [Farm pilot](#the-farm-pilot) ·
[Route and prompts](#candidate-journey) · [Work in order](#work-in-order) ·
[Open decisions](#decisions-for-the-next-discussion)

## The experience

A child opens a map of Bavaria. There is a little farm in the Allgäu, but the
meadow is empty. The robot asks for a rabbit. The child draws on the game's
usual paper. Back at the farm, the rabbit with the enormous ears they just drew
is sitting in the grass. Tomorrow it will still be there.

The destination should be worth revisiting even after the next stop opens.
The reward is seeing a place gradually fill with the player's own drawings.
A short request from the robot gives each drawing a purpose. A child who
cannot read should be able to follow the pictures and spoken prompts alone.

**Proposed scope.** One local journey for Player 1, offline, untimed, with
unlimited attempts. Use the existing 950 prompts, local recognition and drawing
tools. Leave competitive modes, nearby play, Practice and the existing profile
collection unchanged. No accounts, photo imports, sharing or new model.

## A first visit, screen by screen

| Screen | What the player sees and does | Where they go next |
| --- | --- | --- |
| Home | Open **Bavarian journey**. Keep the existing quick-play choices and profile easy to reach. | First visit opens the map at the farm. Later visits offer **Continue** or **Map**. |
| Map | A dotted route joins illustrated landmarks. The farm is open. Later stops show a lock and the preceding stop needed to open them. | Tap the farm or select it from an equivalent list. |
| Farm | The robot asks, “Who lives in this meadow?” Three empty places have small picture cues. The rabbit is highlighted. | Tap the suggested place or choose any open one. |
| Drawing | See and, if enabled, hear “Rabbit”. Draw on blank paper. Undo, clear, replay the word or ask for an example. | A correct guess opens a preview. A wrong guess leaves the paper available. |
| Preview | See the actual rabbit in its place in the meadow. | **Place it** saves the picture. **Draw again** starts over. **Back** leaves the saved scene intact. |
| Return | See the rabbit and two remaining places. Each can be selected directly. | Draw the pig and fence in either order, or leave and return later. |
| First stamp | With all three places filled, see a cowbell stamp and the path to Lake Constance. | Choose **Travel on**, **Keep drawing here** or **Map**. The player decides when to leave. |

All quoted text and labels are examples. Decide the wording and navigation
in the storyboard. Use Android string resources for anything that ships.

## Progression and rewards

Each stop has three stages of three prompts. The stage names are working titles.

| Stage | Prompt pool | Opens when | What completing it does |
| --- | --- | --- | --- |
| Discover | Easy | The destination opens | Earn the destination stamp, open Explore here and the next destination. |
| Explore | Medium | Discover is complete here | Open Master here and add a second detail to the stamp. |
| Master | Difficult | Explore is complete here | Finish the stamp and mark the scene complete. |

- A stage is complete when its three distinct places are filled. Redrawing a
  place never adds another completion. Stage order is local to each destination.
- The player can reach the summit through Easy alone. The last Discover stage
  completes the journey and shows the whole route with the player's stamps.
  Keep all destinations open afterward.
- With twelve stops, the shortest journey takes **36 placements**. Completing
  all **36 stages** takes **108 placements**, including the first 36.
- Keep the twelve souvenir stamps on a passport page reached from the map.
  Each stop has one stamp with three levels of detail. Label the progress so
  it makes sense without color. No separate points, lives or leaderboards.
- A possible **Bavarian Explorer** badge for all 108 places is a separate
  decision. Try the passport first and leave the existing hat and badge rules
  alone for the pilot.

### What happens when the robot keeps guessing wrong?

The biggest open question is whether a single difficult sketch can block travel.
For the storyboard, try these rules.

1. Let the player keep drawing after a wrong guess. Show an optional example
   on request. Closing it restores the same drawing. A hint costs nothing.
2. **Try later** returns to the scene and leaves that place empty. The player
   can pick another open prompt. Never count a skip as a recognized drawing.
3. **Proposed escape route.** In Help, offer **Use my drawing** after a stroke.
   The player previews and places their own sketch even if the robot missed it.
   This fills the place for travel and stamps. Record how it was placed and
   never display a false recognition or substitute the reference picture.
4. An empty canvas cannot fill a place. A later successful redraw can replace
   an assisted picture. Players keep their unlocked stops and stamps.

In a second walkthrough, require the robot to recognize all three drawings.
If children regularly need help for the same object, replace the prompt before
making recognition rules more permissive. No changes to the classifier are planned.

## The farm pilot

The farm should work as a picture at every stage, including when a player
stops after the first three drawings. Paint the hills, path, grass, hedges
and patches of sky. Leave the nine subjects for the player to supply.

| Stage | Prompt | Place in the scene | What to check in a sketch review |
| --- | --- | --- | --- |
| Discover | Rabbit | Front left, beside a tuft of grass | Tall ears have room above the head. |
| Discover | Pig | Front right, beside a puddle | A wide body and curled tail stay visible. |
| Discover | Fence | Across the front center behind the path | A long fence never crosses either animal. |
| Explore | Cow | Left pasture | A small head or large horns still read clearly. |
| Explore | Chicken | Center beside a feed patch | A tiny bird remains visible on a phone. |
| Explore | Tractor | Right side of the farm track | Wheels rest on the ground whichever way it faces. |
| Master | Barn | Upper left at the edge of the meadow | The roof stays clear of the hills. |
| Master | Chicken coop | Upper center behind the chicken | Separate the two buildings visually. |
| Master | Silo | Upper right behind the tractor | Allow tall, narrow drawings without clipping. |

Suggested robot requests for each stage are “Who lives in this meadow?”,
“Can you help with the morning chores?” and “Where will everyone sleep?”
Test whether a picture of the missing object and one spoken word are enough.
If the story does not help the child understand the task, shorten it.

### How a drawing fits the picture

- Give each place a stable identity, a reserved rectangle, an anchor and a
  drawing order. Define these relative to the illustration. Use a ground
  anchor for animals and buildings, a center anchor for floating objects.
- Fit the outer ink bounds including the brush into the rectangle, preserve
  proportions and keep the player's orientation. Never stretch a rabbit to
  fit the space. Use a quiet backing or a thin light outline for contrast.
- Keep the illustration, cues and example completely outside the model input.
  Only the player's strokes go to recognition. Render the placed ink on a
  transparent layer so it does not cover the field with a white square.
- Show a full scene after every placement. Try a closer view of the current
  stage on small screens. Keep a list of the open prompts available so
  children never need to hit a tiny part of the picture or drag a drawing.
- Check wide, tall, off-center and sparse drawings, including pictures that
  were recognized before the player finished all the details. In the first
  design, let them retry from the preview. Test whether a finishing step
  after recognition would be worth the extra interaction.

## Candidate journey

This is a content worksheet. The numbers specify play order for discussion.
The map can be stylized. Review geography, regional details and the route
before commissioning illustrations. Each row proposes one scene and stamp.
The three prompt columns use exact catalog IDs so the selection can be checked.
Players see localized names.

| Stop | Scene goal | Discover · Easy | Explore · Medium | Master · Difficult | Stamp |
| --- | --- | --- | --- | --- | --- |
| 1. Allgäu | Bring the animals back to the meadow | `rabbit`, `pig`, `fence` | `cow`, `chicken`, `tractor` | `barn`, `chicken_coop`, `silo` | Cowbell |
| 2. Lake Constance | Open the lakeside pier | `fish`, `sun`, `kite` | `rowboat`, `lifebuoy`, `duck` | `lighthouse`, `sailboat`, `seagull` | Beacon |
| 3. Neuschwanstein | Get the castle ready for its guests | `crown`, `key`, `flag` | `knight`, `horse`, `bell` | `castle`, `carriage`, `chandelier` | Crown |
| 4. Augsburg | Wake up the fountain square | `bicycle`, `clock`, `window` | `fountain`, `bench`, `streetlight` | `tram`, `water_pump`, `gargoyle` | Water wheel |
| 5. Munich | Set up the fair and its band | `pretzel`, `heart`, `apron` | `maypole`, `ferris_wheel`, `tuba` | `schuhplattler_dancer`, `roller_coaster`, `double_bass` | Gingerbread heart |
| 6. Chiemsee | Prepare an island picnic by the water | `bucket`, `flower`, `tree` | `fishing_pole`, `life_jacket`, `dragonfly` | `paddle_steamer`, `swan`, `water_lily` | Water lily |
| 7. Berchtesgaden | Follow tracks to a mountain hut | `footprint`, `cloud`, `backpack` | `goat`, `deer`, `alpine_hut` | `waterfall`, `ibex`, `marmot` | Ibex |
| 8. Regensburg | Deliver a postcard by the river | `house`, `mailbox`, `door` | `postcard`, `camera`, `kick_scooter` | `church`, `pigeon`, `cargo_bicycle` | Postmark |
| 9. Nuremberg | Light the winter market | `snowflake`, `candle`, `gift` | `gingerbread_man`, `lantern`, `carousel` | `snow_globe`, `cookie_cutter`, `hot_chocolate` | Lantern |
| 10. Würzburg | Bring in the hillside harvest | `grapes`, `apple`, `pear` | `barrel`, `beehive`, `sunflower` | `trellis`, `ladybug`, `butterfly` | Grape leaf |
| 11. Bavarian Forest | Find the animals in the trees | `mushroom`, `leaf`, `hedgehog` | `fox`, `squirrel`, `owl` | `woodpecker`, `stag_beetle`, `fir_tree` | Pine cone |
| 12. Zugspitze | Finish the journey above the clouds | `mountain`, `snowman`, `sled` | `cable_car`, `skis`, `snowboard` | `summit_cross`, `glacier`, `edelweiss` | Edelweiss |

### Evidence for this selection

The 108 candidates are distinct. Each belongs to the indicated
[Easy](../KritzelGuess/src/main/assets/ml/easy.txt),
[Medium](../KritzelGuess/src/main/assets/ml/medium.txt) or
[Difficult](../KritzelGuess/src/main/assets/ml/hard.txt) pool and has an example
and a name in each of the eleven app languages.

All 108 appear in the top five for their finished reference traces in each
of the three [archived Android placement reports](../datasets/drawing-placement/README.md).
Eight farm traces ranked first. Pig ranked second behind piggy bank. Start
the introduction with rabbit. Include pig in the first test of recovery after
a wrong guess. Watch pretzel in Munich, which ranked fourth even on Easy.

The [historical reports](../datasets/drawing-placement/reports.zip) rank
76 of the 108 first on each display. Two tempting choices missed the top
five on all three. For Augsburg, try a water pump in the fountain square
in place of the marionette (sixth). At Chiemsee, use a fishing pole in
place of the canoe (eighth).

These results describe completed reference traces. They cannot establish
whether children's freehand drawings will be recognized during play. In
particular, the pictured example may be more detailed than a child would draw.
Check freehand attempts before locking the route. Record replacement candidates
in the same difficulty and check the new scene composition with each change.

## Returning to the journey

| Situation | Proposed behavior |
| --- | --- |
| Revisit a filled place | View it or choose **Draw again**. Keep the original until the player accepts the replacement. |
| Finish another game with the same prompt | Keep both images independent. A new collection win cannot change a scene, and a campaign placement cannot overwrite a collection win. |
| Rename Player 1 or change the symbol or language | Keep the journey. Use the current profile and language when showing it. |
| Back during drawing | Offer to continue or leave the attempt if there is ink. Explain that only placed drawings are saved in the pilot. |
| Background or rotate | Pause speech and guessing while away. Preserve the active attempt while the session survives. Restore the scene and selected place after process death. |
| Close after the last placement | Save the picture and progress together before celebrating. Returning shows the earned stamp and open route even if the celebration was interrupted. |
| Storage is full or a write fails | Keep the previous scene and the new preview. Offer retry or cancel. Never show an unlock that was not saved. |
| Recognition engine unavailable | Keep saved scenes viewable. Offer retry and explain why a new attempt cannot start. A demo prediction cannot earn progress. |
| Clear the journey | Require confirmation, explain the scope and remove only campaign pictures and progress. Keep scores, badges, collection and other saved games. |

Store only the current placed picture for each place, the placement outcome,
the route revision and the last destination or place needed to resume. Derive
unlocks and stamps from the filled places. Use stable IDs independent of list
order and language so an update cannot move a child's pig to a different scene.
Plan how to retain old placements if an object changes in a future release.

Other people using the same profile on this device can see the scenes.
Use private app storage, consistent with the existing backup exclusions.
No raw stroke history, photos, tracking or network transfer is needed for saved
scenes. Explain visibility, retention and deletion in the player guide and
privacy information before release.

## Fit with the Android app

- **Game rules.** Keep campaign progression in the game package. Reuse the
  untimed interaction from [Practice](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/ui/PracticeScreen.kt)
  and the existing [guess scheduling](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/game/RoundTransitions.kt).
  Practice currently returns to the profile. Campaign attempts need their own
  destination and place to return to. A late guess from a discarded attempt
  must never complete the next one.
- **Recognition.** Keep the [model contract](../KritzelGuess/src/main/assets/ml/README.md)
  intact. Choosing nine objects for a scene changes which prompts are offered.
  All 950 answers still compete. Keep the usual drawing input and undo behavior.
- **Artwork.** Keep the map, scenery and placement cues in the UI. Reuse
  [drawing rendering](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/drawing/DrawingBitmapRenderer.kt)
  for the player's ink. Load only the active scene at full size. Measure
  memory, saved image size and app size on the farm before estimating all twelve.
- **Persistence.** Keep campaign saves separate from the interrupted local
  game and [drawing collection](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/data/DrawingCollectionRepository.kt).
  Confirm that entering and leaving the campaign preserves preferred difficulty,
  drawing time, auto-advance, pending scores and any recoverable regular game.
- **Accessibility.** Respect the existing read-aloud preference and offline
  voice availability. Provide replay, picture cues, localized descriptions,
  large touch targets and a clear focus order. Check large text, dark theme,
  reduced motion and a device with no matching voice installed.

## Work in order

| Step | Output | Decision before moving on |
| --- | --- | --- |
| 1. Agree on the rules | Answers to the questions below | Can a child finish the trip, and what should count as success? |
| 2. Storyboard the farm | Phone and tablet sketches of Home, map, empty farm, drawing, help, preview, first stamp and full farm | Can the player find the next action without reading a paragraph? Do all nine drawings have room? |
| 3. Test the idea on paper | Walk through a win, a stubborn wrong guess, leaving halfway and replacing a drawing | Choose the help rule, unlock rule, reward and handling of early recognition. Decide whether to build a pilot. |
| 4. Build one playable stop | One farm, nine prompts, one stamp and a map with a visible next destination | Verify the entire loop on Android before producing another location. |
| 5. Try it with players | Observe first-time and returning players, including younger children with a grown-up | Revise the prompts and controls. Decide whether the scene is rewarding enough to justify the remaining artwork. |
| 6. Expand in groups | First add a lake and a city to test new layouts. Then finish the agreed route. | Review each location on phone and tablet, including translations, art credits, storage and offline use. |

### How to judge the pilot

- Watch whether a first-time player can start the rabbit, recognize their own
  drawing in the meadow, choose the next place and find the route onward.
  Note where a grown-up had to explain a control.
- Observe a missed pig, a request for help and a redraw. Ask which drawing
  the player expects to see tomorrow. Reopen the app and check that expectation.
- Record anonymous counts of attempts, hints, assisted placements, abandoned
  prompts and later returns during supervised playtests. Keep observations
  local and leave personal details and children's pictures out of the notes.
- Revise before expanding if any child has no way forward, if a placement
  disappears, if a regular game changes, or if players cannot identify their
  own drawings in the finished scene.

For a later implementation, unit-test every unlock boundary, repeated placement,
replacement, interrupted saves, reset and migration. Exercise all nine prompts
through real local inference on a phone and tablet. Use the repository's
[device test procedure](../AGENTS.md) for measured touch traces and screenshots.
Verify saved scenes after relaunch, layout changes and loss of the process.
Check that standalone Practice, both scored formats and nearby play still
behave as before.

## Decisions for the next discussion

1. **The main reward.** Should children fill a landscape with their
   drawings, or would individual illustrated tasks work better? Start with
   the landscape in the farm storyboard.
2. **Recognition and help.** Should a child be able to place their own drawing
   when the robot is wrong? Should that place count toward travel and stamps?
3. **Progression.** Do three Easy placements per stop set the right pace? Should
   Explore and Master stay optional at every stop, including the summit?
4. **Ownership.** Is one journey per device enough for siblings? Should
   unfinished attempts survive closing the app as well as placed pictures?
5. **Rewards.** Are passport stamps enough? Should the final prize require
   visiting every stop or filling every place?
6. **Scope.** Which locations should be in the first release? Decide the
   route and release version after reviewing the farm.
