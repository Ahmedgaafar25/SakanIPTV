# Application assets

- The current light teal/blue theme and geometric sphere background are implemented in CSS. Home and device-choice symbols are inline SVG; no third-party background image or HYPERX logo is bundled.
- The user-supplied HYPERX screenshots informed the three dashboard sections, split login composition and category/channel grid. Sakan branding and all account/playback logic remain Sakan implementation. No reference APK, service host or credentials are shipped.
- Channel logos and movie/series posters come from the user's provider and are not bundled. Native image requests are restricted to artwork URLs registered from account metadata, without added account cookies or bearer headers.
- `app/src/main/assets/cairo.ttf`: Cairo variable font from https://github.com/google/fonts/tree/main/ofl/cairo ; license preserved as `Cairo-OFL.txt`.
- Apache notices are retained for AndroidX/Media3. Android launcher icon and TV banner remain application identity resources.
