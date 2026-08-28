package com.dorosz.dropzone.network;

import java.util.ArrayList;
import java.util.List;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

public record CompanionPathDebugPayload(int entityId, BlockPos target, int nextNodeIndex, List<Node> nodes, float maxNodeDistance)
        implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, CompanionPathDebugPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionPathDebugPayload::write, CompanionPathDebugPayload::new);

    public static final CustomPacketPayload.Type<CompanionPathDebugPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "debug_path"));

    public static CompanionPathDebugPayload of(int entityId, Path path, float maxNodeDistance) {
        List<Node> nodes = new ArrayList<>(path.getNodeCount());
        for (int i = 0; i < path.getNodeCount(); i++) {
            nodes.add(path.getNode(i));
        }
        return new CompanionPathDebugPayload(entityId, path.getTarget(), path.getNextNodeIndex(), nodes, maxNodeDistance);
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
                buffer.readList(Node::createFromStream),
                buffer.readFloat()
        );
    }

    private void write(FriendlyByteBuf buffer) {
        buffer.writeInt(this.entityId);
        buffer.writeBlockPos(this.target);
        buffer.writeInt(this.nextNodeIndex);
        buffer.writeCollection(this.nodes, (buf, node) -> node.writeToStream(buf));
        buffer.writeFloat(this.maxNodeDistance);
    }

    @Override
    public CustomPacketPayload.Type<CompanionPathDebugPayload> type() {
        return TYPE;
    }
}
