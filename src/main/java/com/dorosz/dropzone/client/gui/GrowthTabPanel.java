package com.dorosz.dropzone.client.gui;

import java.util.ArrayList;
import java.util.List;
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
import com.dorosz.dropzone.growth.view.GrowthProgress;
import com.dorosz.dropzone.growth.view.GrowthTreeLayout;
import com.dorosz.dropzone.growth.view.GrowthTreeView;
import com.dorosz.dropzone.growth.view.PerkText;
import com.dorosz.dropzone.growth.view.RomanNumerals;
import com.dorosz.dropzone.social.RelationshipTier;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

final class GrowthTabPanel {
    static final int BUTTON_HEIGHT = 20;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int INNER_GAP = 4;
    private static final int WAITING_COLOR = 0xFFF2C94C;
    private static final int MUTED_TEXT = 0xFF8F8F8F;
    private static final int LINE_IDLE = 0xFF3C3C3C;
    private static final int LINE_MUTED = 0xFF2A2A2A;
    private static final int CAPTION_COLOR = 0xFFB3B3B3;
    private static final int CAPTION_MUTED = 0xFF5C5C5C;
    private static final int MAX_NUMERAL_TIERS = 14;

    private final CompanionEntity companion;
    private final Runnable rebuild;
    private String selectedKey = "";
    private boolean selectionSeeded;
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

    BehaviorHintPanel.Content overview(Component name, GrowthClientView.Snapshot view, boolean compact, int textWidth, float textScale) {
        GrowthProgress progress = GrowthProgress.of(view.tree());
        Component title = Component.translatable("dropzone.screen.growth.overview_title", name);
        Component text = overviewText(name, view.tree().picksWaiting(), progress);
        List<Component> chips = compact ? List.of() : progressChips(progress, false);
        Font font = Minecraft.getInstance().font;
        if (!BehaviorHintPanel.chipsFit(font, chips, textWidth, textScale)) {
            chips = progressChips(progress, true);
            if (!BehaviorHintPanel.chipsFit(font, chips, textWidth, textScale)) {
                chips = List.of();
            }
        }
        return new BehaviorHintPanel.Content(title, text, chips);
    }

    private static Component overviewText(Component name, int waiting, GrowthProgress progress) {
        if (waiting > 0) {
            return Component.translatable("dropzone.screen.growth.overview.waiting", name, waiting);
        }
        if (progress.nextCombat().isPresent() && progress.nextBond().isPresent()) {
            return Component.translatable(
                    "dropzone.screen.growth.overview.next_both", name, progress.nextCombat().get().unlock().level(), nextPickValue(progress.nextBond().get()));
        }
        if (progress.nextCombat().isPresent()) {
            return Component.translatable("dropzone.screen.growth.overview.next_combat", name, progress.nextCombat().get().unlock().level());
        }
        if (progress.nextBond().isPresent()) {
            return Component.translatable("dropzone.screen.growth.overview.next_bond", name, nextPickValue(progress.nextBond().get()));
        }
        return Component.translatable("dropzone.screen.growth.overview.complete", name);
    }

    private static List<Component> progressChips(GrowthProgress progress, boolean shortLabels) {
        List<Component> chips = new ArrayList<>();
        Component chosenLabel = Component.translatable(shortLabels ? "dropzone.screen.growth.perks_chosen_short" : "dropzone.screen.growth.perks_chosen");
        chips.add(chip(chosenLabel, Component.literal(progress.chosen() + " / " + progress.total())));
        progress.nextCombat().ifPresent(next -> chips.add(chip(nextPickLabel(next, shortLabels), nextPickValue(next))));
        progress.nextBond().ifPresent(next -> chips.add(chip(nextPickLabel(next, shortLabels), nextPickValue(next))));
        return chips;
    }

    private static Component nextPickLabel(GrowthProgress.NextPick next, boolean shortLabels) {
        return shortLabels
                ? Component.translatable("dropzone.screen.growth.next_pick_short")
                : Component.translatable("dropzone.screen.growth.next_pick", trackName(next.trackId()));
    }

    private static Component nextPickValue(GrowthProgress.NextPick next) {
        return next.unlock().tier().<Component>map(GrowthTabPanel::tierName)
                .orElseGet(() -> Component.translatable("dropzone.screen.growth.level", next.unlock().level()));
    }

