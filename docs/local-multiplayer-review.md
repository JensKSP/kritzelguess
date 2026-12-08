# Local multiplayer plan review

Date: 2026-12-08. Reviewer: Claude Code, model `claude-opus-5-5` as reported
by the CLI. Scope: text-only independent review against the confirmed user
requirements and supplied repository facts; no implementation or device testing.
Claude had no tools and could not modify project files.

## Later user amendments

After both Claude plan reviews, the user required twenty-second disconnect grace,
pausing during active-player grace and automatic continuation on return or removal.
The final clarification fixes host ownership: a guest missing its host is
disconnected even if another guest is reachable; permanent host loss ends the
match for everyone, with no automatic migration. A host without any connected
member loses after grace. Eliminated guest loss does not pause play. Host
elimination in Survival ends the match with normal shared results on all devices.
Every screen lists all missing names. These requirements supersede historical
manual-Ready, non-pausing, any-peer-connectivity and host-succession proposals
quoted below. The final product/technical plans are authoritative. Device acceptance
is staged with Tablet/S25, four players, then a fifth full-lobby admission attempt.

## Disposition of the initial findings

The author checked the findings against source and current Android/Nearby docs,
then revised the [product plan](local-multiplayer-plan.md) and added the
[technical plan](local-multiplayer-technical-plan.md). The following are documented
changes, not claims that the future implementation is already verified.

| Finding | Disposition and evidence |
| --- | --- |
| F1: reconnect and lost removal | Addressed: persistent host advertising, targeted discovery, channel-bound reconnect proof, credential revocation, acknowledgment timeout, endpoint generations and app heartbeats. Technical sections 2-3. |
| F2: role races | Addressed: serialized role arbiter, deterministic crossed-join tie-break, first-admission lock, pending expiration and atomic Start. First human code confirmation remains a proposed UX choice; the user did not require automatic acceptance of unverified devices. |
| F3: waits | Partly accepted: host can remove AFK/unready guests between rounds; spectators do not block preparation. Keep the frozen current-round roster and terminal writing failure until timeout to preserve the confirmed all-recognized-or-timeout rule. The current-round wait is bounded to 120 seconds. Manual Ready intentionally waits rather than starting someone's round while they read. |
| F4: lifecycle | Addressed: process-scoped ownership, connected-device foreground service, screen-on while visible, explicit solo-background behavior and guest process-death forfeit. Use elapsedRealtime consistently and convert input timestamp bases. Technical sections 1, 4 and 6. |
| F5: deadline and traffic | Partly accepted: explicit schedule acknowledgments, control priority and report retries. Keep scheduled visible-guess commit time rather than retrospective snapshot-time scoring; grace is delivery only. The existing RoundTransitions.attempt/commitGuess uses the actual attempt elapsed time, so adding a final inference would change the existing game cadence. Product section 6 and technical section 4. |
| F6: replay budgets | Addressed: relay hidden batches during play, <=8-KiB chunks, backpressure, late-loading cards, compact encoding, 32-MiB decoded/render cap and physical Bluetooth-only acceptance. Five seconds is a UI blocking limit, not a transfer guarantee. |
| F7: Survival and disconnects | Addressed: acknowledged successes survive disconnection, missing result is explicitly a connection outcome, and forfeit is Did not finish. Last-opponent forfeit interrupts rather than awards an ordinary victory; mixed success/failure/forfeit has a concrete example. The two-second result cutoff remains a proposed policy. |
| F8: replay fidelity | Addressed: logical bounds, brush width, stable stroke IDs, explicit Clear and end-lock markers, current non-undoable Clear semantics and aspect-preserving rendering. |
| F9: Nearby details | Addressed with a correction: P2P_STAR, stable service ID, compact byte-limited names and metadata, stop broad discovery after commitment. Do not restart connected advertising for occupancy/name updates: the API documents possible STATUS_OUT_OF_ORDER_API_CALL and stopAllEndpoints would drop the session. Validate live membership during admission instead of claiming fresh discovery occupancy. |
| F10: permissions | Addressed: Android 12/13/17 permission matrix, denied/location-off recovery, name lookup after the existing radio grant, foreground-service prerequisites and store/privacy work. Exact SDK manifest merging remains an implementation check. |
| F11: start gate | Addressed: separate 150-ms measured release target from a proposed 250-ms runtime uncertainty threshold, three sample sets and an explicit approximate-start choice. |
| P3 and acceptance cases | Addressed: duplicate nickname suffixes, host Start-as-ready, removal scope, own replay access in all-fail rounds, device-specific update guidance, split source responsibilities and additional fault/performance/accessibility tests. |

