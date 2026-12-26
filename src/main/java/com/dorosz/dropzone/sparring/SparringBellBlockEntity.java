package com.dorosz.dropzone.sparring;

import com.dorosz.dropzone.config.ServerRules;
import com.dorosz.dropzone.config.DropzoneServerConfig;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import it.unimi.dsi.fastutil.ints.IntList;

import javax.annotation.Nullable;

import com.dorosz.dropzone.ai.combat.NeutralMobRules;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionMode;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

public class SparringBellBlockEntity extends BlockEntity {
    private static final int LOBBY_CHECK_INTERVAL_TICKS = 10;
    private static final int DANGER_CHECK_INTERVAL_TICKS = 10;
    private static final int OWNER_ATTACK_MEMORY_TICKS = 40;
    private static final double ENLIST_REACH = SparringRules.BELL_RADIUS + 0.5D;
    private static final float BELL_VOLUME = 2.0F;
    private static final float COUNTDOWN_TOLL_PITCH = 0.8F;
    private static final float POINT_PITCH = 1.6F;
    private static final int SPECTATORS_SPEAK_AT_ONE_POINT_IN = 3;
    private static final float STARTING_TOLL_PITCH = 1.3F;
    private static final int NOT_GATHERED_YET = -1;
    private static final int CELEBRATION_ROCKETS = 4;
    private static final int TICKS_BETWEEN_CELEBRATION_ROCKETS = 8;
    private static final int RED_ROCKET_COLOR = 0xE0483C;
    private static final int BLUE_ROCKET_COLOR = 0x3C78E0;
    private static final int ROCKET_FADE_COLOR = 0xFFF2C0;
    private static final List<FireworkExplosion.Shape> ROCKET_SHAPES = List.of(
            FireworkExplosion.Shape.LARGE_BALL, FireworkExplosion.Shape.STAR, FireworkExplosion.Shape.BURST, FireworkExplosion.Shape.SMALL_BALL);
    public static final String CELEBRATION_ROCKET_TAG = "DropzoneSparringCelebration";

    public record FighterView(UUID companionId, UUID ownerId, String companionName, String ownerName, int entityId, boolean yielded, boolean down,
                              boolean onItsWay) {}

    public record PadView(BlockPos pos, int side, boolean open, @Nullable FighterView fighter) {}

    private static final class Fighter {
        private final UUID companionId;
        private final UUID ownerId;
        private String companionName;
        private final String ownerName;
        private int entityId;
        private boolean yielded;
        private int missingTicks;
        private int downTicks;
        private int ticksAwayFromItsPad;
        private boolean onItsWay;
        private double blocksItHadToWalk;

        private Fighter(UUID companionId, UUID ownerId, String companionName, String ownerName, int entityId, boolean yielded) {
            this.companionId = companionId;
            this.ownerId = ownerId;
            this.companionName = companionName;
            this.ownerName = ownerName;
            this.entityId = entityId;
            this.yielded = yielded;
        }

        private FighterView view() {
            return new FighterView(this.companionId, this.ownerId, this.companionName, this.ownerName, this.entityId, this.yielded, this.downTicks > 0, this.onItsWay);
        }
    }

    private static final class Pad {
        private final BlockPos pos;
        private int side;
        @Nullable
        private Fighter fighter;

        private Pad(BlockPos pos, int side) {
            this.pos = pos;
            this.side = side;
        }
    }

    private final List<Pad> pads = new ArrayList<>();
    private final SparringChampions champions = new SparringChampions();
    private final SparringSpectators spectators = new SparringSpectators();
    private final Set<UUID> readyOwners = new LinkedHashSet<>();
    private int teamSize = SparringRules.MIN_TEAM_SIZE;
    private boolean restoreHealth = true;
    private SparringArena arena = SparringArena.DEFAULT;
    @Nullable
    private BlockPos arenaCentre;
    private SparringPhase phase = SparringPhase.LOBBY;
    private int entranceTicks;
    private int ticksSinceTheFightersGathered = NOT_GATHERED_YET;
    private int matchTicks;
    private SparringMatchRule matchRule = SparringMatchRule.KNOCKOUT;
    private final int[] points = new int[SparringRules.MOST_FIGHTERS];
    private boolean freeForAll;
    private boolean boutOfTheirOwn;
    private SparringTalents talents = SparringTalents.DEFAULT;
    private SparringSpectatorRule spectatorRule = SparringSpectatorRule.DEFAULT;
    private long matchEndsAtGameTime;
    private SparringRules.Outcome lastOutcome = SparringRules.Outcome.UNDECIDED;
    private boolean linkedSinceLoading;
    private int celebrationRocketsLeft;
    private int ticksUntilTheNextRocket;
    private int celebrationColor;
    private int revision;

    public SparringBellBlockEntity(BlockPos pos, BlockState state) {
        super(ModSparring.SPARRING_BELL_ENTITY.get(), pos, state);
    }

    public List<PadView> pads() {
        List<Boolean> open = this.openPads();
        List<PadView> views = new ArrayList<>(this.pads.size());
        for (int index = 0; index < this.pads.size(); index++) {
            Pad pad = this.pads.get(index);
            views.add(new PadView(pad.pos, pad.side, open.get(index), pad.fighter == null ? null : pad.fighter.view()));
        }
        return views;
    }

    public boolean isFreeForAll() {
        return this.freeForAll;
    }

    public int padsOpenPerColour() {
        return this.freeForAll ? SparringRules.MAX_TEAM_SIZE : this.teamSize;
    }

    public int combatSideOf(BlockPos padPos) {
        int index = this.indexOfPad(padPos);
        return index < 0 ? SparringRules.Outcome.NO_SIDE : this.combatSide(this.pads.get(index));
    }

    private int combatSide(Pad pad) {
        return this.freeForAll ? this.pads.indexOf(pad) : pad.side;
    }

    public int teamSize() {
        return this.teamSize;
    }

    public SparringArena arena() {
        return this.arena;
    }

    public boolean setArena(SparringArena.Shape shape, int size) {
        if (this.phase != SparringPhase.LOBBY || !SparringArena.isAllowedSize(size)
                || (shape == this.arena.shape() && size == this.arena.size())) {
            return false;
        }
        this.arena = new SparringArena(shape, size);
        this.arenaChanged();
        return true;
    }

    public BlockPos arenaCentre() {
        return this.arenaCentre != null ? this.arenaCentre : this.worldPosition;
    }

    public boolean setArenaCentre(BlockPos centre) {
        BlockPos fromTheBell = centre.subtract(this.worldPosition);
        if (this.phase != SparringPhase.LOBBY || centre.equals(this.arenaCentre())
                || !SparringArena.mayCentreAt(fromTheBell.getX(), fromTheBell.getY(), fromTheBell.getZ())) {
            return false;
        }
        this.arenaCentre = centre.equals(this.worldPosition) ? null : centre.immutable();
        this.arenaChanged();
        return true;
    }

    public boolean isNearEnoughToEnlist(Vec3 position) {
        return position.distanceToSqr(Vec3.atCenterOf(this.worldPosition)) <= ENLIST_REACH * ENLIST_REACH || this.isInsideTheRing(position);
    }

