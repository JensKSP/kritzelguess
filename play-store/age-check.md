# Age checks and Play together rules

The app uses Google Play Age Signals **0.0.6** before opening Play together or
sharing a drawing. The current app minimum for these two features is 16. Solo
and pass-and-play do not use this gate.

## Decisions

| Google response | App behavior |
| --- | --- |
| Shared band wholly 16 or older, approval not blocked | Continue without asking for an age |
| Shared band wholly below 16 | Keep the features unavailable |
| Parent approval pending or declined | Ask for the approval to be checked; no manual override |
| Mandatory sharing without a usable age signal | Require Google Play verification; no manual override |
| Optional signal not shared or unavailable after checking requirements, or installation not owned by Google Play | Use the saved manual outcome, or ask once for age in years |
| Transient error, unknown sharing requirement or a band spanning the minimum age | Offer retry; no manual override |

A previously observed Google block is retained until Google supplies an eligible
response. An optional or unavailable signal cannot clear it. A fresh Google
response can update a previous manual denial when age or parent settings change.
After a Google block, a retry can request sharing again so changed family settings
can take effect. Without a new eligible signal, Google verification remains required.
The entry point therefore remains visible; the gate checks access when requested.

Google sharing prompts are requested only when needed. A saved manual answer does
not repeatedly trigger optional sharing prompts. All feature requests still check
available Google signals so current parent and verification restrictions take
precedence. Google and Family Link determine whether age information is shared. Restoring an
interrupted check or input dialog offers a retry instead of relaunching consent
automatically or trusting an old decision.

## Stored data and wording

The app stores only the manual eligibility outcome, whether Google blocked access,
and the one-time rule acceptance. It does not retain birth dates, entered ages,
Google age bands, age-range sources or install identifiers. The initial manual age
field is empty, is not saved during recreation, uses a numeric keyboard and does not advertise an unlocking age.
Checking age through Google Play may require a connection; the game transport
continues to use the local connection.

The rules use a general reminder to avoid inappropriate drawings or anything
uncomfortable for others, without listing explicit categories. Existing acceptance
under `rules_version = 1` stays valid. New rounds, app restarts and these wording
updates do not require acceptance again. Clearing app storage or uninstalling
removes the saved choice.

## Dialog previews

[Numeric fallback](age-check-screenshots/age-input.png) and
[one-time rules](age-check-screenshots/rules.png) are real English Compose captures
with controlled test decisions. They show the app dialogs, not Google's consent UI.

## Verification

- Unit tests cover the age boundary, mandatory verification, parental vetoes,
  ambiguous bands and malformed responses.
- Device tests use Google's `FakeAgeSignalsManager` to exercise SDK responses,
  unowned installations, unknown requirements, network errors, unexpected task
  failures, cancelled tasks and caller cancellation.
- UI tests cover numeric fallback, saved rules after state recreation, sharing,
  changed Google approval, recovery after a Google block and interruption without
  automatically repeating a Google request. Existing share-result tests inject a
  controlled age decision; opt-in full-app multiplayer and screenshot scenarios
  replace only the age provider and keep the real game and inference.
- About-screen tests check the packaged dependency notices and offline privacy.

For live Google/Family Link testing, use an app updated by Google Play or a
registered Play Console license tester. The package ID must match the configured
Play app. An isolated `.qa` package normally receives `APP_NOT_OWNED`, which tests
the supported manual fallback, not a real Family Link approval. Fake-manager
tests do not establish that a real supervised account has approved the app.

## Official sources

Checked 2026-12-10:

- [Integration and current SDK](https://developer.android.com/google/play/age-signals/use-age-signals-api)
- [Request workflow and sharing choices](https://developer.android.com/google/play/age-signals/request-age-signals/)
- [Age bands and parental approval status](https://developer.android.com/google/play/age-signals/understand-age-signals-responses)
- [Testing and license tester requirements](https://developer.android.com/google/play/age-signals/test-age-signals-api)
- [Terms and data handling](https://developer.android.com/google/play/age-signals/overview#terms-service)

These implementation notes do not replace the child/privacy release assessment
in `privacy/review.md` or determine legal requirements for every distribution region.
