const fs = require("fs");
const assert = require("assert");

// 1.18.3: remote focus on player controls must be unmistakable over
// bright video — solid app-yellow (#f5c542) fill/ring + scale, for our
// own player buttons and the ExoPlayer centre/top icons + seek bar.
const main = fs.readFileSync(
  "app/src/main/java/com/sakan/iptv/MainActivity.java",
  "utf8",
);
assert.ok(main.includes("0xfff5c542"), "yellow focus colour present");
assert.ok(
  /state_focused[\s\S]{0,400}0xff0d1522/.test(main),
  "focused player button uses dark text/ring on yellow",
);
assert.ok(main.includes("styleExoControllerFocus"), "exo focus styling exists");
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
])
  assert.ok(main.includes('"' + id + '"'), "styles " + id);
assert.ok(main.includes("setScaleX(hasFocus ? 1.18f"), "centre icons scale on focus");
assert.ok(main.includes("setScaleX(focused ? 1.06f"), "player buttons scale on focus");
console.log("player-focus ok");
