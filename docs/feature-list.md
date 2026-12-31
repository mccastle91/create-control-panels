# Feature list

Updated 2026-12-30 (0.3.3 in preparation); before that 2026-12-24 (0.3.2 in preparation; out since, going by the author's replies on GitHub); before that 2026-12-20 (0.3.1 tagged); before that 2026-12-08 (0.3.0 tagged; the author tested all of it in-game); before that 2026-12-06 (GitHub issues #1–#14 triaged; see "From the GitHub issues" below); before that 2026-11-22, after 0.2.7. Sources: the earlier planned/parked list in CLAUDE.md, GitHub issues, and all 52 CurseForge comments. `GH #n` is an issue on mccastle91/create-control-panels; `CF` is a CurseForge comment.

Where a request is filed under "Planned" or "Add-on", that follows what the author already answered in public. Everything under "Requested, not decided" is waiting for a decision.

## 0.3.3: water, part groups and the Pistol-Grip Switch (in preparation, 2026-12-30)

| Feature | Source | Notes |
|---|---|---|
| Water no longer washes consoles away | mindbound (GH #26) | **Merged into `main`; tried in-game on 1.21.1 by the author ("It all works").** Lava and buckets neither. |
| Add-ons' blocks can hold consoles on different faces (API version 5) | mindbound (GH #25) | **Merged into `main`; several faces not seen in-game (that needs an add-on).** Slopes, whose saving and syncing changed with it, tried on 1.21.1 by the author. |
| The designer's part list is in groups | A request passed on by the author (2026-12-29) | **Merged into `main`; seen in-game on 1.21.1 by the author ("Looks good").** French and 1.20.1 not seen. Nine groups the author approved, with titles only (a line saying what each does was turned down); parts of other mods under Add-ons. A title, or a whole word of it, can be searched. The French titles await the contributor's review. |
| Pistol-Grip Switch: a control room's turning handle | A player's request with a screenshot, passed on by the author (2026-12-29) | **Merged into `main`; seen in-game on 1.21.1 by the author ("Looks good"), redrawn once after their first look.** 1.20.1 not seen. An on/off switch, down when off and right when on. The handle only: the author chose to keep the name strip and lamps of the original as separate parts. |

## 0.3.2: corner consoles and shared blocks (released)

| Feature | Source | Notes |
|---|---|---|
| Save and load console blueprints as files, for other worlds and players | A player's question, 2026-12 | **Merged into `main`; its windows have no in-game report.** `console_blueprints` folder in the game directory; one file for both Minecraft versions; loading is free, building still costs. Text codes to paste were left out; they could be added on the same format. |
| Corner consoles | Comments | **Merged into `main`; seen in-game in part (see CLAUDE.md).** Outer and inner corners and half corners (long, short or offset, by aim), each also copycat, on floors and ceilings; two console faces meeting at a crease with no frame on it; parts on either half, never across the crease (the designer shows one side at a time, with a Side button); recipes from blank consoles only (crafting, stonecutter, saw), a Blank tooltip and an icon mark; blueprints paste only on the same kind. Parts cannot clip into the valley at all, by geometry. |
| Half pieces share a block | The user (2026-12-24) | **Merged into `main`; seen in-game by the user ("very tight look and feel").** The casing running through where two pieces' walls meet came after that and is unseen. Up to four half consoles and half corners in one block, in every mix that fits ("up to four", the author's pick over any two). A clicked quarter is always covered; a corner shrinks, then turns, to fit. Replaces the double half console, which was never released. |
| Reset Console | The user (2026-12-21) | **Merged into `main`; not seen in-game.** Shift-click in the designer makes a console blank for crafting and gives back what was paid; another casing needs an Andesite Casing; nothing back for creative or free parts; a full inventory asks to confirm and drops the rest. |
| Designer part list: search, scrolling, 3D parts, drag and drop | Cookiefolf (pull request 23) | **Merged into `main`.** Replaces the pages of part names. |
| Dropdown options for add-on parts (API version 4) | Cookiefolf (pull request 24) | **Merged into `main`.** |
| Moving an analog control quickly no longer breaks machinery | Discord | **Merged into `main`; no in-game report.** The signal goes out once, 15 ticks after the last move, as with Create's Analog Lever. |

## 0.3.1: comments round (tagged `v0.3.1` on 2026-12-20, from branch `claude/project-thread-cehdqz`; tested in-game by the author)

From YouTube, Discord and CurseForge comments the author passed on; the build order is the author's.

| Feature | Source | Notes |
|---|---|---|
| Hold-drag on a knob or slider no longer kicks a player out of Create Aeronautics' Linked Typewriter (NeoForge) | YouTube (g1aizamai) | The drag now runs without a screen; the `analogPopup` dial window and 1.20.1 still open one. |
| Bar meters fill from either end, apart from Invert | Comment (Miko-chan) | "Fill from" button in the designer. |
| Half Control Console, normal and copycat: half a block deep, 16 x 8 px face, up to 45° | Author | The half clicked: top or bottom on walls, back or front on floors and ceilings (the author's ask after first seeing it). Joins side by side only. Recipe (1 console to 2) is Claude's. |
| Face painting: half-pixel cells in the 16 dyes, eraser, clear; under the parts, never clicked | Discord (oopu) | Grid and colours chosen by the author. Copied by blueprints. Paint reaches the frame and shows there only on edges joined to another console, so a drawing runs across joined consoles (the author's idea after first seeing it in-game). |

## 0.3.0: cabinets, locks and keys (tagged `v0.3.0` on 2026-12-08)

The author moved security into the main mod (2026-11-29): "having a separate panel type made it fit". Decisions are the author's unless marked. On 2026-12-08 the author reported having tested all of 0.3.0 in-game ("I tested all of it"); where a row below still says something was unseen, that is how it stood when the row was written.

| Stage | Contents | State |
|---|---|---|
| 1 | Console Cabinet (half block) and Embedded Console Cabinet (full block): flat console in a 5 px recess (3.5 px under the doors, the tallest part), doors that a click opens and a click on rim or leaf shuts, joined cabinets open together, door options in the designer (double, or single with the hinge on either side) | Built 2026-11-29. The author's first in-game look the same day: "amazing" for a first pass, with five notes, all built since (casing border round the half-height walls, connected textures inside the recess, clicking a door that stands outside its block, joining by door rules, shallower recess with guards shut by the doors). The second pass is **not seen in-game** |
| 2 | Copycat version of each; windowed doors (frame and glass) put on by right-clicking with a glass pane rather than as separate blocks; cable endpoints for cabinets | Built 2026-11-30 after the author approved stage 1 in-game ("looks amazing", and aiming at an edge to join and part is "perfect"); tests pass on both versions, also with Drive-By-Sable and Drive-By-Wire loaded; **not seen in-game** |
| 3 | Lock and key: a blank key is cut to a cabinet, copies by crafting, keyed-alike cabinets. Locked: breaks slowly like obsidian without the key, at normal speed with it | Built 2026-11-30 after the author's second in-game look at stage 2 ("looks and feel great"); game tests pass on both versions; **not seen in-game**. Claude's choices: how the key is used (click to fit, lock, unlock; sneak-click to take the lock out), no cutting a blank at a cabinet that has a lock, joined cabinets locking together, blast resistance, the lock plate, the key's icons and name. The author set the recipe (brass sheet over brass nugget) and added dyeable key rings, an idea from Coslevan's fork (dye to colour, water bucket or bottle to clean) |
| 4 | Key ring: holds many keys, sneak-use opens its inventory, **Curios slot** (the author: "absolutely should add that") | Built 2026-11-30; game tests pass on both versions, also with Curios loaded; **not seen in-game**. Claude's choices: nine slots, one key each; the ring works a lock with the key that fits but fits and removes none; worn in its Curios slot it opens locked cabinets on a plain click and leaves them locked; a vanilla chest-style window; icon and recipe (four iron nuggets) |
| 5 | Key switch component (added to this update by the author; the only lockable thing on ordinary consoles), doors and locks on contraptions, computer functions, API hook, Ponder, docs | Partly built 2026-11-30: the Key Switch part, `isOpen`/`isLocked` for computers, cabinets that open, shut, lock and unlock while riding a contraption (a locked one rides locked), API version 2 (`isCabinet`, `isOpen`, `isLocked`, `hasKey`), version 0.3.0; game tests pass on both versions, one on a real elevator; a Ponder scene for cabinets, locks and keys; then the Key Switch reworked to hold its key (sneak-click takes it out; costs a lever and a blank key) and a dressed copycat taking a click with a block as any click; **not seen in-game** |

- Joining (the author, 2026-11-29): above and below only with the same doors and swing; side by side only two single doors hinged on their outer sides. There must never be a door hanging in the air.
- Parting consoles by hand, every console type (the author's idea; they chose Claude's aim-at-the-edge version over stepping through combinations, 2026-11-29): a click with the casing the console already wears parts it from its neighbour at the nearest edge, and joins them again. Built; game test on both versions; **not seen in-game**.
- Every console stays in place when the block it was placed on is broken (the author, 2026-11-30; requested by players, and needed for locks to mean anything). Built; game test on both versions; **not seen in-game**.
- Rim walls stay 1 px; thinner walls only if that turns out to be a problem.
- The author asked for a toggle in the blueprint designer to highlight the outer pixels a cabinet can't take. Not needed as asked: parts were already kept to 1..15 px on every console, which is exactly the cabinet's recess. To be confirmed with the author.
- **Unlikely:** per-component locks (GH #3): the author doesn't like them.

### From the GitHub issues (2026-12-06, on `cabinets`, not seen in-game)

| Feature | Source | Notes |
|---|---|---|
| Floor Button numbers are the floors' own: 0 and negative floors, -64 to 64 | GH #14 | Create numbers a shaft from 0 at the lowest floor. Buttons from 0.2.9/0.2.10 load as one less. Floors named in letters need the floor selector. |
| Glowing labels | GH #11 | A Glow toggle in the designer; free. |
| Segmented displays: a two-digit Segmented Display for a signal and a Segmented Readout (2-6 digits) for a Display Link line, both colourable | Author, 2026-12-07 | Built on branch `more-parts`; unit tests cover the layout of digits. Tested in-game by the author, 2026-12-08. |
| Label backplate (thin border, corner rivets, any dye colour) and a three-way glow: off, text, text and plate | Author, 2026-12-07 | Same branch. Old labels load with their glow as "text". Tested in-game by the author, 2026-12-08. |
| Floor Gauge: a needle dial for elevators, lowest floor to highest, with a mark per floor | GH #18 (TheTubeTubing) | Built 2026-12-08 on branch `floor-gauge`. Works on a console riding the elevator, and on a placed console through a Display Link on one of the shaft's Elevator Contacts (the issue's follow-up comment). Game tests check both gauges at the bottom and top floor and that such a link names its shaft. Tested in-game by the author, 2026-12-08: "works and looks great". |
| Name tags write on readouts (Nixie Strip, Segmented Readout, Display Board rows), as on Create's own displays | Author, 2026-12-08 | A game test covers it on both versions. Placed consoles only. Tested in-game by the author, 2026-12-08. |
| Placard: a framed plate showing an item set in the designer | Author, 2026-12-07 | Same branch. A picture only: Create's "matching item gives a pulse" is not copied. Tested in-game by the author, 2026-12-08. |
| Computers: `console_changed` event, and names on components usable in place of an index | GH #15 | Built 2026-12-07 on branch `cc-names-and-events`; not tried from an in-game computer. |
| Invert on every control, lamp and needle or bar meter | Author, 2026-12-07 | An on/off switch beside Color. Left out: both nixie parts, Display Board, Label, Actor Switch, Floor Button, Floor Readout. Branch `invert-latch-lamp-modes`, not seen in-game. |
| Large Latching Button | Author, 2026-12-07 | 5×5. Same branch. |
| Lamps: solid, pulse or blink, with a slider for the time of one cycle | Author, 2026-12-07 | Same branch. |
| Seventeen more parts (with a T-Handle and a Bar-Handle Switch, the on/off form of the grip levers, asked for after the first look): Selector Switch, Rotary Switch (a knob with a pointer handle), Start-Stop Buttons, Rocker Switch, Knife Switch, Pull Handle, Emergency Stop, Momentary Toggle, Handwheel, Thumbwheel, T-Handle and Bar-Handle Lever, T-Handle and Bar-Handle Slider, Rotating Beacon | Author, 2026-12-07, from reference photos and a proposed list | Branch `more-parts`. Shapes are drawn from boxes by eye. The grip sliders are vertical only. After the author's first look in-game the same day: the Throttle Lever was removed as redundant, and the rotary selector, first built with a few numbered positions, became a second look for the knob. |
| Operate Console Part key, and left click to work parts as a client option | GH pull request 16 (Cookiefolf); the user asked for a key bind or config option | Built 2026-12-07 on branch `operate-part-key` in place of the pull request's always-on server setting. Both off by default. Not tried in-game. |
| French: the contributor's corrections | GH #4 | Merged, with the two shorter palette names. 62 newer lines still await their review. |
| Sneak-click to dye | GH #8 | Built earlier on this branch with casings and glass. |

Still open from the issues: redstone in and out through a console's sides (GH #10, a possible feature), an emergency-stop button and a multi-position rotary selector (GH #9, planned after cabinets), and from GH #3 `getKeyId()` and unlocking from a computer (not decided).

## Built for 0.2.8, awaiting the in-game check

Branch `blueprint-designer`. Unit tests and game tests pass on both versions; nothing has been seen in-game yet.

| Feature | Source | Notes |
|---|---|---|
| Material requirements coloured by what the player holds (red none, yellow some, green all) | GH #6 | Palette tooltips read have/need. |
| Blueprint shows the full material list, same colours | GH #6 | Hold Shift on the item, and in the blueprint designer's right column. |
| Blueprint as a free design planner | GH #7 | Use the blueprint in the air to draw on it for free; sneak-click a console to build. The author kept building over a console that has parts (charging the difference) rather than empty consoles only. An empty blueprint copies; a filled one never does. |
| Two-state blueprint icon | Author | Blank sheet when empty, a drawn console when it holds a design. |
| Copycat console: connected textures across joined consoles, textures laid as on the copied block, light from glowing blocks | Known limits in 0.2.7 | Light and the join rule are covered by game tests; the texture work can only be judged in-game. |
| Inverted lamps: lit without a signal, dimmer as it rises | Author | A toggle on Lamp and Big Lamp in the designer. |
| Dyeable face plate on every kind of console | Author, CF (verdis) | Right-click with a dye; gray dye is the standard plate. Faces in other materials (verdis suggested concrete) are not part of this. |

### Added on branch `dev-0.2.8` (2026-11-23), merged into `main` the same day after the author tested it

| Feature | Source | Notes |
|---|---|---|
| Designer that resource packs can restyle | CF (HappyMeek) and others | Window parts are textures, per casing theme; text and line colours are in `console_style.json`. See `docs/resource-packs.md`. |
| Part colours a pack can change (nixie glow, needles, markings, the outline) | Author | Same `console_style.json`. |
| Part sounds a pack can replace | Author | `create_controlling:part.*` sound events, with subtitles. |
| Designer fully translatable | GH #4 | The last hard-coded labels are lang keys. The French file from the issue is still not in the repo. |
| Config: sneak + wrench opens the designer | GH #6 | Server option `sneakWrenchOpensDesigner`; it replaces picking the console up. |
| Config: free components | Author | Server option `componentsCostMaterials`. |
| Config: designer 3D preview on/off, part sounds on/off | Author | Client options `designerPreview`, `partSounds`. |
| Labels shrink to fit their buttons; French translation shipped | GH #4 | Added on `main` after the merge. The French file predates 0.2.7: 36 lines (33 new since then, 3 that described the old blueprint) were translated by Claude and await the contributor's review. Two palette names are still cut short at the smallest size ("Bnd de tubes Nixie", "Panneau d'affichage"). Not seen in-game. |
| Add-on API, version 1 | Author | Components with cost, options and renderer; reading and working consoles. See `docs/api.md`. |

## Built for 0.2.9 (tag `v0.2.9`, 2026-11-28)

| Feature | Source | Notes |
|---|---|---|
| Consoles work on Create contraptions (elevators, trains and the rest) | The author, 2026-11-26 | On `main` since 2026-11-27 (built on branch `contraption-consoles`, as are the two rows below). Parts stay on their frequencies and can be clicked while assembled. The author tried clicks on an elevator on 2026-11-26: they work, and editing is rightly off. Readouts lost their Display Link text on assembly; fixed the same day, not yet seen. |
| Contraption consoles: part highlight, hold-and-drag and sneak-scroll | Follow-up to the contraption work | Stage 3, built 2026-11-26 on the same branch. Aiming follows the console where it is drawn, between ticks. Nothing of it has been seen in-game. |
| Contraption Controls as console parts: Actor Switch (with a frequency that holds the actors stopped), Floor Button, Floor Readout | The author, 2026-11-26 | Same branch. Researched from Create's source, proposed by Claude, approved by the author with the frequency added ("if it causes problems we can take it out"). The author tried them on 2026-11-27: the floor parts' function is "great" and so are the two palette pages. Reworked the same day at their request: the Actor Switch looks like Create's top plate (square button, red arrows) and takes its actor as an item in a designer slot; floor numbers are drawn like Create's, light or dark; Label is back on the first page. The rework has not been seen in-game. On 2026-11-27 the author said the rework looks and works great, and asked for one more thing, built the same day and not yet seen: with no actor selected, on an elevator, the Actor Switch is Create's floor selector (scrollable floor name, white for the current floor, orange for the others, press to go). |

## Built after the first `v0.2.9` tag, shipped in 0.2.9 (tag final 2026-11-29)

| Feature | Source | Notes |
|---|---|---|
| Pixel density ("mixels"), first step: Actor Switch and Display Board at one texel to the pixel | Players' comments that mixed pixel sizes look jarring; the author asked for a review on 2026-11-28 and chose the order | On `main` since 2026-11-29 (built on branch `pixel-density`). The author reviewed the nixie resizing in-game on 2026-11-29; the rest of this row was in the same dev client but has not been confirmed. The Actor Switch grew from 6×4 to 8×4 px (the author's pick from a preview): Create's own 2×4 arrows either side of a 4×4 button with a 1 px trim rim. The Display Board takes Create's flap texture texel for texel. Nixie, Nixie Strip and Floor Readout followed the same day at the author's request: tubes 2 px wide, 1 px apart (widths 5, 5 to 14, and 8). The author chose to leave buttons, toggles and the other parts as they are (preview of what whole pixels would mean for them in `curseforge/parts-density-preview.png`). In-world text stays as it is, as the accepted exception (the author, 2026-11-29). The plate and frame on a slope are tiled at one texel to the pixel instead of stretched (the author's pick, 2026-11-29, from `curseforge/plate-slope-preview.png`). Snapping the placement grid to 1 px is parked by the author until last. |
| Designer sliders: the front edge's height in the footer, and an analog part's Min and Max as one slider with two handles | The author, 2026-11-29: "sliders in place of some of the clicks", the two-way one "like in the create threshold switch gui" | On `main` since 2026-11-29 (built on branch `designer-sliders`). The author reviewed them in-game the same day: they "look great", and they like how Min and Max were done. Create 6's Threshold Switch has no slider any more (two number boxes); the two-way lane is from Create 0.5, and ours takes its idea (two bounds, the wheel steps them, the excluded part hatched) in the look of the designer's own angle slider. The other steppers (pulse, bar length, label width and size, tubes, board width, readout lines, floor) are unchanged: offered pulse length, bar length and label width as further sliders, the author chose to leave them (2026-11-29). |
| Actor Switch look: button rim follows the casing, arrows flush on the plate with nothing behind them, arrow colour by dye | The author, 2026-11-28 | On `main` since 2026-11-28 (built on branch `actor-switch-look`). The author saw it in-game the same day: "This look great". |

## Planned for the main mod

| Feature | Source | Notes |
|---|---|---|
| Goggles overlay redesign, with a per-console off switch | Earlier list, CF (glitchtechscience) | The overlay is switched off since 0.2.5. |
| Icon palette in the designer | Earlier list | Deferred from the 0.2.6 reskin. |
| Small animations (button press, lever swing) | Earlier list | Keep them simple. |
| Translations: finish `fr_fr`, more languages | GH #4 | The contributor reviewed everything up to 0.2.8 (merged 2026-12-06). The 62 lines added since need their review. The author speaks English and Spanish. |
| Component costs from data packs | Follow-up to the 0.2.8 config work | Today costs are fixed in code, with one switch to make everything free. |
| Replace the AI-made banner and logo | CF (user_dmeww750ra5gvaze) | Author said these two are still to be replaced. |

## Requested, not decided

| Feature | Source | Notes |
|---|---|---|
| Drive-By-Wire's Sable port | CF and YouTube (scaleshapes) | 0.2.7 supports Drive-By-Sable on 1.21.1; the original Drive-By-Wire (1.20.1, Valkyrien Skies) was built on 2026-11-29, see below. Its Sable port has no public source and is still not supported. The requester asked for both. |
| Trim chosen per component | Earlier note | Left out when trim started following the casing. |
| Stop marks for Min/Max on the analog lever | Earlier note | Knobs and sliders have them; the lever doesn't. |
| Ponder scene for the copycat console and for cables | Earlier note | Scenes don't mention either yet. |

## Add-on candidates (kept out of the main mod)

| Add-on | Contents | Source |
|---|---|---|
| Security (moved into the main mod for 0.3.0, see the top of this file) | Keys and locks (GH #3), wall cabinets (GH #5), key switch | GH #3, GH #5 |
| Extended components | A wide variety of extra switches, levers and so on. The add-on API (`docs/api.md`) is what these would build on. | Author's reply on GH #3 ("a lot of requests") |
| CC: Tweaked companion | Console parts specific to computers: monitors, keyboards and the like | Earlier decision (2026-11-18) |

## Parked until existing features are polished

- Power Grid-specific parts, including a "Grid Interface" block (wait for player demand)
- Factory Controller as a component; generating a console from a Factory Controller board (1.21.1 only, internal classes)
- Fabric port (confirm with the user before starting)

## Bug reports to follow up

| Report | Source | State |
|---|---|---|
| A wall-mounted console has the collision box of a floor one | CF (user_bugo5qd05h8cgfli) | Author asked for version, loader and mod list; no reply yet. Not reproduced. |
| Clicks land to the right of where the player is aiming | CF (same user) | Waiting for details. Possibly the Sable sub-level aiming bug below, if they were on an Aeronautics vehicle; worth asking. |
| On a Sable sub-level you have to aim slightly off a part before it highlights and reacts | The author, in-game, 2026-11-27 | Fixed 2026-11-27 (the eye was in world space and the hit in the sub-level's). The author tried it in-game on 2026-11-28: "works much better". On `main` since then. |
| On a Valkyrien Skies ship a console has no highlight and clicks land beside the part aimed at | The author, 2026-11-29 (asked for the Sable fix's counterpart) | Built 2026-11-29 on branch `valkyrien-skies` for 0.2.10 (see ARCHITECTURE "Ships"). A game test clicks a console on a real ship on 1.20.1; the author tried it in the dev client with Eureka the same day: "looks and feels great". |
| "Doesn't work on a server" | CF (noogieboogie12) | No details given; needs version, loader and what failed. |

## Still to verify

- Consoles on contraptions in-game: contraption types other than elevators and trains (the author has tried both; trains "worked great" on 2026-11-28)
- Valkyrien Skies ships (0.2.10, `runClient -Pships` on 1.20.1): the highlight on the aimed part, clicks, hold-and-drag, sneak-scroll and the clipboard, on a ship that is turned and one that is moving
- Drive-By-Wire in-game (`runClient -Pships` on 1.20.1): picking a control with the Wire and the channel it shows, scrolling through the controls, ending a wire on a lamp and removing it again, the seventh lamp being refused, the Wire Cutter
- Sable sub-levels: whether any offset is left after the aiming fix (the author said "much better", not perfect), and a console on a Create contraption that is itself on a sub-level
- The Actor Switch, Floor Button and Floor Readout in-game: their look, the designer's Actors and Floor steppers, a switch against real drills and doors (and train doors across carriages), a Redstone Link holding the actors off, an elevator with several named floors
- 0.2.6 CC changes and the designer reskin on 1.20.1; reskin themes other than brass
- Weathered Iron casing in-game; the seam-line fix on joined consoles
- Pixel-density pass: the Actor Switch at 8×4, the Display Board texel for texel, and the tiled plate on 30° and 45° consoles (joined ones too); the designer sliders on a blueprint and on 1.20.1
- Cabled consoles on a moving vehicle, including assembling one
- Compatibility with Power Grid and Factory Controller

## Done since the earlier list, or needing no work

- CC without frequencies (GH #1): shipped in 0.2.6. **The issue is still open and can be closed.**
- Joined consoles as one CC peripheral (CF, Bobster71): 0.2.6
- Camouflage (CF, verdis): Copycat Console, 0.2.7. The face plate part of that request is under "Planned".
- Drive-By-Sable cables (CF, scaleshapes): 0.2.7
- Original Drive-By-Wire wires on Valkyrien Skies ships, 1.20.1 (CF, scaleshapes; the author asked for it on 2026-11-29): 0.2.10 (the author tested it in the dev client on 2026-11-29). Six wired lamps or meters per console.
- Button and part sounds (CF): 0.2.6
- Hold-and-drag for knobs and sliders, optional dial window (CF, three users): 0.2.5
- Vertical bar meter, guarded switch z-fighting (CF, glitchtechscience): 0.2.5 / 0.2.6
- Tutorial video (CF, jaykayblazer): published, linked in the description
- "Make analog switches slide-based" (CF): already works by hold-and-drag; answered
- HBM compatibility question (CF): works through Redstone Links; answered
- Consoles inactive after reload (GH #2): caused by Create Connected 1.1.10, fixed in its 1.2.3; closed

## Declined

- Timed auto-close for the guarded switch (the author: needless complexity)
