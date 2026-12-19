# KritzelGuess player guide

[Install](#install-the-game) · [First round](#your-first-round) ·
[Scoring](#points-challenge) · [Streaks](#all-you-can-draw) ·
[Nearby play](#play-together) · [Profile](#your-profile) ·
[Speech](#language-and-speech) · [Help](#troubleshooting)

## Install the game

Use an Android phone or tablet running **Android 12 or later**.

1. Open the [latest stable release](https://github.com/JensKSP/kritzelguess/releases/latest).
   Expand **Assets** if needed.
2. Download **one** APK. Choose the file ending in `-universal.apk` if you are
   unsure which processor you have. If you know your device uses ARM64,
   `-arm64-v8a.apk` is a smaller download.
3. You can [check the download and signing certificate](../play-store/github-releases.md#verify-a-download)
   before installing. Open the APK and follow Android's installation prompts.
4. Open KritzelGuess. Choose a nickname and a symbol, then tap **Let’s go!**.
   Use a nickname you are comfortable showing other players. Avoid real names.

The game includes its drawing model and all 950 prompts. Solo and shared-device
games work offline and are suitable for ages 4+. For ages 6+ with a device per
player, see [Play together](#play-together).

## Your first round

1. On Home, choose **Points challenge** and tap **Play**.
2. Choose a difficulty, pick **1** player and tap **Next**.
3. Tap **Start** to reveal the word and start the clock. Draw a picture with
   your finger. Leave out letters and words.
4. Keep sketching as the guesses appear. If the word is “apron,” start with
   the outline, then add a neck loop and ties. Wrong guesses cost no extra points.
5. After a correct guess, the next round starts in three seconds by default.
   Tap **Next Round** to continue sooner. After three rounds, choose **View Summary**
   to see your total. **Play Again** brings back your choices.

<p align="center">
  <img src="images/drawing-round.png" width="38%" alt="The first guess for an apron is Triangle instrument. The timer shows 56.7 seconds left.">
  <img src="images/round-result.png" width="38%" alt="The completed apron earns 584 points. History and Next Round are available.">
</p>

*The first guess was a musical instrument. By the end of the round, the game
recognized the apron.* [How these examples were captured](../play-store/screenshots/README.md)

### Drawing controls

| Tap | What happens |
| --- | --- |
| **Undo** | Removes the last completed stroke. Lift your finger first. |
| **Clear** | Erases the drawing. The clock keeps running. |
| **History** | Lists guesses and when they appeared. The clock keeps running here too. |
| **Skip** | Scores zero in Points challenge or ends a solo streak. |
| **Stay here** | Cancels the countdown to the next round when automatic advance is on. |

In **Options**, **After a recognized drawing** lets you choose a delay of
**3 s** (the default) or **5 s**. Choose **Off** to advance manually.

The game waits at least three seconds between guesses and only guesses what
your drawing resembles. When it has no good match left, it waits for your next
stroke. It skips answers it has already tried this round. If time runs out, the
game shows one way to draw the object.

**Need a break?** On one device, tap the back arrow to pause.
At **End this game?** choose **Resume** to keep drawing. Switching apps
also stops the clock. If Android restarts the app, the saved game can restore your sketch,
time and scores. **End Game** discards the unfinished game.

## Points challenge

Play alone or pass a single device between up to four people. Your profile is
Player 1. After tapping **Play**, choose the difficulty and player count, enter
any guest nicknames and tap **Next**. After a turn, tap **Next Player** and pass
the device to the person shown. Their clock waits until they tap **Start**.

Each player draws three objects. By default, **Increasing** takes each player
through Easy, Medium and Difficult. You can also pick one level for all three
rounds or **Random** for all three levels in shuffled order. The game remembers
the last difficulty you confirmed for each format.

| Level | Possible prompts | Default time | Earliest guess | Starting points |
| --- | ---: | ---: | ---: | ---: |
| Easy | 150 | 60 s | 3 s | 1,000 |
| Medium | 300 | 45 s | 4 s | 1,500 |
| Difficult | 500 | 30 s | 5 s | 2,000 |

Your points drop steadily as the clock runs. You earn the fraction of the starting
points equal to the fraction of time left, rounded to the nearest whole point.
Skipping or running out of time earns zero.

In **Options**, set **Drawing time** from 25% to 200% in steps of 25 percentage
points. At 100% you get the default times above. At 150%, Easy lasts 90 seconds,
Medium 67.5 and Difficult 45. The setting applies to every timed drawing,
including mixed rounds. Practice stays untimed.

For a longer round, multiply the starting points by the default
time divided by the new time. Doubling Easy from 60 to 120 seconds changes
the starting score from 1,000 to 500. Get the right guess with half the time
left and you earn 250 points. Shorter rounds give no bonus.

Each player's three-round total competes for the same local top ten across all
levels. Find qualifying nicknames and scores under **High Scores**.
**Previous scores** appears only if this device has scores saved under the
earlier rules.

## All you can draw

On Home, select **All you can draw** and tap **Play**. Choose a level and tap **Next**.
Tap **Start** for your first prompt. Each correct guess adds one point to
your streak. Keep playing at the same level until you skip or time runs out.
Open **High Scores** to browse the top ten for each level. Switching lists
leaves the difficulty of your next game unchanged.

## Play together

For two to four people aged 6+ playing in the same place, each with a device.
Everyone draws the same object at once. Each device recognizes its own sketch.

**Before opening a lobby**, check your nickname and symbol on Home. Nearby
devices can see them as soon as your lobby opens, even before anyone joins.
Confirmed players share nicknames, results and drawing replays.
Play only with people you know who are present. Keep drawings appropriate for
children. You can hide another player's drawings, and the host can remove a player.

1. Install the same current app version on every device. Each needs Google Play services.
   Turn on Bluetooth and Wi-Fi, then open **Play together**. Allow nearby access
   when prompted. On Android 12 and 12L, also enable Location and allow precise
   location access.
2. One player keeps their lobby open as host. The others select it under
   **Nearby lobbies** and tap **Join**. The host checks each nickname with the
   person in the room before tapping **Let in**.
3. The host picks the format, difficulty and drawing time in the lobby. The
   host’s percentage sets the same time limit for everyone at each level.
   All players need a version with percentage timing. Guests tap **I’m ready**.
   The host taps **Start**. Keep the host device unlocked and the app open.

If a player shows **Incompatible version**, update their app and have them
rejoin. The host can also remove that player and start with the remaining
ready guests. Changing the rules asks everyone to confirm again.

In **Points challenge**, the highest total after the chosen rounds wins. In
**All you can draw**, a miss makes you a spectator. The game ends when one
player remains, nobody makes it through a round or the host is out. Round
results let players watch time-lapses of each other's drawings.

The local match needs no router, internet connection or manual Bluetooth
pairing. Google Play may need internet to check access first. If prompted,
follow the instructions under **For grown-ups**, then tap **Try again**.
[Google Play age and approval checks](../play-store/age-check.md)

## Your profile

Tap your profile on Home. Choose **Edit profile** to change your nickname or
symbol, then **Save**. Make changes before entering a nearby lobby.

- Open **Badges** to see the pins on your hat. Earn **First Doodle** by getting
  your first drawing recognized.
- Open **Drawings** to see which objects you've tried and how often the game
  recognized them. Choose **Show collection** to search by name across all 950
  prompts or within one difficulty. **Won only** shows the prompts the game has
  recognized at least once. A faint picture behind a question mark gives you
  a hint about an object you haven't drawn yet.
- Open **Statistics** for Player 1's results. Use **Filters** to narrow them by
  players, game or difficulty.

The collection keeps Player 1's latest recognized drawing for each prompt in
private app storage on this device. A missed or skipped turn leaves it in place.
Tap a saved drawing to switch between **My drawing** and **Example**. Earlier
wins show the example until the game recognizes a new drawing for that prompt.

To practice, tap any tile, even a question mark, and choose **Practice**.
Draw at your own pace while the game guesses. Tap **Clear** to start over or
**Draw again** after a correct guess. **Back** returns to the same picture.
Practice leaves your saved drawings, scores, statistics and badges unchanged.

To send your own sketch to another app, tap the share icon on a round result
when available. **Share drawing** opens Android's sharing options for a picture
of the drawing and its result. Google Play may require verification or approval.
See **About → Privacy policy** for the copy included with the game or read the
[current policy online](https://koehler-speyer.de/fredsgames/kritzelguess/privacy/).

## Language and speech

KritzelGuess starts in the device language when supported. Choose a language
in **Options** or use Android's per-app language settings on Android 13 and later.
The game supports English, German, Spanish, French, Japanese, Simplified Chinese,
Korean, Filipino, Swedish, Brazilian Portuguese and Indonesian.

With **Read the word aloud** enabled and an offline voice installed, the game
reads the prompt twice at the start of the round. Tap the speaker by the prompt
to hear it again. The speaker switch in **Options** turns reading on or off.

## Troubleshooting

| Problem | Try this |
| --- | --- |
| **Recognition unavailable** | Close other apps and tap **Retry**. |
| I can't hear the prompt | Check the speaker switch in **Options**. If the selected language needs an offline voice, tap **Install voice** to open the speech engine's downloads. |
| I can't find my friend's lobby | Check the app versions, Bluetooth, Wi-Fi and permissions on both devices. Move closer and reopen the lobby. See [Connection & help](multiplayer.md#permissions-and-troubleshooting) in the app, even offline. |
| Our nearby match paused | Keep the host's app open and bring the devices closer. Detecting a silent connection can take about 12 seconds. Active players then have 20 seconds to reconnect. If the host stays offline, the match ends. Losing a spectator does not pause play. |

If a problem persists, [open an issue](https://github.com/JensKSP/kritzelguess/issues)
with the mode, difficulty, app version from **About** and Android version. Remove
personal details from screenshots.

[Back to KritzelGuess](../README.md) · [Nearby connection guide](multiplayer.md)
