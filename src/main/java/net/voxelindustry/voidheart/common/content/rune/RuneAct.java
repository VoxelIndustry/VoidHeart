package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.UUID;
import java.util.function.IntConsumer;

/**
 * One rune acting: what it is, who let it go and from what, how its weapon's sin colours it and how its tempers change it. Everything a rune does to a creature
 * goes through here, so Scoured, Clear, Wrung, Deep and the sins are honoured the same way by every form.
 *
 * @param caster  who let it go, or null once they are gone
 * @param carrier the staff, weapon, armor piece or Rune Mount it answered from, which Wrung and Suffering pour charge back into, all but a Rune Mount
 * @param owner   who a rune laid in the world, or a creature's Graven Mark, belongs to, standing in for or beside the caster when judging allies
 * @param refill  where charge poured back goes when it answered from no item
 * @param forGear whether gear let it go in answer, judged once when it is let go, so a ward a weapon left keeps striking as a weapon's even once the
 *                weapon is gone
 */
public record RuneAct(ServerLevel level, RuneEffects.Cast cast, @Nullable LivingEntity caster, @Nullable ItemStack carrier, RuneColour colour,
                      RuneTempering tempering, @Nullable UUID owner, @Nullable IntConsumer refill, boolean forGear)
{
    /** Set while a rune's own damage lands, so the sin of the weapon in hand neither raises it again nor learns from it twice. */
    private static boolean landing;
    /** The element of the rune whose hurt is landing now, for those who tell one harm from another. */
    private static @Nullable Glyph landingElement;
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
        return new RuneAct(level, cast, caster, carrier, colour, RuneTempering.of(cast, VoidGrafts.isVoid(level.dimension())), null, null,
                answersForGear(caster, carrier, null));
    }

    /**
     * A Graven Mark answering from a creature's hide: the creature lets it go, as gear does, and judges allies and foes as its maker would.
     */
    public static RuneAct graven(ServerLevel level, RuneEffects.Cast cast, LivingEntity creature, UUID maker)
    {
        return new RuneAct(level, cast, creature, null, RuneColour.PLAIN, RuneTempering.of(cast, VoidGrafts.isVoid(level.dimension())), maker, null, true);
    }

    /**
     * An armor piece answering from the tamed creature wearing it: the creature lets it go, as gear does, the piece takes back what Wrung and Suffering pour,
     * and allies and foes are judged as its owner would.
     */
    public static RuneAct worn(ServerLevel level, RuneEffects.Cast cast, LivingEntity creature, ItemStack piece, UUID owner)
    {
        return new RuneAct(level, cast, creature, piece, RuneColour.PLAIN, RuneTempering.of(cast, VoidGrafts.isVoid(level.dimension())), owner, null, true);
    }

    /**
     * A rune laid in the world, acting with no caster at hand for the one who laid it.
     */
    public static RuneAct laid(ServerLevel level, RuneEffects.Cast cast, UUID owner, IntConsumer refill)
    {
        return new RuneAct(level, cast, null, null, RuneColour.PLAIN, RuneTempering.of(cast, VoidGrafts.isVoid(level.dimension())), owner, refill, false);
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

    /**
     * The element of the rune whose hurt is landing now, or null outside one.
     */
    public static @Nullable Glyph landingElement()
    {
        return landing ? landingElement : null;
    }

    // Who it reaches

    /**
     * Whether the creature stands with the caster, or with whoever laid the rune: themselves, their covenant and the pets of either.
     */
    public boolean allied(LivingEntity entity)
    {
        if (entity == caster)
            return true;
        if (caster != null && RuneAllies.allied(level, caster.getUUID(), entity))
            return true;
        return owner != null && RuneAllies.allied(level, owner, entity);
    }

    /**
     * Whether the creature is the caster's foe: anything hostile, or a mob hunting them.
     */
    public boolean foe(LivingEntity entity)
    {
        return entity != caster && entity.isAlive() && !entity.isSpectator() && !allied(entity)
                && (entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() != null && huntsUser(mob.getTarget()));
    }

    private boolean huntsUser(LivingEntity hunted)
    {
        return hunted == caster || owner != null && owner.equals(hunted.getUUID());
    }

    /**
     * Whether a creature this rune comes upon is one it acts on, by {@link RuneEffects#reaches}.
     */
    public boolean reaches(LivingEntity entity)
    {
        if (!entity.isAlive() || entity.isSpectator())
            return false;
        // Harm never reaches a player the caster may not harm, with PvP off or on a team sparing its own
        if (tempering.harms() && !cast.gives() && entity instanceof Player struck && !mayHarm(struck))
            return false;
        return RuneEffects.reaches(cast, tempering.spares(), entity == caster, entity != caster && allied(entity));
    }

    /**
     * Whether the rune's user may harm this player: the caster by the game's own rule, and for a rune laid in the world its owner, or with the owner away
     * whether the world allows players to harm each other at all.
     */
    private boolean mayHarm(Player struck)
    {
        if (caster instanceof Player by)
            return by == struck || by.canHarmPlayer(struck);
        return owner == null || RuneAllies.mayHarm(level, owner, struck);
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
        var outerElement = landingElement;
        landing = true;
        landingElement = cast.element();
        // The cooldown the blow left, kept so a hurt the creature refuses leaves it as it was
        boolean followsBlow = target == followed;
        int armed = target.damageCooldownTime;
        try
        {
            if (followsBlow)
                target.damageCooldownTime = 0;
            float scale = answersForGear() ? 1 : RuneBalance.CAST_DAMAGE_SCALE;
            Runnable hit = () -> landed[0] = target.hurtServer(level, level.damageSources().indirectMagic(direct, caster), RuneOutcome.damage(colour, tempering, base) * scale);
            // What a weapon or armor rune or a Graven Mark deals, however late it lands, sets off no gear in turn, so two runed players never trade answers
            if (answersForGear())
                GearRunes.quietly(hit);
            else
                hit.run();
        }
        finally
        {
            landing = outer;
            landingElement = outerElement;
        }
        if (!landed[0])
        {
            if (followsBlow)
                target.damageCooldownTime = armed;
            return -1;
        }
        // A rune names its foe as a blow does, so the caster's creatures come to their aid
        if (caster != null && target != caster)
            caster.setLastHurtMob(target);
        float lost = Math.max(0, before - target.getHealth());
        drank(lost);
        // Teeth leave every wound open
        if (lost > 0 && tempering.bites() && target.isAlive())
            target.addEffect(new MobEffectInstance(RuneContent.BLEEDING, tempering.ticks(RuneBalance.BLEED_TICKS), 0), caster);
        // Verdant roots whatever it harms a moment, as Rooting Oil does, never again until a while after it is let go
        if (lost > 0 && cast.tempers().contains(Glyph.VERDANT) && target.isAlive())
            net.voxelindustry.voidheart.common.content.oil.OilCoating.root(target, RuneBalance.VERDANT_ROOT_TICKS);
        return lost;
    }

    /**
     * Whether gear let this rune go in answer: a weapon's or armor's rune, a Wound mount on the Void Armor, or a Graven Mark, which answers from the body with
     * no item to carry it. A Cast mount is let go by hand, as a staff is.
     */
    private boolean answersForGear()
    {
        return forGear;
    }

    private static boolean answersForGear(@Nullable LivingEntity caster, @Nullable ItemStack carrier, @Nullable UUID owner)
    {
        if (caster == null || owner != null)
            return false;
        if (carrier == null)
            return true;
        var kind = RuneHolders.carrierOf(carrier);
        if (kind == RuneCarrier.VOID_ARMOR)
        {
            var rune = RuneHolders.rune(carrier);
            return rune != null && rune.single(GlyphRole.TRIGGER).orElse(null) == Glyph.WOUND;
        }
        // An addon's carrier answers at the base too: what sets it off is its addon's, and may come as often as a blow
        return kind == RuneCarrier.WEAPON || kind == RuneCarrier.ARMOR || kind != null && kind.kind() == null;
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
        if (colour.feed() > 0 && element().ley() == Glyph.SUFFERING)
            feed(lost * colour.feed());
    }

    /**
     * What Hunger keeps of the harm it did: its user's flesh knits from it, or a rune laid in the world, with no user at hand, drinks it back as charge.
     */
    public void devoured(float lost)
    {
        if (lost <= 0)
            return;
        if (caster != null && caster.isAlive())
            caster.heal(colour.heal(lost * RuneBalance.HUNGER_MEND));
        else
            pourBack(Math.round(lost * RuneBalance.HUNGER_DRINK));
    }

    public void ignite(LivingEntity target, float seconds)
    {
        if (!tempering.harms())
            return;
        target.igniteForSeconds(RuneOutcome.burnSeconds(colour, tempering, seconds));
        // A toothed burn is a wound too
        if (tempering.bites() && target.isAlive())
            target.addEffect(new MobEffectInstance(RuneContent.BLEEDING, tempering.ticks(RuneBalance.BLEED_TICKS), 0), caster);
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
            afflict(target, new MobEffectInstance(effect, RuneOutcome.holdTicks(colour, tempering, ticks), 0));
    }

    /**
     * Folds the creature out of step for a while, or slows it briefly when it is a boss.
     */
    public void fold(LivingEntity target, int ticks)
    {
        if (boss(target))
            afflict(target, new MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, RuneBalance.BOSS_SLOW_TICKS, 1));
        else
            afflict(target, new MobEffectInstance(RuneContent.FOLDED, RuneOutcome.foldTicks(colour, tempering, ticks), 0));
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
     * What a Scoured rune does instead of harm: puts out fire, takes away every harmful effect and, on a player, slows the taint rising in them for a while.
     */
    public void cleanse(LivingEntity target)
    {
        target.clearFire();
        if (target instanceof ServerPlayer player)
            ScouredTaint.slow(player, tempering.ticks(RuneBalance.SCOUR_TAINT_TICKS));
        for (var effect : new ArrayList<>(target.getActiveEffects()))
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
                target.removeEffect(effect.getEffect());
    }

    public void heal(LivingEntity target, float base)
    {
        target.heal(RuneOutcome.heal(colour, tempering, base));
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
        pull(target, toward, strength, false);
    }

    /**
     * Pulls the creature as {@link #pull(LivingEntity, Vec3, double)} does.
     *
     * @param holdIn whether what the creature keeps of its motion loses any part carrying it away from the point, as a Gullet's throat swallows
     */
    public void pull(LivingEntity target, Vec3 toward, double strength, boolean holdIn)
    {
        if (boss(target))
            return;
        var offset = toward.subtract(target.getBoundingBox().getCenter());
        double distance = offset.length();
        if (distance < 0.3)
            return;
        double pull = Math.min(distance, RuneOutcome.pull(colour, tempering, strength));
        var motion = offset.scale(pull / distance * 0.5);
        var kept = target.getDeltaMovement().scale(0.3);
        double inward = kept.dot(offset) / distance;
        if (holdIn && inward < 0)
            kept = kept.subtract(offset.scale(inward / distance));
        target.setDeltaMovement(kept.add(motion.x, Math.max(motion.y, 0.1), motion.z));
        target.needsSync = true;
    }

    public void push(LivingEntity target, Vec3 heading, double strength)
    {
        if (!tempering.harms() || heading.lengthSqr() < 1.0E-6)
            return;
        var flat = new Vec3(heading.x, 0, heading.z);
        if (flat.lengthSqr() < 1.0E-6)
            return;
        var push = flat.normalize().scale(RuneOutcome.push(colour, tempering, strength));
        target.push(push.x, 0.2, push.z);
        target.needsSync = true;
    }

    /**
     * Pours charge back into the carrier it answered from, of its own element, never past what it holds.
     */
    public void pourBack(int amount)
    {
        if (amount <= 0 || !RuneHolders.holdsCharge(element()))
            return;
        if (carrier == null && refill != null)
        {
            refill.accept(amount);
            return;
        }
        if (carrier == null || carrier.isEmpty() || RuneHolders.element(carrier) != element())
            return;
        // A Rune Mount or Assault Staff is paid from the frame's battery, which charges only on its base, so what a mounted rune drinks back goes nowhere
        if (RuneHolders.carrierOf(carrier) == RuneCarrier.VOID_ARMOR || RuneHolders.carrierOf(carrier) == RuneCarrier.ASSAULT_STAFF)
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

    /**
     * The game's effect for a status an outcome names.
     */
    public static Holder<MobEffect> effect(RuneOutcome.Status status)
    {
        return switch (status)
        {
            case BLEEDING -> RuneContent.BLEEDING;
            case STILLED -> RuneContent.STILLED;
            case PINNED -> RuneContent.PINNED;
            case RADIANT -> VoidHeartEffects.RADIANT;
            case SLOWNESS -> MobEffects.SLOWNESS;
            case HUNGER -> MobEffects.HUNGER;
            case ABSORPTION -> MobEffects.ABSORPTION;
            case REGENERATION -> MobEffects.REGENERATION;
            case SPEED -> MobEffects.SPEED;
            case HASTE -> MobEffects.HASTE;
        };
    }

    public static boolean boss(LivingEntity entity)
    {
        return entity.getType().builtInRegistryHolder().is(VoidHeartTags.RUNE_BOSSES);
    }

    public static boolean voidCreature(LivingEntity entity)
    {
        return entity.getType().builtInRegistryHolder().is(VoidHeartTags.MOBS);
    }
}
