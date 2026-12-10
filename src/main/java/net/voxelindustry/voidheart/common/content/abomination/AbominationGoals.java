package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.level.pathfinder.PathType;

import java.util.EnumSet;

/**
 * What a companion does for its maker: keep near them, and turn on whoever hurts them or whatever they strike.
 */
final class AbominationGoals
{
    private AbominationGoals()
    {
    }

    /** Walks back to its maker once it has strayed, and is drawn to their side when left far behind. */
    static final class FollowMaker extends Goal
    {
        private final Abomination   body;
        private       LivingEntity  maker;
        private       int           repath;
        private       float         waterCost;

        FollowMaker(Abomination body)
        {
            this.body = body;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            if (!body.shouldFollowMaker() || body.getTarget() != null)
                return false;
            var owner = body.getOwner();
            if (owner == null || body.distanceToSqr(owner) < sq(AbominationBalance.FOLLOW_START))
                return false;
            maker = owner;
            return true;
        }

        @Override
        public boolean canContinueToUse()
        {
            return body.shouldFollowMaker() && body.getTarget() == null && !body.getNavigation().isDone()
                   && body.distanceToSqr(maker) > sq(AbominationBalance.FOLLOW_STOP);
        }

        @Override
        public void start()
        {
            repath = 0;
            waterCost = body.getPathfindingMalus(PathType.WATER);
            body.setPathfindingMalus(PathType.WATER, 0);
        }

        @Override
        public void stop()
        {
            maker = null;
            body.getNavigation().stop();
            body.setPathfindingMalus(PathType.WATER, waterCost);
        }

        @Override
        public void tick()
        {
            boolean far = body.distanceToSqr(maker) >= sq(AbominationBalance.TELEPORT_DISTANCE);
            if (!far)
                body.getLookControl().setLookAt(maker, 10, body.getMaxHeadXRot());
            if (--repath > 0)
                return;
            repath = adjustedTickDelay(10);
            if (far)
                body.teleportToMaker(maker);
            else
                body.getNavigation().moveTo(maker, 1.1);
        }
    }

    /** Turns on whoever last hurt its maker. */
    static final class DefendMaker extends TargetGoal
    {
        private final Abomination  body;
        private       LivingEntity attacker;
        private       int          timestamp;

        DefendMaker(Abomination body)
        {
            super(body, false);
            this.body = body;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse()
        {
            var owner = body.getOwner();
            if (owner == null || body.isStaying())
                return false;
            var source = owner.getLastDamageSource(100);
            if (source == null || source.is(DamageTypeTags.NO_WOLF_RETALIATION))
                return false;
            attacker = owner.getLastHurtByMob();
            return attacker != null && owner.getLastHurtByMobTimestamp() != timestamp && canAttack(attacker, TargetingConditions.DEFAULT)
                   && body.wantsToAttack(attacker);
        }

        @Override
        public void start()
        {
            mob.setTarget(attacker);
            var owner = body.getOwner();
            if (owner != null)
                timestamp = owner.getLastHurtByMobTimestamp();
            super.start();
        }
    }

    /** Joins in on whatever its maker last struck. */
    static final class AssistMaker extends TargetGoal
    {
        private final Abomination  body;
        private       LivingEntity struck;
        private       int          timestamp;

        AssistMaker(Abomination body)
        {
            super(body, false);
            this.body = body;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse()
        {
            var owner = body.getOwner();
            if (owner == null || body.isStaying())
                return false;
            struck = owner.getLastHurtMob();
            return struck != null && owner.getLastHurtMobTimestamp() != timestamp && canAttack(struck, TargetingConditions.DEFAULT)
                   && body.wantsToAttack(struck);
        }

        @Override
        public void start()
        {
            mob.setTarget(struck);
            var owner = body.getOwner();
            if (owner != null)
                timestamp = owner.getLastHurtMobTimestamp();
            super.start();
        }
    }

    private static double sq(double value)
    {
        return value * value;
    }
}
