package com.dorosz.dropzone.compat.ironsspells;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import javax.annotation.Nullable;

import com.dorosz.dropzone.compat.SpellcastingIntegration;
import com.dorosz.dropzone.entity.CombatProfile;
import com.dorosz.dropzone.entity.CompanionAccessories;
import com.dorosz.dropzone.entity.CompanionEntity;
import com.dorosz.dropzone.entity.CompanionSpellAnimations;
import com.dorosz.dropzone.network.CompanionSpellAnimationPayload;
import com.google.common.collect.MapMaker;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellSlot;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.CooldownInstance;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerCooldowns;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import io.redspace.ironsspellbooks.config.ServerConfigs;
import io.redspace.ironsspellbooks.registries.DataAttachmentRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class IronsSpellsBridge implements SpellcastingIntegration {

    static final String SPELLBOOK_SLOT = "spellbook";

    private static final int MANA_REGEN_INTERVAL_TICKS = 10;
    private static final int MANA_PERCENT_STEPS = 20;
    private static final double TIMED_CAST_MIN_ATTACK_DISTANCE = 5.0D;
    private static final double TIMED_CAST_MIN_HEAL_DISTANCE = 10.0D;
    private static final double TIMED_CAST_MIN_SUPPORT_DISTANCE = 5.0D;
    private static final int BURST_MIN_ENEMIES = 2;

    private record Candidate(AbstractSpell spell, int level, SpellRoles.Entry entry) {}

    private record Selection(Candidate candidate, LivingEntity subject) {}

    private record CastSession(AbstractSpell spell, int level, Role role, @Nullable LivingEntity target) {}

    private final Map<LivingEntity, CastSession> sessions = new MapMaker().weakKeys().makeMap();

    void probe() {
        Objects.requireNonNull(AttributeRegistry.MAX_MANA);
        Objects.requireNonNull(DataAttachmentRegistry.MAGIC_DATA);
        Objects.requireNonNull(SpellRegistry.none());
        Objects.requireNonNull(CastSource.MOB);
        Objects.requireNonNull(CastType.INSTANT);
        Objects.requireNonNull(SpellSelectionManager.MAINHAND);
        ISpellContainer.isSpellContainer(ItemStack.EMPTY);
        Objects.requireNonNull(TargetEntityCastData.class);
    }

    @Override
    public void tick(LivingEntity caster) {
        if (!(caster.level() instanceof ServerLevel level) || !caster.hasData(DataAttachmentRegistry.MAGIC_DATA)) {
            return;
        }
        MagicData magic = MagicData.getPlayerMagicData(caster);
        PlayerCooldowns cooldowns = magic.getPlayerCooldowns();
        if (cooldowns.hasCooldownsActive()) {
            cooldowns.tick(1);
        }
        if (caster.tickCount % MANA_REGEN_INTERVAL_TICKS == 0) {
            this.regenerateMana(caster, magic);
        }
        CastSession session = this.sessions.get(caster);
        if (session == null) {
            if (magic.isCasting()) {
                magic.resetCastingState();
            }
            return;
        }
        if (!caster.isAlive()) {
            this.cancel(caster);
            return;
        }
        this.advance(level, caster, magic, session);
    }

    @Override
    public int manaPercent(LivingEntity caster) {
        if (!this.hasUsableSpell(caster)) {
            return NO_MANA_PERCENT;
        }
        if (!caster.hasData(DataAttachmentRegistry.MAGIC_DATA)) {
            return 100;
        }
        float max = (float) caster.getAttributeValue(AttributeRegistry.MAX_MANA);
        if (max <= 0.0F) {
            return 0;
        }
        float mana = MagicData.getPlayerMagicData(caster).getMana();
        return Mth.clamp(Math.round(mana / max * MANA_PERCENT_STEPS) * (100 / MANA_PERCENT_STEPS), 0, 100);
    }

    private boolean hasUsableSpell(LivingEntity caster) {
        CombatProfile profile = profileOf(caster);
        if (!profile.castsSpells()) {
            return false;
        }
        for (ItemStack source : this.spellSources(caster)) {
            if (!ISpellContainer.isSpellContainer(source)) {
                continue;
            }
            for (SpellSlot slot : ISpellContainer.get(source).getActiveSpells()) {
                if (SpellRoles.forSpell(slot.getSpell().getSpellId(), profile) != null) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean canCast(LivingEntity caster, Role role, @Nullable LivingEntity enemy, List<LivingEntity> allies) {
        return !this.sessions.containsKey(caster) && this.select(caster, role, enemy, allies).isPresent();
    }

    @Override
    public boolean begin(LivingEntity caster, Role role, @Nullable LivingEntity enemy, List<LivingEntity> allies) {
        if (!(caster.level() instanceof ServerLevel level) || this.sessions.containsKey(caster)) {
            return false;
        }
        Optional<Selection> chosen = this.select(caster, role, enemy, allies);
        if (chosen.isEmpty()) {
            return false;
        }
        MagicData magic = this.magicFor(caster);
        if (magic.isCasting()) {
            magic.resetCastingState();
        }
        Candidate candidate = chosen.get().candidate();
        AbstractSpell spell = candidate.spell();
        int spellLevel = candidate.level();
        LivingEntity subject = chosen.get().subject();
        LivingEntity aimedAt = subject == caster ? null : subject;
        if (aimedAt != null) {
            face(caster, aimedAt);
        }
        SpellRoles.Aim aim = candidate.entry().aim();
        boolean explicitTarget = aim == SpellRoles.Aim.ALLY || aim == SpellRoles.Aim.ALLY_AREA
                || (aim == SpellRoles.Aim.SELF && role == Role.BUFF);
        magic.resetAdditionalCastData();
        if (explicitTarget) {
            magic.setAdditionalCastData(new TargetEntityCastData(subject));
        } else if (!spell.checkPreCastConditions(level, spellLevel, caster, magic)) {
            magic.resetAdditionalCastData();
            return false;
        }
        magic.initiateCast(spell, spellLevel, spell.getEffectiveCastTime(spellLevel, caster), CastSource.MOB, SpellSelectionManager.MAINHAND);
        spell.onServerPreCast(level, spellLevel, caster, magic);
        this.sessions.put(caster, new CastSession(spell, spellLevel, role, aimedAt));
        CompanionSpellAnimations.announce(caster, spell.getSpellId(), CompanionSpellAnimationPayload.Phase.START);
        this.log(caster, "spell cast begun: {} level {} role={} subject={} mana={}", spell.getSpellId(), spellLevel, role, subject.getName().getString(), magic.getMana());
        return true;
    }

    @Override
    public Readiness readiness(LivingEntity caster, Role role) {
        List<Candidate> candidates = this.candidates(caster, role);
        if (candidates.isEmpty()) {
            return Readiness.NO_SPELLS;
        }
        MagicData magic = this.magicFor(caster);
        float reserve = this.manaReserve(caster, role);
        for (Candidate candidate : candidates) {
            if (this.isSpellReady(magic, candidate, reserve)) {
                return Readiness.READY;
            }
        }
        return Readiness.WAITING;
    }

    @Override
    public int ticksUntilReady(LivingEntity caster, Role role) {
        List<Candidate> candidates = this.candidates(caster, role);
        if (candidates.isEmpty()) {
            return Integer.MAX_VALUE;
        }
        MagicData magic = this.magicFor(caster);
        float reserve = this.manaReserve(caster, role);
        double regenerationPerTick = manaRegenerationPerTick(caster);
        int soonest = Integer.MAX_VALUE;
        for (Candidate candidate : candidates) {
            AbstractSpell spell = candidate.spell();
            CastType castType = spell.getCastType();
            if ((castType != CastType.INSTANT && castType != CastType.LONG) || !spell.isEnabled()) {
                continue;
            }
            CooldownInstance cooldown = magic.getPlayerCooldowns().getSpellCooldowns().get(spell.getSpellId());
            int cooldownTicks = cooldown == null ? 0 : Math.max(0, cooldown.getCooldownRemaining());
            double manaShortfall = spell.getManaCost(candidate.level()) + reserve - magic.getMana();
            int manaTicks = manaShortfall <= 0.0D
                    ? 0
                    : regenerationPerTick <= 0.0D ? Integer.MAX_VALUE : (int) Math.min(Integer.MAX_VALUE - 1, Math.ceil(manaShortfall / regenerationPerTick));
            soonest = Math.min(soonest, Math.max(cooldownTicks, manaTicks));
        }
        return soonest;
    }

    @Override
    public boolean isCasting(LivingEntity caster) {
        return this.sessions.containsKey(caster);
    }

    @Override
    public boolean isInTimedCast(LivingEntity caster) {
        CastSession session = this.sessions.get(caster);
        return session != null && session.spell().getCastType() != CastType.INSTANT;
    }

    @Override
    public void cancel(LivingEntity caster) {
        CastSession session = this.sessions.remove(caster);
        if (session != null) {
            CompanionSpellAnimations.announce(caster, session.spell().getSpellId(), CompanionSpellAnimationPayload.Phase.CANCEL);
        }
        if (!(caster.level() instanceof ServerLevel level) || !caster.hasData(DataAttachmentRegistry.MAGIC_DATA)) {
            return;
        }
        MagicData magic = MagicData.getPlayerMagicData(caster);
        if (session != null) {
            session.spell().onServerCastComplete(level, session.level(), caster, magic, true);
            this.log(caster, "spell cast cancelled: {}", session.spell().getSpellId());
        } else if (magic.isCasting()) {
            magic.resetCastingState();
        }
    }

    @Override
    public void forget(LivingEntity caster) {
        this.sessions.remove(caster);
    }

    @Override
    public List<SpellEntry> classSpells(CombatProfile profile) {
        List<SpellEntry> entries = new ArrayList<>();
        SpellRoles.table(profile).forEach((spellId, entry) -> entries.add(new SpellEntry(spellId, entry.role(), 0)));
        return entries;
    }

    @Override
    public SpellListing listing(LivingEntity caster, CombatProfile profile) {
        Map<String, Integer> carried = new LinkedHashMap<>();
        for (ItemStack source : this.spellSources(caster)) {
            if (!ISpellContainer.isSpellContainer(source)) {
                continue;
            }
            for (SpellSlot slot : ISpellContainer.get(source).getActiveSpells()) {
                carried.merge(slot.getSpell().getSpellId(), slot.getLevel(), Math::max);
            }
        }
        Map<String, SpellRoles.Entry> table = SpellRoles.table(profile);
        List<SpellEntry> usable = new ArrayList<>();
        table.forEach((spellId, entry) -> usable.add(new SpellEntry(spellId, entry.role(), carried.getOrDefault(spellId, 0))));
        List<String> ignored = carried.keySet().stream().filter(spellId -> !table.containsKey(spellId)).toList();
        return new SpellListing(usable, ignored);
    }

    private void advance(ServerLevel level, LivingEntity caster, MagicData magic, CastSession session) {
        LivingEntity target = session.target();
        if (this.hasLostItsTarget(caster, session)) {
            this.cancel(caster);
            return;
        }
        if (target != null) {
            face(caster, target);
        }
        magic.handleCastDuration();
        session.spell().onServerCastTick(level, session.level(), caster, magic);
        if (magic.getCastDurationRemaining() <= 0) {
            this.complete(level, caster, magic, session);
        }
    }

    private boolean hasLostItsTarget(LivingEntity caster, CastSession session) {
        LivingEntity target = session.target();
        if (session.role() != Role.ATTACK) {
            return target != null && !target.isAlive();
        }
        if (target == null || !target.isAlive()) {
            return true;
        }
        return caster instanceof Mob mob && session.spell().shouldAIStopCasting(session.level(), mob, target);
    }

    private void complete(ServerLevel level, LivingEntity caster, MagicData magic, CastSession session) {
        this.sessions.remove(caster);
        AbstractSpell spell = session.spell();
        int spellLevel = session.level();
        boolean cast = false;
        try {
            spell.onCast(level, spellLevel, caster, CastSource.MOB, magic);
            magic.setMana(Math.max(0.0F, magic.getMana() - spell.getManaCost(spellLevel)));
            magic.getPlayerCooldowns().addCooldown(spell, effectiveCooldownTicks(caster, spell));
            caster.swing(InteractionHand.MAIN_HAND);
            this.log(caster, "spell cast: {} level {} mana now {}", spell.getSpellId(), spellLevel, magic.getMana());
            cast = true;
        } finally {
            spell.onServerCastComplete(level, spellLevel, caster, magic, false);
            CompanionSpellAnimations.announce(caster, spell.getSpellId(),
                    cast ? CompanionSpellAnimationPayload.Phase.FINISH : CompanionSpellAnimationPayload.Phase.CANCEL);
        }
    }

    private Optional<Selection> select(LivingEntity caster, Role role, @Nullable LivingEntity enemy, List<LivingEntity> allies) {
        List<Candidate> candidates = this.candidates(caster, role);
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        MagicData magic = this.magicFor(caster);
        float reserve = this.manaReserve(caster, role);
        List<Selection> ready = new ArrayList<>();
        for (Candidate candidate : candidates) {
            if (!this.isSpellReady(magic, candidate, reserve)) {
                continue;
            }
            LivingEntity subject = this.subjectFor(caster, candidate, enemy, allies);
            if (subject != null) {
                ready.add(new Selection(candidate, subject));
            }
        }
        if (ready.isEmpty()) {
            return Optional.empty();
        }
        List<Selection> chosenFrom = role == Role.HEAL ? neediestFirst(ready) : ready;
        return Optional.of(chosenFrom.get(caster.getRandom().nextInt(chosenFrom.size())));
    }

    private static List<Selection> neediestFirst(List<Selection> ready) {
        float lowest = Float.MAX_VALUE;
        for (Selection selection : ready) {
            lowest = Math.min(lowest, healthFraction(selection.subject()));
        }
        List<Selection> neediest = new ArrayList<>();
        for (Selection selection : ready) {
            if (healthFraction(selection.subject()) <= lowest) {
                neediest.add(selection);
            }
        }
        return neediest;
    }

    private boolean isSpellReady(MagicData magic, Candidate candidate, float manaReserve) {
        AbstractSpell spell = candidate.spell();
        CastType castType = spell.getCastType();
        return (castType == CastType.INSTANT || castType == CastType.LONG)
                && spell.isEnabled()
                && !magic.getPlayerCooldowns().isOnCooldown(spell)
                && magic.getMana() >= spell.getManaCost(candidate.level()) + manaReserve;
    }

    @Nullable
    private LivingEntity subjectFor(LivingEntity caster, Candidate candidate, @Nullable LivingEntity enemy, List<LivingEntity> allies) {
        return switch (candidate.entry().aim()) {
            case ENEMY -> this.enemySubject(caster, candidate, enemy);
            case ENEMY_BURST -> this.burstSubject(caster, candidate, enemy);
            case SELF -> this.selfSubject(caster, candidate, enemy, allies);
            case ALLY, ALLY_AREA -> this.allySubject(caster, candidate, enemy, allies);
            case SELF_AREA -> this.areaSubject(caster, candidate, enemy, allies);
        };
    }

    @Nullable
    private LivingEntity enemySubject(LivingEntity caster, Candidate candidate, @Nullable LivingEntity enemy) {
        if (enemy == null) {
            return null;
        }
        double distance = caster.distanceTo(enemy);
        if (distance > candidate.entry().maxRange() || this.spellAdvisesAgainst(caster, candidate, enemy)) {
            return null;
        }
        return this.timedCastAllowed(caster, candidate, enemy) ? enemy : null;
    }

    @Nullable
    private LivingEntity burstSubject(LivingEntity caster, Candidate candidate, @Nullable LivingEntity enemy) {
        if (enemy == null || caster.distanceTo(enemy) > candidate.entry().maxRange()) {
            return null;
        }
        double range = candidate.entry().maxRange();
        int surrounding = caster.level().getEntitiesOfClass(
                LivingEntity.class,
                caster.getBoundingBox().inflate(range),
                other -> other instanceof Enemy && other.isAlive() && caster.distanceTo(other) <= range
        ).size();
        if (surrounding < BURST_MIN_ENEMIES || this.spellAdvisesAgainst(caster, candidate, enemy)) {
            return null;
        }
        return this.timedCastAllowed(caster, candidate, enemy) ? enemy : null;
    }

    @Nullable
    private LivingEntity selfSubject(LivingEntity caster, Candidate candidate, @Nullable LivingEntity enemy, List<LivingEntity> allies) {
        if (!allies.contains(caster) || healthFraction(caster) > candidate.entry().healBelow()) {
            return null;
        }
        if (candidate.entry().role() == Role.BUFF && hasEffect(caster, candidate.entry().effect())) {
            return null;
        }
        return this.timedCastAllowed(caster, candidate, enemy) ? caster : null;
    }

    @Nullable
    private LivingEntity allySubject(LivingEntity caster, Candidate candidate, @Nullable LivingEntity enemy, List<LivingEntity> allies) {
        SpellRoles.Entry entry = candidate.entry();
        if (!this.timedCastAllowed(caster, candidate, enemy)) {
            return null;
        }
        for (LivingEntity ally : allies) {
            if (!ally.isAlive() || caster.distanceTo(ally) > entry.maxRange()) {
                continue;
            }
            if (entry.role() == Role.HEAL && healthFraction(ally) > entry.healBelow()) {
                continue;
            }
            if (entry.role() == Role.BUFF && hasEffect(ally, entry.effect())) {
                continue;
            }
            return ally;
        }
        return null;
    }

    @Nullable
    private LivingEntity areaSubject(LivingEntity caster, Candidate candidate, @Nullable LivingEntity enemy, List<LivingEntity> allies) {
        SpellRoles.Entry entry = candidate.entry();
        if (!this.timedCastAllowed(caster, candidate, enemy)) {
            return null;
        }
        for (LivingEntity ally : allies) {
            if (ally.isAlive() && caster.distanceTo(ally) <= entry.maxRange() && !hasEffect(ally, entry.effect())) {
                return caster;
            }
        }
        return null;
    }

    private boolean timedCastAllowed(LivingEntity caster, Candidate candidate, @Nullable LivingEntity enemy) {
        if (enemy == null || candidate.spell().getCastType() == CastType.INSTANT) {
            return true;
        }
        CombatProfile profile = profileOf(caster);
        double minimum = switch (candidate.entry().role()) {
            case ATTACK -> profile.castsAtMeleeRange() ? 0.0D : TIMED_CAST_MIN_ATTACK_DISTANCE;
            case HEAL, BUFF -> profile == CombatProfile.SPELLCASTER ? TIMED_CAST_MIN_HEAL_DISTANCE : TIMED_CAST_MIN_SUPPORT_DISTANCE;
        };
        return caster.distanceTo(enemy) >= minimum;
    }

    private boolean spellAdvisesAgainst(LivingEntity caster, Candidate candidate, LivingEntity target) {
        return caster instanceof Mob mob && candidate.spell().shouldAIStopCasting(candidate.level(), mob, target);
    }

    private float manaReserve(LivingEntity caster, Role role) {
        if (role == Role.HEAL || !profileOf(caster).healsAllies()) {
            return 0.0F;
        }
        float cheapest = Float.MAX_VALUE;
        for (Candidate heal : this.candidates(caster, Role.HEAL)) {
            cheapest = Math.min(cheapest, heal.spell().getManaCost(heal.level()));
        }
        return cheapest == Float.MAX_VALUE ? 0.0F : cheapest;
    }

    private List<Candidate> candidates(LivingEntity caster, Role role) {
        CombatProfile profile = profileOf(caster);
        List<Candidate> found = new ArrayList<>();
        for (ItemStack source : this.spellSources(caster)) {
            if (!ISpellContainer.isSpellContainer(source)) {
                continue;
            }
            for (SpellSlot slot : ISpellContainer.get(source).getActiveSpells()) {
                AbstractSpell spell = slot.getSpell();
                SpellRoles.Entry entry = SpellRoles.forSpell(spell.getSpellId(), profile);
                if (entry != null && entry.role() == role) {
                    found.add(new Candidate(spell, spell.getLevelFor(slot.getLevel(), caster), entry));
                }
            }
        }
        return found;
    }

    private List<ItemStack> spellSources(LivingEntity caster) {
        List<ItemStack> sources = new ArrayList<>(CompanionAccessories.wornIn(caster, SPELLBOOK_SLOT));
        sources.add(caster.getItemBySlot(EquipmentSlot.MAINHAND));
        sources.add(caster.getItemBySlot(EquipmentSlot.OFFHAND));
        return sources;
    }

    private static CombatProfile profileOf(LivingEntity caster) {
        return caster instanceof CompanionEntity companion ? companion.getProfile() : CombatProfile.SPELLCASTER;
    }

    private static float healthFraction(LivingEntity entity) {
        return entity.getHealth() / Math.max(1.0F, entity.getMaxHealth());
    }

    private static boolean hasEffect(LivingEntity entity, @Nullable String effectId) {
        if (effectId == null) {
            return false;
        }
        return BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.parse(effectId)).map(entity::hasEffect).orElse(false);
    }

    private MagicData magicFor(LivingEntity caster) {
        boolean fresh = !caster.hasData(DataAttachmentRegistry.MAGIC_DATA);
        MagicData magic = MagicData.getPlayerMagicData(caster);
        if (fresh) {
            magic.setMana((float) caster.getAttributeValue(AttributeRegistry.MAX_MANA));
        }
        return magic;
    }

    private void regenerateMana(LivingEntity caster, MagicData magic) {
        float max = (float) caster.getAttributeValue(AttributeRegistry.MAX_MANA);
        float mana = magic.getMana();
        if (mana == max) {
            return;
        }
        float regeneration = (float) caster.getAttributeValue(AttributeRegistry.MANA_REGEN);
        magic.setMana(Mth.clamp(mana + max * regeneration * 0.01F * manaRegenMultiplier(), 0.0F, max));
    }

    private static double manaRegenerationPerTick(LivingEntity caster) {
        double max = caster.getAttributeValue(AttributeRegistry.MAX_MANA);
        double regeneration = caster.getAttributeValue(AttributeRegistry.MANA_REGEN);
        return max * regeneration * 0.01D * manaRegenMultiplier() / MANA_REGEN_INTERVAL_TICKS;
    }

    private static float manaRegenMultiplier() {
        try {
            return ServerConfigs.MANA_REGEN_MULTIPLIER.get().floatValue();
        } catch (IllegalStateException configNotLoaded) {
            return 1.0F;
        }
    }

    private static int effectiveCooldownTicks(LivingEntity caster, AbstractSpell spell) {
        double reduction = caster.getAttributeValue(AttributeRegistry.COOLDOWN_REDUCTION);
        return (int) (spell.getSpellCooldown() * (2.0D - Utils.softCapFormula(reduction)));
    }

    private static void face(LivingEntity caster, LivingEntity target) {
        Vec3 eye = caster.getEyePosition();
        Vec3 aim = target.getBoundingBox().getCenter();
        double dx = aim.x - eye.x;
        double dy = aim.y - eye.y;
        double dz = aim.z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Mth.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
        float pitch = (float) (-(Mth.atan2(dy, horizontal) * 180.0D / Math.PI));
        caster.setYRot(yaw);
        caster.setXRot(pitch);
        caster.setYHeadRot(yaw);
        caster.setYBodyRot(yaw);
    }

    private void log(LivingEntity caster, String message, Object... arguments) {
        if (caster instanceof CompanionEntity companion) {
            companion.debugCombatLog(message, arguments);
        }
    }
}
