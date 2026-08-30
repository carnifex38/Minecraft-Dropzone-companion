package com.dorosz.dropzone.client.gui;

import java.util.List;
import java.util.function.IntConsumer;

import com.dorosz.dropzone.entity.WorkJob;
import com.dorosz.dropzone.entity.WorkSiteJobType;
import com.dorosz.dropzone.network.ReleaseWorkSiteClaimPayload;
import com.dorosz.dropzone.network.SetWorkSiteCategoryPayload;
import com.dorosz.dropzone.network.SetWorkSiteMiningTaskPayload;
import com.dorosz.dropzone.worksite.WorkSiteMarkerBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public class WorkSiteScreen extends Screen {
    private record CategoryOption(WorkJob category, Component label) {}

    private record MiningTaskOption(WorkSiteJobType task, Component label) {}

    private record FieldPickerContext(String title, List<Component> optionLabels, int currentIndex, IntConsumer onPick) {}

    private static final List<CategoryOption> CATEGORY_OPTIONS = List.of(
            new CategoryOption(WorkJob.MINING, Component.literal("Mining")),
            new CategoryOption(WorkJob.WOOD_CUTTING, Component.literal("Wood Cutting")),
            new CategoryOption(WorkJob.FARMING, Component.literal("Farming")),
            new CategoryOption(WorkJob.HUSBANDRY, Component.literal("Husbandry"))
    );

    private static final List<MiningTaskOption> MINING_TASK_OPTIONS = List.of(
            new MiningTaskOption(WorkSiteJobType.TUNNEL, Component.literal("Tunnel")),
            new MiningTaskOption(WorkSiteJobType.BRANCH, Component.literal("Branch")),
            new MiningTaskOption(WorkSiteJobType.QUARRY, Component.literal("Quarry"))
    );

    private static int ACCENT_COLOR() {
        return 0xFF4FD1A5;
    }

    private static final int CARD_WIDTH = 260;
    private static final int CARD_PADDING = 14;
    private static final int CARD_BG = 0xCC141414;
    private static final int CARD_BORDER = 0xFF3A3A3A;
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_GAP = 6;
    private static final int TITLE_ROW_HEIGHT = 16;

    private final WorkSiteMarkerBlockEntity site;

    private FieldPickerContext fieldPicker;

    private int cardTop;
    private int cardHeight;

    public WorkSiteScreen(WorkSiteMarkerBlockEntity site) {
        super(Component.literal("Work Site"));
        this.site = site;
    }

    @Override
    protected void init() {
        this.rebuild();
    }

    private void rebuild() {
        this.clearWidgets();
        int contentHeight = this.fieldPicker != null ? this.computePickerHeight(this.fieldPicker) : this.computeMainHeight();
        this.cardHeight = contentHeight + CARD_PADDING * 2;
        this.cardTop = Math.max(20, (this.height - this.cardHeight) / 2);

        int x = this.cardX() + CARD_PADDING;
        int w = CARD_WIDTH - CARD_PADDING * 2;
        int y = this.cardTop + CARD_PADDING;

        if (this.fieldPicker != null) {
            this.buildFieldPickerWidgets(x, y, w, this.fieldPicker);
        } else {
            this.buildMainWidgets(x, y, w);
        }
    }

    private int cardX() {
        return (this.width - CARD_WIDTH) / 2;
    }

    private int computeMainHeight() {
        int h = TITLE_ROW_HEIGHT;
        h += ROW_HEIGHT + ROW_GAP;
        if (this.site.category() == WorkJob.MINING) {
            h += ROW_HEIGHT + ROW_GAP;
        }
        h += TITLE_ROW_HEIGHT;
        h += ROW_HEIGHT + ROW_GAP;
        if (this.site.isClaimed()) {
            h += ROW_HEIGHT + ROW_GAP;
        }
        h += ROW_HEIGHT;
        return h;
    }

    private int computePickerHeight(FieldPickerContext ctx) {
        int h = TITLE_ROW_HEIGHT;
        h += ctx.optionLabels().size() * (ROW_HEIGHT + ROW_GAP);
        h += ROW_HEIGHT;
        return h;
    }

    private void buildMainWidgets(int x, int y, int w) {
        y = this.addSectionLabel(x, y, w, "Work Site");

        WorkJob category = this.site.category();
        int categoryIndex = indexOfCategory(category);
        y = this.addFieldRow(x, y, w, "Job", labelForCategory(category), () -> this.openFieldPicker(
                "Job", CATEGORY_OPTIONS.stream().map(CategoryOption::label).toList(), categoryIndex,
                picked -> this.setCategory(CATEGORY_OPTIONS.get(picked).category())
        ));

        if (category == WorkJob.MINING) {
            WorkSiteJobType task = this.site.miningTask();
            y = this.addFieldRow(x, y, w, "Mining Task", labelForTask(task), () -> this.openFieldPicker(
                    "Mining Task", MINING_TASK_OPTIONS.stream().map(MiningTaskOption::label).toList(), task.ordinal(),
                    picked -> this.setMiningTask(MINING_TASK_OPTIONS.get(picked).task())
            ));
        }

        y = this.addSectionLabel(x, y, w, "Status");
        boolean claimed = this.site.isClaimed();
        String claimedName = this.site.claimedByName();
        Component statusValue = claimed
                ? Component.literal(claimedName != null ? claimedName : "A companion")
                : Component.literal("Unclaimed");
        int statusColor = claimed ? ACCENT_COLOR() : 0x80FFFFFF;
        this.addRenderableWidget(new StatusRow(x, y, w, ROW_HEIGHT, Component.literal("Claimed By"), statusValue, statusColor));
        y += ROW_HEIGHT + ROW_GAP;

        if (claimed) {
            this.addRenderableWidget(new ConfirmButton(x, y, w, ROW_HEIGHT, Component.literal("Release Claim"), this::releaseClaim));
            y += ROW_HEIGHT + ROW_GAP;
        }

        this.addRenderableWidget(Button.builder(Component.literal("Close"), b -> this.onClose())
                .bounds(x, y, w, ROW_HEIGHT)
                .build());
    }

    private void buildFieldPickerWidgets(int x, int y, int w, FieldPickerContext ctx) {
        y = this.addSectionLabel(x, y, w, "Select " + ctx.title());

        for (int i = 0; i < ctx.optionLabels().size(); i++) {
            boolean current = i == ctx.currentIndex();
            int picked = i;
            this.addRenderableWidget(new DropdownOptionRow(x, y, w, ROW_HEIGHT, ctx.optionLabels().get(i), current, () -> {
                ctx.onPick().accept(picked);
                this.closeFieldPicker();
            }));
            y += ROW_HEIGHT + ROW_GAP;
        }

        this.addRenderableWidget(Button.builder(Component.literal("Cancel"), b -> this.closeFieldPicker())
                .bounds(x, y, w, ROW_HEIGHT)
                .build());
    }

    private int addFieldRow(int x, int y, int w, String label, Component value, Runnable onClick) {
        this.addRenderableWidget(new FieldRow(x, y, w, ROW_HEIGHT, Component.literal(label), value, onClick));
        return y + ROW_HEIGHT + ROW_GAP;
    }

    private int addSectionLabel(int x, int y, int w, String text) {
        this.addRenderableWidget(new SectionLabel(x, y, w, Component.literal(text)));
        return y + TITLE_ROW_HEIGHT;
    }

    private void openFieldPicker(String title, List<Component> optionLabels, int currentIndex, IntConsumer onPick) {
        this.fieldPicker = new FieldPickerContext(title, optionLabels, currentIndex, onPick);
        this.rebuild();
    }

    private void closeFieldPicker() {
        this.fieldPicker = null;
        this.rebuild();
    }

    private void setCategory(WorkJob category) {
        this.site.setCategory(category);
        PacketDistributor.sendToServer(new SetWorkSiteCategoryPayload(this.site.getBlockPos(), category));
        this.rebuild();
    }

    private void setMiningTask(WorkSiteJobType task) {
        this.site.setMiningTask(task);
        PacketDistributor.sendToServer(new SetWorkSiteMiningTaskPayload(this.site.getBlockPos(), task));
        this.rebuild();
    }

    private void releaseClaim() {
        this.site.forceReleaseClaim();
        PacketDistributor.sendToServer(new ReleaseWorkSiteClaimPayload(this.site.getBlockPos()));
        this.rebuild();
    }

    private static int indexOfCategory(WorkJob category) {
        for (int i = 0; i < CATEGORY_OPTIONS.size(); i++) {
            if (CATEGORY_OPTIONS.get(i).category() == category) {
                return i;
            }
        }
        return 0;
    }

    private static Component labelForCategory(WorkJob category) {
        return CATEGORY_OPTIONS.get(indexOfCategory(category)).label();
    }

    private static Component labelForTask(WorkSiteJobType task) {
        return MINING_TASK_OPTIONS.get(task.ordinal()).label();
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int x1 = this.cardX();
        int y1 = this.cardTop;
        int x2 = x1 + CARD_WIDTH;
        int y2 = y1 + this.cardHeight;
        guiGraphics.fill(x1, y1, x2, y2, CARD_BG);
        guiGraphics.fill(x1, y1, x2, y1 + 1, CARD_BORDER);
        guiGraphics.fill(x1, y2 - 1, x2, y2, CARD_BORDER);
        guiGraphics.fill(x1, y1, x1 + 1, y2, CARD_BORDER);
        guiGraphics.fill(x2 - 1, y1, x2, y2, CARD_BORDER);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    public static void open(WorkSiteMarkerBlockEntity site) {
        Minecraft.getInstance().setScreen(new WorkSiteScreen(site));
    }

    private static int centeredTextY(int boxY, int boxHeight, int textHeight) {
        return boxY + Math.round((boxHeight - textHeight) / 2.0F);
    }

    private static final class SectionLabel extends AbstractWidget {
        SectionLabel(int x, int y, int w, Component text) {
            super(x, y, w, 10, text);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.drawString(Minecraft.getInstance().font, this.getMessage(), this.getX(), this.getY(), 0xB3FFFFFF, false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static final class FieldRow extends AbstractWidget {
        private final Component value;
        private final Runnable onClick;

        FieldRow(int x, int y, int w, int h, Component label, Component value, Runnable onClick) {
            super(x, y, w, h, label);
            this.value = value;
            this.onClick = onClick;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, this.isHovered ? 0x24FFFFFF : 0x14FFFFFF);
            Font font = Minecraft.getInstance().font;
            int textY = centeredTextY(this.getY(), this.height, font.lineHeight);
            g.drawString(font, this.getMessage(), this.getX() + 6, textY, 0xB3FFFFFF, false);

            Component arrow = Component.literal(">");
            int arrowWidth = font.width(arrow);
            int arrowX = this.getX() + this.width - 6 - arrowWidth;
            g.drawString(font, arrow, arrowX, textY, 0x80FFFFFF, false);
            int valueWidth = font.width(this.value);
            g.drawString(font, this.value, arrowX - 6 - valueWidth, textY, 0xFFFFFFFF, false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            this.onClick.run();
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static final class StatusRow extends AbstractWidget {
        private final Component value;
        private final int valueColor;

        StatusRow(int x, int y, int w, int h, Component label, Component value, int valueColor) {
            super(x, y, w, h, label);
            this.value = value;
            this.valueColor = valueColor;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0x14FFFFFF);
            Font font = Minecraft.getInstance().font;
            int textY = centeredTextY(this.getY(), this.height, font.lineHeight);
            g.drawString(font, this.getMessage(), this.getX() + 6, textY, 0xB3FFFFFF, false);
            int valueWidth = font.width(this.value);
            g.drawString(font, this.value, this.getX() + this.width - 6 - valueWidth, textY, this.valueColor, false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static final class ConfirmButton extends AbstractWidget {
        private final Runnable onClick;

        ConfirmButton(int x, int y, int w, int h, Component label, Runnable onClick) {
            super(x, y, w, h, label);
            this.onClick = onClick;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int bg = this.isHovered ? 0xFFEB6656 : 0xFFCC4A3F;
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
            Font font = Minecraft.getInstance().font;
            g.drawCenteredString(font, this.getMessage(), this.getX() + this.width / 2, centeredTextY(this.getY(), this.height, font.lineHeight), 0xFFFFFFFF);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            this.onClick.run();
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }

    private static final class DropdownOptionRow extends AbstractWidget {
        private final boolean current;
        private final Runnable onClick;

        DropdownOptionRow(int x, int y, int w, int h, Component label, boolean current, Runnable onClick) {
            super(x, y, w, h, label);
            this.current = current;
            this.onClick = onClick;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
            int bg = this.current ? 0x334FD1A5 : (this.isHovered ? 0x24FFFFFF : 0x14FFFFFF);
            g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, bg);
            if (this.current) {
                g.fill(this.getX(), this.getY(), this.getX() + 2, this.getY() + this.height, ACCENT_COLOR());
            }
            Font font = Minecraft.getInstance().font;
            int textY = centeredTextY(this.getY(), this.height, font.lineHeight);
            g.drawString(font, this.getMessage(), this.getX() + 8, textY, this.current ? 0xFFFFFFFF : 0xD9FFFFFF, false);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0 || !this.isMouseOver(mouseX, mouseY)) {
                return false;
            }
            this.onClick.run();
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            narrationElementOutput.add(NarratedElementType.TITLE, this.getMessage());
        }
    }
}
