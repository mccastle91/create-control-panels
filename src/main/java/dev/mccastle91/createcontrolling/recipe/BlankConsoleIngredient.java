package dev.mccastle91.createcontrolling.recipe;

import dev.mccastle91.createcontrolling.CreateControlling;
import dev.mccastle91.createcontrolling.panel.ConsoleItemContents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.stream.Stream;

/**
 * A recipe ingredient that takes one console item only while it is blank
 * (see {@link ConsoleItemContents#blank}): no parts, no paint, the standard
 * casing and plate, no copied block. Its shape and name don't count. Every
 * recipe that turns a console into another (halves, corners) goes through
 * it, so nothing drawn or paid for on a console is lost to a recipe.
 *
 * <p>JSON: {@code {"type": "create_controlling:blank_console", "item": "<id>"}};
 * it works wherever the loader reads ingredients (crafting, the stonecutter,
 * Create's processing recipes).
 */
//? if neoforge {
public record BlankConsoleIngredient(Item item) implements net.neoforged.neoforge.common.crafting.ICustomIngredient {

    public static final com.mojang.serialization.MapCodec<BlankConsoleIngredient> CODEC =
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("item").xmap(BlankConsoleIngredient::new, BlankConsoleIngredient::item);

    public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, BlankConsoleIngredient> STREAM_CODEC =
            net.minecraft.network.codec.ByteBufCodecs.registry(net.minecraft.core.registries.Registries.ITEM)
                    .map(BlankConsoleIngredient::new, BlankConsoleIngredient::item);

    @Override
    public boolean test(ItemStack stack) {
        return matches(item, stack);
    }

    @Override
    public Stream<ItemStack> getItems() {
        return Stream.of(new ItemStack(item));
    }

    @Override
    public boolean isSimple() {
        return false; // it reads the item's data
    }

    @Override
    public net.neoforged.neoforge.common.crafting.IngredientType<?> getType() {
        return dev.mccastle91.createcontrolling.registry.CCContent.BLANK_CONSOLE.get();
    }
//?} else {
/*public class BlankConsoleIngredient extends net.minecraftforge.common.crafting.AbstractIngredient {

    private final Item item;

    public BlankConsoleIngredient(Item item) {
        super(Stream.of(new net.minecraft.world.item.crafting.Ingredient.ItemValue(new ItemStack(item))));
        this.item = item;
    }

    public Item item() {
        return item;
    }

    @Override
    public boolean test(@Nullable ItemStack stack) {
        return stack != null && matches(item, stack);
    }

    @Override
    public boolean isSimple() {
        return false; // it reads the item's data
    }

    @Override
    public net.minecraftforge.common.crafting.IIngredientSerializer<BlankConsoleIngredient> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public com.google.gson.JsonElement toJson() {
        com.google.gson.JsonObject json = new com.google.gson.JsonObject();
        json.addProperty("type", ID.toString());
        json.addProperty("item", BuiltInRegistries.ITEM.getKey(item).toString());
        return json;
    }

    public static final net.minecraftforge.common.crafting.IIngredientSerializer<BlankConsoleIngredient> SERIALIZER =
            new net.minecraftforge.common.crafting.IIngredientSerializer<>() {
                @Override
                public BlankConsoleIngredient parse(net.minecraft.network.FriendlyByteBuf buffer) {
                    return new BlankConsoleIngredient(BuiltInRegistries.ITEM.get(buffer.readResourceLocation()));
                }

                @Override
                public BlankConsoleIngredient parse(com.google.gson.JsonObject json) {
                    ResourceLocation id = new ResourceLocation(net.minecraft.util.GsonHelper.getAsString(json, "item"));
                    return new BlankConsoleIngredient(BuiltInRegistries.ITEM.getOptional(id)
                            .orElseThrow(() -> new com.google.gson.JsonSyntaxException("Unknown item '" + id + "'")));
                }

                @Override
                public void write(net.minecraft.network.FriendlyByteBuf buffer, BlankConsoleIngredient ingredient) {
                    buffer.writeResourceLocation(BuiltInRegistries.ITEM.getKey(ingredient.item));
                }
            };

    /^* Registers the serializer, once, as recipe serializers are registered (before any recipe is read). ^/
    public static void onRegister(net.minecraftforge.registries.RegisterEvent event) {
        if (event.getRegistryKey().equals(net.minecraft.core.registries.Registries.RECIPE_SERIALIZER))
            net.minecraftforge.common.crafting.CraftingHelper.register(ID, SERIALIZER);
    }
*///?}

    /** The ingredient's id: its JSON {@code type}. */
    public static final ResourceLocation ID = dev.mccastle91.createcontrolling.util.McCompat.id(CreateControlling.MOD_ID, "blank_console");

    /** Whether {@code stack} is {@code item}, blank. */
    public static boolean matches(Item item, @Nullable ItemStack stack) {
        return stack != null && stack.is(item) && ConsoleItemContents.of(stack, null).blank();
    }
}
