package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.blight.ChargedSwings;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.content.rune.mark.MarkRules;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The game side of weapon and armor runes. A weapon's rune answers on Strike, a charged hit or a full draw landing, or on Kill, leaping from the slain to the
 * next foe; Glut, Kill's profane double, answers the same way and grows stronger with each kill of a spree. An armor piece's answers on Wound when its
 * wearer is hurt by a creature, on Brink when they drop below a third of their health, or on Fall when a landing hurts them. Each answer is paid from the item's own charge; a spent rune is dark and waits, and one
 * heavier than its holder bears doesn't answer them. Every form answers: a Touch lands on the foe, a Bolt, Beam or Chain goes to it, and a Burst or Ward
 * spreads where the blow fell or around the wearer. An Offering answers the ally most in need instead of a foe. A player's Graven Marks answer Wound, Brink
 * and Fall beside their armor, paid in hunger, and Heartbreak as a broken second heart bursts back.
 * <p>
 * The rune acts after the hit has landed, so it stacks with the weapon's sin and oil, each through its own hook. A Void Armor's Wound mounts answer the same
 * blows, through {@link FrameRunes}, and armor a tamed creature wears answers its own, through {@link PetArmorRunes}.
 */
public final class GearRunes
{
    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Ticks between telling a holder their gear's rune is too heavy for them. */
    private static final int FOREIGN_NOTICE_TICKS = 60;

    /** When each player's armor pieces may answer again, by slot, and the tick their last Strike answered, so a sweep answers once. */
    private static final Map<UUID, Wearer> WEARERS = new HashMap<>();
    /** Arrows whose Strike already answered on a creature, so one that pierces or glances on into a block doesn't answer a second time there. */
    private static final Set<AbstractArrow> STRUCK_ARROWS = Collections.newSetFromMap(new WeakHashMap<>());

    /** Set while a rune acts, so its own hurt never answers another rune. */
    private static boolean acting;

    private GearRunes()
    {
    }

    private static final class Wearer
    {
        final long[] readyAt = new long[ARMOR_SLOTS.length];
        /** When each Graven Mark may answer again, oldest mark first. */
        final long[] markReadyAt = new long[MarkRules.MOST];
        long lastStrike = Long.MIN_VALUE;
        /** The tick of the wielder's last kill and how many came in a row before it, each within a Glut spree's window of the one before. */
        long lastKill = Long.MIN_VALUE;
        int  spree;
        /** When the holder was last told a rune is too heavy for them, so every blow and landing doesn't repeat it. */
        long toldForeign = -FOREIGN_NOTICE_TICKS;
        /**
         * The wearer's health as each hit being dealt began, since the damage the hit reports is counted before armor and absorption. Kept by hit, so a hurt
         * dealt while another is under way doesn't take its place, and forgotten each tick in case a hit never finished.
         */
        final Map<DamageSource, Float> healthBefore = new IdentityHashMap<>();
        long healthTick = Long.MIN_VALUE;
    }

    public static void register()
    {
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(GearRunes::beforeDamage);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(GearRunes::onDamage);
        ServerLivingEntityEvents.AFTER_DEATH.register(GearRunes::onDeath);
        ServerPlayerEvents.LEAVE.register(player -> WEARERS.remove(player.getUUID()));
        ServerPlayerEvents.LEAVE.register(SinRunes::onLeave);
        ServerPlayerEvents.LEAVE.register(FrameRunes::onLeave);
        SecondHeart.BROKEN.register(GearRunes::heartbreak);
        ServerTickEvents.END_SERVER_TICK.register(SinRunes::tickServer);
    }

    private static Wearer wearer(ServerPlayer player)
    {
        return WEARERS.computeIfAbsent(player.getUUID(), uuid -> new Wearer());
    }

    private static boolean beforeDamage(LivingEntity entity, DamageSource source, float amount)
    {
        if (entity instanceof ServerPlayer player)
        {
            var state = wearer(player);
            long now = player.level().getGameTime();
            if (state.healthTick != now)
            {
                state.healthBefore.clear();
                state.healthTick = now;
            }
            state.healthBefore.put(source, player.getHealth());
        }
        return true;
    }

