# Blueprint files: design

Approved in conversation on 2026-12-22. Items marked **(call)** were settled while writing this up, not discussed.

## Why

Players ask how to move a Console Blueprint to another world. Today they can't in survival: the design lives only on the item, and Create's schematic tools should place consoles blank (from reading Create's code; not tested in game). Players should be able to keep designs outside a world, reuse them, and post them on Discord or CurseForge.

## Goals

- Save the design on a held blueprint as a named file, and load a file onto a held blueprint, from the blueprint designer.
- Work in survival and on servers. Loading is free, like drawing; building still charges for parts.
- One file works on Minecraft 1.20.1 and 1.21.1.

Not goals: text codes, an online library, thumbnails, deleting or renaming files in game, making Create schematics keep console designs.

It has failed if a shared file can crash a client or server, give free items, or silently lose parts.

## Approaches

1. **Files in a folder (picked).** Easy to name, keep and attach to a post; the receiver has to put the file in a folder.
2. **Text codes.** Quick for small designs, but large or painted ones may not fit in a Discord message, and there is no library.
3. **Both.** Most convenient, more interface to build and translate. Codes can be added later over the same file format.

## What the player sees

The blueprint designer's footer gains **Save** and **Load** beside **Clear**. They are not on a console's designer.

- **Save** (off while the drawing is blank) opens a small window with a name field. If the name is taken, the button turns into **Replace?** and needs a second click.
- **Load** opens a list of the folder's designs, by name, with part counts. Files that can't be read are listed greyed out. If the held blueprint has a drawing, the Load button turns into **Replace drawing?** and needs a second click.
- **Open Folder** in the load window opens the folder in the system's file browser. The list refreshes when the window is reopened, or with **Refresh** **(call)**.
- After loading, the player is back in the designer. If anything was left out, the side column says how many parts and items, until the next edit.

## Files

- Folder: `console_blueprints` in the game directory, made when first needed. Files end in `.nbt` **(call)**.
- Names: letters (any language), digits, spaces, `_`, `-`, at most 64 characters **(call)**. Names Windows reserves are refused.
- Content: gzipped NBT with `Format` (1) and `Layout`, the layout as `PanelLayout.save` writes it, less two things: `Paid`, and the parts' `Id`s (loading gives new ones).
- A file with a higher `Format` is refused with a message saying a newer version of the mod made it.
- Limits: 30,000 bytes on disk, so a file always fits in one packet, and 2 MiB unpacked **(call)**.

**Items** in frequencies, placards and filters are saved by ID only, in a form both Minecraft versions read: `{id, Count: 1b, count: 1}`. 1.20.1 reads `Count`, 1.21.1 reads `count`, and each ignores the other. Custom names, enchantments and other data on those items are lost.

## Loading safely

The client sends the file's bytes as one more blueprint edit. The server decodes and checks them itself; it trusts nothing the client worked out. Both sides run the same code, so the client can tell the player what will be left out.

- Left out and counted: parts of unknown type, parts that don't fit or overlap, parts over the server's limit, and items that don't exist here.
- Values are held to their limits by each part's own loading code. An Actor Switch filter that isn't an allowed item is cleared.
- Key switches get a new key cut.
- An unreadable or oversized file changes nothing.

## Corner consoles

This is built on `main`, which has no corners. Corner data is part of the layout, so files will carry it once `corner-consoles` merges. That merge must make the import's fit check use the part's side and the corner's drawn geometry. Loading a corner design in a version without corners is not supported.

## Left to the builder

Window sizes and exact placement, within the existing `ConsoleGui` look. French text is machine-written and needs the contributor's review, like the last batch.
