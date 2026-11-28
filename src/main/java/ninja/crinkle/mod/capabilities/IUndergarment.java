package ninja.crinkle.mod.capabilities;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.INBTSerializable;
import ninja.crinkle.mod.CrinkleMod;
import ninja.crinkle.mod.capabilities.versioning.UndergarmentVersion;
import ninja.crinkle.mod.undergarment.Design;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

public interface IUndergarment extends INBTSerializable<CompoundTag> {
    Logger LOGGER = LogUtils.getLogger();
    String NBT_KEY_LIQUIDS = "liquids";
    String NBT_KEY_MAX_LIQUIDS = "maxLiquids";
    String NBT_KEY_MAX_SOLIDS = "maxSolids";
    String NBT_KEY_SOLIDS = "solids";
    String NBT_KEY_DESIGN = "design";
    String NBT_KEY = CrinkleMod.MODID + ".undergarment";

    int getLiquids();

    void setLiquids(int value);

    int getMaxLiquids();

    void setMaxLiquids(int value);

    int getMaxSolids();

    void setMaxSolids(int value);

    int getSolids();

    void setSolids(int value);

    boolean isReadOnly();

    void setReadOnly(boolean readOnly);

    static @NotNull IUndergarment load(@NotNull ItemStack itemStack) {
        IUndergarment u = new UndergarmentImpl(itemStack);
        CompoundTag root = itemStack.getTag();
        if (root != null && root.contains(NBT_KEY, Tag.TAG_COMPOUND)) {
            CompoundTag original = root.getCompound(NBT_KEY);
            boolean isLatest = UndergarmentVersion.fromNBT(original)
                    .filter(v -> v == UndergarmentVersion.getLatest()).isPresent();
            u.deserializeNBT(original);
            if (!u.isReadOnly() && !isLatest) {
                root.put(NBT_KEY, u.serializeNBT());
            }
        }
        return u;
    }

    static void save(@NotNull IUndergarment undergarment, @NotNull ItemStack stack) {
        if (undergarment.isReadOnly()) {
            return;
        }
        CompoundTag tag = undergarment.serializeNBT();
        if (stack.hasTag() && stack.getTag() != null) {
            stack.getTag().put(NBT_KEY, tag);
        } else {
            stack.getOrCreateTag().put(NBT_KEY, tag);
        }
    }

    Design getDesign();

    void setDesign(Design design);

}
