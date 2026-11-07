package com.dorosz.dropzone.compat.ironsspells;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import com.dorosz.dropzone.compat.SpellcastingIntegration;
import com.dorosz.dropzone.entity.CompanionAccessories;
import com.dorosz.dropzone.entity.CompanionEntity;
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
import io.redspace.ironsspellbooks.config.ServerConfigs;
import io.redspace.ironsspellbooks.registries.DataAttachmentRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class IronsSpellsBridge implements SpellcastingIntegration {

    static final String SPELLBOOK_SLOT = "spellbook";

    private static final int MANA_REGEN_INTERVAL_TICKS = 10;
    private static final double TIMED_CAST_MIN_ATTACK_DISTANCE = 5.0D;
    private static final double TIMED_CAST_MIN_HEAL_DISTANCE = 10.0D;

    private record Candidate(AbstractSpell spell, int level, SpellRoles.Entry entry) {}

    private record CastSession(AbstractSpell spell, int level, Role role, LivingEntity target) {}

    private final Map<LivingEntity, CastSession> sessions = new MapMaker().weakKeys().makeMap();

    void probe() {
        Objects.requireNonNull(AttributeRegistry.MAX_MANA);
        Objects.requireNonNull(DataAttachmentRegistry.MAGIC_DATA);
        Objects.requireNonNull(SpellRegistry.none());
        Objects.requireNonNull(CastSource.MOB);
        Objects.requireNonNull(CastType.INSTANT);
        Objects.requireNonNull(SpellSelectionManager.MAINHAND);
        ISpellContainer.isSpellContainer(ItemStack.EMPTY);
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
        this.advance(level, caster, magic, session);
    }

    @Override
    public boolean canCast(LivingEntity caster, Role role, LivingEntity target) {
        return !this.sessions.containsKey(caster) && this.select(caster, role, target).isPresent();
    }

    @Override
    public boolean begin(LivingEntity caster, Role role, LivingEntity target) {
        if (!(caster.level() instanceof ServerLevel level) || this.sessions.containsKey(caster)) {
            return false;
        }
        Optional<Candidate> chosen = this.select(caster, role, target);
        if (chosen.isEmpty()) {
            return false;
        }
        MagicData magic = this.magicFor(caster);
        if (magic.isCasting()) {
            magic.resetCastingState();
        }
        AbstractSpell spell = chosen.get().spell();
        int spellLevel = chosen.get().level();
        LivingEntity aimedAt = role == Role.ATTACK ? target : null;
        if (aimedAt != null) {
            face(caster, aimedAt);
        }
        if (!spell.checkPreCastConditions(level, spellLevel, caster, magic)) {
            magic.resetAdditionalCastData();
            return false;
        }
        magic.initiateCast(spell, spellLevel, spell.getEffectiveCastTime(spellLevel, caster), CastSource.MOB, SpellSelectionManager.MAINHAND);
        spell.onServerPreCast(level, spellLevel, caster, magic);
        this.sessions.put(caster, new CastSession(spell, spellLevel, role, aimedAt));
        this.log(caster, "spell cast begun: {} level {} role={} mana={}", spell.getSpellId(), spellLevel, role, magic.getMana());
        return true;
    }

    @Override
    public Readiness readiness(LivingEntity caster, Role role) {
        List<Candidate> candidates = this.candidates(caster, role);
        if (candidates.isEmpty()) {
            return Readiness.NO_SPELLS;
        }
        MagicData magic = this.magicFor(caster);
        for (Candidate candidate : candidates) {
            if (this.isSpellReady(magic, candidate)) {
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
            double manaShortfall = spell.getManaCost(candidate.level()) - magic.getMana();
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
    public boolean holdsStill(LivingEntity caster) {
        CastSession session = this.sessions.get(caster);
        return session != null && session.spell().getCastType() != CastType.INSTANT;
    }

    @Override
    public void cancel(LivingEntity caster) {
        CastSession session = this.sessions.remove(caster);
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
    public float manaFraction(LivingEntity caster) {
        if (!caster.hasData(DataAttachmentRegistry.MAGIC_DATA)) {
            return 1.0F;
        }
        float max = (float) caster.getAttributeValue(AttributeRegistry.MAX_MANA);
        return max <= 0.0F ? 0.0F : Mth.clamp(MagicData.getPlayerMagicData(caster).getMana() / max, 0.0F, 1.0F);
    }

    private void advance(ServerLevel level, LivingEntity caster, MagicData magic, CastSession session) {
        LivingEntity target = session.target();
        if (session.role() == Role.ATTACK && this.hasLostItsTarget(caster, session, target)) {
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

    private boolean hasLostItsTarget(LivingEntity caster, CastSession session, LivingEntity target) {
        if (target == null || !target.isAlive()) {
            return true;
        }
        return caster instanceof Mob mob && session.spell().shouldAIStopCasting(session.level(), mob, target);
    }

    private void complete(ServerLevel level, LivingEntity caster, MagicData magic, CastSession session) {
        this.sessions.remove(caster);
        AbstractSpell spell = session.spell();
        int spellLevel = session.level();
        try {
            spell.onCast(level, spellLevel, caster, CastSource.MOB, magic);
            magic.setMana(Math.max(0.0F, magic.getMana() - spell.getManaCost(spellLevel)));
            magic.getPlayerCooldowns().addCooldown(spell, effectiveCooldownTicks(caster, spell));
            caster.swing(InteractionHand.MAIN_HAND);
            this.log(caster, "spell cast: {} level {} mana now {}", spell.getSpellId(), spellLevel, magic.getMana());
        } finally {
            spell.onServerCastComplete(level, spellLevel, caster, magic, false);
        }
    }

    private Optional<Candidate> select(LivingEntity caster, Role role, LivingEntity target) {
        List<Candidate> candidates = this.candidates(caster, role);
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        MagicData magic = this.magicFor(caster);
        List<Candidate> ready = new ArrayList<>();
        for (Candidate candidate : candidates) {
            if (this.isReady(caster, magic, candidate, target)) {
                ready.add(candidate);
            }
        }
        return ready.isEmpty() ? Optional.empty() : Optional.of(ready.get(caster.getRandom().nextInt(ready.size())));
    }

    private boolean isSpellReady(MagicData magic, Candidate candidate) {
        AbstractSpell spell = candidate.spell();
        CastType castType = spell.getCastType();
        return (castType == CastType.INSTANT || castType == CastType.LONG)
                && spell.isEnabled()
                && !magic.getPlayerCooldowns().isOnCooldown(spell)
                && magic.getMana() >= spell.getManaCost(candidate.level());
    }

    private boolean isReady(LivingEntity caster, MagicData magic, Candidate candidate, LivingEntity target) {
        if (!this.isSpellReady(magic, candidate)) {
            return false;
        }
        AbstractSpell spell = candidate.spell();
        CastType castType = spell.getCastType();
        Role role = candidate.entry().role();
        if (target == null) {
            return role != Role.ATTACK;
        }
        double distance = caster.distanceTo(target);
        if (role == Role.ATTACK && (distance > candidate.entry().maxRange() || this.spellAdvisesAgainst(caster, candidate, target))) {
            return false;
        }
        double minimumDistance = role == Role.ATTACK ? TIMED_CAST_MIN_ATTACK_DISTANCE : TIMED_CAST_MIN_HEAL_DISTANCE;
        return castType == CastType.INSTANT || distance >= minimumDistance;
    }

    private boolean spellAdvisesAgainst(LivingEntity caster, Candidate candidate, LivingEntity target) {
        return caster instanceof Mob mob && candidate.spell().shouldAIStopCasting(candidate.level(), mob, target);
    }

    private List<Candidate> candidates(LivingEntity caster, Role role) {
        List<Candidate> found = new ArrayList<>();
        for (ItemStack source : this.spellSources(caster)) {
            if (!ISpellContainer.isSpellContainer(source)) {
                continue;
            }
            for (SpellSlot slot : ISpellContainer.get(source).getActiveSpells()) {
                AbstractSpell spell = slot.getSpell();
                SpellRoles.Entry entry = SpellRoles.forSpell(spell.getSpellId());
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
