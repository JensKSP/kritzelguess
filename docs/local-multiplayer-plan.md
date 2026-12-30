# Local multiplayer plan

Status: implementation in progress; device acceptance remains required.
Date: 2026-12-08.

This document combines the user's confirmed requirements with proposed defaults.
Sections marked **Confirmed** describe requested behavior. Other decisions are
implementation proposals, rather than additional user requirements.

## 1. Product and terminology

**Confirmed**

- Two to four nearby Android devices play together, with one player per device.
- Playing requires neither an internet connection nor an account.
- Support as many devices as practical, including installation through Google Play.
- Every active player draws the same object simultaneously. Each device runs its
  own bundled recognition model.
- A **round** means drawing one object. A **match** consists of multiple rounds.
- Points Challenge has a configured number of rounds, defaulting to three.
- The other format, based on All You Can Draw, continues for a variable number of
  rounds and eliminates players.
- A round ends when its timer expires or every participating player has had their
  drawing recognized. One player's success does not end the round for others.
- After a round, show time-lapse drawings. If nobody succeeded, show the bundled
  example instead.
- Connection loss pauses the match for twenty seconds of reconnect grace. Return
  restores the slot; expiry removes it. Either event automatically resumes play
  without another Ready action. Cooperative local players are assumed.
- The host is fixed for the session. A guest is disconnected when its authenticated
  connection to that host is missing, even if another guest is reachable. The host
  is disconnected when no authenticated guest connection remains. Every screen
  names all currently missing players. A disconnected device loses after twenty
  seconds; permanent host loss ends the match for everyone without host migration.
  A host left without any connected member loses rather than winning alone.
- Preparation and between-round readiness cannot block ongoing play indefinitely.

Proposed scope: Nearby Connections is the first transport, using a host with up to
three guests. A later same-WLAN transport reuses the lobby and match protocol.
Single-device play and passing one device between players remain separate paths.
Nearby support does not imply support on every Android device: check Google Play
services and radio availability at runtime. Hardware used only by multiplayer is
optional in the manifest, preserving installation for single-device play.
The app's current Android 12 minimum remains a separate compatibility constraint.

Multiplayer audio uses one shared source for background music: only the host plays the round loop. Success and failure cues remain local on every device, including a one-time connection-defeat cue. Each device's music setting mutes only its loops; the cues always play. Single-player behavior is unchanged.

## 2. Entry point and automatic lobby

**Confirmed**

The home screen gains **Play together** (German: **Zusammen spielen**).
Opening it automatically creates and advertises the user's own lobby and searches
for other lobbies at the same time. There is no separate Create lobby step.

The initial screen contains:

1. The user's nickname and symbol, read-only, and a short explanation of local, account-free play.
2. The resulting lobby name, for example "Mia’s lobby".
3. Nearby lobbies, with lobby name, last-known availability and join action.
4. Search, permission and connection status, plus a way to leave multiplayer.

The nickname and symbol are Player 1's profile, chosen on the first start and
used in solo and pass-and-play games too. Only Home changes them, so they stay fixed
for a whole session. Without a saved name the nickname is the localized "Player 1". A lobby has no name of its own: it carries its host's nickname, and each
device shows it in its own language, for example "Mia’s lobby". The app reads no
device or Bluetooth name. Nicknames keep the 16-character limit, 64 UTF-8 bytes on
the wire, and never cut a grapheme or UTF-8 sequence. Names typed in the app are
limited to 16 UTF-16 units, so every device counts at most 16 characters whatever
Unicode data it has. Names are presentation only:
the random session ID, never shown, identifies a lobby for discovery and joining,
and player IDs identify players, so identical names stay distinct.
Each search rebuilds its nearby list from current advertisements. A guest keeps
the last host endpoint for reconnecting while discovery is paused.
Duplicate nicknames receive a visible slot suffix in player lists and reveal cards.
The nickname cannot change in multiplayer: the lobby advertises the profile name for
the whole session, and a name changed on Home applies the next time Play together
opens. Live occupancy is authoritative at admission,
not in cached discovery entries; a discovered lobby may already be full or playing.

