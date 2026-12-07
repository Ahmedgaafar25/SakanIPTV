# Application assets

- `app/src/main/assets/hyperx-sky.png` is the unmodified `dashboard_background` drawable from the HYPERX 3.1 APK supplied by the user for this redesign. Source package: `com.hyperx.hyperxiptvbox`; source APK SHA-256 is recorded in `docs/reference-design.md`. The reference APK, third-party branding, binaries and decompiled code are not included in this repository.
- The reference layout informed the sky palette, frosted panels, circular navy symbols, header arrangement and account-form composition. UI markup, layout rules, SVG symbols, app name and all playback/account logic remain Sakan implementation. HYPERX branding is not shipped.
- Channel logos and movie/series posters come from the user's provider and are not bundled. Native image requests are restricted to artwork URLs registered from account metadata, without added account cookies or bearer headers.
- `app/src/main/assets/cairo.ttf`: Cairo variable font from https://github.com/google/fonts/tree/main/ofl/cairo ; license preserved as `Cairo-OFL.txt`.
- Apache notices are retained for AndroidX/Media3. Android launcher icon and TV banner remain application identity resources.
