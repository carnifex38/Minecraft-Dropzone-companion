package com.dorosz.dropzone.network;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.Dropzone;

import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

public record CompanionPathDebugPayload(int entityId, BlockPos target, int nextNodeIndex, List<Node> nodes, float maxNodeDistance)
        implements CustomPacketPayload {
    public static final int MAX_NODES = 128;

    public CompanionPathDebugPayload {
        if (nodes.size() > MAX_NODES) {
            throw new IllegalArgumentException("Dropzone debug paths cannot exceed " + MAX_NODES + " nodes");
        }
        nodes = List.copyOf(nodes);
        nextNodeIndex = Math.min(nodes.size(), Math.max(0, nextNodeIndex));
        maxNodeDistance = Float.isFinite(maxNodeDistance)
                ? Math.max(0.0F, Math.min(maxNodeDistance, 64.0F))
                : 0.0F;
    }

    public static final StreamCodec<FriendlyByteBuf, CompanionPathDebugPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionPathDebugPayload::write, CompanionPathDebugPayload::new);

    public static final CustomPacketPayload.Type<CompanionPathDebugPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "debug_path"));

    public static CompanionPathDebugPayload of(int entityId, Path path, float maxNodeDistance) {
        int firstNode = Math.max(0, path.getNextNodeIndex() - 1);
        int lastNode = Math.min(path.getNodeCount(), firstNode + MAX_NODES);
        List<Node> nodes = new ArrayList<>(lastNode - firstNode);
        for (int i = firstNode; i < lastNode; i++) {
            nodes.add(path.getNode(i));
        }
        int nextNodeIndex = Math.min(nodes.size(), Math.max(0, path.getNextNodeIndex() - firstNode));
        return new CompanionPathDebugPayload(entityId, path.getTarget(), nextNodeIndex, nodes, maxNodeDistance);
    }

    public Path toPath() {
        Path path = new Path(this.nodes, this.target, true);
        path.setNextNodeIndex(this.nextNodeIndex);
        return path;
    }

    private CompanionPathDebugPayload(FriendlyByteBuf buffer) {
        this(
                buffer.readInt(),
                buffer.readBlockPos(),
                buffer.readInt(),
                readNodes(buffer),
                buffer.readFloat()
        );
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeBlockPos(this.target);
        buffer.writeInt(this.nextNodeIndex);
        buffer.writeVarInt(this.nodes.size());
        for (Node node : this.nodes) {
            node.writeToStream(buffer);
        }
        buffer.writeFloat(this.maxNodeDistance);
    }

    private static List<Node> readNodes(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > MAX_NODES) {
            throw new DecoderException("Invalid Dropzone debug path node count: " + count);
        }
        List<Node> nodes = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            nodes.add(Node.createFromStream(buffer));
        }
        return List.copyOf(nodes);
    }

    @Override
    public CustomPacketPayload.Type<CompanionPathDebugPayload> type() {
        return TYPE;
    }
}
