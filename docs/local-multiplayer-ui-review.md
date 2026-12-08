# Local multiplayer UI review

Date: 2026-12-08. Reviewer: **Claude Code, `claude-opus-5-5`**, as reported by
the actual CLI response. Status: initial and follow-up reviews complete; current coverage and dispositions are below.
The original Claude review made no edits. The follow-up below records the changes
authorized after its findings were assessed.

## Initial audit: method and evidence

The requested review ran through the logged-in `/usr/bin/claude` CLI with only
Read, Glob and Grep tools, disabled hooks/commands/MCP, plan permissions and no
session persistence. Its transcript contains **26 Read calls**, including
successful multimodal reads of **all 14 requested PNGs**, with no tool errors.
The review took about 3 minutes 29 seconds. Claude did not run tests or commands.

The exact CLI JSON transcript is retained locally at
`/tmp/kritzelguess-claude-ui-review.json`; the extracted reviewer response is at
`/tmp/kritzelguess-claude-ui-findings.json`. The raw transcript includes image
payloads and stays outside Git. This document summarizes that response rather
than replacing its detailed evidence and recommendations.

Image manifest, verified against actual Read tool calls:

| Run and device role | Images actually opened |
| --- | --- |
| `c80974d3-points`, HONOR tablet host | `host-lobby`, `host-paused`, `host-round_1`, `host-round_2`, `host-round_3`, `host-results` |
| `c80974d3-points`, Samsung S25 guest | `guest-lobby`, `guest-paused`, `guest-round_1`, `guest-round_2`, `guest-round_3`, `guest-results` |
| `1bd8261c-isolation`, earlier fixed-host APK | `host-defeat`, `guest-defeat` |

Each filename has its run prefix and `.png` suffix under
`/tmp/kritzelguess-multiplayer-e2e/<run>/<role>/`.
The files named `results` actually show the final **round reveal**, with a
Match results button; they do not capture the separate final match screen.
The earlier guest defeat capture has another app's picture-in-picture overlay;
Claude correctly excluded that overlay from app findings.

Claude also read current multiplayer lobby/match/reveal/route/replay UI, shared
GameHeader, app root, lobby state, English multiplayer strings and the product
plan. It compared these with the fixed-host rules supplied explicitly in the
review prompt. Findings from newer source, including the Survival lobby rule,
are distinguished from screenshot evidence.

## Proposed findings

Priorities below are **Claude's proposed ratings**, awaiting maintainer review.
Image evidence does not establish animation, timing, physical touch-target size,
TalkBack behavior or completed test flows. S = current source; I = image;
P = product specification. Exact file/line evidence is in the extracted response.

