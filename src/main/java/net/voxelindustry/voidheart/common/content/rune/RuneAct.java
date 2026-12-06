package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;

/**
 * One rune acting: what it is, who let it go and from what, how its weapon's sin colours it and how its tempers change it. Everything a rune does to a creature
 * goes through here, so Scoured, Clear, Wrung, Deep and the sins are honoured the same way by every form.
 *
 * @param caster  who let it go, or null once they are gone
 * @param carrier the staff, weapon or armor piece it answered from, which Wrung and Suffering pour charge back into
 */
public record RuneAct(ServerLevel level, RuneEffects.Cast cast, @Nullable LivingEntity caster, @Nullable ItemStack carrier, RuneColour colour,
                      RuneTempering tempering)
{
    /** Set while a rune's own damage lands, so the sin of the weapon in hand neither raises it again nor learns from it twice. */
    private static boolean landing;
    /** The creature a weapon's blow just struck, while that blow's rune answers. */
    private static @Nullable LivingEntity followed;

    /**
     * Lets a weapon's rune answer the blow that struck this creature, so damage the answer deals it there and then ignores the hurt cooldown that blow left.
     * Only damage that truly lands clears it: past the rune's reach and tempering, and any quenching, not a pin, a bleed or a field laid for later.
     */
    public static void followingBlow(LivingEntity struck, Runnable answer)
    {
        var outer = followed;
        followed = struck;
        try
        {
            answer.run();
        }
        finally
        {
            followed = outer;
        }
    }

    public static RuneAct of(ServerLevel level, RuneEffects.Cast cast, @Nullable LivingEntity caster, @Nullable ItemStack carrier, RuneColour colour)
    {
        return new RuneAct(level, cast, caster, carrier, colour, RuneTempering.of(cast, VoidGrafts.isVoid(level.dimension())));
    }

    public Glyph element()
    {
        return cast.element();
    }

    /**
     * Whether the hurt being dealt now is a rune's own, which its weapon's sin has already coloured.
     */
    public static boolean isLanding()
    {
        return landing;
    }

    // Who it reaches

    /**
     * Whether the creature stands with the caster: the caster's team, their pets, or another player when they have no team.
     */
    public boolean allied(LivingEntity entity)
    {
        if (caster == null)
            return false;
        if (entity == caster || entity.isAlliedTo(caster))
            return true;
        if (entity instanceof OwnableEntity pet && pet.getOwner() == caster)
            return true;
        return entity instanceof Player && caster instanceof Player && caster.getTeam() == null && entity.getTeam() == null;
    }

    /**
     * Whether the creature is the caster's foe: anything hostile, or a mob hunting them.
     */
    public boolean foe(LivingEntity entity)
    {
        return entity != caster && entity.isAlive() && !entity.isSpectator() && !allied(entity)
                && (entity instanceof Enemy || caster != null && entity instanceof Mob mob && mob.getTarget() == caster);
    }

    /**
     * Whether a creature this rune comes upon is one it acts on, by {@link RuneEffects#reaches}.
     */
    public boolean reaches(LivingEntity entity)
    {
        if (!entity.isAlive() || entity.isSpectator())
            return false;
        // Harm never reaches a player the caster may not harm, with PvP off or on a team sparing its own
        if (tempering.harms() && !cast.gives() && entity != caster && entity instanceof Player struck && caster instanceof Player by && !by.canHarmPlayer(struck))
            return false;
        return RuneEffects.reaches(cast, tempering.spares(), entity == caster, entity != caster && allied(entity));
    }

    /**
     * Whether a Chain leaps on to this creature: from foe to foe, or for an Offering from ally to ally.
     */
    public boolean leapsTo(LivingEntity entity)
    {
        if (entity == caster || !entity.isAlive() || entity.isSpectator())
            return false;
        return cast.gives() ? allied(entity) : foe(entity);
    }

    // What it does

    /**
     * Harms the creature, as strongly as the rune's sin and tempers say, unless it is Scoured. Wrung drinks back part of the harm done as charge, and a Suffering
     * rune on a gluttony blade feeds its wielder from it.
     *
     * @param direct what struck it: a bolt, a ward, or the caster
     * @return the health it lost
     */
    public float hurt(LivingEntity target, Entity direct, float base)
    {
        return Math.max(0, deal(target, direct, base));
    }

    /**
     * Harms the creature as {@link #hurt} does, telling only whether the hurt landed at all, so what rides on a blow follows only one that struck.
     */
    public boolean lands(LivingEntity target, Entity direct, float base)
    {
        return deal(target, direct, base) >= 0;
    }

    /**
     * The health the creature lost, or -1 when the hurt didn't land: Scoured, or refused by a creative player, a fresh hurt's grace or a shield.
     */
    private float deal(LivingEntity target, Entity direct, float base)
    {
        if (!tempering.harms())
            return -1;
        float before = target.getHealth();
        boolean[] landed = new boolean[1];
        // An armor rune answering this very hit lands inside it, and must leave it still marked as a rune's own when it returns
        boolean outer = landing;
        landing = true;
        // The cooldown the blow left, kept so a hurt the creature refuses leaves it as it was
        boolean followsBlow = target == followed;
        int armed = target.damageCooldownTime;
        try
        {
            if (followsBlow)
                target.damageCooldownTime = 0;
            Runnable hit = () -> landed[0] = target.hurtServer(level, level.damageSources().indirectMagic(direct, caster), colour.damage(base) * tempering.strength());
            // What a weapon or armor rune deals, however late it lands, sets off no gear in turn, so two runed players never trade answers
            if (carrier != null && RuneHolders.carrierOf(carrier) != null && RuneHolders.carrierOf(carrier) != RuneCarrier.STAFF)
                GearRunes.quietly(hit);
            else
                hit.run();
        }
        finally
        {
            landing = outer;
        }
        if (!landed[0])
        {
            if (followsBlow)
                target.damageCooldownTime = armed;
            return -1;
        }
        float lost = Math.max(0, before - target.getHealth());
        drank(lost);
        return lost;
    }

    /**
     * Charge and food drawn from harm the rune did, however it did it.
     */
    public void drank(float lost)
    {
        if (lost <= 0)
            return;
        if (tempering.wrung() > 0)
            pourBack(Math.round(lost * tempering.wrung()));
        if (colour.feed() > 0 && element() == Glyph.SUFFERING)
            feed(lost * colour.feed());
    }

    public void ignite(LivingEntity target, float seconds)
    {
        if (tempering.harms())
            target.igniteForSeconds(colour.burnSeconds(tempering.seconds(seconds)) * tempering.strength());
    }

    /**
     * Lays a harmful effect on the creature for a time its tempers stretch, unless the rune is Scoured.
     */
    public void afflict(LivingEntity target, MobEffectInstance effect)
    {
        if (tempering.harms())
            target.addEffect(effect, caster);
    }

    /**
     * Holds the creature with Stillness for a while, or slows it briefly when it is a boss.
     */
    public void hold(LivingEntity target, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect, int ticks)
    {
        if (boss(target))
            afflict(target, new MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, RuneBalance.BOSS_SLOW_TICKS, 1));
        else
            afflict(target, new MobEffectInstance(effect, colour.holdTicks(tempering.ticks(ticks)), 0));
    }

    /**
     * Folds the creature out of step for a while, or slows it briefly when it is a boss.
     */
    public void fold(LivingEntity target, int ticks)
    {
        if (boss(target))
            afflict(target, new MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, RuneBalance.BOSS_SLOW_TICKS, 1));
        else
            afflict(target, new MobEffectInstance(RuneContent.FOLDED, colour.foldTicks(tempering.ticks(ticks)), 0));
    }

    /**
     * Strips every effect the creature carries. On a greed blade the wielder takes a share of what was stripped for the rest of its time.
     */
    public void strip(LivingEntity target)
    {
        var stripped = new ArrayList<>(target.getActiveEffects());
        if (stripped.isEmpty())
            return;
        target.removeAllEffects();
        if (colour.seize() <= 0 || !(caster instanceof Player) || caster == target)
            return;
        for (var effect : stripped)
        {
            if (effect.isInfiniteDuration() || effect.getEffect().value().getCategory() != MobEffectCategory.BENEFICIAL)
                continue;
            int ticks = Math.round(effect.getDuration() * colour.seize());
            if (ticks > 0)
                caster.addEffect(new MobEffectInstance(effect.getEffect(), ticks, effect.getAmplifier()));
        }
    }

    /**
     * What a Scoured rune does instead of harm: puts out fire and takes away every harmful effect.
     */
    public void cleanse(LivingEntity target)
    {
        target.clearFire();
        for (var effect : new ArrayList<>(target.getActiveEffects()))
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                target.removeEffect(effect.getEffect());
    }

    public void heal(LivingEntity target, float base)
    {
        target.heal(base * colour.strength() * tempering.strength());
    }

    public void bless(LivingEntity target, MobEffectInstance effect)
    {
        target.addEffect(effect, caster);
    }

    /**
     * Pulls the creature toward a point, folding the space between rather than carrying it there. Bosses resist it.
     */
    public void pull(LivingEntity target, Vec3 toward, double strength)
    {
        if (boss(target))
            return;
        var offset = toward.subtract(target.getBoundingBox().getCenter());
        double distance = offset.length();
        if (distance < 0.3)
            return;
        double pull = Math.min(distance, strength * colour.fold() * tempering.strength());
        var motion = offset.scale(pull / distance * 0.5);
        target.setDeltaMovement(target.getDeltaMovement().scale(0.3).add(motion.x, Math.max(motion.y, 0.1), motion.z));
        target.needsSync = true;
    }

    public void push(LivingEntity target, Vec3 heading, double strength)
    {
        if (!tempering.harms() || heading.lengthSqr() < 1.0E-6)
            return;
        var flat = new Vec3(heading.x, 0, heading.z);
        if (flat.lengthSqr() < 1.0E-6)
            return;
        var push = flat.normalize().scale(strength * colour.strength() * tempering.strength());
        target.push(push.x, 0.2, push.z);
        target.needsSync = true;
    }

    /**
     * Pours charge back into the carrier it answered from, of its own element, never past what it holds.
     */
    public void pourBack(int amount)
    {
        if (amount <= 0 || carrier == null || carrier.isEmpty() || !RuneHolders.holdsCharge(element()) || RuneHolders.element(carrier) != element())
            return;
        // Charge left above a lowered capacity is spent down, never cut off by a refund
        int held = RuneHolders.charge(carrier);
        if (held < RuneHolders.capacity(carrier))
            RuneHolders.setCharge(carrier, element(), held + amount);
    }

    /**
     * Feeds the caster, when they are a player, from what the rune took.
     */
    public void feed(float food)
    {
        if (food <= 0 || !(caster instanceof ServerPlayer player))
            return;
        var data = player.getFoodData();
        // Whole points fill hunger and what is left over tops up saturation, which a rounded-up point would otherwise take back
        int eaten = Math.min((int) food, 20 - data.getFoodLevel());
        data.setFoodLevel(data.getFoodLevel() + eaten);
        data.setSaturation(Math.min(data.getFoodLevel(), data.getSaturationLevel() + (food - eaten) * 0.5F));
    }

    public static boolean boss(LivingEntity entity)
    {
        return entity.getType().builtInRegistryHolder().is(VoidHeartTags.MOBS_BOSSES);
    }

    public static boolean voidCreature(LivingEntity entity)
    {
        return entity.getType().builtInRegistryHolder().is(VoidHeartTags.MOBS);
    }
}