Every player wears one of 18 Bavarian symbols with their initial on it, from the
traditional hat, pretzel and edelweiss to a dirndl, lederhosen, a lion, a cow with
flowers or a dachshund in a hat. No two players in a lobby share one. The symbol is
part of the profile and is sent with the advertisement and the join request. The host
keeps it when it is free and otherwise hands out the first free symbol for that lobby
only, so a joining player never takes one from someone already in the lobby; the saved
profile does not change. Like the name, the symbol cannot change in multiplayer. Hosts
still accept a rename or symbol change from guests on older app versions and check the
symbol again, so two players never end up with the same one.

Version 1.4.0 and earlier know only eight symbols and ignore every message with another
one. They do not list a host who wears a newer symbol, and they decline a guest who wears
one without saying why. When both devices know the symbols, the lobby asks to update the
app. The lobby messages of 1.4.0 have no room for a hint, and a stand-in symbol would show
the wrong picture in every list of nearby lobbies. The help therefore asks for the same app
version on every device.

Entering this screen intentionally makes the nickname discoverable as the lobby name.
Discovery and advertising stop when leaving multiplayer. If permissions or radio
availability prevent advertising, show a recoverable status instead of claiming
that the lobby is available. Request permissions only when entering multiplayer.

## 3. Lobby ownership and switching

**Confirmed**

- Joining another lobby removes the user's own advertised lobby.
- As soon as another player joins the user's lobby, show the player list and stop
  offering other lobbies to join. The user is now the host.
- A guest sees the joined lobby's player list and cannot join another lobby from
  inside it.
- The host can remove players from the lobby.

| State | Own lobby advertised | Nearby lobby list | Main actions |
| --- | --- | --- | --- |
| Alone, searching | Yes | Yes | Join, leave |
| Joining another lobby | Until verified guest commitment | Temporarily locked | Cancel connection |
| Hosting 2-4 players | Yes, for joins/reconnects | No | Settings, remove guest, start, leave |
| Guest in a lobby | No | No | Ready, leave |
| Match running | Host: reconnects only | No | Play, view status, leave |

Proposed details:

- A single role arbiter owns Alone, OutgoingPending, IncomingPending, Host and Guest
  states. A pending first admission temporarily locks outgoing Join actions.
  For crossed requests between the same pair, keep advertising until guest
  commitment. The lower random session ID becomes host; cancel the other outgoing
  request and explain the selected lobby to both.
  Other competing invitations are rejected. A pending attempt reserves capacity,
  expires after 30 seconds, and becomes a player only after verified admission.
- A guest chooses the lobby by tapping Join and is not asked again. The host sees
  "Mia wants to join" and lets the player in or declines; no code is shown on
  either device. Reconnects skip this request because they prove themselves with
  their secret. Cancel pending admissions atomically on Start or when capacity is
  exhausted.
- When an outgoing join fails, restore the user's own lobby and discovery.
- If a host becomes alone again before a match, restore discovery and the initial
  screen. A guest who leaves creates their own fresh lobby and resumes discovery.
- Removing a player immediately revokes their reconnect credential. Send the reason,
  wait for acknowledgment or at most one second, then disconnect. Reject automatic
  reconnects even when the removal message was lost. A deliberate fresh join needs
  host approval and a new credential; removal is not a permanent ban.
- Leaving as host closes the lobby for everyone. Confirm this action when guests
  are present. Guests return to the initial multiplayer screen with an explanation.
- Full lobbies and running matches reject new members but keep host advertising
  active for existing members to reconnect. Stop broad discovery after becoming a
  host or guest; reconnecting guests search only for their session. The technical
  plan defines admission proofs, heartbeat detection and stable advertisement data.

## 4. Player list and settings

The host occupies one of the four player slots. Show each nickname, host marker,
connection state, model-loading state and ready state. Color may supplement, but
must not replace, text or icons. The host can remove guests with a labelled action.
Player identity is independent of nickname, device name and endpoint identifier.

Only the host changes shared settings:

| Setting | Points Challenge | Survival / All You Can Draw |
| --- | --- | --- |
| Round count | Configurable 1-12; default 3 | Continues until the match ends |
| Difficulty | Existing fixed, increasing and random choices | One fixed difficulty |
| Drawing time | Host percentage of each difficulty’s standard time | Same |
| Recognition cadence | Shared difficulty profile | Shared difficulty profile |

