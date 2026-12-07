# HYPERX reference redesign — Sakan IPTV 1.10.0

The user supplied the HYPERX 3.1 Android package as a visual reference. Its native resource layouts and drawables were inspected locally. Reference APK SHA-256: `9f684fbc0b998042b6551212fe0148eb9928cd80f0d029559a54081f4df946f7`.

The reference contains multiple phone/TV dashboards. This implementation follows its `new_dashboard_layout_without_freetrail` family: sky-and-spheres background, three frosted Live TV / Movies / Series panels, navy symbols inside pale circles, time/date pills, account/settings actions, translucent category rows and a split identity/form login screen. The original background drawable is retained unchanged. Sakan branding replaces HYPERX branding, and unsupported reference features are not represented as working controls. The three lower shortcuts expose the existing guide, accounts and settings.

The account gate, English default/Arabic layout, Xtream/MAC flows, native preview/fullscreen playback, remote focus restoration, section-wide search, provider artwork, per-section history/favorites, resume and verified OTA behavior are retained. No service host or credentials were copied from the reference APK.

Validation: existing DOM behavior suites plus new reference-layout route/focus tests; Android release build and JVM tests. Local Chromium rendering exercised 1280×720 and 960×540 TV layouts, 390×844 phone layout, English/Arabic and initial account forms. It checked the compact-TV footer and absence of JavaScript page errors. Physical Android TV remote behavior and actual provider streaming remain device checks. This is a resource-informed reimplementation, not a claim of pixel-identical rendering of every screen of the original app.
