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

/**
 * Carries a companion's current computed Path to nearby clients so it can be drawn as a debug
 * overlay.
 *
 * NOT Path.writeToStream()/Path.createFromStream() (what vanilla's own equivalent,
 * PathfindingDebugPayload, uses) - that pairing is broken for any real path. writeToStream
 * silently writes ZERO bytes unless the path carries "debug data" (open/closed node sets from
 * the search), which only gets attached when PathFinder.DEBUG is true - a hardcoded `false` in
 * the shipped game. createFromStream has no idea that happened and unconditionally tries to
 * read a full path back out of the empty space anyway. Since DebugPackets.sendPathFindingPacket
 * (vanilla's send side) is ALSO stubbed empty in release builds, this exact mismatch has
 * apparently never actually been exercised by real gameplay - nothing caught it. Hit it for
 * real here: every tick's malformed packet corrupted the connection badly enough to hang the
 * whole game, not just this mod (confirmed via the client log - no exception, just silence,
 * consistent with a corrupted packet stream rather than a thrown error). Fixed by
 * hand-serializing only the fields we actually need, using Node's own writeToStream/
 * createFromStream (unconditional, no such gating - verified by reading them directly) for the
 * per-node data.
 */
public record CompanionPathDebugPayload(int entityId, BlockPos target, int nextNodeIndex, List<Node> nodes, float maxNodeDistance)
        implements CustomPacketPayload {
    public static final StreamCodec<FriendlyByteBuf, CompanionPathDebugPayload> STREAM_CODEC =
            CustomPacketPayload.codec(CompanionPathDebugPayload::write, CompanionPathDebugPayload::new);
    // NOT CustomPacketPayload.createType(String) - that calls ResourceLocation.withDefaultNamespace,
    // which always prepends "minecraft:" rather than parsing a "namespace:path" string. Passing
    // "dropzone:debug_path" to it produced the invalid double-colon id "minecraft:dropzone:debug_path"
    // and crashed mod loading. Build the ResourceLocation directly with our own namespace instead.
    public static final CustomPacketPayload.Type<CompanionPathDebugPayload> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "debug_path"));

    public static CompanionPathDebugPayload of(int entityId, Path path, float maxNodeDistance) {
        List<Node> nodes = new ArrayList<>(path.getNodeCount());
        for (int i = 0; i < path.getNodeCount(); i++) {
            nodes.add(path.getNode(i));
        }
        return new CompanionPathDebugPayload(entityId, path.getTarget(), path.getNextNodeIndex(), nodes, maxNodeDistance);
    }

    /** Reconstructs a renderable Path from the received data (PathfindingRenderer.renderPath wants a real Path). */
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