    private static void onDamage(LivingEntity entity, DamageSource source, float baseDamage, float damage, boolean blocked)
    {
        if (blocked || damage <= 0 || !(entity.level() instanceof ServerLevel level))
            return;
        // Any hurt taken breaks a pride streak, a rune's own answer included, though that answers no gear in turn
        if (entity instanceof ServerPlayer hurt && !hurt.isSpectator())
            SinRunes.onHurt(hurt);
        if (acting)
            return;
        // The health this hit left, read before a Strike's answer can take more, so Brink judges the hit alone
        float after = entity.getHealth();
        if (source.getEntity() instanceof ServerPlayer striker && striker != entity && !source.is(DamageTypes.INDIRECT_MAGIC))
            strike(level, striker, entity, source);
        if (entity instanceof ServerPlayer wearer && !wearer.isSpectator())
            armor(level, wearer, source, damage, after);
    }

    private static void onDeath(LivingEntity entity, DamageSource source)
    {
        if (acting || !(entity.level() instanceof ServerLevel level) || !(source.getEntity() instanceof ServerPlayer killer) || killer == entity)
            return;
        if (source.is(DamageTypes.INDIRECT_MAGIC))
            return;
        // A killing blow never reaches AFTER_DAMAGE, so a Strike landing it is answered here
        strike(level, killer, entity, source);
        var weapon = weaponOf(killer, source);
        float glut = spree(level, killer);
        if (weapon == null)
            return;
        boolean glutton = answersOn(weapon, Glyph.GLUT);
        if (!glutton && !answersOn(weapon, Glyph.KILL))
            return;
        var rune = RuneHolders.rune(weapon);
        var cast = RuneEffects.resolve(rune, RuneCarrier.WEAPON);
        var center = entity.getBoundingBox().getCenter();
        // It leaps from the slain to the next foe, or for an Offering to the ally most in need; a Burst or Ward spreads where the slain fell
        var next = cast.gives() ? offeringAlly(level, killer, cast, center, entity.position()) : nearestFoe(level, killer, center, RuneBalance.LEAP_REACH, entity);
        // An Offering never gives to its user, so with no ally around it has no one to answer
        if (next == null && (!cast.spreads() || cast.gives()))
            return;
        var answer = SinRunes.prepare(killer, weapon, rune, cast);
        if (answer == null || !payWeapon(killer, weapon, rune, answer))
            return;
        var heading = next == null ? killer.getLookAngle() : next.getBoundingBox().getCenter().subtract(center);
        SinRunes.answering(killer, answer);
        var colour = glutton ? answer.colour().strengthened(glut) : answer.colour();
        release(level, killer, weapon, cast, colour, new RuneCasting.Aim(center, entity, next, cast.form().delivery() == FormDelivery.WARD ? entity.position() : center, heading));
        SinRunes.answered(killer, answer, cast.gives() ? null : next);
    }

    /**
     * Counts a kill toward the killer's spree and returns how much stronger a Glut rune answers it: a kill within the spree's window of the last adds to it, a
     * later one starts a new spree.
     */
    private static float spree(ServerLevel level, ServerPlayer killer)
    {
        var wearer = wearer(killer);
        long now = level.getGameTime();
        wearer.spree = now - wearer.lastKill <= RuneBalance.GLUT_SPREE_TICKS ? wearer.spree + 1 : 1;
        wearer.lastKill = now;
        return RuneBalance.glutStrength(wearer.spree);
    }

