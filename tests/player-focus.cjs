const fs = require("fs");
const assert = require("assert");

// 1.18.8: one electric-blue focus identity app-wide (user palette
// 1: #38bdf8 -> #0ea5e9, white ring) on EVERY player control and in
// the web UI; yellow home focus and magenta-pink player focus are
// gone. Settings gear removed; seek thumb itself grows/colours.
const main = fs.readFileSync(
  "app/src/main/java/com/sakan/iptv/MainActivity.java",
  "utf8",
);
assert.ok(!main.includes("0xfff5c542"), "no yellow focus left in player");
assert.ok(!main.includes("0xffff2e88"), "no pink focus left in player");
assert.ok(!main.includes("0xffc2188b"), "no magenta focus left in player");
assert.ok(main.includes("FOCUS_BLUE = 0xff38bdf8"), "electric blue focus");
assert.ok(main.includes("FOCUS_BLUE_DEEP = 0xff0ea5e9"), "blue gradient end");
const css = fs.readFileSync("app/src/main/assets/app.css", "utf8");
assert.ok(css.includes("--focus: #38bdf8"), "web focus token blue");
assert.ok(css.includes("--focus-deep: #0ea5e9"), "web focus-deep token");
assert.ok(!css.includes("#f5c542"), "no yellow focus left in web UI");
assert.ok(!css.includes("#ff2e88"), "no pink focus left in web UI");
assert.ok(main.includes("playerFocusDrawable"), "layered focus drawable");
assert.ok(
  /setLayerInset\(1, dp\(3\)/.test(main) && /setLayerInset\(2, dp\(6\)/.test(main),
  "white ring inside dark outline",
);
// our own buttons (header top buttons + bottom row): direct swap + scale
assert.ok(
  main.includes("v.setBackground(focused ? playerFocusDrawable(false) : background)"),
  "player buttons swap background on focus",
);
assert.ok(main.includes("setScaleX(focused ? 1.08f"), "player buttons scale");
// exo centre/top icons: direct swap, white icon tint, bigger scale
assert.ok(
  main.includes("v.setBackground(hasFocus ? playerFocusDrawable(true) : bg)"),
  "exo icons swap background on focus",
);
assert.ok(main.includes("setColorFilter(Color.WHITE)"), "focused icon tinted white");
assert.ok(main.includes("setScaleX(hasFocus ? 1.28f"), "centre icons scale");
// every control id, both Media3 spellings, incl. play/pause states
for (const id of [
  "exo_prev",
  "exo_rew",
  "exo_rew_with_amount",
  "exo_play_pause",
  "exo_play",
  "exo_pause",
  "exo_ffwd",
  "exo_ffwd_with_amount",
  "exo_next",
  "exo_fullscreen",
  "exo_minimal_fullscreen",
  "exo_progress",
  "exo_position",
  "exo_duration",
])
  assert.ok(main.includes('"' + id + '"'), "styles " + id);
// centre row contains all five icons in order
const centre = main.slice(main.indexOf("centreControlRow() {"));
const order = [
  "exo_prev",
  "exo_rew_with_amount",
  "exo_play_pause",
  "exo_ffwd_with_amount",
  "exo_next",
].map((id) => centre.indexOf('"' + id + '"'));
assert.ok(order.every((at) => at >= 0), "centre row ids present");
assert.deepEqual([...order].sort((a, b) => a - b), order, "centre row order prev<rew<play<ffwd<next");
// styling applied even when focus arrived first (play/pause included)
assert.ok(main.includes("if (control.hasFocus())"), "re-apply focus treatment on style");
// seek bar colours + label emphasis + scrub keys stay with the bar
assert.ok(main.includes("setPlayedColor(FOCUS_BLUE)"), "seek played colour blue");
assert.ok(main.includes("setScrubberColor(Color.WHITE)"), "seek scrubber white");
assert.ok(main.includes("isSeek ? v.getId()"), "seek keeps left/right for scrubbing");
// explicit DPAD movement: x-sorted rows (RTL-safe), hooked in dispatch
assert.ok(main.includes("movePlayerFocus"), "explicit DPAD movement");
assert.ok(main.includes("centreX(a), centreX(b)"), "left/right sorted by screen x");
assert.ok(main.includes("&& movePlayerFocus(code)) return true"), "dispatch hooks DPAD");
assert.ok(main.includes("playerControlRows"), "shared control rows");
assert.ok(main.includes("childButtons(episodeBar"), "episode row wired");
assert.ok(main.includes("childButtons(playerHeader)"), "header row wired");
for (const setter of [
  "setNextFocusLeftId",
  "setNextFocusRightId",
  "setNextFocusUpId",
  "setNextFocusDownId",
])
  assert.ok(main.includes(setter), setter);
assert.ok(
  main.includes('exoView("exo_play_pause")'),
  "initial focus lands on play/pause",
);
// tag-collision guard replaced by identity set
assert.ok(main.includes("styledPlayerControls"), "identity-set styling guard");
// seek thumb itself grows + colours; no overlay disc above it
assert.ok(!main.includes("seekThumbHighlight"), "overlay thumb disc removed");
assert.ok(main.includes("styleSeekThumb(bar, hasFocus)"), "thumb styled on focus");
assert.ok(
  main.includes("setScrubberColor(focused ? FOCUS_BLUE : Color.WHITE)"),
  "thumb blue when focused, white otherwise",
);
assert.ok(main.includes('"scrubberEnabledSize", dp(focused ? 22 : 12)'), "thumb bigger when focused");
assert.ok(main.includes('"scrubberDrawable"'), "thumb drawable with white ring");
assert.ok(main.includes("seekThumbDrawable()"), "blue thumb white-ring drawable");
// Regression: DefaultTimeBar preserves the drawable's bounds size when
// repositioning it; empty bounds drew the focused thumb at 0x0 (it
// vanished on the TV). Bounds must be set before assignment.
assert.ok(
  main.includes("layers.setBounds(0, 0, dp(22), dp(22))"),
  "thumb drawable bounds set so it cannot vanish",
);
// settings gear removed, not in traversal rows
assert.ok(
  main.includes('gear.setVisibility(View.GONE)'),
  "settings gear hidden",
);
const rows = main.slice(main.indexOf("playerControlRows() {"));
assert.ok(
  !rows.slice(0, rows.indexOf("rows.removeIf")).includes('"exo_settings"'),
  "gear not in DPAD rows",
);
assert.ok(main.includes("setScaleY(hasFocus ? 1.35f"), "modestly thicker track when focused");
// no rectangle wash/panel background around the seek bar (user removed it)
assert.ok(
  main.includes("No background panel/rectangle wash around the seek bar"),
  "seek bar has no background wash",
);
assert.ok(
  !main.includes("v.setBackground(hasFocus ? playerFocusDrawable(false) : bg)"),
  "seek focus does not paint a filled rectangle",
);
console.log("player-focus ok");

// 1.19.3 mobile swipe gestures at dispatch level in the FULL player
// (1.19.2 installed the listener only in the preview player, so swipes
// never worked during real playback).
assert.ok(main.includes("public boolean dispatchTouchEvent(MotionEvent event)"), "gestures handled in dispatchTouchEvent");
assert.ok(!main.includes("setOnTouchListener(this::playerTouch)"), "dead preview touch listener removed");
assert.ok(main.includes("PlayerGestures.seekTargetMs"), "horizontal swipe seeks proportionally");
assert.ok(main.includes("PlayerGestures.volumePercent"), "right-side vertical swipe adjusts volume");
assert.ok(main.includes("PlayerGestures.brightnessPercent"), "left-side vertical swipe adjusts brightness");
assert.ok(main.includes("PlayerGestures.verticalAction"), "vertical zone split right/left");
assert.ok(main.includes("Live TV cannot seek"), "live seek gesture shows message");
assert.ok(main.includes("gestureOverlay"), "gesture overlay shown while swiping");
assert.ok(main.includes("R.drawable.ic_download"), "download button uses a real icon drawable");
assert.ok(!main.includes('playerButton("⬇"'), "no small text-arrow download button");
