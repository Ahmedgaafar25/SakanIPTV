# Device layout selection

`options.deviceMode` is either `mobile` or `tv`. Missing/invalid values show the chooser. Its `deviceMode` bridge action validates and commits the value before returning native state. Account setup, saved-account auto-connect and native save/connect dispatch require a selected mode. Existing installations see the chooser once after upgrading.

Both choices request `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`. A saved choice is applied during Activity startup before the WebView is created. Settings writes the same preference and applies it without clearing accounts/history. It does not impersonate Android TV hardware: actual TV detection still controls hardware-dependent playback/PiP behavior. If a display-mode setting changes during playback, the browser return orientation is updated while current player orientation is left intact.

The WebView uses `body[data-device]` plus viewport/orientation media queries to adapt spacing, remote focus and compact mobile landscape presentation. A narrow or system-constrained window has a portrait fallback. The mobile chooser itself can be used in portrait before the first selection.

The current theme contains no external background bitmap. Channel grid artwork remains provider supplied. Preview geometry is reported from the live layout to the existing native player; full-screen transfer and playback formats are unchanged.