    private static Component chip(Component label, Component value) {
        return Component.translatable("dropzone.screen.growth.chip", label, value);
    }

    int build(int x, int y, int w, float textScale, Optional<GrowthClientView.Snapshot> snapshot, Consumer<AbstractWidget> add) {
        if (snapshot.isEmpty()) {
            GrowthTextBlock loading = new GrowthTextBlock(x, y, w, textScale, Component.empty(), Component.translatable("dropzone.screen.growth.loading"));
            add.accept(loading);
            return y + loading.getHeight() + ROW_GAP;
        }
        GrowthClientView.Snapshot view = snapshot.get();
        this.seedSelection(view);

        y = this.addTree(x, y, w, textScale, view, add);
        if (view.keepsake().isPresent()) {
            add.accept(new GrowthKeepsakeRow(x, y, w, textScale, Component.translatable("dropzone.screen.growth.keepsake"), view.keepsake().get()));
            y += GrowthKeepsakeRow.MIN_HEIGHT + ROW_GAP;
        }
        GrowthTreeLegend legend = new GrowthTreeLegend(x, y, w, textScale);
        add.accept(legend);
        y += legend.getHeight() + ROW_GAP + INNER_GAP;
        return this.addReset(x, y, w, textScale, add);
    }

    private void seedSelection(GrowthClientView.Snapshot view) {
        if (this.selectionSeeded) {
            return;
        }
        this.selectionSeeded = true;
        for (GrowthTreeView.TrackView track : view.tree().tracks()) {
            for (GrowthTreeView.TierView tier : track.tiers()) {
                if (tier.isPickable()) {
                    int slotIndex = 0;
                    for (GrowthTreeView.SlotView slot : tier.slots()) {
                        if (slot.laneActive()) {
                            slotIndex = slot.index();
                            break;
                        }
                    }
                    this.selectedKey = selectionKey(track.id(), tier.index(), slotIndex);
                    return;
                }
            }
        }
    }

