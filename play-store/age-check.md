# Parent permissions and Google Play signals

The app uses explicit parent-controlled permissions for Play together and sharing
drawings. It has no blanket 16+ minimum for these features. A grown-up enables
each permission separately in **Options → For parents**. Both default to off.
Existing manual age answers are ignored for permission decisions. Solo and
pass-and-play remain available without the gate.

See [the checked policy, region and SDK assessment](parental-controls.md) for the
product design, limits of the adult setup and open publication requirements.

## Independent decisions

| Condition | App behavior |
| --- | --- |
| Parent has not enabled the requested feature | Ask for a grown-up; do not ask the child for an age or request Google signals yet |
| Parent enabled it; a valid Google age band is shared | Allow any age band unless Google approval is blocked |
| Google approval pending or declined | Require the Google approval; a local PIN cannot override it |
| Mandatory sharing without a usable signal | Require Google Play verification; no local override |
| Optional signal absent or installation not owned by Play | Use local parent permission; no manual child-age question |
| Invalid band, unknown sharing requirement or transient failure | Offer retry |
| Previously stored Google block with no fresh eligible response | Keep Google verification required |

Google Age Signals **0.0.6** remains the regional/app-approval check. Optional
sharing prompts are not repeatedly requested. A retry after a Google block can
request sharing again so a changed Family Link setting can take effect. An
interrupted check restores as Retry, rather than automatically opening consent.

## Rules and settings

The drawing rule remains general: do not draw anything inappropriate or anything
that makes others uncomfortable. Existing `rules_version = 1` acceptance remains
valid across rounds, app restarts and wording changes. Unconfirmed rules recheck
current parent permission and Google status after recreation.

The grown-up's birth date is used only during initial PIN setup and is discarded.
The app retains only a salted PIN hash, separate permission choices, failed-PIN
attempt limits, a Google-block flag and rule acceptance. Neither raw PINs nor ages,
Google bands, sources or install IDs are retained. Birth date/PIN input and an
unlocked settings session are not restored. Clearing app data removes the setup,
permissions, saved games and scores.

Google checks may need internet. Nearby gameplay itself uses local connections.
Turning off nearby permission closes an active local session; it does not erase
copies of results already received by another player.

## Verification

- Unit tests cover adult-setup dates, salted PIN hashing, malformed credentials,
  child age bands, Google vetoes and malformed/mandatory responses.
- Device tests cover independent parent choices, persistent attempt limits,
  wrong PINs, restoration, legacy migration and permission revocation.
- Google's official `FakeAgeSignalsManager` covers the SDK response paths,
  failures and cancellation. The existing display-fit suite also opens Options
  and checks its parent/close actions in every supported language.
- Real supervised-account testing still needs a Play-configured package and
  registered license tester. The isolated QA package normally receives
  `APP_NOT_OWNED`; that is not a real Family Link approval.
