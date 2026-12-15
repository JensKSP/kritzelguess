# KritzelGuess roadmap

These are development priorities. Release dates are still open.

## 1.3.0 · Drawing collection

Keep the 1.2.1 menus and the collection in the player profile. Show the latest
recognized drawing for each prompt and a faint example behind each question
mark. A failed attempt leaves the previous drawing in place.
Search by the localized name across all difficulties or within one difficulty.
Use **Won only** to see just the prompts the game has recognized.
Tap a drawing to compare it with the example. Older entries keep their examples
until the game recognizes a new drawing for that prompt.

## Practice mode

Open any prompt in the collection and tap **Practice**. The game guesses
without a time limit. Players can repeat a prompt as often as they like.
Practice leaves saved drawings, badges and scores unchanged.

## Next up

- **Personal gallery.** Let players keep three favorite drawings on their device.
  After a round, they can choose a slot for their sketch. When all three slots
  are full, they choose which drawing to replace. One possible home for the
  gallery is next to the badges in the player profile.

## Ideas to explore

### Playful, child-friendly reactions

Let the little robot cheer players on and laugh at its own guesses. Keep
the jokes kind, even when nobody scores. For example, if the robot guessed
“watering can” before recognizing an elephant, it could say “An elephant!
I nearly watered the flowers with it!”

When time runs out, the robot could say “Oops! My thinking cap was on
backwards!” and spin its hat around so younger children can enjoy the joke
too. Keep live guesses short, save longer jokes for the round result and
vary the lines across rounds. Adapt the humor to each language.

### iPhone version with Android multiplayer

Let friends with iPhones and Android devices play in the same local match.
Test whether either platform can host a [nearby game](multiplayer.md), approve
players and reconnect after a brief interruption. Check that both versions
agree on the recognition model, prompts and scoring.

### Custom prompts with photos or drawings — feasibility study

Let players name a prompt such as “Dad” or “Grandma” and add a reference
photo or drawing. First, test whether the [on-device model](../KritzelGuess/src/main/assets/ml/README.md)
can match another player's sketch to the right reference. Compare photos
and drawings, especially when several prompts describe members of one family.
Check whether the original photos can stay on the contributor's device and
how players can delete their entries.

### Party mode with prompts from the players

Everyone contributes prompts and matching pictures before the game. The host
combines them into one set for the whole group. Players compete for points.
The faster the game recognizes a player's sketch, the more points they earn.

Explore an optional TV view for the live drawing, timer and scores. Keep the
secret prompt and personal reference images off the shared screen.

## Human vs. AI — pending a feasibility study

The AI would take a turn drawing. The current model recognizes sketches, so
the first step is to find a model that can generate a recognizable drawing
from a prompt entirely on the device.

Before committing to this mode, prototype it on Android phones and tablets.
Try prompts across all three difficulty levels and check drawing quality,
time to start drawing, memory use and model size. Keep the mode on hold
until a model works well offline.

## Longer term — Bavarian campaign

Turn a map of Bavaria into a playable journey. Players complete drawing
challenges at each stop to unlock the next destination. For example, they
might draw animals on a farm, tackle city scenes in Munich and finish with
mountain challenges on the Zugspitze.