    private static void strike(ServerLevel level, ServerPlayer striker, LivingEntity target, DamageSource source)
    {
        var weapon = weaponOf(striker, source);
        if (weapon == null || !answersOn(weapon, Glyph.STRIKE))
            return;
        if (source.getDirectEntity() instanceof AbstractArrow arrow)
        {
            if (!GearTriggers.shotStrikes(weapon.getItem() instanceof BowItem, arrow.isCritArrow()))
                return;
        }
        else if (!ChargedSwings.isCharged(striker))
            return;
        var wearer = wearer(striker);
        long now = level.getGameTime();
        if (wearer.lastStrike == now)
            return;
        var rune = RuneHolders.rune(weapon);
        var cast = RuneEffects.resolve(rune, RuneCarrier.WEAPON);
        var struck = target.getBoundingBox().getCenter();
        var self = striker.getBoundingBox().getCenter();

        RuneCasting.Aim aim;
        @Nullable LivingEntity answered;
        if (cast.gives())
        {
            // An Offering gives what the blow took to the ally most in need, or spreads around the striker
            var ally = offeringAlly(level, striker, cast, self, striker.position());
            if (ally == null)
                return;
            aim = new RuneCasting.Aim(self, striker, ally, cast.form().delivery() == FormDelivery.WARD ? striker.position() : self, striker.getLookAngle());
            answered = null;
        }
        else if (cast.flies())
        {
            // The bolt passes through what was struck and flies on to the next foe, or lands on the struck one when there is none
            var next = nearestFoe(level, striker, struck, RuneBalance.LEAP_REACH, target);
            if (next == null && !target.isAlive())
                return;
            aim = next == null ? null : new RuneCasting.Aim(struck, target, next, struck, next.getBoundingBox().getCenter().subtract(struck));
            answered = next == null ? target : next;
            if (aim == null)
            {
                var answer = SinRunes.prepare(striker, weapon, rune, cast);
                if (answer == null || !payWeapon(striker, weapon, rune, answer))
                    return;
                wearer.lastStrike = now;
                if (source.getDirectEntity() instanceof AbstractArrow arrow)
                    STRUCK_ARROWS.add(arrow);
                SinRunes.answering(striker, answer);
                // The bolt follows the blow in, so the damage it lands ignores the cooldown that blow left
                RuneAct.followingBlow(target, () -> landNow(level, striker, weapon, cast, answer.colour(), target, struck.subtract(self)));
                SinRunes.answered(striker, answer, target);
                return;
            }
        }
        else
        {
            // A blow that slew leaves nothing for a Touch to land on or a Chain to start from
            if (!target.isAlive() && (cast.form().delivery() == FormDelivery.TOUCH || cast.form().delivery() == FormDelivery.CHAIN))
                return;
            aim = new RuneCasting.Aim(striker.getEyePosition(), striker, target, cast.form().delivery() == FormDelivery.WARD ? target.position() : struck, struck.subtract(self));
            answered = target;
        }
        var answer = SinRunes.prepare(striker, weapon, rune, cast);
        if (answer == null || !payWeapon(striker, weapon, rune, answer))
            return;
        wearer.lastStrike = now;
        if (source.getDirectEntity() instanceof AbstractArrow arrow)
            STRUCK_ARROWS.add(arrow);
        SinRunes.answering(striker, answer);
        // What lands on the struck follows the blow in, so the damage it lands there ignores the cooldown that blow left
        RuneAct.followingBlow(target, () -> release(level, striker, weapon, cast, answer.colour(), aim));
        SinRunes.answered(striker, answer, answered);
    }

