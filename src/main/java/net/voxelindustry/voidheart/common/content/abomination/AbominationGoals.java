package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;

import java.util.EnumSet;

/**
 * What a companion does for its maker: keep near them, and turn on whoever hurts them or whatever they strike. A mount keeps near its maker too, but only
 * turns on whoever strikes it or its rider. What a guardian does for its chime: keep
 * near it, and turn on monsters that come into its ring and on whoever strikes it, its maker, a mate or their creatures there. What a labourer does: work
 * its chime's ring, and keep near the chime when there is nothing to do.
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
            // A mount defends whoever rides it rather than its maker
            var owner = body.isMount() ? body.getControllingPassenger() : body.getOwner();
            if (owner == null || body.isStaying() || body.keepsHome())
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
            var owner = body.isMount() ? body.getControllingPassenger() : body.getOwner();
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
            // A mount fights only what strikes it or its rider
            if (owner == null || body.isStaying() || body.keepsHome() || body.isMount())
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

    /** Works its chime's ring while there is work, choosing each chore as the last one ends. */
    static final class Labour extends Goal
    {
        private final Abomination body;

        Labour(Abomination body)
        {
            this.body = body;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse()
        {
            return body.isLabourer() && body.getTarget() == null && !body.isPassenger() && body.chime() != null
                   && body.level() instanceof ServerLevel level && body.labour().choose(level);
        }

        @Override
        public boolean canContinueToUse()
        {
            return body.isLabourer() && body.getTarget() == null && body.chime() != null && body.labour().working();
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick()
        {
            if (body.level() instanceof ServerLevel level)
                body.labour().tick(level);
        }

        @Override
        public void stop()
        {
            if (body.level() instanceof ServerLevel level)
                body.labour().stop(level);
        }
    }

    /** Walks back under its chime when it has strayed, and strolls about it now and then while nothing comes. */
    static final class KeepToChime extends Goal
    {
        private static final int STROLL_CHANCE = 160;

        private final Abomination body;

        KeepToChime(Abomination body)
        {
            this.body = body;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse()
        {
            if (!body.keepsHome() || body.getTarget() != null || body.isPassenger())
                return false;
            var home = body.home();
            if (home == null)
                return false;
            if (body.position().distanceToSqr(home) > sq(AbominationBalance.GUARD_HOME))
                return walkTo(home.x, home.y, home.z);
            if (body.getRandom().nextInt(reducedTickDelay(STROLL_CHANCE)) != 0)
                return false;
            var spot = DefaultRandomPos.getPosTowards(body, (int) AbominationBalance.GUARD_STROLL, 2, home, Math.PI);
            return spot != null && spot.distanceToSqr(home) <= sq(AbominationBalance.GUARD_HOME) && walkTo(spot.x, spot.y, spot.z);
        }

        private boolean walkTo(double x, double y, double z)
        {
            return body.getNavigation().moveTo(x, y, z, 0.9);
        }

        @Override
        public boolean canContinueToUse()
        {
            return body.getTarget() == null && !body.getNavigation().isDone();
        }

        @Override
        public void stop()
        {
            body.getNavigation().stop();
        }
    }

    /** Turns on the nearest monster in its ring that it can see, or anyone there who struck its maker, a mate or one of their creatures. */
    static final class GuardRing extends TargetGoal
    {
        private static final int SEARCH_INTERVAL = 10;

        private final Abomination  body;
        private       LivingEntity found;

        GuardRing(Abomination body)
        {
            super(body, false);
            this.body = body;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse()
        {
            if (!body.isGuardian() || body.getTarget() != null || body.getRandom().nextInt(reducedTickDelay(SEARCH_INTERVAL)) != 0)
                return false;
            if (!(body.level() instanceof ServerLevel level))
                return false;
            var home = body.home();
            if (home == null)
                return false;
            double ring = body.ring();
            var makerId = body.makerId();
            found = null;
            double best = Double.MAX_VALUE;
            for (var candidate : level.getEntitiesOfClass(LivingEntity.class, new AABB(home, home).inflate(ring, ring / 2, ring)))
            {
                if (!candidate.isAlive() || candidate.position().distanceToSqr(home) > ring * ring || !body.wantsToAttack(candidate))
                    continue;
                boolean monster = candidate instanceof Enemy && body.getSensing().hasLineOfSight(candidate);
                boolean struckAlly = makerId != null && struckAlly(level, candidate, makerId);
                if (!monster && !struckAlly || !canAttack(candidate, TargetingConditions.DEFAULT))
                    continue;
                double distance = body.distanceToSqr(candidate);
                if (distance < best)
                {
                    best = distance;
                    found = candidate;
                }
            }
            return found != null;
        }

        private static boolean struckAlly(ServerLevel level, LivingEntity candidate, java.util.UUID makerId)
        {
            var struck = candidate.getLastHurtMob();
            return struck != null && candidate.tickCount - candidate.getLastHurtMobTimestamp() <= AbominationBalance.GUARD_MEMORY
                   && RuneAllies.allied(level, makerId, struck);
        }

        @Override
        public void start()
        {
            mob.setTarget(found);
            super.start();
        }

        @Override
        protected double getFollowDistance()
        {
            return body.guardLeash();
        }
    }

    private static double sq(double value)
    {
        return value * value;
    }
}
