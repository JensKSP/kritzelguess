# Local multiplayer technical plan

Status: proposed implementation details for the [product plan](local-multiplayer-plan.md).
Date: 2026-12-08. Limits below require physical-device validation before release.

## 1. Ownership and transport

Use Nearby `Strategy.P2P_STAR` with the same service ID and strategy on every
device. The service ID is the app namespace plus a stable multiplayer suffix.
Advertise and discover concurrently only while alone. Stop broad discovery on
host/guest commitment, and enable targeted discovery only for reconnection.

A process-scoped session owner survives navigation and activity recreation.
It owns a serialized role arbiter, a transport interface, protocol codec and lobby
state. Keep match/round reducers, replay codec and replay renderer in separate
files, within the repository's 500-line/64-KiB limits. Networking must not migrate
game rules, drawing input/rendering or inference out of their existing packages.
Deterministic fake transports drive state-machine tests; Nearby is the initial
production implementation. A later LAN implementation preserves the same rules.

The host owns membership, settings revisions, round membership, object selection,
start/deadline, committed results and progression. Clients own drawing/inference.
The host participates through the same local game interface as guests.

## 2. Advertising, admission and reconnection

Keep host advertising active throughout its session, including full lobbies and
matches. New membership and restoration of an existing member are different
admission operations. Request admission only through a bounded handshake; a
temporary transport connection does not create a player or reserve a match slot.
Allow one new-join candidate plus a separate reconnect-proof lane with a three-second
authentication deadline. Human verification must never block existing-member recovery.
Request endpoint info carries intent (join/reconnect) and requester/session IDs.
When full or playing, reject new-join requests before accepting a transport link;
the discoverer shows a generic unavailable status rather than expecting a payload.

Endpoint metadata contains a protocol tag, random public session ID and short
lobby name. Use compact encoding with an application ceiling of 96 bytes, checked
against the selected SDK's endpoint-info limit. Names obey the product plan's
grapheme and UTF-8 limits. Do not rely on mutable occupancy or in-match flags in
advertisements: validate live state during admission. Cache a Busy/Full response
in the discoverer's list and offer refresh; do not claim a cached row is joinable.

Change advertisement metadata only while no endpoints are connected. Debounce
renames and serialize their stop/start operation against admission. Never call
`stopAllEndpoints()` to refresh a connected lobby's name or occupancy. The SDK
documents that starting advertising while connected may fail as out of order.
The prototype must verify uninterrupted advertising with all three guest slots
and recovery of a replaced endpoint before gameplay implementation proceeds.

First admissions use human comparison/confirmation of Nearby's verification code.
Issue a random per-player reconnect secret over that verified encrypted connection.
Keep the secret in memory for the session; persist only non-secret finalized results.
Endpoint IDs are replaceable transport addresses, not player identities.

A dropped guest discovers the advertised session ID again. A candidate connection
is accepted only into the authentication handshake; the host sends a fresh challenge.
Proof must bind the player/session identity and challenge to the new Nearby
connection's authentication token. Never broadcast the secret or trust a nickname.
A valid proof replaces the old endpoint mapping and invalidates its generation;
ignore late callbacks/messages from the old generation. This does not require
another human code comparison. Unknown or revoked identities cannot resume.

Revoke credentials before removal or voluntary leave, retain a small tombstone
until the session ends, and send the reason with an app-level acknowledgment.
After acknowledgment or one second, disconnect. A lost removal message cannot
restore membership. A deliberate fresh join is possible only when the lobby is
open and requires a new verification and secret.

