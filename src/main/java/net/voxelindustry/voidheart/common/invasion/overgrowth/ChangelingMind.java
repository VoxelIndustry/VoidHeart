package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.api.glebe.TemperContact;
import net.voxelindustry.voidheart.common.content.fight.TerrainFire;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.FruitBursts;
import net.voxelindustry.voidheart.common.content.glebe.FruitTaste;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTempers;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.TemperTouch;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;

import static net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood.REGARDING;
import static net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood.ROUSED;
import static net.voxelindustry.voidheart.common.invasion.overgrowth.ChangelingGraft.Mood.WALKING;

/**
 * What the strain has its host do: walk about, lean toward whoever it spares, and go for players and whoever struck it, drawing its bud back a moment before
 * each blow. By the pure {@link ChangelingRules}.
 */
final class ChangelingMind
{
    private static final int LOOKS_EVERY   = 10;
    private static final int PATHS_EVERY   = 8;
    private static final int WANDERS_ODDS  = 120;
    /** The pace it hunts and wanders at, as movement speeds, whatever its host's own. */
    private static final double HUNTS_AT   = 0.27;
    private static final double WANDERS_AT = 0.15;
    /** How far down there may be ground ahead of a charge. */
    private static final int    CHARGE_DROP = 3;
    private static final double CHARGE_CATCHES = 0.5;
    /** How near a place it was called to it stops, in blocks. */
    static final double ARRIVES = 0.9;
    /** How near another it gives way to it on its way there, in blocks, and how hard, a tick. */
    private static final double MEETS = 0.4, SIDLES = 0.06;
    private static final double CHARGE_THROWS  = 0.9;

    private @Nullable LivingEntity foe;
    /** Who struck it, whom it hunts whatever they are. */
    private @Nullable LivingEntity striker;
    private int  unseen;
    private int  windUp;
    private int  rest;
    private int  charging;
    private int  chargeRest;
    private int  shed;
    private Vec3 heading = Vec3.ZERO;
    private boolean charges;
    /** Where it was called to, for an Espalier to rise there, or null. */
    @Nullable Vec3 bidden;

    boolean idles()
    {
        return foe == null && striker == null && charging == 0 && windUp == 0;
    }

    void struckBy(Mob host, LivingEntity by)
    {
        striker = by;
        if (foe == null || foe instanceof BarrenGraft || host.distanceToSqr(by) < host.distanceToSqr(foe))
            hunt(host, by);
    }

    void tick(ServerLevel level, Mob host, ChangelingGraft graft)
    {
        long age = level.getGameTime() - graft.since();
        switch (graft.mood())
        {
            case CUT ->
            {
                host.getNavigation().stop();
                if (age >= ChangelingRules.FALL_TICKS || age < 0)
                    Changelings.release(level, host);
            }
            case KNEELING ->
            {
                host.getNavigation().stop();
                // Mended by a Nourishing one, or left alone, it gets up
                if (age >= ChangelingRules.KNEELS_TICKS || age < 0 || age > ChangelingRules.GRACE_TICKS && !ChangelingRules.kneels(host.getHealth(), host.getMaxHealth()))
                    Changelings.rise(host);
            }
            default -> awake(level, host, graft);
        }
    }

    private void awake(ServerLevel level, Mob host, ChangelingGraft graft)
    {
        var temper = graft.strain().expressed(Locus.TEMPER);
        if (rest > 0)
            rest--;
        if (chargeRest > 0)
            chargeRest--;
        if (charging > 0)
        {
            charge(level, host, temper);
            return;
        }
        if ((host.tickCount + host.getId()) % LOOKS_EVERY == 0)
            look(level, host);
        shed(level, host, temper);
        if (windUp > 0)
        {
            windUp(level, host, temper);
            return;
        }
        if (foe != null)
            pursue(host, temper);
        else
            idle(level, host);
    }