| ID | Priority | Evidence | Finding and suggested action | Disposition |
| --- | --- | --- | --- | --- |
| MP-UX-01 | P1 | S; arrow visible in I | Guests leave an unfinished match on one Back press without confirmation; consider confirming irreversible departure. | Accepted; shared production Back/Leave confirmation for unfinished guests plus existing host protection; instrumentation test added, device execution pending. |
| MP-UX-02 | P2 | I + S | Reconnect copy mixes host and guest cases; show a concise explanation appropriate to the missing host or guest. | Accepted; role-specific host/guest/isolated-host copy in all nine locales. |
| MP-UX-03 | P2 | I + S | The pause banner pushes the phone canvas down and leaves active-looking controls; consider a compact, visually distinct pause treatment. | Partly addressed by shorter role-specific copy. Overlay/layout redesign deferred: captures show no unreachable controls, and changing canvas placement needs interaction evidence. |
| MP-UX-04 | P2 | Earlier I + unchanged S | Defeat copy does not distinguish missing host from host losing every member; explain the actual reason. | Accepted; distinct host, guest and abandoned-process explanations in all nine locales. |
| MP-UX-05 | P2 | S + P | Survival results do not explain a host-elimination ending; add a clear end-reason line. | Accepted; shared Survival host-elimination ending explanation inferred from fixed host and final round. |
| MP-UX-06 | P2 | S + P | Final results lack an explicit winner/tie headline and specified per-round/elimination details; make the shared outcome explicit. | Accepted; explicit winner/tie, expandable per-round Points details and Survival elimination rounds. Forfeits excluded; committed wins survive later idle loss. |
| MP-UX-07 | P2 | S | Host Start precedes settings, and Survival rules are separated from the format control; review lobby ordering and rule proximity. | Accepted; settings and nearby Survival rules precede Start/Ready, with existing selectors retained. |
| MP-UX-08 | P2 | I + S | Play and Replay overlap after playback ends; distinguish Play/Pause from Restart. | Accepted; Play/Pause icons and separately named Restart; ten-second shared timeline unchanged. |
| MP-UX-09 | P2 | I + S | Clickable replay cards have no visible fullscreen affordance; add an expand icon or hint. | Accepted; visible fullscreen icon, retaining the existing accessible card action. |
| MP-UX-10 | P2 | I + S | The drawing header mixes potential points, solo statistics and model jargon; clarify shared scores. Claimed later-round score divergence remains unverified. | Deferred: changing shared solo/multiplayer header semantics needs confirmed score evidence and a targeted design; later-round divergence was unverified. |
| MP-UX-11 | P3 | I + S | Points reveals show Round N without the configured total; show Round N of M. | Accepted; Points reveals show Round N of M; Survival retains Round N. |
| MP-UX-12 | P3 | I + S | Results repeat recognized status in badge, caption and strip; reduce duplication while preserving exceptional statuses. | Deferred: the strip still conveys forfeits and missing members omitted from normal replay cards; preserve exceptional statuses until additional captures. |
| MP-UX-13 | P3 | I | Empty attempts look like blank rendering/loading tiles; consider a Nothing drawn placeholder. | Accepted; recordings with no stroke starts show a Nothing drawn placeholder. Erased-stroke histories still replay faithfully. |
| MP-UX-14 | P3 | S | Own-replay dialog gives one entry half the grid width; use a single column or fullscreen view. | Accepted; a single replay entry uses the full available grid width. |
| MP-UX-15 | P3 | I | Tablet results stretch names and scores apart while leaving unused space; consider a centered content width and larger example. | Deferred visual polish: no demonstrated overflow; assess tablet/landscape/four-player screenshots before changing widths. |
| MP-UX-16 | P3 | S | Readiness text remains static and the guest toggle can read like a status; make current readiness and next action explicit. | Accepted; host readiness hint reflects actual state and guest controls use explicit first-person actions. |
| MP-UX-17 | P3 | S | Joined guests see format/round count without difficulty or time; show a complete read-only settings summary. | Accepted; read-only format, difficulty, round count and per-round time summary for guests. |
| MP-UX-18 | P3 | S | The host-only leave dialog also describes a guest action; make its text role-specific. | Accepted; host-only session-ending text and separate irreversible guest-match warning. |

The accepted changes keep existing game and transport APIs and test selectors.
Five focused policy/result tests pass in the scoped pure Kotlin batch (33 tests
total); they cover irreversible guest exit, host protection, ties, forfeit
exclusion and a committed win surviving later idle connection loss. The production
Back-handler/dialog instrumentation test was added without fake inference and
still requires central device execution. Full checks and refreshed screenshots
remain pending. Accessibility concerns require runtime assessment; no blanket
redesign or new match-state field was introduced.

## Observed strengths and uncovered cases

Claude observed readable missing names on both devices, no visible clipping in the
supplied captures, appropriate failed-round example content, and replay cards with
names, outcomes, times and points. Undo/Clear visibly disable during a pause.

The initial audit had **no visual acceptance evidence** for single-device play, Survival,
three/four-player sessions, joined lobby controls, verification dialog, countdown,
fullscreen/own-replay dialogs, the final match screen, landscape, dark theme,
German/other locales, larger fonts or TalkBack. Current source inspection cannot
replace these captures or interaction tests. The requested one/two/three/four
participant matrix across both complete formats remains a separate validation
task, tracked with the parent chat and
[validation checkpoint](local-multiplayer-validation.md).

Follow-up checks proposed by Claude include pause/end announcements, replay
reading order, long localized target names, spectator status and current-APK
defeat captures. Historical screenshots must not be presented as coverage of later
source changes.

## Follow-up audit: three-player Points

Claude Code (`claude-opus-5-5`) completed a second actual read-only audit in about
2 minutes 20 seconds. Its transcript verifies **25 Read calls**, including all
**12 approved PNGs**, with no tool errors or additional image reads. The exact
transcript is `/tmp/kritzelguess-claude-ui-followup.json`; the extracted response
is `/tmp/kritzelguess-claude-ui-followup-findings.json`. No tests were run by Claude.

The approved images came from `c4064e28-party-normal-points` under the current
acceptance matrix: host, guest1 and guest2, each with round 1, round 2, round 3
and results captures. Clean copies were provided in
`/tmp/kritzelguess-ui-followup-safe/`. These show three-player Points reveals,
including a dark-theme phone and two light-theme tablet captures. Scroll-position
cropping of the lower Ready button was checked against the scrollable source;
it does not establish an unreachable control.