Send authenticated heartbeats every second. After twelve seconds without valid
traffic, mark the link suspect, explicitly disconnect the old endpoint, begin
targeted reconnect and start its 20-second reconnect window. Four-device traces
showed about 10.3 seconds of SDK teardown blocking traffic to an otherwise healthy
peer; the twelve-second tolerance avoids forcing a disconnect during that measured
transient. This is an empirical tolerance, not an SDK recovery guarantee.
An earlier transport-disconnect callback starts the same window immediately.
A silent failure without that callback can therefore take about 32 seconds from
its last valid packet through detection and grace, plus scheduler delay. The
20-second promise applies after separation is detected, not from the last packet.
A late OS callback cannot extend an already-running window.
Pause active gameplay/transition time while this grace runs. Return or removal
at expiry automatically resumes; no additional Ready confirmation is required.
No active-player reconnect may carry the group into a new round before its outcome
is resolved. Ordinary eliminated spectators do not pause rounds, replay or
preparation; their missing names remain visible. Losing the fixed host
pauses the unfinished match; restoration must reconnect to that same host within
twenty seconds. No guest-to-guest link substitutes for the host connection.
Reconnection to the same endpoint ID is normal after clearing the old connection.
Expire/revoke the secret on forfeit and reject any later attempt to resume it.

## 3. Role arbitration and commitment

Use one serialized arbiter for UI actions and transport callbacks. Entering an
incoming handshake locks outgoing Join. A Join action processed first cancels or
rejects later incoming handshakes. Compare random session IDs for mutual outgoing
requests between the same pair. Keep advertising while outgoing admission is
pending, accepting only crossed requests from that target session. The lower ID
keeps its host session, and the other device stops advertising only after verified
guest commitment. Ignore callbacks for cancelled request generations. Prototype
the SDK's simultaneous-request error/cancel behavior on the two physical devices.

Pending first admissions expire after 30 seconds. On Start, atomically freeze the
confirmed membership/settings revision and reject remaining pending new admissions.
Reconnections authenticate into their reserved identities rather than adding slots.

Prepare each round with an explicit proposal ID, member set, settings revision,
object ID and compatible model/rule fingerprints. After all active devices have
prepared and warmed inference, send a schedule with a future start and countdown.
Require schedule acknowledgments by start minus 500 ms; otherwise invalidate the
proposal and retry. A partition can still interrupt commitment: invalidate and
void any partially started attempt, then resynchronize before a fresh object.
Retries do not consume a configured round. Do not promise atomic delivery under
arbitrary radio loss.

## 4. Clocks, recognition and results

Use `SystemClock.elapsedRealtime()` for the session clock and all deadlines.
Convert input-event timestamps if they use Android's uptime base; do not mix the
two bases across deep sleep. Sample host/client offsets using several minimum-RTT
exchanges before each round and track their uncertainty.

The 150-ms start-skew release target is not a permanent runtime admission gate.
Proposed runtime threshold: uncertainty at most 250 ms. After three failed sample
sets, offer Retry, Return to lobby, or removal of an unready guest while at least
two remain. Unbounded approximate starts are not offered. Each local deadline is
its mapped start plus its configured budget; the host collection cutoff is the
scheduled deadline plus the bounded 250-ms uncertainty and two-second delivery
grace. No hidden per-device drawing extension is allowed.

The round interval uses active time. Keep the original startsAtMs as the stable
attempt identity; track pausedAtMs and accumulatedPauseMs separately, and shift
phase/result-delivery deadlines by completed pauses. The local drawing bridge and
replay recorder share a frozen active clock; ink is preserved. Grace uses actual
monotonic wall time and never pauses itself.

The round interval is [start, deadline). Recognition time is the scheduled visible
guess commit time, not the snapshot sampling time, inference completion alone,
or network receipt time. At/after the deadline, lock drawing and reject new guess
commits even if the classifier used an earlier snapshot. No grace-period inference
attempt is added. Reuse existing cadence and score rules; benchmark hardware bias.

Prioritize recognition reports, acknowledgments, heartbeats and result commits
over replay traffic. Retry an unacknowledged result in the end-of-round report and
heartbeat metadata until committed or cutoff. Finalize immediately when every
frozen participant has an accepted success, or at deadline plus the bounded clock
uncertainty and delivery grace. Retain acknowledged successes after disconnection.
An absent report due to disconnection is labelled separately from timeout.

