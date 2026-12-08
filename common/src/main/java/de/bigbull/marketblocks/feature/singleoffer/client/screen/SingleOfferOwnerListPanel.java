package de.bigbull.marketblocks.feature.singleoffer.client.screen;

import de.bigbull.marketblocks.client.gui.CompactCheckbox;
import de.bigbull.marketblocks.core.config.SingleOfferConfig;
import de.bigbull.marketblocks.feature.singleoffer.settings.AccessSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Scrollable player list panel used in the shop access settings tab.
 */
public class SingleOfferOwnerListPanel {
    public enum ListMode {
        OWNERS("gui.marketblocks.access.edit_owners"),
        ACCESS_LIST("gui.marketblocks.access.edit_access_list");

        private final String key;

        ListMode(String key) {
            this.key = key;
        }

        public Component title() {
            return Component.translatable(key);
        }
    }

    private static final int OWNER_VISIBLE_ROWS = 4;
    private static final int OWNER_ROW_HEIGHT = 14;

    private static final int INSET_X_OFFSET = 11;
    private static final int INSET_WIDTH = 154;
    private static final int INSET_HEIGHT = 58;

    private static final int ROW_X_OFFSET = 12;
    private static final int ROW_WIDTH = 145;
    private static final int CHECKBOX_X_OFFSET = 143;

    private static final ResourceLocation SCROLLER_SPRITE = ResourceLocation
            .withDefaultNamespace("container/villager/scroller");
    private static final ResourceLocation SCROLLER_DISABLED_SPRITE = ResourceLocation
            .withDefaultNamespace("container/villager/scroller_disabled");

    private static final int SCROLLER_TRACK_X_OFFSET = 158;
    private static final int SCROLLER_TRACK_WIDTH = 6;
    private static final int SCROLLER_TRACK_HEIGHT = 56;
    private static final int SCROLLER_HEIGHT = 27;

    private final Map<UUID, CompactCheckbox> ownerCheckboxes = new HashMap<>();
    private final List<UUID> ownerOrder = new ArrayList<>();
    private final Map<UUID, Boolean> ownerSelected = new HashMap<>();

    private float ownerScrollOffs = 0.0F;
    private boolean ownerScrolling = false;
    private int ownerStartIndex = 0;
    private int ownerListBaseY = 0;
    private boolean noPlayers = false;
    private boolean listDisabled = false;

    private SingleOfferShopScreen host;
    private Map<UUID, String> storedNames = Map.of();
    private Runnable onDirty = () -> {};
    private ListMode listMode = ListMode.OWNERS;

    public ListMode getListMode() {
        return listMode;
    }

    public void setListMode(ListMode mode) {
        if (this.listMode != mode) {
            this.listMode = mode;
            clearData();
        }
    }

    public void prepareAndRender(SingleOfferShopScreen host,
            AccessSettings.Draft accessDraft,
            int listBaseY,
            boolean isPrimaryOwner,
            Runnable onDirty) {
        this.host = host;
        this.ownerListBaseY = listBaseY;
        this.onDirty = onDirty;
        this.ownerScrolling = false;
        this.listDisabled = !isPrimaryOwner;

        if (!isPrimaryOwner) {
            this.noPlayers = false;
            clearData();
            return;
        }

        if (ownerOrder.isEmpty() || ownerSelected.isEmpty()) {
            populateOwnerData(accessDraft);
        }

        this.storedNames = listMode == ListMode.OWNERS ? accessDraft.additionalOwners() : accessDraft.accessList();
        this.ownerStartIndex = Mth.clamp(ownerStartIndex, 0, getOwnerOffscreenRows());
        renderOwnerWindow();
        this.noPlayers = ownerOrder.isEmpty();
    }

