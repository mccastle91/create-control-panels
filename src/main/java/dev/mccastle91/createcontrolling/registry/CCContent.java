package dev.mccastle91.createcontrolling.registry;

import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.api.behaviour.interaction.MovingInteractionBehaviour;
import com.simibubi.create.api.behaviour.movement.MovementBehaviour;
import com.simibubi.create.api.registry.CreateRegistries;
import com.tterrag.registrate.Registrate;
import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.entry.ItemEntry;
import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.compat.create.ConsoleDisplayTarget;
import dev.mccastle91.createcontrolling.compat.create.CopycatConsoleBlock;
import dev.mccastle91.createcontrolling.compat.create.WrenchablePanelBlock;
import dev.mccastle91.createcontrolling.compat.create.contraption.ConsoleMovement;
import dev.mccastle91.createcontrolling.compat.create.contraption.ConsoleMovingInteraction;
//? if neoforge {
import dev.mccastle91.createcontrolling.compat.drivebysable.DriveBySableCompat;
//?}
import dev.mccastle91.createcontrolling.item.ConsoleBlockItem;
import dev.mccastle91.createcontrolling.item.PanelBlueprintItem;
import dev.mccastle91.createcontrolling.panel.CCTypes;
import dev.mccastle91.createcontrolling.panel.CabinetKind;
import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.CornerKind;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.CreatePanelBlockEntity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

import java.util.function.Supplier;

public final class CCContent {

    public static final Registrate REGISTRATE = Registrate.create(CreateControlling.MOD_ID);

    static {
        // Must precede item entries so they collect into our tab; the tab
        // icon defaults to the first registered item (the console).
        REGISTRATE.defaultCreativeTab("base", builder -> {
        }).register();
    }

    // With Drive-By-Sable installed (1.21.1) the consoles are built as its cable
    // endpoints (see compat/drivebysable), with Drive-By-Wire (1.20.1) as its wire
    // sources (see compat/drivebywire); their classes load in no other case

    private static WrenchablePanelBlock consoleBlock(BlockBehaviour.Properties properties) {
        return consoleBlock(properties, null);
    }

    private static CopycatConsoleBlock copycatConsoleBlock(BlockBehaviour.Properties properties) {
        return copycatConsoleBlock(properties, null);
    }

    /** @param cabinet the cabinet to build (cabinets are endpoints like any console), or null for a console */
    private static WrenchablePanelBlock consoleBlock(BlockBehaviour.Properties properties, CabinetKind cabinet) {
        //? if neoforge {
        if (net.neoforged.fml.ModList.get().isLoaded(DriveBySableCompat.MOD_ID))
            return DriveBySableCompat.consoleBlock(properties, cabinet);
        //?} else {
        /*if (net.minecraftforge.fml.ModList.get().isLoaded(dev.mccastle91.createcontrolling.compat.drivebywire.DriveByWireCompat.MOD_ID))
            return dev.mccastle91.createcontrolling.compat.drivebywire.DriveByWireCompat.consoleBlock(properties, cabinet);
        *///?}
        return new WrenchablePanelBlock(properties, cabinet);
    }

    private static CopycatConsoleBlock copycatConsoleBlock(BlockBehaviour.Properties properties, CabinetKind cabinet) {
        //? if neoforge {
        if (net.neoforged.fml.ModList.get().isLoaded(DriveBySableCompat.MOD_ID))
            return DriveBySableCompat.copycatConsoleBlock(properties, cabinet);
        //?} else {
        /*if (net.minecraftforge.fml.ModList.get().isLoaded(dev.mccastle91.createcontrolling.compat.drivebywire.DriveByWireCompat.MOD_ID))
            return dev.mccastle91.createcontrolling.compat.drivebywire.DriveByWireCompat.copycatConsoleBlock(properties, cabinet);
        *///?}
        return new CopycatConsoleBlock(properties, cabinet);
    }

