package com.dorosz.dropzone.client.gui;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

import com.dorosz.dropzone.client.growth.GrowthClientView;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.GrowthOffers;
import com.dorosz.dropzone.growth.network.ChooseGrowthPerkPayload;
import com.dorosz.dropzone.growth.network.GrowthDefinitionsPayload;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.growth.network.ResetGrowthPayload;
import com.dorosz.dropzone.growth.view.BondProgress;
import com.dorosz.dropzone.growth.view.GrowthTreeView;
import com.dorosz.dropzone.growth.view.PerkText;
import com.dorosz.dropzone.growth.view.RomanNumerals;
import com.dorosz.dropzone.social.RelationshipTier;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

final class GrowthTabPanel {
    static final int BUTTON_HEIGHT = 20;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int INNER_GAP = 4;
    private static final int INDENT = 8;
    private static final int TITLE_ROW_HEIGHT = 16;
    private static final int WAITING_COLOR = 0xFFF2C94C;

    private final CompanionEntity companion;
    private final Runnable rebuild;
    private String expandedKey = "";
    private boolean expansionSeeded;
    private boolean resetArmed;
    private String offerArmedKey = "";

    GrowthTabPanel(CompanionEntity companion, Runnable rebuild) {
        this.companion = companion;
        this.rebuild = rebuild;
    }

    void disarm() {
        this.resetArmed = false;
        this.offerArmedKey = "";
    }

    int build(int x, int y, int w, Optional<GrowthClientView.Snapshot> snapshot, Consumer<AbstractWidget> add) {
        add.accept(new SectionLabel(x, y, w, Component.translatable("dropzone.screen.growth.title")));
        y += TITLE_ROW_HEIGHT;
        if (snapshot.isEmpty()) {
            WrappedTextRow loading = new WrappedTextRow(x, y, w, Component.translatable("dropzone.screen.growth.loading"));
            add.accept(loading);
            return y + loading.getHeight() + ROW_GAP;
        }
        GrowthClientView.Snapshot view = snapshot.get();
        this.seedExpansion(view);

        y = this.addMeters(x, y, w, view, add);
        y = this.addReset(x, y, w, add);

        for (GrowthTreeView.TrackView track : view.tree().tracks()) {
            Component trackName = trackName(track.id());
            Component header = track.picksWaiting() > 0
                    ? Component.translatable("dropzone.screen.growth.track_waiting", trackName, track.picksWaiting())
                    : trackName;
            add.accept(new SectionLabel(x, y, w, header));
            y += TITLE_ROW_HEIGHT;
            for (GrowthTreeView.TierView tier : track.tiers()) {
                y = this.addTier(x, y, w, view, track, tier, add);
            }
            y += ROW_GAP - INNER_GAP;
        }
        return y;
    }

    private void seedExpansion(GrowthClientView.Snapshot view) {
        if (this.expansionSeeded) {
            return;
        }
        this.expansionSeeded = true;
        for (GrowthTreeView.TrackView track : view.tree().tracks()) {
            for (GrowthTreeView.TierView tier : track.tiers()) {
                if (tier.isPickable()) {
                    this.expandedKey = tierKey(track.id(), tier.index());
                    return;
                }
            }
        }
    }