## Proposed product choices retained

Survival continues until elimination, with a fixed difficulty and reshuffled pools.
First connections use code confirmation. Missing reports obey the two-second
cutoff; acknowledged reports are retained. The final opponent's forfeit does not
award a normal win. Writing failure keeps its current terminal semantics.
Recognition uses scheduled visible-guess commit time. Android 12 remains the
minimum; lowering it is a separate compatibility project. The device-name default
is a confirmed user request, with immediate editing and byte-safe truncation.
These are explicit defaults or confirmed requirements, not additional user approvals.

## Evidence for qualified disagreements

- [RoundTransitions.kt](../KritzelGuess/src/main/kotlin/de/koehlerspeyer/games/kritzelguess/game/RoundTransitions.kt)
  commits recognition at the current scheduled attempt elapsed time, and timeout
  occurs at zero remaining budget. Snapshot-time scoring is a separate rule change.
- [Nearby discovery](https://developers.google.com/nearby/connections/android/discover-devices)
  recommends stopping discovery when peers are connected.
- [ConnectionsClient API](https://developers.google.com/android/reference/com/google/android/gms/nearby/connection/ConnectionsClient)
  documents advertising restart failure while endpoints are connected. Keep
  advertising running rather than disconnecting players to update metadata.
- [Foreground-service requirements](https://developer.android.com/develop/background-work/services/fgs/service-types#connected-device)
  and [Nearby permissions](https://developers.google.com/nearby/connections/android/get-started)
  were checked before specifying the lifecycle and permission plan.

## Follow-up review

Claude completed the follow-up review (same reported model). Its six additional
findings were accepted: keep advertising until guest commitment; separate reconnect
intent/proof from human verification; clear half-open links before reconnect;
bound clock uncertainty and extend only result delivery cutoff; display pending
recognition until host acknowledgment; explicitly classify missing-report Survival
elimination versus a real forfeit. The product and technical plans were updated.
Unbounded approximate starts were removed. No third approval review is claimed.
Implementation now proceeds with these fixes and device acceptance still required.

## Original Claude report (verbatim)

# Review: Local multiplayer plan (2026-12-08)

This is a text-only review against the confirmed requirements. **Defect** marks a technical or correctness problem. **Product** marks a choice the user should confirm. § numbers refer to plan sections.

## P1: Resolve before the connection prototype

Implementation update: the original F1 recommendation below suggested 4–5 seconds
of idle detection. Four-device measurements later showed about 10.3 seconds of
Nearby teardown blocking traffic to a healthy peer. The current technical plan
uses twelve seconds of idle tolerance, followed by the unchanged twenty-second
reconnection grace after detected separation. The quoted review remains historical.

**F1. Reconnection cannot work as written (§3 table, §9, §10). Defect.**
- **Scenario:** Guest G drops for 3 s mid-round.
  - "Match running: No new admissions" implies the host has stopped advertising. G also stopped discovery when it joined.
  - Nearby needs a discoverable advertiser and a fresh `requestConnection`. G can never reconnect, so every brief drop becomes a forfeit.
  - "Host is unreachable: try reconnecting" has the same gap.
- **Scenario:** The host removes G and disconnects immediately.
  - The removal payload is lost with the link. G sees an ordinary drop and auto-reconnects with a still-valid identity.
  - Host close and voluntary leave have the same problem.
- **Scenario:** A Bluetooth link becomes half-open and `onDisconnected` arrives late. The 20 s window starts late and the round stalls.
- **Fix:**
  - Keep the host advertising for the whole session. Flag its endpoint info as "in match, reconnect only" and hide it from outsiders.
  - On disconnect, guests discover, filtered by session ID.
  - Issue a per-player secret at admission. A reconnect presents a new endpoint plus proof of that secret. The host swaps the endpoint mapping and drops late payloads from the old endpoint.
  - Revoke the secret on removal or leave. Answer revoked reconnects with "removed" or "left".
  - Send leave, close or remove, wait for an app-level acknowledgment or about 1 s, then disconnect.
  - Add app heartbeats, for example every 1 s, and treat a peer as suspect after 4–5 s of silence.
  - Reconnects should skip human code verification. State this explicitly.

**F2. Crossed joins and role commitment lack a tie-break (§3). Defect.**
- **Scenario:** A taps B's lobby while B taps A's.
  - Each device is "joining", so each rejects the incoming request. Both fail and restore their lobbies. Users retry, and the same thing repeats.
  - Alternatively, both requests are accepted and each side believes it is the guest.
- **Scenario:** C's request is in verification at A when A's user taps Join B. Which action wins is undefined.
- **Scenario:** A join is pending while the host presses Start.
- **Fix:**
  - Use one role-arbiter state machine: Idle, OutgoingPending, IncomingPending, Host, Guest.
  - For mutual requests between the same pair, apply a deterministic tie-break. For example, compare random session IDs. The lower ID becomes host, and the other side cancels its outgoing request and accepts.
  - Either disable Join while an incoming request is pending, or define that the tap cancels the incoming request.
  - Atomically reject pending joins when the match starts or the lobby fills.
- **Clarify verification UX (also Product):** "As soon as someone joins" implies host auto-accept within capacity, with removal afterward. In that case the code is informational only. Then "authenticated" means "handshake completed", not "user-verified". Say so.

**F3. Rules can create pointless or indefinite waits (§5, §6, §7, §9). Defect and Product.**
- **Writing detector (§5):** The canvas is locked, but the round waits for timeout. With three players recognized and one locked, everyone idles up to 60 s with no possible outcome change.
  - Fix: in multiplayer, make writing detection a non-terminal hint ("clear and keep drawing"). This is consistent with omitting Skip.
- **Departures (§6):** "Must not trigger the early-success condition" is ambiguous. If departed, forfeited or removed players stay in the participant set, every round after a departure runs to timeout.
  - Fix: freeze the participant set at round start. A player inside the reconnect window still counts.
  - After a voluntary leave, removal or forfeit, remove that player and re-evaluate "all remaining recognized". Require at least one recognition.
- **Next-round Ready (§7):** There is no timeout. One player puts the phone down and the match stalls forever.
  - Fix: auto-ready N s after playback ends, plus a host "Continue now" action.
  - Spectators' reconnect windows must not block the next round (§9).
- **Preparation timeout (§5):** Retry or return-to-lobby only. Add a host "continue without X" action that records a forfeit.

**F4. Lifecycle and background execution are undefined (§9, §10). Defect.**
- **Scenario:** The host takes a phone call mid-round.
  - Coordination timers live in UI scope and may be throttled. A low-RAM device kills the process, which ends the session for everyone.
- **Scenario:** A waiting player (recognized, spectating or watching the reveal) doesn't touch the screen. The screen times out, the background path triggers, and the device may enter deep sleep.
- **Scenario:** A guest process dies. The §9 table doesn't cover this, and the credential and event log are lost.
- **Fix:**
  - Keep the session in a process-scoped owner. Run a foreground service of type `connectedDevice`, started while in the foreground on entering multiplayer. This needs `FOREGROUND_SERVICE_CONNECTED_DEVICE` and the Play FGS declaration.
  - Keep the screen on in the lobby, rounds and reveal.
  - Decide whether guest process death is a forfeit or a rejoin using a persisted credential.
  - Define advertising and discovery behavior while backgrounded in the lobby.
- **Clocks:**
  - Use `SystemClock.elapsedRealtime` for session time.
  - `MotionEvent` times use the `uptimeMillis` base, which stops in deep sleep. Convert them at receipt instead of mixing time bases.

## P2: Settle in the plan during steps 1–4

**F5. Recognition timing at the deadline is ambiguous (§5, §6). Defect.**
- **Scenario:** A player draws until 0.2 s before the deadline, and a slow phone returns inference 0.4 s after it.
  - "Never scores after deadline" and "already-produced reports" disagree about whether this counts.
  - The outcome then depends on hardware.
- **Fix:**
  - Recognition time is the timestamp of the classified input snapshot.
  - Freeze input at the deadline and allow one final inference on that snapshot within the grace period.
  - The host accepts a report if snapshot time ≤ budget and the report arrives before the cutoff. Points use snapshot time.
- **Scenario:** Replay batches queued on the same Bluetooth link delay a success report past the 2 s cutoff.
- **Fix:**
  - Give control messages priority over replay data and cap in-flight replay bytes.
  - Repeat the report in the end-of-round summary.
- **Start schedule:** Devices must acknowledge the start schedule before T − margin. Otherwise the host reschedules, so no device can start late.

**F6. Replay transfer and rendering budgets are unrealistic worst-case (§7, §8). Defect.**
- **Relay cost:** In a star topology, the host relays three logs to three guests.
  - At the 2 MiB cap, that is about 6 MiB in and 18 MiB out at the host.
  - On Bluetooth only (Wi-Fi off or no bandwidth upgrade), this takes minutes, not the 5 s wait.
- **Payload size:** Nearby BYTES payloads are capped at 32 KiB (`MAX_BYTES_DATA_SIZE`). Batches, result summaries and full resyncs need chunking, or STREAM/FILE payloads.
- **Fix for transfer:**
  - Relay batches to all peers during the round; they stay hidden until the reveal.
  - Use compact encoding: delta plus varint on the 1024 grid, with millisecond time deltas.
  - Measure typical log size, which is likely tens of KiB.
  - Set the reveal wait from measured Bluetooth-only throughput.
  - Show "loading" cards that fill in late without affecting results.
- **Rendering:** Four 100k-point replays at once will jank low-end devices, and 24 MiB encoded can decode to far more.
- **Fix for rendering:**
  - Keep logs encoded and decode on demand.
  - Cache completed strokes as paths or bitmaps.
  - State the decoded-memory cap as a number.

**F7. Survival connection outcomes contradict §6 labelling (§6, §9). Defect and Product.**
- **Scenario:** G is recognized at 12 s, drops at 13 s and reconnects after the 2 s cutoff.
  - §9 eliminates G like a normal failure, but §6 promises connection outcomes are labelled separately.
  - Fix: label this "Result not received (connection)".
  - Product: optionally extend result collection for players inside their reconnect window, with a "waiting for X" status.
- **Scenario:** In Survival, A and B are active and C is a spectator. B forfeits.
  - Under "fewer than two remain", the match is interrupted with no victory, although A is the last player standing.
  - Fix: define "remain" for Survival and decide whether a last-opponent forfeit awards a win.
- **Scenario:** In the same round, A is recognized, B fails and C forfeits. Define the outcome.

**F8. Replay fidelity details are missing (§7). Defect.**
- **Canvas shape:** State whether the 1024 logical canvas is square. If height varies with aspect ratio, replays clip or distort. Ship each log with its logical bounds and stroke width.
- **Undo and Clear:**
  - Log Undo as "remove stroke N" and Clear as its own event, so replay never re-derives undo-stack semantics.
  - State whether Undo can follow Clear.
- **Replay end:** Log a recognition-freeze or deadline-lock marker so each replay's end is defined.

**F9. Nearby advertising specifics are missing (§1, §2, §3). Defect.**
- **Strategy:** Name it. Host/guest with three spokes needs `P2P_STAR`, with the same service ID and strategy on both sides.
- **Endpoint metadata:**
  - The endpoint name and info are fixed per advertising session and have a small byte budget.
  - Renaming, occupancy changes, "full" and "in match" all require restarting advertising. This causes lost/found events for discoverers and may disturb pending requests.
  - 32 emoji characters plus IDs, version and occupancy may exceed the budget.
- **Fix:**
  - Use compact binary endpoint info.
  - Limit names by bytes and grapheme clusters.
  - Debounce advertising restarts on rename.
  - Explicitly stop discovery once a device is host or guest, since discovery degrades connections.

**F10. Permissions and declarations are not enumerated (§2, §10). Defect.**
- **Per-version permissions:**
  - Android 12/12L: Nearby lists `ACCESS_FINE_LOCATION`, and the Wi-Fi medium may need location services switched on.
  - Android 12 and later: `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE` and `BLUETOOTH_CONNECT`.
  - Android 13 and later: `NEARBY_WIFI_DEVICES`.
  - Verify exact `maxSdkVersion` values against current docs. Specify denial and "location off" recovery.
- **Default name:**
  - `BluetoothAdapter.getName` needs `BLUETOOTH_CONNECT`. Compute the default name after the grant so the advertised and displayed names match.
  - Verify per OEM whether the `Settings.Global` device name is readable.
- **Later LAN transport:** For targetSdk 37, check local-network permission enforcement and its effect on Nearby's Wi-Fi LAN medium.
- **Declarations:** Add the FGS type and permission (F4) to the store and privacy tasks.

**F11. The start-alignment gate can block forever (§10, §11). Defect.**
- If the runtime gate uses the 150 ms release target, jittery Bluetooth keeps the group stuck in preparation.
- Fix:
  - Use a looser runtime threshold with minimum-RTT sampling.
  - Give the host a "start anyway" action after a few retries.
  - Keep 150 ms as a release measurement only.

## P3: Minor and clarity
- §3: Say explicitly that advertising continues during a match (F1).
- §4: Duplicate nicknames make reveal cards ambiguous. Add a slot number or suffix.
- §4/§9: Two points are unstated:
  - whether pressing Start counts as the host being ready;
  - whether the host can remove players mid-match, and whether that counts as a forfeit.
- §7: In the nobody-succeeded branch, state whether players can still open their own replays manually.
- §9: Staged Play rollouts make version mismatches common. The message should name which device must update.
- §10: To respect the 500-line limit, plan separate files from the start: arbiter, protocol codec, round reducer, replay codec, renderer.
- §12: Move the reviewer-login note into the review log. It is process status, not plan content.

## Missing acceptance cases (§11)
- Mutual join between the same pair; a Join tap during incoming verification; a join arriving during Start.
- Lost removal, leave or close payload; a kicked device's auto-reconnect is refused.
- Half-open link caught by heartbeat; reconnect with a new endpoint ID; stale old-endpoint payloads ignored.
- Guest or host process death; host backgrounded for 60 s mid-round; screen timeout while waiting.
- Snapshot before the deadline with the inference result after it; a report delayed behind replay traffic.
- Writing detector triggers while others are recognized.
- One AFK player at Ready; preparation timeout with "continue without".
- Bluetooth-only four-player transfer of maximum-size logs; low-RAM decoding of four replays.
- Points Challenge with 1 and 12 rounds; increasing and random difficulty schedules beyond three rounds.
- Survival:
  - a player succeeds, then disconnects;
  - the last opponent forfeits;
  - a failure and a forfeit happen in the same round.
- Rename and full/in-match flag updates visible to other discoverers.
- Rotation, locale or theme change during a round or reveal; TalkBack on the participant strip and reveal.
- Android 12 with location services off; permission revoked mid-match.

## Assessment
The plan is well structured and faithful to the confirmed requirements. Result finality, bounded data and identity separation are handled thoughtfully. The main risks are transport mechanics, not game rules:
- reconnection as written cannot succeed;
- role races lack a tie-break;
- several rules can stall a match.

Lifecycle (foreground service, screen-on, clock base) and Bluetooth-only replay transfer also need concrete designs. Resolve the P1 findings before step 1. The P2 findings can be settled during steps 1–4.

## Unresolved product decisions
1. **Survival length:** "N rounds" could mean until elimination (as planned), a configurable cap, or sudden death with a shrinking timer to guarantee an end.
2. **Joining:** auto-accept up to capacity with remove-later, or host approval with code comparison.
3. **Briefly disconnected Survival player:** extend result collection, or eliminate at the 2 s cutoff.
4. **Last-opponent forfeit in Survival:** does it award a win?
5. **Writing detection in multiplayer:** hint only, or terminal lock.
6. **Recognition time:** snapshot time (fair across hardware) or inference completion time.
7. **Platform reach:** keep minSdk 31 or revisit it for the "broad availability" requirement.
8. **Name privacy:** the confirmed default name is broadcast before the user can edit it, and device names often contain real names. Confirm this is acceptable.

## Follow-up Claude report (verbatim)

# Follow-up review: revised local multiplayer plans (2026-12-08)

This is a text-only review of planned architecture. Nothing here verifies implemented or tested behavior. I did not reopen the retained product choices. Apart from F1, I found no other conflicts with the authoritative requirements. Several fixes still interact incorrectly.

## P1

**F1. Crossed joins still cannot resolve (product §3 table, technical §3).**
- **Problem:** In the table, "Joining another lobby" sets "Own lobby advertised: No". The tie-break says the lower-ID device "keeps its host session", which needs it to still be advertising.
- **Scenario:** A taps B while B taps A. Both stop advertising, so neither incoming request arrives, or it arrives at a non-advertiser. Both fail, restore their lobbies, and the users retry into the same loop. This is the original F2 scenario.
- **Fix:**
  - Keep advertising during OutgoingPending. While it lasts, accept only a crossed request from the target's session ID and reject everything else.
  - Call `stopAdvertising` only on verified guest commitment. Stopping while connected is allowed; only a restart is problematic. This still satisfies "joining removes own lobby".
  - Carry the requester's session ID in its `requestConnection` endpoint info so the pair can be detected.
  - Prototype how Nearby reports two simultaneous requests between the same pair, which may surface as an already-connected or IO error. Then pin the cancel/accept sequence for each side.

## P2

**F2. The admission funnel can starve reconnects (technical §2).**
- **Scenario 1:** In the lobby, a first-join candidate sits in human code confirmation for up to 30 s. This occupies the single unauthenticated slot. Meanwhile, an existing guest drops and its reconnect is refused, so a 20 s window can expire into a forfeit.
- **Scenario 2:** During a match, outsiders tap stale rows. To return a cached "Busy/Full" response, the host must accept the connection, which uses the slot and adds Bluetooth load.
- **Problem:** At `onConnectionInitiated`, the host cannot yet tell a reconnect from a new join.
- **Fix:**
  - Put intent (new join or reconnect, plus session ID) in the requester's endpoint info.
  - When full or in a match, use `rejectConnection` for new joins without accepting. Discoverers then show a generic "Unavailable (full, playing or declined)".
  - Give reconnect proofs a separate lane with a short authentication timeout, about 3 s.
  - Never let human confirmation block a reconnect.

**F3. Half-open recovery is underspecified (technical §2).**
- **Scenario:** After the 5 s suspicion timeout, Nearby still considers the old link connected. The guest rediscovers the host, often under the same endpoint ID. `requestConnection` then fails as already connected, or the hub keeps a ghost endpoint.
- **Fix:**
  - On suspicion, both sides call `disconnectFromEndpoint(old)` before targeted reconnect.
  - Treat a reconnect to the same endpoint ID as normal.
  - Add this case to the step 1 prototype; "replaced endpoint" alone does not cover it.

**F4. Approximate start breaks the result cutoff (technical §4, product §5/§6).**
- **Problem:** Uncertainty is unbounded under "Start with approximate timing", but the host finalizes at its own deadline plus 2 s.
- **Scenario:** A client offset 2.5 s late commits a valid guess before its local deadline. The host has already finalized, so the guess is lost. That player effectively had less drawing time, which the plan forbids.
- **Fix:**
  - Define each device's deadline as local start plus budget.
  - Set the host cutoff to the latest estimated participant deadline plus measured uncertainty plus grace.
  - Cap approximate-start uncertainty, for example at 1 s or below.

**F5. Local success is shown before it is authoritative (product §5 vs §6/§9).**
- **Problem:** §5 says to show success immediately on recognition. A report that misses the cutoff becomes "Result not received".
- **Scenario:** Locally, the player saw "Recognized!". The host's reveal then shows the bundled example ("nobody succeeded"), or Survival eliminates the player.
- **Fix:**
  - Show "Recognized – confirming…" with a frozen canvas until the host acknowledges.
  - Make the final label follow the host's committed result.
  - Add an acceptance case for this.

**F6. Survival classification of "Result not received" contradicts itself (product §6/§9).**
- **Problem:** §9 calls it a connection outcome. "Fewer than two remain because of connection failure" means interrupt with no victory. "Normal elimination to one survivor" means a winner.
- **Scenario:** A is recognized. B's result is not received, but B reconnects within the window. Is A an ordinary winner, or is the match interrupted?
- **Scenario:** A fails and B's result is not received. Is B tied with A or Did not finish?
- **Fix:** Classify explicitly. For example: report not received while the link recovers within the window counts as an elimination labelled "(connection)" and can still yield a winner. Only an expired window counts as a forfeit.

## P3 (clarify, not blocking)

- **Forfeited credential:** State whether it is revoked, demoted to spectator, or kept. "Join the next round" and "Did not finish" otherwise overlap after a 20 s forfeit.
- **"Alone again":** Define it relative to reserved reconnect windows in the lobby. Restore discovery and rename only after the windows close; rename requires zero connected endpoints.
- **Survival length:** The requirement says "N rounds with elimination". Unbounded until elimination is a reasonable reading but remains unconfirmed product decision 1 from the original review. It was not in the list of retained choices, so get it confirmed.

## Assessment

The revised plans consistently cover reconnect identity, revocation, lifecycle, deadlines, replay budgets and permissions. They also respect the advertising-restart constraint. Fix F1 before the connection prototype. Settle F2 and F3 during it, and F4 to F6 before the Points Challenge and Survival milestones. Everything remains a plan until it is validated on four physical devices.