    private static void armor(ServerLevel level, ServerPlayer wearer, DamageSource source, float damage, float after)
    {
        boolean fall = source.is(DamageTypeTags.IS_FALL);
        var attacker = source.getEntity() instanceof LivingEntity living && living != wearer && living.isAlive() ? living : null;
        var state = wearer(wearer);
        var recorded = state.healthBefore.remove(source);
        float before = recorded == null ? after + damage : recorded;
        boolean brink = GearTriggers.crossesBrink(before, after, wearer.getMaxHealth());
        long now = level.getGameTime();
        for (int i = 0; i < ARMOR_SLOTS.length; i++)
        {
            var piece = wearer.getItemBySlot(ARMOR_SLOTS[i]);
            if (RuneHolders.carrierOf(piece) != RuneCarrier.ARMOR || ChthonianContent.wornOut(piece) || !GearTriggers.rested(now, state.readyAt[i]))
                continue;
            var rune = RuneHolders.rune(piece);
            if (rune == null)
                continue;
            var rest = answerHurt(level, wearer, piece, rune, RuneCarrier.ARMOR, fall, false, brink, attacker, () -> pay(wearer, piece, rune));
            if (rest > 0)
                state.readyAt[i] = now + rest;
        }
        if (!fall && attacker != null)
            FrameRunes.wound(level, wearer, attacker);
        // Graven Marks answer the same blow as the armor does, each paid in the body
        var marks = GravenMarks.marks(wearer);
        for (int i = 0; i < marks.size() && i < state.markReadyAt.length; i++)
        {
            if (!GearTriggers.rested(now, state.markReadyAt[i]))
                continue;
            var mark = marks.get(i);
            var rest = answerHurt(level, wearer, null, mark, RuneCarrier.BODY, fall, false, brink, attacker, () -> GravenMarks.pay(wearer, mark));
            if (rest > 0)
                state.markReadyAt[i] = now + rest;
        }
    }

    /**
     * Lets an armor piece's rune or a Graven Mark answer a hurt or a landing as its trigger asks: Wound a creature's hit, Brink a drop below the brink, Fall
     * a landing from high enough.
     *
     * @param fall    whether the hurt was a fall's, which no Wound answers
     * @param landing whether this is a landing from high enough, which Fall answers
     * @return the ticks it rests now that it answered, or 0 when it didn't
     */
    private static int answerHurt(ServerLevel level, ServerPlayer wearer, @Nullable ItemStack piece, Rune rune, RuneCarrier carrier, boolean fall,
                                  boolean landing, boolean brink, @Nullable LivingEntity attacker, BooleanSupplier price)
    {
        var trigger = rune.single(GlyphRole.TRIGGER).orElse(null);
        var cast = RuneEffects.resolve(rune, carrier);
        if (cast == null || trigger == null)
            return 0;
        boolean answered = switch (trigger.kind())
        {
            case WOUND -> !fall && attacker != null && answerFoe(level, wearer, piece, cast, attacker, price);
            case BRINK -> brink && answerFoe(level, wearer, piece, cast,
                    attacker != null ? attacker : nearestFoe(level, wearer, wearer.getBoundingBox().getCenter(), RuneBalance.LEAP_REACH, null), price);
            case FALL -> landing && answerFall(level, wearer, piece, cast, price);
            case null, default -> false;
        };
        if (!answered)
            return 0;
        // A Searing rune lets go all at once and rests the longer for it
        return rune.has(Glyph.SEARING) ? Math.round(GearTriggers.rest(trigger) * RuneBalance.SEARING_REST) : GearTriggers.rest(trigger);
    }

    /**
     * A wearer landed: every Fall rune on their armor and in their body answers a landing from high enough, whether it hurt them or not. Called from a mixin
     * on the player's fall damage, before any hurt is dealt.
     */
    public static void landed(ServerPlayer wearer, double fallDistance)
    {
        if (acting || wearer.isSpectator() || !GearTriggers.landsHard(fallDistance) || !(wearer.level() instanceof ServerLevel level))
            return;
        var state = wearer(wearer);
        long now = level.getGameTime();
        for (int i = 0; i < ARMOR_SLOTS.length; i++)
        {
            var piece = wearer.getItemBySlot(ARMOR_SLOTS[i]);
            if (RuneHolders.carrierOf(piece) != RuneCarrier.ARMOR || ChthonianContent.wornOut(piece) || !GearTriggers.rested(now, state.readyAt[i]))
                continue;
            var rune = RuneHolders.rune(piece);
            if (rune == null)
                continue;
            var rest = answerHurt(level, wearer, piece, rune, RuneCarrier.ARMOR, true, true, false, null, () -> pay(wearer, piece, rune));
            if (rest > 0)
                state.readyAt[i] = now + rest;
        }
        var marks = GravenMarks.marks(wearer);
        for (int i = 0; i < marks.size() && i < state.markReadyAt.length; i++)
        {
            if (!GearTriggers.rested(now, state.markReadyAt[i]))
                continue;
            var mark = marks.get(i);
            var rest = answerHurt(level, wearer, null, mark, RuneCarrier.BODY, true, true, false, null, () -> GravenMarks.pay(wearer, mark));
            if (rest > 0)
                state.markReadyAt[i] = now + rest;
        }
    }