    public void renderBackground(GuiGraphics graphics,
            Font font,
            int leftPos,
            int topPos,
            int mouseX,
            int mouseY) {
        int insetX = leftPos + INSET_X_OFFSET;
        int insetY = ownerListBaseY > 0 ? ownerListBaseY - 1 : topPos + 76;

        ShopUiHelper.drawInsetBox(graphics, insetX, insetY, INSET_WIDTH, INSET_HEIGHT, 0xFF1B1B1B, 0xFF373737);

        int trackX = leftPos + SCROLLER_TRACK_X_OFFSET;
        int trackY = insetY + 1;
        graphics.fill(trackX - 1, trackY, trackX, trackY + SCROLLER_TRACK_HEIGHT, 0xFF373737);
        graphics.fill(trackX, trackY, trackX + SCROLLER_TRACK_WIDTH, trackY + SCROLLER_TRACK_HEIGHT, 0xFF141414);

        if (isOwnerScrollActive()) {
            int barFull = Math.max(0, SCROLLER_TRACK_HEIGHT - SCROLLER_HEIGHT);
            int knobY = trackY + (int) (ownerScrollOffs * (float) barFull);
            graphics.blitSprite(RenderType::guiTextured, SCROLLER_SPRITE, trackX, knobY, SCROLLER_TRACK_WIDTH, SCROLLER_HEIGHT);
        } else {
            graphics.blitSprite(RenderType::guiTextured, SCROLLER_DISABLED_SPRITE, trackX, trackY, SCROLLER_TRACK_WIDTH, SCROLLER_HEIGHT);
        }

        int contentW = (trackX - 1) - (insetX + 1);
        if (noPlayers) {
            Component info = Component.translatable("gui.marketblocks.no_players_available");
            int textW = font.width(info);
            graphics.drawString(font, info, insetX + 1 + (contentW - textW) / 2,
                    insetY + (INSET_HEIGHT - font.lineHeight) / 2 + 1, 0x808080, false);
            return;
        }

        int maxOwners = SingleOfferConfig.MAX_CO_OWNERS_PER_SHOP.get();
        boolean limitReached = listMode == ListMode.OWNERS && countSelectedOwners() >= maxOwners;

        int visible = Math.min(OWNER_VISIBLE_ROWS, ownerOrder.size());
        for (int row = 0; row < visible; row++) {
            int idx = ownerStartIndex + row;
            if (idx >= ownerOrder.size()) {
                break;
            }

            UUID id = ownerOrder.get(idx);
            String name = resolveName(id, storedNames);
            boolean selected = ownerSelected.getOrDefault(id, false);

            int rx = leftPos + ROW_X_OFFSET;
            int ry = ownerListBaseY + row * OWNER_ROW_HEIGHT;

            boolean rowHovered = mouseX >= rx && mouseX < rx + ROW_WIDTH && mouseY >= ry && mouseY < ry + OWNER_ROW_HEIGHT;
            int rowBg = rowHovered ? 0xFF2A2A2A : ((row % 2 == 1) ? 0xFF242424 : 0xFF1E1E1E);
            graphics.fill(rx, ry, rx + ROW_WIDTH, ry + OWNER_ROW_HEIGHT, rowBg);

            int headX = rx + 3;
            int headY = ry + 3;
            ShopUiHelper.renderPlayerHead(graphics, id, name, headX, headY);

            String displayName = ShopUiHelper.truncate(font, name, 100);
            int textColor = (limitReached && !selected) ? 0x666666 : (selected ? 0xFFFFFF : 0xCCCCCC);
            graphics.drawString(font, displayName, headX + 12, ry + 3, textColor, false);
        }
    }