    private boolean isInsideTheRing(Vec3 position) {
        Vec3 fromTheCentre = position.subtract(Vec3.atBottomCenterOf(this.arenaCentre()));
        return Math.abs(fromTheCentre.y) <= SparringRules.BELL_RADIUS
                && this.arena.contains(fromTheCentre.x, fromTheCentre.z, SparringRules.RING_LEASH_MARGIN);
    }

    private void arenaChanged() {
        this.relinkPads();
        if (this.level instanceof ServerLevel serverLevel) {
            for (Pad pad : this.pads) {
                if (pad.fighter != null && serverLevel.getEntity(pad.fighter.companionId) instanceof CompanionEntity companion
                        && companion.sparring().isEnlistedAt(this.worldPosition)) {
                    companion.sparring().enlist(this.worldPosition, pad.pos, this.combatSide(pad), this.arena, this.arenaCentre());
                }
            }
        }
        this.boardChanged();
    }

    public boolean restoresHealth() {
        return this.restoreHealth;
    }

    public SparringPhase phase() {
        return this.phase;
    }

    public int matchTicks() {
        return this.matchTicks;
    }

    public SparringTalents talents() {
        return this.talents;
    }

    public boolean setTalents(int index) {
        if (this.phase != SparringPhase.LOBBY || !SparringTalents.isAllowed(index) || index == this.talents.ordinal()) {
            return false;
        }
        this.talents = SparringTalents.byIndex(index);
        this.sync();
        return true;
    }

    public SparringSpectatorRule spectatorRule() {
        return this.spectatorRule;
    }

    public boolean setSpectatorRule(int index) {
        if (this.phase != SparringPhase.LOBBY || !SparringSpectatorRule.isAllowed(index) || index == this.spectatorRule.ordinal()) {
            return false;
        }
        this.spectatorRule = SparringSpectatorRule.byIndex(index);
        this.sync();
        return true;
    }

    public boolean isABoutOfTheirOwn() {
        return this.boutOfTheirOwn;
    }

    private SparringMatchRule ruleInForce() {
        return this.boutOfTheirOwn ? SparringMatchRule.KNOCKOUT : this.matchRule;
    }

    public boolean startABoutOfTheirOwn() {
        return this.tryABoutOfTheirOwn() == SparringRules.OwnBoutResult.STARTED;
    }

    public SparringRules.OwnBoutResult tryABoutOfTheirOwn() {
        if (this.phase != SparringPhase.LOBBY || !(this.level instanceof ServerLevel serverLevel)) {
            return SparringRules.OwnBoutResult.MATCH_RUNNING;
        }
        List<Boolean> open = this.openPads();
        List<Pad> chosenPads = new ArrayList<>();
        for (int index = 0; index < this.pads.size(); index++) {
            Pad pad = this.pads.get(index);
            if (pad.fighter != null) {
                return SparringRules.OwnBoutResult.BOARD_IN_USE;
            }
            boolean wanted = chosenPads.isEmpty() || (chosenPads.size() == 1 && (this.freeForAll || pad.side != chosenPads.get(0).side));
            if (open.get(index) && wanted) {
                chosenPads.add(pad);
            }
        }
        if (chosenPads.size() < 2) {
            return SparringRules.OwnBoutResult.TOO_FEW_FREE_PADS;
        }
        AABB around = new AABB(this.arenaCentre()).inflate(SparringSpectators.CALL_RADIUS, SparringRules.BELL_RADIUS, SparringSpectators.CALL_RADIUS);
        if (!serverLevel.getEntitiesOfClass(Mob.class, around, creature -> creature.isAlive() && NeutralMobRules.isHostileKind(creature)).isEmpty()) {
            return SparringRules.OwnBoutResult.DANGER_NEAR;
        }
        double farthestAHomeCompanionCanBe = SparringRules.FARTHEST_A_HOME_COMPANION_CAN_BE_FROM_ITS_BELL;
        List<CompanionEntity> willing = serverLevel.getEntitiesOfClass(
                CompanionEntity.class, new AABB(this.worldPosition).inflate(farthestAHomeCompanionCanBe), this::maySparOnItsOwn
        );
        if (willing.size() < 2) {
            return SparringRules.OwnBoutResult.TOO_FEW_WILLING_COMPANIONS;
        }
        Collections.shuffle(willing, new java.util.Random(serverLevel.random.nextLong()));
        List<Component> names = new ArrayList<>();
        for (int index = 0; index < 2; index++) {
            CompanionEntity companion = willing.get(index);
            Pad pad = chosenPads.get(index);
            ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(companion.getOwnerUUID());
            pad.fighter = new Fighter(companion.getUUID(), companion.getOwnerUUID(), companion.getName().getString(),
                    owner == null ? "" : owner.getGameProfile().getName(), companion.getId(), false);
            pad.fighter.onItsWay = !this.isInsideTheRing(companion.position());
            companion.sparring().enlist(this.worldPosition, pad.pos, this.combatSide(pad), this.arena, this.arenaCentre());
        }
        this.boutOfTheirOwn = true;
        if (this.aFighterIsStillOnItsWay()) {
            this.boardChanged();
            return SparringRules.OwnBoutResult.STARTED;
        }
        return this.startTheBoutOfTheirOwn(serverLevel) ? SparringRules.OwnBoutResult.STARTED : SparringRules.OwnBoutResult.COULD_NOT_START;
    }

    private boolean startTheBoutOfTheirOwn(ServerLevel serverLevel) {
        List<Component> names = new ArrayList<>();
        for (Pad pad : this.pads) {
            if (pad.fighter != null) {
                names.add(Component.literal(pad.fighter.companionName));
            }
        }
        if (names.size() < 2 || !this.start()) {
            this.sendEveryoneBack();
            this.boardChanged();
            return false;
        }
        Component message = Component.translatable("dropzone.message.sparring.bout_of_their_own", names.get(0), names.get(1));
        for (UUID ownerId : this.ownersOnTheBoard()) {
            ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(ownerId);
            if (owner != null) {
                owner.displayClientMessage(message, false);
            }
        }
        return true;
    }

    private boolean maySparOnItsOwn(CompanionEntity companion) {
        boolean busy = companion.sparring().isEnlisted()
                || companion.sparring().isWatching()
                || companion.isSleeping()
                || companion.isAwayRecovering()
                || companion.isWorkJobRunning()
                || companion.isOnOrderedErrand()
                || companion.getTarget() != null;
        return companion.isAlive()
                && companion.isTame()
                && companion.getOwnerUUID() != null
                && (this.isNearEnoughToEnlist(companion.position()) || this.isTheHomeBaseOf(companion))
                && SparringRules.maySparOnItsOwn(companion.sparsOnItsOwn(), companion.getMode() == CompanionMode.HOME, busy,
                        companion.getHealth() < companion.getMaxHealth());
    }

    public SparringMatchRule matchRule() {
        return this.matchRule;
    }

    public boolean setMatchRule(int encoded) {
        if (this.phase != SparringPhase.LOBBY || !SparringMatchRule.isAllowed(encoded) || encoded == this.matchRule.encoded()) {
            return false;
        }
        this.matchRule = SparringMatchRule.decoded(encoded);
        this.sync();
        return true;
    }

    public int points(int side) {
        return side >= 0 && side < this.points.length ? this.points[side] : 0;
    }

    public long matchEndsAtGameTime() {
        return this.matchEndsAtGameTime;
    }