    /**
     * An arrow from a bow or crossbow carrying a Strike rune came down on a block: the rune answers there as it would have on a creature struck. A Burst or
     * Ward spreads where it landed, the other forms go to the nearest foe around it, and an Offering to the ally most in need near the shooter.
     */
    public static void arrowLanded(AbstractArrow arrow, Vec3 at)
    {
        if (acting || !(arrow.level() instanceof ServerLevel level) || !(arrow.getOwner() instanceof ServerPlayer shooter) || STRUCK_ARROWS.contains(arrow))
            return;
        var origin = arrow.getPickupItemStackOrigin();
        var weapon = RuneHolders.carrierOf(origin) == RuneCarrier.WEAPON ? origin : inHand(shooter, arrow.getWeaponItem());
        if (weapon == null || !answersOn(weapon, Glyph.STRIKE))
            return;
        if (!GearTriggers.shotStrikes(weapon.getItem() instanceof BowItem, arrow.isCritArrow()))
            return;
        var wearer = wearer(shooter);
        long now = level.getGameTime();
        if (wearer.lastStrike == now)
            return;
        var rune = RuneHolders.rune(weapon);
        var cast = RuneEffects.resolve(rune, RuneCarrier.WEAPON);
        var self = shooter.getBoundingBox().getCenter();
        RuneCasting.Aim aim;
        @Nullable LivingEntity answered;
        if (cast.gives())
        {
            var ally = offeringAlly(level, shooter, cast, self, shooter.position());
            if (ally == null)
                return;
            aim = new RuneCasting.Aim(self, shooter, ally, cast.form().delivery() == FormDelivery.WARD ? shooter.position() : self, shooter.getLookAngle());
            answered = null;
        }
        else if (cast.spreads())
        {
            aim = new RuneCasting.Aim(at, null, null, at, arrow.getDeltaMovement());
            answered = null;
        }
        else
        {
            double reach = cast.form().delivery() == FormDelivery.TOUCH ? RuneBalance.TOUCH_REACH + 1 : RuneBalance.LEAP_REACH;
            var foe = nearestFoe(level, shooter, at, reach, null);
            if (foe == null)
                return;
            // It leaves the arrow, so a Bolt starts from where the arrow came down, wherever the shooter stands by now
            aim = new RuneCasting.Aim(at, arrow, foe, at, foe.getBoundingBox().getCenter().subtract(at));
            answered = foe;
        }
        var answer = SinRunes.prepare(shooter, weapon, rune, cast);
        if (answer == null || !payWeapon(shooter, weapon, rune, answer))
            return;
        wearer.lastStrike = now;
        SinRunes.answering(shooter, answer);
        release(level, shooter, weapon, cast, answer.colour(), aim);
        SinRunes.answered(shooter, answer, answered);
    }

    /**
     * When a second heart breaks, every Heartbreak mark answers as the body comes back: at the nearest foe, around the player, or for an Offering at the ally
     * most in need.
     */
    private static void heartbreak(ServerPlayer player)
    {
        if (acting || !(player.level() instanceof ServerLevel level) || player.isSpectator())
            return;
        var center = player.getBoundingBox().getCenter();
        for (var mark : GravenMarks.marks(player))
        {
            var cast = RuneEffects.resolve(mark, RuneCarrier.BODY);
            if (cast == null || mark.single(GlyphRole.TRIGGER).orElse(null) != Glyph.HEARTBREAK)
                continue;
            answerFoe(level, player, null, cast, nearestFoe(level, player, center, RuneBalance.LEAP_REACH, null), () -> GravenMarks.pay(player, mark));
        }
    }