The host selects 25% to 200% in steps of 25 percentage points, with 100% as the default.
Default difficulty budgets remain Easy 60 s, Medium 45 s and Difficult 30 s.
For more than three Points Challenge rounds, increasing difficulty cycles through
Easy, Medium and Difficult; random difficulty uses host-generated shuffled blocks
of those three difficulties. The host distributes the schedule to every device.

Changing the rules resets readiness. When a guest disconnects or leaves, only
that guest loses readiness and any compatibility warning. The host checks a
guest's fingerprint on the initial state request or, for older clients, on
Ready. A mismatch is shown on that guest's seat and blocks Start while present.
The host shares affected guest IDs in an optional message so clients that
understand it can show the same badges without changing the settings format.
Nicknames, language, music and accessibility
preferences remain local. Send stable object IDs so each player can use their own
interface language. The lobby shows the same rules in each device's language.

A match starts with at least two connected players, all ready, compatible model
and catalog versions, and working real inference on every active device. Simulated
recognition is not a valid participant. The host sees why Start is unavailable.
The proposed 1-12 round limit also applies to incoming settings messages.
Pressing Start counts as the host's Ready action; guests must already be ready.
The host can remove guests in the lobby and between rounds. Removal during a match
is a labelled forfeit; removal during active drawing is not offered in this scope.

## 5. Round preparation and simultaneous play

The host selects one object ID from the configured difficulty pool. All active
players receive the same object. Avoid repeats within a match until that pool is
exhausted; Survival then starts a new shuffled pool rather than unexpectedly ending.

Before each round, every active device loads and warms its model and acknowledges
readiness. The host schedules a common start with a visible **3, 2, 1** countdown.
Show the object and enable drawing at the scheduled start, rather than revealing
it on whichever device received a network message first.
Every device must acknowledge the schedule by 500 ms before start; otherwise
invalidate it and reschedule. Late or cancelled schedules never become a valid
round. If a link fails during commitment and a device already started, void that
attempt for everyone and prepare a fresh object without consuming a round.
Preparation has a twenty-second deadline. Exclude an unready player automatically
at expiry, then continue with the remaining players. Automatic schedule retries
cannot renew this deadline. A loading player never receives less drawing time. Timing gates are specified
separately from the release-test target in the technical plan.

The drawing screen keeps the existing canvas, timer, own recognition guesses,
Undo and Clear. Add round number and a compact participant strip showing who is
drawing, recognized, eliminated or disconnected. Other drawings and guesses remain
hidden until the round's shared reveal.

On local recognition, freeze that player's drawing and show Recognized - confirming
with their recognition time. Show confirmed success after host acknowledgment and
follow the host's final result if delivery fails. Continue showing the other
players' status until round end. Undo and Clear retain their existing semantics.

Proposed rule: omit Skip from multiplayer. A player can keep trying until timeout;
this avoids an individual skip silently changing the shared round-end condition.
If the existing writing detector rejects a drawing, record the existing failure
outcome, lock that canvas and give zero points; the shared round still waits for
timeout because not everyone was recognized.

## 6. Round completion and scoring

**Confirmed**: stop drawing at the shared deadline, or earlier once all round
participants have been recognized. Eliminated spectators do not participate in
later rounds. A departure, rejected drawing or other failure does not count as
recognition and must not accidentally trigger the early-success condition.
Preserve round membership during reconnect grace, with ink and active time paused.
After removal, exclude that player from the current success quorum and later
rounds. End immediately if all remaining players were recognized; otherwise
continue the remaining drawing time. Starting a match requires two players, but
Points Challenge can finish with one active drawing player and Survival awards
the remaining survivor only while the host and another session member remain
connected. An eliminated guest can count as that connected member.

Proposed result collection: allow up to two seconds after the drawing deadline for
already-produced recognition reports to arrive. This is a delivery grace period,
not extra drawing time. Recognition after the deadline never scores. Show a short
collecting-results status if necessary, then finalize the round exactly once.
Reports arriving after finalization cannot change a published result.
The host cutoff includes the bounded 250-ms clock uncertainty as well as the
two-second delivery grace; individual drawing budgets remain unchanged.
Define recognition time as the moment the scheduled visible guess is committed,
measured from the shared start using the local session clock. It must be strictly
before the drawing deadline. Classifying a pre-deadline snapshot after timeout
does not score, and the delivery grace period adds no final inference attempt.
This preserves the existing guess cadence; snapshot-time scoring is a different
product choice. Accepted, acknowledged successes survive a subsequent disconnect.

