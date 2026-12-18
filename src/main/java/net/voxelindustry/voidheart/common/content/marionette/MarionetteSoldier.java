package net.voxelindustry.voidheart.common.content.marionette;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * A painted toy soldier with a sabre, slow and hard to splinter. Those near each other fall in as one line abreast, march on their foe in step, and swing
 * together on one beat.
 */
public class MarionetteSoldier extends Marionette
{
    private static final int REPATH_TICKS = 10;

    public MarionetteSoldier(EntityType<? extends MarionetteSoldier> type, Level level)
    {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return marionetteAttributes(MarionetteBalance.SOLDIER_HEALTH, MarionetteBalance.SOLDIER_DAMAGE, MarionetteBalance.SOLDIER_SPEED)
                .add(Attributes.ARMOR, MarionetteBalance.SOLDIER_ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, MarionetteBalance.SOLDIER_KNOCKBACK_RESISTANCE);
    }

    @Override
    public MarionetteRig.Kind kind()
    {
        return MarionetteRig.Kind.SOLDIER;
    }

    /** The whole company steps on the house's clock, so a line lurches as one. */
    @Override
    protected long stepClock()
    {
        return level().getGameTime();
    }

    @Override
    protected void registerGoals()
    {
        goalSelector.addGoal(3, new MarchGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.7));
        addIdleGoals(6);
        addPlayerTarget(true);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target)
    {
        super.setTarget(target);
        if (target == null)
            return;
        for (var other : line())
        {
            if (other != this && other.getTarget() == null)
                other.setTarget(target);
        }
    }

    /**
     * The soldiers standing close enough to march as one, this one among them, in the order they keep along the line.
     */
    List<MarionetteSoldier> line()
    {
        var range = MarionetteBalance.FORMATION_RANGE;
        var company = level().getEntitiesOfClass(MarionetteSoldier.class, getBoundingBox().inflate(range), soldier -> soldier.isAlive() && !soldier.isDormant());
        company.sort(Comparator.comparingInt(MarionetteSoldier::getId));
        return company;
    }

    @Override
    protected AABB getAttackBoundingBox(double horizontalExpansion)
    {
        double sabre = MarionetteBalance.SOLDIER_REACH - getBbWidth();
        return super.getAttackBoundingBox(horizontalExpansion).inflate(Math.max(0, sabre / 2), 0, Math.max(0, sabre / 2));
    }

    private final class MarchGoal extends Goal
    {
        private int repathDelay;
        private long lastBeat = -1;

        private MarchGoal()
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
            repathDelay = 0;
        }

        @Override
        public void stop()
        {
            setAggressive(false);
            getNavigation().stop();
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

            if (--repathDelay <= 0)
            {
                repathDelay = REPATH_TICKS;
                var spot = slot(target);
                getNavigation().moveTo(spot.x, spot.y, spot.z, 1);
            }

            long time = level().getGameTime();
            if (time % MarionetteBalance.SWING_BEAT == 0 && time != lastBeat && isWithinMeleeAttackRange(target) && getSensing().hasLineOfSight(target))
            {
                lastBeat = time;
                swingForAttack(InteractionHand.MAIN_HAND);
                playSound(VoidHeartSounds.MARIONETTE_SABRE, 1, 0.9F + random.nextFloat() * 0.2F);
                doHurtTarget((ServerLevel) level(), target);
            }
        }

        /**
         * Its place in the line: abreast of the others across the way to their foe, the first in the middle and the rest out to alternate sides.
         */
        private Vec3 slot(LivingEntity target)
        {
            var line = line();
            int rank = line.indexOf(MarionetteSoldier.this);
            if (line.size() < 2 || rank < 0)
                return target.position();

            var centre = Vec3.ZERO;
            for (var soldier : line)
                centre = centre.add(soldier.position());
            centre = centre.scale(1.0 / line.size());
            var toward = target.position().subtract(centre).multiply(1, 0, 1);
            if (toward.lengthSqr() < 1.0E-4)
                return target.position();
            toward = toward.normalize();
            var across = new Vec3(-toward.z, 0, toward.x);
            int offset = rank == 0 ? 0 : (rank + 1) / 2 * (rank % 2 == 1 ? 1 : -1);
            return target.position().add(across.scale(offset * MarionetteBalance.FORMATION_SPACING));
        }
    }
}