    /**
     * Answers a foe for the wearer: a Touch lands on it only when it stands within reach, a Bolt, Beam or Chain goes to it from the wearer, and a Burst or Ward
     * spreads around the wearer. An Offering answers the ally most in need instead, never the wearer. The price is taken from whatever carries the rune (an
     * armor piece's charge, a frame's battery, a mark's hunger) only once it is sure to answer.
     */
    static boolean answerFoe(ServerLevel level, ServerPlayer wearer, @Nullable ItemStack piece, RuneEffects.Cast cast, @Nullable LivingEntity foe,
                             BooleanSupplier pay)
    {
        var self = wearer.getBoundingBox().getCenter();
        var target = cast.gives() ? offeringAlly(level, wearer, cast, self, wearer.position()) : foe;
        if (cast.spreads())
        {
            if (cast.gives() ? target == null : foe == null)
                return false;
        }
        else
        {
            if (target == null)
                return false;
            double reach = cast.form().delivery() == FormDelivery.TOUCH && !cast.gives() ? RuneBalance.TOUCH_REACH + target.getBbWidth() / 2 : RuneBalance.BOLT_RANGE;
            if (target.distanceTo(wearer) > reach)
                return false;
        }
        if (!pay.getAsBoolean())
            return false;
        var heading = target == null ? wearer.getLookAngle() : target.getBoundingBox().getCenter().subtract(self);
        release(level, wearer, piece, cast, RuneColour.PLAIN, new RuneCasting.Aim(self, wearer, target, cast.form().delivery() == FormDelivery.WARD ? wearer.position() : self, heading));
        return true;
    }

    /**
     * Answers a landing: a Touch lands on every foe around where the wearer came down, a Burst or Ward spreads there, and the rest go to the nearest foe, or
     * for an Offering to the ally most in need.
     */
    private static boolean answerFall(ServerLevel level, ServerPlayer wearer, @Nullable ItemStack piece, RuneEffects.Cast cast, BooleanSupplier price)
    {
        var center = wearer.position();
        var self = wearer.getBoundingBox().getCenter();
        if (cast.form().delivery() == FormDelivery.TOUCH && !cast.gives())
        {
            var around = foes(level, wearer, center, RuneBalance.FALL_RADIUS, null);
            if (around.isEmpty() || !price.getAsBoolean())
                return false;
            // Each goes by its form, so a Still one gathers on its foe before it lands, as it does anywhere else
            for (var foe : around)
                release(level, wearer, piece, cast, RuneColour.PLAIN, new RuneCasting.Aim(center, wearer, foe, foe.position(), foe.position().subtract(center)));
            return true;
        }
        if (cast.spreads())
        {
            boolean anyone = cast.gives() ? offeringAlly(level, wearer, cast, self, center) != null
                             : nearestFoe(level, wearer, center, RuneBalance.LEAP_REACH, null) != null;
            if (!anyone || !price.getAsBoolean())
                return false;
            release(level, wearer, piece, cast, RuneColour.PLAIN, new RuneCasting.Aim(self, wearer, null, cast.form().delivery() == FormDelivery.WARD ? center : self, wearer.getLookAngle()));
            return true;
        }
        var target = cast.gives() ? offeringAlly(level, wearer, cast, self, center) : nearestFoe(level, wearer, center, RuneBalance.LEAP_REACH, null);
        if (target == null || !price.getAsBoolean())
            return false;
        release(level, wearer, piece, cast, RuneColour.PLAIN, new RuneCasting.Aim(self, wearer, target, self, target.getBoundingBox().getCenter().subtract(self)));
        return true;
    }

