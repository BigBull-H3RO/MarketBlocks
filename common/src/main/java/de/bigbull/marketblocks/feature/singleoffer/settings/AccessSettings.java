package de.bigbull.marketblocks.feature.singleoffer.settings;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Ownership, access control, and admin-shop settings for a single-offer shop.
 */
public record AccessSettings(
        boolean adminShopEnabled,
        @Nullable UUID ownerId,
        String ownerName,
        Map<UUID, String> additionalOwners,
        AccessMode accessMode,
        Map<UUID, String> accessList
) {
    private static final String KEY_ADMIN_SHOP = "AdminShopEnabled";
    private static final String KEY_OWNER_ID = "OwnerId";
    private static final String KEY_OWNER_NAME = "OwnerName";
    private static final String KEY_ADDITIONAL_OWNERS = "AdditionalOwners";
    private static final String KEY_ACCESS_MODE = "AccessMode";
    private static final String KEY_ACCESS_LIST = "AccessList";
    private static final String KEY_ENTRY_ID = "Id";
    private static final String KEY_ENTRY_NAME = "Name";
    private static final int MAX_LIST_SIZE = 100;

    public static final AccessSettings DEFAULT = new AccessSettings(false, null, "", Map.of(), AccessMode.WHITELIST, Map.of());

    public static final StreamCodec<ByteBuf, AccessSettings> STREAM_CODEC = StreamCodec.of(
            (buf, settings) -> {
                ByteBufCodecs.BOOL.encode(buf, settings.adminShopEnabled());
                ByteBufCodecs.BOOL.encode(buf, settings.ownerId() != null);
                if (settings.ownerId() != null) {
                    UUIDUtil.STREAM_CODEC.encode(buf, settings.ownerId());
                }
                ByteBufCodecs.stringUtf8(36).encode(buf, settings.ownerName());
                encodePlayerMap(buf, settings.additionalOwners());
                ByteBufCodecs.stringUtf8(16).encode(buf, settings.accessMode().name());
                encodePlayerMap(buf, settings.accessList());
            },
            buf -> {
                boolean adminEnabled = ByteBufCodecs.BOOL.decode(buf);
                UUID ownerId = ByteBufCodecs.BOOL.decode(buf) ? UUIDUtil.STREAM_CODEC.decode(buf) : null;
                String ownerName = ByteBufCodecs.stringUtf8(36).decode(buf);
                Map<UUID, String> additionalOwners = decodePlayerMap(buf, "additionalOwners");
                AccessMode accessMode = parseAccessMode(ByteBufCodecs.stringUtf8(16).decode(buf));
                Map<UUID, String> accessList = decodePlayerMap(buf, "accessList");
                return new AccessSettings(adminEnabled, ownerId, ownerName, additionalOwners, accessMode, accessList);
            }
    );

    public AccessSettings {
        ownerName = ownerName == null ? "" : ownerName;
        additionalOwners = additionalOwners == null ? Map.of() : Map.copyOf(additionalOwners);
        accessMode = accessMode == null ? AccessMode.WHITELIST : accessMode;
        accessList = accessList == null ? Map.of() : Map.copyOf(accessList);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(KEY_ADMIN_SHOP, adminShopEnabled);
        if (ownerId != null) {
            tag.putUUID(KEY_OWNER_ID, ownerId);
        }
        tag.putString(KEY_OWNER_NAME, ownerName);
        savePlayerMap(tag, KEY_ADDITIONAL_OWNERS, additionalOwners);
        tag.putString(KEY_ACCESS_MODE, accessMode.name());
        savePlayerMap(tag, KEY_ACCESS_LIST, accessList);
        return tag;
    }

    public static AccessSettings load(CompoundTag tag) {
        if (tag == null) {
            return DEFAULT;
        }
        boolean adminShopEnabled = tag.getBoolean(KEY_ADMIN_SHOP);
        UUID ownerId = tag.contains(KEY_OWNER_ID) ? tag.getUUID(KEY_OWNER_ID) : null;
        String ownerName = tag.getString(KEY_OWNER_NAME);
        Map<UUID, String> additionalOwners = loadPlayerMap(tag, KEY_ADDITIONAL_OWNERS);
        AccessMode accessMode = tag.contains(KEY_ACCESS_MODE) ? parseAccessMode(tag.getString(KEY_ACCESS_MODE)) : AccessMode.WHITELIST;
        Map<UUID, String> accessList = loadPlayerMap(tag, KEY_ACCESS_LIST);
        return new AccessSettings(adminShopEnabled, ownerId, ownerName, additionalOwners, accessMode, accessList);
    }

    private static AccessMode parseAccessMode(String raw) {
        try {
            return AccessMode.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return AccessMode.WHITELIST;
        }
    }

    private static void encodePlayerMap(ByteBuf buf, Map<UUID, String> map) {
        buf.writeInt(map.size());
        map.forEach((id, name) -> {
            UUIDUtil.STREAM_CODEC.encode(buf, id);
            ByteBufCodecs.stringUtf8(32).encode(buf, name);
        });
    }

    private static Map<UUID, String> decodePlayerMap(ByteBuf buf, String fieldName) {
        int size = buf.readInt();
        if (size < 0 || size > MAX_LIST_SIZE) {
            throw new IllegalArgumentException("Invalid " + fieldName + " size: " + size);
        }
        Map<UUID, String> map = new HashMap<>();
        for (int i = 0; i < size; i++) {
            map.put(UUIDUtil.STREAM_CODEC.decode(buf), ByteBufCodecs.stringUtf8(32).decode(buf));
        }
        return map;
    }

    private static void savePlayerMap(CompoundTag parent, String key, Map<UUID, String> map) {
        if (map.isEmpty()) {
            return;
        }
        ListTag list = new ListTag();
        for (Map.Entry<UUID, String> entry : map.entrySet()) {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putUUID(KEY_ENTRY_ID, entry.getKey());
            entryTag.putString(KEY_ENTRY_NAME, entry.getValue());
            list.add(entryTag);
        }
        parent.put(key, list);
    }

    private static Map<UUID, String> loadPlayerMap(CompoundTag parent, String key) {
        Map<UUID, String> map = new HashMap<>();
        if (!parent.contains(key, Tag.TAG_LIST)) {
            return map;
        }
        ListTag list = parent.getList(key, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entryTag = list.getCompound(i);
            if (entryTag.hasUUID(KEY_ENTRY_ID)) {
                map.put(entryTag.getUUID(KEY_ENTRY_ID), entryTag.getString(KEY_ENTRY_NAME));
            }
        }
        return map;
    }

    public AccessSettings withAdminShopEnabled(boolean enabled) {
        if (enabled) {
            return new AccessSettings(true, null, "", Map.of(), accessMode, Map.of());
        }
        return new AccessSettings(false, ownerId, ownerName, additionalOwners, accessMode, accessList);
    }

    public AccessSettings withOwner(@Nullable UUID id, String name) {
        return new AccessSettings(adminShopEnabled, id, name, additionalOwners, accessMode, accessList);
    }

    public AccessSettings withAdditionalOwners(Map<UUID, String> owners) {
        return new AccessSettings(adminShopEnabled, ownerId, ownerName, owners, accessMode, accessList);
    }

    public static final class Draft {
        private boolean adminShopEnabled;
        private UUID ownerId;
        private String ownerName;
        private final Map<UUID, String> additionalOwners = new HashMap<>();
        private AccessMode accessMode;
        private final Map<UUID, String> accessList = new HashMap<>();

        public Draft(AccessSettings settings) {
            AccessSettings s = settings == null ? DEFAULT : settings;
            this.adminShopEnabled = s.adminShopEnabled();
            this.ownerId = s.ownerId();
            this.ownerName = s.ownerName();
            this.additionalOwners.putAll(s.additionalOwners());
            this.accessMode = s.accessMode();
            this.accessList.putAll(s.accessList());
        }

        public boolean adminShopEnabled() { return adminShopEnabled; }

        public Draft setAdminShopEnabled(boolean v) {
            this.adminShopEnabled = v;
            if (v) {
                this.ownerId = null;
                this.ownerName = "";
                this.additionalOwners.clear();
                this.accessList.clear();
            }
            return this;
        }

        public Draft setOwner(@Nullable UUID ownerId, String ownerName) {
            this.ownerId = ownerId;
            this.ownerName = ownerName == null ? "" : ownerName;
            return this;
        }

        public UUID ownerId() { return ownerId; }
        public String ownerName() { return ownerName; }

        public Map<UUID, String> additionalOwners() { return Collections.unmodifiableMap(additionalOwners); }

        public Draft setAdditionalOwners(Map<UUID, String> owners) {
            this.additionalOwners.clear();
            if (owners != null) {
                this.additionalOwners.putAll(owners);
            }
            return this;
        }

        public AccessMode accessMode() { return accessMode; }
        public Draft setAccessMode(AccessMode mode) { this.accessMode = mode == null ? AccessMode.WHITELIST : mode; return this; }

        public Map<UUID, String> accessList() { return Collections.unmodifiableMap(accessList); }

        public Draft setAccessList(Map<UUID, String> list) {
            this.accessList.clear();
            if (list != null) {
                this.accessList.putAll(list);
            }
            return this;
        }

        public AccessSettings toSettings() {
            return new AccessSettings(adminShopEnabled, ownerId, ownerName, additionalOwners, accessMode, accessList);
        }
    }
}
