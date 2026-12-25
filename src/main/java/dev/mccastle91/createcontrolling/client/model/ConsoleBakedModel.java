package dev.mccastle91.createcontrolling.client.model;

import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.content.decoration.copycat.FilteredBlockAndTintGetter;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import dev.mccastle91.createcontrolling.panel.CabinetGeometry;
import dev.mccastle91.createcontrolling.panel.CabinetKind;
import dev.mccastle91.createcontrolling.panel.ConsoleCasing;
import dev.mccastle91.createcontrolling.panel.DoorStyle;
import dev.mccastle91.createcontrolling.panel.ConsoleOrientation;
import dev.mccastle91.createcontrolling.panel.ConsoleShape;
import dev.mccastle91.createcontrolling.panel.CreatePanelBlockEntity;
import dev.mccastle91.createcontrolling.panel.PanelBlock;
import dev.mccastle91.createcontrolling.util.McCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import org.jetbrains.annotations.Nullable;
//? if neoforge {
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
//?} else {
/*import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.model.data.ModelProperty;
*///?}

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The console body. Swapped in for the block's JSON model at bake time; the
 * JSON model still supplies particle texture, item transforms and render
 * type. Shape and casing come from the block entity as model data, edge
 * connections from the blockstate. Meshes are cached per distinct console —
 * in practice a handful of keys.
 *
 * A copycat console's body wears the textures of the block it copies (see
 * {@link ConsoleMesh.Skin}): one sprite and tint per layer of each of that
 * block's faces, stretched over the wedge. That block may draw in another
 * render layer than the console's own solid one (glass, leaves), so the
 * console then draws in both, and each layer gets a mesh of its own.
 */
public class ConsoleBakedModel extends BakedModelWrapper<BakedModel> {

    private static final ResourceLocation GLASS = McCompat.id("minecraft", "block/glass");
    private static final ResourceLocation PLATE = McCompat.id("create_controlling", "block/console_plate");

    /** The layer a bare copycat console's frame draws in, as Create's copycats do. */
    private static final ChunkRenderTypeSet BARE_COPYCAT = ChunkRenderTypeSet.of(RenderType.cutoutMipped());

    /** @param layer the render layer the mesh is for; null for all of it at once (items, plain renderers) */
    /**
     * @param context the copied block's own model data for this spot in the world (its connected
     *                textures), or null if it has none. Compared by identity: it is made anew
     *                each time the chunk is rebuilt
     */
    private record Key(ConsoleOrientation orientation, ConsoleShape shape, ConsoleCasing casing,
                       ConsoleMesh.Connections connections, @Nullable BlockState material,
                       @Nullable DyeColor plate, @Nullable RenderType layer, @Nullable ModelData context,
                       @Nullable CabinetKind cabinet, DoorStyle doors, boolean open, boolean windowed,
                       boolean lock, int slot, @Nullable CornerMesh.Corner corner,
                       java.util.Set<ConsoleMesh.Seam> seams) {
    }

    /**
     * The tint indices of a block's other consoles are raised by their slot
     * times this: the block has one colour handler, which has to know whose
     * copied block a quad shows. The first console's stay as they are.
     */
    public static final int SLOT_TINT = 1 << 16;

    /**
     * What the copied block's model was told about its surroundings: Create's
     * connected textures (and any mod's that work through model data) read
     * which neighbours they join from it.
     */
    public static final ModelProperty<ModelData> WRAPPED_DATA = new ModelProperty<>();

    /** Where a console's walls go on into those of others in its block; absent on one that is alone in it. */
    private static final ModelProperty<java.util.Set<ConsoleMesh.Seam>> SEAMS = new ModelProperty<>();

    /**
     * The last mesh built with a context. Such meshes can't go in the cache
     * (every rebuild brings a new context, so it would only grow), but one
     * rebuild asks for the same mesh once per side, back to back: one for
     * each console of the block, by its slot (0 for the first).
     */
    private final ThreadLocal<Object[][]> lastWithContext = ThreadLocal.withInitial(
            () -> new Object[dev.mccastle91.createcontrolling.panel.PanelBlockEntity.MAX_PIECES + 1][]);

