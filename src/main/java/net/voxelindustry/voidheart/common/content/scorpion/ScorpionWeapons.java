package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.content.oil.Elixirs;
import net.voxelindustry.voidheart.common.content.palatine.keeper.HandmaidenHold;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperPart;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.content.saltpits.FiredampTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;

/**
 * What a scorpion's riders strike with, on the server: the driver's pincers, and the tail's sting and void fire lance, which are the gunner's, or a lone
 * driver's while it stands planted. A blow counts as its rider's, never spares a foe for being struck in several limbs at once, and leaves the rider's
 * side be.
 */
final class ScorpionWeapons
{
    static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "kernacian_scorpion"));

    /** How near a rider's look must pass something for the sting to be meant for it, and how far off what it was meant for may have gone since. */
    private static final double MEANT = 0.35, MISSED = 1.5, CAUGHT = 0.6;
    private static final double LOOK = 48;
    /** How much of its pincers' reach they strike at while something holds the whole of it. */
    private static final double HELD_AHEAD = 0.3;

    /** What a rider holds down. */
    record Held(boolean attack, boolean use)
    {
        static final Held NONE = new Held(false, false);

        Held or(Held other)
        {
            return new Held(attack || other.attack, use || other.use);
        }
    }

    private final KernacianScorpion scorpion;
    /** What each rider holds now, and what they have pressed since the last tick, so that a click over within one still counts. */
    private final Map<UUID, Held>   held = new HashMap<>(), pressed = new HashMap<>();
    private int     pincerRest, pincerLands = -1, side;
    private boolean attackBefore, useBefore;
    private int     guardRest, gripRest, gripLands = -1;
    private @Nullable KeeperPart gripped;
    private @Nullable Entity meant;
    private Vec3    lance = Vec3.ZERO;

    ScorpionWeapons(KernacianScorpion scorpion)
    {
        this.scorpion = scorpion;
    }

    void hold(Player rider, Held keys)
    {
        held.put(rider.getUUID(), keys);
        pressed.merge(rider.getUUID(), keys, Held::or);
    }

    void left(Entity rider)
    {
        held.remove(rider.getUUID());
        pressed.remove(rider.getUUID());
    }

    private Held held(@Nullable Player rider)
    {
        if (rider == null)
            return Held.NONE;
        return held.getOrDefault(rider.getUUID(), Held.NONE).or(pressed.getOrDefault(rider.getUUID(), Held.NONE));
    }

    void tick(ServerLevel level)
    {
        var driver = scorpion.getControllingPassenger() instanceof Player player ? player : null;
        pincers(level, driver);
        tail(level, scorpion.tailHolder());
        pressed.clear();
    }

    // The pincers -----------------------------------------------------------------------------------------------------

    private void pincers(ServerLevel level, @Nullable Player driver)
    {
        if (pincerRest > 0)
            pincerRest--;
        if (guardRest > 0)
            guardRest--;
        if (gripRest > 0)
            gripRest--;
        // Planted alone, the driver's hands are on the tail
        var keys = driver == null || scorpion.planting() ? Held.NONE : held(driver);
        boolean strikes = keys.attack && !attackBefore, raises = keys.use && !useBefore;
        attackBefore = keys.attack;
        useBefore = keys.use;
        if (gripped != null)
        {
            if (driver == null || raises || !holds(gripped))
                letGo();
            return;
        }
        if (gripLands >= 0)
        {
            if (gripLands-- == 0 && driver != null)
                close(level, driver);
            return;
        }
        boolean guards = scorpion.guard() >= 0;
        if (guards && strikes && gripRest <= 0)
        {
            scorpion.setGuard(false);
            guardRest = PARRY_REST;
            pincerRest = PINCER_EVERY;
            gripLands = PINCER_LANDS - 1;
            for (int each = 0; each < 2; each++)
                level.broadcastEntityEvent(scorpion, (byte) (KernacianScorpion.PINCER_EVENT + each));
            return;
        }
        if (guards && !keys.use)
        {
            scorpion.setGuard(false);
            guardRest = PARRY_REST;
        }
        else if (!guards && raises && guardRest <= 0 && pincerLands < 0)
        {
            scorpion.setGuard(true);
            sound(VoidHeartSounds.SCORPION_GUARD, scorpion.position(), 0.8F, 1);
        }

        if (pincerLands >= 0 && pincerLands-- == 0)
        {
            if (driver != null)
                snap(level, driver);
            side = 1 - side;
        }
        else if (keys.attack && pincerRest <= 0 && pincerLands < 0 && scorpion.guard() < 0 && scorpion.pays(PINCER_COST))
        {
            pincerRest = PINCER_EVERY;
            pincerLands = PINCER_LANDS - 1;
            level.broadcastEntityEvent(scorpion, (byte) (KernacianScorpion.PINCER_EVENT + side));
        }
    }

    /** Both pincers close: on a keeper's limb they can hold, or else as a strike of each. */
    private void close(ServerLevel level, Player driver)
    {
        var at = scorpion.place(ScorpionPincers.holdsAt());
        var from = scorpion.place(new Vec3(0, HIP_UP + 0.5, 1));
        var eye = driver.getEyePosition();
        var look = driver.getLookAngle();
        var limb = scorpion.charge() < GRIP_COST ? null : foes(level, driver, new AABB(at, at).inflate(PINCER_SPAN)).stream()
                .filter(foe -> foe.getBoundingBox().distanceToSqr(at) <= PINCER_SPAN * PINCER_SPAN && inSight(level, from, foe.getBoundingBox()))
                .sorted(Comparator.comparingDouble(foe -> offLook(foe, eye, look)))
                .filter(foe -> foe instanceof KeeperPart part && part.keeper() != null && part.keeper().seize(part.slot(), driver)).findFirst().orElse(null);
        if (limb != null && scorpion.pays(GRIP_COST))
        {
            gripped = (KeeperPart) limb;
            scorpion.setGrip(limb.getId());
            sound(VoidHeartSounds.SCORPION_GRIP, at, 1, 1);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 20, 0.6, 0.6, 0.6, 0.2);
            return;
        }
        if (!scorpion.pays(PINCER_COST))
            return;
        for (int each = 0; each < 2; each++)
        {
            snap(level, driver);
            side = 1 - side;
        }
    }

    private boolean holds(KeeperPart limb)
    {
        return limb.isAlive() && limb.keeper() != null && limb.keeper().isAlive() && limb.keeper().isSeized(limb.slot())
                && limb.getBoundingBox().distanceToSqr(scorpion.place(ScorpionPincers.holdsAt())) <= GRIP_SLIP * GRIP_SLIP;
    }

    void letGo()
    {
        if (gripped == null)
            return;
        if (gripped.keeper() != null)
            gripped.keeper().letGo(gripped.slot());
        gripped = null;
        gripRest = GRIP_REST;
        scorpion.setGrip(-1);
        sound(VoidHeartSounds.SCORPION_RELEASE, scorpion.position(), 1, 1);
    }

    private void snap(ServerLevel level, Player driver)
    {
        // Hands that hold it lie along its sides, nearer than its pincers strike, so they turn back on them
        var at = scorpion.place(HandmaidenHold.isHeld(scorpion) ? ScorpionPincers.strikesAt(side).multiply(1, 1, HELD_AHEAD) : ScorpionPincers.strikesAt(side));
        var from = scorpion.place(new Vec3(0, HIP_UP + 0.5, 1));
        var eye = driver.getEyePosition();
        var look = driver.getLookAngle();
        // Of a foe's limbs, the one nearest what the driver looks at
        var struck = new HashMap<Entity, Entity>();
        for (var foe : foes(level, driver, new AABB(at, at).inflate(PINCER_SPAN)))
        {
            var box = foe.getBoundingBox();
            if (box.distanceToSqr(at) <= PINCER_SPAN * PINCER_SPAN && inSight(level, from, box))
                struck.merge(whole(foe), foe, (one, other) -> offLook(one, eye, look) <= offLook(other, eye, look) ? one : other);
        }
        var source = level.damageSources().source(DAMAGE, scorpion, driver);
        for (var foe : struck.values())
            foe.hurtServer(level, source, PINCER_DAMAGE);
        sound(struck.isEmpty() ? VoidHeartSounds.SCORPION_SNAP : VoidHeartSounds.SCORPION_PINCH, at, 1, 1);
    }

    private static double offLook(Entity foe, Vec3 eye, Vec3 look)
    {
        var way = foe.getBoundingBox().getCenter().subtract(eye);
        return way.subtract(look.scale(way.dot(look))).lengthSqr();
    }

    // The tail --------------------------------------------------------------------------------------------------------

    private void tail(ServerLevel level, @Nullable Player holder)
    {
        int ticks = scorpion.tailTicks();
        switch (scorpion.tail())
        {
            case REST ->
            {
                var keys = held(holder);
                if (holder != null && keys.attack && scorpion.stingRest() <= 0 && scorpion.pays(STING_COST))
                {
                    sound(VoidHeartSounds.SCORPION_COCK, scorpion.position(), 1, 1);
                    scorpion.setTail(KernacianScorpion.Tail.COCK);
                }
                else if (holder != null && keys.use && scorpion.lanceRest() <= 0 && scorpion.pays(LANCE_COST))
                {
                    sound(VoidHeartSounds.SCORPION_CHARGE, scorpion.position(), 1.5F, 1);
                    lance = holder.getLookAngle();
                    scorpion.setTail(KernacianScorpion.Tail.CHARGE);
                }
            }
            case COCK ->
            {
                if (holder == null)
                    scorpion.setTail(KernacianScorpion.Tail.REST);
                else if (ticks >= STING_COCKS)
                {
                    aimSting(level, holder);
                    sound(VoidHeartSounds.SCORPION_STING, scorpion.position(), 1.2F, 1);
                    scorpion.setTail(KernacianScorpion.Tail.STRIKE);
                }
            }
            case STRIKE ->
            {
                if (ticks == STING_LANDS && holder != null)
                    sting(level, holder);
                else if (ticks >= STING_ENDS)
                    scorpion.setTail(KernacianScorpion.Tail.REST);
            }
            case CHARGE, POUR -> pour(level, holder, ticks);
        }
    }

    /** What a rider looks at: a foe, met a little inside its box, or the first block that way. */
    private record Sight(Vec3 at, @Nullable Entity foe)
    {
    }

    private Sight sight(ServerLevel level, Player rider)
    {
        var eye = rider.getEyePosition();
        var end = eye.add(rider.getLookAngle().scale(LOOK));
        end = clip(level, eye, end);
        Entity seen = null;
        double nearest = Double.MAX_VALUE;
        var at = end;
        for (var foe : foes(level, rider, new AABB(eye, end).inflate(1)))
        {
            var box = foe.getBoundingBox();
            // A claw come down over the rider hides nothing past it, and is meant only where nothing else is looked at
            boolean over = box.contains(eye);
            var met = over ? Optional.of(eye) : box.inflate(MEANT).clip(eye, end);
            double far = over ? LOOK * LOOK * 2 : met.map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
            if (met.isPresent() && far < nearest)
            {
                nearest = far;
                seen = foe;
                at = met.get().lerp(box.getCenter(), 0.2);
            }
        }
        return new Sight(at, seen);
    }

    /** Settles where the sting comes down: on what its rider looks at, or as far that way as the tail reaches. */
    private void aimSting(ServerLevel level, Player rider)
    {
        var sight = sight(level, rider);
        meant = sight.foe;
        var at = sight.at;
        var root = scorpion.place(ScorpionTail.ROOT);
        double far = at.distanceTo(root);
        if (far > STING_REACH)
        {
            at = root.lerp(at, STING_REACH / far);
            meant = null;
        }
        scorpion.setTailAt(at);
    }

    private void sting(ServerLevel level, Player rider)
    {
        var at = scorpion.tailAt();
        var struck = meant != null && meant.isAlive() && isFoe(level, rider, meant) && meant.getBoundingBox().inflate(MISSED).contains(at) ? meant
                : foes(level, rider, new AABB(at, at).inflate(CAUGHT)).stream().min(Comparator.comparingDouble(foe -> foe.getBoundingBox().distanceToSqr(at))).orElse(null);
        meant = null;
        if (struck != null && struck.hurtServer(level, level.damageSources().source(DAMAGE, scorpion, rider), STING_DAMAGE))
        {
            if (whole(struck) instanceof PalatineKeeper keeper)
                keeper.pin(PINNED_TICKS);
            sound(VoidHeartSounds.SCORPION_PIERCE, at, 1.5F, 1);
            level.sendParticles(VoidHeart.VOID_EMBER_PARTICLE, at.x, at.y, at.z, 12, 0.2, 0.2, 0.2, 0.15);
            return;
        }
        var under = level.getBlockState(BlockPos.containing(at.add(rider.getLookAngle().scale(0.2))));
        if (!under.isAir())
        {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under), at.x, at.y, at.z, 16, 0.2, 0.2, 0.2, 0.1);
            sound(VoidHeartSounds.SCORPION_GLANCE, at, 1, 1);
        }
    }

    private void pour(ServerLevel level, @Nullable Player rider, int ticks)
    {
        if (rider == null || scorpion.tail() == KernacianScorpion.Tail.POUR && ticks >= VoidFireBeam.FIRE_TICKS)
        {
            scorpion.setTail(KernacianScorpion.Tail.REST);
            return;
        }
        boolean pours = scorpion.tail() == KernacianScorpion.Tail.POUR;
        var eye = rider.getEyePosition();
        var tip = scorpion.place(ScorpionTail.tip(scorpion.tailPose(1)));
        // Under a low roof it leaves from where the tail first meets it
        tip = clip(level, eye, tip);
        // The tail is well over the rider's eyes, so it has to be turned on the very thing they look at
        var wanted = sight(level, rider).at.subtract(tip);
        wanted = wanted.lengthSqr() < 1 ? rider.getLookAngle() : wanted.normalize();
        lance = VoidFireBeam.aim(lance, wanted, pours ? VoidFireBeam.CHARGE_TICKS + ticks : ticks, LANCE_TURN);
        var end = clip(level, tip, tip.add(lance.scale(LANCE_RANGE)));
        scorpion.setTailAt(end);
        if (!pours)
        {
            if (ticks >= VoidFireBeam.CHARGE_TICKS)
            {
                sound(VoidHeartSounds.SCORPION_LANCE, tip, 3, 1);
                scorpion.setTail(KernacianScorpion.Tail.POUR);
            }
            return;
        }
        if (ticks % LANCE_EVERY == 1)
            burn(level, rider, tip, end);
    }

    private void burn(ServerLevel level, Player rider, Vec3 from, Vec3 to)
    {
        FiredampTile.lineThrough(level, from, to);
        // Of a foe's limbs, the first the fire comes to
        var struck = new HashMap<Entity, Entity>();
        for (var foe : foes(level, rider, new AABB(from, to).inflate(1)))
        {
            var box = foe.getBoundingBox().inflate(LANCE_WIDTH);
            if (box.contains(from) || box.clip(from, to).isPresent())
                struck.merge(whole(foe), foe, (one, other) -> one.getBoundingBox().distanceToSqr(from) <= other.getBoundingBox().distanceToSqr(from) ? one : other);
        }
        var source = level.damageSources().source(VoidFireBeam.DAMAGE, scorpion, rider);
        for (var foe : struck.values())
        {
            float damage = foe instanceof LivingEntity living ? Elixirs.againstVoidFire(living, VoidFireBeam.againstFireProtection(living, LANCE_DAMAGE)) : LANCE_DAMAGE;
            if (foe.hurtServer(level, source, damage) && foe instanceof LivingEntity)
                foe.igniteForSeconds(LANCE_BURNS);
        }
    }

    // Whom it strikes -------------------------------------------------------------------------------------------------

    private List<Entity> foes(ServerLevel level, Player rider, AABB box)
    {
        var foes = new ArrayList<Entity>();
        for (var entity : level.getEntities(scorpion, box, entity -> entity.isAlive() && entity.isPickable() && entity.isAttackable()))
            if (isFoe(level, rider, entity))
                foes.add(entity);
        return foes;
    }

    private boolean isFoe(ServerLevel level, Player rider, Entity entity)
    {
        if (entity instanceof HangingEntity || entity instanceof VehicleEntity || entity instanceof ArmorStand || entity.getRootVehicle() == scorpion)
            return false;
        if (entity instanceof KernacianScorpion other && (!other.isVehicle() || other.getPassengers().stream()
                .anyMatch(aboard -> aboard instanceof LivingEntity living && RuneAllies.allied(level, rider.getUUID(), living))))
            return false;
        if (entity instanceof Player player && (player.isCreative() || player.isSpectator() || !rider.canHarmPlayer(player)))
            return false;
        return !(entity instanceof LivingEntity living) || !RuneAllies.allied(level, rider.getUUID(), living);
    }

    /** The creature a limb belongs to. */
    private static Entity whole(Entity foe)
    {
        return foe instanceof KeeperPart part && part.keeper() != null ? part.keeper() : foe;
    }

    private Vec3 clip(ServerLevel level, Vec3 from, Vec3 to)
    {
        var hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, scorpion));
        return hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
    }

    private static boolean inSight(ServerLevel level, Vec3 from, AABB box)
    {
        var nearest = new Vec3(Mth.clamp(from.x, box.minX, box.maxX), Mth.clamp(from.y, box.minY, box.maxY), Mth.clamp(from.z, box.minZ, box.maxZ));
        var hit = level.clip(new ClipContext(from, nearest, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceToSqr(from) >= nearest.distanceToSqr(from) - 1e-4;
    }

    private void sound(SoundEvent sound, Vec3 at, float volume, float pitch)
    {
        scorpion.level().playSound(null, at.x, at.y, at.z, sound, scorpion.getSoundSource(), volume, pitch);
    }
}