Points Challenge reuses the current time-dependent point calculation, including
the existing difficulty values and custom-timer adjustment. Each player's own
recognition time determines their points; network message arrival order does not.
Unrecognized drawings and writing-detector failures score zero. Every player
participates again in the next round. Highest total after the configured round
count wins; equal totals share a rank.

Survival is the proposed multiplayer form of All You Can Draw:

- Every player recognized before timeout advances. Each success adds one completed
  round; speed is shown but does not determine elimination.
- Unrecognized players are eliminated after the round and become spectators.
- Two or more survivors proceed to another common object.
- One survivor wins after the shared reveal.
- If no one survives, show the example and end the match. The players who reached
  that final round share the highest placement; do not invent a winner by latency.
- Players eliminated in the same round share a rank. Connection forfeits are
  labelled separately from recognition failures.

If the host is eliminated in Survival, end the match with the normal shared
results on every device. Do not start another round or transfer host ownership;
remaining survivors share the highest applicable placement.

These are friendly local matches, not a tamper-proof competitive system. The host
validates reports and computes standings, but recognition still occurs on clients.
Different device inference speeds can affect recognition time; warm-up and a shared
guess cadence reduce avoidable differences. Measure mixed-device behavior before
claiming equivalent timing across hardware.

## 7. Shared reveal and time-lapse

**Confirmed**: the reveal belongs to every completed round, not only the match end.
If at least one player succeeded, show what the players drew as time-lapses.
If nobody succeeded, show the existing bundled example of the object instead.

Proposed presentation:

- Show all round participants in a two-column grid on phones and a wider layout
  where space permits. Each card has nickname, outcome, recognition time and score.
- Play every drawing on one shared timeline, preserving their relative speeds.
  Completed drawings remain visible while other drawings continue evolving.
- Compress the actual round duration to approximately 10 seconds. Mark recognition
  at its actual position on the timeline. Tapping a card opens a larger replay.
- Include unsuccessful drawings when at least one player succeeded, so the reveal
  shows everyone's attempt. Eliminated spectators have no drawing in later rounds.
- When nobody succeeded, show the example prominently with the round outcome and
  standings. No player replay auto-starts in this branch.
- Offer replay/pause and a clear Ready for next round action. A viewer can finish
  watching; replay duration must not silently consume the next drawing round.
- Ready can shorten the reveal. Connected players automatically proceed after
  its bounded viewing period: normal playback takes ten seconds, and a shared
  transition waits at most twenty seconds. Spectators cannot block progression.
  A disconnect pauses the transition for its reconnect grace, then it resumes
  automatically on return or removal.
- After the last round, replace Ready with Match results.
- In the nobody-succeeded branch, players can still open available own replays
  manually; the shared presentation remains the bundled example.

Do not record or encode screen video. Record a timestamped drawing event log with
stroke starts, points, stroke ends, Undo and Clear. Points already have timestamps
in `drawing/Stroke.kt`, but the current snapshot loses removed strokes and clears;
replaying only the final snapshot would misrepresent the actual drawing process.
Use round-relative monotonic times and log logical bounds and brush width. Undo
references a stable stroke ID; Clear is explicit and follows the current semantics
(there is no undo of Clear). Include a recognition-freeze or deadline-lock event.
Replay must reproduce the drawing actually seen, including erasure, without
clipping or stretching it to fit a different device aspect ratio.

Buffer event logs locally and relay bounded batches through the host to guests
during the round, hidden until the reveal. Prioritize control/results over replay
traffic. Proposed additional replay wait is at most five seconds after result
collection, a UI wait limit rather than a promise to transfer maximum-size logs.
Show loading cards first; a validated late replay may fill in without changing
scores. Missing or invalid data never stalls results or the next round.
Proposed limits per player per round: 2 MiB encoded data, 100,000 points and 120,000
total events. Enforce all three on sending, receiving and decoding; bound decoded
memory as well. If a valid recording reaches a limit, stop replay recording and
mark that replay incomplete while live drawing and inference continue. Invalid
peer data is rejected. Neither condition changes a valid recognition result.
The technical plan specifies payload chunking, backpressure, decoded-memory limits
and Bluetooth-only performance acceptance before claiming replay reliability.

