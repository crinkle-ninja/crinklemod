package ninja.crinkle.mod.events.handlers;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ninja.crinkle.mod.CrinkleMod;
import ninja.crinkle.mod.recipes.DesignRecipe;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = CrinkleMod.MODID)
public class DesignRecipeUnlockHandler {
    @SubscribeEvent
    public static void onPickup(PlayerEvent.ItemPickupEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) check(p, e.getStack());
    }

    @SubscribeEvent
    public static void onCrafted(PlayerEvent.ItemCraftedEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) check(p, e.getCrafting());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) checkInventory(p);
    }

    private static void checkInventory(ServerPlayer p) {
        List<Recipe<?>> grant = new ArrayList<>();
        for (DesignRecipe r : designRecipes(p.server)) {
            for (ItemStack stack : p.getInventory().items) {
                if (r.getIngredients().stream().anyMatch(i -> i.test(stack))) {
                    grant.add(r);
                }
            }
        }
        if (!grant.isEmpty())
            p.awardRecipes(grant);
    }

    @SubscribeEvent
    public static void onSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) {
            checkInventory(event.getPlayer());
        } else {
            event.getPlayerList().getPlayers().forEach(DesignRecipeUnlockHandler::checkInventory);
        }
    }

    private static List<DesignRecipe> designRecipes(MinecraftServer server) {
        return server.getRecipeManager()
                .getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(DesignRecipe.class::isInstance)
                .map(DesignRecipe.class::cast)
                .toList();
    }

    private static void check(ServerPlayer p, ItemStack stack) {
        List<Recipe<?>> grant = new ArrayList<>();
        for (DesignRecipe r : designRecipes(p.server)) {
            if (r.getIngredients().stream().anyMatch(i -> i.test(stack))) grant.add(r);
        }
        if (!grant.isEmpty()) p.awardRecipes(grant);
    }
}
