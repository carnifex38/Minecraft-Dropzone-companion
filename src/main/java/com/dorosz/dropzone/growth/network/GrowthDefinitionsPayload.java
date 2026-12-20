package com.dorosz.dropzone.growth.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.growth.GrowthLane;
import com.dorosz.dropzone.growth.GrowthMeter;
import com.dorosz.dropzone.growth.data.GrowthDefinitions;
import com.dorosz.dropzone.growth.data.PerkDefinition;
import com.dorosz.dropzone.growth.data.TreeDefinition;
import com.dorosz.dropzone.social.RelationshipTier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record GrowthDefinitionsPayload(
        long revision,
        boolean enabled,
        int maxLevel,
        List<TreeDefinition> trees,
        List<PerkEntry> perks
) implements CustomPacketPayload {
    public record PerkEntry(String id, String icon, String requiresMod, boolean available, List<String> values) {
        public PerkEntry {
            values = List.copyOf(values);
        }
    }

    public static final int MAX_ID_LENGTH = 256;
    public static final int MAX_ENTRIES = 4096;
    public static final int MAX_VALUE_LENGTH = 32;
    public static final int MAX_VALUES_PER_PERK = 32;

    public static final StreamCodec<FriendlyByteBuf, GrowthDefinitionsPayload> STREAM_CODEC =
            CustomPacketPayload.codec(GrowthDefinitionsPayload::write, GrowthDefinitionsPayload::read);
    public static final CustomPacketPayload.Type<GrowthDefinitionsPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "growth_definitions"));

    public GrowthDefinitionsPayload {
        trees = List.copyOf(trees);
        perks = List.copyOf(perks);
    }

    public static GrowthDefinitionsPayload of(GrowthDefinitions definitions) {
        List<PerkEntry> perks = new ArrayList<>();
        for (PerkDefinition perk : definitions.perks().values()) {
            perks.add(new PerkEntry(
                    perk.id(),
                    perk.icon(),
                    perk.requiresMod().orElse(""),
                    !definitions.unavailablePerks().contains(perk.id()),
                    perk.displayValues()
            ));
        }
        perks.sort((left, right) -> left.id().compareTo(right.id()));
        List<TreeDefinition> trees = new ArrayList<>(definitions.trees().values());
        trees.sort((left, right) -> left.id().compareTo(right.id()));
        return new GrowthDefinitionsPayload(
                definitions.revision(), definitions.rules().enabled(), definitions.rules().maxLevel(), trees, perks
        );
    }

    private static GrowthDefinitionsPayload read(FriendlyByteBuf buffer) {
        long revision = buffer.readVarLong();
        boolean enabled = buffer.readBoolean();
        int maxLevel = buffer.readVarInt();
        int treeCount = readCount(buffer);
        List<TreeDefinition> trees = new ArrayList<>(treeCount);
        for (int index = 0; index < treeCount; index++) {
            trees.add(readTree(buffer));
        }
        int perkCount = readCount(buffer);
        List<PerkEntry> perks = new ArrayList<>(perkCount);
        for (int index = 0; index < perkCount; index++) {
            String id = buffer.readUtf(MAX_ID_LENGTH);
            String icon = buffer.readUtf(MAX_ID_LENGTH);
            String requiresMod = buffer.readUtf(MAX_ID_LENGTH);
            boolean available = buffer.readBoolean();
            int valueCount = buffer.readVarInt();
            if (valueCount < 0 || valueCount > MAX_VALUES_PER_PERK) {
                throw new io.netty.handler.codec.DecoderException("Perk " + id + " lists " + valueCount + " values");
            }
            List<String> values = new ArrayList<>(valueCount);
            for (int valueIndex = 0; valueIndex < valueCount; valueIndex++) {
                values.add(buffer.readUtf(MAX_VALUE_LENGTH));
            }
            perks.add(new PerkEntry(id, icon, requiresMod, available, values));
        }
        return new GrowthDefinitionsPayload(revision, enabled, maxLevel, trees, perks);
    }

    private static TreeDefinition readTree(FriendlyByteBuf buffer) {
        String id = buffer.readUtf(TreeDefinition.MAX_ID_LENGTH);
        int trackCount = readCount(buffer);
        List<TreeDefinition.Track> tracks = new ArrayList<>(trackCount);
        for (int trackIndex = 0; trackIndex < trackCount; trackIndex++) {
            String trackId = buffer.readUtf(MAX_ID_LENGTH);
            GrowthMeter meter = buffer.readEnum(GrowthMeter.class);
            int tierCount = readCount(buffer);
            List<TreeDefinition.Tier> tiers = new ArrayList<>(tierCount);
            for (int tierIndex = 0; tierIndex < tierCount; tierIndex++) {
                tiers.add(readTier(buffer));
            }
            tracks.add(new TreeDefinition.Track(trackId, meter, tiers));
        }
        return new TreeDefinition(id, tracks);
    }

    private static TreeDefinition.Tier readTier(FriendlyByteBuf buffer) {
        int level = buffer.readVarInt();
        Optional<RelationshipTier> bondTier = buffer.readOptional(reader -> reader.readEnum(RelationshipTier.class));
        boolean secret = buffer.readBoolean();
        int slotCount = readCount(buffer);
        List<TreeDefinition.Slot> slots = new ArrayList<>(slotCount);
        for (int slotIndex = 0; slotIndex < slotCount; slotIndex++) {
            GrowthLane lane = buffer.readEnum(GrowthLane.class);
            Optional<String> group = buffer.readOptional(reader -> reader.readUtf(MAX_ID_LENGTH));
            int optionCount = readCount(buffer);
            List<TreeDefinition.Option> options = new ArrayList<>(optionCount);
            for (int optionIndex = 0; optionIndex < optionCount; optionIndex++) {
                String perkId = buffer.readUtf(MAX_ID_LENGTH);
                Optional<TreeDefinition.Offer> offer = buffer.readOptional(
                        reader -> new TreeDefinition.Offer(reader.readUtf(MAX_ID_LENGTH), reader.readUtf(MAX_ID_LENGTH))
                );
                options.add(new TreeDefinition.Option(perkId, offer));
            }
            slots.add(new TreeDefinition.Slot(lane, group, options));
        }
        return new TreeDefinition.Tier(new TreeDefinition.Unlock(level, bondTier), secret, slots);
    }

    private static int readCount(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_ENTRIES) {
            throw new io.netty.handler.codec.DecoderException("Growth definitions list of " + count + " entries is out of range");
        }
        return count;
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeVarLong(this.revision);
        buffer.writeBoolean(this.enabled);
        buffer.writeVarInt(this.maxLevel);
        buffer.writeVarInt(this.trees.size());
        for (TreeDefinition tree : this.trees) {
            buffer.writeUtf(tree.id(), TreeDefinition.MAX_ID_LENGTH);
            buffer.writeVarInt(tree.tracks().size());
            for (TreeDefinition.Track track : tree.tracks()) {
                buffer.writeUtf(track.id(), MAX_ID_LENGTH);
                buffer.writeEnum(track.meter());
                buffer.writeVarInt(track.tiers().size());
                for (TreeDefinition.Tier tier : track.tiers()) {
                    writeTier(buffer, tier);
                }
            }
        }
        buffer.writeVarInt(this.perks.size());
        for (PerkEntry perk : this.perks) {
            buffer.writeUtf(perk.id(), MAX_ID_LENGTH);
            buffer.writeUtf(perk.icon(), MAX_ID_LENGTH);
            buffer.writeUtf(perk.requiresMod(), MAX_ID_LENGTH);
            buffer.writeBoolean(perk.available());
            buffer.writeVarInt(perk.values().size());
            for (String value : perk.values()) {
                buffer.writeUtf(value, MAX_VALUE_LENGTH);
            }
        }
    }

    private static void writeTier(FriendlyByteBuf buffer, TreeDefinition.Tier tier) {
        buffer.writeVarInt(tier.unlock().level());
        buffer.writeOptional(tier.unlock().tier(), FriendlyByteBuf::writeEnum);
        buffer.writeBoolean(tier.secret());
        buffer.writeVarInt(tier.slots().size());
        for (TreeDefinition.Slot slot : tier.slots()) {
            buffer.writeEnum(slot.lane());
            buffer.writeOptional(slot.group(), (writer, group) -> writer.writeUtf(group, MAX_ID_LENGTH));
            buffer.writeVarInt(slot.options().size());
            for (TreeDefinition.Option option : slot.options()) {
                buffer.writeUtf(option.perkId(), MAX_ID_LENGTH);
                buffer.writeOptional(option.offer(), (writer, offer) -> {
                    writer.writeUtf(offer.itemTag(), MAX_ID_LENGTH);
                    writer.writeUtf(offer.riddleKey(), MAX_ID_LENGTH);
                });
            }
        }
    }

    @Override
    public CustomPacketPayload.Type<GrowthDefinitionsPayload> type() {
        return TYPE;
    }
}
