# Local multiplayer UI review

Date: 2026-12-08. Reviewer: **Claude Code, `claude-opus-5-5`**, as reported by
the actual CLI response. Status: review complete; selected fixes implemented, central validation pending.
The original Claude review made no edits. The follow-up below records the changes
authorized after its findings were assessed.

## Method and evidence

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

There is **no visual acceptance evidence here** for single-device play, Survival,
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
