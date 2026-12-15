# Create: Radar Fire Control

**Automatic fire control for Create Big Cannons.** Radars from **Create: Radars** find the targets, the **Fire Control Computer** tracks them, solves the ballistics with lead, aims your cannons and fires — only when the barrel is on target and no friendlies are in the line of fire.

## 🆕 New in 1.5
- **Interception spreads over a salvo:** each gun takes its own incoming projectile.
- **Computer priority in a network (1–99):** the main computer controls the network guns, target and rockets; the others are backups.
- **Drop settings per target type:** each type has its own drop static, drop moving and drop after N shots; after N shots the guns move to the next target, and the old one goes to the end of its priority group.
- **Gun Drive with Create Aeronautics:** the shaft passes through, the output is a cogwheel. **Gun Bearing:** 256 RPM = 15°/tick, the barrel no longer lifts on fast swings.
- Fixed: "drop moving targets" no longer turns interception off; turrets on Gun Drives no longer sway.

## ✨ Features
- **Fire Control Computer** — leads targets with real CBC projectile physics, learns from its own shots, checks the line of fire. Settings: fire mode, target types and priorities, white/black lists, target dropping and switching, per-cannon targets.
- **Aim controllers** next to a CBC mount — shaft speed is the turn speed, rotation limits with a slider.
- **Radar network** — links connect equipment at any distance, like Create's Stock Links.
- **Radar Monitor** — a live target map; click a blip to designate the target for all guns.
- **Laser Designator** and **Designator Camera** — designate targets from afar, on a Sable ship at the exact block.
- **IFF transponders** — codes and protection zones: friendlies are never targeted or fired through.
- **Cameras** — look through a camera, the guns aim where you look, left-click fires.
- **Custom guns** (Create Aeronautics) — turrets on bearings with a sight and Gun Drives; the **Gun Bearing** doesn't sway.
- **Interception** of shells and rockets (requires CBC Interception).
- **Guided rockets** (requires CBC Enchanced Shells 1.5.1+) — heat-seeking and programmable noses, liquid rocket charge, automatic salvos.
- **Autopilot Bridge**, **Docking Controller** and **Orbit Beacon** (requires Create: Flight Control) — the ship flies to the target, orbits or docks.
- **Ponder tutorials** — hold **W** over any item of the mod.

## 🚀 Quick start
1. A cannon on a **CBC cannon mount**, aim controllers under it and on its side, fed with rotation.
2. A working **radar** from Create: Radars.
3. A **Fire Control Computer** and **Radar Links** on the computer, the mount and the radar — one network.
4. **Power (FE)** for the computer.

## 📦 Requirements
Minecraft **1.21.1**, NeoForge **21.1.228+**, **Create** 6.0.x, **Create Big Cannons** 5.10+, **Create: Radars** 0.4.9.x or 5.x.

**Optional:** Create Aeronautics / Sable, CBC Interception, Create: Flight Control, CBC Enchanced Shells 1.5.1+, CBC Advanced Technologies, CBC Neo Warfare, CBC: Firepower Components, any FE mod (e.g. Create Crafts & Additions).

## ⚠️ Known issues
- **CBC Advanced Technologies 0.1.4c** crashes on CBC 5.11.4+ on its own — install **CBC: Advanced technologies crash fix**.
- **CBC: Firepower Components 0.4.4** refuses Enchanced Shells newer than 1.3.0. To use them together, add to `config/fml.toml`:
  `dependencyOverrides = { cbc_firepower_components = ["-cbc_enhanced_shells"] }`

Languages: English, Russian. License: MIT.