Messages carry protocol version, session/match IDs, round/proposal IDs where
applicable, sender identity and sequence/idempotency keys. Settings have revisions.
Reject stale, duplicate, out-of-phase or invalid messages; round commits are
idempotent. Include the current committed revision in a full resync. Transport
send/transfer success does not replace an application-level acknowledgment.
Compatibility checks compare model/catalog and recognition-rule fingerprints.
An incompatibility message identifies which devices need a compatible build;
an offline session must not require downloading that build to finish an existing match.

## 5. Replay data and budgets

Log round-relative events with stable stroke IDs, finite coordinates, logical
canvas bounds, brush width, Undo(stroke ID), Clear and an end-lock marker. Current
Clear is destructive and cannot be undone. Fit replays preserving aspect ratio.
Store compact coordinate/time deltas and relay batches to guests during drawing;
keep them invisible until the host's committed reveal. Sequence, bound and verify
the complete log before enabling playback.

Nearby BYTES payloads have a 32-KiB limit. Bound an application replay chunk to
8 KiB including headers and allow one in-flight replay chunk per endpoint. Schedule
control messages before the next chunk; cap and backpressure the replay queue.
Chunk larger resync data with bounded reassembly; ordinary control messages must
fit one BYTES payload. Never wait for replay completion to deliver success reports.
Cancel or omit replay data under sustained pressure instead of queueing without bound.

Per player/round caps: 2 MiB encoded, 100,000 points, 120,000 total events. Across
the latest three rounds/four players, retain at most 24 MiB encoded, preferably in
temporary files. Bound decoded replay/render caches to 32 MiB across all cards;
decode on demand and cache completed paths/tiles rather than rebuilding every path
each frame. If a valid recording hits a limit, mark it incomplete. Invalid input
is rejected; drawing and valid recognition results remain independent.

Five seconds is the maximum additional blocking reveal wait, not a worst-case
transfer guarantee. Slow cards can arrive later. Bluetooth-only maximum-size logs
may remain unavailable; UI fallbacks and control delivery must still work. Tune
typical log encoding and rate limits from four-device measurements before release.
Expiry of older replays is explicit. Keep only the latest 100 detailed round
summaries plus exact cumulative totals/elimination metadata for long Survival games.

## 6. Android lifecycle and permissions

Keep the screen awake only while multiplayer UI is visible. After a verified peer
joins, start a `connectedDevice` foreground service while the app is visible and
required radio grants are available. It owns established-session work with a
user-visible notification and Leave action. Declare `FOREGROUND_SERVICE`, the
connected-device type and `FOREGROUND_SERVICE_CONNECTED_DEVICE`; meet the current
runtime prerequisites and Play declaration requirements. Stop when the session
ends. A service improves continuity but cannot guarantee process survival.

Alone/backgrounded: stop scanning/advertising and invalidate pending joins; restore
on foreground return. Connected/backgrounded: maintain coordination. Healthy app
switching alone does not pause everyone; detected connection loss pauses active
time for twenty seconds. Guest process death forfeits after its grace; host process
death ends the match after twenty seconds without restoration. There is no
automatic host succession. Cached finalized summaries survive both.

Verify the selected SDK manifest and runtime grants against current setup docs:

| Android | Planned Nearby permissions |
| --- | --- |
| 12/12L, API 31-32 | Wi-Fi state/change state and coarse/fine location through API 32; Bluetooth scan/advertise/connect |
| 13+, API 33+ | Bluetooth scan/advertise/connect; nearby Wi-Fi devices, with appropriate never-for-location flags |
| 17+, API 37+, target 37 | Local network access when using Nearby's WIFI_LAN medium |

Offer permission-denial recovery and an Android 12 location-services-off explanation
when required by the active discovery medium. Do not require a separate naming
permission: read Bluetooth name only after the existing connect grant, otherwise
use an available device/model name. Verify OEM behavior. Handle foreground-service
startup/notification failures explicitly rather than silently dropping the lobby.
Update manifest merging, dependency notices, privacy and store declarations for
the actual SDK. Offline play does not promise zero SDK diagnostic traffic online.

## 7. Additional required acceptance cases

- Crossed joins; incoming verification versus outgoing Join; Start versus a late
  admission; pending-slot expiration; fresh request generation after cancel.