    /** Keeps after its foe while it can, or takes up the nearest it sees. */
    private void look(ServerLevel level, Mob host)
    {
        if (striker != null && (!striker.isAlive() || striker.level() != level || striker instanceof Player player && !Changelings.harms(level, player)))
            striker = null;
        var graft = Grafts.sought(level, host);
        if (striker == null && graft != foe && (graft != null || foe instanceof BarrenGraft))
            hunt(host, graft);
        if (foe instanceof BarrenGraft)
            return;
        if (foe != null)
        {
            unseen = host.getSensing().hasLineOfSight(foe) ? 0 : unseen + LOOKS_EVERY;
            if (foe.level() != level || foe.distanceToSqr(host) > ChangelingRules.LOSES * ChangelingRules.LOSES || unseen > ChangelingRules.FORGETS_TICKS
                    || !foe.isAlive() || foe != striker && !Changelings.hunts(level, foe))
            {
                if (foe == striker)
                    striker = null;
                hunt(host, null);
            }
        }
        // Whoever struck it while it was after someone nearer comes next, or is let go once out of reach
        if (foe == null && striker != null)
        {
            if (striker.distanceToSqr(host) <= ChangelingRules.LOSES * ChangelingRules.LOSES)
                hunt(host, striker);
            else
                striker = null;
        }
        if (foe != null)
            return;
        level.getEntitiesOfClass(LivingEntity.class, host.getBoundingBox().inflate(ChangelingRules.SIGHT),
                        living -> living != host && Changelings.hunts(level, living) && host.canAttack(living)).stream()
                .sorted(Comparator.comparingDouble(host::distanceToSqr))
                .filter(living -> host.distanceToSqr(living) <= ChangelingRules.SIGHT * ChangelingRules.SIGHT && host.getSensing().hasLineOfSight(living))
                .findFirst().ifPresent(living -> hunt(host, living));
    }

    /** Kept as the mob's own target too, which is how everything else tells what is hunting a player. */
    private void hunt(Mob host, @Nullable LivingEntity living)
    {
        foe = living;
        unseen = 0;
        host.setTarget(living);
    }

    private void pursue(Mob host, Allele temper)
    {
        Changelings.turn(host, WALKING);
        host.getLookControl().setLookAt(foe, 30, 30);
        double away = Math.sqrt(host.getBoundingBox().distanceToSqr(foe.getBoundingBox()));
        boolean seen = host.getSensing().hasLineOfSight(foe);
        if (seen && rest == 0 && away <= ChangelingRules.REACH)
        {
            drawBack(host, false);
            return;
        }
        if (seen && rest == 0 && chargeRest == 0 && ChangelingRules.charges(temper, away) && Math.abs(foe.getY() - host.getY()) < 1.5)
        {
            drawBack(host, true);
            return;
        }
        if (away <= ChangelingRules.REACH * 0.6)
            host.getNavigation().stop();
        else if ((host.tickCount + host.getId()) % PATHS_EVERY == 0)
            host.getNavigation().moveTo(foe, pace(host, HUNTS_AT));
    }

    private void drawBack(Mob host, boolean toCharge)
    {
        charges = toCharge;
        windUp = ChangelingRules.WIND_UP_TICKS;
        host.getNavigation().stop();
        Changelings.turn(host, ROUSED);
        Changelings.sound(host, VoidHeartSounds.CHANGELING_ROUSE);
    }

    private void windUp(ServerLevel level, Mob host, Allele temper)
    {
        host.getNavigation().stop();
        if (foe == null || !foe.isAlive())
        {
            windUp = 0;
            Changelings.turn(host, WALKING);
            return;
        }
        host.getLookControl().setLookAt(foe, 60, 60);
        face(host, foe.position().subtract(host.position()));
        if (--windUp > 0)
            return;
        if (charges)
        {
            heading = foe.position().subtract(host.position()).multiply(1, 0, 1).normalize();
            charging = ChangelingRules.CHARGE_TICKS;
            return;
        }
        rest = ChangelingRules.REST_TICKS;
        Changelings.turn(host, WALKING);
        Changelings.sound(host, VoidHeartSounds.CHANGELING_STRIKE);
        double lands = ChangelingRules.LANDS;
        if (host.getBoundingBox().distanceToSqr(foe.getBoundingBox()) <= lands * lands && host.hasLineOfSight(foe))
            strike(level, host, temper, foe, ChangelingRules.blow(temper, foe.getHealth(), foe.getMaxHealth()));
    }

    /** Runs its line whoever steps off it, until it catches someone, a wall or a ledge. */
    private void charge(ServerLevel level, Mob host, Allele temper)
    {
        charging--;
        face(host, heading);
        var motion = host.getDeltaMovement();
        host.setDeltaMovement(heading.x * ChangelingRules.CHARGE_SPEED, motion.y, heading.z * ChangelingRules.CHARGE_SPEED);
        if (host.tickCount % 2 == 0)
            level.sendParticles(ParticleTypes.WHITE_ASH, host.getX(), host.getY() + 0.3, host.getZ(), 3, 0.3, 0.1, 0.3, 0.01);
        var caught = level.getEntitiesOfClass(LivingEntity.class, host.getBoundingBox().inflate(CHARGE_CATCHES),
                living -> living != host && (living == foe || Changelings.hunts(level, living)) && host.hasLineOfSight(living));
        for (var living : caught)
        {
            strike(level, host, temper, living, ChangelingRules.charge());
            living.knockback(CHARGE_THROWS, -heading.x, -heading.z, level.damageSources().source(Changelings.BLOW, host), ChangelingRules.charge());
        }
        if (!caught.isEmpty() || charging == 0 || host.horizontalCollision || overLedge(level, host))
        {
            charging = 0;
            rest = ChangelingRules.REST_TICKS;
            chargeRest = ChangelingRules.CHARGE_REST_TICKS;
            Changelings.turn(host, WALKING);
            if (!caught.isEmpty())
                Changelings.sound(host, VoidHeartSounds.CHANGELING_STRIKE);
        }
    }

