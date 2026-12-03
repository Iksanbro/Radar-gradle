# Aeronautics Schematics

NeoForge 1.21.1 addon that copies **Create Aeronautics / Sable physics structures** (airships, planes, cars...) with
its own **Ship Schematic** item: right-click a ship to save it, right-click a block to build the copy there at once, as a
physics structure.

Device settings, links between devices (Flight Control computers, thrusters, autopilot...) and Drive-By-Wire wires are
kept. Stored items, fluids, ammunition, fuel and energy are never copied, so nothing can be duplicated. The original
ship is only read, never changed, and the copy works next to it.

Create's own schematics are left exactly as Create and Sable make them. The same features can be switched on for them
(`general.createSchematics`, see below): the Schematic and Quill, the Schematic Table, the creative schematic tool and the
**Schematicannon** then keep settings, links and wires too.

## Download

[aeroschematics-1.3.0.jar](https://github.com/Iksanbro/Radar-gradle/raw/claude/create-aeronautics-schematic-save-jdo501/aeroschematics/release/aeroschematics-1.3.0.jar)
— put it into the `mods` folder (NeoForge 1.21.1). Every released version is kept in [`release/`](release/).

## How to use

### Ship Schematic

Crafted from an *Empty Schematic*, a *Feather* and a *Phantom Membrane* (or taken from the Tools tab in creative).

1. **Save** – right-click any block of a ship. The ship is saved together with every physics structure connected to it
   (bearings, ropes, structures that refer to each other, such as a flight computer and thrusters on a swivel bearing).
   It is saved on the server, which knows all the data of every block: nothing depends on what your client sees. The
   item shows the ship's name, block count and size.
2. **Build** – hold the filled schematic: an outline shows where the ship will stand. Right-click a block to build it
   there at once, as a physics structure. It stands in front of you the way it stood when you saved it (turned with
   you). It is only built if the space is free (no solid blocks, other structures or players in the way).
   * creative: free;
   * survival: takes exactly what a schematicannon would charge from your inventory (every block, thruster nozzles,
     autopilot profiles, ropes, Drive-By-Wire wires per `wireCharging`), all at once. If something is missing, nothing
     is taken and the message lists what is missing. Blocks that have no item (Create's schematicannon skips them
     too) are left out.
3. The filled schematic can be used again and again. **Sneak + right-click in the air** clears it.

Saved ships are stored in the world folder (`<world>/aeroschematics/ships/<id>.nbt`, Create's schematic format with
Sable's `sub_levels`): a filled schematic works in the world where it was filled.

### Create's schematics (option `general.createSchematics`, off by default)

When the option is on, Create's schematic workflow handles physics structures the same way:

1. **Save** – select an area around the ship with the *Schematic and Quill* and save it. Every physics structure that
   intersects the selection is saved completely (Sable's own integration), plus the extra data from this mod.
2. **Upload** the file at a *Schematic Table* and deploy the schematic with the schematic tool as usual (the preview
   already shows the ship).
3. **Build**
   * creative: *Print* from the schematic tool places the ship instantly;
   * survival: put the schematic into a *Schematicannon*. It first prints the ordinary blocks of the schematic, then the
     physics structures, consuming items and gunpowder for every block. The material list (clipboard) includes them.

While a ship is being printed it is held in place (Simulated's physics lock, the same as the creative physics staff)
and released once it is complete (`unlockAfterPrinting`).

## What is kept

| | |
| --- | --- |
| Device settings | Everything a block entity saves, minus stored resources (Flight Control thruster/autopilot settings, CBC mount angles and firing rates, Firepower controller modes, redstone link frequencies, filters, ...) |
| Links between blocks | Any block position or physics-structure id stored in block entity / entity data is re-targeted to the printed copy (Drive-By-Wire lectern hubs, Simulated swivel bearings, springs, merging glue, docking connectors, ropes, Flight Control welds and offsets, ...) |
| Drive-By-Wire wires | Captured from Drive-By-Wire's wire graph and recreated on the copy (optionally costs one wire item each, see `wireCharging`) |
| Several structures | All physics structures in the selection, including links and wires between them |

## What is never copied (anti-duplication)

Removed both when the schematic is **saved** (the file never contains them) and, authoritatively, on the server when it
is **placed/printed** (an edited schematic file cannot bring them back):

* any item or fluid stack anywhere in block entity or entity data (chests, tanks, machine buffers, held items,
  container components...), except "ghost" items that are pure configuration (filters, frequencies);
* **fluids in every layout the mods use**: NeoForge `{id, amount}` (Create fluid tanks, spouts, item drains, basins,
  mixers, hose pulleys, pipes and open pipe ends, tanks mounted on contraptions; CBC fluid shells, cannon casts,
  drill lubricant), legacy `{FluidName, Amount}`, and Simulated's own `{Amount, Variant:{Fluid}}` (docking connector
  tank). Related state goes too: the light of an emptied Create tank, the boiler's measured water supply, the rendered
  fill level, pipe flows. Waterlogged blocks are printed dry and filled cauldrons empty (Create's own placement rules);
  loose water/lava blocks have no item form and are not printed by the schematicannon;
* **Create Big Cannons** – loaded shells / powder charges inside barrels and chambers, rounds inside autocannon
  barrels, breech input/output/magazine, ammo container contents, fuzes and tracers, fluid shell contents;
* **CBC: Firepower Components** – large ammo box counters, ready ammunition compartment and carousel rack rounds,
  magazine loader and spent casing collector contents;
* **Create: Flight Control** – thruster fuel (amount and fluid), ion thruster energy, consumed sail material;
* **Drive-By-Wire** – backup block wire payload (wires are restored by this mod instead, and charged);
* **Create / Simulated** – blaze burner fuel, portable engine burn time, docking connector battery, a steering wheel turn
  still in progress (Simulated 1.3.2), kinetic runtime
  state (speed, stress network, rotation source).

Blocks whose item requirement already pays for their content (Offroad wheel mounts with a tire, navigation tables with
a map, CBC cartridges with powder) keep it — the schematicannon charges for it.

Some content is part of how a ship works, so it is kept, and this mod adds its item to the block's requirement. The
schematicannon charges it and it shows on the material list:

| Content | Charged as |
| --- | --- |
| Flight Control thruster / ion thruster nozzle (`hasNozzle`) | 1 nozzle per thruster |
| Flight Control autopilot route: the navigation profile in a navigation terminal or profile builder | 1 navigation profile |
| Simulated rope (owned by a rope connector or winch) | 1 rope coupling |

Every printed rope gets its own new rope id, so a copy never shares or steals the original's rope. It also hangs
between the copy's own connectors wherever the copy is built. Simulated stores rope segments in world coordinates, so
they are saved relative to the structure and moved with the copy. Otherwise the rope would lie where the original's
rope is and drag the copy there.

The same goes for every other id that must be unique in the world: Flight Control redstone proxies, AFN broadcasters
and arrester devices get new ids in the copy, and the links inside the copy that use them (a computer's proxy links, a
terminal following a broadcaster of the same ship) follow. So the copy's computer drives the copy's proxies, never the
original's.

Assembled contraptions (e.g. a cannon that is currently assembled on its mount) are entities without an item form;
like in Create they are only placed by the creative tool (with their storages emptied), not by the schematicannon.
Disassemble them before saving if you want them printed in survival.

## Configuration (`config/aeroschematics-common.toml`)

* `general.createSchematics` (default `false`) – also give Create's own schematics this mod's features (see above).
  When off, saving and printing a Create schematic works exactly as without this mod. Note that Create's Schematic and
  Quill saves on the **client**, from the client's copy of the world: Simulated ropes are not sent to clients and are
  lost there. The Ship Schematic saves on the server and keeps them.
* `sanitizing.extraStripRules` – more keys to remove for other mods: `namespace:block_entity#Key`,
  `namespace#Key`, or `...#Key=0` to zero a counter.
* `sanitizing.extraGhostKeys` – more keys that only hold configuration items (careful).
* `sanitizing.logSanitizing` – log every removal.
* `printing.unlockAfterPrinting`, `printing.restoreWires`, `printing.wireCharging` (`AUTO` follows Drive-By-Wire's
  `shouldConsumeWires`).

## Requirements

Minecraft 1.21.1, NeoForge ≥ 21.1.247, Create 6.0.10, Sable 2.0.6, Create Aeronautics (Simulated) ≥ 1.3.2.
Optional integrations: Drive-By-Wire (Sable) ≥ 0.3.0, Create Big Cannons 5.11.x (≥ 5.11.7), CBC: Firepower Components
≥ 0.4.0, Create: Flight Control ≥ 0.8.3.

Every test below passes on both the oldest supported versions (Create Aeronautics 1.3.2, Firepower Components 0.4.0,
Flight Control 0.8.3) and the newest ones they were built against (1.3.3, 0.4.4, 0.8.5).

## Building and testing

```
./gradlew build                # mod jar in build/libs, runs the unit tests
./gradlew test                 # NBT sanitizer / link remapper / print order unit tests
./gradlew runGameTestServer    # end-to-end tests in a server with all the mods above (downloaded from Modrinth)

# the same on the oldest supported versions
./gradlew --no-configuration-cache runGameTestServer -Paeronautics_version=1.3.2+mc1.21.1 \
    -Pflight_control_version=0.8.3 -Pfirepower_version=0.4.0

# a real client (xvfb-run without a display): creates a world, saves the Flight Control ship on the client exactly
# like the Schematic and Quill does, places that file and compares it with the server's save; also shows the
# Ship Schematic preview (screenshot in run/client/screenshots)
./gradlew --no-configuration-cache runClient -PclientRepro
```

The game tests build a ship carrying Flight Control, Create Big Cannons, Firepower Components and Drive-By-Wire devices
with filled storages (loaded shell in a barrel, full ammo containers, rounds in racks, thruster fuel, a chest),
changed settings, a lectern-hub link and a wire, assemble it with Sable and save it with Create's schematic export:

| Test | Checks |
| --- | --- |
| `creativePlacementKeepsSettingsLinksAndWiresButNoContents` | the file contains no contents; the creative copy keeps every setting, the hub link and the wire, has no contents, and sits exactly where the preview was |
| `schematicannonPrintsPhysicsStructureWithSettingsLinksAndWires` | the same through a full schematicannon print; the structure is locked while printed, released and aligned afterwards |
| `schematicannonChargesBlocksButNeverStoredItems` | survival: material list, exactly the block items are consumed, the printed ammo container is empty |
| `handEditedSchematicCannotSmuggleItems` | items, a loaded shell, ammo counters and fuel written back into the file by hand never reach the world |
| `schematicannonResumesAfterReloadWithoutDuplicating` | the schematicannon is reloaded from its saved data mid-print and finishes the same structure, no second copy |
| `creativePlacementCopiesNoFluids`, `schematicannonPrintsNoFluids` | a "tanker" with a lava-filled Create tank, spout, item drain, basin, hose pulley, Simulated docking connector, CBC fluid shell, Flight Control thruster, waterlogged slab and lava cauldron: every printed container is empty when measured through its real fluid capability, the original keeps its fluids, the empty tank does not glow |

`FlightControlGameTests` build a Flight Control ship (`FcShip`) with a configured autopilot. It has a flight control
computer with four thrusters, altitude hold, a velocity coupler, kinetic power, a navigation terminal with a "fly to"
profile, a rope and a chest. The thrusters are fuelled and the chest is filled:

| Test | Checks |
| --- | --- |
| `originalShipFliesOnAutopilot` | the original takes off and reaches the autopilot target |
| `creativeCopyFliesOnAutopilotWithoutDupes`, `printedCopyFliesOnAutopilotWithoutDupes` | the original is removed and copied back by the creative tool / the schematicannon. The copy keeps every link (computer ↔ thrusters, altitude hold, velocity coupler, terminal), every setting, the route and powered kinetics, and has its own new rope. It has no fuel and no chest items and stays on the ground. Once refuelled it flies to the target on its own |
| `creativeCopyAndOriginalFlyAtTheSameTime`, `printedCopyAndOriginalFlyAtTheSameTime` | the copy is built 7 blocks beside the original, which stays. Each computer is linked only to its own ship. Each ship has its own rope between its own connectors. The original keeps its fuel, chest, route and rope. The copy has no fuel and stays put until refuelled. Then both ships fly at the same time, each to its own target |
| `survivalPrintChargesNozzleProfileAndRope` | survival print from a supply chest: exactly the blocks plus 2 nozzles, 1 navigation profile and 1 rope coupling are consumed. The copy keeps its nozzles, route and rope, with zero fuel and an empty chest |
| `shipSchematicCopyFliesOnAutopilotWithoutDupes`, `shipSchematicCopyAndOriginalFlyAtTheSameTime` | the same two flights with the copy made by the Ship Schematic. Saving is also checked to change nothing in the original (every block entity and its pose, compared before and after) |
| `shipSchematicSurvivalTakesTheBlocksFromTheInventory` | survival Ship Schematic: with the nozzle missing nothing is built and nothing is taken; with it, exactly the blocks plus nozzle, profile and rope coupling are taken from the inventory. The copy is wired, keeps its route and rope, and has no fuel and an empty chest |

`ShipSchematicGameTests`:

| Test | Checks |
| --- | --- |
| `shipSchematicTurnsWithThePlayer` | saved looking south, built looking west: the copy is turned a quarter to the right and keeps every setting, link and wire without contents |
| `shipSchematicNeedsRoom` | nothing is built into the original or into the floor; on free space the copy is built |
| `shipSchematicSavesStructuresJoinedByARope` | two structures joined only by a rope are saved together (clicking one); the copy is two new structures joined by their own rope, the original rope is untouched |
| `createSchematicsAreUntouchedByDefault` | with `createSchematics` off, a Create schematic gets nothing from this mod |

The build uses ModDevGradle 2.0.148 from the Gradle plugin portal; the third-party mods are resolved from Modrinth's
maven and installed into `run/*/mods` automatically.

## How it works (for developers)

* `ship/` – the Ship Schematic. `ShipCapture` finds the connected structures (Sable's connection chains, plus nearby
  structures one of them refers to: its id or a block position in its plot) and writes each one under Sable's SAVE
  context, exactly like Sable writes the structures of a Create schematic, so the capture hooks below apply.
  `ShipPlacement` turns the structures around the middle of the footprint, checks the space block by block, charges
  the player and builds everything at once through `PlacementSession`. `ShipStorage` keeps the files on the server.
* `capture/` – hooks `StructureTemplate.fillFromWorld/save` while Sable's schematic SAVE context is active: strips
  stored contents and records the source plot (center, square, origin), the source sub-level id and the wires.
* `place/PlacementSession` – allocates new sub-levels and prints every block at the **same offset from the plot
  center** as in the original, so absolute positions are fixed by one translation and center-relative ones stay valid.
  Block entity data is saved under Sable's PLACE context (schematic-aware mods re-target themselves), sanitized,
  re-targeted by `nbt/LinkRemapper`, then run through Create's `NBTProcessors`.
* `print/SubLevelPrintStage` – the schematicannon stage: seeds every structure first, then prints blocks in
  connectivity order (`place/ConnectivityOrder`, so Sable never splits a half-built ship), entities, wires.
* `nbt/NbtSanitizer` + `nbt/SanitizerRules` – the anti-duplication rules; `nbt/ContentCharges` – the extra items
  charged for kept content (nozzles, navigation profiles, rope couplings).
* `nbt/DeferredData` – data held back while the schematicannon prints block by block. While a block's partner is
  still missing, a Flight Control computer drops its thruster links and a thruster drops its computer. A rope owner
  cuts its rope and drops the coupling. So these parts are applied only once every block of the structure has landed,
  and the step can be resumed after a restart.
* `nbt/RopePoints` – rope segment positions: world → structure coordinates when saving, → the copy's world
  position when placing (older schematics: the rope is moved to the copy's start connector).
* `place/Kinetics` – printed Create kinetic blocks rejoin their network once their data is restored (otherwise a
  printed motor-powered Flight Control computer stays at speed 0).
* `place/FreedPlots` – a plot freed a moment ago is not reused while other plots are free. Sable still tears the old
  structure down there, which would break a copy printed into it.
