# Parent-controlled family play

Reviewed 2026-12-10. This is an implementation and release-review record, not a
legal opinion or an assertion of Google Play approval.

## Product decisions

The overall target remains ages four and older. Keep Nearby Connections; the user
chose Google Play confirmation of the specific Families/CDM question rather than
transport replacement or raising the target age. The [coordination record](nearby-families-confirmation.md)
preserves the supplied question, checked sources and cross-chat boundaries.

This document describes the unmerged parent-permission proposal. Current main
and the adjacent release fixes retain the existing 16+ feature gate and transport;
store/privacy disclosures for those builds must say so while preserving the
overall ages-4+ target. This chat owns the proposal's age/parent wording and will
update the public disclosure with the proposal when reviewed and merged. The
intended product flow does not establish approval of Nearby for child-directed
services. The supplied current-main 16+ question cannot establish approval of
child access with local parental permission. Neither architecture is labeled
approved or rejected without evidence from Google Play.

In this proposal, Play together has no blanket 16+ minimum. Children may use it after a grown-up
explicitly enables it on the device. Sharing a drawing through Android's share
sheet is a separate permission. Both permissions default to off, including on an
upgrade: a previous manual age answer is not parental permission.

The existing Options footer opens **For parents**. It adds no row to the main
home screen. A blocked feature also offers this entry. Initial setup asks the
grown-up for their own birth date and a six-digit PIN. This is an adult
self-declaration using a neutral form; it is not identity verification or proof
of legally sufficient parental consent. The date is checked locally against 18,
then discarded. It is never a question about the child's age.

A parent unlocks subsequent changes with their PIN. Nearby play and sharing can
be enabled independently. Turning nearby play off closes an active local session.
PIN changes do not override an outstanding Google approval or verification block.
Rules still use the existing one-time acceptance and general drawing reminder.
Solo and pass-and-play remain available without this setup.

The app keeps only the permission choices, a salted PBKDF2 PIN hash, the failed-PIN
attempt limit, the Google-block flag and rule acceptance. It stores neither a
birth date nor a raw PIN, age band, age source or Google install identifier.
Sensitive form fields and unlocked settings are not restored after recreation.
Five incorrect PIN attempts impose a 30-second delay that survives an app restart.
There is no email service, cloud parent account or PIN recovery endpoint. Clearing
app data resets the PIN and permissions and also erases saved games and scores.

## Google Play policy checked

[Families policy](https://support.google.com/googleplay/android-developer/answer/9893335?hl=en)
defines social features to include exchanging freeform content. We therefore
treat nearby drawings as such a feature, even without public matchmaking. It
requires a safety reminder, adult management of child social features and adult
action before children can exchange personal information. Its examples of adult
action include an adult PIN and birth date. It does not specify a universal 16+
minimum for this feature or expressly exempt nearby play.

The implementation provides local adult controls, not a claim that self-declared
birth dates or a PIN satisfy every statutory consent requirement. The applicable
lawful basis, any required verifiable parental consent and store declarations
still need the publication review in [privacy/review.md](privacy/review.md).

[Google's Age Signals FAQ](https://support.google.com/googleplay/android-developer/answer/16569691?hl=en)
says Google does not universally mandate use of the API; regional obligations
must be assessed separately. Family Link's age-range sharing or app-download
approval is not interpreted as consent to this particular sharing feature.

## Regional signals checked

The [current regional table](https://developer.android.com/distribute/age-appropriate-experiences/regional-protections)
states the following as of the review date:

| Region | Published Play behavior | App handling |
| --- | --- | --- |
| Global | Age-range sharing is optional by default | Unknown optional age does not create a child age question; explicit local parental permission is still required |
| EEA, UK, Switzerland, Australia, Singapore | Play restricts minors' access to apps rated 18+ | Keep the app's IARC answers accurate; do not turn this into a 16+ nearby-play rule |
| Texas | Play provides eligible age/approval signals | Respect returned verification and pending/declined approval states |
| California and Brazil | Mandatory signal sharing starts January 2027 | Use the SDK's applicable-feature/status response rather than hard-coded country detection |
| Alabama | Verification/approval signals depend on future rules, expected mid-2027 | Recheck the published position before distribution |

[The SDK workflow](https://developer.android.com/google/play/age-signals/request-age-signals/)
returns `MANDATORY_SHARING` and `VERIFICATION_REQUIRED` when applicable. These
requirements and malformed/failed responses still block the gated action.
An optional absent signal or `APP_NOT_OWNED` does not unlock a feature without
local parental permission. Shared child bands are no longer treated as a denial.
A stored Google block needs a new eligible Google response before it clears.

## Nearby SDK: unresolved publication requirements

This is a pending publication decision, not a confirmed Google rejection or a
finding that Nearby Connections is discontinued or must be replaced. See the
[exact Play confirmation questions](nearby-families-confirmation.md#questions-for-google-play).

The bundled `play-services-nearby:19.5.1` remains in use. Its
[official overview](https://developers.google.com/nearby/connections/overview)
documents local peer-to-peer gameplay and usage/device diagnostics controlled by
Android's Google Usage & diagnostics setting. No supported per-app diagnostics
opt-out or affirmative child-directed-service approval was established in the
checked documentation. [General API terms](https://developers.google.com/terms)
do not provide that specific approval.

The Families policy also requires appropriate child-directed SDK use and use of
Companion Device Manager when requesting Bluetooth, with its stated exception.
The current Nearby integration's applicability to those requirements needs
confirmation. On Android 12/12L it requests location permission for discovery;
this must also be assessed against the chosen child/mixed target audience.

**Keep child-directed public release blocked** until the exact SDK, discovery
permissions, diagnostics and required consent are resolved with the publisher's
policy/legal review or authoritative Google guidance. A parent PIN does not
remove these SDK requirements. Live Family Link validation additionally needs a
Play-configured package and license-test accounts; fake SDK tests are not proof
of live parental approval.
