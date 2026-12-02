package ninja.crinkle.mod.capabilities;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import ninja.crinkle.mod.capabilities.versioning.UndergarmentVersion;
import ninja.crinkle.mod.undergarment.Design;
import ninja.crinkle.mod.undergarment.DesignRegistry;
import ninja.crinkle.mod.util.MathUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import java.util.Optional;

public class UndergarmentImpl implements IUndergarment {
    private static final Logger LOGGER = LogUtils.getLogger();
    private int liquids;
    private int maxLiquids;
    private int maxSolids;
    private boolean readOnly;
    private @Nullable CompoundTag originalTag;
    private int solids;
    private @Nullable UndergarmentVersion version;
    private ResourceLocation designId;
    private final ItemStack stack;

    public UndergarmentImpl(ItemStack stack) {
        this.stack = stack;
        setDesign(DesignRegistry.PLAIN);
        setVersion(UndergarmentVersion.getLatest());
        setMaxLiquids(getDesign().maxLiquids());
        setMaxSolids(getDesign().maxSolids());
    }

    public void setVersion(@Nullable UndergarmentVersion version) {
        this.version = version;
    }

    public ResourceLocation getDesignId() {
        return designId;
    }

    public Design getDesign() {
        return DesignRegistry.getDesign(getDesignId()).orElse(DesignRegistry.PLAIN);
    }

    public void setDesign(@NotNull Design design) {
        this.designId = design.id();
    }

    @Override
    public int getLiquids() {
        return liquids;
    }

    @Override
    public void setLiquids(int value) {
        liquids = MathUtil.clamp(value, 0, maxLiquids);
    }

    @Override
    public int getMaxLiquids() {
        return maxLiquids;
    }

    @Override
    public void setMaxLiquids(int value) {
        maxLiquids = MathUtil.clamp(value, 0, Integer.MAX_VALUE);
        setLiquids(getLiquids());
    }

    @Override
    public int getMaxSolids() {
        return maxSolids;
    }

    @Override
    public void setMaxSolids(int value) {
        maxSolids = MathUtil.clamp(value, 0, Integer.MAX_VALUE);
        setSolids(getSolids());
    }

    @Override
    public int getSolids() {
        return solids;
    }

    @Override
    public void setSolids(int value) {
        solids = MathUtil.clamp(value, 0, maxSolids);
    }

    @Override public boolean isReadOnly() {
        return this.readOnly;
    }

    @Override public void setReadOnly(boolean readOnly) {
        this.readOnly = readOnly;
    }

    @Override
    public CompoundTag serializeNBT() {
        if (isReadOnly() && originalTag != null)
            return this.originalTag.copy();

        CompoundTag nbt = new CompoundTag();
        UndergarmentVersion v = version();
        if (v != null) {
            v.updateVersion(nbt);
        }
        nbt.putInt(NBT_KEY_LIQUIDS, liquids);
        nbt.putInt(NBT_KEY_SOLIDS, solids);
        nbt.putInt(NBT_KEY_MAX_LIQUIDS, maxLiquids);
        nbt.putInt(NBT_KEY_MAX_SOLIDS, maxSolids);
        nbt.putString(NBT_KEY_DESIGN, getDesignId().toString());
        return nbt;
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        @NotNull Optional<UndergarmentVersion> version = UndergarmentVersion.fromNBT(nbt);
        setReadOnly(version.isEmpty() && nbt.contains(UndergarmentVersion.TAG_VERSION));
        if (isReadOnly()) {
            LOGGER.warn("invalid version '{}' detected, setting read-only mode for {}",
                    nbt.get(UndergarmentVersion.TAG_VERSION), stack().getDescriptionId());
            setVersion(null);
            this.originalTag = nbt.copy();
            return;
        }
        this.originalTag = null;
        CompoundTag upgraded = UndergarmentVersion.performUpgrades(stack(), nbt);
        setVersion(UndergarmentVersion.fromNBT(upgraded).orElse(UndergarmentVersion.V1));

        if (upgraded.contains(NBT_KEY_DESIGN, Tag.TAG_STRING)) {
            String id = upgraded.getString(NBT_KEY_DESIGN);
            ResourceLocation location = id.isEmpty() ? null : ResourceLocation.tryParse(id);
            this.designId = location == null ? DesignRegistry.PLAIN_ID : location;
        }

        if (upgraded.contains(NBT_KEY_MAX_LIQUIDS, Tag.TAG_INT))
            setMaxLiquids(upgraded.getInt(NBT_KEY_MAX_LIQUIDS));
        else
            setMaxLiquids(getDesign().maxLiquids());

        if (upgraded.contains(NBT_KEY_MAX_SOLIDS, Tag.TAG_INT))
            setMaxSolids(upgraded.getInt(NBT_KEY_MAX_SOLIDS));
        else
            setMaxSolids(getDesign().maxSolids());

        if (upgraded.contains(NBT_KEY_LIQUIDS, Tag.TAG_INT))
            setLiquids(upgraded.getInt(NBT_KEY_LIQUIDS));

        if (upgraded.contains(NBT_KEY_SOLIDS, Tag.TAG_INT))
            setSolids(upgraded.getInt(NBT_KEY_SOLIDS));
    }

    @Override
    public int hashCode() {
        int result = liquids;
        result = 31 * result + solids;
        result = 31 * result + maxLiquids;
        result = 31 * result + maxSolids;
        result = 31 * result + designId.hashCode();
        return result;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        UndergarmentImpl that = (UndergarmentImpl) o;

        if (!designId.equals(that.designId)) return false;
        if (liquids != that.liquids) return false;
        if (solids != that.solids) return false;
        if (maxLiquids != that.maxLiquids) return false;
        return maxSolids == that.maxSolids;
    }

    public ItemStack stack() {
        return stack;
    }

    @Override
    public String toString() {
        return String.format("UndergarmentImpl{liquids=%d, solids=%d, maxLiquids=%d, maxSolids=%d, designId=%s}",
                liquids, solids, maxLiquids, maxSolids, designId);
    }

    public @Nullable UndergarmentVersion version() {
        return version;
    }
}