    /**
     * The item a player's hit was dealt with, if it carries a rune: the weapon in hand for a hit by hand, the bow or crossbow in hand for an arrow it shot,
     * or the thrown trident itself. An arrow keeps only a copy of its bow, so the bow is found in hand by its item and rune.
     */
    private static @Nullable ItemStack weaponOf(ServerPlayer player, DamageSource source)
    {
        ItemStack weapon;
        if (source.getDirectEntity() instanceof AbstractArrow arrow)
        {
            var origin = arrow.getPickupItemStackOrigin();
            if (RuneHolders.carrierOf(origin) == RuneCarrier.WEAPON)
                weapon = origin;
            else
                weapon = inHand(player, source.getWeaponItem());
        }
        else if (source.getDirectEntity() == player)
        {
            weapon = player.getMainHandItem();
            // A bow or crossbow swung as a club isn't the full draw or loaded bolt its rune answers
            if (weapon.getItem() instanceof ProjectileWeaponItem)
                return null;
        }
        else
            return null;
        return weapon != null && RuneHolders.carrierOf(weapon) == RuneCarrier.WEAPON ? weapon : null;
    }

    private static @Nullable ItemStack inHand(ServerPlayer player, @Nullable ItemStack fired)
    {
        if (fired == null || fired.isEmpty())
            return null;
        var rune = RuneHolders.rune(fired);
        for (var held : List.of(player.getMainHandItem(), player.getOffhandItem()))
            if (held.is(fired.getItem()) && rune != null && rune.equals(RuneHolders.rune(held)))
                return held;
        return null;
    }

    private static boolean answersOn(ItemStack weapon, Glyph trigger)
    {
        var rune = RuneHolders.rune(weapon);
        return rune != null && rune.single(GlyphRole.TRIGGER).orElse(null) == trigger && RuneEffects.resolve(rune, RuneCarrier.WEAPON) != null;
    }

    /**
     * Takes the answer's price, refusing a holder who can't bear the rune's weight or can't pay it: too spent, or
     * standing where the void doesn't reach for a Void rune.
     */
    private static boolean pay(ServerPlayer holder, ItemStack stack, Rune rune)
    {
        if (!bears(holder, rune))
            return false;
        return RunePayment.pay(holder, stack, rune, RuneHolders.element(stack), RuneBalance.armorCost(rune));
    }

    /**
     * Pays a weapon's answer at the cost its sin sets, and when it falls short, as its sin allows instead. No sin brings the void where it doesn't reach.
     */
    private static boolean payWeapon(ServerPlayer holder, ItemStack weapon, Rune rune, SinRunes.Answer answer)
    {
        if (!bears(holder, rune))
            return false;
        var element = RuneHolders.element(weapon);
        var shortfall = RunePayment.shortfall(holder, weapon, element, answer.cost());
        if (shortfall == null)
            return RunePayment.pay(holder, weapon, rune, element, answer.cost());
        if (shortfall == RunePayment.Shortfall.UNFOLDED || !SinRunes.payShort(holder, answer))
            return false;
        RunePayment.foul(holder, rune);
        return true;
    }

    static boolean bears(ServerPlayer holder, Rune rune)
    {
        // What the holder's Graven Marks weigh is held back for good
        if (rune.weight() <= GravenMarks.bearable(holder))
            return true;
        var told = wearer(holder);
        long now = holder.level().getGameTime();
        if (now - told.toldForeign >= FOREIGN_NOTICE_TICKS)
        {
            told.toldForeign = now;
            holder.sendOverlayMessage(Component.translatable(MODID + ".rune_staff.foreign"));
        }
        return false;
    }

    /**
     * Lets the rune go as its form carries it, while its own harm answers no other rune.
     */
    private static void release(ServerLevel level, ServerPlayer holder, @Nullable ItemStack item, RuneEffects.Cast cast, RuneColour colour, RuneCasting.Aim aim)
    {
        quietly(() -> RuneCasting.release(RuneAct.of(level, cast, holder, item, colour), aim));
    }

    /** Whether gear's answer is landing now, which no other gear answers in turn. */
    public static boolean acting()
    {
        return acting;
    }

    /**
     * Lands what gear sent while no other gear answers the hurt it deals.
     */
    public static void quietly(Runnable landing)
    {
        boolean was = acting;
        acting = true;
        try
        {
            landing.run();
        }
        finally
        {
            acting = was;
        }
    }

