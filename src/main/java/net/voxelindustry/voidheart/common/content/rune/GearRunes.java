package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The game side of weapon and armor runes. A weapon's rune answers on Strike, a charged hit or a full draw landing, or on Kill, leaping from the slain to the
 * next foe. An armor piece's answers on Wound when its wearer is hurt by a creature, on Brink when they drop below a third of their health, or on Fall when a
 * landing hurts them. Each answer is paid from the item's own charge; a spent rune is dark and waits, and one heavier than its holder bears doesn't answer them.
 * <p>
 * The rune acts after the hit has landed, so it stacks with the weapon's sin and oil, each through its own hook.
 */
public final class GearRunes
{
    private static final EquipmentSlot[] ARMOR_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    /** Ticks between telling a holder their gear's rune is too heavy for them. */
    private static final int FOREIGN_NOTICE_TICKS = 60;

    /** When each player's armor pieces may answer again, by slot, and the tick their last Strike answered, so a sweep answers once. */
    private static final Map<UUID, Wearer> WEARERS = new HashMap<>();

    /** Set while a rune acts, so its own hurt never answers another rune. */
    private static boolean acting;

    private GearRunes()
    {
    }

    private static final class Wearer
    {
        final long[] readyAt = new long[ARMOR_SLOTS.length];
        long lastStrike = Long.MIN_VALUE;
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
        if (acting || blocked || damage <= 0 || !(entity.level() instanceof ServerLevel level))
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
        if (weapon == null || !answersOn(weapon, Glyph.KILL))
            return;
        var rune = RuneHolders.rune(weapon);
        var cast = RuneEffects.resolve(rune, RuneCarrier.WEAPON);
        var next = nearestFoe(level, killer, entity.getBoundingBox().getCenter(), RuneBalance.LEAP_REACH, entity);
        if (next == null || !pay(killer, weapon, rune))
            return;
        deliver(level, killer, cast, entity.getBoundingBox().getCenter(), entity, next);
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
        // The bolt passes through what was struck and flies on to the next foe, or lands on the struck one when there is none
        var next = cast.flies() ? nearestFoe(level, striker, target.getBoundingBox().getCenter(), RuneBalance.LEAP_REACH, target) : null;
        // A blow that slew leaves nothing for a Touch to land on, only a next foe for a Bolt
        if (next == null && !target.isAlive())
            return;
        if (!pay(striker, weapon, rune))
            return;
        wearer.lastStrike = now;
        if (next == null)
        {
            // The blow that set it off just armed the target's hurt cooldown, which would swallow a bolt's damage landing in the same tick; a bolt that only
            // pins leaves it armed, so it opens no window for another blow
            if (cast == RuneEffects.Cast.FIERY_BOLT)
                target.damageCooldownTime = 0;
            touch(level, striker, cast, target);
        }
        else
            deliver(level, striker, cast, target.getBoundingBox().getCenter(), target, next);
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
            if (RuneHolders.carrierOf(piece) != RuneCarrier.ARMOR || !GearTriggers.rested(now, state.readyAt[i]))
                continue;
            var rune = RuneHolders.rune(piece);
            var trigger = rune == null ? null : rune.single(GlyphRole.TRIGGER).orElse(null);
            var cast = rune == null ? null : RuneEffects.resolve(rune, RuneCarrier.ARMOR);
            if (cast == null || trigger == null)
                continue;
            boolean answered = switch (trigger)
            {
                case WOUND -> !fall && attacker != null && answerFoe(level, wearer, piece, rune, cast, attacker);
                case BRINK -> brink && answerFoe(level, wearer, piece, rune, cast,
                        attacker != null ? attacker : nearestFoe(level, wearer, wearer.getBoundingBox().getCenter(), RuneBalance.LEAP_REACH, null));
                case FALL -> fall && answerFall(level, wearer, piece, rune, cast);
                default -> false;
            };
            if (answered)
                state.readyAt[i] = now + GearTriggers.rest(trigger);
        }
    }

    /**
     * A Touch lands on the foe only when it stands within reach; a Bolt flies to it from the wearer.
     */
    private static boolean answerFoe(ServerLevel level, ServerPlayer wearer, ItemStack piece, Rune rune, RuneEffects.Cast cast, @Nullable LivingEntity foe)
    {
        if (foe == null)
            return false;
        double reach = cast.flies() ? RuneBalance.BOLT_RANGE : RuneBalance.TOUCH_REACH + foe.getBbWidth() / 2;
        if (foe.distanceTo(wearer) > reach || !pay(wearer, piece, rune))
            return false;
        if (cast.flies())
            deliver(level, wearer, cast, wearer.getBoundingBox().getCenter(), wearer, foe);
        else
            touch(level, wearer, cast, foe);
        return true;
    }

    /**
     * A Touch lands on every foe around where the wearer came down; a Bolt flies to the nearest.
     */
    private static boolean answerFall(ServerLevel level, ServerPlayer wearer, ItemStack piece, Rune rune, RuneEffects.Cast cast)
    {
        var center = wearer.position();
        if (cast.flies())
        {
            var foe = nearestFoe(level, wearer, center, RuneBalance.LEAP_REACH, null);
            if (foe == null || !pay(wearer, piece, rune))
                return false;
            deliver(level, wearer, cast, wearer.getBoundingBox().getCenter(), wearer, foe);
            return true;
        }
        var around = foes(level, wearer, center, RuneBalance.FALL_RADIUS, null);
        if (around.isEmpty() || !pay(wearer, piece, rune))
            return false;
        for (var foe : around)
            touch(level, wearer, cast, foe);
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
     * Takes the answer's price from the item's charge, refusing a holder who can't bear the rune's weight or an item too spent to pay.
     */
    private static boolean pay(ServerPlayer holder, ItemStack stack, Rune rune)
    {
        if (rune.weight() > Knowledge.of(holder.level().getServer(), holder.getUUID()).bearableStrain(Knowledge.rules()))
        {
            var told = wearer(holder);
            long now = holder.level().getGameTime();
            if (now - told.toldForeign >= FOREIGN_NOTICE_TICKS)
            {
                told.toldForeign = now;
                holder.sendOverlayMessage(Component.translatable(MODID + ".rune_staff.foreign"));
            }
            return false;
        }
        if (holder.hasInfiniteMaterials())
            return true;
        int cost = RuneBalance.castCost(rune);
        int charge = RuneHolders.charge(stack);
        if (charge < cost)
            return false;
        RuneHolders.setCharge(stack, RuneHolders.element(stack), charge - cost);
        return true;
    }

    private static void touch(ServerLevel level, ServerPlayer holder, RuneEffects.Cast cast, LivingEntity target)
    {
        quietly(() -> RuneCasting.land(level, cast, target, holder, holder, target.position().subtract(holder.position())));
    }

    /**
     * Lands what gear sent while no other gear answers the hurt it deals.
     */
    static void quietly(Runnable landing)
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
     * Lands a Touch on the target, or sends a Bolt to it from the edge of what it leaves, so the bolt doesn't strike that first.
     */
    private static void deliver(ServerLevel level, ServerPlayer holder, RuneEffects.Cast cast, Vec3 from, Entity leaving, LivingEntity target)
    {
        if (!cast.flies())
        {
            touch(level, holder, cast, target);
            return;
        }
        var heading = target.getBoundingBox().getCenter().subtract(from).normalize();
        var start = from.add(heading.scale(leaving.getBbWidth() * 0.75 + 0.3));
        // A wall between what it leaves and where it would start stops it there, as a staff's bolt is
        var wall = level.clip(new ClipContext(from, start, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, leaving));
        if (wall.getType() == HitResult.Type.BLOCK)
        {
            RuneCasting.markFace(level, cast.element(), wall);
            return;
        }
        level.addFreshEntity(new RuneBolt(level, holder, start, heading, cast, RuneCasting.character(cast.element())).answering());
        level.playSound(null, start.x, start.y, start.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 1.5F);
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
    }
}
