package com.dorosz.dropzone.growth.view;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record GrowthTreeLayout(Config config, int width, int headerHeight, List<Section> sections) {
    public static final int BOX_PAD = 4;
    public static final int LINE_THICKNESS = 2;
    static final int PAIR_GAP = 4;
    static final int COLUMN_GAP = 6;
    static final int BOX_GAP = 6;
    static final int TRACK_GAP = BOX_GAP + 2 * BOX_PAD;
    static final int STUB = 16;
    static final int CAPTION_PAD = 3;

    public enum Arrangement {
        SIDE_BY_SIDE,
        STACKED
    }

    public record Config(Arrangement arrangement, int nodeSize, boolean verticalPairs) {
        int columnWidth() {
            return this.verticalPairs ? this.nodeSize : 2 * this.nodeSize + PAIR_GAP;
        }

        int nodeBlockHeight() {
            return this.verticalPairs ? 2 * this.nodeSize + PAIR_GAP : this.nodeSize;
        }
    }

    public static final List<Config> CONFIGS = List.of(
            new Config(Arrangement.SIDE_BY_SIDE, 24, false),
            new Config(Arrangement.SIDE_BY_SIDE, 20, false),
            new Config(Arrangement.SIDE_BY_SIDE, 18, false),
            new Config(Arrangement.STACKED, 24, false),
            new Config(Arrangement.STACKED, 20, false),
            new Config(Arrangement.STACKED, 18, false),
            new Config(Arrangement.STACKED, 18, true)
    );

    public record Rect(int x, int y, int width, int height) {
        public int right() {
            return this.x + this.width;
        }

        public int bottom() {
            return this.y + this.height;
        }

        public int centerX() {
            return this.x + this.width / 2;
        }

        public int centerY() {
            return this.y + this.height / 2;
        }

        public boolean overlaps(Rect other) {
            return this.x < other.right() && other.x < this.right() && this.y < other.bottom() && other.y < this.bottom();
        }

        public boolean contains(double px, double py) {
            return px >= this.x && px < this.right() && py >= this.y && py < this.bottom();
        }
    }

    public record Node(String trackId, int tierIndex, int slotIndex, int optionIndex, Rect rect) {}

    public record Line(String trackId, int tierIndex, int slotIndex, Rect rect) {
        public boolean isTrunk() {
            return this.slotIndex < 0;
        }
    }

    public record Caption(String trackId, int tierIndex, int slotIndex, Rect rect) {}

    public record Mark(String trackId, int tierIndex, Rect rect) {}

    public record Header(String trackId, Rect rect) {}

    public record Band(int height, List<Node> nodes, List<Line> lines, List<Caption> captions, List<Mark> marks) {
        public Band {
            nodes = List.copyOf(nodes);
            lines = List.copyOf(lines);
            captions = List.copyOf(captions);
            marks = List.copyOf(marks);
        }

        public boolean holds(String trackId, int tierIndex) {
            return this.nodes.stream().anyMatch(node -> node.trackId().equals(trackId) && node.tierIndex() == tierIndex);
        }
    }

    public record Section(List<Header> headers, List<Band> bands) {
        public Section {
            headers = List.copyOf(headers);
            bands = List.copyOf(bands);
        }
    }

    public GrowthTreeLayout {
        sections = List.copyOf(sections);
    }

    public static GrowthTreeLayout compute(GrowthTreeView view, int width, int numeralWidth, int captionHeight, int headerHeight) {
        int gutter = numeralWidth + 6;
        for (Config config : CONFIGS) {
            Optional<GrowthTreeLayout> fitted = fit(view, width, gutter, captionHeight, headerHeight, config);
            if (fitted.isPresent()) {
                return fitted.get();
            }
        }
        return place(view, width, gutter, captionHeight, headerHeight, CONFIGS.get(CONFIGS.size() - 1));
    }

    private static Optional<GrowthTreeLayout> fit(GrowthTreeView view, int width, int gutter, int captionHeight, int headerHeight, Config config) {
        int widest = 0;
        int sum = 0;
        for (GrowthTreeView.TrackView track : view.tracks()) {
            int need = columnsNeeded(track) * config.columnWidth() + (columnsNeeded(track) - 1) * COLUMN_GAP;
            widest = Math.max(widest, need);
            sum += need;
        }
        int required = config.arrangement() == Arrangement.SIDE_BY_SIDE
                ? gutter + sum + Math.max(0, view.tracks().size() - 1) * TRACK_GAP + BOX_PAD
                : gutter + widest + BOX_PAD;
        return required <= width ? Optional.of(place(view, width, gutter, captionHeight, headerHeight, config)) : Optional.empty();
    }

    private static int columnsNeeded(GrowthTreeView.TrackView track) {
        return track.tiers().stream().mapToInt(tier -> tier.slots().size()).max().orElse(1);
    }

    private static GrowthTreeLayout place(GrowthTreeView view, int width, int gutter, int captionHeight, int headerHeight, Config config) {
        List<GrowthTreeView.TrackView> tracks = view.tracks();
        List<Section> sections = new ArrayList<>();
        if (config.arrangement() == Arrangement.SIDE_BY_SIDE) {
            int[] regionX = new int[tracks.size()];
            int[] regionW = new int[tracks.size()];
            int[] need = new int[tracks.size()];
            int sum = 0;
            for (int index = 0; index < tracks.size(); index++) {
                int columns = columnsNeeded(tracks.get(index));
                need[index] = columns * config.columnWidth() + (columns - 1) * COLUMN_GAP;
                sum += need[index];
            }
            int slack = Math.max(0, width - gutter - sum - Math.max(0, tracks.size() - 1) * TRACK_GAP - BOX_PAD);
            int cursor = gutter;
            int slackLeft = slack;
            for (int index = 0; index < tracks.size(); index++) {
                int share = index == tracks.size() - 1 ? slackLeft : slack * need[index] / Math.max(1, sum);
                slackLeft -= share;
                regionX[index] = cursor;
                regionW[index] = need[index] + share;
                cursor += regionW[index] + TRACK_GAP;
            }
            List<Header> headers = new ArrayList<>();
            for (int index = 0; index < tracks.size(); index++) {
                int boxLeft = index == 0 ? 0 : regionX[index] - BOX_PAD;
                headers.add(new Header(tracks.get(index).id(), new Rect(boxLeft, 0, regionX[index] + regionW[index] + BOX_PAD - boxLeft, headerHeight)));
            }
            int rows = tracks.stream().mapToInt(track -> track.tiers().size()).max().orElse(0);
            List<Band> bands = new ArrayList<>();
            for (int row = 0; row < rows; row++) {
                List<TierCell> cells = new ArrayList<>();
                for (int index = 0; index < tracks.size(); index++) {
                    if (row < tracks.get(index).tiers().size()) {
                        cells.add(new TierCell(tracks.get(index), row, regionX[index], regionW[index]));
                    }
                }
                bands.add(band(cells, gutter, config, captionHeight));
            }
            sections.add(new Section(headers, bands));
        } else {
            for (GrowthTreeView.TrackView track : tracks) {
                List<Header> headers = List.of(new Header(track.id(), new Rect(0, 0, width, headerHeight)));
                List<Band> bands = new ArrayList<>();
                for (int row = 0; row < track.tiers().size(); row++) {
                    bands.add(band(List.of(new TierCell(track, row, gutter, width - gutter - BOX_PAD)), gutter, config, captionHeight));
                }
                sections.add(new Section(headers, bands));
            }
        }
        return new GrowthTreeLayout(config, width, headerHeight, sections);
    }

    private record TierCell(GrowthTreeView.TrackView track, int tierIndex, int regionX, int regionWidth) {
        GrowthTreeView.TierView tier() {
            return this.track.tiers().get(this.tierIndex);
        }

        boolean first() {
            return this.tierIndex == 0;
        }

        boolean last() {
            return this.tierIndex == this.track.tiers().size() - 1;
        }
    }

    private static int requiredHeight(TierCell cell, Config config, int captionHeight) {
        int blockHeight = config.nodeBlockHeight();
        if (cell.tier().slots().size() <= 1) {
            return STUB + blockHeight + STUB;
        }
        return STUB + CAPTION_PAD + captionHeight + CAPTION_PAD + blockHeight + CAPTION_PAD + STUB;
    }

    private static Band band(List<TierCell> cells, int gutter, Config config, int captionHeight) {
        int height = 0;
        for (TierCell cell : cells) {
            height = Math.max(height, requiredHeight(cell, config, captionHeight));
        }
        boolean forked = cells.stream().anyMatch(cell -> cell.tier().slots().size() > 1);
        int nodeTop = forked ? forkNodeTop(height, config, captionHeight) : (height - config.nodeBlockHeight()) / 2;
        List<Node> nodes = new ArrayList<>();
        List<Line> lines = new ArrayList<>();
        List<Caption> captions = new ArrayList<>();
        for (TierCell cell : cells) {
            placeCell(cell, height, nodeTop, config, captionHeight, nodes, lines, captions);
        }
        TierCell lead = cells.get(0);
        List<Mark> marks = List.of(new Mark(lead.track().id(), lead.tierIndex(), new Rect(0, nodeTop, gutter - 4, config.nodeBlockHeight())));
        return new Band(height, nodes, lines, captions, marks);
    }

    private static int forkGroupTop(int height, Config config, int captionHeight) {
        int groupHeight = CAPTION_PAD + captionHeight + CAPTION_PAD + config.nodeBlockHeight() + CAPTION_PAD;
        return STUB + (height - 2 * STUB - groupHeight) / 2;
    }

    private static int forkNodeTop(int height, Config config, int captionHeight) {
        return forkGroupTop(height, config, captionHeight) + CAPTION_PAD + captionHeight + CAPTION_PAD;
    }

    private static void placeCell(TierCell cell, int height, int nodeTop, Config config, int captionHeight, List<Node> nodes, List<Line> lines, List<Caption> captions) {
        List<GrowthTreeView.SlotView> slots = cell.tier().slots();
        int count = slots.size();
        String trackId = cell.track().id();
        int tierIndex = cell.tierIndex();
        int blockHeight = config.nodeBlockHeight();
        int trunkX = cell.regionX() + cell.regionWidth() / 2;
        if (count == 1) {
            placePair(trackId, tierIndex, 0, slots.get(0), trunkX, nodeTop, config, nodes);
            int nodeCenter = nodeTop + blockHeight / 2;
            int from = cell.first() ? nodeCenter : 0;
            int to = cell.last() ? nodeCenter : height;
            if (to > from) {
                lines.add(new Line(trackId, tierIndex, -1, new Rect(trunkX - 1, from, LINE_THICKNESS, to - from)));
            }
            return;
        }
        int barTop = STUB;
        int barBottom = height - STUB;
        int captionY = forkGroupTop(height, config, captionHeight) + CAPTION_PAD;
        int[] centers = new int[count];
        for (int slot = 0; slot < count; slot++) {
            centers[slot] = cell.regionX() + (int) ((slot + 0.5D) * cell.regionWidth() / count);
        }
        if (!cell.first()) {
            lines.add(new Line(trackId, tierIndex, -1, new Rect(trunkX - 1, 0, LINE_THICKNESS, barTop + 1)));
        }
        lines.add(new Line(trackId, tierIndex, -1, new Rect(centers[0] - 1, barTop - 1, centers[count - 1] - centers[0] + LINE_THICKNESS, LINE_THICKNESS)));
        if (!cell.last()) {
            lines.add(new Line(trackId, tierIndex, -1, new Rect(centers[0] - 1, barBottom - 1, centers[count - 1] - centers[0] + LINE_THICKNESS, LINE_THICKNESS)));
            lines.add(new Line(trackId, tierIndex, -1, new Rect(trunkX - 1, barBottom, LINE_THICKNESS, height - barBottom)));
        }
        for (int slot = 0; slot < count; slot++) {
            int end = cell.last() ? nodeTop + blockHeight / 2 : barBottom;
            int captionEnd = captionY + captionHeight + 1;
            lines.add(new Line(trackId, tierIndex, slot, new Rect(centers[slot] - 1, barTop, LINE_THICKNESS, Math.max(1, captionY - 1 - barTop))));
            lines.add(new Line(trackId, tierIndex, slot, new Rect(centers[slot] - 1, captionEnd, LINE_THICKNESS, end - captionEnd)));
            int captionWidth = Math.max(config.columnWidth(), cell.regionWidth() / count - 2);
            captions.add(new Caption(trackId, tierIndex, slot, new Rect(centers[slot] - captionWidth / 2, captionY, captionWidth, captionHeight)));
            placePair(trackId, tierIndex, slot, slots.get(slot), centers[slot], nodeTop, config, nodes);
        }
    }

    private static void placePair(String trackId, int tierIndex, int slotIndex, GrowthTreeView.SlotView slot, int centerX, int top, Config config, List<Node> nodes) {
        int size = config.nodeSize();
        int options = slot.options().size();
        for (int option = 0; option < options; option++) {
            int x;
            int y;
            if (config.verticalPairs()) {
                x = centerX - size / 2;
                y = top + option * (size + PAIR_GAP);
            } else {
                int total = options * size + (options - 1) * PAIR_GAP;
                x = centerX - total / 2 + option * (size + PAIR_GAP);
                y = top;
            }
            nodes.add(new Node(trackId, tierIndex, slotIndex, option, new Rect(x, y, size, size)));
        }
    }

    public int height() {
        int total = 0;
        for (Section section : this.sections) {
            total += this.headerHeight;
            for (Band band : section.bands()) {
                total += band.height();
            }
        }
        return total;
    }
}
