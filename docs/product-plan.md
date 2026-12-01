# Parking Coach 0.2.0

## Product decision

Free, offline parking education for learners and nervous new drivers. The useful outcome is understanding and independently completing a low-speed maneuver. It is an educational top-down model, not a cockpit simulator, parking-space finder, or replacement for instruction in a real vehicle.

## What changed and why

| Problem | Shipped response | Expected effect (hypothesis) |
| --- | --- | --- |
| Empty first screen and unnamed scenes | A recommended next lesson and an immediately achievable reverse park | More first-session successes |
| Steering geometry is hard to understand | Rear-axle bicycle model, visible front-corner envelopes, rotating wheels | Clearer explanation of the maneuver |
| No way to know whether an attempt worked | Whole-body target checks, heading tolerance, explicit completion | A concrete first useful outcome |
| A mistake ends exploration | Contact location, corner feedback, rewind and instant retry | Less abandonment after errors |
| No reason to revisit | Six lessons, independent practice, best results, seven-day history | A meaningful practice sequence |
| Repetition becomes predictable | Daily rotation through five maneuvers, left/right mirrors and starting offsets | Fresh practice without artificial streak pressure |
| Listing name is ambiguous | Parking Coach: Learn to Park; matching screenshot story | Better alignment between store promise and actual experience |

All features are free from the start. No ads, account, paywall, notification permission or network analytics. Progress is local. The existing application ID is retained. No external publishing was performed.

## What is measured and what is not

The original Console screenshot showed 770 impressions, 105 acquisitions, 51 first opens, 86 MAU, and 1 user returning on day seven over the selected 28-day window. These are aggregate events, not a matched acquisition cohort; 1 is a user count, not 1%. This does not establish the cause of abandonment.

This release intentionally adds no remote telemetry. We cannot claim the changes have increased real-world retention before rollout. Use Play Console cohorts/retention, ratings, support feedback and observed user sessions to evaluate the hypotheses. Local lesson stars and practice counts are user-facing feedback, not a population analytics system.

## Small validation study

Observe 8–10 learner drivers and 3–5 instructors. Do not explain the interface before the first attempt. Record whether the learner finds a lesson, understands the controls, completes the first park, notices and repairs a contact, and repeats a parking maneuver with different geometry. Ask them to explain why the front swings out in reverse. Compare with the previous version using different participants or counterbalanced ordering. Phone performance alone is not evidence of improved real driving.

For release review, compare equal windows and consistent countries/traffic sources: store visitors to acquisitions, eligible first-open cohorts to day-2/day-7 returns, crash/ANR rates, reviews mentioning understanding or frustration. Daily practice success and voluntary return are more useful than time spent in the app. There is no validated baseline or industry target for this product yet.

## Distribution experiments after publication

1. Show two alternative listing headlines sequentially, or use Play's listing experiments if there is enough traffic. Avoid conclusions from a handful of installs.
2. Share a short actual simulator clip explaining front swing with a link to the app. Measure attributed acquisitions where available.
3. Ask instructors to try one lesson before practical instruction and report whether they would recommend it again. No instructor outreach has been sent automatically.

## Deliberately deferred

Cockpit 3D, real-car model database, scene sharing, cloud sync and notifications. First validate the educational loop and instructor demand. Daily exercises are deterministic local scenarios; no server, live content or machine-learning claims are involved.

## Analytics update — 1 December 2026

The later Firebase Analytics implementation supersedes the earlier no-telemetry scope above. Lessons remain offline; optional usage collection measures learning funnels and retention. See [analytics.md](analytics.md) for events, interpretation and setup.
