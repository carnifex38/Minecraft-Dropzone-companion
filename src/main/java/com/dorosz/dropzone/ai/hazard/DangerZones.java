package com.dorosz.dropzone.ai.hazard;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

import com.dorosz.dropzone.Dropzone;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class DangerZones {
    public static final TagKey<EntityType<?>> ZONE_ENTITY_TYPES =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "danger_zones"));
    public static final int LOOKED_FOR_EVERY_TICKS = 5;
    public static final double LANDS_THIS_FAR_OUTSIDE = 1.5D;
    private static final double[] LANDING_BEARINGS_DEGREES = {0.0D, 45.0D, -45.0D, 90.0D, -90.0D, 135.0D, -135.0D, 180.0D};
    private static final double SHALLOWEST_ZONE = 0.5D;

    private static final Map<Level, Sighting> SIGHTINGS = new WeakHashMap<>();

    private DangerZones() {}

    private record Sighting(long tick, List<DangerZone> zones) {}

    public static List<DangerZone> in(Level level) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return List.of();
        }
        long now = level.getGameTime();
        Sighting sighting = SIGHTINGS.get(level);
        if (sighting == null || now < sighting.tick() || now - sighting.tick() >= LOOKED_FOR_EVERY_TICKS) {
            sighting = new Sighting(now, lookFor(serverLevel));
            SIGHTINGS.put(level, sighting);
        }
        return sighting.zones();
    }

    public static void lookAgain(Level level) {
        SIGHTINGS.remove(level);
    }

    private static List<DangerZone> lookFor(ServerLevel level) {
        List<DangerZone> zones = null;
        for (Entity entity : level.getAllEntities()) {
            if (isZone(entity)) {
                if (zones == null) {
                    zones = new ArrayList<>();
                }
                zones.add(zoneOf(entity));
            }
        }
        return zones == null ? List.of() : List.copyOf(zones);
    }

    public static boolean isZone(Entity entity) {
        if (entity.isRemoved()) {
            return false;
        }
        if (entity instanceof AreaEffectCloud cloud) {
            return isHarmful(cloud);
        }
        return entity.getType().is(ZONE_ENTITY_TYPES);
    }

    public static boolean isHarmful(AreaEffectCloud cloud) {
        for (MobEffectInstance effect : cloud.potionContents.getAllEffects()) {
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                return true;
            }
        }
        return false;
    }

    private static DangerZone zoneOf(Entity entity) {
        AABB box = entity.getBoundingBox();
        double radius = Math.max(box.getXsize(), box.getZsize()) / 2.0D;
        return new DangerZone(entity.getX(), box.minY, entity.getZ(), radius, Math.max(box.getYsize(), SHALLOWEST_ZONE));
    }

    public static Optional<DangerZone> around(Entity entity) {
        return reaching(entity.level(), entity.getX(), entity.getY(), entity.getZ(), entity.getBbHeight(), DangerZone.BODY_MARGIN);
    }

    public static boolean reachesCell(Level level, BlockPos cell) {
        for (DangerZone zone : in(level)) {
            if (zone.reachesCell(cell.getX(), cell.getY(), cell.getZ())) {
                return true;
            }
        }
        return false;
    }

    public static boolean isWithin(Entity entity, double blocks) {
        return reaching(entity.level(), entity.getX(), entity.getY() - 1.0D, entity.getZ(), entity.getBbHeight() + 2.0D, blocks + DangerZone.ROUTE_MARGIN)
                .isPresent();
    }

    public static List<BlockPos> landingOriginsNear(Level level, BlockPos wanted) {
        Optional<DangerZone> zone = reaching(level, wanted.getX() + 0.5D, wanted.getY(), wanted.getZ() + 0.5D, DangerZone.STANDING_BODY_HEIGHT, DangerZone.ROUTE_MARGIN);
        if (zone.isEmpty()) {
            return List.of(wanted);
        }
        double bearing = Math.atan2(wanted.getZ() + 0.5D - zone.get().z(), wanted.getX() + 0.5D - zone.get().x());
        double distance = zone.get().radius() + DangerZone.ROUTE_MARGIN + LANDS_THIS_FAR_OUTSIDE;
        List<BlockPos> origins = new ArrayList<>();
        for (double offset : LANDING_BEARINGS_DEGREES) {
            double radians = bearing + Math.toRadians(offset);
            BlockPos origin = BlockPos.containing(
                    zone.get().x() + Math.cos(radians) * distance, wanted.getY(), zone.get().z() + Math.sin(radians) * distance);
            if (!reachesCell(level, origin)) {
                origins.add(origin);
            }
        }
        return origins;
    }

    public static boolean reachesStandingSpot(Level level, Vec3 feet) {
        return reaching(level, feet.x, feet.y, feet.z, DangerZone.STANDING_BODY_HEIGHT, DangerZone.ROUTE_MARGIN).isPresent();
    }

    public static Optional<DangerZone> reaching(Level level, double atX, double feetY, double atZ, double bodyHeight, double margin) {
        for (DangerZone zone : in(level)) {
            if (zone.reaches(atX, feetY, atZ, bodyHeight, margin)) {
                return Optional.of(zone);
            }
        }
        return Optional.empty();
    }
}