    private final Map<Key, ConsoleMesh.Mesh> cache = new ConcurrentHashMap<>();
    private final Map<ConsoleCasing, TextureAtlasSprite> casingSprites = new EnumMap<>(ConsoleCasing.class);
    private TextureAtlasSprite plateSprite;
    private final Map<DyeColor, TextureAtlasSprite> dyedPlateSprites = new EnumMap<>(DyeColor.class);
    /** The casing of this model's block before its block entity says otherwise, and of its item. */
    private final ConsoleCasing defaultCasing;
    /** The cabinet this model's block is, or null for an ordinary console. */
    @Nullable
    private final CabinetKind cabinet;
    /** The shape the item shows: a new console of this block on a floor (a half panel is half deep). */
    private final ConsoleShape itemShape;
    /** The corner the item shows, or null for a console that is not a corner. */
    @Nullable
    private final CornerMesh.Corner itemCorner;

    public ConsoleBakedModel(BakedModel original, ConsoleCasing defaultCasing, @Nullable CabinetKind cabinet) {
        this(original, defaultCasing, cabinet, cabinet != null ? cabinet.shape() : ConsoleShape.DEFAULT);
    }

    public ConsoleBakedModel(BakedModel original, ConsoleCasing defaultCasing, @Nullable CabinetKind cabinet, ConsoleShape itemShape) {
        this(original, defaultCasing, cabinet, itemShape, null);
    }

    public ConsoleBakedModel(BakedModel original, ConsoleCasing defaultCasing, @Nullable CabinetKind cabinet, ConsoleShape itemShape,
                             @Nullable CornerMesh.Corner itemCorner) {
        super(original);
        this.defaultCasing = defaultCasing;
        this.cabinet = cabinet;
        this.itemShape = itemShape;
        this.itemCorner = itemCorner;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
        return getQuads(state, side, rand, ModelData.EMPTY, null);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand,
                                    ModelData data, @Nullable RenderType renderType) {
        List<BakedQuad> own = ownQuads(state, side, data, renderType, 0);
        List<CreatePanelBlockEntity.PieceModel> pieces = data.get(CreatePanelBlockEntity.PIECES_PROPERTY);
        if (state == null || pieces == null)
            return own;
        List<BakedQuad> all = new java.util.ArrayList<>(own);
        for (CreatePanelBlockEntity.PieceModel piece : pieces)
            all.addAll(ownQuads(piece.state(), side, piece.data(), renderType, piece.slot()));
        return all;
    }

    private List<BakedQuad> ownQuads(@Nullable BlockState state, @Nullable Direction side, ModelData data,
                                     @Nullable RenderType renderType, int slot) {
        Key key = keyFor(state, data, renderType, slot);
        ConsoleMesh.Mesh mesh;
        if (key.context() == null) {
            mesh = cache.computeIfAbsent(key, this::build);
        } else {
            Object[] last = lastWithContext.get()[slot];
            if (last != null && key.equals(last[0])) {
                mesh = (ConsoleMesh.Mesh) last[1];
            } else {
                mesh = build(key);
                lastWithContext.get()[slot] = new Object[] { key, mesh };
            }
        }
        if (side == null)
            return mesh.quads();
        return side == mesh.bottomSide() ? mesh.bottom() : List.of();
    }

    /**
     * Renderers that draw a level of their own (Ponder scenes, schematics)
     * may not keep model data per position; ask the console itself then.
     */
    @Override
    public ModelData getModelData(net.minecraft.world.level.BlockAndTintGetter level, net.minecraft.core.BlockPos pos,
                                  BlockState state, ModelData data) {
        if (!data.has(CreatePanelBlockEntity.SHAPE_PROPERTY)
                && level.getBlockEntity(pos) instanceof CreatePanelBlockEntity console)
            data = console.getModelData();
        data = withSeams(state, data);
        List<CreatePanelBlockEntity.PieceModel> pieces = data.get(CreatePanelBlockEntity.PIECES_PROPERTY);
        if (pieces != null && level.getBlockEntity(pos) instanceof CreatePanelBlockEntity console) {
            List<CreatePanelBlockEntity.PieceModel> wrapped = new java.util.ArrayList<>(pieces.size());
            for (CreatePanelBlockEntity.PieceModel piece : pieces) {
                var self = console.piece(piece.slot());
                wrapped.add(self == null ? piece : new CreatePanelBlockEntity.PieceModel(piece.slot(), piece.state(),
                        withCopiedData(level, pos, piece.state(), piece.data(), self)));
            }
            data = data.derive().with(CreatePanelBlockEntity.PIECES_PROPERTY, wrapped).build();
        }
        return withCopiedData(level, pos, state, data, null);
    }

