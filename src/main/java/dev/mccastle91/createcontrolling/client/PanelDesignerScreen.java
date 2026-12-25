package dev.mccastle91.createcontrolling.client;

import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.gui.AllIcons;
import dev.mccastle91.createcontrolling.item.PanelBlueprintItem;
import dev.mccastle91.createcontrolling.api.PartOption;
import dev.mccastle91.createcontrolling.api.client.ComponentRenderer;
import dev.mccastle91.createcontrolling.api.client.ConsoleClientApi;
import dev.mccastle91.createcontrolling.panel.BlueprintFile;
import dev.mccastle91.createcontrolling.panel.ComponentCosts;
import dev.mccastle91.createcontrolling.panel.ConsoleCasing;
import dev.mccastle91.createcontrolling.panel.CCTypes;
import dev.mccastle91.createcontrolling.panel.ConsoleOrientation;
import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.CornerGeometry;
import dev.mccastle91.createcontrolling.panel.CornerKey;
import dev.mccastle91.createcontrolling.panel.CornerKind;
import dev.mccastle91.createcontrolling.panel.CornerSize;
import dev.mccastle91.createcontrolling.panel.PanelFaceGeometry;
import dev.mccastle91.createcontrolling.panel.MaterialList;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.panel.PanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.FacePaint;
import dev.mccastle91.createcontrolling.panel.ConsoleReset;
import dev.mccastle91.createcontrolling.panel.PanelEditOps;
import dev.mccastle91.createcontrolling.panel.PanelLayout;
import dev.mccastle91.createcontrolling.panel.element.AnalogElement;
import dev.mccastle91.createcontrolling.panel.element.BarMeterElement;
import dev.mccastle91.createcontrolling.panel.element.ButtonElement;
import dev.mccastle91.createcontrolling.panel.element.ColorableElement;
import dev.mccastle91.createcontrolling.panel.element.CoveredSwitchElement;
import dev.mccastle91.createcontrolling.panel.element.DisplayBoardElement;
import dev.mccastle91.createcontrolling.panel.element.LabelElement;
import dev.mccastle91.createcontrolling.panel.element.LampElement;
import dev.mccastle91.createcontrolling.panel.element.LatchingButtonElement;
import dev.mccastle91.createcontrolling.panel.element.NixieStripElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElement;
import dev.mccastle91.createcontrolling.panel.element.PanelElementType;
import dev.mccastle91.createcontrolling.panel.element.PanelElements;
import dev.mccastle91.createcontrolling.panel.element.ReadoutElement;
import dev.mccastle91.createcontrolling.panel.element.ReceiverElement;
import dev.mccastle91.createcontrolling.panel.element.SwitchElement;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The Console Designer: arranges components on the 16×16 px face (0.5 px
 * snap), configures them, and shapes the console itself. All mutations go to
 * the server as edit ops; the screen renders whatever the client block entity
 * holds, so server echoes are the single source of truth.
 *
 * Layout: one window in the shape of Create's menus (see {@link ConsoleGui}),
 * coloured after the console's casing. Palette (with costs) on the left, the
 * face in the middle, the selection on the right; the console's own shape in
 * the footer bar, and the console itself beside the window where there is room.
 *
 * Opened on a Console Blueprint instead ({@link #PanelDesignerScreen(InteractionHand)})
 * it is the same screen with no console behind it: the design is read from
 * the held item, edits go to that item, nothing is paid for, and what belongs
 * to a console alone (its shape, its name, its copied block) is left out.
 */
public class PanelDesignerScreen extends Screen {

    /** Screen pixels per face pixel; a 0.5 px snap step is 5 screen pixels. */
    private static final int SCALE = 10;
    private static final int CANVAS = 16 * SCALE;
    private static final int COLUMN = 120;
    private static final int GAP = 8;
    /** Between the window's edge and what is in it. */
    private static final int PAD = 5;
    private static final int WINDOW_WIDTH = PAD + COLUMN + GAP + CANVAS + GAP + COLUMN + PAD;
    private static final int WINDOW_HEIGHT = ConsoleGui.TITLE_HEIGHT + PAD + CANVAS + PAD + ConsoleGui.FOOTER_HEIGHT;
    /** The console drawn beside the window: screen pixels to the block, and the room it needs. */
    private static final int PREVIEW_SCALE = 40;
    private static final int PREVIEW_ROOM = 72;

    /**
     * Frequency slot colours, from the two markers on Create's Redstone Link
     * texture: red for the first slot, blue for the second.
     */
    private static final StyleColor[] FREQ_COLORS = { StyleColor.FREQUENCY_1, StyleColor.FREQUENCY_2 };
    private static final StyleColor[] FREQ_COLORS_LIT = { StyleColor.FREQUENCY_1_LIT, StyleColor.FREQUENCY_2_LIT };

    /** The console being designed, or null when the screen is open on a blueprint. */
    private final BlockPos panelPos;
    /** The slot of the console being designed in its block (see {@link PanelBlockEntity#slot}). */
    private final int slot;
    /** For how many ticks that console has been gone. */
    private int gone;
    /** After this many the screen closes: when a block changes hands its data can come a moment after the block. */
    private static final int GONE_TICKS = 2;
    /** The hand holding the blueprint being drawn on, or null when the screen is open on a console. */
    private final InteractionHand blueprintHand;
    /** The blueprint's design, as last read off the held item (see {@link #tick}). */
    private PanelLayout blueprintLayout = new PanelLayout();
    private UUID selectedId;

    private int windowX;
    private int windowY;
    /** Whether the console itself is drawn to the right of the window. */
    private boolean previewShown;
    private int canvasX;
    private int canvasY;
    private int footerY;
    private int sideX;
    private int infoY;
    private int freqLabelY;
    private int freqSlotY;
    private int optionsY;
    private int lineRowY;
    /** Top of the typed-text field: a label's text, or the console's name. */
    private int fieldY;
    private int frontRowY;
    /** "Front", beside its slider in the footer, cut short if a translation is too long for the room. */
    private String frontCaption = "";
    /** The frequency chooser is open; the designer hides behind it. */
    private boolean choosing;
    /** An inventory item being dragged in the chooser towards a frequency slot. */
    private ItemStack carried = ItemStack.EMPTY;

    /** What the colour picker sets: a component's colour, a label's text or a label's backplate. */
    private enum ColorTarget { COMPONENT, TEXT, PLATE }

    /** The open colour picker's target, or null when it is closed. */
    private ColorTarget colorTarget;
    private int colorPickerX;
    private int colorPickerY;

    // Drag-to-move: the grab offset keeps the component under the cursor
    private UUID draggingId;
    private float dragOffsetX;
    private float dragOffsetY;
    private float previewX;
    private float previewY;
    private boolean dragMoved;
    private boolean dragOffFace;

    private static final int TILE_WIDTH = 54;
    private static final int TILE_HEIGHT = 36;
    private static final int TILE_PITCH = TILE_HEIGHT + 2;
    private static final int BAR_WIDTH = 6;
    private EditBox searchBox;
    private String searchText = "";
    private final List<PanelElementType<?>> shownTypes = new ArrayList<>();
    private final java.util.Map<PanelElementType<?>, PanelElement> samples = new java.util.HashMap<>();
    private final java.util.Map<PanelElementType<?>, PanelBlockEntity> showcases = new java.util.HashMap<>();
    private final java.util.Set<PanelElementType<?>> flatOnly = new java.util.HashSet<>();
    private int paletteX;
    private int listY;
    private int listHeight;
    private final ScrollBar paletteBar = new ScrollBar();
    @org.jetbrains.annotations.Nullable
    private PanelElementType<?> carriedType;
    private boolean carriedMoved;
    private double carriedFromX;
    private double carriedFromY;
    /** On a blueprint: wipes the drawing. Null on a console. */
    private Button clearButton;
    /** On a blueprint: saves the drawing as a file. Null on a console. */
    private Button saveButton;
    /** On a blueprint: what came of saving or loading a file, shown in place of the hint until the next edit. */
    @org.jetbrains.annotations.Nullable
    private Component fileNotice;
    private final List<Button> selectionOnly = new ArrayList<>();
    private final List<Button> colorOnly = new ArrayList<>();
    private final List<Button> pulseOnly = new ArrayList<>();
    private ThemedButton guardButton;
    /** Controls, lamps and meters: turned over, so that 15 is 0 and 0 is 15. */
    private ThemedToggle invertToggle;
    /** Which of the switch's two tooltips it wears: a control's, or a lamp's or meter's. */
    private Boolean invertTipForControl;
    /** Lamps: steady, pulsing or blinking, and how long one blink or pulse lasts. */
    private ThemedButton lampModeButton;
    private CycleSlider cycleSlider;
    /** Knobs, sliders and analog levers: the lowest and highest value, as the two handles of one slider. */
    private RangeSlider limitSlider;
    private int limitRowY;
    private final List<Button> labelOnly = new ArrayList<>();
    private final List<Button> barOnly = new ArrayList<>();
    /** A bar meter's "Fill from" button, in {@link #barOnly}; its text follows the selected meter. */
    private Button barFillButton;
    private final List<Button> readoutOnly = new ArrayList<>();
    private final List<Button> boardOnly = new ArrayList<>();
    private final List<Button> stripOnly = new ArrayList<>();
    private final List<Button> segmentOnly = new ArrayList<>();
    private EditBox labelTextBox;
    /** The console's own name, shown while no component is selected. */
    private EditBox nameBox;
    private final List<Button> nameOnly = new ArrayList<>();
    /**
     * A component's own name, for computers: at the foot of the selection
     * column, for every part a computer can work. It is sent on Enter, and
     * when the box is left or another part is selected.
     */
    private EditBox partNameBox;
    private int partNameY;
    /** The part whose name the box holds, or null while it holds none. */
    private UUID partNameFor;
    private boolean partNameWasFocused;
    /** Ticks for which the box keeps what was typed, while the server's answer to it is on its way. */
    private int partNameHold;
    private ThemedButton wrapButton;
    private ThemedButton glowButton;
    private ThemedButton plateButton;
    /** Small, beside the plate button: it shows the backplate's colour and opens the picker for it. */
    private ThemedButton plateColorButton;
    /** Set while the text box is filled from a label, which may hold more than now fits. */
    private boolean loadingLabelText;
    private AngleSlider angleSlider;
    private FrontSlider frontSlider;
    /** Wall consoles only: which edge stands out from the wall. */
    private Button slopeButton;
    /** A cabinet's footer: how it is shut, in place of the shape it doesn't have. */
    private Button doorButton;
    /** On a copycat console: hands the copied block back. Null on any other console. */
    private Button clearMaterialButton;
    /** With nothing selected: takes the console back to blank, on a Shift-click only (see {@link #pressReset}). */
    private ThemedButton resetButton;
    /** The last Reset press found too little room and asked for a second one. */
    private boolean resetArmed;
    /** The Reset button's tooltip as last set. */
    private Component resetShownTooltip;
    private boolean resetShownArmed;

    // --- Corners: the canvas shows one side's face at a time ------------------------
    /** The side of a corner being designed (0 on any other console). */
    private int side;
    /** In the footer, shown only on a corner (and a corner's blueprint): swaps the side. */
    private Button sideButton;
    /** The shape sliders' reachable ranges on a corner, and what they were worked out for. */
    private float[] angleRange, frontRange;
    private PanelLayout rangeLayout;
    private ConsoleShape rangeShape;

    // --- Paint mode: the face's drawing (see FacePaint) ----------------------------
    /** Whether the canvas paints instead of selecting and moving parts. */
    private boolean painting;
    /** The brush: a dye, or null for the eraser. */
    @org.jetbrains.annotations.Nullable
    private DyeColor brush = DyeColor.BLACK;
    /** With nothing selected it starts paint mode; while painting it ends it. */
    private ThemedButton paintButton;
    private ThemedButton eraserButton;
    private final List<Button> paintOnly = new ArrayList<>();
    private int paintSwatchY;
    /** The stroke being drawn: cells ({@code y * CELLS + x}) and whether it rubs out. */
    private final java.util.LinkedHashSet<Integer> stroke = new java.util.LinkedHashSet<>();
    private boolean strokeErases;
    private int strokeLastX = -1, strokeLastY = -1;
    /**
     * Strokes sent but perhaps not yet back from the server: drawn over the
     * face until then so the paint doesn't blink off on release.
     */
    private final List<SentStroke> sentStrokes = new ArrayList<>();

    private record SentStroke(int side, java.util.Set<Integer> cells, @org.jetbrains.annotations.Nullable DyeColor color, int[] ticksLeft) {
    }

    /** Room for the text between a row's - and + buttons. */
    private static final int STEPPER_ROOM = COLUMN - 2 - 2 * 16;

    private static final int OPTION_ROWS = 5;
    private final ScrollBar optionBar = new ScrollBar();
    private int optionStart;
    private final ChoiceList choiceList = new ChoiceList();
    private int optionSkip;
    @org.jetbrains.annotations.Nullable
    private UUID optionsFor;
    private final ThemedButton[] optionToggle = new ThemedButton[OPTION_ROWS];
    private final ThemedButton[] optionLess = new ThemedButton[OPTION_ROWS];
    private final ThemedButton[] optionMore = new ThemedButton[OPTION_ROWS];
    private int optionRowY;
    private EditBox optionTextBox;
    private ThemedButton optionTextApply;
    @org.jetbrains.annotations.Nullable
    private String optionTextKey;

    public PanelDesignerScreen(BlockPos panelPos, int slot) {
        super(Component.translatable("gui.create_controlling.designer"));
        this.panelPos = panelPos;
        this.slot = slot;
        this.blueprintHand = null;
    }

    /** The designer on the blueprint held in {@code hand}. */
    public PanelDesignerScreen(InteractionHand hand) {
        super(Component.translatable("gui.create_controlling.blueprint_designer"));
        this.panelPos = null;
        this.slot = 1;
        this.blueprintHand = hand;
    }

    private boolean onBlueprint() {
        return blueprintHand != null;
    }

    /** Reads the design off the held blueprint; false if that hand no longer holds one. */
    private boolean readBlueprint() {
        if (minecraft == null || minecraft.player == null)
            return false;
        ItemStack stack = minecraft.player.getItemInHand(blueprintHand);
        if (!(stack.getItem() instanceof PanelBlueprintItem))
            return false;
        blueprintLayout = PanelBlueprintItem.design(stack, minecraft.player.level().registryAccess());
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        // the server answers each edit with a new stack in the hand: the drawing is whatever it holds now
        if (onBlueprint() && !readBlueprint()) {
            onClose();
            return;
        }
        // taken out or broken by somebody: the next console to get its slot is not the one being designed
        if (!onBlueprint()) {
            gone = panel() == null ? gone + 1 : 0;
            if (gone > GONE_TICKS) {
                onClose();
                return;
            }
        }
        if (partNameHold > 0)
            partNameHold--;
        sentStrokes.removeIf(sent -> --sent.ticksLeft()[0] <= 0);
    }

    private PanelBlockEntity panel() {
        if (panelPos != null && minecraft != null && minecraft.level != null
                && minecraft.level.getBlockEntity(panelPos) instanceof PanelBlockEntity panel)
            return panel.piece(slot);
        return null;
    }

    private CasingTheme theme() {
        if (onBlueprint())
            return CasingTheme.BLUEPRINT;
        PanelBlockEntity panel = panel();
        return CasingTheme.of(panel == null ? ConsoleCasing.DEFAULT : panel.casing());
    }

    private ThemedButton button(Component text, Button.OnPress onPress, int x, int y, int width) {
        return addRenderableWidget(new ThemedButton(x, y, width, 14, text, onPress).themed(this::theme));
    }

    private PanelLayout layout() {
        if (onBlueprint())
            return blueprintLayout;
        PanelBlockEntity panel = panel();
        return panel == null ? null : panel.getLayout();
    }

    private PanelElement selected() {
        PanelLayout layout = layout();
        if (layout == null || selectedId == null)
            return null;
        return layout.elementById(selectedId).orElse(null);
    }

    private boolean isWall() {
        PanelBlockEntity panel = panel();
        return panel != null && panel.getBlockState().hasProperty(FaceAttachedHorizontalDirectionalBlock.FACE)
                && panel.getBlockState().getValue(FaceAttachedHorizontalDirectionalBlock.FACE) == AttachFace.WALL;
    }

    @Override
    protected void init() {
        choiceList.close();
        if (onBlueprint())
            readBlueprint();
        selectionOnly.clear();
        colorOnly.clear();
        pulseOnly.clear();
        labelOnly.clear();
        barOnly.clear();
        readoutOnly.clear();
        boardOnly.clear();
        stripOnly.clear();
        segmentOnly.clear();
        nameOnly.clear();
        paintOnly.clear();

        // the console is shown beside the window, which moves over to make room for it
        previewShown = !onBlueprint() && dev.mccastle91.createcontrolling.config.CCConfig.designerPreview
                && width - WINDOW_WIDTH >= PREVIEW_ROOM + 8;
        windowX = (width - WINDOW_WIDTH - (previewShown ? PREVIEW_ROOM : 0)) / 2;
        windowY = Math.max(2, (height - WINDOW_HEIGHT) / 2);
        paletteX = windowX + PAD;
        canvasX = paletteX + COLUMN + GAP;
        canvasY = windowY + ConsoleGui.TITLE_HEIGHT + PAD;
        sideX = canvasX + CANVAS + GAP;
        footerY = canvasY + CANVAS + PAD;

        searchBox = new EditBox(font, paletteX + 4, canvasY + 3, COLUMN - 2 - 8, 10,
                Component.translatable("gui.create_controlling.search"));
        searchBox.setBordered(false);
        searchBox.setMaxLength(32);
        searchBox.setHint(Component.translatable("gui.create_controlling.search").withStyle(s -> s.withItalic(true).withColor(0xD0D0D0)));
        searchBox.setValue(searchText);
        searchBox.setResponder(text -> {
            searchText = text;
            paletteBar.offset = 0;
            filterPalette();
        });
        addRenderableWidget(searchBox);
        listY = canvasY + 16;
        listHeight = CANVAS - 16;
        paletteBar.place(paletteX + COLUMN - 2 - BAR_WIDTH, listY, BAR_WIDTH, listHeight);
        filterPalette();

        // Console shape, in the footer: front height under the palette, angle under the face
        int shapeY = footerY + (ConsoleGui.FOOTER_HEIGHT - 14) / 2;
        frontRowY = shapeY;
        angleSlider = null;
        frontSlider = null;
        slopeButton = null;
        sideButton = null;
        doorButton = null;
        clearButton = null;
        saveButton = null;
        frontCaption = "";
        if (onBlueprint()) {
            // a drawing has no shape of its own: its footer wipes it, and keeps it in files, instead
            clearButton = button(Component.translatable("gui.create_controlling.blueprint_clear"), b -> sendClear(),
                    paletteX, shapeY, 58).tooltip(Component.translatable("gui.create_controlling.blueprint_clear.tooltip"));
            saveButton = button(Component.translatable("gui.create_controlling.blueprint_save"),
                    b -> minecraft.setScreen(new BlueprintSaveScreen(this, blueprintHand)), paletteX + 60, shapeY, 58)
                    .tooltip(Component.translatable("gui.create_controlling.blueprint_save.tooltip"));
            button(Component.translatable("gui.create_controlling.blueprint_load"),
                    b -> minecraft.setScreen(new BlueprintLoadScreen(this, blueprintHand)), canvasX, shapeY, 58)
                    .tooltip(Component.translatable("gui.create_controlling.blueprint_load.tooltip"));
        } else if (panel() != null && panel().cabinet() != null) {
            // a cabinet has no shape to set: its footer says how it is shut instead
            doorButton = button(Component.empty(), b -> sendDoors(), paletteX, shapeY, COLUMN - 2)
                    .tooltip(Component.translatable("gui.create_controlling.doors.tooltip"));
        } else {
            // the slider takes what its caption leaves of the column, and never less than FRONT_SLIDER_MIN
            String caption = Component.translatable("gui.create_controlling.front_edge").getString();
            int room = COLUMN - 2 - FRONT_SLIDER_MIN - FRONT_CAPTION_GAP;
            frontCaption = font.width(caption) <= room ? caption : ConsoleGui.cutToFit(font, caption, room);
            int captionWidth = font.width(frontCaption) + FRONT_CAPTION_GAP;
            frontSlider = addRenderableWidget(new FrontSlider(paletteX + captionWidth, shapeY, COLUMN - 2 - captionWidth, 14));
            angleSlider = addRenderableWidget(new AngleSlider(canvasX, shapeY, CANVAS, 14));
            // a wall console can raise either edge: one more button swaps which
            if (isWall())
                slopeButton = button(Component.empty(), b -> sendSlopeSwap(), sideX, shapeY, COLUMN - 2 - 24)
                        .tooltip(Component.translatable("gui.create_controlling.raised_edge.tooltip"));
        }
        // corners are floor and ceiling only, so the Side button never meets the wall's slope button;
        // a blueprint can take a corner's design later, so its button is always made and shown when it has one
        if (slopeButton == null && doorButton == null)
            sideButton = button(Component.empty(), b -> switchSide(), sideX, shapeY, COLUMN - 2 - 24);
        // edits apply as they are made, so the tick only closes, as on Create's menus
        addRenderableWidget(new ThemedButton(windowX + WINDOW_WIDTH - 6 - ThemedButton.ICON_SIZE,
                footerY + (ConsoleGui.FOOTER_HEIGHT - ThemedButton.ICON_SIZE) / 2, AllIcons.I_CONFIRM,
                Component.translatable("gui.create_controlling.done"), b -> onClose()));

        // Selection column: its name with the bin beside it, frequency, then its options
        int y = canvasY;
        infoY = y;
        selectionOnly.add(addRenderableWidget(new ThemedButton(sideX + COLUMN - 2 - ThemedButton.ICON_SIZE, y,
                AllIcons.I_TRASH, Component.translatable("gui.create_controlling.delete"), b -> sendDelete())));
        y += ThemedButton.ICON_SIZE + 2;
        freqLabelY = y;
        y += 11;
        freqSlotY = y;
        y += 18 + 4;
        optionsY = y;
        y += 11;

        colorOnly.add(button(Component.translatable("gui.create_controlling.color"), b -> openColorPicker(ColorTarget.COMPONENT, b), sideX, y, 58));
        guardButton = button(Component.empty(), b -> toggleGuardKeepsState(), sideX, y + 16, COLUMN - 2)
                .tooltip(Component.translatable("gui.create_controlling.guard.tooltip"));
        // beside Color, on the same row for every part that has it
        invertToggle = addRenderableWidget(new ThemedToggle(sideX + 60, y, 58,
                Component.translatable("gui.create_controlling.invert"), b -> toggleInverted()));
        invertToggle.themed(this::theme);
        invertTipForControl = null;
        lampModeButton = button(Component.empty(), b -> cycleLampMode(), sideX, y + 16, COLUMN - 2)
                .tooltip(Component.translatable("gui.create_controlling.lamp_mode.tooltip"));
        cycleSlider = addRenderableWidget(new CycleSlider(sideX, y + 32, COLUMN - 2, 14));
        limitRowY = y + 16;
        optionRowY = y;
        for (int i = 0; i < OPTION_ROWS; i++) {
            int row = i, rowY = optionRowY + i * 16;
            optionToggle[i] = button(Component.empty(), b -> sendPartOption(row, true), sideX, rowY, COLUMN - 2);
            optionLess[i] = button(Component.literal("-"), b -> sendPartOption(row, false), sideX, rowY, 14);
            optionMore[i] = button(Component.literal("+"), b -> sendPartOption(row, true), sideX + COLUMN - 16, rowY, 14);
        }
        optionTextBox = new EditBox(font, sideX + 4, optionRowY + 3, COLUMN - 2 - 8, 10, Component.empty());
        optionTextBox.setBordered(false);
        optionTextBox.visible = false;
        addRenderableWidget(optionTextBox);
        optionTextApply = button(Component.translatable("gui.create_controlling.apply"), b -> sendOptionText(),
                sideX, optionRowY + 16, COLUMN - 2);
        optionTextApply.visible = false;
        // the limits' caption takes the first row (see render), their slider the second
        limitSlider = addRenderableWidget(new RangeSlider(sideX, limitRowY + 16, AnalogElement.MAX_VALUE,
                Component.translatable("gui.create_controlling.limits.tooltip"), this::sendLimit)
                .themed(this::theme).heldWhen(() -> held(limitSlider)));
        pulseOnly.add(button(Component.translatable("gui.create_controlling.pulse_less"), b -> adjustPulse(-5), sideX, y + 16, 58));
        pulseOnly.add(button(Component.translatable("gui.create_controlling.pulse_more"), b -> adjustPulse(5), sideX + 60, y + 16, 58));
        barOnly.add(button(Component.translatable("gui.create_controlling.length_less"), b -> adjustBarLength(-1), sideX, y + 16, 58));
        barOnly.add(button(Component.translatable("gui.create_controlling.length_more"), b -> adjustBarLength(1), sideX + 60, y + 16, 58));
        barFillButton = button(Component.empty(), b -> toggleBarFill(), sideX, y + 32, COLUMN - 2)
                .tooltip(Component.translatable("gui.create_controlling.bar_fill.tooltip"));
        barOnly.add(barFillButton);

        // Readouts: which line each row shows, between its - and + buttons, then the size
        lineRowY = y;
        lineButtons(readoutOnly, 0, y);
        lineButtons(boardOnly, 1, y + 16);
        boardOnly.add(button(Component.translatable("gui.create_controlling.width_less"), b -> adjustReadoutSize(-1), sideX, y + 32, 58));
        boardOnly.add(button(Component.translatable("gui.create_controlling.width_more"), b -> adjustReadoutSize(1), sideX + 60, y + 32, 58));
        stripOnly.add(button(Component.translatable("gui.create_controlling.tubes_less"), b -> adjustReadoutSize(-1), sideX, y + 16, 58));
        stripOnly.add(button(Component.translatable("gui.create_controlling.tubes_more"), b -> adjustReadoutSize(1), sideX + 60, y + 16, 58));
        // a segmented readout's first row is its line, so its colour goes under its digits
        segmentOnly.add(button(Component.translatable("gui.create_controlling.digits_less"), b -> adjustReadoutSize(-1), sideX, y + 16, 58));
        segmentOnly.add(button(Component.translatable("gui.create_controlling.digits_more"), b -> adjustReadoutSize(1), sideX + 60, y + 16, 58));
        segmentOnly.add(button(Component.translatable("gui.create_controlling.color"), b -> openColorPicker(ColorTarget.COMPONENT, b), sideX, y + 32, 58));

        fieldY = y;
        labelTextBox = new EditBox(font, sideX + 4, y + 3, COLUMN - 2 - 8, 10, Component.empty());
        labelTextBox.setBordered(false);
        labelTextBox.setMaxLength(LabelElement.MAX_TEXT_LENGTH);
        // typing stops when the label is full; shortening is always allowed
        labelTextBox.setFilter(text -> loadingLabelText || text.length() < labelTextBox.getValue().length()
                || labelTextFits(text));
        // the box is new after a resize or a visit to another window: an empty one would wipe the label on Apply
        if (selected() instanceof LabelElement label)
            loadLabelText(label);
        addRenderableWidget(labelTextBox);
        labelOnly.add(button(Component.translatable("gui.create_controlling.apply"), b -> sendLabelText(), sideX, y + 16, 58));
        labelOnly.add(button(Component.translatable("gui.create_controlling.align"), b -> cycleAlignment(), sideX + 60, y + 16, 58));
        labelOnly.add(button(Component.translatable("gui.create_controlling.size_less"), b -> adjustScale(-1), sideX, y + 32, 58));
        labelOnly.add(button(Component.translatable("gui.create_controlling.size_more"), b -> adjustScale(1), sideX + 60, y + 32, 58));
        labelOnly.add(button(Component.translatable("gui.create_controlling.width_less"), b -> adjustLabelWidth(-1), sideX, y + 48, 58));
        labelOnly.add(button(Component.translatable("gui.create_controlling.width_more"), b -> adjustLabelWidth(1), sideX + 60, y + 48, 58));
        labelOnly.add(button(Component.translatable("gui.create_controlling.text_color"), b -> openColorPicker(ColorTarget.TEXT, b), sideX, y + 64, 58));
        wrapButton = button(Component.empty(), b -> toggleWrap(), sideX, y + 80, 58)
                .tooltip(Component.translatable("gui.create_controlling.wrap.tooltip"));
        labelOnly.add(wrapButton);
        plateButton = button(Component.translatable("gui.create_controlling.plate"), b -> togglePlate(), sideX + 60, y + 80, 40)
                .tooltip(Component.translatable("gui.create_controlling.plate.tooltip"));
        labelOnly.add(plateButton);
        plateColorButton = button(Component.empty(), b -> openColorPicker(ColorTarget.PLATE, b), sideX + 102, y + 80, 16)
                .tooltip(Component.translatable("gui.create_controlling.plate_color"));
        glowButton = button(Component.empty(), b -> toggleGlow(), sideX + 60, y + 64, 58)
                .tooltip(Component.translatable("gui.create_controlling.glow.tooltip"));
        labelOnly.add(glowButton);

        // Paint: with nothing selected, the column's last row starts it; while painting the same button ends it
        paintButton = button(Component.empty(), b -> setPainting(!painting), sideX, y + 80, COLUMN - 2);
        paintSwatchY = infoY + 14;
        int toolX = sideX + 4 * SWATCH_STEP + 4, toolWidth = COLUMN - 2 - (toolX - sideX);
        eraserButton = button(Component.translatable("gui.create_controlling.paint.eraser"), b -> brush = null,
                toolX, paintSwatchY, toolWidth).tooltip(Component.translatable("gui.create_controlling.paint.eraser.tooltip"));
        paintOnly.add(eraserButton);
        paintOnly.add(button(Component.translatable("gui.create_controlling.paint.clear"), b -> send(withSide(op(PanelEditOps.OP_CLEAR_PAINT))),
                toolX, paintSwatchY + 18, toolWidth).tooltip(Component.translatable("gui.create_controlling.paint.clear.tooltip")));

        // the last row of the column: the selected part's own name
        partNameY = y + 80;
        partNameBox = new EditBox(font, sideX + 4, partNameY + 3, COLUMN - 2 - 8, 10,
                Component.translatable("gui.create_controlling.part_name"));
        partNameBox.setBordered(false);
        partNameBox.setMaxLength(PanelElement.MAX_NAME_LENGTH);
        partNameBox.setHint(Component.translatable("gui.create_controlling.part_name").withStyle(ChatFormatting.DARK_GRAY));
        partNameBox.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                Component.translatable("gui.create_controlling.part_name.tooltip")));
        partNameFor = null;
        partNameWasFocused = false;
        addRenderableWidget(partNameBox);

        // With nothing selected, the same spot names the console itself; a drawing has no name
        nameBox = null;
        clearMaterialButton = null;
        resetButton = null;
        if (onBlueprint())
            return;
        nameBox = new EditBox(font, sideX + 4, y + 3, COLUMN - 2 - 8, 10, Component.translatable("gui.create_controlling.console_name"));
        nameBox.setBordered(false);
        nameBox.setMaxLength(PanelBlockEntity.MAX_NAME_LENGTH);
        PanelBlockEntity current = panel();
        if (current != null)
            nameBox.setValue(current.name());
        addRenderableWidget(nameBox);
        nameOnly.add(button(Component.translatable("gui.create_controlling.set_name"), b -> sendName(), sideX, y + 16, 58)
                .tooltip(Component.translatable("gui.create_controlling.set_name.tooltip")));
        // the row above Paint: back to blank, ready for a recipe
        resetArmed = false;
        resetShownArmed = false;
        resetShownTooltip = resetTooltip(current);
        resetButton = button(Component.translatable("gui.create_controlling.reset"), b -> pressReset(), sideX, y + 64, COLUMN - 2)
                .tooltip(resetShownTooltip);
        nameOnly.add(resetButton);
        // ...and, on a copycat console, takes the copied block off again
        if (current != null && current.casing() == ConsoleCasing.COPYCAT) {
            clearMaterialButton = button(Component.translatable("gui.create_controlling.clear_material"),
                    b -> send(op(PanelEditOps.OP_CLEAR_MATERIAL)), sideX + 60, y + 16, 58)
                    .tooltip(Component.translatable("gui.create_controlling.clear_material.tooltip"));
            nameOnly.add(clearMaterialButton);
        }
    }

    /**
     * Reset, on a Shift-click only so a stray click can't strip a console. When
     * the player's inventory can't take everything that comes back, the first
     * press only warns (the button asks to confirm) and a second one resets,
     * the rest dropping at the player's feet. A creative player gets nothing
     * back, so is never warned.
     */
    private void pressReset() {
        PanelBlockEntity panel = panel();
        if (!hasShiftDown() || panel == null || minecraft == null || minecraft.player == null)
            return;
        net.minecraft.world.entity.player.Player player = minecraft.player;
        if (!resetArmed && !player.getAbilities().instabuild && !ConsoleReset.fits(player.getInventory().items,
                ConsoleReset.returns(panel), ConsoleReset.needsCasing(panel) ? ConsoleReset.ANDESITE_CASING : null)) {
            resetArmed = true;
            return;
        }
        resetArmed = false;
        send(op(PanelEditOps.OP_RESET));
    }

    /** What Reset does in one line, and what to expect of it in bullets while Shift is held. */
    private Component resetTooltip(PanelBlockEntity panel) {
        if (resetArmed)
            return Component.translatable("gui.create_controlling.reset.confirm.tooltip");
        MutableComponent text = Component.translatable("gui.create_controlling.reset.tooltip");
        if (!hasShiftDown())
            return text;
        text.append("\n").append(Component.translatable("gui.create_controlling.reset.tooltip.removes").withStyle(ChatFormatting.GRAY));
        text.append("\n").append(Component.translatable("gui.create_controlling.reset.tooltip.returns").withStyle(ChatFormatting.GRAY));
        if (panel != null && ConsoleReset.needsCasing(panel))
            text.append("\n").append(Component.translatable("gui.create_controlling.reset.tooltip.casing").withStyle(ChatFormatting.GRAY));
        return text;
    }

    /** The footer's front-height slider: the least it is squeezed to by its caption, and the space between the two. */
    private static final int FRONT_SLIDER_MIN = 64;
    private static final int FRONT_CAPTION_GAP = 4;

    /**
     * Whether the mouse button that was pressed on {@code widget} is still
     * down. Asked of the screen, not noted by the widget on release: before
     * 1.20.2 a release off the widget is never passed to it.
     */
    private boolean held(AbstractWidget widget) {
        return widget != null && isDragging() && getFocused() == widget;
    }

    private void lineButtons(List<Button> group, int row, int y) {
        group.add(button(Component.literal("-"), b -> adjustLine(row, -1), sideX, y, 14));
        group.add(button(Component.literal("+"), b -> adjustLine(row, 1), sideX + COLUMN - 16, y, 14));
    }

    /**
     * A palette button's tooltip: the part's name, then each item it costs
     * as "have/need", red with none, yellow with some, green with enough.
     */
    private Component costTooltip(PanelElementType<?> type) {
        MutableComponent text = Component.translatable("gui.create_controlling.element." + type.langId()).copy();
        List<ComponentCosts.Cost> cost = ComponentCosts.costOf(type);
        text.append("\n").append(Component.translatable("gui.create_controlling.cost"));
        if (cost.isEmpty())
            text.append(" ").append(Component.translatable("gui.create_controlling.free"));
        for (ComponentCosts.Cost line : cost)
            text.append("\n  ").append(MaterialList.line(line, minecraft == null ? null : minecraft.player));
        if (onBlueprint())
            text.append("\n").append(Component.translatable("gui.create_controlling.cost_on_paste")
                    .withStyle(ChatFormatting.GRAY));
        return text;
    }

    private void filterPalette() {
        shownTypes.clear();
        String query = searchText.trim().toLowerCase(java.util.Locale.ROOT);
        for (PanelElementType<?> type : PanelElementType.all())
            if (query.isEmpty() || matches(type, query))
                shownTypes.add(type);
        int rows = (shownTypes.size() + 1) / 2;
        paletteBar.size(rows * TILE_PITCH - 2, listHeight);
    }

    private static boolean matches(PanelElementType<?> type, String query) {
        return Component.translatable("gui.create_controlling.add." + type.langId()).getString()
                .toLowerCase(java.util.Locale.ROOT).contains(query)
                || Component.translatable("gui.create_controlling.element." + type.langId()).getString()
                .toLowerCase(java.util.Locale.ROOT).contains(query);
    }

    private int tileX(int index) {
        return paletteX + (index % 2) * (TILE_WIDTH + 2);
    }

    private int tileY(int index) {
        return listY + (index / 2) * TILE_PITCH - Math.round(paletteBar.offset);
    }

    private int tileAt(double mouseX, double mouseY) {
        if (mouseY < listY || mouseY >= listY + listHeight)
            return -1;
        for (int i = 0; i < shownTypes.size(); i++) {
            int x = tileX(i), y = tileY(i);
            if (mouseX >= x && mouseX < x + TILE_WIDTH && mouseY >= y && mouseY < y + TILE_HEIGHT)
                return i;
        }
        return -1;
    }

    private void addFromPalette(PanelElementType<?> type) {
        // a board is nearly as wide as the face: it starts centred, with even margins
        float addX = type == PanelElements.DISPLAY_BOARD ? (PanelElement.FACE_SIZE - type.width()) / 2 : 6;
        sendAdd(type.id(), addX, 6);
        playClick();
    }

    private void playClick() {
        if (minecraft != null)
            minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                    net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1f));
    }

    private float[] dropSpot(PanelLayout layout, PanelElement sample, double mouseX, double mouseY) {
        return new float[] { sample.clampX(snap(faceX(mouseX) - sample.width() / 2)),
                layout.clampY(side(), sample, snap(faceY(mouseY) - sample.depth() / 2)) };
    }

    private void dropCarried(double mouseX, double mouseY) {
        PanelElement sample = samples.computeIfAbsent(carriedType, PanelDesignerScreen::sampleOf);
        PanelLayout layout = layout();
        if (sample == null || layout == null || !overFace(mouseX, mouseY))
            return;
        float[] spot = dropSpot(layout, sample, mouseX, mouseY);
        // shown red: the server would put it, and charge for it, at the first free spot instead
        if (!placeable(layout, sample, spot[0], spot[1]))
            return;
        sendAdd(carriedType.id(), spot[0], spot[1]);
        playClick();
    }

    private void renderCarried(GuiGraphics graphics, PanelBlockEntity panel, PanelLayout layout, int mouseX, int mouseY) {
        if (carriedType == null || !carriedMoved)
            return;
        PanelElement sample = samples.computeIfAbsent(carriedType, PanelDesignerScreen::sampleOf);
        if (sample != null && overFace(mouseX, mouseY)) {
            float[] spot = dropSpot(layout, sample, mouseX, mouseY);
            int x0 = canvasX + Math.round(spot[0] * SCALE), y0 = canvasY + Math.round(spot[1] * SCALE);
            int x1 = x0 + Math.round(sample.width() * SCALE), y1 = y0 + Math.round(sample.depth() * SCALE);
            boolean fits = placeable(layout, sample, spot[0], spot[1]);
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 300);
            drawFlatPart(graphics, sample, x0, y0, x1, y1);
            graphics.fill(x0, y0, x1, y1, (fits ? StyleColor.DRAG_VALID : StyleColor.DRAG_INVALID).argb());
            graphics.pose().popPose();
            return;
        }
        int x0 = mouseX - TILE_WIDTH / 2, y0 = mouseY - 11;
        if (flatOnly.contains(carriedType) || !drawShowcase(graphics, panel, carriedType, x0, y0, x0 + TILE_WIDTH, y0 + 22))
            if (sample != null)
                drawFlatPart(graphics, sample, mouseX - 8, mouseY - 8, mouseX + 8, mouseY + 8);
    }

    private void renderRemoving(GuiGraphics graphics, PanelLayout layout, int mouseX, int mouseY) {
        if (!dragOffFace || !dragMoved || draggingId == null)
            return;
        PanelElement element = layout.elementById(draggingId).orElse(null);
        if (element == null)
            return;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        int w = Math.round(element.width() * SCALE), d = Math.round(element.depth() * SCALE);
        int x0 = mouseX - Math.round(dragOffsetX * SCALE), y0 = mouseY - Math.round(dragOffsetY * SCALE);
        drawFlatPart(graphics, element, x0, y0, x0 + w, y0 + d);
        graphics.fill(x0, y0, x0 + w, y0 + d, StyleColor.DRAG_INVALID.argb());
        AllIcons.I_TRASH.render(graphics, mouseX + 6, mouseY - 22);
        graphics.pose().popPose();
        graphics.renderTooltip(font, Component.translatable("gui.create_controlling.drop_to_remove"), mouseX, mouseY + 12);
    }

    private void drawFlatPart(GuiGraphics graphics, PanelElement part, int x0, int y0, int x1, int y1) {
        try {
            if (part instanceof LabelElement label) {
                frame(graphics, x0, y0, x1, y1, StyleColor.LABEL_OUTLINE.argb());
                drawLabel(graphics, label, x0, y0, x1, y1);
            } else {
                graphics.fill(x0, y0, x1, y1, StyleColor.PART_OUTLINE.argb());
                graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, fillOf(part));
                drawGlyph(graphics, part, x0, y0, x1, y1);
            }
        } catch (RuntimeException e) {
        }
    }

    private void renderPalette(GuiGraphics graphics, PanelBlockEntity panel, CasingTheme theme, int mouseX, int mouseY) {
        int hovered = colorTarget == null && draggingId == null ? tileAt(mouseX, mouseY) : -1;
        graphics.enableScissor(paletteX, listY, paletteX + COLUMN - 2, listY + listHeight);
        for (int i = 0; i < shownTypes.size(); i++) {
            int x = tileX(i), y = tileY(i);
            if (y + TILE_HEIGHT <= listY || y >= listY + listHeight)
                continue;
            PanelElementType<?> type = shownTypes.get(i);
            ConsoleGui.button(graphics, theme, x, y, TILE_WIDTH, TILE_HEIGHT, i == hovered, false, true);
            drawSample(graphics, panel, type, x + 3, y + 3, x + TILE_WIDTH - 3, y + 24);
            ConsoleGui.centeredFitted(graphics, font, Component.translatable("gui.create_controlling.add." + type.langId()),
                    x + TILE_WIDTH / 2, y + 26, TILE_WIDTH - 4, StyleColor.BUTTON_TEXT.argb());
        }
        graphics.disableScissor();
        if (shownTypes.isEmpty())
            ConsoleGui.centeredFitted(graphics, font, Component.translatable("gui.create_controlling.search_none"),
                    paletteX + (COLUMN - 2) / 2, listY + 6, COLUMN - 4, StyleColor.TEXT_DIM.argb());
        paletteBar.draw(graphics, theme, mouseX, mouseY);
    }

    private void drawSample(GuiGraphics graphics, PanelBlockEntity panel, PanelElementType<?> type, int x0, int y0, int x1, int y1) {
        if (panel == null) {
            graphics.fill(x0, y0, x1, y1, StyleColor.BLUEPRINT_PAPER.argb());
        } else {
            graphics.enableScissor(x0, y0, x1, y1);
            graphics.blit(x0, y0 - (x1 - x0 - (y1 - y0)) / 2, 0, x1 - x0, x1 - x0, ComponentPainter.sprite(
                    dev.mccastle91.createcontrolling.client.model.ConsoleBakedModel.plateTexture(panel.plateColor())));
            graphics.disableScissor();
        }
        graphics.fill(x0, y0, x1, y0 + 1, StyleColor.FACE_SHADOW.argb());
        graphics.fill(x0, y0, x0 + 1, y1, StyleColor.FACE_SHADOW.argb());
        if (!flatOnly.contains(type) && drawShowcase(graphics, panel, type, x0, y0, x1, y1))
            return;
        PanelElement sample = samples.computeIfAbsent(type, PanelDesignerScreen::sampleOf);
        if (sample == null)
            return;
        float w = Math.max(1f, sample.width()), d = Math.max(1f, sample.depth());
        float k = Math.min(SCALE, Math.min((x1 - x0 - 4) / w, (y1 - y0 - 4) / d));
        int pw = Math.max(2, Math.round(w * k)), ph = Math.max(2, Math.round(d * k));
        int ex0 = (x0 + x1 - pw) / 2, ey0 = (y0 + y1 - ph) / 2;
        drawFlatPart(graphics, sample, ex0, ey0, ex0 + pw, ey0 + ph);
    }

    private boolean drawShowcase(GuiGraphics graphics, PanelBlockEntity panel, PanelElementType<?> type,
                                 int x0, int y0, int x1, int y1) {
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        com.mojang.blaze3d.vertex.PoseStack pose = graphics.pose();
        pose.pushPose();
        boolean clipped = false;
        try {
            PanelBlockEntity showcase = showcases.computeIfAbsent(type, PanelDesignerScreen::showcaseOf);
            if (showcase == null || showcase.getLayout().elements().isEmpty())
                throw new IllegalStateException("no showcase");
            ConsoleCasing casing = panel == null ? ConsoleCasing.DEFAULT : panel.casing();
            if (showcase.casing() != casing)
                showcase.setCasing(casing);
            PanelElement part = showcase.getLayout().elements().get(0);
            var renderer = minecraft.getBlockEntityRenderDispatcher().getRenderer(showcase);
            if (renderer == null)
                throw new IllegalStateException("no renderer");
            PanelFaceGeometry face = PanelFaceGeometry.of(showcase.getBlockState(), showcase.shape());
            float w = part.width(), d = part.depth(), h = Math.max(0.5f, part.height());
            float fit = Math.min((x1 - x0 - 6) / Math.max(w, 1f), (y1 - y0 - 4) / (Math.max(d, 1f) * 0.8f + h * 0.6f));
            float scale = Math.min(fit, 9f) * 16f;
            graphics.enableScissor(x0, y0, x1, y1);
            clipped = true;
            pose.translate((x0 + x1) / 2f, (y0 + y1) / 2f, 150);
            ClientCompat.mulPose(pose, new org.joml.Matrix4f().scaling(1f, -1f, 1f));
            pose.scale(scale, scale, scale);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-35f));
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-20f));
            net.minecraft.world.phys.Vec3 u = face.u(), v = face.v(), n = face.normal();
            pose.mulPose(new org.joml.Quaternionf().setFromNormalized(new org.joml.Matrix3f(
                    (float) u.x, (float) -v.x, (float) n.x,
                    (float) u.y, (float) -v.y, (float) n.y,
                    (float) u.z, (float) -v.z, (float) n.z)));
            net.minecraft.world.phys.Vec3 centre = face.point(part.x() + w / 2, part.y() + d / 2, h / 2);
            pose.translate(-centre.x, -centre.y, -centre.z);
            renderer.render(showcase, 0f, pose, graphics.bufferSource(),
                    net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
            graphics.flush();
            return true;
        } catch (RuntimeException e) {
            flatOnly.add(type);
            return false;
        } finally {
            pose.popPose();
            if (clipped)
                graphics.disableScissor();
        }
    }

    @org.jetbrains.annotations.Nullable
    private static PanelBlockEntity standFor(boolean half) {
        if (CCTypes.PANEL_BLOCK_ENTITY == null)
            return null;
        var block = half ? dev.mccastle91.createcontrolling.registry.CCContent.HALF_CONTROL_PANEL
                : dev.mccastle91.createcontrolling.registry.CCContent.CONTROL_PANEL;
        return stand(block.getDefaultState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR));
    }

    /** A corner console to draw a corner blueprint's parts on: of its kind and size, on the floor or ceiling it is for. */
    @org.jetbrains.annotations.Nullable
    private static PanelBlockEntity cornerStand(CornerKey corner) {
        if (CCTypes.PANEL_BLOCK_ENTITY == null)
            return null;
        boolean outer = corner.kind() == CornerKind.OUTER, half = corner.size() != CornerSize.FULL;
        var block = outer ? half ? dev.mccastle91.createcontrolling.registry.CCContent.HALF_OUTER_CORNER_PANEL
                : dev.mccastle91.createcontrolling.registry.CCContent.OUTER_CORNER_PANEL
                : half ? dev.mccastle91.createcontrolling.registry.CCContent.HALF_INNER_CORNER_PANEL
                : dev.mccastle91.createcontrolling.registry.CCContent.INNER_CORNER_PANEL;
        var state = block.getDefaultState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE,
                corner.ceiling() ? AttachFace.CEILING : AttachFace.FLOOR);
        return stand(half ? state.setValue(PanelBlock.SIZE, corner.size()) : state);
    }

    @org.jetbrains.annotations.Nullable
    private static PanelBlockEntity stand(net.minecraft.world.level.block.state.BlockState state) {
        PanelBlockEntity stand = CCTypes.PANEL_BLOCK_ENTITY.get().create(BlockPos.ZERO,
                state.setValue(FaceAttachedHorizontalDirectionalBlock.FACING, net.minecraft.core.Direction.NORTH));
        // never placed in it, but an add-on's renderer may ask its console for the level (its clock, say)
        if (stand != null)
            stand.setLevel(net.minecraft.client.Minecraft.getInstance().level);
        return stand;
    }

    @org.jetbrains.annotations.Nullable
    private static PanelBlockEntity showcaseOf(PanelElementType<?> type) {
        PanelElement part = sampleOf(type);
        PanelBlockEntity entity = part == null ? null : standFor(false);
        if (entity == null)
            return null;
        part.setPos(part.clampX((PanelElement.FACE_SIZE - part.width()) / 2), part.clampY((PanelElement.FACE_SIZE - part.depth()) / 2));
        entity.getLayout().addElement(part);
        return entity;
    }

    @org.jetbrains.annotations.Nullable
    private static PanelElement sampleOf(PanelElementType<?> type) {
        try {
            return type.create();
        } catch (RuntimeException e) {
            return null;
        }
    }

    // --- Edit ops ------------------------------------------------------------------

    private void send(CompoundTag op) {
        if (onBlueprint()) {
            fileNotice = null;
            if (CCClientHooks.SEND_BLUEPRINT_EDIT != null)
                CCClientHooks.SEND_BLUEPRINT_EDIT.accept(blueprintHand, op);
            return;
        }
        op.putInt(PanelEditOps.KEY_PIECE, slot);
        if (CCClientHooks.SEND_EDIT != null)
            CCClientHooks.SEND_EDIT.accept(panelPos, op);
    }

    private CompoundTag op(String kind) {
        CompoundTag tag = new CompoundTag();
        tag.putString(PanelEditOps.KEY_OP, kind);
        if (selectedId != null)
            tag.putUUID("Id", selectedId);
        return tag;
    }

    private void sendAdd(String typeId, float x, float y) {
        CompoundTag tag = new CompoundTag();
        tag.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_ADD);
        tag.putString("Type", typeId);
        tag.putFloat("X", x);
        tag.putFloat("Y", y);
        send(withSide(tag));
    }

    /** Puts the side being designed on an add, paint or clear_paint op; only a corner's ops carry one. */
    private CompoundTag withSide(CompoundTag tag) {
        PanelLayout layout = layout();
        if (layout != null && layout.sides() > 1)
            tag.putInt(PanelEditOps.KEY_SIDE, side());
        return tag;
    }

    // --- Corners -------------------------------------------------------------------

    /**
     * The corner being designed, at the console's shape, or null if it is not
     * a corner. A blueprint has a corner's kind, size and floor or ceiling but
     * no shape: its crease is drawn, and kept to on the server, as on such a
     * corner at the default slope ({@link CornerGeometry#drawn}).
     */
    @org.jetbrains.annotations.Nullable
    private CornerGeometry corner() {
        PanelBlockEntity panel = panel();
        if (panel != null)
            return PanelBlock.corner(panel.getBlockState(), panel.shape());
        PanelLayout layout = onBlueprint() ? layout() : null;
        CornerKey key = layout == null ? null : layout.corner();
        return key == null ? null : CornerGeometry.drawn(key);
    }

    /** The side shown on the canvas: back to 0 if the layout has no such side. */
    private int side() {
        PanelLayout layout = layout();
        return layout != null && layout.hasSide(side) ? side : 0;
    }

    /** How far down the side shown runs, px. */
    private float depth(PanelLayout layout) {
        return layout.faceDepth(side());
    }

    /** The crease on the side shown (see {@link CornerGeometry#creaseLine}), or null off a corner. */
    @org.jetbrains.annotations.Nullable
    private float[] crease() {
        CornerGeometry corner = corner();
        return corner == null ? null : corner.creaseLine(side());
    }

    /** Swaps the side shown; a selection, drag or stroke on the old side is let go. */
    private void switchSide() {
        side = 1 - side();
        setPainting(painting);
    }

    /** "Side: Left" or "Side: Right", as seen standing at the corner's front point. */
    private Component sideName() {
        CornerGeometry corner = corner();
        PanelBlockEntity panel = panel();
        // a blueprint has no block: its sides are named as on a corner facing north, on the floor or ceiling it was drawn for
        PanelLayout layout = layout();
        boolean ceiling = layout != null && layout.corner() != null && layout.corner().ceiling();
        ConsoleOrientation orientation = panel != null ? ConsoleOrientation.of(panel.getBlockState())
                : ConsoleOrientation.of(ceiling ? AttachFace.CEILING : AttachFace.FLOOR, net.minecraft.core.Direction.NORTH);
        boolean left = corner != null && corner.leftSide(orientation) == side();
        return Component.translatable("gui.create_controlling.side",
                Component.translatable(left ? "gui.create_controlling.side.left" : "gui.create_controlling.side.right"));
    }

    /** The topmost part on the side shown covering the point. */
    @org.jetbrains.annotations.Nullable
    private PanelElement elementAt(PanelLayout layout, float x, float y) {
        List<PanelElement> elements = layout.elements();
        for (int i = elements.size() - 1; i >= 0; i--)
            if (elements.get(i).side() == side() && elements.get(i).contains(x, y))
                return elements.get(i);
        return null;
    }

    /**
     * Whether {@code element} may be moved to ({@code x}, {@code y}) on the side
     * shown, as the console will judge it. A blueprint's layout read off the
     * item has the crease as drawn (see {@link PanelBlueprintItem#design}); one
     * with no geometry is held to that crease here as well.
     */
    private boolean placeable(PanelLayout layout, PanelElement element, float x, float y) {
        if (!layout.isAreaFree(side(), x, y, element.width(), element.depth(), element.reach(), element.id(),
                element instanceof LabelElement))
            return false;
        CornerGeometry corner = layout.cornerGeometry() == null ? corner() : null;
        return corner == null || corner.boxClear(side(), x, y, element.width(), element.depth(), element.reach());
    }

    /**
     * How far the angle (index 0) and the front (index 1) can go on a corner
     * before a part would cut into the crease: {lowest, highest} each, from
     * {@link PanelLayout#limitAngle}/{@link PanelLayout#limitFront}; null off
     * a corner. Worked out again only when the layout or the shape changes.
     */
    @org.jetbrains.annotations.Nullable
    private float[][] shapeRanges() {
        PanelBlockEntity panel = panel();
        CornerGeometry corner = panel == null ? null : corner();
        if (corner == null)
            return null;
        PanelLayout layout = panel.getLayout();
        ConsoleShape shape = panel.shape();
        if (layout != rangeLayout || !shape.equals(rangeShape) || angleRange == null) {
            rangeLayout = layout;
            rangeShape = shape;
            angleRange = new float[] {
                    PanelLayout.limitAngle(layout, corner.kind(), corner.size(), corner.turned(), shape, 0f),
                    PanelLayout.limitAngle(layout, corner.kind(), corner.size(), corner.turned(), shape, ConsoleShape.MAX_ANGLE) };
            frontRange = new float[] {
                    PanelLayout.limitFront(layout, corner.kind(), corner.size(), corner.turned(), shape, 0f),
                    PanelLayout.limitFront(layout, corner.kind(), corner.size(), corner.turned(), shape, ConsoleShape.BLOCK_PX) };
        }
        return new float[][] { angleRange, frontRange };
    }

    /**
     * Fills a convex polygon (design px, as {@link FacePaint#clip} gives) on
     * the canvas, one screen column at a time: what the world draws as one
     * quad, the designer draws as the columns its pixels fall in.
     */
    private void fillPolygon(GuiGraphics graphics, float[][] polygon, int argb) {
        if (polygon.length < 3)
            return;
        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        for (float[] p : polygon) {
            minX = Math.min(minX, p[0]);
            maxX = Math.max(maxX, p[0]);
        }
        for (int sx = (int) Math.floor(minX * SCALE); sx < (int) Math.ceil(maxX * SCALE); sx++) {
            float x = (sx + 0.5f) / SCALE;
            float top = Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
            for (int i = 0; i < polygon.length; i++) {
                float[] a = polygon[i], b = polygon[(i + 1) % polygon.length];
                if ((a[0] - x) * (b[0] - x) > 0 || a[0] == b[0])
                    continue;
                float y = a[1] + (x - a[0]) / (b[0] - a[0]) * (b[1] - a[1]);
                top = Math.min(top, y);
                bottom = Math.max(bottom, y);
            }
            int sy0 = Math.round(top * SCALE), sy1 = Math.round(bottom * SCALE);
            if (sy1 > sy0)
                graphics.fill(canvasX + sx, canvasY + sy0, canvasX + sx + 1, canvasY + sy1, argb);
        }
    }

    /** On a corner: the other side's half of the face shaded, and the crease drawn along its edge. */
    private void renderCrease(GuiGraphics graphics, PanelLayout layout) {
        float[] crease = crease();
        if (crease == null)
            return;
        float depth = depth(layout);
        float[] beyond = { -crease[0], -crease[1], -crease[2] };
        fillPolygon(graphics, FacePaint.clip(beyond, 0, 0, PanelElement.FACE_SIZE, depth), StyleColor.CREASE_BEYOND.argb());
        // the line, a screen pixel wide, stepping along whichever way it runs the longer
        int color = StyleColor.CREASE.argb();
        boolean steep = Math.abs(crease[1]) < Math.abs(crease[0]);
        int length = Math.round((steep ? depth : PanelElement.FACE_SIZE) * SCALE);
        for (int i = 0; i < length; i++) {
            float t = (i + 0.5f) / SCALE;
            float other = steep ? -(crease[1] * t + crease[2]) / crease[0] : -(crease[0] * t + crease[2]) / crease[1];
            int s = (int) Math.floor(other * SCALE);
            int sx = steep ? s : i, sy = steep ? i : s;
            if (sx >= 0 && sx < CANVAS && sy >= 0 && sy < Math.round(depth * SCALE))
                graphics.fill(canvasX + sx, canvasY + sy, canvasX + sx + 1, canvasY + sy + 1, color);
        }
    }

    private void sendMove(float x, float y) {
        CompoundTag tag = op(PanelEditOps.OP_MOVE);
        tag.putFloat("X", x);
        tag.putFloat("Y", y);
        send(tag);
    }

    private void sendDelete() {
        if (selected() == null)
            return;
        send(op(PanelEditOps.OP_DELETE));
        selectedId = null;
    }

    /** A blueprint only: wipes the drawing. */
    private void sendClear() {
        CompoundTag tag = new CompoundTag();
        tag.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_CLEAR);
        send(tag);
        selectedId = null;
    }

    /** A blueprint only: says what came of saving or loading a file, in the column shown while nothing is selected. */
    void notice(Component notice) {
        setPainting(false); // which also selects nothing
        fileNotice = notice;
    }

    /** A blueprint only: puts a file's design on it. {@code preview} is what this client makes of the same file. */
    void loadFile(byte[] file, BlueprintFile.Loaded preview) {
        CompoundTag tag = new CompoundTag();
        tag.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_LOAD);
        tag.putByteArray(PanelEditOps.KEY_FILE, file);
        send(tag);
        selectedId = null;
        if (preview.partsLeftOut() > 0 || preview.itemsLeftOut() > 0)
            notice(Component.translatable("gui.create_controlling.blueprint_file.left_out",
                    preview.partsLeftOut(), preview.itemsLeftOut()));
    }

    private void sendShape(float angle, float front, boolean reversed) {
        CompoundTag tag = new CompoundTag();
        tag.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_SHAPE);
        tag.putFloat("Angle", angle);
        tag.putFloat("Front", front);
        tag.putBoolean("Reversed", reversed);
        send(tag);
    }

    /** Steps a cabinet to the next way of shutting it. */
    private void sendDoors() {
        PanelBlockEntity panel = panel();
        if (panel == null)
            return;
        CompoundTag tag = new CompoundTag();
        tag.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_DOORS);
        tag.putString("Style", panel.doorStyle().next().id());
        send(tag);
    }

    private void sendName() {
        CompoundTag tag = new CompoundTag();
        tag.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_NAME);
        tag.putString("Name", nameBox.getValue());
        send(tag);
    }

    /** Swaps a wall console's raised edge; a flat one tips to the first preset that way. */
    private void sendSlopeSwap() {
        PanelBlockEntity panel = panel();
        if (panel == null)
            return;
        ConsoleShape shape = panel.shape();
        float angle = shape.isFlat() ? ConsoleShape.PRESETS[1] : shape.angle();
        sendShape(angle, shape.frontHeight(), shape.isFlat() ? !wallReversed(panel) : !shape.reversed());
    }

    /**
     * The raised edge a wall console's next shape keeps. A flat face has none,
     * so the swap button remembers the last one asked for until it tips.
     */
    private boolean wallReversed(PanelBlockEntity panel) {
        if (!panel.shape().isFlat())
            flatWallReversed = panel.shape().reversed();
        return flatWallReversed;
    }

    private boolean flatWallReversed;

    /**
     * Frequencies are identities, not inventory — the picked item is cloned,
     * nothing is consumed, so no container menu is needed.
     */
    private void sendFrequency(int slot, ItemStack stack) {
        if (selected() == null || minecraft == null || minecraft.player == null)
            return;
        if (!slotTakes(selected(), slot, stack))
            return;
        CompoundTag tag = op(PanelEditOps.OP_SET_FREQUENCY);
        tag.putInt("Slot", slot);
        if (!stack.isEmpty())
            tag.put("Item", McCompat.saveStack(stack.copyWithCount(1), minecraft.player.level().registryAccess()));
        send(tag);
    }

    // --- JEI (compat/jei calls these; the screen itself never touches JEI) -----

    /**
     * What the screen occupies, so JEI's overlay keeps clear of it: the whole
     * designer, or only the chooser while it is open. The designer hides then,
     * which leaves JEI room for its item list at any GUI scale.
     */
    public Rect2i guiArea() {
        if (choosing)
            return new Rect2i(chooserX(), chooserY(), CHOOSER_WIDTH, CHOOSER_HEIGHT);
        return new Rect2i(windowX, windowY, WINDOW_WIDTH + (previewShown ? PREVIEW_ROOM : 0), WINDOW_HEIGHT);
    }

    /**
     * Where an item dragged from JEI sets frequency slot 0 or 1, or null: the
     * slot in the chooser while it is open, else the slot in the designer.
     */
    public Rect2i frequencyDropArea(int slot) {
        PanelElement element = selected();
        if (element == null || !hasSlots(element) || slot < firstSlot(element) || slot >= slotCount(element))
            return null;
        if (choosing)
            return new Rect2i(chooserSlotX(slot), chooserY() + CHOOSER_SLOTS_Y, 18, 18);
        return new Rect2i(sideSlotX(slot), freqSlotY, 18, 18);
    }

    /** Sets a frequency slot from an item dragged in from JEI. */
    public void dropFrequency(int slot, ItemStack stack) {
        sendFrequency(slot, stack);
    }

    private void sendOption(String key, java.util.function.Consumer<CompoundTag> valueWriter) {
        if (selected() == null)
            return;
        CompoundTag tag = op(PanelEditOps.OP_SET_OPTION);
        tag.putString("Key", key);
        valueWriter.accept(tag);
        send(tag);
    }

    private static int[] optionRows(List<PartOption> options, int start, int skip) {
        int[] rows = new int[OPTION_ROWS];
        java.util.Arrays.fill(rows, -1);
        int row = skip;
        for (int i = Math.max(0, start); i < options.size() && row < OPTION_ROWS; i++) {
            if (row + options.get(i).rows() > OPTION_ROWS)
                break;
            rows[row] = i;
            row += options.get(i).rows();
        }
        return rows;
    }

    private static int lastOptionStart(List<PartOption> options, int view) {
        int rows = 0;
        for (int i = options.size() - 1; i >= 0; i--) {
            rows += options.get(i).rows();
            if (rows > view)
                return Math.min(i + 1, options.size() - 1);
        }
        return 0;
    }

    private static int rowsBeforeOptions(PanelElement element) {
        if (element instanceof LabelElement)
            return OPTION_ROWS;
        if (element instanceof ReadoutElement) {
            if (element instanceof DisplayBoardElement
                    || element instanceof dev.mccastle91.createcontrolling.panel.element.SegmentReadoutElement)
                return 3;
            return element instanceof NixieStripElement ? 2 : 1;
        }
        if (element instanceof AnalogElement || element instanceof BarMeterElement)
            return 3;
        if (element instanceof LampElement lamp && lamp.hasModes())
            return lamp.usesCycle() ? 3 : 2;
        if (element instanceof ButtonElement || element instanceof CoveredSwitchElement)
            return 2;
        return element instanceof ColorableElement || element.invertible() ? 1 : 0;
    }

    /** A click on one of the rows a part's own options fill: flips a toggle, or steps a stepper down or up. */
    private void sendPartOption(int row, boolean up) {
        PanelElement element = selected();
        if (element == null)
            return;
        List<PartOption> options = element.options();
        int index = row < OPTION_ROWS ? optionRows(options, optionStart, optionSkip)[row] : -1;
        if (index < 0)
            return;
        PartOption option = options.get(index);
        if (option.kind() == PartOption.Kind.PICTURE || option.kind() == PartOption.Kind.SOUND) {
            List<String> ids = new ArrayList<>();
            if (option.allowsNone())
                ids.add("");
            ids.addAll(option.kind() == PartOption.Kind.PICTURE
                    ? MediaLibrary.pictures(option.source()) : MediaLibrary.sounds(option.source()));
            if (!ids.isEmpty()) {
                String id = dev.mccastle91.createcontrolling.api.PackMedia.step(ids, option.text(), up);
                sendOption(option.key(), tag -> tag.putString("Value", id));
            }
            return;
        }
        if (option.kind() == PartOption.Kind.CHOICE) {
            int top = optionRowY + row * 16;
            if (!option.choices().isEmpty())
                choiceList.open(option, sideX, top, top + 14, optionWidth(), height);
            return;
        }
        if (option.kind() == PartOption.Kind.TEXT)
            return;
        int next = option.next(up);
        if (next != option.value())
            sendOption(option.key(), tag -> tag.putInt("Value", next));
    }

    private void clickChoice(double mouseX, double mouseY) {
        if (choiceList.pressBar(mouseX, mouseY))
            return;
        int choice = choiceList.choiceAt(mouseX, mouseY);
        String key = choiceList.key();
        choiceList.close();
        if (choice < 0)
            return;
        sendOption(key, tag -> tag.putInt("Value", choice));
        playClick();
    }

    private void sendOptionText() {
        if (optionTextKey == null || optionTextBox == null || selected() == null)
            return;
        String key = optionTextKey, text = optionTextBox.getValue();
        sendOption(key, tag -> tag.putString("Value", text));
        optionTextBox.setFocused(false);
    }

    /** Sends what the name box holds as the name of the part it was filled from, if that differs. */
    private void commitPartName() {
        PanelLayout layout = layout();
        if (partNameBox == null || partNameFor == null || layout == null)
            return;
        PanelElement element = layout.elementById(partNameFor).orElse(null);
        if (element == null || !element.nameable()
                || PanelElement.cleanName(partNameBox.getValue()).equals(element.name()))
            return;
        CompoundTag tag = new CompoundTag();
        tag.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_SET_OPTION);
        tag.putUUID("Id", partNameFor);
        tag.putString("Key", "name");
        tag.putString("Value", partNameBox.getValue());
        send(tag);
        partNameHold = 20;
    }

    /** Keeps the name box in step with the selection: see {@link #partNameBox}. */
    private void updatePartName(PanelElement element) {
        if (partNameBox == null)
            return;
        boolean shown = element != null && element.nameable();
        UUID now = shown ? element.id() : null;
        if (!java.util.Objects.equals(now, partNameFor)) {
            commitPartName(); // the part just left keeps what was typed for it
            partNameFor = now;
            partNameHold = 0;
            partNameBox.setValue(shown ? element.name() : "");
            partNameBox.setFocused(false);
            if (getFocused() == partNameBox)
                setFocused(null);
        }
        partNameBox.visible = shown;
        boolean focused = shown && partNameBox.isFocused();
        if (partNameWasFocused && !focused)
            commitPartName();
        partNameWasFocused = focused;
        // not being typed in, it shows the name the part has (the server may have tidied it)
        if (shown && !focused && partNameHold == 0 && !partNameBox.getValue().equals(element.name()))
            partNameBox.setValue(element.name());
    }

    @Override
    public void removed() {
        commitPartName();
        super.removed();
    }

    private void toggleInverted() {
        PanelElement element = selected();
        if (element != null && element.invertible())
            sendOption("inverted", tag -> tag.putBoolean("Value", !element.inverted()));
    }

    private void cycleLampMode() {
        if (selected() instanceof LampElement lamp)
            sendOption("lamp_mode", tag -> tag.putString("Value", lamp.mode().next().id()));
    }

    private void toggleGuardKeepsState() {
        if (selected() instanceof CoveredSwitchElement guarded)
            sendOption("keeps_state", tag -> tag.putBoolean("Value", !guarded.keepsState()));
    }

    /**
     * A handle of the limits' slider moved: sets the lowest or the highest
     * value of the selected knob, slider or analog lever. The slider never
     * lets one handle past the other, and the server refuses a limit that
     * would cross anyway.
     */
    private void sendLimit(boolean lowest, int value) {
        if (selected() instanceof AnalogElement)
            sendOption(lowest ? "min" : "max", tag -> tag.putInt("Value", value));
    }

    private void adjustPulse(int delta) {
        if (selected() instanceof ButtonElement button)
            sendOption("pulse_ticks", tag -> tag.putInt("Value", button.pulseTicks() + delta));
    }

    private void toggleBarFill() {
        if (selected() instanceof BarMeterElement bar)
            sendOption(BarMeterElement.OPTION_REVERSED, tag -> tag.putBoolean("Value", !bar.fillsReversed()));
    }

    /** What the fill button says: where the selected meter's bar starts. */
    private static Component barFillLabel(BarMeterElement bar) {
        String from = bar.isVertical() ? (bar.fillsReversed() ? "top" : "bottom") : (bar.fillsReversed() ? "right" : "left");
        return Component.translatable("gui.create_controlling.bar_fill." + from);
    }

    private void adjustBarLength(float delta) {
        if (selected() instanceof BarMeterElement bar)
            sendOption("length", tag -> tag.putFloat("Value", bar.length() + delta));
    }

    private void adjustLine(int row, int delta) {
        if (selected() instanceof ReadoutElement readout)
            sendOption("line", tag -> {
                tag.putInt("Row", row);
                tag.putInt("Value", readout.line(row) + delta);
            });
    }

    private void adjustReadoutSize(int delta) {
        if (selected() instanceof ReadoutElement readout)
            sendOption("size", tag -> tag.putInt("Value", readout.size() + delta));
    }

    // --- Colour picker: a 4x4 grid of the dye colours under the button that opened it ---

    private static final int SWATCH = 16;
    private static final int SWATCH_STEP = 18;
    private static final int PICKER_PAD = 5;
    private static final int PICKER_SIZE = PICKER_PAD * 2 + 4 * SWATCH_STEP - (SWATCH_STEP - SWATCH);

    private void openColorPicker(ColorTarget target, Button button) {
        colorTarget = target;
        colorPickerX = button.getX();
        colorPickerY = button.getY() + button.getHeight() + 2;
        if (colorPickerY + PICKER_SIZE > height) // no room below: open above the button
            colorPickerY = button.getY() - 2 - PICKER_SIZE;
    }

    /** The colour picker still applies to the selection: right target, still selected. */
    private boolean colorPickerApplies(PanelElement element) {
        return colorTarget == ColorTarget.COMPONENT ? element instanceof ColorableElement
                : colorTarget == ColorTarget.PLATE ? element instanceof LabelElement label && label.hasBackplate()
                : colorTarget == ColorTarget.TEXT && element instanceof LabelElement;
    }

    /** The dye under the mouse in the colour picker, or null. */
    private DyeColor swatchAt(double mouseX, double mouseY) {
        double gx = mouseX - colorPickerX - PICKER_PAD, gy = mouseY - colorPickerY - PICKER_PAD;
        if (gx < 0 || gy < 0)
            return null;
        int column = (int) (gx / SWATCH_STEP), row = (int) (gy / SWATCH_STEP);
        if (column > 3 || row > 3 || gx - column * SWATCH_STEP >= SWATCH || gy - row * SWATCH_STEP >= SWATCH)
            return null;
        return DyeColor.byId(row * 4 + column);
    }

    /** The swatch colour: dye colour for components, the dye's text colour for labels. */
    private int swatchRgb(DyeColor dye) {
        return colorTarget == ColorTarget.TEXT ? dye.getTextColor() & 0xFFFFFF : McCompat.dyeRgb(dye);
    }

    private boolean isCurrentColor(PanelElement element, DyeColor dye) {
        if (colorTarget == ColorTarget.TEXT && element instanceof LabelElement label)
            return (dye.getTextColor() & 0xFFFFFF) == label.color();
        if (colorTarget == ColorTarget.PLATE && element instanceof LabelElement label)
            return dye == label.plateColor();
        return element instanceof ColorableElement colorable && colorable.color() == dye;
    }

    /** A click in the picker: a swatch sets the colour and closes it; anywhere else just closes it. */
    private void handleColorPickerClick(double mouseX, double mouseY) {
        DyeColor dye = swatchAt(mouseX, mouseY);
        if (dye != null) {
            if (colorTarget == ColorTarget.TEXT) {
                int rgb = dye.getTextColor() & 0xFFFFFF;
                sendOption("text_color", tag -> tag.putInt("Value", rgb));
            } else if (colorTarget == ColorTarget.PLATE) {
                sendOption("plate_color", tag -> tag.putString("Value", dye.getName()));
            } else {
                sendOption("color", tag -> tag.putString("Value", dye.getName()));
            }
        }
        colorTarget = null;
    }

    // Labels: only the client can measure text, so every change that moves
    // the line breaks carries the line count the label will then need

    private static float labelLineHeight(int scale) {
        return Mth.clamp(scale, 1, LabelElement.MAX_SCALE) * LabelElement.DEPTH_PER_SCALE;
    }

    private static float labelTextWidth(float width, boolean plate) {
        float clamped = Mth.clamp(PanelElement.snap(width), 1f, PanelElement.AREA_MAX - PanelElement.AREA_MIN);
        return clamped - 2 * (plate ? LabelElement.PLATE_MARGIN : LabelElement.TEXT_MARGIN);
    }

    /** Lines the label needs for this text and shape, capped at what it may show. */
    private int labelLines(String text, float width, int scale, boolean wrap, boolean plate) {
        if (!wrap)
            return 1;
        return Math.min(LabelElement.MAX_LINES,
                LabelText.linesNeeded(font, text, labelTextWidth(width, plate), labelLineHeight(scale)));
    }

    /** Whether the selected label can show all of this text. */
    private boolean labelTextFits(String text) {
        if (!(selected() instanceof LabelElement label))
            return true;
        return LabelText.fits(font, text, label.textWidth(), label.lineHeight(), label.maxLines());
    }

    private void sendLabelText() {
        if (!(selected() instanceof LabelElement label))
            return;
        String text = labelTextBox.getValue();
        sendOption("text", tag -> {
            tag.putString("Value", text);
            tag.putInt("Lines", labelLines(text, label.width(), label.scale(), label.wraps(), label.hasBackplate()));
        });
    }

    private void adjustScale(int delta) {
        if (selected() instanceof LabelElement label)
            sendOption("scale", tag -> {
                tag.putInt("Value", label.scale() + delta);
                tag.putInt("Lines", labelLines(label.text(), label.width(), label.scale() + delta, label.wraps(), label.hasBackplate()));
            });
    }

    private void adjustLabelWidth(float delta) {
        if (selected() instanceof LabelElement label)
            sendOption("width", tag -> {
                tag.putFloat("Value", label.width() + delta);
                tag.putInt("Lines", labelLines(label.text(), label.width() + delta, label.scale(), label.wraps(), label.hasBackplate()));
            });
    }

    private void toggleWrap() {
        if (selected() instanceof LabelElement label)
            sendOption("wrap", tag -> {
                tag.putBoolean("Value", !label.wraps());
                tag.putInt("Lines", labelLines(label.text(), label.width(), label.scale(), !label.wraps(), label.hasBackplate()));
            });
    }

    private void toggleGlow() {
        if (selected() instanceof LabelElement label)
            sendOption("glow", tag -> tag.putInt("Value", label.nextGlow().ordinal()));
    }

    /** The plate narrows the lines, so the text is measured again for it. */
    private void togglePlate() {
        if (selected() instanceof LabelElement label)
            sendOption("backplate", tag -> {
                tag.putBoolean("Value", !label.hasBackplate());
                tag.putInt("Lines", labelLines(label.text(), label.width(), label.scale(), label.wraps(), !label.hasBackplate()));
            });
    }

    /** Fills the text box from a label, even one holding more than now fits. */
    private void loadLabelText(LabelElement label) {
        loadingLabelText = true;
        labelTextBox.setValue(label.text());
        loadingLabelText = false;
    }

    private void cycleAlignment() {
        if (selected() instanceof LabelElement label) {
            var values = LabelElement.Alignment.values();
            var next = values[(label.alignment().ordinal() + 1) % values.length];
            sendOption("alignment", tag -> tag.putString("Value", next.name()));
        }
    }

    // --- Input ---------------------------------------------------------------------

    // Frequency chooser: a small window holding the two slots, over Create's inventory panel
    // (offsets from the chooser's corner)
    private static final int CHOOSER_WIDTH = 176;
    private static final int CHOOSER_WINDOW_HEIGHT = ConsoleGui.TITLE_HEIGHT + 30 + ConsoleGui.FOOTER_HEIGHT;
    private static final int CHOOSER_INVENTORY_Y = CHOOSER_WINDOW_HEIGHT + 2;
    private static final int CHOOSER_HEIGHT = CHOOSER_INVENTORY_Y + 100;
    private static final int CHOOSER_SLOTS_Y = ConsoleGui.TITLE_HEIGHT + 6;
    /** Where Create's inventory panel has its slots: left edge, the three rows, then the hotbar. */
    private static final int INVENTORY_CELLS_X = 7;
    private static final int INVENTORY_ROWS_Y = 17;
    private static final int INVENTORY_HOTBAR_Y = 75;

    private int chooserX() {
        return width / 2 - CHOOSER_WIDTH / 2;
    }

    private int chooserY() {
        return height / 2 - CHOOSER_HEIGHT / 2;
    }

    private int chooserSlotX(int slot) {
        if (hasExtraLinks(selected()))
            return chooserX() + 17 + (slot / 2) * 52 + (slot % 2) * 20;
        // an actor switch's filter slot stands a little apart from the frequency's two
        if (selected() instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement)
            return chooserX() + CHOOSER_WIDTH / 2 - 9; // its one slot, in the middle
        return chooserX() + CHOOSER_WIDTH / 2 - 20 + slot * 22 + (isFilter(selected(), slot) ? 12 : 0);
    }

    // An actor switch has a third slot beside its frequency's two: the kind of actor it switches,
    // set the same way (see ActorSwitchElement). In the designer it sits at the column's right edge.
    private static final int FILTER_SLOT = dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement.FILTER_SLOT;

    private static int slotCount(PanelElement element) {
        if (element instanceof dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement || element instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement)
            return 3;
        return 2 + 2 * extraLinks(element);
    }

    /** A placard has no frequency: its one slot is the third, the item it shows. */
    private static int firstSlot(PanelElement element) {
        return element instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement ? FILTER_SLOT : 0;
    }

    /** Whether the part has item slots to set: a frequency, or a placard's item. */
    private static boolean hasSlots(PanelElement element) {
        return hasFrequency(element) || element instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement;
    }

    private static int extraLinks(@org.jetbrains.annotations.Nullable PanelElement element) {
        return element == null ? 0 : Math.max(0, Math.min(element.inputCount(), PanelElement.MAX_EXTRA_LINKS));
    }

    private static boolean hasExtraLinks(@org.jetbrains.annotations.Nullable PanelElement element) {
        return extraLinks(element) > 0;
    }

    private static boolean isFilter(@org.jetbrains.annotations.Nullable PanelElement element, int slot) {
        return slot == FILTER_SLOT && element instanceof dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement;
    }

    private static final int LINK_PAIR = 40;

    private int sideSlotX(int slot) {
        if (hasExtraLinks(selected()))
            return sideX + (slot / 2) * LINK_PAIR + (slot % 2) * 19;
        if (selected() instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement)
            return sideX; // its one slot
        return isFilter(selected(), slot) ? sideX + COLUMN - 2 - 18 : sideX + slot * 22;
    }

    private static ItemStack slotStack(PanelElement element, int slot) {
        if (element instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement placard)
            return slot == FILTER_SLOT ? placard.item() : ItemStack.EMPTY;
        if (isFilter(element, slot))
            return ((dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement) element).filter();
        if (slot >= 2) {
            dev.mccastle91.createcontrolling.panel.FrequencyPair link = element.inputFrequency((slot - 2) / 2);
            return slot % 2 == 0 ? link.first() : link.second();
        }
        return slot == 0 ? element.frequency().first() : element.frequency().second();
    }

    /** Whether a slot would take the item being dragged: a frequency takes anything, the filter only actors. */
    private static boolean slotTakes(PanelElement element, int slot, ItemStack stack) {
        return !isFilter(element, slot) || dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement.acceptsFilter(stack);
    }

    private static Component slotHint(PanelElement element, int slot) {
        if (element instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement)
            return Component.translatable("gui.create_controlling.placard_slot_hint");
        if (isFilter(element, slot))
            return Component.translatable("gui.create_controlling.actor_slot_hint");
        if (hasExtraLinks(element))
            return Component.translatable(element.linkHint(slot / 2));
        return Component.translatable("gui.create_controlling.frequency_slot_hint");
    }

    /** The chooser's frequency slot under the mouse, or -1. */
    private int chooserSlotAt(double mouseX, double mouseY) {
        int y = chooserY() + CHOOSER_SLOTS_Y;
        for (int slot = firstSlot(selected()); slot < slotCount(selected()); slot++) {
            int x = chooserSlotX(slot);
            if (mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18)
                return slot;
        }
        return -1;
    }

    private int chooserDoneX() {
        return chooserX() + CHOOSER_WIDTH - 6 - ThemedButton.ICON_SIZE;
    }

    private int chooserDoneY() {
        return chooserY() + CHOOSER_WINDOW_HEIGHT - ConsoleGui.FOOTER_HEIGHT
                + (ConsoleGui.FOOTER_HEIGHT - ThemedButton.ICON_SIZE) / 2;
    }

    private boolean overDoneButton(double mouseX, double mouseY) {
        int x = chooserDoneX(), y = chooserDoneY();
        return mouseX >= x && mouseX < x + ThemedButton.ICON_SIZE && mouseY >= y && mouseY < y + ThemedButton.ICON_SIZE;
    }

    private int chooserCellX(int column) {
        return chooserX() + INVENTORY_CELLS_X + column * 18;
    }

    /** Display rows 0-2 = main inventory, row 3 = hotbar, set a little apart. */
    private int chooserCellY(int row) {
        return chooserY() + CHOOSER_INVENTORY_Y + (row == 3 ? INVENTORY_HOTBAR_Y : INVENTORY_ROWS_Y + row * 18);
    }

    /** The player inventory index of the chooser cell under the mouse, or -1. */
    private int chooserCellAt(double mouseX, double mouseY) {
        if (mouseX < chooserCellX(0) || mouseX >= chooserCellX(9))
            return -1;
        int column = (int) ((mouseX - chooserCellX(0)) / 18);
        for (int row = 0; row < 4; row++)
            if (mouseY >= chooserCellY(row) && mouseY < chooserCellY(row) + 18)
                return inventoryIndex(row, column);
        return -1;
    }

    private void closeChooser() {
        choosing = false;
        carried = ItemStack.EMPTY;
    }

    /** The face's height on screen: the whole canvas, or its top half on a half panel (or a half corner's side). */
    private int faceHeight(@org.jetbrains.annotations.Nullable PanelLayout layout) {
        return layout == null ? CANVAS : Math.round(depth(layout) * SCALE);
    }

    private float faceX(double mouseX) {
        return (float) ((mouseX - canvasX) / SCALE);
    }

    private float faceY(double mouseY) {
        return (float) ((mouseY - canvasY) / SCALE);
    }

    private static float snap(float px) {
        return Math.round(px / PanelElement.SNAP) * PanelElement.SNAP;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (colorTarget != null) {
            handleColorPickerClick(mouseX, mouseY);
            return true;
        }
        if (choiceList.isOpen()) {
            clickChoice(mouseX, mouseY);
            return true;
        }
        if (choosing) {
            handleChooserClick(mouseX, mouseY, button);
            return true;
        }

        if (button == 0 && (paletteBar.press(mouseX, mouseY) || optionBar.press(mouseX, mouseY)))
            return true;
        int tile = tileAt(mouseX, mouseY);
        if (tile >= 0) {
            if (button == 0) {
                carriedType = shownTypes.get(tile);
                carriedMoved = false;
                carriedFromX = mouseX;
                carriedFromY = mouseY;
            }
            return true;
        }

        PanelElement element = selected();
        if (element != null && hasSlots(element) && mouseY >= freqSlotY && mouseY < freqSlotY + 18) {
            for (int slot = firstSlot(element); slot < slotCount(element); slot++) {
                int x = sideSlotX(slot);
                if (mouseX >= x && mouseX < x + 18) {
                    if (button == 1)
                        sendFrequency(slot, ItemStack.EMPTY); // right-click clears
                    else
                        choosing = true;
                    return true;
                }
            }
        }

        if (painting && swatchClicked(mouseX, mouseY))
            return true;
        if (painting && (button == 0 || button == 1) && overFace(mouseX, mouseY)) {
            // a right-click always rubs out, whatever the brush
            strokeErases = button == 1 || brush == null;
            stroke.clear();
            strokeLastX = strokeLastY = -1;
            strokeTo(mouseX, mouseY);
            return true;
        }
        if (button == 0 && mouseX >= canvasX && mouseX < canvasX + CANVAS && mouseY >= canvasY && mouseY < canvasY + faceHeight(layout())) {
            PanelLayout layout = layout();
            float fx = faceX(mouseX), fy = faceY(mouseY);
            PanelElement hit = layout == null ? null : elementAt(layout, fx, fy);
            selectedId = hit == null ? null : hit.id();
            if (hit != null) {
                draggingId = hit.id();
                dragOffsetX = fx - hit.x();
                dragOffsetY = fy - hit.y();
                previewX = hit.x();
                previewY = hit.y();
                dragMoved = false;
                if (hit instanceof LabelElement label && labelTextBox != null)
                    loadLabelText(label);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (choosing || colorTarget != null)
            return true; // a carried item just follows the mouse; the picker takes no drags
        if (choiceList.isOpen()) {
            choiceList.drag(mouseY);
            return true;
        }
        if (painting && strokeLastX >= 0) {
            strokeTo(mouseX, mouseY);
            return true;
        }
        if (paletteBar.drag(mouseY) || optionBar.drag(mouseY))
            return true;
        if (carriedType != null) {
            if (Math.abs(mouseX - carriedFromX) + Math.abs(mouseY - carriedFromY) > 3)
                carriedMoved = true;
            return true;
        }
        if (button == 0 && draggingId != null) {
            PanelLayout layout = layout();
            PanelElement element = layout == null ? null : layout.elementById(draggingId).orElse(null);
            if (element != null) {
                previewX = element.clampX(snap(faceX(mouseX) - dragOffsetX));
                previewY = layout.clampY(side(), element, snap(faceY(mouseY) - dragOffsetY));
                dragMoved = true;
                dragOffFace = !overFace(mouseX, mouseY);
                return true;
            }
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (choosing) {
            // dropping a carried item on a frequency slot sets it; anywhere else lets it go
            int slot = chooserSlotAt(mouseX, mouseY);
            if (button == 0 && slot >= 0 && !carried.isEmpty() && slotTakes(selected(), slot, carried))
                sendFrequency(slot, carried);
            carried = ItemStack.EMPTY;
            return true;
        }
        if (choiceList.isOpen())
            choiceList.release();
        if (painting && strokeLastX >= 0) {
            sendStroke();
            return true;
        }
        if (paletteBar.release() | optionBar.release())
            return true;
        if (carriedType != null) {
            if (!carriedMoved)
                addFromPalette(carriedType);
            else if (button == 0)
                dropCarried(mouseX, mouseY);
            carriedType = null;
            carriedMoved = false;
            return true;
        }
        if (button == 0 && draggingId != null) {
            PanelLayout layout = layout();
            PanelElement element = layout == null ? null : layout.elementById(draggingId).orElse(null);
            if (element != null && dragMoved && dragOffFace) {
                selectedId = element.id();
                sendDelete();
                playClick();
            } else if (element != null && dragMoved && (previewX != element.x() || previewY != element.y())
                    && placeable(layout, element, previewX, previewY))
                sendMove(previewX, previewY);
            draggingId = null;
            dragMoved = false;
            dragOffFace = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    //? if >=1.21 {
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return wheel(mouseX, mouseY, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
    //?} else {
    /*@Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return wheel(mouseX, mouseY, delta) || super.mouseScrolled(mouseX, mouseY, delta);
    }
    *///?}

    private boolean wheel(double mouseX, double mouseY, double amount) {
        if (choosing || colorTarget != null || amount == 0)
            return false;
        if (choiceList.isOpen()) {
            choiceList.scroll(amount);
            return true;
        }
        if (mouseX >= paletteX && mouseX < paletteX + COLUMN - 2 && mouseY >= listY && mouseY < listY + listHeight) {
            paletteBar.scrollTo(paletteBar.offset - (float) amount * TILE_PITCH / 2);
            return true;
        }
        if (optionBar.max > 0 && mouseX >= sideX && mouseX < sideX + COLUMN - 2
                && mouseY >= optionRowY + optionSkip * 16 && mouseY < optionRowY + OPTION_ROWS * 16) {
            optionBar.scrollTo(Math.round(optionBar.offset) - (amount > 0 ? 1 : -1));
            return true;
        }
        return false;
    }

    /**
     * Chooser clicks: pick an inventory item up to drag it onto a slot,
     * right-click a slot to clear it, Done or a click outside closes.
     */
    private void handleChooserClick(double mouseX, double mouseY, int button) {
        if (minecraft == null || minecraft.player == null) {
            closeChooser();
            return;
        }
        int ox = chooserX(), oy = chooserY();
        if (overDoneButton(mouseX, mouseY)) {
            closeChooser();
            return;
        }
        int slot = chooserSlotAt(mouseX, mouseY);
        if (slot >= 0) {
            if (button == 1)
                sendFrequency(slot, ItemStack.EMPTY);
            return;
        }
        int cell = chooserCellAt(mouseX, mouseY);
        if (cell >= 0) {
            ItemStack stack = minecraft.player.getInventory().getItem(cell);
            if (button == 0 && !stack.isEmpty())
                carried = stack.copyWithCount(1); // nothing leaves the inventory
            return;
        }
        if (mouseX < ox || mouseX >= ox + CHOOSER_WIDTH || mouseY < oy || mouseY >= oy + CHOOSER_HEIGHT)
            closeChooser();
    }

    /** Display rows 0-2 = main inventory, row 3 = hotbar (standard layout). */
    private static int inventoryIndex(int row, int column) {
        return row == 3 ? column : 9 + row * 9 + column;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (colorTarget != null && keyCode == 256) { // ESC closes the colour picker first
            colorTarget = null;
            return true;
        }
        if (choiceList.isOpen() && keyCode == 256) {
            choiceList.close();
            return true;
        }
        if (choosing && keyCode == 256) { // ESC closes the chooser first
            closeChooser();
            return true;
        }
        if (partNameBox != null && partNameBox.visible && partNameBox.isFocused() && (keyCode == 257 || keyCode == 335)) {
            commitPartName(); // Enter sets the name
            return true;
        }
        if (optionTextBox != null && optionTextBox.visible && optionTextBox.isFocused() && (keyCode == 257 || keyCode == 335)) {
            sendOptionText();
            return true;
        }
        if (nameBox != null && nameBox.visible && nameBox.isFocused() && (keyCode == 257 || keyCode == 335)) {
            sendName(); // Enter sets the name
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private static boolean hasFrequency(PanelElement element) {
        return element.isTransmitter() || element.isReceiver();
    }

    // --- Render --------------------------------------------------------------------

    private static int argb(DyeColor color, float factor) {
        int rgb = McCompat.dyeRgb(color);
        int r = (int) Math.min(255, ((rgb >> 16) & 0xFF) * factor);
        int g = (int) Math.min(255, ((rgb >> 8) & 0xFF) * factor);
        int b = (int) Math.min(255, (rgb & 0xFF) * factor);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** A flat swatch for each component: its colour, brightened when active. */
    private static int fillOf(PanelElement element) {
        ComponentRenderer<PanelElement> custom = ConsoleClientApi.rendererFor(element.type());
        int own = custom == null ? 0 : custom.designerColor(element);
        if (own != 0)
            return own;
        boolean active = element instanceof LampElement lamp ? lamp.brightness() > 0
                : element.displayStrength() > 0 || element.transmittedStrength() > 0;
        // an actor switch has no plate of its own: its colour is its arrows', drawn with its glyph
        if (element instanceof dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement)
            return StyleColor.PART_PLAIN.argb();
        if (element instanceof ColorableElement colorable)
            return argb(colorable.color(), active ? 1.0f : 0.6f);
        if (element instanceof ReceiverElement)
            return (active ? StyleColor.PART_GAUGE_ACTIVE : StyleColor.PART_GAUGE).argb(); // brass-housed gauges
        if (element instanceof DisplayBoardElement)
            return StyleColor.PART_BOARD.argb();
        if (element instanceof NixieStripElement || element instanceof dev.mccastle91.createcontrolling.panel.element.FloorReadoutElement
                || element instanceof dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement)
            return StyleColor.PART_GAUGE.argb();
        return StyleColor.PART_PLAIN.argb();
    }

    private void frame(GuiGraphics graphics, int x0, int y0, int x1, int y1, int argb) {
        graphics.fill(x0, y0, x1, y0 + 1, argb);
        graphics.fill(x0, y1 - 1, x1, y1, argb);
        graphics.fill(x0, y0, x0 + 1, y1, argb);
        graphics.fill(x1 - 1, y0, x1, y1, argb);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        PanelBlockEntity panel = panel();
        PanelElement element = selected();
        updateVisibility(panel, element);
        CasingTheme theme = theme();
        int listMouseX = mouseX, listMouseY = mouseY;
        if (choiceList.isOpen())
            mouseX = mouseY = -1;

        // not super.render: the window goes between the dimmed world and the widgets
        //? if >=1.21 {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        //?} else {
        /*renderBackground(graphics);
        *///?}
        // the chooser stands alone: the designer hides while it is open
        if (choosing) {
            if (element == null || !hasSlots(element))
                closeChooser();
            else
                renderChooser(graphics, theme, element, mouseX, mouseY);
            return;
        }
        ConsoleGui.window(graphics, font, theme, title, windowX, windowY, WINDOW_WIDTH, WINDOW_HEIGHT);
        if ((labelTextBox != null && labelTextBox.visible) || (nameBox != null && nameBox.visible))
            ConsoleGui.field(graphics, theme, sideX, fieldY, COLUMN - 2, 14);
        if (partNameBox != null && partNameBox.visible)
            ConsoleGui.field(graphics, theme, sideX, partNameY, COLUMN - 2, 14);
        if (optionTextBox != null && optionTextBox.visible)
            ConsoleGui.field(graphics, theme, sideX, optionTextBox.getY() - 3, optionWidth(), 14);
        ConsoleGui.field(graphics, theme, paletteX, canvasY, COLUMN - 2, 14);
        for (Renderable widget : renderables)
            widget.render(graphics, mouseX, mouseY, partialTick);
        if (plateColorButton != null && plateColorButton.visible && element instanceof LabelElement plated)
            graphics.fill(plateColorButton.getX() + 3, plateColorButton.getY() + 3, plateColorButton.getX() + 13,
                    plateColorButton.getY() + 11, 0xFF000000 | McCompat.dyeRgb(plated.plateColor()));
        PanelLayout layout = layout();
        if (layout == null)
            return;

        renderFace(graphics, panel, layout);
        renderBrush(graphics, layout, mouseX, mouseY);
        renderPalette(graphics, panel, theme, mouseX, mouseY);
        renderCarried(graphics, panel, layout, mouseX, mouseY);
        renderRemoving(graphics, layout, mouseX, mouseY);

        // Front height: its caption, then its slider, in the footer; the back follows from the angle
        if (panel != null)
            graphics.drawString(font, frontCaption, windowX + PAD, frontRowY + 3, StyleColor.PANEL_TEXT.argb(), false);

        if (element != null) {
            String header = Component.translatable("gui.create_controlling.element." + element.type().langId()).getString();
            if (element instanceof ButtonElement button)
                header += "  " + button.pulseTicks() + "t";
            drawFitted(graphics, header, sideX, infoY + 5, COLUMN - 2 - ThemedButton.ICON_SIZE - 3, StyleColor.TEXT.argb());
            if (hasExtraLinks(element)) {
                for (int pair = 0; pair <= extraLinks(element); pair++)
                    drawFitted(graphics, Component.translatable(element.linkName(pair)).getString(),
                            sideSlotX(pair * 2), freqLabelY, LINK_PAIR - 2, theme.accent);
                renderFrequencySlots(graphics, element, mouseX, mouseY);
            } else if (hasSlots(element)) {
                graphics.drawString(font, Component.translatable(element instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement
                        ? "gui.create_controlling.placard_slot" : "gui.create_controlling.frequency_slots"),
                        sideX, freqLabelY, theme.accent);
                renderFrequencySlots(graphics, element, mouseX, mouseY);
            }
            List<PartOption> options = element.options();
            int[] rows = optionRows(options, optionStart, optionSkip);
            for (int row = 0; row < OPTION_ROWS; row++) {
                PartOption.Kind kind = rows[row] < 0 ? null : options.get(rows[row]).kind();
                if (kind == PartOption.Kind.STEPPER || kind == PartOption.Kind.PICTURE || kind == PartOption.Kind.SOUND)
                    ConsoleGui.centeredFitted(graphics, font, options.get(rows[row]).label(), sideX + optionWidth() / 2,
                            optionRowY + row * 16 + 3, optionWidth() - 32, StyleColor.TEXT.argb());
            }
            if (optionBar.max > 0)
                optionBar.draw(graphics, theme, mouseX, mouseY);
            if (element instanceof ColorableElement || element instanceof LabelElement
                    || element instanceof ReadoutElement || element.invertible() || !options.isEmpty())
                graphics.drawString(font, Component.translatable("gui.create_controlling.options"),
                        sideX, optionsY, theme.accent);
            if (element instanceof AnalogElement && limitSlider != null)
                graphics.drawString(font, Component.translatable("gui.create_controlling.limits",
                        limitSlider.low(), limitSlider.high()), sideX, limitRowY + 3, StyleColor.TEXT.argb());
            if (element instanceof ReadoutElement readout)
                for (int row = 0; row < readout.rows(); row++)
                    ConsoleGui.centeredFitted(graphics, font, rowLabel(readout, row), sideX + (COLUMN - 2) / 2,
                            lineRowY + row * 16 + 3, STEPPER_ROOM, StyleColor.TEXT.argb());
        } else if (painting) {
            renderPaintTools(graphics, theme, mouseX, mouseY);
        } else if (onBlueprint()) {
            renderMaterials(graphics, layout, theme);
        } else {
            graphics.drawWordWrap(font, Component.translatable("gui.create_controlling.designer_hint"),
                    sideX, infoY + 1, COLUMN - 2, StyleColor.TEXT_HINT.argb());
            graphics.drawString(font, Component.translatable("gui.create_controlling.console_name"),
                    sideX, optionsY, theme.accent);
        }

        if (previewShown && panel != null)
            ConsolePreview.draw(graphics, panel, windowX + WINDOW_WIDTH + 4 + PREVIEW_ROOM / 2,
                    windowY + WINDOW_HEIGHT - PREVIEW_SCALE, PREVIEW_SCALE, partialTick);

        if (choiceList.isOpen()) {
            choiceList.draw(graphics, font, theme, listMouseX, listMouseY);
        } else if (colorTarget != null) {
            if (colorPickerApplies(element))
                renderColorPicker(graphics, element, mouseX, mouseY);
            else
                colorTarget = null;
        } else if (panel != null && frontSlider != null && (frontSlider.isHovered() || held(frontSlider))) {
            // shown while dragging too: the back edge's height is only told here
            graphics.renderTooltip(font, Component.translatable("gui.create_controlling.front_height",
                    formatPx(panel.shape().frontHeight()), formatPx(panel.shape().backHeight())), mouseX, mouseY);
        } else if (cycleSlider != null && cycleSlider.visible && cycleSlider.isHovered() && !held(cycleSlider)) {
            graphics.renderTooltip(font, font.split(Component.translatable("gui.create_controlling.lamp_cycle.tooltip"), 170),
                    mouseX, mouseY);
        } else if (limitSlider != null && limitSlider.visible && limitSlider.isHovered() && !held(limitSlider)) {
            // not while a handle is held: it would only cover the track being dragged along
            graphics.renderTooltip(font, font.split(Component.translatable("gui.create_controlling.limits.tooltip"), 170),
                    mouseX, mouseY);
        } else if (!paletteBar.dragging && carriedType == null && draggingId == null) {
            int tile = tileAt(mouseX, mouseY);
            if (tile >= 0)
                graphics.renderTooltip(font, font.split(costTooltip(shownTypes.get(tile)), 170), mouseX, mouseY);
        }
    }

    /** On a blueprint with nothing selected: how it is used, then what the drawing would cost to build. */
    private void renderMaterials(GuiGraphics graphics, PanelLayout layout, CasingTheme theme) {
        Component hint = fileNotice != null ? fileNotice : Component.translatable("gui.create_controlling.blueprint_hint");
        graphics.drawWordWrap(font, hint, sideX, infoY + 1, COLUMN - 2, StyleColor.TEXT_HINT.argb());
        int y = infoY + 1 + font.wordWrapHeight(hint, COLUMN - 2) + 5;
        graphics.drawString(font, Component.translatable("gui.create_controlling.materials"), sideX, y, theme.accent);
        y += 11;
        List<ComponentCosts.Cost> total = ComponentCosts.totalOf(layout);
        if (total.isEmpty()) {
            graphics.drawString(font, Component.translatable("gui.create_controlling.materials_none"), sideX, y, StyleColor.TEXT_DIM.argb());
            return;
        }
        for (Component line : MaterialList.lines(total, minecraft == null ? null : minecraft.player)) {
            // the column's last row is the paint button
            if (y + 9 > partNameY - 2) {
                graphics.drawString(font, "...", sideX, y, StyleColor.TEXT_DIM.argb());
                break;
            }
            drawFitted(graphics, line, sideX, y, COLUMN - 2);
            y += 9;
        }
    }

    /** A line of styled text at its normal size if it fits {@code maxWidth}, else squeezed to it. */
    private void drawFitted(GuiGraphics graphics, Component text, int x, int y, int maxWidth) {
        int textWidth = font.width(text);
        float k = textWidth <= maxWidth ? 1f : maxWidth / (float) textWidth;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y + (1 - k) * 4, 0);
        graphics.pose().scale(k, k, 1f);
        graphics.drawString(font, text, 0, 0, StyleColor.TEXT.argb());
        graphics.pose().popPose();
    }

    /**
     * The face as it is on the console: the casing's own texture for the frame
     * ring, the plate inside it, at the face's scale so one texture pixel is
     * one face pixel. Then a faint 1 px grid, the components and the drag ghost.
     * A blueprint has no console ({@code panel} is null): its face is drafting
     * paper, a shade lighter where parts can go.
     */
    // --- Paint ------------------------------------------------------------------

    private void setPainting(boolean on) {
        painting = on;
        selectedId = null;
        draggingId = null;
        dragMoved = false;
        stroke.clear();
        strokeLastX = strokeLastY = -1;
        colorTarget = null;
    }

    private boolean overFace(double mouseX, double mouseY) {
        return mouseX >= canvasX && mouseX < canvasX + CANVAS && mouseY >= canvasY && mouseY < canvasY + faceHeight(layout());
    }

    /** The paint cell under the mouse, as {x, y}: may lie outside the paintable area. */
    private int[] paintCell(double mouseX, double mouseY) {
        return new int[] { (int) Math.floor(faceX(mouseX) * FacePaint.PER_PX), (int) Math.floor(faceY(mouseY) * FacePaint.PER_PX) };
    }

    /** Adds the cells from the stroke's last point to the mouse, so a quick drag leaves no gaps. */
    private void strokeTo(double mouseX, double mouseY) {
        PanelLayout layout = layout();
        if (layout == null)
            return;
        int[] cell = paintCell(mouseX, mouseY);
        float[] crease = crease();
        int fromX = strokeLastX < 0 ? cell[0] : strokeLastX, fromY = strokeLastY < 0 ? cell[1] : strokeLastY;
        int steps = Math.max(Math.abs(cell[0] - fromX), Math.abs(cell[1] - fromY));
        for (int i = 0; i <= steps; i++) {
            int x = steps == 0 ? cell[0] : Math.round(fromX + (cell[0] - fromX) * (i / (float) steps));
            int y = steps == 0 ? cell[1] : Math.round(fromY + (cell[1] - fromY) * (i / (float) steps));
            // on a corner, cells wholly beyond the crease are the other side's: they take no paint from this one
            if (FacePaint.paintable(x, y, depth(layout)) && FacePaint.cut(crease, x, y) != FacePaint.Cut.OUT)
                stroke.add(y * FacePaint.CELLS + x);
        }
        strokeLastX = cell[0];
        strokeLastY = cell[1];
    }

    private void sendStroke() {
        if (!stroke.isEmpty()) {
            CompoundTag tag = new CompoundTag();
            tag.putString(PanelEditOps.KEY_OP, PanelEditOps.OP_PAINT);
            DyeColor color = strokeErases ? null : brush;
            tag.putInt("Color", color == null ? -1 : color.getId());
            tag.putIntArray("Cells", stroke.stream().mapToInt(Integer::intValue).toArray());
            send(withSide(tag));
            sentStrokes.add(new SentStroke(side(), new java.util.HashSet<>(stroke), color, new int[] { 10 }));
        }
        stroke.clear();
        strokeLastX = strokeLastY = -1;
    }

    private int paintSwatchX(DyeColor dye) {
        return sideX + (dye.getId() % 4) * SWATCH_STEP;
    }

    private int paintSwatchY(DyeColor dye) {
        return paintSwatchY + (dye.getId() / 4) * SWATCH_STEP;
    }

    private boolean swatchClicked(double mouseX, double mouseY) {
        for (DyeColor dye : DyeColor.values()) {
            int x = paintSwatchX(dye), y = paintSwatchY(dye);
            if (mouseX >= x && mouseX < x + SWATCH && mouseY >= y && mouseY < y + SWATCH) {
                brush = dye;
                return true;
            }
        }
        return false;
    }

    /** The paint column: the dyes as swatches, the brush ringed, and how to use it. */
    private void renderPaintTools(GuiGraphics graphics, CasingTheme theme, int mouseX, int mouseY) {
        graphics.drawString(font, Component.translatable("gui.create_controlling.paint"), sideX, infoY + 3, theme.accent);
        for (DyeColor dye : DyeColor.values()) {
            int x = paintSwatchX(dye), y = paintSwatchY(dye);
            boolean hovered = mouseX >= x && mouseX < x + SWATCH && mouseY >= y && mouseY < y + SWATCH;
            ConsoleGui.slot(graphics, theme, x, y, SWATCH);
            if (dye == brush || hovered)
                graphics.fill(x, y, x + SWATCH, y + SWATCH, StyleColor.SWATCH_RING.argb());
            graphics.fill(x + 1, y + 1, x + SWATCH - 1, y + SWATCH - 1, 0xFF000000 | McCompat.dyeRgb(dye));
            if (dye == brush)
                frame(graphics, x + 1, y + 1, x + SWATCH - 1, y + SWATCH - 1, StyleColor.SWATCH_CURRENT.argb());
        }
        int hintY = paintSwatchY + 4 * SWATCH_STEP + 2;
        graphics.drawWordWrap(font, Component.translatable("gui.create_controlling.paint.hint"),
                sideX, hintY, COLUMN - 2, StyleColor.TEXT_HINT.argb());
    }

    /** The joined edges of the console being designed (of the side shown, on a corner), where paint on the frame shows; none on a blueprint. */
    private FacePaint.Edges edges() {
        PanelBlockEntity panel = panel();
        return panel == null ? FacePaint.Edges.NONE : FacePaint.Edges.forSide(panel.getBlockState(), side());
    }

    /**
     * The face's paint on the canvas, as the strokes not yet back from the
     * server and the one being drawn will leave it. Paint on the frame of an
     * edge that is not joined is drawn at half strength: it is kept, but
     * shows in the world only once a console joins there.
     */
    private void renderPaint(GuiGraphics graphics, PanelLayout layout) {
        FacePaint paint = layout.paint(side());
        if (paint.isEmpty() && sentStrokes.isEmpty() && stroke.isEmpty())
            return;
        java.util.Map<Integer, java.util.Optional<DyeColor>> pending = new java.util.HashMap<>();
        for (SentStroke sent : sentStrokes)
            for (int at : sent.side() == side() ? sent.cells() : java.util.Set.<Integer>of())
                pending.put(at, java.util.Optional.ofNullable(sent.color()));
        java.util.Optional<DyeColor> live = java.util.Optional.ofNullable(strokeErases ? null : brush);
        for (int at : stroke)
            pending.put(at, live);
        int cell = SCALE / FacePaint.PER_PX;
        FacePaint.Edges edges = edges();
        float depth = depth(layout);
        // on a corner the paint stops on the crease, as in the world (FacePaint.cut and clip, as the renderer uses)
        float[] crease = crease();
        for (int y = 0; y < FacePaint.CELLS; y++)
            for (int x = 0; x < FacePaint.CELLS; x++) {
                FacePaint.Cut cut = FacePaint.cut(crease, x, y);
                if (!FacePaint.paintable(x, y, depth) || cut == FacePaint.Cut.OUT)
                    continue;
                java.util.Optional<DyeColor> over = pending.get(y * FacePaint.CELLS + x);
                DyeColor color = over != null ? over.orElse(null) : paint.get(x, y);
                if (color == null)
                    continue;
                int argb = (edges.shows(x, y, depth) ? 0xFF000000 : 0x80000000) | McCompat.dyeRgb(color);
                if (cut == FacePaint.Cut.IN)
                    fillCell(graphics, x, y, cell, argb);
                else
                    fillPolygon(graphics, FacePaint.clip(crease, x * FacePaint.CELL_PX, y * FacePaint.CELL_PX,
                            (x + 1) * FacePaint.CELL_PX, (y + 1) * FacePaint.CELL_PX), argb);
            }
    }

    private void fillCell(GuiGraphics graphics, int x, int y, int cell, int argb) {
        int sx = canvasX + x * cell, sy = canvasY + y * cell;
        graphics.fill(sx, sy, sx + cell, sy + cell, argb);
    }

    private void renderFace(GuiGraphics graphics, PanelBlockEntity panel, PanelLayout layout) {
        // a half panel's face is half as far down: the window keeps its size and the face takes its top
        int faceHeight = faceHeight(layout);
        frame(graphics, canvasX - 1, canvasY - 1, canvasX + CANVAS + 1, canvasY + faceHeight + 1, StyleColor.FACE_BORDER.argb());
        graphics.enableScissor(canvasX, canvasY, canvasX + CANVAS, canvasY + faceHeight);
        if (panel == null) {
            graphics.fill(canvasX, canvasY, canvasX + CANVAS, canvasY + faceHeight, StyleColor.BLUEPRINT_FRAME.argb());
        } else if (panel.material() == null) {
            graphics.blit(canvasX, canvasY, 0, CANVAS, CANVAS, ComponentPainter.sprite(panel.casing().texture()));
        } else {
            // a copycat console: the top of the block it copies, in the colour that block has in the hand
            var colors = net.minecraft.client.Minecraft.getInstance().getBlockColors();
            for (var layer : dev.mccastle91.createcontrolling.client.model.ConsoleBakedModel.layers(
                    panel.material(), net.minecraft.core.Direction.UP, null)) {
                int tint = layer.tintIndex() < 0 ? -1 : colors.getColor(panel.material(), null, null, layer.tintIndex());
                float r = tint == -1 ? 1f : (tint >> 16 & 0xFF) / 255f;
                float g = tint == -1 ? 1f : (tint >> 8 & 0xFF) / 255f;
                float b = tint == -1 ? 1f : (tint & 0xFF) / 255f;
                graphics.blit(canvasX, canvasY, 0, CANVAS, CANVAS, layer.sprite(), r, g, b, 1f);
            }
        }
        graphics.disableScissor();
        int inner = (int) (PanelElement.AREA_MIN * SCALE);
        int x0 = canvasX + inner, y0 = canvasY + inner, x1 = canvasX + CANVAS - inner, y1 = canvasY + faceHeight - inner;
        if (panel == null) {
            graphics.fill(x0, y0, x1, y1, StyleColor.BLUEPRINT_PAPER.argb());
        } else {
            var plate = ComponentPainter.sprite(
                    dev.mccastle91.createcontrolling.client.model.ConsoleBakedModel.plateTexture(panel.plateColor()));
            graphics.enableScissor(x0, y0, x1, y1);
            graphics.blit(canvasX, canvasY, 0, CANVAS, CANVAS, plate);
            graphics.disableScissor();
            // the plate sits a little below its frame (not along an edge another console joins)
            FacePaint.Edges edges = edges();
            if (!edges.top())
                graphics.fill(x0, y0, x1, y0 + 1, StyleColor.FACE_SHADOW.argb());
            if (!edges.left())
                graphics.fill(x0, y0, x0 + 1, y1, StyleColor.FACE_SHADOW.argb());
            // where another console joins, the plate runs over the frame, as in the world
            int rows = Math.round(layout == null ? PanelElement.FACE_SIZE : depth(layout));
            for (int py = 0; py < rows; py++)
                for (int px = 0; px < 16; px++) {
                    if (px > 0 && px < 15 && py > 0 && py < rows - 1)
                        continue;
                    if (!edges.shows(px * FacePaint.PER_PX, py * FacePaint.PER_PX, rows))
                        continue;
                    int sx = canvasX + px * SCALE, sy = canvasY + py * SCALE;
                    graphics.enableScissor(sx, sy, sx + SCALE, sy + SCALE);
                    graphics.blit(canvasX, canvasY, 0, CANVAS, CANVAS, plate);
                    graphics.disableScissor();
                }
        }
        // the paint lies on the plate, under the grid and the parts
        renderPaint(graphics, layout);
        int rows = Math.round(layout == null ? PanelElement.FACE_SIZE : depth(layout));
        for (int i = 2; i < 15; i++) {
            int line = (i % 4 == 0 ? StyleColor.GRID_MAJOR : StyleColor.GRID_MINOR).argb();
            graphics.fill(canvasX + i * SCALE, y0, canvasX + i * SCALE + 1, y1, line);
            if (i < rows - 1)
                graphics.fill(x0, canvasY + i * SCALE, x1, canvasY + i * SCALE + 1, line);
        }

        // a corner's other side is shaded past the crease; its parts are on the other face, not drawn here
        renderCrease(graphics, layout);
        UUID moving = dragMoved ? draggingId : null;
        boolean solid = !painting && drawFaceParts(graphics, panel, layout, e -> !e.id().equals(moving), 0, 0);
        PanelElement lifted = moving == null ? null : layout.elementById(moving).orElse(null);
        if (solid && lifted != null && !dragOffFace)
            drawFaceParts(graphics, panel, layout, e -> e.id().equals(moving),
                    previewX - lifted.x(), previewY - lifted.y());
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        for (PanelElement e : layout.elements()) {
            if (e.side() != side())
                continue;
            int ex0 = canvasX + Math.round(e.x() * SCALE);
            int ey0 = canvasY + Math.round(e.y() * SCALE);
            int ex1 = canvasX + Math.round((e.x() + e.width()) * SCALE);
            int ey1 = canvasY + Math.round((e.y() + e.depth()) * SCALE);
            if (painting) {
                // while painting the parts are only outlines, so the paint under them shows
                frame(graphics, ex0, ey0, ex1, ey1, (e instanceof LabelElement ? StyleColor.LABEL_OUTLINE : StyleColor.PART_OUTLINE).argb());
                continue;
            }
            if (solid) {
                if (e instanceof LabelElement && !e.id().equals(moving))
                    frame(graphics, ex0, ey0, ex1, ey1, StyleColor.LABEL_OUTLINE.argb());
                // on a wall their characters already face the viewer
                if (standsUpright(e) && !isWall() && !e.id().equals(moving))
                    drawGlyph(graphics, e, ex0, ey0, ex1, ey1);
            } else if (e instanceof LabelElement label) {
                frame(graphics, ex0, ey0, ex1, ey1, StyleColor.LABEL_OUTLINE.argb());
                drawLabel(graphics, label, ex0, ey0, ex1, ey1);
            } else {
                graphics.fill(ex0, ey0, ex1, ey1, StyleColor.PART_OUTLINE.argb());
                graphics.fill(ex0 + 1, ey0 + 1, ex1 - 1, ey1 - 1, fillOf(e));
                drawGlyph(graphics, e, ex0, ey0, ex1, ey1);
            }
            if (e.id().equals(selectedId) && !(solid && e.id().equals(moving)))
                frame(graphics, ex0 - 1, ey0 - 1, ex1 + 1, ey1 + 1, StyleColor.SELECTION.argb());
        }

        // Drag ghost: white where the component may land, red where it can't
        if (dragMoved && draggingId != null && !dragOffFace) {
            PanelElement dragged = layout.elementById(draggingId).orElse(null);
            if (dragged != null) {
                boolean valid = placeable(layout, dragged, previewX, previewY);
                int gx = canvasX + Math.round(previewX * SCALE);
                int gy = canvasY + Math.round(previewY * SCALE);
                graphics.fill(gx, gy, gx + Math.round(dragged.width() * SCALE), gy + Math.round(dragged.depth() * SCALE),
                        (valid ? StyleColor.DRAG_VALID : StyleColor.DRAG_INVALID).argb());
            }
        }
        graphics.pose().popPose();
    }

    private static boolean standsUpright(PanelElement e) {
        return e instanceof dev.mccastle91.createcontrolling.panel.element.NixieElement || e instanceof NixieStripElement
                || e instanceof dev.mccastle91.createcontrolling.panel.element.FloorReadoutElement;
    }

    private boolean face3dFailed;
    @org.jetbrains.annotations.Nullable
    private PanelBlockEntity blueprintStand;

    private boolean drawFaceParts(GuiGraphics graphics, PanelBlockEntity panel, PanelLayout layout,
                                  java.util.function.Predicate<PanelElement> include, float shiftX, float shiftY) {
        if (face3dFailed)
            return false;
        PanelBlockEntity shown = panel;
        if (shown == null) {
            CornerKey corner = layout.corner();
            if (blueprintStand == null || !java.util.Objects.equals(blueprintStand.getLayout().corner(), corner)
                    || corner == null && blueprintStand.getLayout().isHalf() != layout.isHalf())
                blueprintStand = corner != null ? cornerStand(corner) : standFor(layout.isHalf());
            if (blueprintStand == null) {
                face3dFailed = true;
                return false;
            }
            if (blueprintStand.getLayout() != layout) {
                blueprintStand.setLayout(layout);
                // the stand made the layout its own corner's: parts are still kept to the crease as drawn
                if (corner != null)
                    layout.setCorner(corner, CornerGeometry.drawn(corner));
            }
            shown = blueprintStand;
        }
        com.mojang.blaze3d.vertex.PoseStack pose = graphics.pose();
        pose.pushPose();
        graphics.enableScissor(canvasX, canvasY, canvasX + CANVAS, canvasY + CANVAS);
        try {
            var renderer = net.minecraft.client.Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(shown);
            if (!(renderer instanceof PanelBlockEntityRenderer<?>))
                throw new IllegalStateException("no renderer");
            @SuppressWarnings("unchecked")
            PanelBlockEntityRenderer<PanelBlockEntity> parts = (PanelBlockEntityRenderer<PanelBlockEntity>) renderer;
            PanelFaceGeometry face = PanelFaceGeometry.of(shown.getBlockState(), shown.shape(), side());
            pose.translate(canvasX + shiftX * SCALE, canvasY + shiftY * SCALE, 100);
            ClientCompat.mulPose(pose, new org.joml.Matrix4f().scaling(1f, -1f, 1f));
            pose.scale(SCALE * 16f, SCALE * 16f, SCALE * 16f);
            net.minecraft.world.phys.Vec3 u = face.u(), v = face.v(), n = face.normal(), o = face.origin();
            pose.mulPose(new org.joml.Quaternionf().setFromNormalized(new org.joml.Matrix3f(
                    (float) u.x, (float) -v.x, (float) n.x,
                    (float) u.y, (float) -v.y, (float) n.y,
                    (float) u.z, (float) -v.z, (float) n.z)));
            pose.translate(-o.x, -o.y, -o.z);
            parts.renderParts(shown, 0f, pose, graphics.bufferSource(),
                    net.minecraft.client.renderer.LightTexture.FULL_BRIGHT,
                    // a corner's other side is another face: its parts are not on this canvas
                    e -> e.side() == side() && include.test(e));
            graphics.flush();
            return true;
        } catch (RuntimeException e) {
            face3dFailed = true;
            return false;
        } finally {
            pose.popPose();
            graphics.disableScissor();
        }
    }

    /** While painting: the cell the brush is over, ringed. */
    private void renderBrush(GuiGraphics graphics, PanelLayout layout, int mouseX, int mouseY) {
        if (!painting || !overFace(mouseX, mouseY))
            return;
        int[] at = paintCell(mouseX, mouseY);
        if (!FacePaint.paintable(at[0], at[1], depth(layout)) || FacePaint.cut(crease(), at[0], at[1]) == FacePaint.Cut.OUT)
            return;
        int cell = SCALE / FacePaint.PER_PX;
        int sx = canvasX + at[0] * cell, sy = canvasY + at[1] * cell;
        frame(graphics, sx - 1, sy - 1, sx + cell + 1, sy + cell + 1, StyleColor.SELECTION.argb());
    }

    /** Text drawn at its normal size if it fits {@code maxWidth}, else squeezed to it. */
    private void drawFitted(GuiGraphics graphics, String text, int x, int y, int maxWidth, int color) {
        int textWidth = font.width(text);
        if (textWidth <= maxWidth) {
            graphics.drawString(font, text, x, y, color);
            return;
        }
        float k = maxWidth / (float) textWidth;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y + (1 - k) * 4, 0);
        graphics.pose().scale(k, k, 1f);
        graphics.drawString(font, text, 0, 0, color);
        graphics.pose().popPose();
    }

    /** "Line 2", or on a board "Top: Line 2" / "Bottom: Off". */
    private static Component rowLabel(ReadoutElement readout, int row) {
        Component line = lineName(readout.line(row));
        if (readout.rows() == 1)
            return line;
        return Component.translatable(row == 0 ? "gui.create_controlling.row_top" : "gui.create_controlling.row_bottom", line);
    }

    private static Component lineName(int line) {
        return line == ReadoutElement.NO_LINE ? Component.translatable("gui.create_controlling.line_off")
                : Component.translatable("gui.create_controlling.line", line);
    }

    /** The 16 dye colours as swatches on a grey panel, drawn above everything else on the screen. */
    private void renderColorPicker(GuiGraphics graphics, PanelElement element, int mouseX, int mouseY) {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
        int x0 = colorPickerX, y0 = colorPickerY;
        ConsoleGui.panel(graphics, theme(), x0, y0, PICKER_SIZE, PICKER_SIZE);
        DyeColor hovered = swatchAt(mouseX, mouseY);
        for (DyeColor dye : DyeColor.values()) {
            int x = x0 + PICKER_PAD + (dye.getId() % 4) * SWATCH_STEP;
            int y = y0 + PICKER_PAD + (dye.getId() / 4) * SWATCH_STEP;
            boolean current = isCurrentColor(element, dye);
            ConsoleGui.slot(graphics, theme(), x, y, SWATCH);
            if (current || dye == hovered)
                graphics.fill(x, y, x + SWATCH, y + SWATCH, StyleColor.SWATCH_RING.argb());
            graphics.fill(x + 1, y + 1, x + SWATCH - 1, y + SWATCH - 1, 0xFF000000 | swatchRgb(dye));
            if (current) // a second ring so the current colour stands out from a hovered one
                frame(graphics, x + 1, y + 1, x + SWATCH - 1, y + SWATCH - 1, StyleColor.SWATCH_CURRENT.argb());
        }
        graphics.pose().popPose();
    }

    private void updateVisibility(PanelBlockEntity panel, PanelElement element) {
        if (searchBox != null)
            searchBox.visible = true; // the chooser hides it, below
        List<PartOption> options = element == null ? List.of() : element.options();
        UUID shownFor = element == null ? null : element.id();
        if (!java.util.Objects.equals(shownFor, optionsFor)) {
            optionsFor = shownFor;
            choiceList.close();
            optionBar.offset = 0;
        }
        choiceList.sync(options);
        optionSkip = element == null ? 0 : rowsBeforeOptions(element);
        int view = OPTION_ROWS - optionSkip;
        optionBar.place(sideX + COLUMN - 2 - BAR_WIDTH, optionRowY + optionSkip * 16, BAR_WIDTH, view * 16 - 2);
        optionBar.steps(view <= 0 || options.isEmpty() ? 0 : lastOptionStart(options, view), view,
                options.stream().mapToInt(PartOption::rows).sum());
        optionStart = Math.round(optionBar.offset);
        int[] rows = optionRows(options, optionStart, optionSkip);
        PartOption textOption = null;
        int textRow = -1;
        for (int i = 0; i < OPTION_ROWS; i++) {
            if (optionToggle[i] == null)
                continue;
            PartOption option = rows[i] >= 0 ? options.get(rows[i]) : null;
            if (option != null && option.kind() == PartOption.Kind.TEXT && textOption == null) {
                textOption = option;
                textRow = i;
            }
            boolean media = option != null && (option.kind() == PartOption.Kind.PICTURE || option.kind() == PartOption.Kind.SOUND);
            boolean toggle = option != null && option.kind() == PartOption.Kind.TOGGLE;
            boolean stepper = option != null && option.kind() == PartOption.Kind.STEPPER || media;
            boolean choice = option != null && option.kind() == PartOption.Kind.CHOICE;
            optionToggle[i].visible = toggle || choice;
            optionToggle[i].setDropdown(choice);
            optionLess[i].visible = stepper;
            optionMore[i].visible = stepper;
            optionToggle[i].setWidth(optionWidth());
            optionMore[i].setX(sideX + optionWidth() - 14);
            if (toggle || choice) {
                optionToggle[i].setMessage(option.label());
                optionToggle[i].setGreen(toggle && option.value() != 0);
            }
            if (stepper) {
                optionLess[i].active = media || option.value() > option.min();
                optionMore[i].active = media || option.value() < option.max();
            }
        }
        if (optionTextBox != null) {
            boolean shown = textOption != null;
            optionTextBox.visible = shown;
            optionTextApply.visible = shown;
            if (shown) {
                optionTextBox.setY(optionRowY + textRow * 16 + 3);
                optionTextApply.setY(optionRowY + (textRow + 1) * 16);
                optionTextBox.setWidth(optionWidth() - 8);
                optionTextApply.setWidth(optionWidth());
                optionTextBox.setMaxLength(textOption.max());
                optionTextBox.setHint(textOption.label());
                if (!textOption.key().equals(optionTextKey) || !optionTextBox.isFocused())
                    if (!optionTextBox.getValue().equals(textOption.text()))
                        optionTextBox.setValue(textOption.text());
                optionTextKey = textOption.key();
            } else {
                optionTextKey = null;
                optionTextBox.setFocused(false);
            }
        }
        boolean isLabel = element instanceof LabelElement;
        updatePartName(element);
        selectionOnly.forEach(w -> w.visible = element != null);
        boolean isSegments = element instanceof dev.mccastle91.createcontrolling.panel.element.SegmentReadoutElement;
        colorOnly.forEach(w -> w.visible = element instanceof ColorableElement && !isSegments);
        segmentOnly.forEach(w -> w.visible = isSegments);
        pulseOnly.forEach(w -> w.visible = element instanceof ButtonElement);
        if (limitSlider != null) {
            limitSlider.visible = element instanceof AnalogElement;
            // while a handle is held the slider leads; otherwise it shows what the part holds
            if (element instanceof AnalogElement analog && !held(limitSlider))
                limitSlider.sync(analog.min(), analog.max());
        }
        if (guardButton != null) {
            guardButton.visible = element instanceof CoveredSwitchElement;
            if (element instanceof CoveredSwitchElement guarded) {
                guardButton.setMessage(Component.translatable(guarded.keepsState()
                        ? "gui.create_controlling.guard.keeps" : "gui.create_controlling.guard.switches_off"));
                guardButton.setGreen(guarded.keepsState());
            }
        }
        if (invertToggle != null) {
            invertToggle.visible = element != null && element.invertible();
            if (invertToggle.visible) {
                invertToggle.setOn(element.inverted());
                // a control sends the opposite, a lamp or meter shows it: each has its own words
                boolean control = element.isTransmitter();
                if (invertTipForControl == null || invertTipForControl != control) {
                    invertTipForControl = control;
                    invertToggle.tooltip(Component.translatable(control
                            ? "gui.create_controlling.invert.tooltip.control" : "gui.create_controlling.invert.tooltip.indicator"));
                }
            }
        }
        if (lampModeButton != null) {
            lampModeButton.visible = element instanceof LampElement lamp && lamp.hasModes();
            if (element instanceof LampElement lamp)
                lampModeButton.setMessage(Component.translatable("gui.create_controlling.lamp_mode." + lamp.mode().id()));
        }
        if (cycleSlider != null) {
            cycleSlider.visible = element instanceof LampElement lamp && lamp.usesCycle();
            if (element instanceof LampElement lamp && !held(cycleSlider))
                cycleSlider.sync(lamp.cycle());
        }
        labelOnly.forEach(w -> w.visible = isLabel);
        barOnly.forEach(w -> w.visible = element instanceof BarMeterElement);
        if (element instanceof BarMeterElement bar && barFillButton != null)
            barFillButton.setMessage(barFillLabel(bar));
        readoutOnly.forEach(w -> w.visible = element instanceof ReadoutElement);
        boardOnly.forEach(w -> w.visible = element instanceof DisplayBoardElement);
        stripOnly.forEach(w -> w.visible = element instanceof NixieStripElement);
        if (labelTextBox != null)
            labelTextBox.visible = isLabel;
        nameOnly.forEach(w -> w.visible = element == null && !painting);
        paintOnly.forEach(w -> w.visible = painting);
        if (eraserButton != null)
            eraserButton.setGreen(brush == null);
        if (paintButton != null) {
            paintButton.visible = element == null;
            paintButton.setMessage(Component.translatable(painting ? "gui.create_controlling.paint.done" : "gui.create_controlling.paint.start"));
            paintButton.setGreen(painting);
        }
        if (clearMaterialButton != null)
            clearMaterialButton.active = panel != null && panel.material() != null;
        if (resetButton != null) {
            resetButton.active = panel != null && !ConsoleReset.blank(panel);
            // the warning lasts only while the button stays in view and has something to do
            if (!resetButton.visible || !resetButton.active)
                resetArmed = false;
            if (resetArmed != resetShownArmed) {
                resetShownArmed = resetArmed;
                resetButton.setMessage(resetArmed
                        ? Component.translatable("gui.create_controlling.reset.confirm").withStyle(ChatFormatting.RED)
                        : Component.translatable("gui.create_controlling.reset"));
            }
            Component tooltip = resetTooltip(panel);
            if (!tooltip.equals(resetShownTooltip)) {
                resetShownTooltip = tooltip;
                resetButton.tooltip(tooltip);
            }
        }
        if (clearButton != null)
            clearButton.active = !blueprintLayout.isBlank();
        if (saveButton != null)
            saveButton.active = !blueprintLayout.isBlank();
        if (nameBox != null)
            nameBox.visible = element == null && !painting;
        if (wrapButton != null && element instanceof LabelElement label) {
            wrapButton.setMessage(Component.translatable(label.wraps()
                    ? "gui.create_controlling.wrap.on" : "gui.create_controlling.wrap.off"));
            wrapButton.setGreen(label.wraps());
        }
        if (glowButton != null && element instanceof LabelElement label) {
            glowButton.setMessage(Component.translatable("gui.create_controlling.glow."
                    + label.glow().name().toLowerCase(java.util.Locale.ROOT)));
            glowButton.setGreen(label.glowing());
        }
        if (plateButton != null && element instanceof LabelElement label)
            plateButton.setGreen(label.hasBackplate());
        if (plateColorButton != null)
            plateColorButton.visible = element instanceof LabelElement label && label.hasBackplate();
        boolean shapeable = panel != null;
        if (angleSlider != null) {
            angleSlider.visible = shapeable;
            if (panel != null && !held(angleSlider))
                angleSlider.sync(panel.shape().angle());
        }
        if (frontSlider != null) {
            frontSlider.visible = shapeable;
            if (panel != null && !held(frontSlider))
                frontSlider.sync(panel.shape().frontHeight());
        }
        if (sideButton != null) {
            sideButton.visible = corner() != null;
            if (sideButton.visible)
                sideButton.setMessage(sideName());
        }
        if (doorButton != null && panel != null)
            doorButton.setMessage(Component.translatable("gui.create_controlling.doors." + panel.doorStyle().id()));
        if (slopeButton != null && panel != null)
            slopeButton.setMessage(Component.translatable(wallReversed(panel)
                    ? "gui.create_controlling.raised_edge.bottom" : "gui.create_controlling.raised_edge.top"));
        // while the chooser is open, nothing of the designer shows
        if (choosing)
            children().forEach(child -> {
                if (child instanceof AbstractWidget widget)
                    widget.visible = false;
            });
    }

    private int optionWidth() {
        return optionBar.max > 0 ? COLUMN - 2 - BAR_WIDTH - 2 : COLUMN - 2;
    }

    static final class ScrollBar {
        int x, y, width, height;
        float offset, max, view, content;
        boolean dragging;
        private double grab;
        private boolean whole;

        void place(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        void size(float content, float view) {
            this.content = content;
            this.view = view;
            this.max = Math.max(0, content - view);
            this.whole = false;
            scrollTo(offset);
        }

        void steps(int last, float view, float content) {
            this.content = Math.max(view, content);
            this.view = view;
            this.max = last;
            this.whole = true;
            scrollTo(offset);
        }

        void scrollTo(float value) {
            offset = Mth.clamp(whole ? Math.round(value) : value, 0, max);
        }

        int thumbHeight() {
            return content <= view ? height : Math.max(10, Math.round(height * view / content));
        }

        int thumbY() {
            return y + (max <= 0 ? 0 : Math.round((height - thumbHeight()) * offset / max));
        }

        boolean over(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }

        boolean press(double mouseX, double mouseY) {
            if (max <= 0 || !over(mouseX, mouseY))
                return false;
            int top = thumbY(), size = thumbHeight();
            grab = mouseY >= top && mouseY < top + size ? mouseY - top : size / 2.0;
            dragging = true;
            drag(mouseY);
            return true;
        }

        boolean drag(double mouseY) {
            if (!dragging)
                return false;
            int free = height - thumbHeight();
            if (free > 0)
                scrollTo((float) ((mouseY - grab - y) / free * max));
            return true;
        }

        boolean release() {
            boolean was = dragging;
            dragging = false;
            return was;
        }

        void draw(GuiGraphics graphics, CasingTheme theme, int mouseX, int mouseY) {
            if (max <= 0)
                return;
            ConsoleGui.field(graphics, theme, x, y, width, height);
            int top = thumbY(), size = thumbHeight();
            boolean lit = dragging || (mouseX >= x && mouseX < x + width && mouseY >= top && mouseY < top + size);
            ConsoleGui.button(graphics, theme, x, top, width, size, lit, false, true);
        }
    }

    private static String formatPx(float px) {
        return px == Math.floor(px) ? Integer.toString((int) px) : String.format("%.1f", px);
    }

    /** A hint of what each swatch is: a dot, a bar, a needle line. */
    private void drawGlyph(GuiGraphics graphics, PanelElement e, int x0, int y0, int x1, int y1) {
        int cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
        ComponentRenderer<PanelElement> custom = ConsoleClientApi.rendererFor(e.type());
        if (custom != null) {
            custom.designerGlyph(e, graphics, x0, y0, x1, y1);
            return;
        }
        if (e instanceof AnalogElement analog) {
            int fill = Math.round((x1 - x0 - 4) * analog.value() / 15f);
            graphics.fill(x0 + 2, y1 - 3, x0 + 2 + fill, y1 - 2, StyleColor.PART_MARK_LIGHT.argb());
        } else if (e instanceof dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement actors) {
            // the square button with the filter's item on it, and an arrow either side in the part's colour, bright while stopped
            // laid out as on the console: a quarter of the width to each arrow, the button between them
            int quarter = (x1 - x0) / 4;
            int arrow = argb(actors.color(), actors.running() ? 0.4f : 1.0f);
            graphics.fill(x0 + 3, y0 + 4, x0 + quarter - 3, y1 - 4, arrow);
            graphics.fill(x1 - quarter + 3, y0 + 4, x1 - 3, y1 - 4, arrow);
            graphics.fill(x0 + quarter, y0 + 1, x1 - quarter, y1 - 1, StyleColor.PART_PLAIN.argb());
            frame(graphics, x0 + quarter, y0 + 1, x1 - quarter, y1 - 1, StyleColor.PART_MARK_LIGHT.argb());
            if (!actors.filter().isEmpty())
                graphics.renderItem(actors.filter(), cx - 8, cy - 8);
        } else if (e instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement placard) {
            frame(graphics, x0 + 2, y0 + 2, x1 - 2, y1 - 2, StyleColor.PART_MARK_LIGHT.argb());
            if (!placard.item().isEmpty())
                graphics.renderItem(placard.item(), cx - 8, cy - 8);
        } else if (e instanceof dev.mccastle91.createcontrolling.panel.element.FloorGaugeElement) {
            // the dial's arc as three marks, and the needle resting at the bottom floor
            int py = y1 - 8;
            graphics.fill(x0 + 6, py - 4, x0 + 8, py - 2, StyleColor.PART_MARK_DARK.argb());
            graphics.fill(cx - 1, y0 + 6, cx + 1, y0 + 9, StyleColor.PART_MARK_DARK.argb());
            graphics.fill(x1 - 8, py - 4, x1 - 6, py - 2, StyleColor.PART_MARK_DARK.argb());
            graphics.fill(x0 + 10, py - 1, cx, py + 1, StyleColor.NEEDLE.argb());
        } else if (e instanceof dev.mccastle91.createcontrolling.panel.element.FloorButtonElement floor) {
            graphics.drawCenteredString(font, Integer.toString(floor.floor()), cx, cy - 4, StyleColor.TEXT.argb());
        } else if (e instanceof SwitchElement toggle) {
            graphics.fill(cx - 1, toggle.isOn() ? y0 + 2 : cy, cx + 1, toggle.isOn() ? cy : y1 - 2, StyleColor.PART_MARK_DARK.argb());
        } else if (e instanceof CoveredSwitchElement covered) {
            // the lever as on a toggle switch, inside a ring while the guard is down
            graphics.fill(cx - 1, covered.isOn() ? y0 + 4 : cy, cx + 1, covered.isOn() ? cy : y1 - 4, StyleColor.PART_MARK_DARK.argb());
            if (!covered.isGuardOpen())
                frame(graphics, x0 + 2, y0 + 2, x1 - 2, y1 - 2, StyleColor.PART_MARK_DARK.argb());
        } else if (e instanceof LatchingButtonElement latching && latching.isOn()) {
            graphics.fill(cx - 2, cy - 2, cx + 2, cy + 2, StyleColor.PART_MARK_LIGHT.argb());
        } else if (e instanceof ReceiverElement receiver) {
            graphics.drawCenteredString(font, Integer.toString(receiver.displayStrength()), cx, cy - 4, StyleColor.TEXT.argb());
        } else if (e instanceof ReadoutElement readout) {
            int rowHeight = (y1 - y0) / readout.rows();
            for (int row = 0; row < readout.rows(); row++)
                graphics.drawCenteredString(font, lineName(readout.line(row)), cx,
                        y0 + row * rowHeight + (rowHeight - 8) / 2, StyleColor.TEXT.argb());
        }
    }

    private void drawLabel(GuiGraphics graphics, LabelElement label, int x0, int y0, int x1, int y1) {
        // Mirrors the face renderer: one font line per text line of the footprint
        float pad = label.platePad() * SCALE;
        float rowHeight = (y1 - y0 - 2 * pad) / label.lines();
        float k = rowHeight / font.lineHeight;
        float margin = label.textMargin() * SCALE;
        if (label.hasBackplate()) {
            // the plate as on the console: its colour inside a thin border, a rivet in each corner
            int trim = StyleColor.PART_GAUGE.argb();
            graphics.fill(x0, y0, x1, y1, trim);
            graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, 0xFF000000 | McCompat.dyeRgb(label.plateColor()));
            for (int corner = 0; corner < 4; corner++) {
                int rx = (corner & 1) == 0 ? x0 + 2 : x1 - 3, ry = (corner & 2) == 0 ? y0 + 2 : y1 - 3;
                graphics.fill(rx, ry, rx + 1, ry + 1, trim);
            }
        }
        int row = 0;
        for (String line : LabelText.lines(font, label)) {
            float textWidth = font.width(line) * k;
            float textX = switch (label.alignment()) {
                case LEFT -> x0 + margin;
                case RIGHT -> x1 - textWidth - margin;
                case CENTER -> x0 + (x1 - x0 - textWidth) / 2f;
            };
            graphics.pose().pushPose();
            graphics.pose().translate(textX, y0 + pad + (row + 0.12f) * rowHeight, 0);
            graphics.pose().scale(k, k, 1f);
            graphics.drawString(font, line, 0, 0, 0xFF000000 | label.color(), false);
            graphics.pose().popPose();
            row++;
        }
    }

    /** A frequency slot: an item slot ringed in its link colour, brighter while lit. */
    private void frequencySlot(GuiGraphics graphics, int x, int y, int slot, boolean lit, ItemStack stack) {
        StyleColor ring = isFilter(selected(), slot) ? (lit ? StyleColor.PART_GAUGE_ACTIVE : StyleColor.PART_GAUGE)
                : (lit ? FREQ_COLORS_LIT : FREQ_COLORS)[slot % 2];
        graphics.fill(x, y, x + 18, y + 18, ring.argb());
        ConsoleGui.slot(graphics, theme(), x + 1, y + 1, 16);
        if (!stack.isEmpty())
            graphics.renderItem(stack, x + 1, y + 1);
    }

    private void renderFrequencySlots(GuiGraphics graphics, PanelElement element, int mouseX, int mouseY) {
        if (element instanceof dev.mccastle91.createcontrolling.panel.element.ActorSwitchElement) {
            Component actors = Component.translatable("gui.create_controlling.actor_slot");
            graphics.drawString(font, actors, sideX + COLUMN - 2 - font.width(actors), freqLabelY, theme().accent);
        }
        for (int slot = firstSlot(element); slot < slotCount(element); slot++) {
            int x = sideSlotX(slot);
            boolean hovered = mouseX >= x && mouseX < x + 18 && mouseY >= freqSlotY && mouseY < freqSlotY + 18;
            ItemStack stack = slotStack(element, slot);
            frequencySlot(graphics, x, freqSlotY, slot, hovered, stack);
            if (hovered && colorTarget == null) {
                if (!stack.isEmpty())
                    graphics.renderTooltip(font, stack, mouseX, mouseY);
                else if (isFilter(element, slot) || hasExtraLinks(element) || element instanceof dev.mccastle91.createcontrolling.panel.element.PlacardElement)
                    graphics.renderTooltip(font, slotHint(element, slot), mouseX, mouseY);
            }
        }
    }

    /**
     * The frequency chooser: the element's two slots, in their link colours,
     * in a small window over Create's inventory panel. Items are dragged from
     * the inventory (or from JEI) onto a slot; only the slots take them.
     */
    private void renderChooser(GuiGraphics graphics, CasingTheme theme, PanelElement element, int mouseX, int mouseY) {
        if (minecraft == null || minecraft.player == null)
            return;
        int ox = chooserX(), oy = chooserY();
        ConsoleGui.window(graphics, font, theme, Component.translatable("gui.create_controlling.pick_frequency"),
                ox, oy, CHOOSER_WIDTH, CHOOSER_WINDOW_HEIGHT);
        (overDoneButton(mouseX, mouseY) ? AllGuiTextures.BUTTON_HOVER : AllGuiTextures.BUTTON)
                .render(graphics, chooserDoneX(), chooserDoneY());
        AllIcons.I_CONFIRM.render(graphics, chooserDoneX() + 1, chooserDoneY() + 1);

        boolean dragging = !carried.isEmpty();
        int hoveredSlot = chooserSlotAt(mouseX, mouseY);
        for (int slot = firstSlot(element); slot < slotCount(element); slot++) {
            int x = chooserSlotX(slot), y = oy + CHOOSER_SLOTS_Y;
            ItemStack stack = slotStack(element, slot);
            boolean takes = dragging && slotTakes(element, slot, carried);
            frequencySlot(graphics, x, y, slot, takes || !dragging && slot == hoveredSlot, stack);
            if (takes && slot == hoveredSlot)
                graphics.fill(x + 1, y + 1, x + 17, y + 17, StyleColor.SLOT_DROP.argb());
        }

        int inventoryY = oy + CHOOSER_INVENTORY_Y;
        AllGuiTextures.PLAYER_INVENTORY.render(graphics, ox, inventoryY);
        graphics.drawString(font, Component.translatable("container.inventory"), ox + 8, inventoryY + 6,
                StyleColor.PANEL_TEXT.argb(), false);
        ItemStack hoveredItem = ItemStack.EMPTY;
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 9; column++) {
                int x = chooserCellX(column), y = chooserCellY(row);
                boolean hovered = mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 18;
                ItemStack stack = minecraft.player.getInventory().getItem(inventoryIndex(row, column));
                if (!stack.isEmpty()) {
                    graphics.renderItem(stack, x + 1, y + 1);
                    if (hovered)
                        hoveredItem = stack;
                }
                if (hovered && !dragging)
                    graphics.fill(x + 1, y + 1, x + 17, y + 17, StyleColor.SLOT_HOVER.argb());
            }
        }

        if (dragging) {
            // the carried item rides on the cursor, above everything else
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            graphics.renderItem(carried, mouseX - 8, mouseY - 8);
            graphics.pose().popPose();
        } else if (hoveredSlot >= 0) {
            ItemStack stack = slotStack(element, hoveredSlot);
            if (stack.isEmpty())
                graphics.renderTooltip(font, slotHint(element, hoveredSlot), mouseX, mouseY);
            else
                graphics.renderTooltip(font, stack, mouseX, mouseY);
        } else if (overDoneButton(mouseX, mouseY)) {
            graphics.renderTooltip(font, Component.translatable("gui.create_controlling.done"), mouseX, mouseY);
        } else if (!hoveredItem.isEmpty()) {
            graphics.renderTooltip(font, hoveredItem, mouseX, mouseY);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * The console's angle, 0-45°: free to set anywhere, but snaps to the
     * 0/15/30/45° presets when dragged near one. Sends on every whole-degree
     * change, so the console tilts live behind the screen.
     */
    private final class AngleSlider extends AbstractSliderButton {

        private static final float SNAP_TOLERANCE = 2f;
        private float sentAngle = Float.NaN;

        AngleSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), 0);
            updateMessage();
        }

        /** On a corner, the angles a part on it leaves reachable ({lowest, highest}); null for the whole range. */
        @org.jetbrains.annotations.Nullable
        private float[] range() {
            float[][] ranges = shapeRanges();
            return ranges == null ? null : ranges[0];
        }

        float angle() {
            float raw = (float) (value * ConsoleShape.MAX_ANGLE);
            float angle = ConsoleShape.snapAngle(Math.round(raw), SNAP_TOLERANCE);
            // a corner's handle stops where a part would cut into the crease (PanelLayout.limitAngle)
            float[] range = range();
            return range == null ? angle : Mth.clamp(angle, range[0], range[1]);
        }

        void sync(float angle) {
            value = Mth.clamp(angle / ConsoleShape.MAX_ANGLE, 0, 1);
            sentAngle = angle;
            setMessage(text(angle));
        }

        @Override
        protected void updateMessage() {
            setMessage(text(angle()));
        }

        /** The angle on the handle: whole degrees, or the half degree a corner's limit may stop on. */
        private Component text(float angle) {
            float halves = Math.round(angle * 2) / 2f;
            return Component.translatable("gui.create_controlling.angle", formatPx(halves));
        }

        /**
         * Create's value bar (the one a wrench-held scroll opens): a dark
         * track notched at the presets, and a brass cursor carrying the value.
         */
        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x0 = getX(), x1 = x0 + width, y = getY(), top = y + 3;
            CasingTheme theme = theme();
            ConsoleGui.sliderTrack(graphics, theme, x0, top, width);
            // the handle's centre runs 4 px inside each end, as the vanilla slider's does
            for (float preset : ConsoleShape.PRESETS) {
                int notch = x0 + 4 + Math.round(preset / ConsoleShape.MAX_ANGLE * (width - 8));
                graphics.fill(notch, top + 1, notch + 1, top + 7, StyleColor.SLIDER_NOTCH.argb());
            }
            // on a corner, the angles that would cut a part into the crease are hatched, as the front slider's are
            float[] range = range();
            if (range != null) {
                int lowest = x0 + 4 + Math.round(range[0] / ConsoleShape.MAX_ANGLE * (width - 8));
                int highest = x0 + 4 + Math.round(range[1] / ConsoleShape.MAX_ANGLE * (width - 8));
                if (range[0] > 0)
                    ConsoleGui.sliderBlocked(graphics, theme, x0 + 1, top, lowest - x0 - 1);
                if (range[1] < ConsoleShape.MAX_ANGLE)
                    ConsoleGui.sliderBlocked(graphics, theme, highest + 1, top, x1 - 1 - highest - 1);
            }
            Component text = getMessage();
            int cursorWidth = font.width(text) + 10;
            int center = x0 + 4 + (int) Math.round(value * (width - 8));
            int cx = Mth.clamp(center - cursorWidth / 2, x0, x1 - cursorWidth);
            ConsoleGui.sliderHandle(graphics, theme, cx, y, cursorWidth, isHovered() || held(this));
            graphics.drawString(font, text, cx + 5, y + 3, StyleColor.SLIDER_TEXT.argb(), false);
        }

        // once let go, the handle settles onto the snapped angle with the next sync (see updateVisibility)
        @Override
        protected void applyValue() {
            float angle = angle();
            // the handle can't be left past a corner's limit
            float[] range = range();
            if (range != null)
                value = Mth.clamp(value, range[0] / ConsoleShape.MAX_ANGLE, range[1] / ConsoleShape.MAX_ANGLE);
            if (angle == sentAngle)
                return;
            sentAngle = angle;
            PanelBlockEntity panel = panel();
            if (panel != null)
                sendShape(angle, panel.shape().frontHeight(), wallReversed(panel));
        }
    }

    /**
     * The height of the console's front edge, in half pixels on a scale of the
     * whole block (0-16 px), so a place on the track always means the same
     * height. What the console's angle rules out is hatched, and the handle
     * stops there: a steep console leaves little room, and a flat one can't
     * be thinner than a pixel. Sends each change, so the console grows live
     * behind the screen.
     */
    private final class FrontSlider extends AbstractSliderButton {

        private float sentFront = Float.NaN;

        FrontSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), 0);
            updateMessage();
        }

        /** The console's angle, which decides how far the handle may go. */
        private float consoleAngle() {
            PanelBlockEntity panel = panel();
            return panel == null ? 0f : panel.shape().angle();
        }

        /** The highest the front may go at {@code angle}: a half panel's slope rises over its own depth. */
        private float maxFront(float angle) {
            PanelBlockEntity panel = panel();
            return ConsoleShape.maxFront(angle, panel == null ? ConsoleShape.BLOCK_PX : panel.shape().depth());
        }

        /** The lowest the front may go: a flat console's least thickness, or a corner's limit (PanelLayout.limitFront). */
        private float minFront(float angle) {
            float[][] ranges = shapeRanges();
            return Math.max(ConsoleShape.minFront(angle), ranges == null ? 0f : ranges[1][0]);
        }

        /** As {@link #minFront}, the highest: what the angle leaves, and on a corner what its parts leave. */
        private float maxFrontHere(float angle) {
            float[][] ranges = shapeRanges();
            return Math.min(maxFront(angle), ranges == null ? ConsoleShape.BLOCK_PX : ranges[1][1]);
        }

        float front() {
            float angle = consoleAngle();
            return Mth.clamp(snap((float) (value * ConsoleShape.BLOCK_PX)), minFront(angle), maxFrontHere(angle));
        }

        void sync(float front) {
            value = Mth.clamp(front / ConsoleShape.BLOCK_PX, 0, 1);
            sentFront = front;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(formatPx(front())));
        }

        private int trackX(float px) {
            return getX() + 4 + Math.round(px / ConsoleShape.BLOCK_PX * (width - 8));
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x0 = getX(), x1 = x0 + width, y = getY(), top = y + 3;
            CasingTheme theme = theme();
            ConsoleGui.sliderTrack(graphics, theme, x0, top, width);
            for (int quarter = 0; quarter <= 4; quarter++) {
                int notch = trackX(quarter * ConsoleShape.BLOCK_PX / 4);
                graphics.fill(notch, top + 1, notch + 1, top + 7, StyleColor.SLIDER_NOTCH.argb());
            }
            float angle = consoleAngle();
            int lowest = trackX(minFront(angle)), highest = trackX(maxFrontHere(angle));
            if (minFront(angle) > 0)
                ConsoleGui.sliderBlocked(graphics, theme, x0 + 1, top, lowest - x0 - 1);
            if (maxFrontHere(angle) < ConsoleShape.BLOCK_PX)
                ConsoleGui.sliderBlocked(graphics, theme, highest + 1, top, x1 - 1 - highest - 1);
            Component text = getMessage();
            int cursorWidth = font.width(text) + 10;
            int cx = Mth.clamp(trackX(front()) - cursorWidth / 2, x0, x1 - cursorWidth);
            ConsoleGui.sliderHandle(graphics, theme, cx, y, cursorWidth, isHovered() || held(this));
            graphics.drawString(font, text, cx + 5, y + 3, StyleColor.SLIDER_TEXT.argb(), false);
        }

        @Override
        protected void applyValue() {
            float front = front();
            // the handle can't be left in the hatching; inside its room the raw place is kept,
            // so the arrow keys' small steps still add up to the next half pixel
            float angle = consoleAngle();
            value = Mth.clamp(value, minFront(angle) / ConsoleShape.BLOCK_PX,
                    maxFrontHere(angle) / ConsoleShape.BLOCK_PX);
            if (front == sentFront)
                return;
            sentFront = front;
            PanelBlockEntity panel = panel();
            if (panel != null)
                sendShape(panel.shape().angle(), front, wallReversed(panel));
        }
    }

    /**
     * How long one blink or pulse of the selected lamp lasts, in tenths of a
     * second, with the time on the handle: the shortest at the left end, the
     * longest at the right. Sends each change, so the lamp on
     * the console behind the screen changes its pace as the handle moves.
     */
    private final class CycleSlider extends AbstractSliderButton {

        private static final int STEPS = (LampElement.MAX_CYCLE - LampElement.MIN_CYCLE) / LampElement.CYCLE_STEP;
        private int sentCycle = -1;

        CycleSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty(), 0);
            updateMessage();
        }

        /** The cycle the handle stands on, in ticks: the shortest at the left end, the longest at the right. */
        int cycle() {
            return LampElement.MIN_CYCLE + (int) Math.round(value * STEPS) * LampElement.CYCLE_STEP;
        }

        void sync(int cycle) {
            value = Mth.clamp((cycle - LampElement.MIN_CYCLE) / (double) (LampElement.MAX_CYCLE - LampElement.MIN_CYCLE), 0, 1);
            sentCycle = cycle;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("gui.create_controlling.lamp_cycle",
                    String.format(java.util.Locale.ROOT, "%.1f", cycle() / 20f)));
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x0 = getX(), x1 = x0 + width, y = getY(), top = y + 3;
            CasingTheme theme = theme();
            ConsoleGui.sliderTrack(graphics, theme, x0, top, width);
            // a notch at each whole second
            for (int cycle = 20; cycle <= LampElement.MAX_CYCLE; cycle += 20) {
                int notch = x0 + 4 + Math.round((cycle - LampElement.MIN_CYCLE)
                        / (float) (LampElement.MAX_CYCLE - LampElement.MIN_CYCLE) * (width - 8));
                graphics.fill(notch, top + 1, notch + 1, top + 7, StyleColor.SLIDER_NOTCH.argb());
            }
            Component text = getMessage();
            int cursorWidth = font.width(text) + 10;
            int center = x0 + 4 + (int) Math.round(value * (width - 8));
            int cx = Mth.clamp(center - cursorWidth / 2, x0, x1 - cursorWidth);
            ConsoleGui.sliderHandle(graphics, theme, cx, y, cursorWidth, isHovered() || held(this));
            graphics.drawString(font, text, cx + 5, y + 3, StyleColor.SLIDER_TEXT.argb(), false);
        }

        @Override
        protected void applyValue() {
            int cycle = cycle();
            if (cycle == sentCycle)
                return;
            sentCycle = cycle;
            if (selected() instanceof LampElement)
                sendOption("lamp_cycle", tag -> tag.putInt("Value", cycle));
        }
    }
}
