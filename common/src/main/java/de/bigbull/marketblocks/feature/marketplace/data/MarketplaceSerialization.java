package de.bigbull.marketblocks.feature.marketplace.data;

import com.mojang.serialization.DataResult;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;

/**
 * Encodes and decodes marketplace data to and from NBT payloads.
 */
public final class MarketplaceSerialization {
    private MarketplaceSerialization() {
    }

    public static DataResult<CompoundTag> encodeData(MarketplaceData data, RegistryAccess access) {
        if (data == null) {
            return DataResult.error(() -> "Shop data must not be null");
        }
        if (access == null) {
            return DataResult.error(() -> "RegistryAccess must not be null");
        }
        return MarketplaceData.CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE, access), data)
                .flatMap(MarketplaceSerialization::requireCompoundTag);
    }

    public static DataResult<MarketplaceData> decodeData(CompoundTag tag, RegistryAccess access) {
        if (tag == null) {
            return DataResult.error(() -> "CompoundTag must not be null");
        }
        if (access == null) {
            return DataResult.error(() -> "RegistryAccess must not be null");
        }
        return MarketplaceData.CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, access), tag);
    }

    private static DataResult<CompoundTag> requireCompoundTag(Tag tag) {
        if (tag instanceof CompoundTag compound) {
            return DataResult.success(compound);
        }
        return DataResult.error(() -> "Expected CompoundTag but got " + tag.getType().getName());
    }
}
