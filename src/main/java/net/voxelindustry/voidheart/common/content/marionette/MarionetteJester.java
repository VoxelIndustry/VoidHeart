package net.voxelindustry.voidheart.common.content.marionette;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.content.mob.WardedPaths;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.EnumSet;
import java.util.OptionalDouble;

/**
 * A jester with four strings and a knife in each hand. It hangs high, near where its strings fade into the dark, and throws knives from there; anyone who comes
 * within a few blocks sees it drop to the floor to strike and be drawn back up. It hangs lower for each string it loses.
 */
public class MarionetteJester extends Marionette
{
    public MarionetteJester(EntityType<? extends MarionetteJester> type, Level level)
    {
        super(type, level);
        setNoGravity(true);
        moveControl = new JerkyFlight(this);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return marionetteAttributes(MarionetteBalance.JESTER_HEALTH, MarionetteBalance.JESTER_DAMAGE, MarionetteBalance.JESTER_SPEED)
                .add(Attributes.FLYING_SPEED, MarionetteBalance.JESTER_FLYING_SPEED);
    }

    @Override
    public MarionetteRig.Kind kind()
    {
        return MarionetteRig.Kind.JESTER;
    }

    @Override
    protected PathNavigation createNavigation(Level level)
    {
        var navigation = WardedPaths.flying(this, level);
        navigation.setCanOpenDoors(false);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(2, new DropGoal());
        goalSelector.addGoal(3, new HangGoal());
        goalSelector.addGoal(5, new HoldHeightGoal());
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    protected boolean isHeldInPlace()
    {
        return true;
    }

    /**
     * How high it hangs over the floor below {@code x, z} near {@code y}, kept under any ceiling: or empty when there is no floor near enough to be let down to.
     */
    OptionalDouble hangY(double x, double y, double z)
    {
        var floor = floorBelow(x, y + 1, z);
        if (floor.isEmpty())
            return OptionalDouble.empty();
        double hang = floor.getAsDouble() + MarionetteBalance.HANG_HEIGHT - MarionetteBalance.HANG_DROP_PER_CUT * MarionetteRig.cutCount(cutMask());
        double ceiling = ceilingOver(level(), new Vec3(x, floor.getAsDouble() + 0.5, z), hang + getBbHeight() + 1);
        if (Double.isFinite(ceiling))
            hang = Math.min(hang, ceiling - getBbHeight() - MarionetteBalance.HANG_CLEARANCE);
        return OptionalDouble.of(Math.max(hang, floor.getAsDouble()));
    }

    OptionalDouble floorBelow(double x, double y, double z)
    {
        var pos = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        for (int i = 0; i <= MarionetteBalance.FLOOR_SEARCH + 3; i++, pos.move(0, -1, 0))
        {
            var shape = level().getBlockState(pos).getCollisionShape(level(), pos, CollisionContext.empty());
            if (!shape.isEmpty())
                return OptionalDouble.of(pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y));
        }
        return OptionalDouble.empty();
    }

    private void flyTo(double x, double y, double z, double speed)
    {
        getMoveControl().setWantedPosition(x, y, z, speed);
    }

    /**
     * With no foe, it is drawn back up to its height over wherever it stands.
     */
    private final class HoldHeightGoal extends Goal
    {
        private HoldHeightGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            if (getTarget() != null)
                return false;
            var hang = hangY(getX(), getY(), getZ());
            return hang.isPresent() && Math.abs(hang.getAsDouble() - getY()) > 0.3;
        }

        @Override
        public void start()
        {
            hangY(getX(), getY(), getZ()).ifPresent(y -> flyTo(getX(), y, getZ(), 0.6));
        }