    private int addReset(int x, int y, int w, float textScale, Consumer<AbstractWidget> add) {
        Component label = Component.translatable(this.resetArmed ? "dropzone.screen.growth.reset_confirm" : "dropzone.screen.growth.reset");
        add.accept(new ConfirmButton(x, y, w, ROW_HEIGHT, label, this.resetArmed, this::onResetClicked));
        y += ROW_HEIGHT + INNER_GAP;
        GrowthTextBlock hint = new GrowthTextBlock(x, y, w, textScale, Component.empty(), Component.translatable("dropzone.screen.growth.reset_hint"));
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

    private int addTree(int x, int y, int w, float textScale, GrowthClientView.Snapshot view, Consumer<AbstractWidget> add) {
        Font font = Minecraft.getInstance().font;
        int numeralWidth = 0;
        for (int tier = 1; tier <= MAX_NUMERAL_TIERS; tier++) {
            numeralWidth = Math.max(numeralWidth, ScaledText.width(font, Component.literal(RomanNumerals.of(tier)), textScale));
        }
        GrowthTreeLayout layout = GrowthTreeLayout.compute(
                view.tree(), w, numeralWidth, ScaledText.lineHeight(textScale), GrowthTreeHeader.heightFor(textScale));
        for (GrowthTreeLayout.Section section : layout.sections()) {
            y = this.addHeader(x, y, w, textScale, view, section, add);
            List<GrowthTreeLayout.Band> bands = section.bands();
            boolean detailAbove = false;
            for (int index = 0; index < bands.size(); index++) {
                GrowthTreeLayout.Band band = bands.get(index);
                boolean detailBelow = this.selectedNodeIn(view, band).isPresent();
                y = this.addBand(x, y, w, textScale, view, layout, section, band, index == 0 || detailAbove, index == bands.size() - 1 || detailBelow, add);
                detailAbove = detailBelow;
            }
            y += ROW_GAP;
        }
        return y;
    }

    private Optional<GrowthTreeLayout.Node> selectedNodeIn(GrowthClientView.Snapshot view, GrowthTreeLayout.Band band) {
        for (GrowthTreeLayout.Node node : band.nodes()) {
            if (selectionKey(node.trackId(), node.tierIndex(), node.slotIndex()).equals(this.selectedKey)
                    && tierOf(view, node.trackId(), node.tierIndex()).state() != GrowthTreeView.TierState.HIDDEN) {
                return Optional.of(node);
            }
        }
        return Optional.empty();
    }

    private int addHeader(int x, int y, int w, float textScale, GrowthClientView.Snapshot view, GrowthTreeLayout.Section section, Consumer<AbstractWidget> add) {
        List<GrowthTreeHeader.Entry> entries = new ArrayList<>();
        for (GrowthTreeLayout.Header header : section.headers()) {
            GrowthTreeView.TrackView track = trackOf(view, header.trackId());
            int number = view.tree().tracks().indexOf(track) + 1;
            Component title = Component.translatable(
                    "dropzone.screen.growth.section", String.format(Locale.ROOT, "%02d", number), trackName(track.id()).getString().toUpperCase(Locale.ROOT));
            Component subtitle = this.trackSubtitle(view, track);
            boolean waiting = track.picksWaiting() > 0;
            List<Component> subtitles = waiting
                    ? List.of(
                            Component.translatable("dropzone.screen.growth.subtitle_waiting", subtitle, track.picksWaiting()),
                            Component.translatable("dropzone.screen.growth.waiting_short", track.picksWaiting()))
                    : List.of(subtitle);
            entries.add(new GrowthTreeHeader.Entry(
                    header.rect(), title, subtitles, waiting ? WAITING_COLOR : MUTED_TEXT, trackMeters(view, track), trackFraction(view, track)));
        }
        GrowthTreeHeader header = new GrowthTreeHeader(x, y, w, textScale, entries);
        add.accept(header);
        return y + header.getHeight();
    }

    private static List<Component> trackMeters(GrowthClientView.Snapshot view, GrowthTreeView.TrackView track) {
        return switch (track.meter()) {
            case COMBAT_LEVEL -> view.combat().atMaxLevel()
                    ? List.of(
                            Component.translatable("dropzone.screen.growth.meter_level_max", view.combat().level(), view.combat().totalXp()),
                            Component.translatable("dropzone.screen.growth.meter_level_max_short", view.combat().level()))
                    : List.of(
                            Component.translatable("dropzone.screen.growth.meter_level", view.combat().level(), view.combat().xpIntoLevel(), view.combat().xpForNextLevel()),
                            Component.translatable("dropzone.screen.growth.meter_progress", view.combat().xpIntoLevel(), view.combat().xpForNextLevel()));
            case BOND -> view.bond().atTopTier()
                    ? List.of(Component.translatable("dropzone.screen.growth.bond_top"))
                    : List.of(
                            Component.translatable("dropzone.screen.growth.meter_bond", view.bond().pointsIntoTier(), view.bond().pointsForNextTier()),
                            Component.translatable("dropzone.screen.growth.meter_progress", view.bond().pointsIntoTier(), view.bond().pointsForNextTier()));
        };
    }

    private static double trackFraction(GrowthClientView.Snapshot view, GrowthTreeView.TrackView track) {
        return switch (track.meter()) {
            case COMBAT_LEVEL -> view.combat().fractionToNextLevel();
            case BOND -> view.bond().fractionToNextTier();
        };
    }

    private Component trackSubtitle(GrowthClientView.Snapshot view, GrowthTreeView.TrackView track) {
        return switch (track.meter()) {
            case COMBAT_LEVEL -> Component.translatable("dropzone.screen.growth.profile_subtitle", Component.translatable("dropzone.profile." + this.companion.getProfile().name().toLowerCase(Locale.ROOT)));
            case BOND -> tierName(view.bond().tier());
        };
    }

    private int addBand(
            int x, int y, int w, float textScale,
            GrowthClientView.Snapshot view, GrowthTreeLayout layout, GrowthTreeLayout.Section section, GrowthTreeLayout.Band band,
            boolean closeTop, boolean closeBottom, Consumer<AbstractWidget> add
    ) {
        List<GrowthTreeBackdrop.Column> columns = new ArrayList<>();
        for (GrowthTreeLayout.Header header : section.headers()) {
            columns.add(new GrowthTreeBackdrop.Column(header.rect().x(), header.rect().width(), closeTop, closeBottom));
        }
        List<GrowthTreeBackdrop.Fill> fills = new ArrayList<>();
        List<GrowthTreeBackdrop.Label> labels = new ArrayList<>();
        for (GrowthTreeLayout.Line line : band.lines()) {
            fills.add(new GrowthTreeBackdrop.Fill(line.rect(), lineColor(view, line)));
        }
        for (GrowthTreeLayout.Caption caption : band.captions()) {
            GrowthTreeView.SlotView slot = tierOf(view, caption.trackId(), caption.tierIndex()).slots().get(caption.slotIndex());
            labels.add(new GrowthTreeBackdrop.Label(caption.rect(), slotCaption(slot), slot.laneActive() ? CAPTION_COLOR : CAPTION_MUTED));
        }
        for (GrowthTreeLayout.Mark mark : band.marks()) {
            labels.add(new GrowthTreeBackdrop.Label(mark.rect(), Component.literal(RomanNumerals.of(mark.tierIndex() + 1)), MUTED_TEXT));
        }
        add.accept(new GrowthTreeBackdrop(x, y, w, band.height(), textScale, columns, fills, labels));

        for (GrowthTreeLayout.Node node : band.nodes()) {
            add.accept(this.nodeButton(x, y, layout.config().nodeSize(), view, node));
        }
        y += band.height();

        Optional<GrowthTreeLayout.Node> selected = this.selectedNodeIn(view, band);
        if (selected.isPresent()) {
            GrowthTreeView.TrackView track = trackOf(view, selected.get().trackId());
            GrowthTreeView.TierView tier = track.tiers().get(selected.get().tierIndex());
            return this.addDetail(x, y, w, textScale, view, track, tier, tier.slots().get(selected.get().slotIndex()), add);
        }
        return y;
    }

    private GrowthNodeButton nodeButton(int x, int y, int size, GrowthClientView.Snapshot view, GrowthTreeLayout.Node node) {
        GrowthTreeView.TrackView track = trackOf(view, node.trackId());
        GrowthTreeView.TierView tier = track.tiers().get(node.tierIndex());
        GrowthTreeView.SlotView slot = tier.slots().get(node.slotIndex());
        GrowthTreeView.OptionView option = slot.options().get(node.optionIndex());
        Optional<GrowthDefinitionsPayload.PerkEntry> perk = view.perk(option.perkId());
        boolean hidden = tier.state() == GrowthTreeView.TierState.HIDDEN;
        String key = selectionKey(track.id(), tier.index(), slot.index());
        return new GrowthNodeButton(
                x + node.rect().x(), y + node.rect().y(), size,
                hidden ? ItemStack.EMPTY : iconFor(perk),
                nodeLook(tier, option),
                key.equals(this.selectedKey),
                !hidden,
                hidden ? Component.translatable("dropzone.screen.growth.secret") : perkName(option.perkId()),
                nodeStatus(track, tier, option, perk),
                () -> this.select(key)
        );
    }

    private static GrowthNodeButton.Look nodeLook(GrowthTreeView.TierView tier, GrowthTreeView.OptionView option) {
        if (tier.state() == GrowthTreeView.TierState.HIDDEN) {
            return GrowthNodeButton.Look.SECRET;
        }
        return switch (option.state()) {
            case PICKED -> GrowthNodeButton.Look.PICKED;
            case NOT_CHOSEN -> GrowthNodeButton.Look.OUT;
            case AVAILABLE -> GrowthNodeButton.Look.OPEN;
            case QUEUED, LOCKED, DISABLED -> GrowthNodeButton.Look.IDLE;
            case LANE_INACTIVE, UNAVAILABLE -> GrowthNodeButton.Look.INACTIVE;
        };
    }

    private static Component nodeStatus(
            GrowthTreeView.TrackView track,
            GrowthTreeView.TierView tier,
            GrowthTreeView.OptionView option,
            Optional<GrowthDefinitionsPayload.PerkEntry> perk
    ) {
        if (tier.state() == GrowthTreeView.TierState.HIDDEN) {
            return Component.translatable("dropzone.screen.growth.secret_hint");
        }
        return switch (option.state()) {
            case PICKED -> Component.translatable("dropzone.screen.growth.chosen");
            case NOT_CHOSEN -> Component.translatable("dropzone.screen.growth.not_chosen");
            case AVAILABLE -> Component.translatable("dropzone.screen.growth.choose_prompt");
            case QUEUED -> Component.translatable("dropzone.screen.growth.queued");
            case LOCKED -> Component.translatable("dropzone.screen.growth.unlocks_at", requirement(track, tier));
            case LANE_INACTIVE -> Component.translatable("dropzone.screen.growth.lane_inactive");
            case UNAVAILABLE -> perk.isPresent() && !perk.get().requiresMod().isEmpty()
                    ? Component.translatable("dropzone.screen.growth.needs_mod", perk.get().requiresMod())
                    : Component.translatable("dropzone.screen.growth.locked");
            case DISABLED -> Component.translatable("dropzone.screen.growth.disabled_perk");
        };
    }

    private static int lineColor(GrowthClientView.Snapshot view, GrowthTreeLayout.Line line) {
        GrowthTreeView.TierView tier = tierOf(view, line.trackId(), line.tierIndex());
        if (line.isTrunk()) {
            return tier.state() == GrowthTreeView.TierState.PICKED ? GuiTheme.ACCENT_COLOR() : LINE_IDLE;
        }
        GrowthTreeView.SlotView slot = tier.slots().get(line.slotIndex());
        boolean taken = slot.options().stream().anyMatch(option -> option.state() == GrowthTreeView.OptionState.PICKED);
        if (taken) {
            return GuiTheme.ACCENT_COLOR();
        }
        return slot.laneActive() ? LINE_IDLE : LINE_MUTED;
    }

    private void select(String key) {
        this.selectedKey = key.equals(this.selectedKey) ? "" : key;
        this.offerArmedKey = "";
        this.rebuild.run();
    }

    private int addDetail(
            int x, int y, int w, float textScale,
            GrowthClientView.Snapshot view,
            GrowthTreeView.TrackView track,
            GrowthTreeView.TierView tier,
            GrowthTreeView.SlotView slot,
            Consumer<AbstractWidget> add
    ) {
        y += INNER_GAP;
        MutableComponent heading = trackName(track.id()).copy().append(" \u00B7 ").append(RomanNumerals.of(tier.index() + 1));
        if (slot.lane() != GrowthLane.ALL || slot.group().isPresent()) {
            heading.append(" \u00B7 ").append(slotCaption(slot));
        }
        Component body = tier.isPickable() ? Component.translatable("dropzone.screen.growth.decision_hint") : tierNote(track, tier);
        GrowthTextBlock block = new GrowthTextBlock(x, y, w, textScale, heading, body);
        add.accept(block);
        y += block.getHeight() + INNER_GAP;
        for (GrowthTreeView.OptionView option : slot.options()) {
            y = this.addCard(x, y, w, textScale, view, track, tier, slot, option, add);
        }
        return y + INNER_GAP;
    }

    private static Component tierNote(GrowthTreeView.TrackView track, GrowthTreeView.TierView tier) {
        return switch (tier.state()) {
            case LOCKED -> Component.translatable("dropzone.screen.growth.unlocks_at", requirement(track, tier));
            case QUEUED -> Component.translatable("dropzone.screen.growth.queued");
            default -> Component.empty();
        };
    }

    private static Component requirement(GrowthTreeView.TrackView track, GrowthTreeView.TierView tier) {
        return switch (track.meter()) {
            case COMBAT_LEVEL -> Component.translatable("dropzone.screen.growth.unlock_level", tier.unlock().level());
            case BOND -> tier.unlock().tier().<Component>map(GrowthTabPanel::tierName).orElse(Component.empty());
        };
    }

    private int addCard(
            int x, int y, int w, float textScale,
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
                x, y, w, textScale,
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
            String key = selectionKey(track.id(), tier.index(), slot.index()) + ":" + option.index();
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

    private static String selectionKey(String trackId, int tierIndex, int slotIndex) {
        return trackId + ":" + tierIndex + ":" + slotIndex;
    }

    private static GrowthTreeView.TrackView trackOf(GrowthClientView.Snapshot view, String trackId) {
        return view.tree().tracks().stream().filter(track -> track.id().equals(trackId)).findFirst().orElseThrow();
    }

    private static GrowthTreeView.TierView tierOf(GrowthClientView.Snapshot view, String trackId, int tierIndex) {
        return trackOf(view, trackId).tiers().get(tierIndex);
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
