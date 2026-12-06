# Closed testing and release checks

## Recruit and enroll

For personal developer accounts created after November 13, 2023, Google currently
requires at least 12 testers opted in continuously for 14 days before applying for
production access. Meeting the minimum permits an application; approval is not automatic.
Recruit a few extra people so an opt-out does not drop the group below 12.

Testers need ordinary Google accounts and compatible Android devices, not paid
developer accounts. Add their Google-account email addresses to the closed track
and share its opt-in link after the release is available. Internal testing alone
does not satisfy the closed-test requirement. People already enrolled in an internal
test must leave that track before joining the closed test.

Source: [testing requirements](https://support.google.com/googleplay/android-developer/answer/14151465)
and [track setup](https://support.google.com/googleplay/android-developer/answer/9845334).

## Invitation draft — send after the track is ready

> I’m testing KritzelGuess, an offline drawing game for Android 12 or later.
> Would you try it and tell me what works and what feels confusing?
> Please send me the Google-account email you use with the Play Store so I can
> invite you. After I send the test link, join the test, install the app from
> Google Play and remain enrolled for at least 14 continuous days.
> Try a few sessions across the test period, including solo play, different
> difficulties and passing the device between players. Report any crashes,
> awkward screens, missing audio or drawings that are difficult to recognize.
> You do not need a developer account. Please use a nickname in the game.

No invitations have been sent. Replace the missing link only with the real closed-track URL.

## Test sessions

1. Install through Google Play; try the first game without guidance.
2. Try Easy, Medium and Difficult, including successful recognition, timeout and Skip.
3. Use Undo and Clear. Rotate during a drawing; background and resume the app.
4. Play with two and four people. Check handover, three rounds per person and totals.
5. Relaunch and verify saved nicknames, music preference and high scores.
6. Play with airplane mode enabled. Check that all model difficulties still work.
7. Open About → Privacy policy and licenses without network access.
8. Try a small phone, a tablet, large system text and dark mode where available.
9. Report slow guesses, overheating, crashes, clipped controls and confusing rules.

Record device model/Android version, build version, steps, expected result and observed
result. Do not ask for real names, private drawings or sensitive screenshots.
Keep a concise feedback log and a record of changes made in response. Summarize actual
engagement and feedback when applying for production access; do not invent results.

## Before production

- Review Play's pre-launch report and fix actionable crashes/ANRs/layout failures.
- Test the Play-delivered, optimized release on a real arm64 phone/tablet.
- Verify model loading, recognition and music in the signed release, including a 16 KB device.
- Check the public privacy URL without sign-in and on a mobile browser.
- Review listing copy, screenshots, target audience, rating and Data safety answers.
- Confirm upload key backup, app signing enrollment and the final version code.
- Apply for production access when eligible, then submit the actual release for review.