    private int addMeters(int x, int y, int w, GrowthClientView.Snapshot view, Consumer<AbstractWidget> add) {
        var combat = view.combat();
        Component combatLabel = combat.atMaxLevel()
                ? Component.translatable("dropzone.screen.growth.combat_level_max", combat.level())
                : Component.translatable("dropzone.screen.growth.combat_level", combat.level());
        Component combatValue = combat.atMaxLevel()
                ? Component.translatable("dropzone.screen.growth.xp_total", combat.totalXp())
                : Component.translatable("dropzone.screen.growth.xp_progress", combat.xpIntoLevel(), combat.xpForNextLevel());
        add.accept(new GrowthMeterBar(x, y, w, combatLabel, combatValue, combat.fractionToNextLevel()));
        y += GrowthMeterBar.HEIGHT + INNER_GAP;

        BondProgress bond = view.bond();
        Component bondLabel = Component.translatable("dropzone.screen.growth.bond", tierName(bond.tier()));
        Component bondValue = bond.atTopTier()
                ? Component.translatable("dropzone.screen.growth.bond_top")
                : Component.translatable("dropzone.screen.growth.bond_progress", bond.pointsIntoTier(), bond.pointsForNextTier());
        add.accept(new GrowthMeterBar(x, y, w, bondLabel, bondValue, bond.fractionToNextTier()));
        y += GrowthMeterBar.HEIGHT + INNER_GAP;

        int waiting = view.tree().picksWaiting();
        add.accept(new InfoRow(
                x, y, w, ROW_HEIGHT,
                Component.translatable("dropzone.screen.growth.picks_waiting"),
                Component.literal(Integer.toString(waiting)),
                waiting > 0 ? WAITING_COLOR : 0xFFFFFFFF
        ));
        y += ROW_HEIGHT;
        if (view.keepsake().isPresent()) {
            y += INNER_GAP;
            add.accept(new GrowthKeepsakeRow(x, y, w, Component.translatable("dropzone.screen.growth.keepsake"), view.keepsake().get()));
            y += GrowthKeepsakeRow.HEIGHT;
        }
        return y + ROW_GAP;
    }

    private int addReset(int x, int y, int w, Consumer<AbstractWidget> add) {
        Component label = Component.translatable(this.resetArmed ? "dropzone.screen.growth.reset_confirm" : "dropzone.screen.growth.reset");
        add.accept(new ConfirmButton(x, y, w, ROW_HEIGHT, label, this.resetArmed, this::onResetClicked));
        y += ROW_HEIGHT + INNER_GAP;
        WrappedTextRow hint = new WrappedTextRow(x, y, w, Component.translatable("dropzone.screen.growth.reset_hint"));
        add.accept(hint);
        return y + hint.getHeight() + ROW_GAP;
    }

    private void onResetClicked() {
        if (!this.resetArmed) {
            this.resetArmed = true;
            this.rebuild.run();
            return;
        }
        this.resetArmed = false;
        PacketDistributor.sendToServer(new ResetGrowthPayload(this.companion.getId()));
        this.rebuild.run();
    }

    private int addTier(
            int x, int y, int w,
            GrowthClientView.Snapshot view,
            GrowthTreeView.TrackView track,
            GrowthTreeView.TierView tier,
            Consumer<AbstractWidget> add
    ) {
        String key = tierKey(track.id(), tier.index());
        boolean hidden = tier.state() == GrowthTreeView.TierState.HIDDEN;
        boolean expanded = !hidden && key.equals(this.expandedKey);
        add.accept(new GrowthTierRow(
                x, y, w,
                tierLabel(track, tier),
                tierValue(view, tier),
                tier.state(),
                expanded,
                !hidden,
                () -> this.toggle(key)
        ));
        y += GrowthTierRow.HEIGHT + INNER_GAP;
        return expanded ? this.addTierDetail(x + INDENT, y, w - INDENT, view, track, tier, add) : y;
    }

    private void toggle(String key) {
        this.expandedKey = key.equals(this.expandedKey) ? "" : key;
        this.offerArmedKey = "";
        this.rebuild.run();
    }

    private int addTierDetail(
            int x, int y, int w,
            GrowthClientView.Snapshot view,
            GrowthTreeView.TrackView track,
            GrowthTreeView.TierView tier,
            Consumer<AbstractWidget> add
    ) {
        if (tier.isPickable()) {
            add.accept(new SectionLabel(x, y, w, Component.translatable("dropzone.screen.growth.decision")));
            y += TITLE_ROW_HEIGHT;
            WrappedTextRow hint = new WrappedTextRow(x, y, w, Component.translatable("dropzone.screen.growth.decision_hint"));
            add.accept(hint);
            y += hint.getHeight() + INNER_GAP;
        }
        for (GrowthTreeView.SlotView slot : tier.slots()) {
            if (slot.lane() != GrowthLane.ALL || slot.group().isPresent()) {
                add.accept(new SectionLabel(x, y, w, slotCaption(slot)));
                y += TITLE_ROW_HEIGHT;
            }
            for (GrowthTreeView.OptionView option : slot.options()) {
                y = this.addCard(x, y, w, view, track, tier, slot, option, add);
            }
        }
        return y + INNER_GAP;
    }