The files named results still show the last **round reveal**, with a Match results
button. The separate COMPLETE screen, winner headline and expanded per-round
summary are consequently still verified from source rather than images.

The Solo Easy (`edabfd38`) and Medium (`9dcf64d8`) reports both record a pass.
Their supplied screenshots contained unrelated picture-in-picture app content;
all 26 Solo images were withheld from Claude and excluded from this visual review.
Claude received only sanitized pass/scope metadata and current Solo UI source.
It confirmed the reactive GameRoutes implementation from source, without claiming
Solo visual acceptance. The generic party report scope mentions four players and
fault scenarios, but this run admitted three players; those broader claims are
not supported by this follow-up.

| Earlier IDs | Follow-up result | Evidence or remaining limit |
| --- | --- | --- |
| MP-UX-08, 09, 11, 13 | Image verified | Play/Restart icons and labels, fullscreen affordances, Round N of M and Nothing drawn are visible across the three devices. |
| MP-UX-01, 02, 04, 05, 06, 07, 14, 16, 17, 18 | Source verified | Implementations are present; the relevant dialogs, lobby, pause/defeat, Survival or COMPLETE views were not supplied as clean current captures. |
| MP-UX-03, 10, 12, 15 | Deferred | The stated layout/header/duplication/tablet design decisions remain deferred; no new functional blocker was demonstrated. |

Claude reported no new P1/P2 issue and four P3 follow-ups:

| ID | Finding | Disposition |
| --- | --- | --- |
| MP-UX-F01 | Cumulative standings below round results have no explicit totals heading. | Deferred clarity improvement. Values agree across devices and per-round cards; add a heading in a focused presentation follow-up. |
| MP-UX-F02 | Empty-attempt cards can expand to a blank fullscreen canvas. | Deferred minor interaction improvement. Keep the current validated replay flow; later hide empty expansion or repeat the Nothing drawn placeholder in fullscreen. |
| MP-UX-F03 | Restored connection-defeat states can retain the unfinished-match Back confirmation. | Deferred wording/path refinement. The explicit Back to lobby action remains available and the extra confirmation does not change results. Runtime capture of this restore path remains missing. |
| MP-UX-F04 | Ready disables without visibly confirming readiness. | Accepted: the disabled button now says Ready using the existing translated resource; its tag, enable policy and automatic progression are unchanged. This source change postdates the frozen screenshots. |

No clean Solo, four-player, Survival, actual final-match, fullscreen/own-replay,
current pause/defeat, non-English, landscape, large-font or TalkBack visual coverage
is established by this second audit. Dark-theme coverage is limited to the captured
Points reveals. Still images do not verify audio or replay timing. Final-match-only
win/loss sounds remain a possible enhancement; the current requirement distributes
existing round success/failure cues and explicit connection-defeat cues.


## Four-player capture follow-up

Local visual screening covered all twelve clean English captures from the passing
four-player Points/Easy run `c141e0bb` on frozen APK `7256ead`: HONOR host and
PixelTablet guest3 in light theme, and Pixel8 guest2 in dark theme, each at the
three round reveals and the capture named results. Guest1/S25 captures were
excluded entirely because of unrelated picture-in-picture content. The approved,
byte-identical image manifest is `/tmp/kritzelguess-ui-four-safe/manifest.json`.

The four replay cards fit a two-by-two grid with readable player, outcome and
score text; no material new horizontal clipping or overlap was observed. The
captured standings and navigation actions remain readable on the phone and both
tablets. A partial button at a captured scroll position does not establish an
unreachable action. These stills do not test scrolling, replay motion or audio.
The files named results still show Round 3 reveal, not COMPLETE; they do not
verify the final winner headline or expanded final summary. Newer capture-wait
source changes were not installed on this frozen APK.

At this checkpoint the actual Claude follow-up was incomplete. Automatic approval review first
rejected a scope containing private source and twelve screenshots. A safer scope
was then approved: only the three clean Round 2 screenshots, with no source,
repository context or metadata files. The CLI restricted Read to those three
PNGs in an isolated directory and disabled other tools, hooks, skills and MCP.
Claude exited before any tool call because the account had reached its five-hour
usage limit (reported reset: 18:20 Europe/Berlin). The transcript contains zero
Read calls and no image review; this attempt establishes no new Claude visual
verification. Its exact record is `/tmp/kritzelguess-claude-ui-three-only.json`.


## Current two-player final results