    public void skipToTheLastMomentToReachThePads() {
        for (Pad pad : this.pads) {
            if (pad.fighter != null) {
                pad.fighter.ticksAwayFromItsPad = Integer.MAX_VALUE / 2;
            }
        }
    }

    public void skipToTheFinalTick() {
        if (this.phase == SparringPhase.RUNNING) {
            this.matchTicks = Math.max(this.matchTicks, this.ruleInForce().lengthInTicks() - 1);
        }
    }

    public Set<UUID> readyOwners() {
        return Set.copyOf(this.readyOwners);
    }

    public Set<UUID> spectators() {
        return this.spectators.watching();
    }

    public boolean isWatchedBy(UUID companionId) {
        return this.phase != SparringPhase.LOBBY && this.spectators.includes(companionId);
    }

    public static Optional<Vec3> whatToWatch(CompanionEntity spectator) {
        BlockPos bell = spectator.sparring().watchedBell().orElse(null);
        if (bell == null
                || !(spectator.level() instanceof ServerLevel level)
                || !level.isLoaded(bell)
                || !(level.getBlockEntity(bell) instanceof SparringBellBlockEntity board)) {
            return Optional.empty();
        }
        Vec3 nearest = null;
        for (Pad pad : board.pads) {
            if (pad.fighter != null && !pad.fighter.yielded && level.getEntity(pad.fighter.companionId) instanceof CompanionEntity fighter
                    && (nearest == null || spectator.distanceToSqr(fighter.getEyePosition()) < spectator.distanceToSqr(nearest))) {
                nearest = fighter.getEyePosition();
            }
        }
        return Optional.of(nearest != null ? nearest : Vec3.atCenterOf(board.arenaCentre()));
    }

    public Optional<SparringChampions.Tally> champion() {
        return this.champions.champion();
    }

    public SparringRules.Outcome lastOutcome() {
        return this.lastOutcome;
    }

    public int revision() {
        return this.revision;
    }

    public Set<UUID> ownersOnTheBoard() {
        Set<UUID> owners = new LinkedHashSet<>();
        for (Pad pad : this.pads) {
            if (pad.fighter != null) {
                owners.add(pad.fighter.ownerId);
            }
        }
        return owners;
    }

    public boolean everySideHasAFighter() {
        List<Integer> sides = new ArrayList<>();
        for (Pad pad : this.pads) {
            if (pad.fighter != null) {
                sides.add(pad.side);
            }
        }
        if (this.freeForAll) {
            return sides.size() >= SparringRules.FEWEST_FIGHTERS_IN_A_FREE_FOR_ALL;
        }
        return SparringRules.everySideHasAFighter(sides, SparringRules.TEAM_SIDES);
    }

    public boolean hasOnTheBoard(UUID companionId) {
        Pad pad = this.padOf(companionId);
        return pad != null && !pad.fighter.yielded;
    }