- Lost remove/leave/close reason; revoked-secret reconnect; half-open heartbeat
  detection; new endpoint ID; stale old-endpoint callback; spectator reconnect.
- Guest/host process death; host backgrounded for 60 s; screen timeout while waiting;
  notification action; service startup failure; rotation, locale and theme changes.
- Pre-deadline snapshot whose guess commits after deadline; exactly-at-deadline
  commit; acknowledged success then disconnect; report queued behind replay data.
- One failed schedule acknowledgment; partially started void attempt; clock drift,
  offset uncertainty and explicit approximate-start choice.
- Writing-detector lock while others are recognized; AFK manual Ready and host
  removal; preparation timeout and continue-without-unready-guest behavior.
- Four Bluetooth-only maximum-size logs, sparse and dense drawings, slow relaying,
  dropped chunks, invalid headers, low-RAM decode/render and limit exhaustion.
- Points Challenge at 1 and 12 rounds, difficulty schedules beyond three rounds.
- Survival with acknowledged success then disconnect, missing result after cutoff,
  last-opponent forfeit, simultaneous failure/forfeit and host-elimination results.
- Rename before admission; stale full/in-match discovery row without restarting
  connected advertising; duplicate nicknames; TalkBack on status and replay cards.
- Android 12 location services off; mid-match permission revocation; current
  target-37 local-network protection; four mixed real devices fully offline.

## 8. Verified references

- [Nearby strategies](https://developers.google.com/nearby/connections/strategies)
- [Advertising and discovery](https://developers.google.com/nearby/connections/android/discover-devices)
- [ConnectionsClient API](https://developers.google.com/android/reference/com/google/android/gms/nearby/connection/ConnectionsClient)
- [Payload exchange](https://developers.google.com/nearby/connections/android/exchange-data)
- [BYTES limit](https://developers.google.com/android/reference/com/google/android/gms/nearby/connection/Connections#MAX_BYTES_DATA_SIZE)
- [Android permissions](https://developers.google.com/nearby/connections/android/get-started)
- [Connected-device service](https://developer.android.com/develop/background-work/services/fgs/service-types#connected-device)
- [Android clocks](https://developer.android.com/reference/android/os/SystemClock)

## 9. Fixed host and bounded progression

The original host remains authoritative for the entire session. A disconnected
guest reconnects only to that host with its existing credential. No host election,
migration credentials, inherited session clock or checkpoint takeover is used.
Permanent host loss ends the match on all devices after twenty seconds. A
reachable guest-only group cannot continue or select its own winner.

A guest is disconnected when its authenticated host endpoint is absent. The host
is disconnected when no authenticated guest endpoints remain. Derive this from
actual endpoint mappings, never cached roster flags. Publish connectivity before
membership changes can trigger match finalization. A host without another
connected session member must lose after grace rather than finalize a sole-player
victory. Explicitly committed final results remain unchanged by later idle loss.

Active guest loss pauses drawing, replay, preparation and progression. Return or
removal resumes automatically. Eliminated guest loss only updates missing names;
it cannot pause or block the connected group. Host loss always pauses an unfinished
match. If the host is eliminated in Survival, publish normal shared results and
stop the match instead of keeping that host as a spectator or transferring roles.

Preparation has a twenty-second overall deadline across automatic retries. Reveal
playback lasts ten seconds, then automatically advances. Nobody can hold a match
at a manual Ready screen. Points may continue with one active drawing participant
only while the host and another session member remain connected; an eliminated
guest counts as that second member. Survival can similarly finish with the last
active survivor while that connection exists.

Acceptance is staged: Tablet and S25 first (including pause/resume, grace expiry
and permanent host loss), four simultaneous players next, then a fifth device for
full-lobby rejection without disturbing the four admitted players. Retain all
known missing names for status and loss screens. Check simultaneous guest losses,
all-link loss, guest-only links and host elimination without granting false wins.

Guest audio suppresses loops only; it must not suppress local success/failure cues.
Observe the actual fixed-host role, preserve existing MediaPlayer ownership and pause semantics, and deduplicate connection-defeat cues without replacing committed final outcomes.
