const fs = require("fs");
const assert = require("assert");

// 1.18.6: player focus must be unmistakable on EVERY control and no
// longer yellow — vivid cyan fill, white ring, dark outline, direct
// background swap on focus change, explicit DPAD traversal rows.
const main = fs.readFileSync(
  "app/src/main/java/com/sakan/iptv/MainActivity.java",
  "utf8",
);
assert.ok(!main.includes("0xfff5c542"), "no yellow focus left in player");
assert.ok(main.includes("FOCUS_CYAN = 0xff00d5ff"), "cyan focus colour");
assert.ok(main.includes("playerFocusDrawable"), "layered focus drawable");
assert.ok(
  /setLayerInset\(1, dp\(3\)/.test(main) && /setLayerInset\(2, dp\(6\)/.test(main),
  "white ring inside dark outline",
);
// our own buttons: direct swap + scale + dark text on cyan
assert.ok(
  main.includes("v.setBackground(focused ? playerFocusDrawable(false) : background)"),
  "player buttons swap background on focus",
);
assert.ok(main.includes("setScaleX(focused ? 1.08f"), "player buttons scale");
// exo centre/top icons: direct swap, dark icon tint, bigger scale
assert.ok(
  main.includes("v.setBackground(hasFocus ? playerFocusDrawable(true) : bg)"),
  "exo icons swap background on focus",
);
assert.ok(main.includes("setColorFilter(FOCUS_DARK)"), "focused icon tinted dark");
assert.ok(main.includes("setScaleX(hasFocus ? 1.28f"), "centre icons scale");
for (const id of [
  "exo_prev",
  "exo_rew",
  "exo_play",
  "exo_pause",
  "exo_ffwd",
  "exo_next",
  "exo_settings",
  "exo_fullscreen",
  "exo_progress",
  "exo_position",
  "exo_duration",
])
  assert.ok(main.includes('"' + id + '"'), "styles " + id);
// seek bar colours + label emphasis + scrub keys stay with the bar
assert.ok(main.includes("setPlayedColor(FOCUS_CYAN)"), "seek played colour cyan");
assert.ok(main.includes("setScrubberColor(Color.WHITE)"), "seek scrubber white");
assert.ok(main.includes("isSeek ? v.getId()"), "seek keeps left/right for scrubbing");
// traversal wiring + initial focus lands on play/pause
assert.ok(main.includes("wirePlayerFocusTraversal"), "explicit DPAD wiring");
for (const setter of [
  "setNextFocusLeftId",
  "setNextFocusRightId",
  "setNextFocusUpId",
  "setNextFocusDownId",
])
  assert.ok(main.includes(setter), setter);
assert.ok(main.includes("childButtons(episodeBar"), "episode row wired");
assert.ok(main.includes("childButtons(playerHeader)"), "header row wired");
assert.ok(
  /current == null \|\| current == playerView/.test(main),
  "focus lands on a visible control when controls show",
);
// tag-collision guard replaced by identity set
assert.ok(main.includes("styledPlayerControls"), "identity-set styling guard");
// seek thumb itself highlighted: big cyan-ring disc tracking position
assert.ok(main.includes("seekThumbHighlight"), "thumb highlight overlay");
assert.ok(
  main.includes("updateSeekThumbHighlight(hasFocus)"),
  "thumb highlight follows seek focus",
);
assert.ok(main.includes("positionSeekThumbHighlight"), "thumb tracks position");
assert.ok(main.includes("dp(30), dp(30)"), "thumb highlight is big");
assert.ok(main.includes("setScaleY(hasFocus ? 1.6f"), "thicker track when focused");
console.log("player-focus ok");