    /** Tells the consoles of a shared block where their walls meet: worked out once here, not for every side drawn. */
    private static ModelData withSeams(BlockState state, ModelData data) {
        List<CreatePanelBlockEntity.PieceModel> pieces = data.get(CreatePanelBlockEntity.PIECES_PROPERTY);
        if (pieces == null)
            return data;
        List<ConsoleMesh.Body> bodies = new java.util.ArrayList<>(pieces.size() + 1);
        bodies.add(body(state, data));
        for (CreatePanelBlockEntity.PieceModel piece : pieces)
            bodies.add(body(piece.state(), piece.data()));
        List<java.util.Set<ConsoleMesh.Seam>> seams = ConsoleMesh.seams(bodies);
        List<CreatePanelBlockEntity.PieceModel> told = new java.util.ArrayList<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            CreatePanelBlockEntity.PieceModel piece = pieces.get(i);
            told.add(new CreatePanelBlockEntity.PieceModel(piece.slot(), piece.state(),
                    piece.data().derive().with(SEAMS, seams.get(i + 1)).build()));
        }
        return data.derive().with(SEAMS, seams.get(0)).with(CreatePanelBlockEntity.PIECES_PROPERTY, told).build();
    }

    private static ConsoleMesh.Body body(BlockState state, ModelData data) {
        ConsoleShape shape = data.get(CreatePanelBlockEntity.SHAPE_PROPERTY);
        ConsoleCasing casing = data.get(CreatePanelBlockEntity.CASING_PROPERTY);
        // a copycat's texture, its bare frame included, is laid by its place in the block and runs through by itself
        boolean skinned = casing == ConsoleCasing.COPYCAT || data.get(CreatePanelBlockEntity.MATERIAL_PROPERTY) != null;
        return new ConsoleMesh.Body(ConsoleOrientation.of(state), shape == null ? PanelBlock.defaultShape(state) : shape,
                ConsoleMesh.Connections.of(state), CornerMesh.Corner.of(state), skinned ? null : casing);
    }

    private static ModelData withCopiedData(net.minecraft.world.level.BlockAndTintGetter level, net.minecraft.core.BlockPos pos,
                                            BlockState state, ModelData data,
                                            @Nullable dev.mccastle91.createcontrolling.panel.PanelBlockEntity self) {
        BlockState material = data.get(CreatePanelBlockEntity.MATERIAL_PROPERTY);
        if (material == null || !(state.getBlock() instanceof PanelBlock block))
            return data;
        // a copied block is asked what it would look like here, with only the consoles
        // this one is joined to in view: its textures then connect across them, and to nothing else
        ModelData wrapped;
        try {
            wrapped = modelOf(material).getModelData(new FilteredBlockAndTintGetter(level,
                    target -> target.equals(pos) || block.joinedToward(state, self, level, pos, target)) {
                // a block's other consoles ask their neighbours as themselves, not as the first
                @Override
                public BlockState getBlockState(net.minecraft.core.BlockPos target) {
                    return target.equals(pos) ? state : super.getBlockState(target);
                }
            }, pos, material, ModelData.EMPTY);
        } catch (RuntimeException e) {
            // another mod's model that can't cope with being asked about a block that isn't there
            return data;
        }
        if (wrapped == null || wrapped == ModelData.EMPTY)
            return data;
        return data.derive().with(WRAPPED_DATA, wrapped).build();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        ChunkRenderTypeSet own = ownRenderTypes(state, rand, data);
        List<CreatePanelBlockEntity.PieceModel> pieces = data.get(CreatePanelBlockEntity.PIECES_PROPERTY);
        if (pieces != null)
            for (CreatePanelBlockEntity.PieceModel piece : pieces)
                own = ChunkRenderTypeSet.union(own, ownRenderTypes(piece.state(), rand, piece.data()));
        return own;
    }

    private ChunkRenderTypeSet ownRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        ChunkRenderTypeSet own = super.getRenderTypes(state, rand, data);
        // glazed doors draw their glass in the cut-out layer
        if (cabinet != null && Boolean.TRUE.equals(data.get(CreatePanelBlockEntity.WINDOW_PROPERTY)))
            own = ChunkRenderTypeSet.union(own, BARE_COPYCAT);
        BlockState material = data.get(CreatePanelBlockEntity.MATERIAL_PROPERTY);
        if (material != null)
            return ChunkRenderTypeSet.union(own, modelOf(material).getRenderTypes(material, rand, wrappedData(data)));
        ConsoleCasing casing = data.get(CreatePanelBlockEntity.CASING_PROPERTY);
        if ((casing == null ? defaultCasing : casing) == ConsoleCasing.COPYCAT)
            return ChunkRenderTypeSet.union(own, BARE_COPYCAT);
        return own;
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        BlockState material = data.get(CreatePanelBlockEntity.MATERIAL_PROPERTY);
        return material == null ? super.getParticleIcon(data) : modelOf(material).getParticleIcon(ModelData.EMPTY);
    }

    // Item rendering swaps in whatever model these return. The wrapper's
    // defaults delegate to the placeholder JSON model, which answers with
    // itself — and it has no quads, so the item would be invisible.

    @Override
    public BakedModel applyTransform(net.minecraft.world.item.ItemDisplayContext context,
                                     com.mojang.blaze3d.vertex.PoseStack poseStack, boolean leftHand) {
        super.applyTransform(context, poseStack, leftHand);
        return this;
    }

    @Override
    public List<BakedModel> getRenderPasses(net.minecraft.world.item.ItemStack stack, boolean fabulous) {
        return List.of(this);
    }

    private Key keyFor(@Nullable BlockState state, ModelData data, @Nullable RenderType layer, int slot) {
        if (state == null) // item: a cabinet is shown shut
            return new Key(ConsoleOrientation.of(AttachFace.FLOOR, Direction.NORTH),
                    itemShape,
                    defaultCasing, ConsoleMesh.Connections.NONE, null, null, null, null, cabinet, DoorStyle.DEFAULT, false, false, false, 0,
                    itemCorner, java.util.Set.of());
        ConsoleShape shape = cabinet != null ? cabinet.shape() : data.get(CreatePanelBlockEntity.SHAPE_PROPERTY);
        DoorStyle doors = data.get(CreatePanelBlockEntity.DOORS_PROPERTY);
        ConsoleCasing casing = data.get(CreatePanelBlockEntity.CASING_PROPERTY);
        if (shape == null)
            shape = PanelBlock.defaultShape(state);
        return new Key(ConsoleOrientation.of(state), shape, casing == null ? defaultCasing : casing,
                ConsoleMesh.Connections.of(state), data.get(CreatePanelBlockEntity.MATERIAL_PROPERTY),
                data.get(CreatePanelBlockEntity.PLATE_PROPERTY), layer, data.get(WRAPPED_DATA),
                cabinet, doors == null ? DoorStyle.DEFAULT : doors,
                state.hasProperty(PanelBlock.OPEN) && state.getValue(PanelBlock.OPEN),
                cabinet != null && Boolean.TRUE.equals(data.get(CreatePanelBlockEntity.WINDOW_PROPERTY)),
                cabinet != null && Boolean.TRUE.equals(data.get(CreatePanelBlockEntity.LOCK_PROPERTY)),
                // only a copied block's colours tell the consoles of a block apart
                data.get(CreatePanelBlockEntity.MATERIAL_PROPERTY) != null ? slot : 0,
                cabinet == null ? CornerMesh.Corner.of(state) : null,
                data.has(SEAMS) ? data.get(SEAMS) : java.util.Set.of());
    }

    private ConsoleMesh.Mesh build(Key key) {
        // the console's own textures are solid; a copied block's go in whichever layers it draws in
        boolean own = key.layer() == null || key.layer() == RenderType.solid();
        BlockState material = key.material();
        ConsoleMesh.Skin skin = null;
        boolean glowing = false;
        if (material != null) {
            ModelData context = key.context() == null ? ModelData.EMPTY : key.context();
            skin = side -> slotTint(layers(material, side, key.layer(), context), key.slot());
            glowing = material.emissiveRendering(net.minecraft.world.level.EmptyBlockGetter.INSTANCE,
                    net.minecraft.core.BlockPos.ZERO);
        } else if (key.casing() == ConsoleCasing.COPYCAT) {
            // bare: Create's copycat frame, cut out so its gaps are open like a copycat's
            boolean cutout = key.layer() == null || key.layer() == RenderType.cutoutMipped();
            List<ConsoleMesh.Layer> frame = cutout
                    ? List.of(new ConsoleMesh.Layer(casingSprite(key.casing()), -1)) : List.of();
            skin = side -> frame;
        }
        // glass is cut out, like the glass block's own
        ConsoleMesh.Cabinet doors = key.cabinet() == null ? null : new ConsoleMesh.Cabinet(key.cabinet(),
                key.doors(), key.open(), sprite(textureId(key.casing().trimTexture())), key.windowed(), sprite(GLASS),
                key.layer() == null || key.layer() == RenderType.cutoutMipped(), key.lock());
        return ConsoleMesh.build(key.orientation(), key.shape(), key.connections(),
                casingSprite(key.casing()), connectedTexture(key.casing()), plateSprite(key.plate()), skin, own,
                glowing, doors, key.corner(), key.seams());
    }

    private static List<ConsoleMesh.Layer> slotTint(List<ConsoleMesh.Layer> layers, int slot) {
        if (slot == 0)
            return layers;
        List<ConsoleMesh.Layer> marked = new java.util.ArrayList<>(layers.size());
        for (ConsoleMesh.Layer layer : layers)
            marked.add(layer.tintIndex() < 0 ? layer
                    : new ConsoleMesh.Layer(layer.sprite(), layer.tintIndex() + slot * SLOT_TINT, layer.map()));
        return marked;
    }

    private static BakedModel modelOf(BlockState material) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModel(material);
    }

    private static ModelData wrappedData(ModelData data) {
        ModelData wrapped = data.get(WRAPPED_DATA);
        return wrapped == null ? ModelData.EMPTY : wrapped;
    }

    /**
     * What a block shows on one side in one render layer: the sprite, tint
     * and texture mapping of each quad its model has there. A model with
     * nothing on that side (not a plain cube) lends its particle texture, in
     * its first layer only.
     */
    public static List<ConsoleMesh.Layer> layers(BlockState material, Direction side, @Nullable RenderType layer) {
        return layers(material, side, layer, ModelData.EMPTY);
    }

    /** @param context the block's own model data for the spot it is shown at (see {@link #WRAPPED_DATA}) */
    public static List<ConsoleMesh.Layer> layers(BlockState material, Direction side, @Nullable RenderType layer,
                                                 ModelData context) {
        BakedModel model = modelOf(material);
        RandomSource rand = RandomSource.create(42L);
        // plain models hand out the same quads whatever layer is asked for, so
        // ask only for the layers the block draws in — or glass comes out solid
        if (layer != null && !model.getRenderTypes(material, rand, context).contains(layer))
            return List.of();
        List<ConsoleMesh.Layer> layers = new java.util.ArrayList<>();
        for (BakedQuad quad : model.getQuads(material, side, rand, context, layer))
            layers.add(layerOf(quad, side));
        if (layers.isEmpty())
            for (BakedQuad quad : model.getQuads(material, null, rand, context, layer))
                if (quad.getDirection() == side)
                    layers.add(layerOf(quad, side));
        if (layers.isEmpty()) {
            List<RenderType> types = model.getRenderTypes(material, rand, context).asList();
            if (layer == null || !types.isEmpty() && types.get(0) == layer)
                layers.add(new ConsoleMesh.Layer(model.getParticleIcon(ModelData.EMPTY), -1));
        }
        return layers;
    }

    private static ConsoleMesh.Layer layerOf(BakedQuad quad, Direction side) {
        return new ConsoleMesh.Layer(quad.getSprite(), quad.getTintIndex(), SkinMapping.of(quad.getVertices(), side));
    }

    /** Create's connected-texture sheet for a casing, if it has one. */
    @Nullable
    private static CTSpriteShiftEntry connectedTexture(ConsoleCasing casing) {
        switch (casing) {
            case ANDESITE: return AllSpriteShifts.ANDESITE_CASING;
            case BRASS: return AllSpriteShifts.BRASS_CASING;
            case COPPER: return AllSpriteShifts.COPPER_CASING;
            case RAILWAY: return AllSpriteShifts.RAILWAY_CASING;
            default: return null;
        }
    }

    private TextureAtlasSprite casingSprite(ConsoleCasing casing) {
        synchronized (casingSprites) {
            return casingSprites.computeIfAbsent(casing, c -> sprite(textureId(c.texture())));
        }
    }

    /** The face plate: the standard one, or the one painted with {@code dye}. */
    private TextureAtlasSprite plateSprite(@Nullable DyeColor dye) {
        if (dye != null)
            synchronized (dyedPlateSprites) {
                return dyedPlateSprites.computeIfAbsent(dye, d -> sprite(plateTexture(d)));
            }
        TextureAtlasSprite sprite = plateSprite;
        if (sprite == null)
            plateSprite = sprite = sprite(PLATE);
        return sprite;
    }

    /**
     * The block-atlas texture of the face plate: one drawn per dye (see
     * tools/plate_textures.py), and the standard plate for none or for gray.
     */
    public static ResourceLocation plateTexture(@Nullable DyeColor dye) {
        if (dye == null || dye == DyeColor.GRAY)
            return PLATE;
        return McCompat.id("create_controlling", "block/console_plate_" + dye.getName());
    }

    private static TextureAtlasSprite sprite(ResourceLocation texture) {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(texture);
    }

    private static ResourceLocation textureId(String id) {
        int colon = id.indexOf(':');
        return McCompat.id(id.substring(0, colon), id.substring(colon + 1));
    }
}
