package ninja.crinkle.mod.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import com.mojang.logging.LogUtils;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.RecipeMatcher;
import net.minecraftforge.registries.ForgeRegistries;
import ninja.crinkle.mod.undergarment.Design;
import ninja.crinkle.mod.undergarment.DesignRegistry;
import ninja.crinkle.mod.undergarment.Undergarment;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

public class DesignRecipe implements CraftingRecipe {
    private final Item baseItem;
    private final ResourceLocation designId;
    private final NonNullList<Ingredient> ingredients;
    private final ResourceLocation id;

    public DesignRecipe(ResourceLocation id, Item baseItem, ResourceLocation designId,
                        NonNullList<Ingredient> ingredients) {
        this.id = id;
        this.baseItem = baseItem;
        this.designId = designId;
        this.ingredients = ingredients;
    }

    public ResourceLocation designId() {
        return designId;
    }

    @Override public @NotNull RecipeType<?> getType() {
        return RecipeType.CRAFTING;
    }

    @Override public @NotNull CraftingBookCategory category() {
        return CraftingBookCategory.EQUIPMENT;
    }

    @Override public boolean matches(@NotNull CraftingContainer pContainer, @NotNull Level pLevel) {
        List<ItemStack> inputs = new ArrayList<>();
        for (int i = 0; i < pContainer.getContainerSize(); i++) {
            ItemStack stack = pContainer.getItem(i);
            if (!stack.isEmpty()) {
                inputs.add(stack);
            }
        }
        NonNullList<Ingredient> ingredients = getIngredients();
        return inputs.size() == ingredients.size() && RecipeMatcher.findMatches(inputs, ingredients) != null;
    }

    @Override public @NotNull ItemStack assemble(@NotNull CraftingContainer pContainer,
                                                 @NotNull RegistryAccess pRegistryAccess) {
        ItemStack existing = ItemStack.EMPTY;
        for (int i = 0; i < pContainer.getContainerSize(); i++) {
            ItemStack slotItem = pContainer.getItem(i);
            if (slotItem.is(baseItem())) {
                existing = slotItem;
            }
        }
        ItemStack finished = existing.copyWithCount(1);
        Undergarment.of(finished).setDesign(design());
        return finished;
    }

    public Item baseItem() {
        return baseItem;
    }

    @Override public boolean canCraftInDimensions(int pWidth, int pHeight) {
        return pWidth * pHeight >= 2;
    }

    @Override public @NotNull ItemStack getResultItem(@NotNull RegistryAccess pRegistryAccess) {
        ItemStack preview = new ItemStack(baseItem());
        Undergarment.of(preview).setDesign(design());
        return preview;
    }

    @Override public @NotNull NonNullList<Ingredient> getIngredients() {
        return ingredients;
    }

    @Override public @NotNull ResourceLocation getId() {
        return id;
    }

    @Override public @NotNull RecipeSerializer<?> getSerializer() {
        return CrinkleRecipeSerializers.DESIGN_SERIALIZER.get();
    }

    public Design design() {
        return DesignRegistry.getDesign(designId()).orElse(DesignRegistry.PLAIN);
    }

    public static class Serializer implements RecipeSerializer<DesignRecipe> {
        private static final Logger LOGGER = LogUtils.getLogger();

        @Override public @NotNull DesignRecipe fromJson(@NotNull ResourceLocation pRecipeId,
                                                        JsonObject pSerializedRecipe) {
            ResourceLocation designId = ResourceLocation.parse(pSerializedRecipe.get("design").getAsString());
            ResourceLocation itemId = ResourceLocation.parse(pSerializedRecipe.get("base_item").getAsString());
            Item baseItem = ForgeRegistries.ITEMS.getValue(itemId);
            if (baseItem == null || baseItem == Items.AIR) {
                throw new JsonSyntaxException("unknown base item: " + itemId);
            }
            JsonArray ingredientsJson = pSerializedRecipe.getAsJsonArray("ingredients");
            NonNullList<Ingredient> ingredients = NonNullList.create();
            ingredients.add(Ingredient.of(baseItem));
            for (JsonElement ingredientJson : ingredientsJson) {
                Ingredient ingredient = Ingredient.fromJson(ingredientJson, false);
                ingredients.add(ingredient);
            }
            return new DesignRecipe(pRecipeId, baseItem, designId, ingredients);
        }

        @Override public @Nullable DesignRecipe fromNetwork(@NotNull ResourceLocation pRecipeId,
                                                            FriendlyByteBuf pBuffer) {
            ResourceLocation designId = pBuffer.readResourceLocation();
            ResourceLocation itemId = pBuffer.readResourceLocation();
            Item baseItem = ForgeRegistries.ITEMS.getValue(itemId);
            if (baseItem == null || baseItem == Items.AIR) {
                LOGGER.warn("skipping recipe with invalid base item '{}' for: {}", itemId, pRecipeId);
                return null;
            }
            int ingredientCount = pBuffer.readVarInt();
            NonNullList<Ingredient> ingredients = NonNullList.withSize(ingredientCount, Ingredient.EMPTY);
            if (ingredientCount != 0) {
                for (int i = 0; i < ingredientCount; i++) {
                    ingredients.set(i, Ingredient.fromNetwork(pBuffer));
                }
            }
            return new DesignRecipe(pRecipeId, baseItem, designId, ingredients);
        }

        @Override public void toNetwork(@NotNull FriendlyByteBuf pBuffer, DesignRecipe pRecipe) {
            pBuffer.writeResourceLocation(pRecipe.designId());
            ResourceLocation baseItem = ForgeRegistries.ITEMS.getKey(pRecipe.baseItem());
            if (baseItem == null) {
                throw new IllegalArgumentException("base item not found: " + pRecipe.baseItem().toString());
            }
            pBuffer.writeResourceLocation(baseItem);
            pBuffer.writeVarInt(pRecipe.getIngredients().size());
            for(Ingredient ingredient : pRecipe.getIngredients()) {
                ingredient.toNetwork(pBuffer);
            }
        }
    }
}
