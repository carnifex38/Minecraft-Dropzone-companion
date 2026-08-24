package com.dorosz.dropzone.client.gui;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.inventory.CompanionMenu;
import com.dorosz.dropzone.network.SetArmorVisibilityPayload;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Renders CompanionMenu as two full copies of vanilla's own real inventory-screen background
 * (textures/gui/container/inventory.png, the exact file the real E-key screen uses - reused by
 * direct reference, no new asset, same approach CompanionRenderer already established for the
 * skin texture) side by side: companion on the left, the interacting player on the right - per
 * Peter's explicit ask for "the same menu... for both characters."
 *
 * Each panel also gets a live 3D entity preview via InventoryScreen.renderEntityInInventoryFollowsMouse
 * (a public static vanilla method - the same one the real inventory screen uses for the
 * player's own paper-doll portrait), at the exact same relative position/size vanilla uses,
 * just once per panel: the companion entity on the left, the viewing player on the right.
 */
public class CompanionInventoryScreen extends AbstractContainerScreen<CompanionMenu> {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/gui/container/inventory.png");
    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_HEIGHT = 166;

    private float xMouse;
    private float yMouse;

    public CompanionInventoryScreen(CompanionMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = CompanionMenu.PLAYER_PANEL_X + PANEL_WIDTH;
        this.imageHeight = PANEL_HEIGHT;
        this.inventoryLabelY = 10000; // hide vanilla's default "Inventory" label - drawn per-panel instead, see renderLabels below
    }

    // One small ArmorVisibilityDot per companion armor piece - Peter's own ask, refined once he
    // saw the first pass (a full vanilla Checkbox with a "Hide" label to the right of each slot):
    // "can we instead have these small dots that they can click on to toggle?" Scoped to the
    // COMPANION's own panel only - same "Peter only asked about the companion's side" precedent
    // already established for this screen's stats-area repurposing. Sized/positioned to sit right
    // at each slot's own top-right corner - see ArmorVisibilityDot's own doc comment.
    private static final int VISIBILITY_DOT_SIZE = 7;

    @Override
    protected void init() {
        super.init();
        CompanionEntity companion = this.getMenu().getCompanion();
        for (int i = 0; i < CompanionMenu.ARMOR_ORDER.length; i++) {
            EquipmentSlot slot = CompanionMenu.ARMOR_ORDER[i];
            int slotX = this.leftPos + CompanionMenu.COMPANION_PANEL_X + CompanionMenu.ARMOR_X;
            int slotY = this.topPos + CompanionMenu.ARMOR_Y + i * 18;
            // Centered roughly ON the slot's own top-right corner point (half in, half out) -
            // matches the reference Peter pointed at, rather than floating in free space beside
            // the slot the way the checkbox version did.
            int dotX = slotX + 18 - VISIBILITY_DOT_SIZE / 2;
            int dotY = slotY - VISIBILITY_DOT_SIZE / 2;
            this.addRenderableWidget(new ArmorVisibilityDot(
                    dotX, dotY, VISIBILITY_DOT_SIZE, Component.literal(armorPieceName(slot)),
                    () -> companion.isArmorHidden(slot),
                    hidden -> PacketDistributor.sendToServer(new SetArmorVisibilityPayload(companion.getId(), slot, hidden))
            ));
        }
    }

    /** Real item names ("Helmet"/"Chestplate"/...) rather than the raw EquipmentSlot enum name -
     *  purely for the dot's own hover tooltip/narration text (see ArmorVisibilityDot). */
    private static String armorPieceName(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> "Helmet";
            case CHEST -> "Chestplate";
            case LEGS -> "Leggings";
            case FEET -> "Boots";
            default -> slot.getName();
        };
    }

    // Bounding box of vanilla's baked-in 2x2 crafting grid + arrow + result slot art within
    // the inventory.png panel (crafting slots at local x=98/116,y=18/36 per InventoryMenu's
    // real construction loop; result slot at 154,28 - this box covers all of it with a small
    // margin). The companion doesn't craft, and there are no real slots behind this area on
    // its panel (never added any there), so it's just dead decoration - painted over with the
    // panel's own background color instead, deliberately left blank rather than repurposed
    // yet, per Peter's own framing ("leave this open for some other information later, maybe
    // stats"). Player's panel is untouched - Peter only asked about the companion's side.
    private static final int CRAFTING_AREA_X1 = 92;
    private static final int CRAFTING_AREA_Y1 = 9;
    private static final int CRAFTING_AREA_X2 = 175;
    private static final int CRAFTING_AREA_Y2 = 61;
    // Vanilla's own standard light-gray container-panel background (0xC6C6C6) - matches
    // inventory.png's real background color, so the cover reads as "blank panel," not a patch.
    private static final int PANEL_BACKGROUND_COLOR = 0xFFC6C6C6;

    // Single static heart/armor icons, purely for visual labeling - Peter's own explicit
    // simplification after seeing the first pass (a full row of hearts + a full row of armor
    // icons, mirroring the real player HUD exactly): "keep it simple... a heart and Armor icon
    // just for style." Real vanilla sprites, reused by direct reference (same approach as
    // everywhere else in this screen), just the single "full" variant of each rather than the
    // whole per-point row.
    private static final ResourceLocation HEART_ICON_SPRITE = ResourceLocation.withDefaultNamespace("hud/heart/full");
    private static final ResourceLocation ARMOR_ICON_SPRITE = ResourceLocation.withDefaultNamespace("hud/armor_full");
    private static final int STATS_ICON_SIZE = 9;
    private static final int STATS_X = CRAFTING_AREA_X1 + 2;
    private static final int STATS_HEALTH_ROW_Y = CRAFTING_AREA_Y1 + 4;
    private static final int STATS_BAR_X = STATS_X + STATS_ICON_SIZE + 3;
    private static final int STATS_BAR_WIDTH = 64;
    private static final int STATS_BAR_HEIGHT = 8;
    private static final int STATS_ARMOR_ROW_Y = STATS_HEALTH_ROW_Y + STATS_BAR_HEIGHT + 6;
    // Dark backdrop behind the bar's unfilled portion - same simple bar convention vanilla's own
    // XP bar uses (black border, dark interior, colored fill).
    private static final int HEALTH_BAR_BORDER_COLOR = 0xFF000000;
    private static final int HEALTH_BAR_BACKGROUND_COLOR = 0xFF3F3F3F;
    // The two ends of the health-bar color gradient Peter asked for - green at full health,
    // dark red at critical - blended per-channel by current health fraction, not a hard
    // threshold swap, so the color shifts smoothly as health drops rather than snapping.
    private static final int HEALTH_BAR_HEALTHY_COLOR = 0x00C800;
    private static final int HEALTH_BAR_CRITICAL_COLOR = 0x8B0000;
    // Same dark-gray vanilla panel-text color CompanionMenu's own item-count numbers already use
    // implicitly via Slot's own default rendering - text sitting ON the light panel background,
    // unlike the white title labels above the panel (see renderLabels' own doc comment for why
    // those are white instead).
    private static final int STATS_TEXT_COLOR = 0x404040;

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x + CompanionMenu.COMPANION_PANEL_X, y, 0, 0, PANEL_WIDTH, PANEL_HEIGHT);
        graphics.blit(TEXTURE, x + CompanionMenu.PLAYER_PANEL_X, y, 0, 0, PANEL_WIDTH, PANEL_HEIGHT);
        // MAINHAND (companion-only - see CompanionMenu's own class doc) sits at a position
        // vanilla's own inventory.png never baked a real slot-box graphic into - that spot is
        // ordinarily blank filler between the crafting grid and the offhand slot, which is why it
        // "doesn't look like a slot the way the shield has it" (Peter's own report). Fixed by
        // copying the texture's own REAL offhand slot-box art - sampled from the exact same
        // texture at OFFHAND_X/Y, where a real baked slot box already exists - onto the mainhand
        // position instead of inventing a new asset: pixel-identical to every other real slot box
        // on this screen, not an approximation of one.
        graphics.blit(
                TEXTURE, x + CompanionMenu.COMPANION_PANEL_X + CompanionMenu.MAINHAND_X, y + CompanionMenu.MAINHAND_Y,
                CompanionMenu.OFFHAND_X, CompanionMenu.OFFHAND_Y, 18, 18
        );
        graphics.fill(
                x + CompanionMenu.COMPANION_PANEL_X + CRAFTING_AREA_X1, y + CRAFTING_AREA_Y1,
                x + CompanionMenu.COMPANION_PANEL_X + CRAFTING_AREA_X2, y + CRAFTING_AREA_Y2,
                PANEL_BACKGROUND_COLOR
        );
        this.renderCompanionStats(graphics, x + CompanionMenu.COMPANION_PANEL_X, y);

        Player viewer = Minecraft.getInstance().player;
        InventoryScreen.renderEntityInInventoryFollowsMouse(
                graphics,
                x + CompanionMenu.COMPANION_PANEL_X + 26, y + 8, x + CompanionMenu.COMPANION_PANEL_X + 75, y + 78,
                30, 0.0625F, this.xMouse, this.yMouse, this.getMenu().getCompanion()
        );
        if (viewer != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(
                    graphics,
                    x + CompanionMenu.PLAYER_PANEL_X + 26, y + 8, x + CompanionMenu.PLAYER_PANEL_X + 75, y + 78,
                    30, 0.0625F, this.xMouse, this.yMouse, viewer
            );
        }
    }

    /**
     * Fills the reserved blank area (see CRAFTING_AREA_*'s own doc comment - Peter's own
     * framing was "leave this open for some other information later, maybe stats") with a
     * health bar and an armor value, read fresh from the real companion entity every frame - so
     * this updates live while the screen is open, not a static snapshot taken when it was
     * opened. Both getHealth()/getMaxHealth() and getArmorValue() are the exact same real
     * attribute-driven values the damage-reduction formula itself uses (see CompanionEntity's
     * own hurt() debug logging, added after confirming this exact parity with Peter), so what's
     * shown here is a genuinely accurate readout, not an approximation.
     *
     * Simplified to this shape after Peter saw the first pass (a full row of hearts + a full
     * row of armor icons, mirroring vanilla's own player HUD exactly) and asked for something
     * plainer: a single color-graded bar for health (green when healthy, dark red when
     * critical) and a plain number for armor, with one static heart/armor icon each just for
     * visual labeling.
     */
    private void renderCompanionStats(GuiGraphics graphics, int panelX, int panelY) {
        CompanionEntity companion = this.getMenu().getCompanion();
        float health = companion.getHealth();
        float maxHealth = companion.getMaxHealth();

        graphics.blitSprite(HEART_ICON_SPRITE, panelX + STATS_X, panelY + STATS_HEALTH_ROW_Y, STATS_ICON_SIZE, STATS_ICON_SIZE);
        this.renderHealthBar(graphics, panelX + STATS_BAR_X, panelY + STATS_HEALTH_ROW_Y, health, maxHealth);

        int armorValue = companion.getArmorValue();
        graphics.blitSprite(ARMOR_ICON_SPRITE, panelX + STATS_X, panelY + STATS_ARMOR_ROW_Y, STATS_ICON_SIZE, STATS_ICON_SIZE);
        graphics.drawString(
                this.font, "Armor: " + armorValue,
                panelX + STATS_BAR_X, panelY + STATS_ARMOR_ROW_Y + 1, STATS_TEXT_COLOR, false
        );
    }

    /** The health bar itself - a black-bordered, dark-backed rectangle with a colored fill
     *  scaled to the current health fraction (see HEALTH_BAR_HEALTHY_COLOR/CRITICAL_COLOR's own
     *  doc comment for the color gradient), with the real "20.0 / 20.0" numbers centered on top
     *  in white - a shadowed drawCenteredString reads clearly regardless of what the underlying
     *  fill color happens to be, from bright green through dark red. */
    private void renderHealthBar(GuiGraphics graphics, int barX, int barY, float health, float maxHealth) {
        graphics.fill(barX - 1, barY - 1, barX + STATS_BAR_WIDTH + 1, barY + STATS_BAR_HEIGHT + 1, HEALTH_BAR_BORDER_COLOR);
        graphics.fill(barX, barY, barX + STATS_BAR_WIDTH, barY + STATS_BAR_HEIGHT, HEALTH_BAR_BACKGROUND_COLOR);
        float fraction = maxHealth > 0.0F ? Mth.clamp(health / maxHealth, 0.0F, 1.0F) : 0.0F;
        int filledWidth = Math.round(STATS_BAR_WIDTH * fraction);
        if (filledWidth > 0) {
            graphics.fill(barX, barY, barX + filledWidth, barY + STATS_BAR_HEIGHT, healthBarColor(fraction));
        }
        graphics.drawCenteredString(
                this.font, String.format("%.1f / %.1f", health, maxHealth),
                barX + STATS_BAR_WIDTH / 2, barY, 0xFFFFFF
        );
    }

    /** Blends HEALTH_BAR_CRITICAL_COLOR toward HEALTH_BAR_HEALTHY_COLOR per RGB channel by the
     *  current health fraction, rather than a hard threshold swap - the bar's color shifts
     *  smoothly as health drops instead of snapping abruptly at some cutoff. */
    private static int healthBarColor(float fraction) {
        fraction = Mth.clamp(fraction, 0.0F, 1.0F);
        int r = Math.round(Mth.lerp(fraction, (HEALTH_BAR_CRITICAL_COLOR >> 16) & 0xFF, (HEALTH_BAR_HEALTHY_COLOR >> 16) & 0xFF));
        int g = Math.round(Mth.lerp(fraction, (HEALTH_BAR_CRITICAL_COLOR >> 8) & 0xFF, (HEALTH_BAR_HEALTHY_COLOR >> 8) & 0xFF));
        int b = Math.round(Mth.lerp(fraction, HEALTH_BAR_CRITICAL_COLOR & 0xFF, HEALTH_BAR_HEALTHY_COLOR & 0xFF));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** How far above each panel's own top edge its title is drawn. */
    private static final int TITLE_Y = -12;

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // Deliberately not calling super (vanilla's default single-title draw assumes one
        // panel) - one small title per panel instead, positioned above each one rather than
        // inside the top-left corner (the original placement visibly clipped into the panel's
        // own top border). This coordinate space is relative to leftPos/topPos (the render()
        // pose is already translated by the time renderLabels runs, verified by reading
        // AbstractContainerScreen.render() directly), so a negative Y here genuinely lands
        // above the panel, not just near its top edge. White instead of the usual dark gray
        // panel-title color (0x404040) since this now sits over the darkened background behind
        // the screen, not over the light panel itself - dark gray would be unreadable there.
        graphics.drawString(this.font, this.getMenu().getCompanion().getDisplayName(), CompanionMenu.COMPANION_PANEL_X + 8, TITLE_Y, 0xFFFFFF, false);
        graphics.drawString(this.font, Component.translatable("container.inventory"), CompanionMenu.PLAYER_PANEL_X + 8, TITLE_Y, 0xFFFFFF, false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
        // Matches vanilla InventoryScreen's own ordering exactly (captured AFTER this frame's
        // renderBg already ran) - a harmless one-frame lag in the preview's mouse-follow,
        // imperceptible at normal frame rates, not worth working around.
        this.xMouse = (float) mouseX;
        this.yMouse = (float) mouseY;
    }

    /**
     * A small, compact per-armor-slot visibility toggle - no built-in vanilla widget renders as
     * a plain colored square this small (Checkbox's own real box art is a fixed 17x17 sprite, too
     * big for "a small dot"), so this is a minimal custom AbstractWidget rather than a shrunk
     * vanilla one. Reads its current state fresh every render call via a BooleanSupplier (so it
     * always reflects the real server-synced value, never a stale local copy) and fires a
     * Consumer&lt;Boolean&gt; with the new state on click - the same "plain constructor-injected
     * callback, no reference back to the owning screen" shape CompanionScreen's own
     * HomeRadiusSlider already established for a self-contained widget.
     *
     * Filled white when the piece is shown (the normal/default state) and dark when hidden - an
     * at-a-glance "lit = visible" reading, the same convention a layer panel's eye icon uses.
     */
    private static final class ArmorVisibilityDot extends AbstractWidget {
        private static final int BORDER_COLOR = 0xFF000000;
        private static final int SHOWN_COLOR = 0xFFFFFFFF;
        private static final int HIDDEN_COLOR = 0xFF3F3F3F;

        private final BooleanSupplier isHidden;
        private final Consumer<Boolean> onToggle;

        ArmorVisibilityDot(int x, int y, int size, Component narrationName, BooleanSupplier isHidden, Consumer<Boolean> onToggle) {
            super(x, y, size, size, narrationName);
            this.isHidden = isHidden;
            this.onToggle = onToggle;
        }

        @Override
        protected void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
            boolean hidden = this.isHidden.getAsBoolean();
            // Refreshed every frame (cheap - a single Tooltip.create call) rather than set once
            // at construction, so the text stays accurate across a toggle without needing this
            // widget to be rebuilt.
            this.setTooltip(Tooltip.create(Component.literal(
                    hidden ? this.getMessage().getString() + ": hidden (click to show)" : this.getMessage().getString() + ": click to hide"
            )));
            guiGraphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, BORDER_COLOR);
            guiGraphics.fill(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1, this.getY() + this.height - 1, hidden ? HIDDEN_COLOR : SHOWN_COLOR);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (this.active && this.visible && button == 0 && this.isMouseOver(mouseX, mouseY)) {
                this.onToggle.accept(!this.isHidden.getAsBoolean());
                return true;
            }
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }
}
