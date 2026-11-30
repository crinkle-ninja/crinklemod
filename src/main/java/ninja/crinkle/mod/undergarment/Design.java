package ninja.crinkle.mod.undergarment;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public record Design(
        ResourceLocation id,
        String displayName,
        ResourceLocation armorTexture,
        ResourceLocation itemTexture,
        ResourceLocation itemId,
        int maxLiquids,
        int maxSolids,
        List<OverlayConfig> overlays,
        NonNullList<Ingredient> ingredients
) {
    public static Design fromJson(ResourceLocation pId, @NotNull JsonObject json) {
        String cleanedPath = pId.getPath();
        cleanedPath = cleanedPath.substring(0, cleanedPath.lastIndexOf('.'));
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(pId.getNamespace(), cleanedPath);
        String displayName = json.get("display_name").getAsString();
        ResourceLocation armorTexture = ResourceLocation.parse(json.get("armor_texture").getAsString());
        ResourceLocation itemTexture = ResourceLocation.parse(json.get("item_texture").getAsString());
        ResourceLocation itemId = ResourceLocation.parse(json.get("base_item").getAsString());
        Item baseItem = ForgeRegistries.ITEMS.getValue(itemId);
        if (baseItem == null || baseItem == Items.AIR) {
            throw new JsonSyntaxException("invalid base item: " + itemId);
        }

        int maxLiquids = 0;
        int maxSolids = 0;
        if (json.has("stats")) {
            JsonObject stats = json.getAsJsonObject("stats");
            if (stats.has("max_liquids")) maxLiquids = stats.get("max_liquids").getAsInt();
            if (stats.has("max_solids")) maxSolids = stats.get("max_solids").getAsInt();
        }

        List<OverlayConfig> overlays = new ArrayList<>();
        if (json.has("texture_overlays")) {
            JsonObject overlaysJson = json.getAsJsonObject("texture_overlays");
            for (Map.Entry<String, JsonElement> entry : overlaysJson.entrySet()) {
                overlays.add(OverlayConfig.fromJson(entry.getKey(), entry.getValue().getAsJsonObject()));
            }
        }

        NonNullList<Ingredient> requiredIngredients = NonNullList.create();
        if (json.has("ingredients")) {
            JsonArray ingredientsJson = json.getAsJsonArray("ingredients");
            for (JsonElement jsonIngredient : ingredientsJson.asList()) {
                requiredIngredients.add(Ingredient.fromJson(jsonIngredient, false));
            }
        }
        return new Design(id, displayName, armorTexture, itemTexture, itemId, maxLiquids, maxSolids, overlays, requiredIngredients);
    }

    @Override
    public @NotNull String toString() {
        return String.format(
                "Design{"
                        + "id=%s"
                        + ",displayName=%s"
                        + ",armorTexture=%s"
                        + ",itemTexture=%s"
                        +"}",
                id().toString(),
                displayName(),
                armorTexture().toString(),
                itemTexture().toString());
    }

    public record OverlayConfig(
            String type,
            List<String> parts,
            List<String> fadeColors
    ) {
        public static OverlayConfig fromJson(String type, @NotNull JsonObject json) {
            List<String> parts = new ArrayList<>();
            JsonArray partsArray = json.getAsJsonArray("parts");
            if (partsArray != null) {
                for (JsonElement el : partsArray) {
                    parts.add(el.getAsString());
                }
            }

            List<String> fadeColors = new ArrayList<>();
            JsonArray fadeArray = json.getAsJsonArray("fade_colors");
            if (fadeArray != null) {
                for (JsonElement el : fadeArray) {
                    fadeColors.add(el.getAsString());
                }
            }

            return new OverlayConfig(type, parts, fadeColors);
        }
    }
}