    public boolean onMouseClicked(double mouseX, double mouseY, int leftPos) {
        if (listDisabled || noPlayers) {
            return false;
        }

        int trackX = leftPos + SCROLLER_TRACK_X_OFFSET;
        int trackY = ownerListBaseY;

        if (isOwnerScrollActive() && mouseX >= trackX && mouseX <= trackX + SCROLLER_TRACK_WIDTH
                && mouseY >= trackY && mouseY <= trackY + SCROLLER_TRACK_HEIGHT) {
            ownerScrolling = true;
            updateScrollFromMouseY(mouseY);
            return true;
        }

        int rx = leftPos + ROW_X_OFFSET;
        int rw = ROW_WIDTH - 14;
        int visible = Math.min(OWNER_VISIBLE_ROWS, ownerOrder.size());

        for (int row = 0; row < visible; row++) {
            int ry = ownerListBaseY + row * OWNER_ROW_HEIGHT;
            if (mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + OWNER_ROW_HEIGHT) {
                int idx = ownerStartIndex + row;
                if (idx < ownerOrder.size()) {
                    UUID id = ownerOrder.get(idx);
                    boolean current = ownerSelected.getOrDefault(id, false);
                    int maxOwners = SingleOfferConfig.MAX_CO_OWNERS_PER_SHOP.get();
                    if (listMode == ListMode.OWNERS && countSelectedOwners() >= maxOwners && !current) {
                        return false;
                    }

                    boolean nextVal = !current;
                    ownerSelected.put(id, nextVal);
                    if (listMode == ListMode.OWNERS) {
                        renderOwnerWindow();
                    } else {
                        CompactCheckbox cb = ownerCheckboxes.get(id);
                        if (cb != null) {
                            cb.setSelected(nextVal);
                        }
                    }
                    onDirty.run();
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    return true;
                }
            }
        }

        return false;
    }

    public boolean onMouseDragged(double mouseY) {
        if (!ownerScrolling || !isOwnerScrollActive()) {
            return false;
        }
        updateScrollFromMouseY(mouseY);
        return true;
    }

    public void onMouseReleased() {
        ownerScrolling = false;
    }

    public boolean onMouseScrolled(double mouseX, double mouseY, double scrollY, int leftPos) {
        if (!isOwnerScrollActive() || noPlayers || listDisabled) {
            return false;
        }

        int listX = leftPos + INSET_X_OFFSET;
        int listY = ownerListBaseY - 1;
        if (mouseX >= listX && mouseX <= listX + INSET_WIDTH
                && mouseY >= listY && mouseY <= listY + INSET_HEIGHT) {
            int offRows = getOwnerOffscreenRows();
            if (offRows > 0) {
                ownerScrollOffs = Mth.clamp(ownerScrollOffs - (float) (scrollY / (double) offRows), 0.0F, 1.0F);
                setOwnerScrollFromOffs();
                return true;
            }
        }
        return false;
    }

    public void flushToDraft(AccessSettings.Draft accessDraft) {
        if (listDisabled || accessDraft == null || (ownerOrder.isEmpty() && ownerSelected.isEmpty())) {
            return;
        }

        Map<UUID, String> updated = new HashMap<>();
        for (Map.Entry<UUID, Boolean> entry : ownerSelected.entrySet()) {
            if (Boolean.TRUE.equals(entry.getValue())) {
                UUID id = entry.getKey();
                updated.put(id, resolveName(id, storedNames));
            }
        }

        if (listMode == ListMode.OWNERS) {
            accessDraft.setAdditionalOwners(updated);
            Map<UUID, String> cleanAccessList = new HashMap<>(accessDraft.accessList());
            for (UUID coOwnerId : updated.keySet()) {
                cleanAccessList.remove(coOwnerId);
            }
            accessDraft.setAccessList(cleanAccessList);
        } else {
            accessDraft.setAccessList(updated);
        }
    }

    public int countSelectedOwners() {
        int count = 0;
        for (Boolean selected : ownerSelected.values()) {
            if (Boolean.TRUE.equals(selected)) {
                count++;
            }
        }
        return count;
    }