Both English final-results screenshots from the passing current-source Points/Easy
run `c033e4af` were locally inspected after the harness began waiting for the actual
final-screen callback. The host tablet and dark-theme guest phone now visibly show
Match results, E2E host wins, and matching totals of 1798 and 899 points. The host
has Back to lobby and Leave actions; the guest shows Waiting for the host and Leave.
No clipping or overlap was observed in these captured final views. The per-round
results disclosure is visible but collapsed, so its expanded contents remain
unverified by these screenshots. These are local observations, not a Claude review.

Two byte-identical, screened QA images are included for PR inspection. They contain
only the English app interface with generated E2E player names and drawings, with
no unrelated overlays, lobby codes or device identifiers:

- [Two-player final results](screenshots/multiplayer-two-player-final-results.png):
  host capture from current-source run `c033e4af`; verifies the actual final view.
- [Four-player round replays](screenshots/multiplayer-four-player-round-replays.png):
  host Round 2 capture from `c141e0bb` on frozen APK `7256ead`; verifies four cards,
  not a current-source four-player final screen.


## Current four-player final results

The clean English host tablet and Pixel 10 Pro captures from passing Points/Easy
run `18a273b8` (matrix `6192d993`) were locally inspected at Round 2 replay and
rendered COMPLETE results. All four generated names are readable, with matching
final totals of 1797, 899, 898 and 898 points and the headline E2E host wins.
The host shows Back to lobby and Leave; the guest shows Waiting for the host and
Leave. No material clipping or overlap was observed in either final view.

The replay cards form a readable two-by-two grid. Those captures were scrolled;
headers and buttons partly outside their viewport do not establish an unreachable
action. These stills do not verify replay motion, audio, expanded per-round
results, or other matrix cells. This is a local visual check, not a Claude review.

[Four-player final results](screenshots/multiplayer-four-player-final-results.png)
is the byte-identical screened host capture. It contains the English QA interface,
generated E2E names and the bundled example, without unrelated content overlays,
lobby codes or device identifiers.


## Completed Claude follow-up: replay grid and actual four-player finals

After the reported usage window reset at 18:20 Europe/Berlin on 2026-12-08,
Claude Code (`claude-opus-5-5`) completed the requested image-only follow-up.
The transcript verifies exactly **three successful Read calls**, each returning
one image. Read was the only available tool, restricted to those three screened
PNGs in an isolated directory; hooks, skills, slash commands and MCP were disabled.
No source, repository context, reports or metadata files were supplied or read.
There were no permission denials, tool errors or quota errors in this attempt.

The actual images were:

| Capture | Provenance and visual scope |
| --- | --- |
| [Four-player replay grid](screenshots/multiplayer-four-player-round-replays.png) | The existing byte-identical HONOR host Round 2 capture from `c141e0bb` on frozen APK `7256ead`; four replay cards in light theme. |
| [Reviewed host final results](screenshots/multiplayer-four-player-reviewed-host-final-results.png) | Actual host COMPLETE screen from the passing four-player Points/Easy run `a67f3af2`, in light theme. |
| [Reviewed guest final results](screenshots/multiplayer-four-player-reviewed-guest-final-results.png) | Actual Pixel 10 Pro guest COMPLETE screen from the same `a67f3af2` run, in dark theme. |

These two new final images are byte-identical copies of the screened PNGs Claude
read. They contain only the English QA app interface, generated E2E names and
drawings, and generic status bars, without unrelated overlays, verification codes
or device identifiers. The earlier `18a273b8` capture above retains its separate
provenance; it was not substituted or relabelled.

Claude reported **no new material UI findings** in this scope. It found the four
replay cards readable without overlapping player, outcome, time or score text.
The actual host and guest final summaries show matching totals of **1799, 899,
899 and 899 points**, a host winner headline and shared second-place ranks. The
host's Back to lobby and Leave actions and the guest's Waiting for the host and
Leave controls are readable and visible.

The replay capture partially crops the lower Ready button at its current scroll
position. Claude explicitly did not infer that the action is unreachable. The
faint border of the light-theme example card and repeated recognition labels were
cosmetic observations, not material findings. Generated QA drawings were not
assessed as an app rendering-quality defect.

The exact transcript remains local at
`/tmp/kritzelguess-claude-ui-three-results-only.json`; the extracted response is
`/tmp/kritzelguess-claude-ui-three-results-findings.json`. Raw transcripts, image
payloads and session metadata are not committed. The earlier quota-limited
attempt remains recorded above and is not counted as an image review.

This completes the requested narrow Claude visual follow-up, not full UI or
functional acceptance. Stills cannot establish scrolling reachability, touch
interactions, replay motion, timing, audio, font scaling or accessibility-service
behavior. The per-round details remain collapsed in these final captures;
landscape and additional locale/theme/device combinations were not reviewed.
Contrast was judged visually, without measured ratios.