    private int addCard(
            int x, int y, int w,
            GrowthClientView.Snapshot view,
            GrowthTreeView.TrackView track,
            GrowthTreeView.TierView tier,
            GrowthTreeView.SlotView slot,
            GrowthTreeView.OptionView option,
            Consumer<AbstractWidget> add
    ) {
        Optional<GrowthDefinitionsPayload.PerkEntry> perk = view.perk(option.perkId());
        boolean actionable = option.state() == GrowthTreeView.OptionState.AVAILABLE && tier.isPickable();
        boolean carriesOffered = option.offer().map(GrowthTabPanel::carriesOffered).orElse(true);
        boolean chooseable = actionable && carriesOffered;
        Component note = cardNote(slot, option, perk);
        if (actionable && !carriesOffered && note.getString().isEmpty()) {
            note = Component.translatable("dropzone.screen.growth.offer_missing");
        }
        GrowthPerkCard card = new GrowthPerkCard(
                x, y, w,
                iconFor(perk),
                perkName(option.perkId()),
                cardTag(option.state()),
                perkDescription(option.perkId(), perk),
                option.offer().map(offer -> riddleText(offer.riddleKey())).orElse(Component.empty()),
                perkSuits(option.perkId()),
                note,
                cardLook(option.state(), actionable),
                chooseable
        );
        add.accept(card);
        if (chooseable && option.offer().isPresent()) {
            String key = tierKey(track.id(), tier.index()) + ":" + slot.index() + ":" + option.index();
            boolean armed = key.equals(this.offerArmedKey);
            Component label = Component.translatable(armed ? "dropzone.screen.growth.offer_confirm" : "dropzone.screen.growth.offer");
            add.accept(new ConfirmButton(
                    x + GrowthPerkCard.PADDING, card.buttonTop(), w - 2 * GrowthPerkCard.PADDING, BUTTON_HEIGHT, label, armed, false,
                    () -> this.onOfferClicked(key, track.id(), tier.index(), slot.index(), option.index())
            ));
        } else if (chooseable) {
            Button choose = Button.builder(
                    Component.translatable("dropzone.screen.growth.choose"),
                    button -> this.choose(track.id(), tier.index(), slot.index(), option.index())
            ).bounds(x + GrowthPerkCard.PADDING, card.buttonTop(), w - 2 * GrowthPerkCard.PADDING, BUTTON_HEIGHT).build();
            add.accept(choose);
        }
        return y + card.getHeight() + INNER_GAP;
    }

    private void onOfferClicked(String key, String trackId, int tierIndex, int slotIndex, int optionIndex) {
        if (!key.equals(this.offerArmedKey)) {
            this.offerArmedKey = key;
            this.rebuild.run();
            return;
        }
        this.offerArmedKey = "";
        this.choose(trackId, tierIndex, slotIndex, optionIndex);
        this.rebuild.run();
    }

    private static boolean carriesOffered(TreeDefinition.Offer offer) {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && GrowthOffers.carries(player.getInventory(), offer.itemTag());
    }

    private static Component riddleText(String riddleKey) {
        return I18n.exists(riddleKey) ? Component.translatable(riddleKey).withStyle(ChatFormatting.ITALIC) : Component.empty();
    }

    private void choose(String trackId, int tierIndex, int slotIndex, int optionIndex) {
        PacketDistributor.sendToServer(new ChooseGrowthPerkPayload(this.companion.getId(), trackId, tierIndex, slotIndex, optionIndex));
    }

    private static String tierKey(String trackId, int tierIndex) {
        return trackId + ":" + tierIndex;
    }