    private boolean overLedge(ServerLevel level, Mob host)
    {
        var ahead = host.getBoundingBox().move(heading);
        return level.noCollision(host, ahead.expandTowards(0, -CHARGE_DROP, 0));
    }

    private void strike(ServerLevel level, Mob host, Allele temper, LivingEntity living, float harm)
    {
        float before = living.getHealth();
        if (!living.hurtServer(level, level.damageSources().source(Changelings.BLOW, host), harm))
            return;
        float fed = ChangelingRules.feeds(temper, before - Math.max(living.getHealth(), 0));
        if (fed > 0)
            host.heal(fed);
        var touch = TemperTouch.grown(temper, TerrainFire.shrugsOff(living));
        GlebeTempers.lay(level, null, touch, living);
        GlebeTempers.brought(level, null, touch, living, TemperContact.Source.GRAFT);
    }

    /** Lets its temper out round it: runners behind it and spores over it while it hunts, and what mends the others at any time. */
    private void shed(ServerLevel level, Mob host, Allele temper)
    {
        int every = ChangelingRules.shedsEvery(temper);
        if (every == 0 || ++shed < every)
            return;
        if (temper == Allele.NOURISHING)
        {
            shed = 0;
            for (var other : level.getEntitiesOfClass(Mob.class, host.getBoundingBox().inflate(ChangelingRules.MENDS_REACH),
                    other -> other != host && other.isAlive() && Changelings.holds(other) && other.getHealth() < other.getMaxHealth()))
            {
                other.heal(ChangelingRules.MENDS);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, other.getX(), other.getY(0.7), other.getZ(), 4, 0.4, 0.3, 0.4, 0);
            }
            return;
        }
        if (foe == null || !host.onGround())
            return;
        shed = 0;
        boolean runners = temper == Allele.SNARING;
        FruitBursts.shed(level, runners ? FruitTaste.CLINGING : FruitTaste.DROWSY, runners ? host.position() : host.position().add(0, host.getBbHeight() * 0.7, 0),
                living -> living == foe || Changelings.hunts(level, living));
    }

    /** Two walking at each other each keep to their right, or they would push for ever. */
    private void giveWay(ServerLevel level, Mob host)
    {
        if (level.getEntitiesOfClass(Mob.class, host.getBoundingBox().inflate(MEETS, 0, MEETS), other -> other != host && Changelings.holds(other)).isEmpty())
            return;
        var way = bidden.subtract(host.position()).multiply(1, 0, 1).normalize();
        host.setDeltaMovement(host.getDeltaMovement().add(-way.z * SIDLES, 0, way.x * SIDLES));
    }

    private void idle(ServerLevel level, Mob host)
    {
        if (bidden != null)
        {
            Changelings.turn(host, WALKING);
            if (host.position().distanceToSqr(bidden) < ARRIVES * ARRIVES)
                host.getNavigation().stop();
            else
            {
                if ((host.tickCount + host.getId()) % PATHS_EVERY == 0)
                    host.getNavigation().moveTo(bidden.x, bidden.y, bidden.z, 0, pace(host, WANDERS_AT));
                giveWay(level, host);
            }
            return;
        }
        var parent = level.getNearestPlayer(host.getX(), host.getY(), host.getZ(), ChangelingRules.REGARDS,
                player -> !player.isSpectator() && OvergrowthTruce.get(level).spares(player.getUUID()));
        if (parent != null && host.getSensing().hasLineOfSight(parent))
        {
            host.getNavigation().stop();
            host.getLookControl().setLookAt(parent, 10, 30);
            Changelings.turn(host, REGARDING);
            return;
        }
        Changelings.turn(host, WALKING);
        if (host.getNavigation().isDone() && host.getRandom().nextInt(WANDERS_ODDS) == 0 && host instanceof PathfinderMob walker)
        {
            var spot = LandRandomPos.getPos(walker, 10, 5);
            if (spot != null)
                host.getNavigation().moveTo(spot.x, spot.y, spot.z, pace(host, WANDERS_AT));
        }
    }

    private static double pace(Mob host, double speed)
    {
        return speed / Math.max(host.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.01);
    }

    private static void face(Mob host, Vec3 way)
    {
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        host.setYRot(yaw);
        host.setYBodyRot(yaw);
        host.setYHeadRot(yaw);
    }
}