## 8. Match results and playing again

Points Challenge shows final totals and per-round results. Survival shows placement,
completed rounds and elimination round. Show ties explicitly. All connected devices
receive the same finalized match summary. Multiplayer results use their own result
category, because variable round counts and Survival are not comparable to the
existing single-device top ten.

The host can return the group to the lobby for another match. Reset readiness,
preserve names and settings, and allow changes or removals. Guests can leave.
Keep replays of the latest three rounds, including the current round, with a
24 MiB encoded-data budget across four players. Older replays expire explicitly;
show available ones from the match result screen. Keep at most 100 detailed round
summaries plus exact cumulative totals and each player's elimination round, so an
unbounded Survival match cannot grow memory indefinitely. The initial scope does
not promise a permanent replay archive or video export.
Cache finalized round summaries locally so a later disconnect does not erase the
results already shown. Clear temporary replay data when its match is discarded.

## 9. Interruptions and automatic recovery

**Confirmed update:** use a fixed host and a twenty-second reconnect grace.
An active guest's missing host connection pauses active match time. Preserve its
slot, ink, accepted results and remaining time. Return or removal automatically
resumes the connected group without Ready or host confirmation. A guest-to-guest
link never substitutes for the required host connection. Show all missing names.
An eliminated guest's connection loss does not pause drawing, replay or progression;
still display its missing nickname. Losing the host pauses every unfinished match
regardless of drawing role. There is no host election, takeover or extra grace.

| Event | Behavior |
| --- | --- |
| Active guest briefly disconnects | Pause active time, retry its host link for twenty seconds, restore identity and ink, then automatically resume. |
| Active guest grace expires | Revoke its slot and reconnect secret and mark a connection forfeit. Resume only if the host retains another connected session member; otherwise the host loses. |
| Eliminated guest disconnects | Show its missing nickname without pausing the connected group. The guest must restore its host link within grace or lose its session. |
| Multiple active links are missing | Resolve every grace by return or removal; late callbacks cannot extend an existing grace. |
| Host briefly disconnects | Pause and reconnect to the same host within twenty seconds. |
| Host remains missing after grace | End the match on all devices; guests lose their host connection. Never promote another device or continue a guest-only group. |
| Host has no connected members after grace | Show You lost, even if stale roster/results would otherwise imply a sole winner. |
| Host is eliminated in Survival | End with normal shared match results on all connected devices. |
| Guest process dies | Its in-memory secret is lost. Forfeit after grace; a fresh process cannot rejoin the running match. |
| One drawing player remains with host and another member connected | Points Challenge continues; Survival finishes with the remaining survivor. An eliminated guest counts as a connected member. |
| All links are lost | Every device loses after its grace. |
| Preparation or Ready stalls | Use a shared twenty-second preparation deadline. Automatic retries cannot reset it. Connected players automatically advance after the ten-second reveal; unready models are excluded at expiry. |
| Permission/radio fails | Explain the cause and use the same bounded recovery path. |
| Versions differ | Identify devices requiring compatible builds before starting. |

A kick or voluntary departure is distinct from a recoverable disconnect. Kicked
or forfeited identities are not automatically reconnected. A deliberate fresh
join is possible only in an open lobby and the host must let the player in again. Forfeits
retain recorded points but appear as Did not finish, outside winning standings.
An active-player victory still requires the fixed host and another connected
session member; a disconnected device loses rather than finishing alone. A loser returns to a fresh lobby only
when they choose Back to lobby.

An accepted result remains accepted after a disconnect. Result collection resumes
with the paused active clock and retains its two-second delivery grace plus bounded
clock uncertainty. Late reports cannot rewrite a finalized round. Show local
recognition as confirming until acknowledged by the authoritative host.