    /**
     * Lands the rune straight on the creature, whatever its form, as a bolt with nowhere further to fly does.
     */
    private static void landNow(ServerLevel level, ServerPlayer holder, @Nullable ItemStack item, RuneEffects.Cast cast, RuneColour colour, LivingEntity target, Vec3 heading)
    {
        acting = true;
        try
        {
            RuneCasting.land(RuneAct.of(level, cast, holder, item, colour), target, holder, heading, 0);
        }
        finally
        {
            acting = false;
        }
    }

    /**
     * How far an Offering looks for an ally: a Burst, Ward or Gullet only as far as it spreads, since an ally beyond that would be paid for and given nothing,
     * the rest as far as a leap.
     */
    public static double offeringReach(ServerLevel level, RuneEffects.Cast cast)
    {
        if (!cast.spreads())
            return RuneBalance.LEAP_REACH;
        var tempering = RuneAct.of(level, cast, null, null, RuneColour.PLAIN).tempering();
        return tempering.reach(switch (cast.form().delivery())
        {
            case WARD -> RuneBalance.WARD_RADIUS;
            case GULLET -> RuneBalance.GULLET_RADIUS;
            default -> RuneBalance.BURST_RADIUS;
        });
    }

    /**
     * The ally most in need of what an Offering gives: another player or the holder's pet, the lowest in health for their size, never the holder.
     */
    /**
     * The ally an Offering answers. A Ward gives only to those standing in the field it lays at {@code wardAt}, so its ally is sought in that same footprint;
     * any other form seeks within reach of {@code center}.
     */
    private static @Nullable LivingEntity offeringAlly(ServerLevel level, ServerPlayer holder, RuneEffects.Cast cast, Vec3 center, Vec3 wardAt)
    {
        double reach = offeringReach(level, cast);
        if (cast.form().delivery() != FormDelivery.WARD)
            return neediestAlly(level, holder, center, reach);
        return RuneCasting.inside(level, wardAt, reach, RuneWard.HEIGHT).stream()
                .filter(entity -> entity != holder && !entity.isSpectator() && isAlly(entity, holder))
                .min(Comparator.comparingDouble(entity -> entity.getHealth() / entity.getMaxHealth()))
                .orElse(null);
    }

    private static @Nullable LivingEntity neediestAlly(ServerLevel level, ServerPlayer holder, Vec3 center, double radius)
    {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                        entity -> entity != holder && entity.isAlive() && !entity.isSpectator() && isAlly(entity, holder)
                                && entity.getBoundingBox().getCenter().distanceToSqr(center) <= radius * radius)
                .stream()
                .min(Comparator.comparingDouble(entity -> entity.getHealth() / entity.getMaxHealth()))
                .orElse(null);
    }

    private static boolean isAlly(LivingEntity entity, ServerPlayer holder)
    {
        return RuneAllies.allied(holder.level(), holder.getUUID(), entity);
    }

    /**
     * A creature that counts as a foe of the holder: anything hostile, or a mob hunting them. Pets, villagers and other players are left alone.
     */
    private static boolean isFoe(LivingEntity entity, ServerPlayer holder)
    {
        return entity != holder && entity.isAlive() && !entity.isSpectator()
                && (entity instanceof Enemy || entity instanceof Mob mob && mob.getTarget() == holder);
    }

    private static List<LivingEntity> foes(ServerLevel level, ServerPlayer holder, Vec3 center, double radius, @Nullable Entity excluded)
    {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                entity -> entity != excluded && isFoe(entity, holder) && entity.getBoundingBox().getCenter().distanceToSqr(center) <= radius * radius);
    }

    private static @Nullable LivingEntity nearestFoe(ServerLevel level, ServerPlayer holder, Vec3 center, double radius, @Nullable Entity excluded)
    {
        return foes(level, holder, center, radius, excluded).stream()
                .min(Comparator.comparingDouble(entity -> entity.getBoundingBox().getCenter().distanceToSqr(center)))
                .orElse(null);
    }

    public static void clear()
    {
        WEARERS.clear();
        SinRunes.clear();
        FrameRunes.clear();
    }
}