    private String resolveName(UUID id, Map<UUID, String> stored) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection != null) {
            PlayerInfo info = connection.getPlayerInfo(id);
            if (info != null) {
                return info.getProfile().getName();
            }
        }
        return stored.getOrDefault(id, "");
    }

    public void clearData() {
        ownerCheckboxes.clear();
        ownerOrder.clear();
        ownerSelected.clear();
        ownerStartIndex = 0;
        ownerScrollOffs = 0.0F;
    }

    public void syncWithDraft(AccessSettings.Draft accessDraft) {
        if (accessDraft == null) {
            return;
        }
        clearData();
        populateOwnerData(accessDraft);
    }

    private void populateOwnerData(AccessSettings.Draft accessDraft) {
        ownerOrder.clear();
        ownerSelected.clear();

        boolean isAdminShop = accessDraft.adminShopEnabled();
        Map<UUID, String> current = new HashMap<>(
                listMode == ListMode.OWNERS ? accessDraft.additionalOwners() : accessDraft.accessList());

        if (Minecraft.getInstance().getConnection() != null) {
            Collection<PlayerInfo> players = Minecraft.getInstance().getConnection().getOnlinePlayers();
            for (PlayerInfo info : players) {
                UUID id = info.getProfile().getId();
                if (id.equals(accessDraft.ownerId())) {
                    continue;
                }
                if (!isAdminShop && listMode == ListMode.ACCESS_LIST && accessDraft.additionalOwners().containsKey(id)) {
                    continue;
                }
                ownerOrder.add(id);
                ownerSelected.put(id, current.containsKey(id));
                current.remove(id);
            }
        }

        for (Map.Entry<UUID, String> entry : current.entrySet()) {
            UUID id = entry.getKey();
            if (!isAdminShop && listMode == ListMode.ACCESS_LIST && accessDraft.additionalOwners().containsKey(id)) {
                continue;
            }
            ownerOrder.add(id);
            ownerSelected.put(id, true);
        }

        ownerScrollOffs = 0.0F;
        ownerStartIndex = 0;
    }

    private boolean isOwnerScrollActive() {
        return !listDisabled && ownerOrder.size() > OWNER_VISIBLE_ROWS;
    }

    private int getOwnerOffscreenRows() {
        return Math.max(0, ownerOrder.size() - OWNER_VISIBLE_ROWS);
    }

    private void updateScrollFromMouseY(double mouseY) {
        int barFull = Math.max(1, SCROLLER_TRACK_HEIGHT - SCROLLER_HEIGHT);
        float rel = (float) (mouseY - ownerListBaseY - SCROLLER_HEIGHT / 2.0F) / (float) barFull;
        ownerScrollOffs = Mth.clamp(rel, 0.0F, 1.0F);
        setOwnerScrollFromOffs();
    }

    private void setOwnerScrollFromOffs() {
        int offRows = getOwnerOffscreenRows();
        ownerStartIndex = (int) ((double) (ownerScrollOffs * (float) offRows) + 0.5);
        renderOwnerWindow();
    }

    private void renderOwnerWindow() {
        if (host == null) {
            return;
        }

        ownerCheckboxes.values().forEach(host::removeSettingsWidget);
        ownerCheckboxes.clear();

        if (listDisabled) {
            return;
        }

        int maxOwners = SingleOfferConfig.MAX_CO_OWNERS_PER_SHOP.get();
        boolean limitReached = listMode == ListMode.OWNERS && countSelectedOwners() >= maxOwners;

        int visible = Math.min(OWNER_VISIBLE_ROWS, ownerOrder.size());
        for (int row = 0; row < visible; row++) {
            int idx = ownerStartIndex + row;
            if (idx >= ownerOrder.size()) {
                break;
            }

            UUID id = ownerOrder.get(idx);
            boolean selected = ownerSelected.getOrDefault(id, false);

            CompactCheckbox cb = host.addSettingsWidget(new CompactCheckbox(
                    host.getGuiLeft() + CHECKBOX_X_OFFSET,
                    ownerListBaseY + row * OWNER_ROW_HEIGHT + 1,
                    Component.empty(),
                    host.settingsFont(),
                    selected,
                    12,
                    (checkbox, value) -> {
                        if (limitReached && !selected && value) {
                            return;
                        }
                        ownerSelected.put(id, value);
                        if (listMode == ListMode.OWNERS) {
                            renderOwnerWindow();
                        }
                        onDirty.run();
                    }));

            if (limitReached && !selected) {
                cb.active = false;
            }

            ownerCheckboxes.put(id, cb);
        }
    }
}