    public static Optional<CompanionEntity> nearestOpponentOf(CompanionEntity companion) {
        BlockPos bell = companion.sparring().bellPos().orElse(null);
        if (bell == null
                || !(companion.level() instanceof ServerLevel level)
                || !level.isLoaded(bell)
                || !(level.getBlockEntity(bell) instanceof SparringBellBlockEntity board)) {
            return Optional.empty();
        }
        CompanionEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Pad pad : board.pads) {
            if (pad.fighter == null || pad.fighter.yielded || !(level.getEntity(pad.fighter.companionId) instanceof CompanionEntity other)) {
                continue;
            }
            double distance = companion.distanceToSqr(other);
            if (other.isAlive() && distance < nearestDistance && SparringEngagement.areOpponents(companion, other)) {
                nearest = other;
                nearestDistance = distance;
            }
        }
        return Optional.ofNullable(nearest);
    }

    public void relinkPads() {
        if (!(this.level instanceof ServerLevel serverLevel) || this.phase != SparringPhase.LOBBY) {
            return;
        }
        this.linkedSinceLoading = true;
        List<BlockPos> found = this.padsInReach(serverLevel);
        Map<BlockPos, Pad> known = new HashMap<>();
        for (Pad pad : this.pads) {
            known.put(pad.pos, pad);
        }
        List<Integer> sides = new ArrayList<>();
        for (BlockPos pos : found) {
            if (known.containsKey(pos)) {
                sides.add(known.get(pos).side);
            }
        }
        List<Pad> relinked = new ArrayList<>(found.size());
        boolean changed = found.size() != this.pads.size();
        for (BlockPos pos : found) {
            Pad pad = known.remove(pos);
            if (pad == null) {
                pad = new Pad(pos, SparringRules.sideForANewPad(sides));
                sides.add(pad.side);
                changed = true;
            }
            relinked.add(pad);
        }
        for (Pad unlinked : known.values()) {
            this.sendBack(unlinked.fighter, false);
            if (!SparringBellRegistry.anotherBellLinks(serverLevel, this.worldPosition, unlinked.pos)) {
                SparringPadBlock.show(serverLevel, unlinked.pos, SparringPadSide.NONE);
            }
            changed = true;
        }
        for (int index = 0; index < relinked.size() && !changed; index++) {
            changed = relinked.get(index) != this.pads.get(index);
        }
        this.pads.clear();
        this.pads.addAll(relinked);
        List<Boolean> open = this.openPads();
        for (int index = 0; index < this.pads.size(); index++) {
            Pad pad = this.pads.get(index);
            if (!open.get(index) && pad.fighter != null) {
                this.sendBack(pad.fighter, false);
                pad.fighter = null;
                changed = true;
            }
        }
        if (changed) {
            this.boardChanged();
        } else {
            this.showThePadsTheirSides();
        }
    }

    public boolean linksPad(BlockPos padPos) {
        return this.indexOfPad(padPos) >= 0;
    }

    private void showThePadsTheirSides() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return;
        }
        List<Boolean> open = this.openPads();
        for (int index = 0; index < this.pads.size(); index++) {
            Pad pad = this.pads.get(index);
            SparringPadBlock.show(serverLevel, pad.pos, SparringPadSide.shownFor(open.get(index), pad.side));
        }
    }

    void letGoOfThePads() {
        if (this.level instanceof ServerLevel serverLevel) {
            for (Pad pad : this.pads) {
                SparringPadBlock.show(serverLevel, pad.pos, SparringPadSide.NONE);
            }
        }
    }

    public boolean assign(ServerPlayer player, BlockPos padPos, UUID companionId) {
        if (this.phase != SparringPhase.LOBBY || !(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        int index = this.indexOfPad(padPos);
        if (index < 0 || !this.openPads().get(index)) {
            return false;
        }
        Pad pad = this.pads.get(index);
        if (!(serverLevel.getEntity(companionId) instanceof CompanionEntity companion) || !this.mayEnlist(player, companion)) {
            return false;
        }
        if (pad.fighter != null) {
            return pad.fighter.companionId.equals(companionId);
        }
        Pad current = this.padOf(companionId);
        if (current != null) {
            current.fighter = null;
        } else if (companion.sparring().isEnlisted() && !companion.sparring().isEnlistedAt(this.worldPosition)) {
            return false;
        }
        pad.fighter = new Fighter(
                companionId, player.getUUID(), companion.getName().getString(), player.getGameProfile().getName(), companion.getId(), false);
        pad.fighter.onItsWay = !this.isInsideTheRing(companion.position());
        pad.fighter.blocksItHadToWalk = Math.sqrt(companion.distanceToSqr(Vec3.atBottomCenterOf(pad.pos)));
        companion.sparring().enlist(this.worldPosition, pad.pos, this.combatSide(pad), this.arena, this.arenaCentre());
        this.boardChanged();
        return true;
    }

    public boolean isTheHomeBaseOf(CompanionEntity companion) {
        Optional<BlockPos> bed = companion.getHomePos();
        boolean bedIsInThisWorld = this.level == null || companion.getHomeDimension() == null || companion.getHomeDimension().equals(this.level.dimension());
        return SparringRules.livesWithinReachOfTheBell(
                companion.getMode() == CompanionMode.HOME,
                bed.isPresent() && bedIsInThisWorld,
                bed.map(pos -> Math.sqrt(pos.distSqr(this.worldPosition))).orElse(Double.MAX_VALUE),
                companion.getWorkRadius());
    }

    public boolean mayCall(CompanionEntity companion) {
        return this.isNearEnoughToEnlist(companion.position()) || this.isTheHomeBaseOf(companion) || this.hasOnTheBoard(companion.getUUID());
    }

    public boolean aFighterIsStillOnItsWay() {
        for (Pad pad : this.pads) {
            if (pad.fighter != null && pad.fighter.onItsWay) {
                return true;
            }
        }
        return false;
    }

    public boolean remove(ServerPlayer player, UUID companionId) {
        Pad pad = this.padOf(companionId);
        if (this.phase != SparringPhase.LOBBY || pad == null || !pad.fighter.ownerId.equals(player.getUUID())) {
            return false;
        }
        this.sendBack(pad.fighter, false);
        pad.fighter = null;
        this.boardChanged();
        return true;
    }

    public boolean setTeamSize(int requested) {
        if (requested == SparringRules.FREE_FOR_ALL) {
            if (this.phase != SparringPhase.LOBBY || this.freeForAll) {
                return false;
            }
            this.freeForAll = true;
            this.boardChanged();
            return true;
        }
        int size = SparringRules.clampTeamSize(requested);
        if (this.phase != SparringPhase.LOBBY || size != requested || (size == this.teamSize && !this.freeForAll)
                || SparringRules.closesAnOccupiedPad(this.sides(), this.occupied(), size)) {
            return false;
        }
        this.freeForAll = false;
        this.teamSize = size;
        this.boardChanged();
        return true;
    }

    public boolean setPadSide(BlockPos padPos, int side) {
        int index = this.indexOfPad(padPos);
        if (this.phase != SparringPhase.LOBBY || index < 0 || !SparringRules.isTeamSide(side)) {
            return false;
        }
        Pad pad = this.pads.get(index);
        if (pad.fighter != null || pad.side == side) {
            return false;
        }
        List<Integer> sides = this.sides();
        sides.set(index, side);
        if (SparringRules.closesAnOccupiedPad(sides, this.occupied(), this.teamSize)) {
            return false;
        }
        pad.side = side;
        this.boardChanged();
        return true;
    }

    public boolean setRestoreHealth(boolean restore) {
        if (this.phase != SparringPhase.LOBBY || this.restoreHealth == restore) {
            return false;
        }
        this.restoreHealth = restore;
        this.boardChanged();
        return true;
    }

    public SparringRules.RingResult ring(ServerPlayer player) {
        if (this.phase != SparringPhase.LOBBY) {
            return SparringRules.RingResult.MATCH_RUNNING;
        }
        SparringRules.RingResult result = SparringRules.ring(player.getUUID(), this.ownersOnTheBoard(), this.readyOwners,
                SparringRules.mayBeRung(this.everySideHasAFighter(), this.aFighterIsStillOnItsWay()));
        switch (result) {
            case STARTS -> {
                return this.start() ? SparringRules.RingResult.STARTS : SparringRules.RingResult.CANNOT_START;
            }
            case MARKED_READY -> {
                this.readyOwners.add(player.getUUID());
                this.sync();
            }
            case UNMARKED -> {
                this.readyOwners.remove(player.getUUID());
                this.sync();
            }
            default -> { }
        }
        return result;
    }

    public void sendEveryoneBack() {
        if (this.level instanceof ServerLevel serverLevel) {
            this.spectators.dismiss(serverLevel);
        }
        boolean restore = this.phase == SparringPhase.RUNNING && this.restoreHealth;
        for (Pad pad : this.pads) {
            if (pad.fighter != null && !pad.fighter.yielded) {
                this.sendBack(pad.fighter, restore);
            }
            pad.fighter = null;
        }
        this.boutOfTheirOwn = false;
        this.phase = SparringPhase.LOBBY;
        this.entranceTicks = 0;
        this.ticksSinceTheFightersGathered = NOT_GATHERED_YET;
        this.matchTicks = 0;
        this.readyOwners.clear();
        this.setChanged();
    }

    void serverTick() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (!this.linkedSinceLoading) {
            this.linkedSinceLoading = true;
            SparringBellRegistry.relinkBellsNear(serverLevel, this.worldPosition);
        }
        this.tickCelebration(serverLevel);
        if (this.phase == SparringPhase.RUNNING) {
            this.tickMatch(serverLevel);
        } else if (this.phase == SparringPhase.ENTRANCE) {
            this.tickEntrance(serverLevel);
        } else if (serverLevel.getGameTime() % LOBBY_CHECK_INTERVAL_TICKS == 0) {
            this.tickLobby(serverLevel);
        }
    }

    private void tickLobby(ServerLevel serverLevel) {
        boolean changed = false;
        boolean refreshed = false;
        for (Pad pad : this.pads) {
            Fighter fighter = pad.fighter;
            if (fighter == null) {
                continue;
            }
            CompanionEntity companion = this.present(serverLevel, fighter);
            if (this.hasLeft(fighter, companion, LOBBY_CHECK_INTERVAL_TICKS)) {
                this.sendBack(fighter, false);
                pad.fighter = null;
                changed = true;
            } else if (companion != null && fighter.onItsWay && companion.isAtStayPost()) {
                fighter.onItsWay = false;
                refreshed = true;
            } else if (companion != null && this.gaveUpReachingItsPad(fighter, companion)) {
                ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(fighter.ownerId);
                if (owner != null) {
                    owner.displayClientMessage(Component.translatable("dropzone.message.sparring.could_not_reach_pad", companion.getName()), false);
                }
                this.sendBack(fighter, false);
                pad.fighter = null;
                changed = true;
            } else if (companion != null) {
                refreshed |= this.refreshDisplay(fighter, companion);
            }
        }
        if (changed) {
            this.boardChanged();
        } else if (refreshed) {
            this.sync();
        }
        if (this.boutOfTheirOwn) {
            if (!this.aFighterIsStillOnItsWay()) {
                this.startTheBoutOfTheirOwn(serverLevel);
            }
            return;
        }
        int daysBetweenBouts = DropzoneServerConfig.daysBetweenBoutsOfTheirOwn();
        if (serverLevel.isDay()
                && ServerRules.sparOnTheirOwn(daysBetweenBouts)
                && serverLevel.random.nextInt(ServerRules.oneChanceInThisManyChecksOfABoutOfTheirOwn(daysBetweenBouts, LOBBY_CHECK_INTERVAL_TICKS)) == 0) {
            this.startABoutOfTheirOwn();
        }
    }

    private void tickMatch(ServerLevel serverLevel) {
        this.matchTicks++;
        boolean changed = false;
        for (Pad pad : this.pads) {
            Fighter fighter = pad.fighter;
            if (fighter == null || fighter.yielded) {
                continue;
            }
            CompanionEntity companion = this.present(serverLevel, fighter);
            boolean knockedDown = fighter.downTicks == 0 && companion != null && companion.getHealth() <= SparringRules.YIELD_HEALTH;
            if (knockedDown && this.ruleInForce().countsPoints()) {
                this.scoreAKnockdown(serverLevel, pad, companion);
                changed = true;
            } else if (knockedDown || this.hasLeft(fighter, companion, 1)) {
                this.yield(serverLevel, pad, companion, knockedDown ? SparringYieldEvent.Cause.KNOCKED_DOWN : SparringYieldEvent.Cause.LEFT_THE_MATCH);
                changed = true;
            } else if (companion != null) {
                if (fighter.downTicks > 0 && --fighter.downTicks == 0) {
                    companion.sparring().beginFighting();
                    changed = true;
                }
                changed |= this.refreshDisplay(fighter, companion);
            }
        }
        SparringRules.Outcome outcome = this.ruleInForce().outcomeAfter(
                this.matchTicks, this.sidesStillStanding(), this.points);
        if (!outcome.isDecided() && this.matchTicks % DANGER_CHECK_INTERVAL_TICKS == 0 && this.isInDanger(serverLevel)) {
            outcome = SparringRules.Outcome.CALLED_OFF;
        }
        if (outcome.isDecided()) {
            this.finish(serverLevel, outcome);
        } else if (changed) {
            this.sync();
        }
    }

    private boolean gaveUpReachingItsPad(Fighter fighter, CompanionEntity companion) {
        if (companion.isAtStayPost()) {
            fighter.ticksAwayFromItsPad = 0;
            return false;
        }
        boolean gaveUp = SparringRules.gaveUpReachingItsPad(fighter.ticksAwayFromItsPad, fighter.blocksItHadToWalk);
        fighter.ticksAwayFromItsPad += LOBBY_CHECK_INTERVAL_TICKS;
        return gaveUp;
    }

    private boolean start() {
        if (!(this.level instanceof ServerLevel serverLevel)) {
            return false;
        }
        boolean someoneLeft = false;
        for (Pad pad : this.pads) {
            if (pad.fighter != null && this.hasLeft(pad.fighter, this.present(serverLevel, pad.fighter), SparringRules.MISSING_FIGHTER_GRACE_TICKS + 1)) {
                this.sendBack(pad.fighter, false);
                pad.fighter = null;
                someoneLeft = true;
            }
        }
        if (someoneLeft) {
            this.boardChanged();
            return false;
        }
        this.phase = SparringPhase.ENTRANCE;
        this.entranceTicks = 0;
        this.ticksSinceTheFightersGathered = NOT_GATHERED_YET;
        this.matchTicks = 0;
        this.readyOwners.clear();
        this.lastOutcome = SparringRules.Outcome.UNDECIDED;
        Arrays.fill(this.points, 0);
        for (Pad pad : this.pads) {
            if (pad.fighter != null) {
                pad.fighter.downTicks = 0;
            }
            if (pad.fighter != null && serverLevel.getEntity(pad.fighter.companionId) instanceof CompanionEntity companion) {
                companion.sparring().takeSide(this.combatSide(pad));
                companion.sparring().takeTalentsRule(this.talents);
                companion.sparring().commitToTheMatch();
            }
        }
        this.spectators.invite(serverLevel, this);
        this.sync();
        return true;
    }

    public void skipTheEntrance() {
        if (this.phase == SparringPhase.ENTRANCE && this.level instanceof ServerLevel serverLevel) {
            this.beginTheFight(serverLevel);
        }
    }

    private void tickEntrance(ServerLevel serverLevel) {
        boolean changed = false;
        boolean everyoneStandsOnTheirPad = true;
        for (Pad pad : this.pads) {
            Fighter fighter = pad.fighter;
            if (fighter == null) {
                continue;
            }
            CompanionEntity companion = this.present(serverLevel, fighter);
            if (this.hasLeft(fighter, companion, 1)) {
                this.sendBack(fighter, false);
                pad.fighter = null;
                changed = true;
            } else {
                everyoneStandsOnTheirPad &= companion != null && companion.isAtStayPost();
            }
        }
        if (!this.everySideHasAFighter()) {
            this.finish(serverLevel, SparringRules.Outcome.ABANDONED);
            return;
        }
        if (this.entranceTicks % DANGER_CHECK_INTERVAL_TICKS == 0 && this.isInDanger(serverLevel)) {
            this.finish(serverLevel, SparringRules.Outcome.CALLED_OFF);
            return;
        }
        this.entranceTicks++;
        if (this.ticksSinceTheFightersGathered == NOT_GATHERED_YET) {
            if (!SparringRules.gatheringIsOver(everyoneStandsOnTheirPad, this.entranceTicks)) {
                if (changed) {
                    this.sync();
                }
                return;
            }
            this.ticksSinceTheFightersGathered = 0;
        }
        SparringRules.EntranceCue cue = SparringRules.entranceCue(this.ticksSinceTheFightersGathered);
        if (cue == SparringRules.EntranceCue.BEGIN) {
            this.beginTheFight(serverLevel);
            return;
        }
        this.turnTheFightersToTheirOpponents(serverLevel, cue == SparringRules.EntranceCue.SALUTE);
        if (cue == SparringRules.EntranceCue.TOLL) {
            serverLevel.playSound(null, this.worldPosition, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, BELL_VOLUME, COUNTDOWN_TOLL_PITCH);
        }
        this.ticksSinceTheFightersGathered++;
        if (changed) {
            this.sync();
        }
    }

    private void turnTheFightersToTheirOpponents(ServerLevel serverLevel, boolean salute) {
        Set<Integer> sidesThatSpoke = new LinkedHashSet<>();
        for (Pad pad : this.pads) {
            if (pad.fighter == null || !(serverLevel.getEntity(pad.fighter.companionId) instanceof CompanionEntity companion)) {
                continue;
            }
            Pad facing = null;
            for (Pad other : this.pads) {
                if (other.fighter != null && this.combatSide(other) != this.combatSide(pad)
                        && (facing == null || other.pos.distSqr(pad.pos) < facing.pos.distSqr(pad.pos))) {
                    facing = other;
                }
            }
            if (facing == null) {
                continue;
            }
            CompanionEntity opponent = serverLevel.getEntity(facing.fighter.companionId) instanceof CompanionEntity found ? found : null;
            Vec3 towards = opponent != null
                    ? opponent.getEyePosition()
                    : Vec3.atBottomCenterOf(facing.pos).add(0.0D, companion.getEyeHeight(), 0.0D);
            companion.sparring().salute(towards);
            if (salute) {
                companion.swing(InteractionHand.MAIN_HAND, true);
                if (opponent != null && (this.freeForAll ? sidesThatSpoke.isEmpty() && sidesThatSpoke.add(pad.side) : sidesThatSpoke.add(pad.side))) {
                    SparringDialogue.salute(companion, opponent);
                }
            }
        }
    }

    private void beginTheFight(ServerLevel serverLevel) {
        this.phase = SparringPhase.RUNNING;
        this.matchTicks = 0;
        this.matchEndsAtGameTime = serverLevel.getGameTime() + this.ruleInForce().lengthInTicks();
        for (Pad pad : this.pads) {
            if (pad.fighter != null && serverLevel.getEntity(pad.fighter.companionId) instanceof CompanionEntity companion) {
                companion.sparring().beginFighting();
            }
        }
        serverLevel.playSound(null, this.worldPosition, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, BELL_VOLUME, STARTING_TOLL_PITCH);
        this.sync();
    }

    private void scoreAKnockdown(ServerLevel serverLevel, Pad pad, CompanionEntity companion) {
        CompanionEntity whoLandedTheBlow = companion.getLastHurtByMob() instanceof CompanionEntity opponent
                && SparringEngagement.areOpponents(companion, opponent) ? opponent : null;
        int scoringSide = this.sideScoringFor(serverLevel, pad, whoLandedTheBlow);
        if (scoringSide >= 0 && scoringSide < this.points.length) {
            this.points[scoringSide]++;
        }
        pad.fighter.downTicks = SparringMatchRule.GETS_BACK_UP_AFTER_TICKS;
        companion.sparring().rest();
        companion.setHealth(companion.getMaxHealth());
        serverLevel.playSound(null, this.worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, BELL_VOLUME, POINT_PITCH);
        this.spectators.cheerAKnockdown(serverLevel,
                serverLevel.random.nextInt(SPECTATORS_SPEAK_AT_ONE_POINT_IN) == 0 ? whoLandedTheBlow : null);
    }

    private int sideScoringFor(ServerLevel serverLevel, Pad knockedDown, @Nullable CompanionEntity whoLandedTheBlow) {
        if (!this.freeForAll) {
            return knockedDown.side == SparringRules.RED ? SparringRules.BLUE : SparringRules.RED;
        }
        if (whoLandedTheBlow == null) {
            return SparringRules.Outcome.NO_SIDE;
        }
        for (Pad pad : this.pads) {
            if (pad.fighter != null && pad.fighter.companionId.equals(whoLandedTheBlow.getUUID())) {
                return this.combatSide(pad);
            }
        }
        return SparringRules.Outcome.NO_SIDE;
    }

    private void yield(ServerLevel serverLevel, Pad pad, @Nullable CompanionEntity companion, SparringYieldEvent.Cause cause) {
        Fighter fighter = pad.fighter;
        LivingEntity broughtDownBy = null;
        if (cause == SparringYieldEvent.Cause.KNOCKED_DOWN && companion != null
                && companion.getLastHurtByMob() instanceof CompanionEntity opponent
                && SparringEngagement.areOpponents(companion, opponent)) {
            broughtDownBy = opponent;
        }
        fighter.yielded = true;
        NeoForge.EVENT_BUS.post(new SparringYieldEvent(
                serverLevel, this.worldPosition, fighter.companionId, fighter.ownerId, this.combatSide(pad), cause, this.matchTicks, companion, broughtDownBy));
        if (cause == SparringYieldEvent.Cause.KNOCKED_DOWN) {
            this.spectators.cheerAKnockdown(serverLevel, broughtDownBy instanceof CompanionEntity opponent ? opponent : null);
        }
        this.sendBack(fighter, this.restoreHealth);
    }

    private void celebrate(int winningSide) {
        this.celebrationRocketsLeft = CELEBRATION_ROCKETS;
        this.ticksUntilTheNextRocket = 0;
        int colour = this.freeForAll && winningSide >= 0 && winningSide < this.pads.size() ? this.pads.get(winningSide).side : winningSide;
        this.celebrationColor = colour == SparringRules.RED ? RED_ROCKET_COLOR : BLUE_ROCKET_COLOR;
    }

    private void tickCelebration(ServerLevel serverLevel) {
        if (this.celebrationRocketsLeft <= 0 || this.ticksUntilTheNextRocket-- > 0) {
            return;
        }
        this.ticksUntilTheNextRocket = TICKS_BETWEEN_CELEBRATION_ROCKETS;
        this.celebrationRocketsLeft--;
        FireworkExplosion explosion = new FireworkExplosion(
                ROCKET_SHAPES.get(this.celebrationRocketsLeft % ROCKET_SHAPES.size()),
                IntList.of(this.celebrationColor), IntList.of(ROCKET_FADE_COLOR), true, this.celebrationRocketsLeft % 2 == 0);
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(explosion)));
        FireworkRocketEntity launched = new FireworkRocketEntity(
                serverLevel,
                this.worldPosition.getX() + 0.5D + (serverLevel.random.nextDouble() - 0.5D),
                this.worldPosition.getY() + 1.0D,
                this.worldPosition.getZ() + 0.5D + (serverLevel.random.nextDouble() - 0.5D),
                rocket);
        launched.getPersistentData().putBoolean(CELEBRATION_ROCKET_TAG, true);
        serverLevel.addFreshEntity(launched);
    }

    private void finish(ServerLevel serverLevel, SparringRules.Outcome outcome) {
        this.lastOutcome = outcome;
        this.announce(serverLevel, outcome);
        if (outcome.kind() == SparringRules.OutcomeKind.WON) {
            this.celebrate(outcome.winningSide());
            for (Pad pad : this.pads) {
                if (this.combatSide(pad) == outcome.winningSide() && pad.fighter != null && !pad.fighter.yielded
                        && serverLevel.getEntity(pad.fighter.companionId) instanceof CompanionEntity winner) {
                    SparringDialogue.win(winner);
                    break;
                }
            }
        }
        this.keepTheRecords(serverLevel, outcome);
        if (outcome.kind() == SparringRules.OutcomeKind.WON) {
            this.spectators.cheerTheWinners(serverLevel);
        }
        this.spectators.dismiss(serverLevel);
        for (Pad pad : this.pads) {
            if (pad.fighter != null && !pad.fighter.yielded) {
                this.sendBack(pad.fighter, this.restoreHealth);
            }
            pad.fighter = null;
        }
        this.boutOfTheirOwn = false;
        this.phase = SparringPhase.LOBBY;
        this.entranceTicks = 0;
        this.ticksSinceTheFightersGathered = NOT_GATHERED_YET;
        this.matchTicks = 0;
        this.readyOwners.clear();
        this.relinkPads();
        this.sync();
    }

    private void keepTheRecords(ServerLevel serverLevel, SparringRules.Outcome outcome) {
        boolean won = outcome.kind() == SparringRules.OutcomeKind.WON;
        if (!won && outcome.kind() != SparringRules.OutcomeKind.DRAW) {
            return;
        }
        Set<UUID> owners = this.ownersOnTheBoard();
        for (Pad pad : this.pads) {
            Fighter fighter = pad.fighter;
            if (fighter == null) {
                continue;
            }
            boolean winner = won && this.combatSide(pad) == outcome.winningSide();
            if (serverLevel.getEntity(fighter.companionId) instanceof CompanionEntity companion) {
                SparringRecord record = companion.getSparringRecord();
                companion.setSparringRecord(!won ? record.afterADraw() : winner ? record.afterAWin() : record.afterALoss());
            }
            if (winner && this.champions.recordAWin(fighter.companionId, fighter.companionName)) {
                Component message = Component.translatable("dropzone.message.sparring.new_champion", fighter.companionName);
                for (UUID ownerId : owners) {
                    ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(ownerId);
                    if (owner != null) {
                        owner.displayClientMessage(message, false);
                    }
                }
            }
        }
    }

    private void announce(ServerLevel serverLevel, SparringRules.Outcome outcome) {
        boolean onPoints = this.ruleInForce().countsPoints() && this.matchTicks >= this.ruleInForce().lengthInTicks();
        int redPoints = this.points[SparringRules.RED];
        int bluePoints = this.points[SparringRules.BLUE];
        Component message = this.freeForAll ? this.freeForAllResult(outcome, onPoints) : switch (outcome.kind()) {
            case WON -> onPoints
                    ? Component.translatable("dropzone.message.sparring.won_on_points", sideName(outcome.winningSide()),
                            Math.max(redPoints, bluePoints), Math.min(redPoints, bluePoints))
                    : Component.translatable("dropzone.message.sparring.won", sideName(outcome.winningSide()));
            case DRAW -> onPoints
                    ? Component.translatable("dropzone.message.sparring.draw_on_points", redPoints)
                    : Component.translatable("dropzone.message.sparring.draw");
            case ABANDONED -> Component.translatable("dropzone.message.sparring.abandoned");
            default -> Component.translatable("dropzone.message.sparring.called_off");
        };
        for (UUID ownerId : this.ownersOnTheBoard()) {
            ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(ownerId);
            if (owner != null) {
                owner.displayClientMessage(message, false);
            }
        }
    }

    private Component freeForAllResult(SparringRules.Outcome outcome, boolean onPoints) {
        int mostPoints = 0;
        for (int side : this.sidesStillStanding()) {
            mostPoints = Math.max(mostPoints, this.points(side));
        }
        return switch (outcome.kind()) {
            case WON -> {
                Pad winner = outcome.winningSide() >= 0 && outcome.winningSide() < this.pads.size() ? this.pads.get(outcome.winningSide()) : null;
                String name = winner == null || winner.fighter == null ? "" : winner.fighter.companionName;
                yield onPoints
                        ? Component.translatable("dropzone.message.sparring.free_for_all.won_on_points", name, this.points(outcome.winningSide()))
                        : Component.translatable("dropzone.message.sparring.free_for_all.won", name);
            }
            case DRAW -> onPoints
                    ? Component.translatable("dropzone.message.sparring.free_for_all.draw_on_points", mostPoints)
                    : Component.translatable("dropzone.message.sparring.draw");
            case ABANDONED -> Component.translatable("dropzone.message.sparring.abandoned");
            default -> Component.translatable("dropzone.message.sparring.called_off");
        };
    }

    public static Component sideName(int side) {
        return Component.translatable(side == SparringRules.RED ? "dropzone.sparring.side.red" : "dropzone.sparring.side.blue");
    }

    private boolean isInDanger(ServerLevel serverLevel) {
        Set<UUID> owners = this.ownersOnTheBoard();
        for (UUID ownerId : owners) {
            ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(ownerId);
            if (owner != null && owner.getLastHurtByMob() != null
                    && owner.tickCount - owner.getLastHurtByMobTimestamp() <= OWNER_ATTACK_MEMORY_TICKS) {
                return true;
            }
        }
        AABB ring = new AABB(this.arenaCentre()).inflate(SparringRules.BELL_RADIUS);
        for (Mob mob : serverLevel.getEntitiesOfClass(Mob.class, ring, creature -> creature.isAlive() && NeutralMobRules.isHostileKind(creature))) {
            LivingEntity hunted = mob.getTarget();
            if (hunted != null && (owners.contains(hunted.getUUID()) || this.padOf(hunted.getUUID()) != null)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private CompanionEntity present(ServerLevel serverLevel, Fighter fighter) {
        return serverLevel.getEntity(fighter.companionId) instanceof CompanionEntity companion ? companion : null;
    }

    private boolean hasLeft(Fighter fighter, @Nullable CompanionEntity companion, int ticksSinceTheLastLook) {
        if (companion == null) {
            fighter.missingTicks += ticksSinceTheLastLook;
            return fighter.missingTicks > SparringRules.MISSING_FIGHTER_GRACE_TICKS;
        }
        fighter.missingTicks = 0;
        return !companion.isAlive()
                || !companion.isTame()
                || !fighter.ownerId.equals(companion.getOwnerUUID())
                || !companion.sparring().isEnlistedAt(this.worldPosition)
                || (!fighter.onItsWay && !companion.sparring().isInsideTheRing(companion));
    }

    private boolean refreshDisplay(Fighter fighter, CompanionEntity companion) {
        String name = companion.getName().getString();
        if (fighter.entityId == companion.getId() && fighter.companionName.equals(name)) {
            return false;
        }
        fighter.entityId = companion.getId();
        fighter.companionName = name;
        return true;
    }

    private void sendBack(@Nullable Fighter fighter, boolean restore) {
        if (fighter != null
                && this.level instanceof ServerLevel serverLevel
                && serverLevel.getEntity(fighter.companionId) instanceof CompanionEntity companion
                && companion.sparring().isEnlistedAt(this.worldPosition)) {
            companion.sparring().leave(restore);
        }
    }

    private boolean mayEnlist(ServerPlayer player, CompanionEntity companion) {
        return companion.isAlive()
                && companion.isTame()
                && companion.isOwnedBy(player)
                && !companion.isAwayRecovering()
                && this.mayCall(companion);
    }

    private List<BlockPos> padsInReach(ServerLevel serverLevel) {
        int radius = this.arena.size();
        List<BlockPos> found = new ArrayList<>();
        BlockPos centre = this.arenaCentre();
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-radius, -radius, -radius), centre.offset(radius, radius, radius))) {
            if (this.arena.containsBlock(pos.getX() - centre.getX(), pos.getZ() - centre.getZ())
                    && serverLevel.isLoaded(pos)
                    && serverLevel.getBlockState(pos).is(ModSparring.SPARRING_PAD.get())
                    && SparringBellRegistry.isNearestBell(serverLevel.dimension(), this.worldPosition, pos)) {
                found.add(pos.immutable());
            }
        }
        found.sort(Comparator.<BlockPos>comparingDouble(pos -> pos.distSqr(centre)).thenComparing(Comparator.naturalOrder()));
        return found;
    }

    private List<Integer> sides() {
        List<Integer> sides = new ArrayList<>(this.pads.size());
        for (Pad pad : this.pads) {
            sides.add(pad.side);
        }
        return sides;
    }

    private List<Boolean> occupied() {
        List<Boolean> occupied = new ArrayList<>(this.pads.size());
        for (Pad pad : this.pads) {
            occupied.add(pad.fighter != null);
        }
        return occupied;
    }

    private List<Boolean> openPads() {
        return SparringRules.openPads(this.sides(), this.padsOpenPerColour());
    }

    private List<Integer> sidesStillStanding() {
        List<Integer> sides = new ArrayList<>();
        for (Pad pad : this.pads) {
            if (pad.fighter != null && !pad.fighter.yielded) {
                sides.add(this.combatSide(pad));
            }
        }
        return sides;
    }

    private int indexOfPad(BlockPos padPos) {
        for (int index = 0; index < this.pads.size(); index++) {
            if (this.pads.get(index).pos.equals(padPos)) {
                return index;
            }
        }
        return -1;
    }

    @Nullable
    private Pad padOf(UUID companionId) {
        for (Pad pad : this.pads) {
            if (pad.fighter != null && pad.fighter.companionId.equals(companionId)) {
                return pad;
            }
        }
        return null;
    }

    private void boardChanged() {
        this.showThePadsTheirSides();
        this.readyOwners.clear();
        this.sync();
    }

    private void sync() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel) {
            SparringBellRegistry.register(serverLevel.dimension(), this.worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (this.level instanceof ServerLevel serverLevel) {
            SparringBellRegistry.unregister(serverLevel.dimension(), this.worldPosition);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("TeamSize", this.teamSize);
        tag.putBoolean("FreeForAll", this.freeForAll);
        tag.putString("Talents", this.talents.name());
        tag.putString("Spectators", this.spectatorRule.name());
        tag.putBoolean("BoutOfTheirOwn", this.boutOfTheirOwn);
        tag.putBoolean("RestoreHealth", this.restoreHealth);
        tag.putString("ArenaShape", this.arena.shape().name());
        tag.putInt("ArenaSize", this.arena.size());
        if (this.arenaCentre != null) {
            tag.put("ArenaCentre", NbtUtils.writeBlockPos(this.arenaCentre));
        }
        tag.putString("Phase", this.phase.name());
        tag.putInt("EntranceTicks", this.entranceTicks);
        tag.putInt("TicksSinceGathered", this.ticksSinceTheFightersGathered);
        tag.putInt("MatchTicks", this.matchTicks);
        tag.putInt("MatchRule", this.matchRule.encoded());
        tag.putIntArray("Points", this.points.clone());
        tag.putLong("MatchEndsAt", this.matchEndsAtGameTime);
        ListTag padList = new ListTag();
        for (Pad pad : this.pads) {
            CompoundTag padTag = new CompoundTag();
            padTag.put("Pos", NbtUtils.writeBlockPos(pad.pos));
            padTag.putInt("Side", pad.side);
            if (pad.fighter != null) {
                CompoundTag fighterTag = new CompoundTag();
                fighterTag.putUUID("Companion", pad.fighter.companionId);
                fighterTag.putUUID("Owner", pad.fighter.ownerId);
                fighterTag.putString("CompanionName", pad.fighter.companionName);
                fighterTag.putString("OwnerName", pad.fighter.ownerName);
                fighterTag.putInt("EntityId", pad.fighter.entityId);
                fighterTag.putBoolean("Yielded", pad.fighter.yielded);
                fighterTag.putInt("DownTicks", pad.fighter.downTicks);
                fighterTag.putBoolean("OnItsWay", pad.fighter.onItsWay);
                padTag.put("Fighter", fighterTag);
            }
            padList.add(padTag);
        }
        tag.put("Pads", padList);
        ListTag readyList = new ListTag();
        for (UUID ownerId : this.readyOwners) {
            readyList.add(NbtUtils.createUUID(ownerId));
        }
        tag.put("Ready", readyList);
        ListTag tallyList = new ListTag();
        for (SparringChampions.Tally tally : this.champions.tallies()) {
            CompoundTag tallyTag = new CompoundTag();
            tallyTag.putUUID("Companion", tally.companionId());
            tallyTag.putString("CompanionName", tally.companionName());
            tallyTag.putInt("Wins", tally.wins());
            tallyList.add(tallyTag);
        }
        tag.put("WinsHere", tallyList);
        this.champions.champion().ifPresent(champion -> tag.putUUID("Champion", champion.companionId()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.teamSize = SparringRules.clampTeamSize(tag.getInt("TeamSize"));
        this.freeForAll = tag.getBoolean("FreeForAll");
        this.talents = SparringTalents.byName(tag.getString("Talents"));
        this.spectatorRule = SparringSpectatorRule.byName(tag.getString("Spectators"));
        this.boutOfTheirOwn = tag.getBoolean("BoutOfTheirOwn");
        this.restoreHealth = !tag.contains("RestoreHealth") || tag.getBoolean("RestoreHealth");
        this.arena = tag.contains("ArenaSize")
                ? new SparringArena(SparringArena.Shape.byName(tag.getString("ArenaShape")), tag.getInt("ArenaSize"))
                : SparringArena.DEFAULT;
        this.arenaCentre = NbtUtils.readBlockPos(tag, "ArenaCentre").orElse(null);
        try {
            this.phase = SparringPhase.valueOf(tag.getString("Phase"));
        } catch (IllegalArgumentException ignored) {
            this.phase = SparringPhase.LOBBY;
        }
        this.entranceTicks = Math.max(0, tag.getInt("EntranceTicks"));
        this.ticksSinceTheFightersGathered = tag.contains("TicksSinceGathered") ? Math.max(NOT_GATHERED_YET, tag.getInt("TicksSinceGathered")) : NOT_GATHERED_YET;
        this.matchTicks = Math.max(0, tag.getInt("MatchTicks"));
        this.matchRule = SparringMatchRule.decoded(tag.getInt("MatchRule"));
        int[] savedPoints = tag.getIntArray("Points");
        for (int side = 0; side < this.points.length; side++) {
            this.points[side] = side < savedPoints.length ? Math.max(0, savedPoints[side]) : 0;
        }
        this.matchEndsAtGameTime = tag.getLong("MatchEndsAt");
        this.pads.clear();
        ListTag padList = tag.getList("Pads", Tag.TAG_COMPOUND);
        for (int index = 0; index < padList.size(); index++) {
            CompoundTag padTag = padList.getCompound(index);
            Optional<BlockPos> pos = NbtUtils.readBlockPos(padTag, "Pos");
            if (pos.isEmpty()) {
                continue;
            }
            int side = padTag.getInt("Side");
            Pad pad = new Pad(pos.get(), SparringRules.isTeamSide(side) ? side : SparringRules.RED);
            if (padTag.contains("Fighter", Tag.TAG_COMPOUND)) {
                CompoundTag fighterTag = padTag.getCompound("Fighter");
                if (fighterTag.hasUUID("Companion") && fighterTag.hasUUID("Owner")) {
                    pad.fighter = new Fighter(
                            fighterTag.getUUID("Companion"),
                            fighterTag.getUUID("Owner"),
                            fighterTag.getString("CompanionName"),
                            fighterTag.getString("OwnerName"),
                            fighterTag.getInt("EntityId"),
                            fighterTag.getBoolean("Yielded"));
                    pad.fighter.downTicks = Math.max(0, fighterTag.getInt("DownTicks"));
                    pad.fighter.onItsWay = fighterTag.getBoolean("OnItsWay");
                }
            }
            this.pads.add(pad);
        }
        this.readyOwners.clear();
        for (Tag ready : tag.getList("Ready", Tag.TAG_INT_ARRAY)) {
            this.readyOwners.add(NbtUtils.loadUUID(ready));
        }
        List<SparringChampions.Tally> savedTallies = new ArrayList<>();
        for (Tag saved : tag.getList("WinsHere", Tag.TAG_COMPOUND)) {
            CompoundTag tallyTag = (CompoundTag) saved;
            if (tallyTag.hasUUID("Companion")) {
                savedTallies.add(new SparringChampions.Tally(tallyTag.getUUID("Companion"), tallyTag.getString("CompanionName"), tallyTag.getInt("Wins")));
            }
        }
        this.champions.restore(savedTallies, tag.hasUUID("Champion") ? tag.getUUID("Champion") : null);
        this.revision++;
    }
}
