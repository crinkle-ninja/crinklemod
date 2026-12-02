package ninja.crinkle.mod.undergarment;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import ninja.crinkle.mod.api.ServerUpdater;
import ninja.crinkle.mod.capabilities.CrinkleGear;
import ninja.crinkle.mod.capabilities.CrinkleGearProvider;
import ninja.crinkle.mod.capabilities.IUndergarment;
import ninja.crinkle.mod.client.textures.Textures;
import ninja.crinkle.mod.client.textures.generators.DesignTextureGenerator;
import ninja.crinkle.mod.config.UndergarmentConfig;
import ninja.crinkle.mod.items.custom.UndergarmentArmorItem;
import ninja.crinkle.mod.network.CrinkleChannel;
import ninja.crinkle.mod.network.messages.UndergarmentUpdateMessage;
import ninja.crinkle.mod.util.ClientUtil;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

public class Undergarment implements ServerUpdater {
    public static final Undergarment EMPTY = new Undergarment(ItemStack.EMPTY);
    private static final Logger LOGGER = LogUtils.getLogger();
    private final IUndergarment capability;
    private final ItemStack itemStack;
    private Player player;

    private Undergarment(@NotNull ItemStack itemStack) {
        this.itemStack = itemStack;
        this.capability = itemStack.isEmpty() ? null : IUndergarment.load(itemStack);
    }

    public static ItemStack getWornUndergarment(@NotNull Player player) {
        return player.getCapability(CrinkleGearProvider.CAPABILITY).map(CrinkleGear::getUndergarment)
                .filter(i -> !i.isEmpty())
                .orElseGet(() -> {
                    for (final ItemStack i : player.getArmorSlots()) {
                        if (!LivingEntity.getEquipmentSlotForItem(i).equals(EquipmentSlot.LEGS)) {
                            continue;
                        }
                        if (!hasUndergarmentData(i)) {
                            continue;
                        }
                        return i;
                    }
                    return ItemStack.EMPTY;
                });
    }

    public static boolean hasUndergarmentData(ItemStack itemStack) {
        return itemStack != null && itemStack.getItem() instanceof UndergarmentArmorItem;
    }

    public static @NotNull Undergarment of(ICapabilityProvider provider) {
        if (provider instanceof ItemStack itemStack) {
            return of(itemStack);
        }
        if (provider instanceof Player player) {
            return of(getWornUndergarment(player));
        }
        return Undergarment.EMPTY;
    }

    @Contract(value = "_ -> new", pure = true)
    public static @NotNull Undergarment of(ItemStack item) {
        return item.isEmpty() ? Undergarment.EMPTY : new Undergarment(item);
    }

    public static @NotNull Undergarment of(ItemStack item, ICapabilityProvider provider) {
        Undergarment u = item.isEmpty() ? Undergarment.EMPTY : new Undergarment(item);
        if (provider instanceof Player player && !item.isEmpty()) {
            u.setPlayer(player);
        }
        return u;
    }

    private void setPlayer(Player player) {
        this.player = player;
    }

    public Optional<Player> getPlayer() {
        return Optional.ofNullable(this.player);
    }

    private Optional<IUndergarment> getUndergarment() {
        return Optional.ofNullable(capability);
    }

    private <T> Optional<T> getCapability(Function<IUndergarment, T> getter) {
        if (capability != null)
            return Optional.of(getter.apply(capability));
        return Optional.empty();
    }

    private void saveCapability(Consumer<IUndergarment> setter) {
        if (capability == null) return;
        if (capability.isReadOnly()) {
            LOGGER.debug("ignoring change to read-only undergarment {}", itemStack.getDescriptionId());
            return;
        }
        setter.accept(capability);
        IUndergarment.save(capability, itemStack);
    }

    public Design getDesign() {
        return getCapability(IUndergarment::getDesign).orElse(DesignRegistry.PLAIN);
    }

    public void setDesign(Design design) {
        saveCapability(c -> c.setDesign(design));
    }

    public double getLiquidsPercent() {
        int max = getMaxLiquids();
        return max == 0 ? 0.0 : (double) getLiquids() / max;
    }

    public int getLiquids() {
        return getCapability(IUndergarment::getLiquids).orElse(0);
    }

    public int getMaxLiquids() {
        return getCapability(IUndergarment::getMaxLiquids).orElse(UndergarmentConfig.getDefaultMaxLiquids());
    }

    public void setMaxLiquids(int value) {
        saveCapability(c -> c.setMaxLiquids(value));
    }

    public void setLiquids(int value) {
        saveCapability(c -> c.setLiquids(value));
    }

    public double getSolidsPercent() {
        int max = getMaxSolids();
        return max == 0 ? 0.0 : (double) getSolids() / max;
    }

    public int getSolids() {
        return getCapability(IUndergarment::getSolids).orElse(0);
    }

    public int getMaxSolids() {
        return getCapability(IUndergarment::getMaxSolids).orElse(UndergarmentConfig.getDefaultMaxSolids());
    }

    public void setMaxSolids(int value) {
        saveCapability(c -> c.setMaxSolids(value));
    }

    public void setSolids(int value) {
        saveCapability(c -> c.setSolids(value));
    }

    public boolean isLeaking() {
        return getLiquids() > getMaxLiquids() || getSolids() > getMaxSolids();
    }

    @Override
    public void syncServer() {
        if (ClientUtil.isClient()) {
            LOGGER.debug("sending undergarment data");
            getUndergarment().ifPresent(u ->
                    CrinkleChannel.INSTANCE.sendToServer(new UndergarmentUpdateMessage(u)));
        }
    }

    public ResourceLocation texture() {
        Design design = getDesign();
        ResourceLocation sourceSprite = design != null ? design.armorTexture() : UndergarmentArmorItem.DEFAULT_TEXTURE;
        String dynamicName = "generated_armor/" +
                sourceSprite.getNamespace() + "_" +
                sourceSprite.getPath().replace('/', '_');
        DesignTextureGenerator.Data data = new DesignTextureGenerator.Data(dynamicName,
                UndergarmentArmorItem.SHARED_MODEL, this);
        return Textures.getInstance().getTexture(sourceSprite, data);
    }
}