    public static final BlockEntry<WrenchablePanelBlock> CONTROL_PANEL = REGISTRATE
            .block("control_panel", CCContent::consoleBlock)
            .properties(p -> p.mapColor(MapColor.STONE)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(ConsoleBlockItem::new).build()
            .register();

    /** A console that takes the look of a block applied to it; everything else is the same console. */
    public static final BlockEntry<CopycatConsoleBlock> COPYCAT_CONTROL_PANEL = REGISTRATE
            .block("copycat_control_panel", CCContent::copycatConsoleBlock)
            .properties(p -> p.mapColor(MapColor.GLOW_LICHEN)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(ConsoleBlockItem::new).build()
            .register();

    /**
     * A console half a block deep, like a vertical slab (see {@link ConsoleShape#depth()}):
     * a face 16 px wide and 8 px down, in the half of its block the player aimed at:
     * the back or front on a floor or ceiling, the top or bottom on a wall.
     */
    public static final BlockEntry<WrenchablePanelBlock> HALF_CONTROL_PANEL = REGISTRATE
            .block("half_control_panel", p -> consoleBlock(PanelBlock.asHalfPanel(p), null))
            .properties(p -> p.mapColor(MapColor.STONE)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(dev.mccastle91.createcontrolling.item.HalfConsoleItem::new)
            .build()
            .register();

    public static final BlockEntry<CopycatConsoleBlock> COPYCAT_HALF_CONTROL_PANEL = REGISTRATE
            .block("copycat_half_control_panel", p -> copycatConsoleBlock(PanelBlock.asHalfPanel(p), null))
            .properties(p -> p.mapColor(MapColor.GLOW_LICHEN)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(dev.mccastle91.createcontrolling.item.HalfConsoleItem::new)
            .build()
            .register();

    // --- Corner consoles: two faces meeting at a crease (see CornerGeometry) ---

    public static final BlockEntry<WrenchablePanelBlock> OUTER_CORNER_PANEL = REGISTRATE
            .block("outer_corner_panel", p -> consoleBlock(PanelBlock.asCorner(p, CornerKind.OUTER), null))
            .properties(p -> p.mapColor(MapColor.STONE)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(ConsoleBlockItem::new).build()
            .register();

    public static final BlockEntry<CopycatConsoleBlock> COPYCAT_OUTER_CORNER_PANEL = REGISTRATE
            .block("copycat_outer_corner_panel", p -> copycatConsoleBlock(PanelBlock.asCorner(p, CornerKind.OUTER), null))
            .properties(p -> p.mapColor(MapColor.GLOW_LICHEN)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(ConsoleBlockItem::new).build()
            .register();

    public static final BlockEntry<WrenchablePanelBlock> INNER_CORNER_PANEL = REGISTRATE
            .block("inner_corner_panel", p -> consoleBlock(PanelBlock.asCorner(p, CornerKind.INNER), null))
            .properties(p -> p.mapColor(MapColor.STONE)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(ConsoleBlockItem::new).build()
            .register();

    public static final BlockEntry<CopycatConsoleBlock> COPYCAT_INNER_CORNER_PANEL = REGISTRATE
            .block("copycat_inner_corner_panel", p -> copycatConsoleBlock(PanelBlock.asCorner(p, CornerKind.INNER), null))
            .properties(p -> p.mapColor(MapColor.GLOW_LICHEN)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(ConsoleBlockItem::new).build()
            .register();

    public static final BlockEntry<WrenchablePanelBlock> HALF_OUTER_CORNER_PANEL = REGISTRATE
            .block("half_outer_corner_panel", p -> consoleBlock(PanelBlock.asCorner(PanelBlock.asHalfPanel(p), CornerKind.OUTER), null))
            .properties(p -> p.mapColor(MapColor.STONE)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(dev.mccastle91.createcontrolling.item.HalfConsoleItem::new).build()
            .register();

    public static final BlockEntry<CopycatConsoleBlock> COPYCAT_HALF_OUTER_CORNER_PANEL = REGISTRATE
            .block("copycat_half_outer_corner_panel", p -> copycatConsoleBlock(PanelBlock.asCorner(PanelBlock.asHalfPanel(p), CornerKind.OUTER), null))
            .properties(p -> p.mapColor(MapColor.GLOW_LICHEN)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(dev.mccastle91.createcontrolling.item.HalfConsoleItem::new).build()
            .register();

    public static final BlockEntry<WrenchablePanelBlock> HALF_INNER_CORNER_PANEL = REGISTRATE
            .block("half_inner_corner_panel", p -> consoleBlock(PanelBlock.asCorner(PanelBlock.asHalfPanel(p), CornerKind.INNER), null))
            .properties(p -> p.mapColor(MapColor.STONE)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(dev.mccastle91.createcontrolling.item.HalfConsoleItem::new).build()
            .register();

    public static final BlockEntry<CopycatConsoleBlock> COPYCAT_HALF_INNER_CORNER_PANEL = REGISTRATE
            .block("copycat_half_inner_corner_panel", p -> copycatConsoleBlock(PanelBlock.asCorner(PanelBlock.asHalfPanel(p), CornerKind.INNER), null))
            .properties(p -> p.mapColor(MapColor.GLOW_LICHEN)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .item(dev.mccastle91.createcontrolling.item.HalfConsoleItem::new).build()
            .register();

    /** A console in a recess behind doors, half a block deep (see {@link CabinetKind}). */
    public static final BlockEntry<WrenchablePanelBlock> SURFACE_CABINET = REGISTRATE
            .block("surface_cabinet", p -> consoleBlock(p, CabinetKind.SURFACE))
            .properties(p -> p.mapColor(MapColor.STONE)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .simpleItem()
            .register();

    /** The same, a whole block deep: it sits in a wall with its doors flush with it. */
    public static final BlockEntry<WrenchablePanelBlock> EMBEDDED_CABINET = REGISTRATE
            .block("embedded_cabinet", p -> consoleBlock(p, CabinetKind.EMBEDDED))
            .properties(p -> p.mapColor(MapColor.STONE)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .simpleItem()
            .register();

    /** The cabinets as copycats: they take the look of a block applied to them, doors and all. */
    public static final BlockEntry<CopycatConsoleBlock> COPYCAT_SURFACE_CABINET = REGISTRATE
            .block("copycat_surface_cabinet", p -> copycatConsoleBlock(p, CabinetKind.SURFACE))
            .properties(p -> p.mapColor(MapColor.GLOW_LICHEN)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .simpleItem()
            .register();

    public static final BlockEntry<CopycatConsoleBlock> COPYCAT_EMBEDDED_CABINET = REGISTRATE
            .block("copycat_embedded_cabinet", p -> copycatConsoleBlock(p, CabinetKind.EMBEDDED))
            .properties(p -> p.mapColor(MapColor.GLOW_LICHEN)
                    .strength(1.5f)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion())
            .simpleItem()
            .register();

    public static final ItemEntry<PanelBlueprintItem> PANEL_BLUEPRINT = REGISTRATE
            .item("panel_blueprint", PanelBlueprintItem::new)
            .register();

    /** A cabinet's key (0.3.0): blank until it is cut to a lock. */
    public static final ItemEntry<dev.mccastle91.createcontrolling.item.KeyItem> KEY = REGISTRATE
            .item("key", dev.mccastle91.createcontrolling.item.KeyItem::new)
            .register();

    public static final Supplier<net.minecraft.world.item.crafting.RecipeSerializer<dev.mccastle91.createcontrolling.item.KeyCopyRecipe>> KEY_COPY =
            REGISTRATE.simple("key_copy", net.minecraft.core.registries.Registries.RECIPE_SERIALIZER,
                    () -> new net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<>(
                            dev.mccastle91.createcontrolling.item.KeyCopyRecipe::new));

    public static final Supplier<net.minecraft.world.item.crafting.RecipeSerializer<dev.mccastle91.createcontrolling.item.KeyDyeRecipe>> KEY_DYE =
            REGISTRATE.simple("key_dye", net.minecraft.core.registries.Registries.RECIPE_SERIALIZER,
                    () -> new net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer<>(
                            dev.mccastle91.createcontrolling.item.KeyDyeRecipe::new));

    //? if neoforge {
    /** Recipes' blank-console ingredient (see {@link dev.mccastle91.createcontrolling.recipe.BlankConsoleIngredient}); on Forge it is registered with CraftingHelper instead. */
    public static final Supplier<net.neoforged.neoforge.common.crafting.IngredientType<dev.mccastle91.createcontrolling.recipe.BlankConsoleIngredient>> BLANK_CONSOLE =
            REGISTRATE.simple("blank_console", net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.INGREDIENT_TYPES,
                    () -> new net.neoforged.neoforge.common.crafting.IngredientType<>(
                            dev.mccastle91.createcontrolling.recipe.BlankConsoleIngredient.CODEC,
                            dev.mccastle91.createcontrolling.recipe.BlankConsoleIngredient.STREAM_CODEC));
    //?}

    /** A ring of keys (0.3.0): see {@link dev.mccastle91.createcontrolling.item.KeyRingItem}. */
    public static final ItemEntry<dev.mccastle91.createcontrolling.item.KeyRingItem> KEY_RING = REGISTRATE
            .item("key_ring", dev.mccastle91.createcontrolling.item.KeyRingItem::new)
            .register();

    public static final com.tterrag.registrate.util.entry.MenuEntry<dev.mccastle91.createcontrolling.item.KeyRingMenu> KEY_RING_MENU = REGISTRATE
            .menu("key_ring", (type, id, inventory) -> new dev.mccastle91.createcontrolling.item.KeyRingMenu(type, id, inventory),
                    () -> dev.mccastle91.createcontrolling.client.KeyRingScreen::new)
            .register();

    public static final BlockEntityEntry<CreatePanelBlockEntity> CONTROL_PANEL_ENTITY = REGISTRATE
            .blockEntity("control_panel", CreatePanelBlockEntity::new)
            .validBlocks(CONTROL_PANEL, COPYCAT_CONTROL_PANEL, SURFACE_CABINET, EMBEDDED_CABINET,
                    COPYCAT_SURFACE_CABINET, COPYCAT_EMBEDDED_CABINET, HALF_CONTROL_PANEL, COPYCAT_HALF_CONTROL_PANEL,
                    OUTER_CORNER_PANEL, COPYCAT_OUTER_CORNER_PANEL, INNER_CORNER_PANEL, COPYCAT_INNER_CORNER_PANEL, HALF_OUTER_CORNER_PANEL, COPYCAT_HALF_OUTER_CORNER_PANEL, HALF_INNER_CORNER_PANEL, COPYCAT_HALF_INNER_CORNER_PANEL)
            .register();

    public static final Supplier<ConsoleDisplayTarget> CONSOLE_DISPLAY_TARGET = REGISTRATE
            .simple("console", CreateRegistries.DISPLAY_TARGET, ConsoleDisplayTarget::new);

    // One sound event per kind of part sound, so sounds.json (and any resource pack) decides what each is
    static {
        for (dev.mccastle91.createcontrolling.panel.element.PartSound.Kind kind
                : dev.mccastle91.createcontrolling.panel.element.PartSound.Kind.values())
            REGISTRATE.simple(kind.path(), net.minecraft.core.registries.Registries.SOUND_EVENT,
                    () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(kind.id()));
    }

    private CCContent() {
    }

    /** Every block that is a console, cabinets included. */
    public static java.util.List<dev.mccastle91.createcontrolling.panel.PanelBlock> consoles() {
        java.util.List<dev.mccastle91.createcontrolling.panel.PanelBlock> all = new java.util.ArrayList<>(java.util.List.of(
                CONTROL_PANEL.get(), COPYCAT_CONTROL_PANEL.get(), SURFACE_CABINET.get(),
                EMBEDDED_CABINET.get(), COPYCAT_SURFACE_CABINET.get(), COPYCAT_EMBEDDED_CABINET.get(),
                HALF_CONTROL_PANEL.get(), COPYCAT_HALF_CONTROL_PANEL.get()));
        all.addAll(corners());
        return java.util.List.copyOf(all);
    }

    /** The eight corner consoles: outer, inner, half outer, half inner, each followed by its copycat. */
    public static java.util.List<dev.mccastle91.createcontrolling.panel.PanelBlock> corners() {
        return java.util.List.of(OUTER_CORNER_PANEL.get(), COPYCAT_OUTER_CORNER_PANEL.get(),
                INNER_CORNER_PANEL.get(), COPYCAT_INNER_CORNER_PANEL.get(),
                HALF_OUTER_CORNER_PANEL.get(), COPYCAT_HALF_OUTER_CORNER_PANEL.get(),
                HALF_INNER_CORNER_PANEL.get(), COPYCAT_HALF_INNER_CORNER_PANEL.get());
    }

    /** Trigger registration (class init) and hand common code its type holders. */
    public static void register() {
        CCTypes.PANEL_BLOCK_ENTITY = CONTROL_PANEL_ENTITY::get;
    }

    /** Once registries are frozen: makes consoles something a Display Link can target... */
    public static void commonSetup() {
        for (net.minecraft.world.level.block.Block console : consoles())
            DisplayTarget.BY_BLOCK.register(console, CONSOLE_DISPLAY_TARGET.get());
        // ...and something that keeps working, and can be clicked, on a contraption
        ConsoleMovement movement = new ConsoleMovement();
        ConsoleMovingInteraction interaction = new ConsoleMovingInteraction();
        for (net.minecraft.world.level.block.Block console : consoles()) {
            MovementBehaviour.REGISTRY.register(console, movement);
            MovingInteractionBehaviour.REGISTRY.register(console, interaction);
        }
    }
}
