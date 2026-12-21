# Create Controlling

Buildable, customizable **control consoles for [Create](https://github.com/Creators-of-Create/Create)** — place a sloped console, mount 3D buttons, toggle and guarded switches, knobs, sliders, lamps, needle gauges, nixie readouts, display boards and labels on it, bind each component to Create's **Redstone Link** frequencies, and show live text from Create's **Display Links**. Inspired by the "Control Engineering" addon for Immersive Engineering, re-imagined natively for Create: Control Engineering's geometry and feel, Create's materials and textures.

## Status

v1 (phases 1–8 below) was the flat-panel version. **v2** redesigns it towards Control Engineering's look and feel — sloped console bodies with adjustable angles, chunky 3D components you click directly, Create casings, and material costs instead of panel tiers — and builds for both Minecraft 1.20.1 and 1.21.1 from one source tree. The v2 redesign is implemented and tested on both versions; it is awaiting an in-game visual review (see [docs/v2-design.md](docs/v2-design.md)).

| Phase | Goal | Status |
|---|---|---|
| 1 | Gradle scaffold, deps resolve, loads with Create | ✅ |
| 2 | Panel block + BlockEntity, empty layout NBT, Create-styled model | ✅ |
| 3 | Element data model, NBT serialization, client sync | ✅ |
| 4 | Redstone Link binding (send + receive, analog) | ✅ |
| 5 | Panel Designer GUI (edit mode) + play-mode interaction | ✅ |
| 6 | Full v1 element set with per-type options | ✅ |
| 7 | Design copy/paste, config, aesthetics pass | ✅ |
| 8 | Ponder scenes, JEI/EMI integration | ✅ |
| v2.0 | One source tree building for 1.20.1 (Forge) and 1.21.1 (NeoForge) | ✅ |
| v2.1 | Sloped consoles (0–45°), casings, 14 component types with costs, 3D rendering, designer v2 | ✅ |
| v2.2 | In-game review, animations, polish | ⬜ |
| — | Fabric target | parked |

## Versions

| | 1.20.1 | 1.21.1 |
|---|---|---|
| Loader | Forge 47.4.28 | NeoForge 21.1.265 |
| Create (players) | 6.0.8 or newer | 6.0.8 or newer |
| Create (built/tested against) | 6.0.8 | 6.0.10 |
| Ponder / Flywheel / Registrate | 1.0.91 / 1.0.5 / MC1.20-1.3.3 | 1.0.82 / 1.0.6 / MC1.21-1.3.0+67 |
| JEI (optional) | 15.x (built against 15.74.0.234) | 19.x (built against 19.70.0.469) |
| CC: Tweaked (optional) | built against 1.121.0 | built against 1.121.0 |
| Drive-By-Sable (optional) | not available | built against r2.1.0 |
| Sable (optional: consoles on physics sub-levels, Create Aeronautics) | not available | built against Sable Companion 1.6.0 |
| Valkyrien Skies (optional: consoles on ships) | built against 2.4.11 | built against a development build (2.4.12); it has no 1.21.1 release yet |
| Drive-By-Wire (optional: wires on Valkyrien Skies ships) | built against 0.1.1; 0.1.0 works too | not available |
| Java | 17 | 21 |

6.0.8 is the newest Create release published for both Minecraft versions, so it's the shared minimum. The companion versions match what each Create release bundles. All versions live in [stonecutter.properties.toml](stonecutter.properties.toml).

## Building & running

Gradle needs a JDK 17+ to run (`JAVA_HOME`); the per-version JDKs (17 and 21) are provisioned automatically through toolchains.

```
./gradlew build                          # both jars, plus unit tests on 1.21.1
./gradlew :1.21.1-neoforge:runClient     # dev client, 1.21.1
./gradlew :1.20.1-forge:runClient        # dev client, 1.20.1
./gradlew :1.21.1-neoforge:runGametest   # in-world integration tests (also :1.20.1-forge:)
./gradlew :1.21.1-neoforge:runGametest -Pcables   # the same with Drive-By-Sable, Sable and Create Aeronautics loaded (also runClient)
./gradlew :1.20.1-forge:runGametest -Pships       # the same with Valkyrien Skies, Eureka (its ship helm) and Drive-By-Wire loaded (also runClient)
./gradlew :1.20.1-forge:runGametest -Pships -PoldWires   # with Drive-By-Wire 0.1.0 in place of 0.1.1
```

Jars land in `versions/<version>/build/libs/`. The 1.20.1 jar there is the reobfuscated one to ship; dev runs keep their worlds under `run/<version>/`.

## Playing

- **Craft** a Control Console (three iron sheets over a transmitter, andesite casing and Redstone Link). Place it on a floor, wall or ceiling like a lever.
- **Console Cabinets** (0.3.0): a console in a recess behind doors. The **Console Cabinet** is half a block deep and stands on a wall, floor or ceiling; the **Embedded Console Cabinet** is a whole block deep, so set into a wall its doors are flush with it. Both are always flat (no angle, no front height) and are designed like any console; the recess is just deep enough for the tallest part, so shutting the doors also shuts any guarded switch's lid. Click a shut cabinet to open it; click its rim or an open door to shut it. Shut, the parts can't be seen, clicked or edited, though they keep sending and receiving. Cabinets join into one panel, and open together, only where their doors make sense: above and below each other when they have the same doors, and side by side only as a pair of single doors hinged on their outer sides, which then work as one wide double door. The designer's footer (or a wrench click) chooses the doors: two that part in the middle, or one door hinged left or right. Crafted from a Control Console between two iron sheets (the embedded one with an andesite casing under it). Each also comes as a **Copycat** cabinet (crafted from the Copycat Control Console), which takes a block's look like the copycat console does, doors included. **Sneak-click any cabinet with a glass pane** to glaze its doors: a frame around glass, so lamps, gauges and readouts show while the doors are shut, though nothing can be clicked through them; a pane again takes the glass back out. With Drive-By-Sable or Drive-By-Wire installed, a cabinet's parts are cable and wire endpoints like a console's (wire them with the doors open).
- **Key Switch** (0.3.0): a console part, the one lockable thing on an ordinary console: a switch worked by a key that sits in it. It is built from a lever and a blank Cabinet Key and starts with that key in it. With the key in, it is a switch like any other: a click turns it (the key turns a quarter), for anyone, and a computer can set it. **Sneak-click** it to take the key out, cut to that switch and with its ring in the colour the designer gives the part; then nothing turns it, and it stays as it was left, until the key is clicked back in. The key is taken from your main hand, your off hand, or a Key Ring in a hand or worn; in a cabinet, aim the key at the switch (anywhere else it works the cabinet's lock). Copy its key as any key is copied (a cut key crafted with blanks); a blank key never goes in, so to give a switch a different key, remove it and mount a new one. Removing the switch gives back the lever, and a blank key too if the key is in it. Whoever can open the designer can still remove it, so put it in a locked cabinet if that matters.
- **Cabinets on contraptions**: a cabinet rides like any console. Click it to open or shut its doors. A locked cabinet is taken along locked: its key in your main hand locks and unlocks it there, and in your off hand or on a worn ring opens it while leaving it locked. A lock can't be fitted or taken out on a contraption, and joined cabinets open one at a time there.
- **Computers**: `isOpen([console])` and `isLocked([console])` tell a CC: Tweaked computer about a cabinet's doors and lock.
- **Key Ring** (0.3.0): four iron nuggets in a ring make one. It holds up to nine Cabinet Keys: **sneak and use it** to open it and put keys on or take them off. Click a cabinet with the ring and it locks or unlocks with whichever key on it fits; With the ring (or a single key) in your **off hand**, a plain click opens a locked cabinet its key fits and leaves it locked, so once shut it is shut again to everyone without the key; a ring in either hand also counts for breaking a locked cabinet at normal speed. A ring put away in your inventory does nothing. A ring fits no new lock and takes none out: use the key itself for those. With [Curios](https://www.curseforge.com/minecraft/mc-mods/curios) installed the ring has a slot of its own, and worn there it works like a ring in the off hand, with both hands free.
- **Consoles stay put** (since 0.3.0): a console or cabinet no longer drops when the block it was placed on is broken or moved; it hangs where it is until you break it or pick it up.
- **Locks and keys** (0.3.0): a **Cabinet Key** (a brass sheet over a brass nugget) is blank until it is used. Click a cabinet with a blank key and a lock is fitted to it and the key cut to that lock; a small plate appears under the door handle. From then on the key locks the cabinet with a click (the doors shut) and unlocks it with another (they open). Locked, the doors stay shut to everyone, nothing about the cabinet can be changed, a wrench neither turns its doors nor picks it up, and it breaks as slowly as obsidian and shrugs off explosions, unless you have its key in your main hand or off hand (or on a worn Key Ring), which lets you break it at the usual speed. A key put away in your inventory does nothing: it has to be in a hand. Craft a cut key with blank keys to copy it (the cut key stays), and click another cabinet with a cut key to give that cabinet a lock for the same key, so one key can work many cabinets. Each cut has a four-character code in the key's tooltip to tell keys apart. A cabinet that has a lock never cuts a blank key: copies come from a key. Craft a key with a dye to colour the ring at its top, to tell keys apart at a glance (copies keep the colour); craft it with a water bucket or water bottle to make it plain brass again (the water is not used up). Sneak-click an unlocked cabinet with its key to take the lock out. Joined cabinets lock and unlock together, and a locked cabinet keeps its lock when it is broken and set down again.
- **Half Control Console** (0.3.1, not yet seen in game): a console half a block deep, like a vertical slab. Craft one Control Console (or Copycat Control Console) on its own to get two. It fills the half of the block you aim at: on a floor or ceiling the back or front half, on a wall the top or bottom half. Half consoles side by side join only if they are in the same half. Its face is 16 px wide and 8 px down, so it holds a single row of parts, and it slopes up to 45° like a console: its slope rises over half the distance, so its front can stand up to 16 px when flat and up to 8 px at 45°. Half consoles join each other side by side (never a half console and a whole one), and come in a copycat version. A blueprint builds on a half console only if all its parts lie in the top half of the face; one copied from a half console keeps the half face in its designer.
- **Face painting** (0.3.1, not yet seen in game): with nothing selected, *Paint the Face* in the designer turns the face into a canvas of half-pixel cells (28 by 28 inside the frame, 28 by 12 on a half console) in the 16 dye colours, the 1 px frame included. Left click or drag paints, right click rubs out, the Eraser makes the left button rub out too, and Clear wipes the face. Paint lies on the plate under every part, costs nothing and never takes a click, so diagrams and markings can sit under controls. **Paint on the frame shows only where another console joins at that edge**, where the plate runs on over the frame, so a drawing can carry on across the seam of joined consoles while a lone console keeps its frame; in the designer such paint is drawn faint until a console joins there. A blueprint copies and pastes the paint with the parts.
- **Corner consoles** (built on branch `corner-consoles`, not merged, not yet seen in game): four blocks, each also in a copycat version, for runs of sloped consoles that turn 90 degrees on a **floor or ceiling** (no wall corners, no cabinet corners): the **Outer Corner Console** (a hip, the face drops away round the outside of a turn), the **Inner Corner Console** (a valley, for a desk wrapping round you), and the **Half Outer** and **Half Inner Corner Consoles** for runs of half consoles. The face is two halves, each exactly the face of the run beside it, so slope, plate, paint and frame carry round the turn at any angle; the line where the halves cross is the *crease*, and it has no frame line (the plate and paint fold over it). Corners never form by themselves, so consoles already standing in an L stay as they are. **Placing:** the block corner nearest you becomes the corner's front point, so you place it standing where you will work it. A half corner is **long** (an L, three quarters of the block) or **short** (one quarter); a blank one takes its size from where you aim (aim at the quarter of the block where a short corner would sit and it is short, anywhere else it is long), and one picked up with parts or paint keeps its size wherever it is placed (clear its parts and paint in the designer to change it). **Joining:** a corner joins the consoles at its two outer edges (where each half meets the run it continues) when the face across the edge is the same plane, with the same shape, casing and copied block; corners join corners too, so an S-bend works. Sneak-click with the casing parts or rejoins an edge, as on consoles. **Parts:** the designer shows one half at a time, with a **Side** button in the footer (labelled Left or Right as seen from the corner's front point) to switch; the crease is drawn across the canvas and the other half is shaded. A part never crosses the crease, big parts included, and the angle and front sliders stop where every part would still fit. A part can't be pushed into the valley either (by geometry it can't be: a part standing on one half never reaches the other half's plane, so only the crease limits a part). Paint is clipped at the crease and each half has its own. Corners work with computers, cables, wires, contraptions and everything else as a console does; for a computer, a corner is one console, and `getComponents()` adds `side` (1 or 2). **Recipes take only blank consoles** (no parts, no paint, andesite casing, standard plate, no copied block; shape and name don't count; a copycat console counts as blank with its copycat casing): three consoles in an L make three Outer Corner Consoles, one outer makes one inner and the reverse (shapeless), and the same from half consoles for the half corners (copycats from copycat consoles); the stonecutter and Create's mechanical saw make the same cuts (a console into two halves, one outer corner or one inner corner; a half console into one half outer or half inner; outer and inner swap one to one). The half console's own recipe takes only blank consoles now too. **The tooltip** of every console, half console and corner (copycats too) says **Blank**, or what it carries (parts, paint, casing, plate, copied block) with a line that only blank consoles can be crafted into halves or corners, and a half corner says Long or Short; one that isn't blank also wears a small gold mark on its inventory icon, so you can tell it apart in a crafting grid or JEI. **Blueprints** copied from a corner paste only onto the same kind of corner (and, for halves, the same size); console blueprints never paste onto corners and the reverse, and a blueprint designer opened from a corner blueprint has the Side button. No Ponder scene covers corners. The geometry and game tests pass on both versions; **no client has been run**, so the corner body, paint at the crease, the designer, the tooltip and icon mark, and the recipes in JEI, the stonecutter and the saw are unseen.
- **Copycat Control Console**: the same console, crafted with a Copycat Panel in place of the andesite casing. Right-click it with a block and its body takes that block's look — any block Create's own copycats accept. The block's texture lies as it does on the block itself (a log keeps its grain, the top keeps its direction), connected textures such as Create's casings and framed glass connect across joined consoles, and a block that gives off light (glowstone, a lit lamp) makes the console glow the same. Once it has a block, a click with a block in your hand is a click like any other (it works the part under the crosshair, or opens a cabinet): to change the block, press **Take Block** in the designer (with no component selected) to go back to bare zinc, then click with the new one. The face plate stays the standard one, and the trim of the parts stays zinc whatever the block. The block travels with the console when it is picked up or broken. Copycat consoles join each other only when they copy the same block.
- **Sneak-use with an empty hand** to open the Console Designer: add components (each costs parts — hover a palette button to see what, as "have/need": red when you hold none of an item, yellow when you hold some, green when you hold enough), drag them into place, give them a Redstone Link frequency, and set the console's angle. The two frequency slots are coloured like the red and blue markers on Create's Redstone Link; click either one to open the frequency chooser — both slots above your inventory — and drag an item from your inventory onto a slot (nothing is used up); right-click a slot to clear it. With JEI installed, its item list shows beside the chooser and you can drag any item from it onto a slot too. **Color** (and a label's **Text color**) opens a grid of the 16 dye colours; click one to apply it. The designer is one window in the shape of Create's own menus, coloured after the console's casing (brass is Create's gold; the others take their casing's tones), with the casing's real texture around the face. The footer bar holds the console's shape as two sliders — the height of its front edge and its angle — and a tick that closes the window; changes apply as you drag. The front slider's scale is the whole block (0–16 px), and the stretch the angle rules out is hatched: a steeper console leaves less room for its front edge. Where the screen has room, the console itself is shown beside the window and changes as you edit.
- **Use** a component to operate it; using a knob or slider steps it up one, **sneak-use** steps it down one (**sneak-scroll** also nudges it). Sneak-use anywhere else opens the designer.
- Parts make a **sound** when worked — buttons click down and back up, levers snap, guards clack, knobs and sliders tick — heard by everyone near the console, whether a hand or a computer worked them.
- A **guarded switch** works in two parts: use it to lift the guard, then use the lever to switch on or off as often as you like, and use the raised lid to close the guard again. **Sneak-use** works the guard from anywhere on it. Closing the guard switches off, unless the switch is set to **Closing: keeps state** in the designer, which lets you lock it on under the guard.
- The **analog lever** is Create's own in miniature: its long handle leans from pulled back (0) to pushed forward (15) and a small lamp on its base glows brighter the further it goes. It works like a knob or slider — use steps it up, sneak-use down, hold and drag up or down to set it — and takes the same Min and Max.
- A knob or slider can be **limited** to part of its range: in the designer, the **Limits** slider has two handles, one carrying its lowest value and one its highest. Drag either, or scroll over it; the track outside them is hatched. They can meet on one value but not pass each other. A limited slider shows a red line where its handle stops, and a limited knob a red tick; clicks, dragging and computers all stop there.
- **A key or the left click can work parts too**, if you turn them on (both are off to begin with, and both are your own setting, nothing a server decides). Under Options > Controls, **Operate Console Part** is a key of your choosing that clicks the part you aim at, as the use key does. With `leftClickOperatesParts = true` in `config/create_controlling-client.toml`, a left click on a button, switch, knob or slider works it instead of starting to break the console, and on a knob or slider it steps down one, the way back from the use key's step up. A lamp, a meter, a label and the bare face still take the left click as a hit on the block, and so does everything while you hold a pickaxe, an axe, a wrench or a clipboard. Neither reaches a part behind a cabinet's shut doors. In creative mode, where one left click breaks a block, a left click on a console that misses its controls does nothing while this is on, so a near miss can't cost you the console: hold a pickaxe, an axe or a wrench to break it, or set `creativeLeftClickBreaksConsoles = true` to have bare-handed clicks break it again.
- **Hold use** on a knob or slider and drag the mouse to set it without sneaking: right raises it (up, on a vertical slider), one click per step; the mouse wheel works too while you hold. Let go to finish. With `analogPopup = true` in `config/create_controlling-client.toml`, holding opens a small window showing the knob or slider to drag instead, which closes when you let go. On NeoForge the plain drag opens no window, so you can drag while using Create Aeronautics' Linked Typewriter; with `analogPopup` on, the window still makes the typewriter let go.
- **Use a Create Clipboard** on a component to copy its frequency, and **punch** a component with it to paste — the same clipboard copies to and from Create's own Redstone Links.
- **Wrench** a console to step through the 0/15/30/45° angles; **sneak-wrench** it to pick it up into your inventory, design included. Floor and ceiling consoles slope one way, towards you; wall consoles start flat and can tilt either way — the wrench runs through the angles with the top edge standing out, then with the bottom edge out (in the designer, the *Top out / Bottom out* button swaps them). **Right-click with a Create casing** (Andesite, Brass, Copper or Train Casing, or a Block of Industrial Iron or Weathered Iron) to re-dress it. The metal trim of the parts on it follows the casing: andesite, brass, copper, brass again on Train Casing, and industrial or weathered iron.
- **Show live text** with a Display Link: mount a **Nixie Strip** (2–5 tubes, one line) or a **Display Board** (always two rows, each with its own line), and set which line each uses in the designer. Right-click the console with a Display Link, place the link on any Create display source, then open the link and pick that line. Anything a Display Link can read works, including sources from other mods. Tubes show one character each: numbers lose decimals, then their unit, to fit, and show dashes if they still can't. Long board text shrinks, then is cut off. The **Segmented Readout** shows one line too, on 2–6 seven-segment digits in a colour you pick: it fits numbers as the tubes do, except that a decimal point sits on its digit and takes no room; letters show as well as seven segments can draw them, and anything else is left dark. The **Segmented Display** is the same look for a redstone signal: two digits showing its frequency's strength, 0–15, like the Nixie Tubes but flat.
- **Wire it to a computer** (optional, needs [CC: Tweaked](https://tweaked.cc/)): see [Computers](#computers-cc-tweaked) below.
- **Wire it with cables** (optional, needs [Drive-By-Sable](https://modrinth.com/mod/drive-by-sable), 1.21.1 only): see [Cables](#cables-drive-by-sable) below.
- **Wire it on a ship** (optional, needs [Drive-By-Wire](https://www.curseforge.com/minecraft/mc-mods/drive-by-wire) and Valkyrien Skies, 1.20.1 only): see [Wires](#wires-drive-by-wire) below.
- **On a Sable sub-level** (an airship or anything else Create Aeronautics builds; NeoForge 1.21.1) a console is aimed at and used as it is on the ground: the part under the crosshair is the one that highlights and reacts, however the vehicle is turned.
- **On a Valkyrien Skies ship** (Forge 1.20.1) the same holds: the part under the crosshair is the one that highlights and reacts, however the ship is turned (from 0.2.10).
- **On an elevator, a train or any other Create contraption** a console keeps working. Its controls stay on their frequencies, its lamps and meters keep following theirs, and you use its parts while it moves just as on a placed one: the part you aim at is outlined, use presses a button or flips a switch, holding use on a knob, slider or analog lever drags it (a tap steps it up), and sneak-use or sneak-scroll steps it. To change the design, take the contraption apart first; the designer, casings, dyes and blueprints only work on a placed console. Readouts keep the text they showed when the contraption was assembled, because a Display Link can't reach a moving console.
- **Switch a contraption's actors** with an **Actor Switch**: Create's Contraption Controls as a console part: that block's square button and arrows, set straight onto the console's plate. The button's rim follows the console's casing like every other part's trim. Pressing it lets the drills, saws, deployers, doors and other actors of the contraption the console rides run, or stops them; the arrows either side light while they are stopped. They are red, as on Create's block, until you pick another colour with **Color** in the designer. In the designer it has a third slot, **Actors**, beside its frequency's two: drag a drill, a door or another actor into it (from your inventory, or from JEI) to switch only that kind, and the item shows on the button; right-click the slot to go back to all actors. Give it a frequency and a signal on it holds the actors stopped whatever the button says, so a Redstone Link on the ground can stop a moving contraption's actors. It stays in step with Contraption Controls blocks on the same contraption, and costs one of them.
- **On an elevator, an Actor Switch with no actor in its slot is a floor selector**, as Create's Contraption Controls are there. Its button shows a floor's name; scroll while aiming at it to pick another floor (no sneaking needed) and press it to send the cabin there. The name is white while it is the floor the cabin is called to and orange while it is not, and the arrows sweep while the cabin travels. It switches no actors then. With an actor in its slot it switches that kind on an elevator like anywhere else.
- **Build an elevator panel** from **Floor Buttons** and a **Floor Readout**. Each button has a floor number set in the designer and shows it on its cap. The number is the floor's own: the short name Create gives each floor of the shaft, which starts at 0 for the lowest floor unless you name a floor yourself, and can go below 0 (name a floor 0 and the ones under it become -1, -2 and so on). A button set to 0 calls floor 0, one set to -1 calls floor -1; the range is -64 to 64. A floor named in letters has no number, so reach it with the floor selector above. The number is drawn glowing light, as the floor's name does on Create's Contraption Controls, or dark for a pale cap (**Number: Light / Dark**). Pressing it on an assembled elevator sends the cabin there, and the cap glows while its floor is where the cabin is going. The readout's three nixie tubes show the short name of the floor the cabin is at. They need no frequency, and do nothing on a placed console or on other contraptions.
- The **Floor Gauge** is the half-dial over an old lift's door ([issue #18](https://github.com/mccastle91/create-control-panels/issues/18)). On a console that rides an elevator its needle sweeps from the shaft's lowest floor to its highest as the cabin travels, following the cabin's height and not just the floor it is nearest. The dial has a mark at each floor's height, so unevenly spaced floors are unevenly spaced on it, and names as many floors as have room (the lowest and highest always). It needs no frequency.
  - **Outside the shaft**, the gauge works on any placed console through a Display Link: put the link on one of the shaft's Elevator Contacts (Create's "Current Floor" source), aim it at the console, and give the link the line the gauge shows in the designer. The gauge then draws that shaft's floors and follows its cabin, sweeping between floors while the shaft is loaded. If the cabin can't be found (not assembled, or too far away) the needle rests on the floor the contact last reported. With no such link the dial is bare.
  - The same link shows the floor's name on a **Nixie Strip**, **Segmented Readout** or **Display Board**; that needs nothing from this mod beyond the readout.
- **Write on a readout by hand** with a renamed name tag, as on Create's nixie tubes and display boards: use the tag on a Nixie Strip, Segmented Readout or a row of a Display Board and the line it shows takes the tag's name. The tag is kept. The text stays until a Display Link writes that line; readouts that show the same line all change.
- The designer's part list runs to **several pages**; the arrows under it turn them.
- **Labels** never draw past their own width. **Plate** in the designer puts a label on a backplate: a plate with a thin border and a rivet in each corner, a little larger than the text (half a pixel deeper, and the lines a little shorter). The small button beside it shows the plate's colour and opens the colour picker for it. **Glow** steps through **Off**, **Text** (the text lights up like glow ink on a sign, so it reads in the dark) and, on a label with a backplate, **Plate** (the plate lights up with it). Turn on **Wrap** in the designer to let one run onto up to three lines; the text box stops taking characters once the label is full. **Bar meters** come as two parts, like sliders: a horizontal one filling left to right and a vertical one filling from the bottom. **Fill from** in the designer starts either one from its other end (right to left, or from the top down), so two bars can close in on the middle; that is separate from **Invert**.
- **Controls, lamps and meters can be inverted** with the **Invert** switch beside Color in the designer. An inverted control sends the opposite of what it is set to: a button or switch sends full strength until it is pressed or thrown and nothing while it is, and a knob, slider or analog lever sends 15 less its value. The part itself looks and works as before. An inverted lamp or meter shows the opposite of its signal: fully lit (or at full scale) with no signal, less the stronger the signal, and dark (or at zero) at full strength. Parts that show text or a number, and the three contraption parts, have no Invert switch.
- **Lamps can blink or pulse**: select a Lamp or Big Lamp and press **Glow** to step through **Solid**, **Pulse** (fades up and down) and **Blink** (switches on and off). A slider under it sets how long one blink or pulse takes, from 0.2 seconds at the left to 4 seconds at the right. Lamps set to the same time keep in step with each other. A lamp blinks or pulses only while it is lit.
- A **Big Latch** (Large Latching Button) is a latching button the size of the Big Button.
- **More controls for variety** (all take a dye, the Invert switch and a name like the parts they are related to):
  - On/off switches that work like the Toggle Switch in another body: the **Selector Switch** (a pointer handle on a collar that turns between two marks), the **Rocker Switch** (low and flat), the **Knife Switch** (two brass blades on a dark base that lie down into their jaws when on and stand up when off; a button in the designer turns it round, **Handle: Up** or **Handle: Down**) and the **Pull Handle** (a T grip that pulls out when on).
  - The **Emergency Stop** is a mushroom button that stays down when hit and comes up when clicked again. It starts out **inverted**: it sends 15 while it is up and 0 once hit, so a machine that runs on its signal stops. Turn Invert off in the designer for the opposite.
  - **Start-Stop Buttons** are two buttons in one frame: the upper one (in the part's colour) switches on and stays on, the red lower one switches off. Whichever was pressed last sits pushed in, and the other stands out.
  - The **Momentary Toggle** looks like a toggle switch but springs back: it sends a pulse like a Button, with the same pulse length setting.
  - More 0-15 controls, worked like a knob, slider or analog lever (use steps up, sneak-use down, hold and drag): the **Rotary Switch** (a knob with a selector's pointer handle), the **Handwheel** (a valve wheel), the **Thumbwheel** (a small ridged wheel that shows its value in a window), and levers and vertical sliders with a handle to grip: the **T-Handle Lever** and **T-Handle Slider** (a bar across one stem) and the **Bar-Handle Lever** and **Bar-Handle Slider** (a bar between two stems). Both handles also come as an on/off switch, the **T-Handle Switch** and **Bar-Handle Switch**: a lever thrown forward for on and back for off, like the Toggle Switch.
  - The **Rotating Beacon** is a lamp under a dome whose light sweeps round while it has a signal. Its slider sets the time of one turn, 0.2 to 4 seconds; it has no blink or pulse.
- The **Placard** is a small framed plate that shows an item, like Create's Placard: select it in the designer and drag any item (from your inventory, or from JEI) onto its **Item** slot; right-click the slot to clear it. The item is a copy and none is used up. It is only a picture: it sends no signal, and clicks pass through it.
- **Sneak-click a console with the casing it already wears** (a Copycat Panel for the Copycat Console) to part it from the console beside it: aim near the edge you want to part, and the two stop joining there. The same click joins them again. It works on every kind of console, cabinets included.
- **A dye, a new casing and a cabinet's glass pane take a sneak-click** (since 0.3.0), so one in your hand while you work the parts changes nothing by accident; a plain click with one works the part under the crosshair as usual. Only a Copycat Console's block stays on a plain click, as on Create's copycats.
- **Sneak-click a console with a dye** to paint its face plate that colour. One dye is used up. Gray dye puts the standard plate back, and it works on the Copycat Console too. The colour stays with the console when it is broken or picked up.
- Breaking a console keeps its design.
- A **Console Blueprint** holds a design and is a designer of its own:
  - **Use it** in the air to open the designer on the blueprint itself. Drawing there is free, and needs no console. The right-hand column lists the materials the drawing would cost, coloured like the palette, and **Clear** in the footer wipes it.
  - **Click a console** with an empty blueprint to copy that console's design. A blueprint that holds a design is never overwritten this way; clear it first.
  - **Sneak-click a console** to build the design there. The console's parts are swapped for the design's: you pay only for parts the console lacks and get back the ones it no longer needs. A plain click builds nothing; it tells you what you are still missing.
  - Hold Shift over the item to see its material list. The icon shows a drawn console once the blueprint holds a design.

## Computers (CC: Tweaked)

With CC: Tweaked installed, a console next to a computer (or on a wired modem) is a `control_console` peripheral. The computer sees every component that has a Redstone Link role, numbered from 1 in the order they were mounted (labels and Display Link readouts are skipped).

**Frequencies are optional.** A component with a frequency travels over Create's link network as usual, so what a computer sets on it is seen by every Redstone Link on that frequency. A component without one belongs to the computer alone: it can still be read and set, and nothing reaches the network.

**Joined consoles.** Consoles placed side by side join into one surface, and a computer touching any of them reaches all of them. Every method takes an optional last `console` argument that picks one:

- nothing: the console the computer touches;
- a string: the console with that **name** (set in the designer: open it with nothing selected and fill in *Console Name*);
- a table with `x`, `y`, `z`: the console at that position. Any entry from `getConsoles()`, or the console table of an event, works as-is.

**Component names.** A component's index changes when components before it are removed. To keep a program working through that, give the component a **name**: select it in the designer and type in the *Name* box at the bottom of the right-hand column (Enter sets it). Wherever a call below takes `index`, it takes that name as a string instead. Two components of one console can share a name, but then neither can be asked for by it.

| Call | What it does |
|---|---|
| `getConsoles()` | The touched console and every console joined to it (the touched one first): `name` (absent if unnamed), `x` / `y` / `z`, `attached` (true for the touched one) and `components` (how many). |
| `getComponents([console])` | A list of tables: `index`, `name` (absent if it has none), `type` (`button`, `toggle_switch`, `lamp`, ...), `direction` (`"transmit"` for controls, `"receive"` for lamps and meters), `linked` (whether it has a frequency), `value` (0-15), `min` and `max` (knobs, sliders and analog levers only: the range they are limited to), `inverted` (controls, lamps and needle and bar meters: whether the part is inverted; for a control `value` is what it sends, for a lamp or meter it is the signal either way), `mode` and `cycle` (lamps only: `"solid"`, `"pulse"` or `"blink"`, and the length of one blink or pulse in ticks), `on`, `running` and `filter` (actor switches only: the lever, whether the actors run, and the filter's item id if it has one; `value` is the signal holding them, and setting it holds them), `floor` (floor buttons only), `fillReversed` (bar meters only: whether the bar fills from its other end), `frequency` (`first` / `second` item ids; a blank slot is absent), and `x` / `y` on the face in pixels; on a corner console, `side` (1 or 2: the half the component is on, whose face `x` / `y` are on). |
| `getValue(index[, console])` | The strength (0-15) a control is sending, or a lamp or meter shows. |
| `setValue(index, value[, console])` | On a control: operates it so it sends `value` (an inverted control is set the other way round, so it still sends what you asked for). Switches and latching buttons take anything above 0 as on, a guarded switch lifts its guard and switches on (0 switches it off and closes the guard), a knob, slider or analog lever moves to `value` (or as near as its Min and Max allow), and a momentary button gives one pulse. On a linked lamp or meter, the console sends `value` on that component's frequency. On an unlinked one, the part just shows `value`. Either lasts until you set 0, or until the last computer on the joined consoles shuts down or is disconnected. |
| `setFrequency(index, first, second[, console])` | Links a component to the frequency of two item ids (for example `"minecraft:redstone"`), as the designer does, and nothing is used up. Pass `nil` for a blank slot; two `nil`s unlink it. |

Whenever a component's signal changes on any of the joined consoles, attached computers get a `console_signal` event with the peripheral's name, the component's index, the new value, the console it is on (a table with `name`, if it has one, and `x` / `y` / `z`) and, last, the component's own name (`nil` if it has none).

When what a program has learned stops holding, they get a `console_changed` event with the peripheral's name and what changed:

- `"components"`, then the console's table: components were added to that console, removed from it or renamed, so its indices may have moved. Moving a component, recolouring it or changing its frequency sends nothing.
- `"consoles"`: a console joined or left the group, or was renamed. This is noticed within half a second.

```lua
local console = peripheral.find("control_console")
for _, c in ipairs(console.getConsoles()) do
  print(c.name or "(unnamed)", c.x, c.y, c.z, c.components)
end

console.setValue(2, 15)                 -- light the lamp that is component 2 of the touched console
console.setValue(1, 15, "Reactor")      -- and component 1 of the console named Reactor
console.setValue("Alarm", 15)           -- and the component named Alarm, wherever it is in the list
while true do
  local event, _, a, b, source, part = os.pullEvent()
  if event == "console_signal" and part == "Pump Switch" then
    console.setValue("Alarm", b)        -- b is the new value
  elseif event == "console_changed" then
    print("The consoles changed (" .. a .. "): reading them again")
    -- a is "components" or "consoles"; look the components up again here
  end
end
```

Editing a console in the designer can renumber its components; call `getComponents()` again after changing a design. If a computer touches two consoles of the same group (or several are on its modems), each one is its own peripheral and each reports the group's events.

## Cables (Drive-By-Sable)

With [Drive-By-Sable](https://modrinth.com/mod/drive-by-sable) installed (NeoForge 1.21.1; it needs Sable), every control, lamp, meter and nixie readout on a console is a cable endpoint of its own. No frequency is needed.

- Hold Drive-By-Sable's **Cable**, aim at a **control** (button, switch, knob, slider, lever) and use it to pick it as the source, then use the block face, or the lamp or meter on any console, that it should drive. The cable carries whatever the control sends, 0–15.
- A **lamp, meter or nixie readout** takes a cable the same way, from a console control or from anything else Drive-By-Sable can use as a source (a lever, a sensor, a controller hub).
- A part that also has a frequency keeps using it: a control sends on both, and a lamp or meter shows whichever is stronger, the cable or the frequency.
- While you hold the Cable or the Cable Cutter, clicking a part only wires it: knobs, sliders and the rest don't move, and you don't need to sneak.
- The cable has to be aimed at a part; the bare face of a console takes none. Each part shows as its own channel, named after the part with a short code, such as `Knob 3FA2`. The code stays with the part however the console is edited.
- Removing a part in the designer drops its cables (the cable items are not returned). Breaking the console is handled by Drive-By-Sable like any other block.

This is built against Drive-By-Sable r2.1.0. It uses that mod's internal classes, since it publishes no API, so a later Drive-By-Sable update may need a matching update here. The original Drive-By-Wire is supported on 1.20.1 (see [Wires](#wires-drive-by-wire)); its own Sable port is not.

## Wires (Drive-By-Wire)

With [Drive-By-Wire](https://www.curseforge.com/minecraft/mc-mods/drive-by-wire) installed (Forge 1.20.1; it works on Valkyrien Skies ships only), the parts of a console on a ship can be wired, much as with Drive-By-Sable's cables on 1.21.1. No frequency is needed.

- Hold Drive-By-Wire's **Wire**, aim at a **control** (button, switch, knob, slider, lever) and use it: the console is the source and that control its channel. Scrolling steps through the console's other controls. Then use the block face the wire should end on, as with any Drive-By-Wire source; it carries whatever the control sends, 0 to 15.
- To end a wire on a **lamp, meter or nixie readout**, aim at that part and use the Wire on it. The source can be a console control or anything else Drive-By-Wire wires from (a lever, a controller hub). The same click again takes that wire away.
- **A console takes wires on at most six of its lamps and meters.** Drive-By-Wire only knows the six faces of a block as places a wire can end, so each wired part borrows one; the wire is drawn to that face of the console, not to the part. Taking a part's last wire away frees its face.
- A part that also has a frequency keeps using it: a control sends on both, and a lamp or meter shows whichever is stronger, the wire or the frequency.
- While you hold the Wire or the Wire Cutter, clicking a part only wires it: knobs, sliders and the rest don't move.
- Each control shows as its own channel, named after the part with a short code, such as `Knob 3FA2`. The code stays with the part, so wires stay where you put them when the design changes around them.
- Removing a part in the designer, or breaking the console, drops its wires. The Wire Cutter on a console removes the wires that start at its controls, as on any source.

This is built against Drive-By-Wire 0.1.1 (on CurseForge) and also answers the older interface of 0.1.0 (the newest on Modrinth). It uses that mod's internal classes, since it publishes no API, so a later Drive-By-Wire update may need a matching update here. Drive-By-Wire's own port to Sable is not supported.

## Config

`config/create_controlling-client.toml` (each player's own):

| Option | Default | What it does |
|---|---|---|
| `analogPopup` | `false` | Holding use on a knob or slider opens a small dial window to drag in, instead of moving the part on the console |
| `leftClickOperatesParts` | `false` | A left click on a button, switch, knob or slider works it (a knob or slider steps down) instead of starting to break the console. Not with a pickaxe, axe, wrench or clipboard in hand |
| `creativeLeftClickBreaksConsoles` | `false` | Only with `leftClickOperatesParts` on, in creative mode. `false`: a left click on a console that misses its controls does nothing, so a near miss can't break it; hold a pickaxe, axe or wrench to break it. `true`: such a click breaks the console |
| `designerPreview` | `true` | Draws the console in 3D beside the Console Designer when there is room |
| `partSounds` | `true` | Whether you hear buttons, switches and knobs being worked. Other players still hear them. |

`<world>/serverconfig/create_controlling-server.toml` (the world's rules, sent to everyone who joins):

| Option | Default | What it does |
|---|---|---|
| `maxElementsPerPanel` | `64` | Most components one console can carry |
| `maxPulseTicks` | `200` | Longest button pulse the designer can set |
| `componentsCostMaterials` | `true` | `false` makes every component free, in survival too. Parts paid for earlier still give their items back. |
| `sneakWrenchOpensDesigner` | `false` | `true` makes sneak + wrench open the Console Designer instead of picking the console up. Break the console to pick it up; it keeps its design. |

## Resource packs

The designer's window, its colours, the parts' fixed colours (nixie glow, gauge needles and so on), the face plates and the parts' sounds can all be changed by a resource pack, with no config change. [docs/resource-packs.md](docs/resource-packs.md) lists every texture, colour key and sound.

## Credits

- Coloured keys: the idea is Coslevan's, from [their fork](https://github.com/Coslevan/create-control-panels) of this mod, which added a key of its own with a dyeable ring. The keys here are built differently, but colouring them comes from there.

## Translations

- French (`fr_fr`): Coslevan, who is also credited above for coloured keys ([issue #4](https://github.com/mccastle91/create-control-panels/issues/4)). They also reviewed and corrected the lines added up to 0.2.8. Lines added since (contraption parts, wires, cabinets, keys, glowing labels, the 2026-12 parts, label plates) were machine-translated and await a French speaker's review.

A label that is longer than its button in another language is drawn smaller to fit, down to 60% of its size, and cut short with "…" past that. To add a language, copy `assets/create_controlling/lang/en_us.json` and translate the values; the palette names (`gui.create_controlling.add.*`) have the least room, about nine letters at full size.

## For other mods

Add-ons can register their own console components, with a cost, designer options and a renderer, and any mod can read and work the consoles in a world. See [docs/api.md](docs/api.md).

## Layout

One source tree, built twice with [Stonecutter](https://stonecutter.kikugie.dev/):

- `src/main/` — all code and shared assets. The few places where the two versions differ are marked with Stonecutter comments (`//? if neoforge {` … `//?} else {` … `//?}`); most vanilla differences are funnelled through `util/McCompat` and `client/ClientCompat`.
- `src/versioned/<mc>/resources/` — what can't carry comments: mod metadata (`mods.toml` vs `neoforge.mods.toml`) and data files (1.20.1 uses plural folder names and an older recipe format).
- `build.forge.gradle.kts` / `build.neoforge.gradle.kts` — one build script per loader (ModDevGradle legacy for Forge, ModDevGradle for NeoForge).
- `stonecutter.gradle.kts` — sets the version the `src/` tree currently shows (`stonecutter active`), which is 1.21.1.

See [ARCHITECTURE.md](ARCHITECTURE.md) for the data model and how frequency binding hooks into Create.