    private static Component tierLabel(GrowthTreeView.TrackView track, GrowthTreeView.TierView tier) {
        String numeral = RomanNumerals.of(tier.index() + 1);
        if (tier.state() == GrowthTreeView.TierState.HIDDEN) {
            return Component.literal(numeral);
        }
        if (tier.secret()) {
            return Component.literal(numeral + "  ").append(Component.translatable("dropzone.screen.growth.life_bond"));
        }
        Component requirement = switch (track.meter()) {
            case COMBAT_LEVEL -> Component.translatable("dropzone.screen.growth.unlock_level", tier.unlock().level());
            case BOND -> tier.unlock().tier().<Component>map(GrowthTabPanel::tierName).orElse(Component.empty());
        };
        return Component.literal(numeral + "  ").append(requirement);
    }

    private static Component tierValue(GrowthClientView.Snapshot view, GrowthTreeView.TierView tier) {
        return switch (tier.state()) {
            case PICKED -> tier.slots().stream()
                    .flatMap(slot -> slot.options().stream())
                    .filter(option -> option.state() == GrowthTreeView.OptionState.PICKED)
                    .findFirst()
                    .map(option -> perkName(option.perkId()))
                    .orElse(Component.empty());
            case WAITING -> Component.translatable("dropzone.screen.growth.choose_prompt");
            case QUEUED -> Component.translatable("dropzone.screen.growth.queued");
            case LOCKED -> Component.translatable("dropzone.screen.growth.locked");
            case HIDDEN -> Component.translatable("dropzone.screen.growth.secret");
        };
    }

    private static Component slotCaption(GrowthTreeView.SlotView slot) {
        String key = slot.group().isPresent()
                ? "dropzone.screen.growth.group." + slot.group().get()
                : "dropzone.screen.growth.lane." + slot.lane().jsonName();
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(slot.group().orElse(slot.lane().jsonName()));
    }

    private static Component cardTag(GrowthTreeView.OptionState state) {
        return switch (state) {
            case PICKED -> Component.translatable("dropzone.screen.growth.chosen");
            case NOT_CHOSEN -> Component.translatable("dropzone.screen.growth.not_chosen");
            default -> Component.empty();
        };
    }

    private static Component cardNote(GrowthTreeView.SlotView slot, GrowthTreeView.OptionView option, Optional<GrowthDefinitionsPayload.PerkEntry> perk) {
        if (!slot.laneActive()) {
            return Component.translatable("dropzone.screen.growth.lane_inactive");
        }
        if (option.state() == GrowthTreeView.OptionState.UNAVAILABLE && perk.isPresent() && !perk.get().requiresMod().isEmpty()) {
            return Component.translatable("dropzone.screen.growth.needs_mod", perk.get().requiresMod());
        }
        return Component.empty();
    }

    private static GrowthPerkCard.Look cardLook(GrowthTreeView.OptionState state, boolean chooseable) {
        if (state == GrowthTreeView.OptionState.PICKED) {
            return GrowthPerkCard.Look.CHOSEN;
        }
        return chooseable ? GrowthPerkCard.Look.NORMAL : GrowthPerkCard.Look.DIM;
    }

    private static ItemStack iconFor(Optional<GrowthDefinitionsPayload.PerkEntry> perk) {
        ResourceLocation id = perk.map(entry -> ResourceLocation.tryParse(entry.icon())).orElse(null);
        return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
    }

    private static Component perkName(String perkId) {
        String key = PerkText.nameKey(perkId);
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(perkId);
    }

    private static Component perkDescription(String perkId, Optional<GrowthDefinitionsPayload.PerkEntry> perk) {
        String key = PerkText.descriptionKey(perkId);
        if (!I18n.exists(key)) {
            return Component.empty();
        }
        Object[] values = perk.map(entry -> entry.values().toArray()).orElse(new Object[0]);
        return Component.translatable(key, values);
    }

    private static Component perkSuits(String perkId) {
        String key = PerkText.suitsKey(perkId);
        return I18n.exists(key) ? Component.translatable(key) : Component.empty();
    }

    private static Component trackName(String trackId) {
        String key = "dropzone.screen.growth.track." + trackId;
        return I18n.exists(key) ? Component.translatable(key) : Component.literal(trackId);
    }

    private static Component tierName(RelationshipTier tier) {
        return Component.translatable("dropzone.relationship_tier." + tier.name().toLowerCase(Locale.ROOT));
    }
}