        @Override
        public boolean canContinueToUse()
        {
            return getMoveControl().hasWanted() && getTarget() == null;
        }
    }

    /**
     * Keeps its distance from its foe up high and throws knives at it.
     */
    private final class HangGoal extends Goal
    {
        private int knifeDelay = MarionetteBalance.KNIFE_INTERVAL / 2;
        private int moveDelay;
        private int strafe = 1;

        private HangGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            var target = getTarget();
            return target != null && target.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            setAggressive(true);
            moveDelay = 0;
        }

        @Override
        public void stop()
        {
            setAggressive(false);
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            var target = getTarget();
            if (target == null)
                return;
            getLookControl().setLookAt(target, 30, 30);

            if (--moveDelay <= 0)
            {
                moveDelay = 10 + random.nextInt(10);
                if (random.nextInt(4) == 0)
                    strafe = -strafe;
                keepDistance(target);
            }

            if (--knifeDelay <= 0 && getSensing().hasLineOfSight(target))
            {
                knifeDelay = MarionetteBalance.KNIFE_INTERVAL;
                throwKnife(target);
            }
        }

        private void keepDistance(LivingEntity target)
        {
            var away = position().subtract(target.position()).multiply(1, 0, 1);
            double distance = away.length();
            if (distance < 1.0E-3)
                away = new Vec3(1, 0, 0);
            else
                away = away.scale(1 / distance);
            double wanted = Mth.clamp(distance, MarionetteBalance.KEEP_MIN, MarionetteBalance.KEEP_MAX);
            var across = new Vec3(-away.z, 0, away.x).scale(strafe * 1.5);
            var spot = target.position().add(away.scale(wanted)).add(across);
            var hang = hangY(spot.x, Math.max(target.getY(), getY() - MarionetteBalance.HANG_HEIGHT), spot.z);
            if (hang.isEmpty())
            {
                // No floor to be let down to there: it won't swing out over the gap
                strafe = -strafe;
                hang = hangY(getX(), getY(), getZ());
                spot = position();
            }
            if (hang.isPresent())
                flyTo(spot.x, hang.getAsDouble(), spot.z, 1);
        }
    }

    private void throwKnife(LivingEntity target)
    {
        if (!(level() instanceof ServerLevel level))
            return;
        swingForAttack(random.nextBoolean() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
        var from = new Vec3(getX(), getY() + 1.1, getZ());
        var knife = new MarionetteKnife(level, this, target, from);
        double dx = target.getX() - from.x;
        double dz = target.getZ() - from.z;
        double dy = target.getY(0.5) - from.y;
        double flat = Math.sqrt(dx * dx + dz * dz);
        double ticks = flat / MarionetteBalance.KNIFE_SPEED;
        // Aimed high by as far as it will fall on the way
        dy += 0.5 * MarionetteBalance.KNIFE_GRAVITY * ticks * ticks;
        knife.shoot(dx, dy, dz, MarionetteBalance.KNIFE_SPEED, MarionetteBalance.KNIFE_INACCURACY);
        level.addFreshEntity(knife);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.MARIONETTE_KNIFE_THROW, SoundSource.HOSTILE, 1, 0.9F + random.nextFloat() * 0.3F);
    }

    /**
     * Drops to the floor to strike whoever comes close, then is drawn back up.
     */
    private final class DropGoal extends Goal
    {
        private long readyAt;
        private int ticks;
        private boolean struck;

        private DropGoal()
        {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            // Timed by the clock, since a goal not running is only asked every other tick
            if (level().getGameTime() < readyAt)
                return false;
            var target = getTarget();
            return target != null && target.isAlive() && horizontalDistanceTo(target) < MarionetteBalance.DROP_RANGE && getSensing().hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse()
        {
            var target = getTarget();
            return !struck && ticks < MarionetteBalance.DROP_MAX_TICKS && target != null && target.isAlive();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void start()
        {
            ticks = 0;
            struck = false;
            setAggressive(true);
            playSound(VoidHeartSounds.MARIONETTE_DROP, 1, 1);
        }

        @Override
        public void stop()
        {
            readyAt = level().getGameTime() + MarionetteBalance.DROP_COOLDOWN;
            hangY(getX(), getY(), getZ()).ifPresent(y -> flyTo(getX(), y, getZ(), 1.4));
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            ticks++;
            var target = getTarget();
            if (target == null)
                return;
            getLookControl().setLookAt(target, 30, 30);
            var floor = floorBelow(target.getX(), target.getY() + 0.5, target.getZ());
            double y = floor.isPresent() ? floor.getAsDouble() : target.getY();
            flyTo(target.getX(), y, target.getZ(), 2.2);

            if (distanceToSqr(target) < MarionetteBalance.JESTER_REACH * MarionetteBalance.JESTER_REACH)
            {
                struck = true;
                swingForAttack(InteractionHand.MAIN_HAND);
                doHurtTarget((ServerLevel) level(), target);
            }
        }
    }

    private double horizontalDistanceTo(LivingEntity target)
    {
        double dx = target.getX() - getX();
        double dz = target.getZ() - getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /**
     * Flies in lurches like the others walk, slower for each string it has lost.
     */
    private static final class JerkyFlight extends FlyingMoveControl<MarionetteJester>
    {
        private JerkyFlight(MarionetteJester jester)
        {
            super(jester, 20, true);
        }

        @Override
        public void tick()
        {
            double wanted = speedModifier;
            speedModifier = wanted * mob.stepPulse() * MarionetteRig.speedShare(mob.kind(), mob.cutMask());
            super.tick();
            speedModifier = wanted;
        }
    }
}
