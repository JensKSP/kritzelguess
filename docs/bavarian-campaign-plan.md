# Picture journey campaign

**Design draft · updated 19 December 2026** · [Roadmap](roadmap.md)

The campaign is the first development priority. The [decisions so far](#decisions-so-far)
set the direction for a farm pilot. Everything after the farm stays open until
children have played it. Start with a paper walkthrough of the farm before
writing game code.

[First visit](#a-first-visit-screen-by-screen) · [When the robot is stuck](#when-the-robot-cannot-guess-the-drawing) ·
[Farm pilot](#the-farm-pilot) · [Places and prompts](#candidate-journey) ·
[Work in order](#work-in-order) · [Decisions](#decisions-so-far)

## The experience

A child opens a picture map. A path winds past a farm, a village, a forest and
a lake up to a fairy-tale castle. The farm has a house, apple trees and sheep,
but part of the meadow is empty. The robot asks for a rabbit. The child draws
on the game's usual paper. Back at the farm, the rabbit with the enormous ears
they just drew is sitting in the grass. Tomorrow it will still be there.

The destination should be worth revisiting even after the next stop opens.
The reward is seeing a place gradually fill with the player's own drawings.
A short request from the robot gives each drawing a purpose. A child who
cannot read should be able to follow the pictures and spoken prompts alone.

**Bavarian in feel, never by name.** The look, the music and many of the things to
draw are Bavarian. Think of farmhouses with flower balconies, blue and white
bunting, lederhosen and a maypole. The journey never mentions Bavaria or any real
town, river, lake, mountain or castle. This covers labels, robot lines, prompt
names and picture descriptions in every language. Bavaria must not appear in the
robot's [wrong guesses](#names-that-mention-bavaria) either. The stops are simply called
Farm, Village or Lake. **Picture journey** is a working title.

**Proposed scope.** One local journey for Player 1, offline, untimed, with
unlimited attempts. Use the existing 950 prompts, local recognition and drawing
tools. Leave competitive modes, nearby play, Practice and the existing profile
collection unchanged. No accounts, photo imports, sharing or new model.

## A first visit, screen by screen

| Screen | What the player sees and does | Where they go next |
| --- | --- | --- |
| Home | Open **Picture journey**. Keep the existing quick-play choices and profile easy to reach. | First visit opens the map at the farm. Later visits offer **Continue** or **Map**. |
| Map | A path joins six small pictures. Each shows its topic, such as a farmhouse, a hat with lederhosen, a sailboat or a castle. The farm is open. Later stops show a lock and the preceding stop needed to open them. | Tap the farm or select it from an equivalent list. |
| Farm | The robot asks, “Who lives in this meadow?” The house, trees and sheep are painted. Three gaps show the shape of what is missing. The rabbit is highlighted. | Tap the suggested place or choose any open one. |
| Drawing | See the shape beside the word and, if enabled, hear “Rabbit”. Draw on blank paper. Undo, clear, replay the word or open the example at any time. | After a correct guess, choose **Finish my drawing** or **See it in the meadow**. When the robot is stuck, it offers [three ways on](#when-the-robot-cannot-guess-the-drawing). |
| Preview | See the actual rabbit in its place in the meadow. | **Place it** saves the picture. **Draw again** starts a new attempt. **Back** leaves the saved scene intact. |
| Return | See the rabbit and two remaining places. Each can be selected directly. | Draw the pig and cat in either order, or leave and return later. |
| First stamp | With all three places filled, see a cowbell stamp. Three new places appear in the farm. | Choose **Travel on**, **Keep drawing here** or **Map**. In the pilot, **Keep drawing here** is the main choice and the village is a picture marked as coming later. |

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
- Show only the places of open stages. The farm looks finished after every stage
  and the next three places appear when their stage opens.
- The player can reach the castle through Easy alone. The last Discover stage
  completes the journey and shows the whole route with the player's stamps.
  Keep all destinations open afterward.
- With six stops, the shortest journey takes **18 placements**. Completing
  all **18 stages** takes **54 placements**, including the first 18.
- Keep the six souvenir stamps on a passport page reached from the map.
  Each stop has one stamp with three levels of detail. Label the progress so
  it makes sense without color. No separate points, lives or leaderboards.
- A possible badge for all 54 places is a separate
  decision. Try the passport first and leave the existing hat and badge rules
  alone for the pilot.

### When the robot cannot guess the drawing

The robot only guesses answers that match the drawing well enough. It tries
them one by one, then stays quiet until the drawing changes. This is the rule in
every mode. Waiting never wins, so a child whose sketch does not match is stuck
without help. In the [sketch check](#evidence-for-this-selection), about one in
seven Easy sketches had no matching guess. Expect more with children.

1. The robot counts as stuck when the pen is up, the latest drawing has been
   checked, no guess is waiting and the paper has been quiet for five seconds.
   Without the pause, help would pop up again and again while the child is still
   drawing.
2. It then says it cannot tell. A speech bubble beside the paper shows three
   choices with pictures. **Keep drawing**, **Show an example** and
   **Use my drawing**. The bubble never covers the paper. A new stroke closes it.
3. The same choices are always behind the help button. The example and the spoken
   word work on empty paper, because a child may not know what a silo is. Only
   **Use my drawing** needs ink. Closing the example restores the same drawing.
4. **Use my drawing** opens the preview with the child's own sketch. It fills the
   place and counts for travel and stamps. The scene and passport look the same as
   after a correct guess. The app records the difference only for playtest counts.
   Never claim that the robot recognized the drawing or substitute the example.
5. **Back** keeps the unfinished drawing at its place. The child can pick another
   place. A skipped prompt never counts as filled.
6. An empty canvas cannot fill a place. A later redraw can replace any picture,
   guessed or not. Players keep their unlocked stops and stamps.

Wait three seconds before the first guess at every stage, as Easy does now.
Practice starts guessing at once, which is too early for a picture worth keeping.

A child could fill the journey with quick marks this way. Accept that for the
pilot and watch whether it happens. If children regularly need help with the same
object, replace the prompt before making recognition more permissive. No changes
to the classifier are planned.

### Finishing a recognized drawing

The robot can name the rabbit before it has a body. The drawing is the reward,
so a correct guess must not take the pencil away.

- Hold a correct guess until the pen lifts. Celebrate beside the paper.
- Offer **Finish my drawing** and **See it in the meadow**. **Place it** appears
  only in the preview.
- The success is final for this attempt. Extra lines cannot undo it and the robot
  stops guessing. Undo removes only the lines added since. Hide **Clear**.
- The preview and the saved picture show the finished drawing.
- **Draw again** starts a new attempt that the robot has to guess again. The
  placed picture stays until the player accepts the new one.

## The farm pilot

The farm should work as a picture at every stage, including when a player
stops after the first three drawings. It should also look alive before the first
one. Paint a farmhouse, apple trees, firs, sheep, hay, hills, a path, a fence and
a puddle. Leave the nine subjects for the player to supply.

### What is painted and what is drawn

- Paint houses, trees and animals into every scene. Use soft, flat colors without
  ink outlines. The player's drawings are the only dark lines. That keeps them
  easy to find.
- Never paint an object that is a prompt of the same scene. The farm has no
  painted cow, and the lake has no painted duck.
- Painted items carry what is hard to recognize or draw, such as a row of
  houses, a boathouse or the castle itself.
- Keep painted items clear of the nine gaps. Check each scene empty, after every
  stage and full.

| Stage | Prompt | Place in the scene | What to check in a sketch review |
| --- | --- | --- | --- |
| Discover | Rabbit | Front left, beside a tuft of grass | Tall ears have room above the head. |
| Discover | Pig | Front right, beside a puddle | A wide body and curled tail stay visible. |
| Discover | Cat | Front center, on the path | The example shows only a face. A face must not look cut off. |
| Explore | Cow | Left pasture | A small head or large horns still read clearly. |
| Explore | Chicken | Center beside a feed patch | A tiny bird remains visible on a phone. |
| Explore | Tractor | Right side of the farm track | Wheels rest on the ground whichever way it faces. |
| Master | Barn | Upper left at the edge of the meadow | The roof stays clear of the hills. The example is an American barn. Redraw it to match the painted farmhouse. |
| Master | Chicken coop | Upper center behind the chicken | Separate the two buildings visually. The example includes a hen. Redraw it without one. |
| Master | Silo | Upper right behind the tractor | Allow tall, narrow drawings without clipping. Young children may not know the word. |

Suggested robot requests for each stage are “Who lives in this meadow?”,
“Can you help with the morning chores?” and “Where will everyone sleep?”
Keep `pitchfork` as a spare for the Master stage. Its example needs work too.
Test whether the shape of the missing object and one spoken word are enough.
If the story does not help the child understand the task, shorten it.

### How a drawing fits the picture

- Give each place a stable identity, a reserved rectangle, an anchor and a
  drawing order. Define these relative to the illustration. Use a ground
  anchor for animals and buildings, a center anchor for floating objects.
- Fit the outer ink bounds including the brush into the rectangle, preserve
  proportions and keep the player's orientation. Never stretch a rabbit to
  fit the space. Use a quiet backing or a thin light outline for contrast.
- Scaling changes the line width. A drawing that fills the paper ends up with
  hairlines in a small place, and a tiny one with fat lines. Set a minimum line
  width and a maximum enlargement. Try both at real phone size in the storyboard.
- Keep the illustration, cues and example completely outside the model input.
  Only the player's strokes go to recognition. Render the placed ink on a
  transparent layer so it does not cover the field with a white square.
- Show a full scene after every placement. Try a closer view of the current
  stage on small screens. Keep a list of the open prompts available so
  children never need to hit a tiny part of the picture or drag a drawing.
- Check wide, tall, off-center and sparse drawings, including pictures that
  were recognized early. In the storyboard, try **Finish my drawing** with a
  rabbit that the robot named before its body was drawn.

## Candidate journey

The first release has six stops. This is a content worksheet. The numbers specify
play order for discussion. The order starts close to home and ends at the fairy-tale
castle. Each row proposes one scene and stamp. The three prompt columns use exact
catalog IDs so the selection can be checked. Players see localized names.

| Stop | Scene goal | Discover · Easy | Explore · Medium | Master · Difficult | Painted from the start | Stamp |
| --- | --- | --- | --- | --- | --- | --- |
| 1. Farm | Bring the animals back to the meadow | `rabbit`, `pig`, `cat` | `cow`, `chicken`, `tractor` | `barn`, `chicken_coop`, `silo` | Farmhouse, apple trees, sheep, hay | Cowbell |
| 2. Village | Get ready for the village festival | `pretzel`, `ladder`, `flower` | `maypole`, `accordion`, `gingerbread_heart` | `church`, `stork`, `cuckoo_clock` | Inn, linden tree, geese, bunting | Flower garland |
| 3. Traditional clothes | Put together a festive outfit | `hat`, `sock`, `button` | `dress`, `lederhosen`, `boot` | `sewing_machine`, `coat_rack`, `pocket_watch` | Tailor's shop with shelves, mirror, sleeping dog | Feathered hat |
| 4. Forest | Find who lives between the trees | `mushroom`, `leaf`, `snail` | `deer`, `fox`, `ant` | `stag_beetle`, `spider_web`, `butterfly` | Fir trees, log, owl, hunter's lookout | Pine cone |
| 5. Lake | Open the jetty for summer | `sun`, `kite`, `ice_cream_cone` | `rowboat`, `duck`, `life_jacket` | `sailboat`, `swan`, `water_lily` | Boathouse, jetty, reeds, fir trees | Anchor |
| 6. Fairy-tale castle | Get the castle ready for a feast | `crown`, `key`, `flag` | `knight`, `sword`, `witch` | `pegasus`, `carriage`, `spell_book` | Castle, rose bushes, pond, doves | Crown |

The six scenes need six different layouts: a meadow, a street, a room, trees, water
and a hill. The traditional clothes stop is set in a tailor's shop, so there is a
room to fill. The village has a festival with music, sweets and a maypole.

### Places for later

These four are first ideas. They are not part of the first release.

| Stop | Scene goal | Discover · Easy | Explore · Medium | Master · Difficult | Painted from the start | Stamp |
| --- | --- | --- | --- | --- | --- | --- |
| River | Spend a morning by the water | `fish`, `worm`, `bucket` | `canoe`, `fishing_pole`, `dragonfly` | `fish_hook`, `cattail`, `mosquito` | Watermill, stone bridge, geese, willow | Fishing float |
| Town | Set up market day | `bicycle`, `apple`, `clock` | `shopping_basket`, `carousel`, `bell` | `rocking_horse`, `snow_globe`, `pigeon` | Timber houses, stalls, fountain, dog | Lantern |
| City | Get the streets moving | `bus`, `car`, `stop_sign` | `ferris_wheel`, `kick_scooter`, `excavator` | `tram`, `tower_crane`, `cargo_bicycle` | Tall houses, domed towers, park trees | Tram ticket |
| Mountains | Follow the tracks up to the hut | `footprint`, `snowman`, `sled` | `goat`, `cable_car`, `skis` | `eagle`, `summit_cross`, `edelweiss` | Peaks, mountain hut, firs, sheep | Walking stick |

A new place joins the path before the castle, so the castle stays the finale.
Adding one never locks a stop that a player has already opened. Save the opened
stops for that, because the filled places alone cannot tell. Town and village
are similar. The town needs its market square, and the city its trams, cranes and
tall buildings, to look different.

### Names that mention Bavaria

The robot can guess any of the 950 words, so a name can appear in the journey
even if no scene asks for it. A misread hat could become “Bavarian hat”. Eight
words mention Bavaria in at least one language, with 44 names in ten languages.
They are `lederhosen`, `bavarian_hat`, `haferl`,
`bavarian_painted_house_facade`, `bavarian_whip`, `schuhplattler_dancer`,
`wolpertinger` and `traditional_hunting_dagger`.

Give them neutral names in the whole app before the farm pilot. Separate names for
the journey would need a second list in every language and could confuse players who
know the other one. Keep the catalog IDs and the model data unchanged. Landmarks
such as the Eiffel Tower can stay. They appear only as a wrong guess.

### Evidence for this selection

The 54 prompts are distinct. Each belongs to the indicated
[Easy](../KritzelGuess/src/main/assets/ml/easy.txt),
[Medium](../KritzelGuess/src/main/assets/ml/medium.txt) or
[Difficult](../KritzelGuess/src/main/assets/ml/hard.txt) pool and has an example
and a name in each of the eleven app languages.

**Sketch check.** On 19 December the bundled model scored the freehand sketches
from the [catalog study](../datasets/catalog-950/top5/README.md). They cover 26 of
the 54 prompts, with 10 or 20 sketches each. A sketch counts if the target has
at least 2% of the relative confidence, the limit for a guess.

| Pool | Sketches with a possible guess | Prompts without sketches |
| --- | --- | --- |
| Easy | 127 of 150 (85%) | 4 of 18 |
| Medium | 58 of 80 (73%) | 11 of 18 |
| Difficult | 24 of 50 (48%) | 13 of 18 |

Read these numbers as optimistic.

- Many words were picked using these same sketches. Some of the sketches were
  also used to build the catalog.
- Ten sketches per prompt only show large differences. Most are QuickDraw
  sketches, some of which end at the first correct guess. None are known to come
  from children.
- More than half of the prompts have no sketches. Among them are the words that
  carry the look, such as `lederhosen`, `dress`, `maypole` and `pretzel`. On the
  farm, `chicken_coop` and `silo` have none.
- The scoring script and the results per sketch are not in the repository yet.
  Add them when the first children's sketches are scored. Keep the children's
  drawings private and commit only the scores.

| Watch | Result | What to do |
| --- | --- | --- |
| `tractor`, `barn` | 3 of 10 each | Keep on the farm and use them to test the help choices. |
| `church` | 4 of 10 | Keep a replacement from the same pool ready. |
| `pretzel`, `maypole` | No sketches, example at 4% or less | Collect freehand sketches before deciding. `pretzel` matters most because it is on the main path. |
| `carriage` | No sketches, example at 5% | Collect freehand sketches before deciding. |

**Example pictures.** The three [archived Android placement reports](../datasets/drawing-placement/README.md)
traced every example on screen. All 54 reached the top five on each
display and 43 ranked first. These reports predate the 2%
limit. The [historical data](../datasets/drawing-placement/reports.zip) describes
finished traces and says nothing about a child's drawing.

Check freehand attempts by children before locking each stop. Record replacement
candidates in the same difficulty and check the scene with each change.

## Returning to the journey

| Situation | Proposed behavior |
| --- | --- |
| Revisit a filled place | View it or choose **Draw again**. Keep the original until the player accepts the replacement. |
| Finish another game with the same prompt | Keep both images independent. A new collection win cannot change a scene, and a campaign placement cannot overwrite a collection win. |
| Rename Player 1 or change the symbol or language | Keep the journey. Use the current profile and language when showing it. |
| Back during drawing | Keep the unfinished drawing at its place and return to the scene. No question to read. Tapping the place continues the drawing. |
| Background or rotate | Pause speech and guessing while away. Save the active attempt when the app leaves the foreground. Restore the scene, place and drawing even after process death. |
| Close after the last placement | Save the picture and progress together before celebrating. Returning shows the earned stamp and open route even if the celebration was interrupted. |
| Storage is full or a write fails | Keep the previous scene and the new preview. Offer retry or cancel. Never show an unlock that was not saved. |
| Recognition engine unavailable | Keep saved scenes viewable. Offer retry and explain why a new attempt cannot start. A demo prediction cannot earn progress. |
| Clear the journey | Require confirmation, explain the scope and remove only campaign pictures and progress. Keep scores, badges, collection and other saved games. |

Store the current picture and at most one unfinished drawing for each place,
the placement outcome, the route revision and the last destination or place
needed to resume. For an unfinished drawing, also store whether the robot
already guessed it and how many strokes it had then. Otherwise reopening the
app could lose the success or let undo remove protected lines. Save strokes
without timing instead of a finished image. They stay sharp on every screen and
can be fitted again if a place changes. Derive new unlocks and stamps from the
filled places. Use stable IDs independent of list order and language so an
update cannot move a child's pig to a different scene. Plan how to retain old
placements if an object changes in a future release.

Other people using the same profile on this device can see the scenes.
Use private app storage, consistent with the existing backup exclusions.
No stroke timing, replays, photos, tracking or network transfer is needed for saved
scenes. Explain visibility, retention and deletion in the player guide and
privacy information before release.

## Fit with the Android app

- **Game rules.** Keep campaign progression in the game package. Reuse the
  untimed interaction from
  [Practice](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/ui/PracticeScreen.kt)
  and the existing [guess
  scheduling](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/game/RoundTransitions.kt).
  Practice currently returns to the profile. Campaign attempts need their own
  destination and place to return to. A correct guess ends a round today and
  locks the paper. **Finish my drawing** needs a state that accepts ink without
  guessing.
  [GameViewModel.kt](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/game/GameViewModel.kt)
  has 494 of its 500 allowed lines and owns the paper, the sampling and the
  recognition engine. Move these into a shared drawing session first. Then the
  campaign can have its own view model without loading a second engine. A late
  guess from a discarded attempt must never complete the next one.
- **Recognition.** Keep the [model
  contract](../KritzelGuess/src/main/assets/ml/README.md) intact. Use one engine
  for the whole app. The game rules need a new signal for a stuck robot and a
  way to hold a correct guess until the pen lifts. Today a correct guess ends
  the stroke in progress. Choosing nine objects for a scene changes which
  prompts are offered. All 950 answers still compete. Keep the usual drawing
  input and undo behavior.
- **Artwork.** Keep the map, scenery and placement cues in the UI. Reuse
  [drawing
  rendering](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/drawing/DrawingBitmapRenderer.kt)
  for the player's ink. It can draw strokes without a white background, but it
  keeps the empty paper around them. Cropping to the ink is new work. Load only
  the active scene at full size. Measure memory, the size of saved drawings and
  app size on the farm before estimating all six.
- **Persistence.** Keep campaign saves separate from the interrupted local
  game and the [drawing collection](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/data/DrawingCollectionRepository.kt).
  The collection ignores failed writes, so its code cannot offer a retry.
  Confirm that entering and leaving the campaign preserves preferred difficulty,
  drawing time, auto-advance, pending scores and any recoverable regular game.
- **Home.** Every Home control has to fit a Galaxy S25 without scrolling. Player
  1 and About already share a row for that reason. The storyboard must show
  where **Picture journey** goes and what makes room for it.
- **Text and speech.** One request per stage makes 18 robot lines in eleven
  languages. Write the farm's three first. They must work when read aloud by the
  device, because the youngest players cannot read them.
- **Unfinished work.** Keep the pilot in debug builds until it passes the
  playtest. A store release must not show a map that leads nowhere.
- **Accessibility.** Respect the existing read-aloud preference and offline
  voice availability. Provide replay, picture cues, localized descriptions,
  large touch targets and a clear focus order. Check large text, dark theme,
  reduced motion and a device with no matching voice installed.

## Work in order

| Step | Output | Decision before moving on |
| --- | --- | --- |
| 1. Agree on the rules | [Decisions so far](#decisions-so-far) | Done for the pilot. Revisit after the playtest. |
| 2. Storyboard the farm | Phone and tablet sketches of Home, map, empty farm, drawing, the robot's three choices, finishing, preview, first stamp and full farm | Can the player find the next action without reading a paragraph? Does Home still fit? Do all nine drawings have room? |
| 3. Test the idea on paper | Walk through a win, a drawing the robot cannot guess, an early guess, leaving halfway and replacing a drawing. Collect about ten paper sketches by children for each farm word and score them. | Are the help choices and **Finish my drawing** clear? Which farm words need replacing? Decide whether to build a pilot. |
| 4. Settle the artwork | Name who draws the scenes, map and stamps, with license and credit. Draw the farm with its painted items, the gaps and one stamp. Redraw the weak farm examples. | Does the style suit children's line drawings? Can children tell painted items from things to draw? Estimate the other five scenes from the farm. |
| 5. Prepare the code | A shared drawing session taken out of `GameViewModel` with no change for players. Neutral names for the eight words that mention Bavaria. | All existing games and Practice behave as before. Only one engine is loaded. No name in any language mentions Bavaria. |
| 6. Build one playable stop | One farm, nine prompts, one stamp and a map with a visible next destination | Verify the entire loop on Android before producing another location. |
| 7. Try it with players | Observe first-time and returning players, including younger children with a grown-up | Revise the prompts and controls. Decide whether the scene is rewarding enough to justify the remaining artwork. |
| 8. Finish the first release | Add the other five stops, two or three at a time in the order of the map. | Review each location on phone and tablet, including prompts, example pictures, translations, art credits, storage and offline use. |

### How to judge the pilot

- Watch whether a first-time player can start the rabbit, recognize their own
  drawing in the meadow, choose the next place and notice when new places open.
  Note where a grown-up had to explain a control.
- Observe a drawing the robot cannot guess, a request for help and a redraw.
  Tractor and barn are the likeliest misses on the farm. Ask which drawing
  the player expects to see tomorrow. Reopen the app and check that expectation.
- Record anonymous counts of attempts, hints, abandoned prompts, later returns
  and placements through **Use my drawing** during supervised playtests. Keep
  observations local and leave personal details and children's pictures out of
  the notes.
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

## Decisions so far

Agreed on 19 December 2026 for the farm pilot. Playtests can overturn any of them.

| Question | Decision |
| --- | --- |
| Theme | Bavarian look, music and topics. Bavaria and real places are never named in the journey. |
| Stops | Six abstract places in the first release. Each has a picture of its topic on the map. Four more can follow. |
| Scenes | Houses, trees and animals are painted from the start. The player's drawings fill the gaps. |
| Main reward | A painted scene that fills with the player's own drawings. |
| Robot cannot guess | The player can place their own drawing. It counts for travel and stamps. |
| Robot guesses early | The player can finish the drawing before placing it. |
| Look of a placed drawing | A drawing the robot missed looks exactly like a recognized one in the scene and passport. |
| Guess timing | The first guess comes after three seconds. Help appears after five quiet seconds without a guess left. |
| Open places | The next three places appear only when their stage opens. |
| Unfinished drawings | One is kept per place, even after the app is closed. |
| Progression | Three Easy places open the next stop. Explore and Master stay optional, including at the castle. |
| Ownership | One journey per device for Player 1. |
| Rewards | Passport stamps only. The last Easy drawing at the castle completes the journey. |
| Pilot | The farm. Build the other five stops after the playtest. |

### Still open

1. Who draws the scenes, map and stamps?
2. Where does **Picture journey** go on Home, and what makes room for it?
3. Is **Picture journey** the right name? “Bilderreise” is a candidate for German.