Keep the screen awake while multiplayer UI is visible. Process-scoped ownership
and a connected-device foreground service maintain brief background continuity.
An app switch with a healthy connection does not itself pause everyone. Alone and
backgrounded, suspend discovery/advertising; restore it on returning. Receiving an
explicit kick message returns that device to its own lobby with an explanation
and cached results. An isolation loser stays on You lost until choosing Back to lobby.

## 10. Architecture and protocol

See [the technical plan](local-multiplayer-technical-plan.md) for transport,
reconnection proofs, permissions, lifecycle ownership, timing and replay budgets.
Keep networking separate from existing game, drawing/rendering and inference
packages. All timings and finite resource limits are proposed defaults to validate
on physical devices. No account or game backend is needed by this design.

## 11. Implementation sequence and acceptance

1. **Connection prototype:** four physical devices advertise/discover, negotiate
   host/guest roles, verify connections and exchange messages with internet off.
   Prove the automatic lobby flow and first-guest locking before building gameplay.
2. **Lobby:** names, settings, readiness, four-player capacity, removal, leave,
   compatibility and reconnect state machines with a fake transport and real radios.
3. **Points Challenge:** common object, warm-up barrier, countdown, independent
   inference, shared deadline, both exact round-end conditions and finalized scores.
4. **Reveal:** complete event recording, Undo/Clear replay, transfer, synchronized
   grid playback, nobody-succeeded example and bounded missing-data handling.
5. **Survival:** elimination, spectators, continued rounds, ties, all-fail ending
   and clearly distinguished connection forfeits.
6. **Hardening and release:** lifecycle behavior, resource limits, mixed languages,
   accessibility, privacy text, installability and four-device offline acceptance.

Required behavioral acceptance scenarios:

- Two, three and four players; a fifth join is refused without disturbing the lobby.
- Entering Play together creates a lobby and discovers others; joining removes it;
  accepting a guest hides other lobbies. Exercise crossed and simultaneous joins.
- Removal, voluntary leave and reconnect have distinct outcomes and no ghost slots.
- Renaming, duplicate device names, model-name fallback and mixed locales work.
- All recognized ends early; one remaining unrecognized player waits until timeout;
  nobody recognized selects the example; a post-deadline success is rejected.
- Points Challenge executes exactly the configured number of common-object rounds.
- Survival covers several survivors, one survivor, all-fail ties and spectators.
- Undo/Clear and timestamps replay faithfully at different display aspect ratios.
- Missing replay data, duplicate messages and late callbacks do not stall or rescore.
- App switching, screen lock, radio loss, permission denial, process death,
  permanent host loss and slow inference produce the documented outcomes. Verify frozen ink
  and timer, automatic resume on return and automatic removal/resume at twenty seconds.
- Device rollout: first Tablet + S25, then four real players, then a fifth device
  attempting to join the full lobby while the existing four remain unaffected.
- Verify four mixed physical devices with mobile data off and a WLAN without
  internet; also test Nearby without association to a shared access point.
- Proposed countdown acceptance target: at most 150 ms measured start skew across
  the tested devices. Validate offset uncertainty and hardware inference latency
  separately; this is a release test target, not a platform guarantee.
- The technical plan adds race, background, traffic-pressure and memory cases from
  the independent review; those cases are required before the relevant milestone.

After implementation run affected unit tests, `bash gradlew checkSourceFileSize`,
`bash gradlew check`, and `:KritzelGuess:connectedDebugAndroidTest` for device,
input and inference changes. Instrumentation complements physical multi-device
radio tests; it does not replace them. Documentation-only edits require the source
file size check. Follow the repository's CI and review ownership rules for any PR.

## 12. References and review status

- [Nearby overview](https://developers.google.com/nearby/connections/overview)
- [Strategies](https://developers.google.com/nearby/connections/strategies)
- [Android setup and permissions](https://developers.google.com/nearby/connections/android/get-started)
- [Connection verification](https://developers.google.com/nearby/connections/android/manage-connections)
- [Google Play services availability](https://developers.google.com/android/guides/setup)
- [Android NSD](https://developer.android.com/develop/connectivity/wifi/use-nsd)
- [Local network permissions](https://developer.android.com/privacy-and-security/local-network-permission)

Independent review and dispositions: [Claude review](local-multiplayer-review.md).
Reviewing a plan does not verify its future implementation or device behavior.
