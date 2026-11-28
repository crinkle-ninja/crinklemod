package ninja.crinkle.mod.capabilities.versioning;

import com.mojang.logging.LogUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import ninja.crinkle.mod.capabilities.IUndergarment;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.BiFunction;

public enum UndergarmentVersion {
    V1(0, (itemStack, tag) -> tag),
    V2(1, UndergarmentVersion::applyV2),
    ;
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final UndergarmentVersion LATEST = Arrays.stream(values())
            .max(Comparator.comparingInt(UndergarmentVersion::versionId)).orElseThrow();
    public static final String TAG_VERSION = "version";
    private final BiFunction<ItemStack, CompoundTag, CompoundTag> upgrade;
    private final int versionId;

    UndergarmentVersion(int versionId, BiFunction<ItemStack, CompoundTag, CompoundTag> upgrade) {
        this.versionId = versionId;
        this.upgrade = upgrade;
    }

    @Contract("_, _ -> param2")
    private static @NotNull CompoundTag applyV2(ItemStack itemStack, @NotNull CompoundTag tag) {
        if (tag.contains(IUndergarment.NBT_KEY_DESIGN, Tag.TAG_STRING)) {
            String designId = tag.getString(IUndergarment.NBT_KEY_DESIGN);
            if (designId.isEmpty()) {
                return tag;
            }
            ResourceLocation designLocation = ResourceLocation.tryParse(designId);
            if (designLocation != null && !designLocation.getPath().startsWith("designs/")) {
                ResourceLocation newLocation = ResourceLocation.fromNamespaceAndPath(
                        designLocation.getNamespace(),
                        "designs/" + designLocation.getPath()
                );
                tag.putString(IUndergarment.NBT_KEY_DESIGN, newLocation.toString());
            }
        }
        return tag;
    }

    public static UndergarmentVersion getLatest() {
        return LATEST;
    }

    public static CompoundTag performUpgrades(ItemStack itemStack, @NotNull CompoundTag tag) {
        CompoundTag toUpgrade = tag.copy();
        Optional<UndergarmentVersion> found = fromNBT(tag);
        if (found.isEmpty() && tag.contains(TAG_VERSION)) {
            LOGGER.warn("Unrecognized undergarment version on {}; leaving data untouched",
                    itemStack.getDescriptionId());
            return toUpgrade;
        }
        UndergarmentVersion version = found.orElse(V1);
        if (version == LATEST) return toUpgrade;
        for (UndergarmentVersion v : values()) {
            if (v.versionId() > version.versionId())
                toUpgrade = v.upgrade(itemStack, toUpgrade);
        }
        return LATEST.updateVersion(toUpgrade);
    }

    public static @NotNull Optional<UndergarmentVersion> fromNBT(@NotNull CompoundTag tag) {
        if (tag.contains(TAG_VERSION, Tag.TAG_STRING)) {
                try {
                    String versionString = tag.getString(TAG_VERSION);
                    return Optional.of(UndergarmentVersion.valueOf(versionString));
                } catch (IllegalArgumentException e) {
                    LOGGER.warn("invalid undergarment version found: {}, returning null", tag.getString(TAG_VERSION));
                }
        }
        if (tag.contains(TAG_VERSION, Tag.TAG_INT)) {
            int id = tag.getInt(TAG_VERSION);
            return Arrays.stream(values()).filter(v -> v.versionId() == id).findFirst();
        }
        return Optional.empty();
    }

    private @NotNull CompoundTag upgrade(@NotNull ItemStack itemStack, CompoundTag tag) {
        LOGGER.info("Upgrading undergarment capability from {} to {} for {}", fromNBT(tag).orElse(V1), this, itemStack.getDescriptionId());
        return updateVersion(upgrade.apply(itemStack, tag));
    }

    public @NotNull CompoundTag updateVersion(@NotNull CompoundTag tag) {
        tag.putInt(TAG_VERSION, versionId());
        return tag;
    }

    public int versionId() {
        return versionId;
    }
}
