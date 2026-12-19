# KritzelGuess roadmap

## Development priorities

Release dates are still open.

### 1. Bavarian campaign

Turn a map of Bavaria into a playable journey. Players complete drawing
challenges at each stop to unlock the next destination. For example, they
might draw animals on a farm, tackle city scenes in Munich and finish with
mountain challenges on the Zugspitze.

The [campaign design draft](bavarian-campaign-plan.md) walks through the first
farm visit, proposes a route and lists the decisions to make before implementation.

### 2. Custom prompts with photos or drawings

**Needs discussion and investigation.** Discuss how players could name a
prompt such as “Dad” or “Grandma” and add a reference photo or drawing.
Test whether the [on-device model](../KritzelGuess/src/main/assets/ml/README.md)
can match another player's sketch to the right reference. Compare photos
and drawings, especially when several prompts describe members of one family.
Check whether the original photos can stay on the contributor's device and
how players can delete their entries.

### 3. Party mode with player-created prompts

Everyone contributes prompts and matching pictures before the game. The host
combines them into one set for the whole group. Players compete for points.
The faster the game recognizes a player's sketch, the more points they earn.

Explore an optional TV view for the live drawing, timer and scores. Keep the
secret prompt and personal reference images off the shared screen.

### 4. iPhone version with Android multiplayer

Let friends with iPhones and Android devices play in the same local match.
Test whether either platform can host a [nearby game](multiplayer.md), approve
players and reconnect after a brief interruption. Check that both versions
agree on the recognition model, prompts and scoring.

## Released in 1.3.0

### Drawing collection

The player profile shows the latest recognized drawing for each prompt and
a faint example behind each question mark. A failed attempt leaves the
previous drawing in place. Search by the localized name across all
difficulties or within one difficulty. Use **Won only** to see just the
prompts the game has recognized. Tap a drawing to compare it with the example.
Older entries keep their examples until the game recognizes a new drawing
for that prompt.

### Practice mode

Open any prompt in the collection and tap **Practice**. The game guesses
without a time limit. Players can repeat a prompt as often as they like.
Practice leaves saved drawings, badges and scores unchanged.
