package de.bigbull.marketblocks.feature.marketplace.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum Volatility implements StringRepresentable {
    SLOW("slow"),
    NORMAL("normal"),
    FAST("fast");

    public static final Codec<Volatility> CODEC = Codec.STRING.comapFlatMap(
            Volatility::parse,
            Volatility::getSerializedName
    );

    private final String name;

    Volatility(String name) {
        this.name = name;
    }

    public static DataResult<Volatility> parse(String raw) {
        if (raw == null) {
            return DataResult.error(() -> "Volatility must not be null");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (Volatility value : values()) {
            if (value.name.equals(normalized)) {
                return DataResult.success(value);
            }
        }
        return DataResult.error(() -> "Unknown volatility '" + raw + "' (expected: slow, normal, or fast)");
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
