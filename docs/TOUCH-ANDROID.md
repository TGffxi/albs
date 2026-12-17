# ALBS Touch v3 (v0.0.7 base)

Android-only touch candidate. No guest code or ROM is included. Import the original dump and the existing recomp-android directory into the separate app io.github.gminustwo.albw.touch; the original app remains installed.

- Floating analog stick: touches on the free left half anchor the stick at the first contact; releasing recenters and hides it. Buttons above it take priority; separate pointer streams allow moving and attacking.
- Original 3DS diamond: X top, Y left, A right, B bottom. Moderate face buttons low/right, with an inset. Larger L/R.
- Separate D-pad, Map, Gear, Select, Start, Touch pointer click, Menu, Q.Save, Q.Load, FF and Spin (experimental 1.5-second B hold).
- Hold Pad to adjust size, opacity, inset, lift, stick travel and controller auto-hide. Tap Pad to hide controls and allow normal screen touches, tap again to restore.
- Standard gamepad mappings apply; reset the port's controller settings to defaults if labels do not match.
- No changes to the recompiler or AOT ABI. Preserve the existing module.json and libalbw_aot.so. Saves must be migrated separately if desired.

Device test required: boot, move at various analog strengths, move+attack, move+shield, all buttons, opening map and settings, save/load, suspend/resume, controller connect/disconnect and no stuck input. The first APK is a candidate, not an on-device verified release.
