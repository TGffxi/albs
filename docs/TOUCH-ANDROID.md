# ALBS Touch v3 (v0.0.7 base)

Android-only touch candidate. No guest code or ROM is included. Import the original dump and the existing recomp-android directory into the separate app io.github.gminustwo.albw.touch; the original app remains installed.

- Floating analog stick: touches on the free left half anchor the stick at the first contact; releasing recenters and hides it. Buttons above it take priority; separate pointer streams allow moving and attacking.
- Original 3DS diamond: X top, Y left, A right, B bottom. Moderate face buttons low/right, with an inset. Larger L/R.
- Separate D-pad, Map, Gear, Select, Start, Touch pointer click, Menu, Q.Save, Q.Load, FF and Spin (experimental 1.5-second B hold).
- Hold Pad to adjust size, opacity, inset, lift, stick travel and controller auto-hide. Tap Pad to hide controls and allow normal screen touches, tap again to restore.
- Standard gamepad mappings apply; reset the port's controller settings to defaults if labels do not match.
- No changes to the recompiler or AOT ABI. Preserve the existing module.json and libalbw_aot.so. Saves must be migrated separately if desired.

Device test required: boot, move at various analog strengths, move+attack, move+shield, all buttons, opening map and settings, save/load, suspend/resume, controller connect/disconnect and no stuck input. The first APK is a candidate, not an on-device verified release.

## V4: menu touch and individual controls

Native frame classification disables the floating stick and hides gameplay controls during title, map, inventory and settings screens. Menu and Pad remain available; tap Pad while in a menu to expose navigation buttons, tap again for direct screen touch. Returning to gameplay restores the controls. Long-press Pad, then Edit A / B / X / Y layout: select and drag a button in the preview, set its individual size, and save. Positions use screen-relative coordinates and are persisted. The version code is increased, while the port version and AOT ABI remain 0.0.7. Device test and signing compatibility pending.

## Touch V8 — Bell shortcut

The Bell button below Map requests Irene's original bell touch at guest coordinates (29, 227) and opens the map presentation if needed. It is ignored when the bell is unavailable, the game is dimmed, a warp map is already open, or the app overlay is open. The existing map pointer, A/Touch, B and game controls handle destination selection and cancellation. The shortcut is Android-only; existing button positions, preferences, package ID and signing are unchanged. Device testing pending.

## Touch V9 — Pegasus Boots

A separate Boots button near the face buttons mirrors LB (SDL left shoulder, bit 9), including holding to charge/run. It follows the customized face-button layout, preferring the left of Y and avoiding existing controls where space permits. The original L remains usable; both controls share the same OR-combined held state. Bell and all previous touch behavior are retained. Device testing pending.

## Touch V10 — expandable second-screen functions

More replaces the standalone Bell button. Its popup offers the original second screen, Bell fast travel, and map/Maiamai access via the original guest touchscreen (not an invented coordinate shortcut). The temporary bottom-only view reserves a top strip for Close, retains the complete 320×240 guest screen and accepts actual touches; gameplay controls are hidden until closed. No persistent video settings are changed. Returning to gameplay restores the previous controls. Boots remains beside the face buttons. Device testing pending, in particular rendering and touch routing of all guest screen functions.
