package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeYields;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import org.jspecify.annotations.Nullable;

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
            var owner = body.followed();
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
            var owner = body.isMount() ? body.getControllingPassenger() : body.followed();
            if (owner == null || !body.followsMaker())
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
            var owner = body.isMount() ? body.getControllingPassenger() : body.followed();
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
            var owner = body.followed();
            // A mount fights only what strikes it or its rider
            if (owner == null || !body.followsMaker() || body.isMount())
                return false;
            struck = owner.getLastHurtMob();
            return struck != null && owner.getLastHurtMobTimestamp() != timestamp && canAttack(struck, TargetingConditions.DEFAULT)
                   && body.wantsToAttack(struck);
        }

        @Override
        public void start()
        {
            mob.setTarget(struck);
            var owner = body.followed();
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
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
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

    /** A wounded Flesh creature's: walks to the nearest ripe Nourishing glebe cell of its maker's covenant and grazes it to mend. */
    static final class Graze extends Goal
    {
        private final Abomination body;
        private @Nullable BlockPos pasture;
        private int lookIn;

        Graze(Abomination body)
        {
            this.body = body;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean hungry()
        {
            return body.design().form() == FrameForm.FLESH && body.getHealth() < body.getMaxHealth() * GlebeBalance.GRAZE_BELOW && body.getTarget() == null
                   && !body.isPassenger() && body.getControllingPassenger() == null && body.movement() != MovementStance.STAY;
        }

        @Override
        public boolean canUse()
        {
            if (lookIn-- > 0 || !hungry() || !(body.level() instanceof ServerLevel level))
                return false;
            lookIn = reducedTickDelay(GlebeBalance.GRAZE_LOOK_TICKS);
            pasture = GlebeYields.pasture(level, body.blockPosition(), GlebeBalance.GRAZE_REACH, body.makerId());
            return pasture != null;
        }

        @Override
        public boolean canContinueToUse()
        {
            // Its maker may have parted from the planter while it walked there
            return pasture != null && hungry() && body.level() instanceof ServerLevel level && GlebeYields.mayGraze(level, pasture, body.makerId());
        }

        @Override
        public void start()
        {
            if (pasture != null)
                body.getNavigation().moveTo(pasture.getX() + 0.5, pasture.getY(), pasture.getZ() + 0.5, 1);
        }

        @Override
        public boolean requiresUpdateEveryTick()
        {
            return true;
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            if (pasture == null || !(body.level() instanceof ServerLevel level))
                return;
            body.getLookControl().setLookAt(pasture.getX() + 0.5, pasture.getY() + 0.5, pasture.getZ() + 0.5);
            double reach = body.getBbWidth() / 2 + GlebeBalance.GRAZE_MOUTH;
            if (body.position().distanceToSqr(Vec3.atBottomCenterOf(pasture)) > reach * reach + 1)
            {
                if (body.getNavigation().isDone())
                    pasture = null;
                return;
            }
            body.getNavigation().stop();
            if (GlebeYields.graze(level, pasture, body.makerId()))
            {
                body.heal(body.getMaxHealth() * GlebeBalance.GRAZE_MEND);
                body.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
            }
            pasture = null;
        }

        @Override
        public void stop()
        {
            pasture = null;
            body.getNavigation().stop();
        }
    }

    /** Walks back under its chime, or to where it was told to wander, when it has strayed, and strolls about there now and then while nothing comes. */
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
            if (body.getTarget() != null || body.isPassenger())
                return false;
            var home = body.roamCenter();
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

    /**
     * A guardian's, or an Aggressive labourer's: turns on the nearest monster in its ring that it can see while Aggressive, or anyone there who struck its
     * maker, a mate or one of their creatures.
     */
    static final class GuardRing extends TargetGoal
    {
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
            boolean aggressive = body.combat() == CombatStance.AGGRESSIVE;
            if (!(body.isGuardian() || body.isLabourer() && aggressive) || body.getTarget() != null
                || body.getRandom().nextInt(reducedTickDelay(body.searchInterval())) != 0)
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
                boolean monster = aggressive && Abomination.stirring(candidate) && (body.sees(candidate) || body.hears(candidate));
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

    /** Turns on whoever struck it, and calls into the fight only the fellow creatures that answer it. */
    static final class Alarm extends HurtByTargetGoal
    {
        private final Abomination body;

        Alarm(Abomination body)
        {
            super(body);
            this.body = body;
            setAlertOthers();
        }

        @Override
        protected void alertOther(Mob other, LivingEntity hurtBy)
        {
            if (other instanceof Abomination fellow && fellow.answersAlarmOf(body))
                super.alertOther(other, hurtBy);
        }
    }

    /** A follower's or wanderer's watch for the nearest foe in reach that it would turn on unbidden. An unridden mount keeps one only while Aggressive. */
    private abstract static class Lookout extends TargetGoal
    {
        final   Abomination  body;
        private LivingEntity found;

        Lookout(Abomination body)
        {
            super(body, false);
            this.body = body;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        abstract boolean keepsWatch();

        /** Whether this foe is one to turn on, its maker standing by when it follows them, or none while it wanders. */
        abstract boolean threat(@Nullable LivingEntity owner, Vec3 anchor, LivingEntity candidate);

        @Override
        public boolean canUse()
        {
            boolean mountKeepsWatch = !body.isMount() || body.combat() == CombatStance.AGGRESSIVE && !body.isVehicle();
            if (!keepsWatch() || body.keepsHome() || !mountKeepsWatch || body.isStaying() || body.getTarget() != null
                || body.getRandom().nextInt(reducedTickDelay(body.searchInterval())) != 0)
                return false;
            var owner = body.followsMaker() ? body.followed() : null;
            var anchor = owner != null ? owner.position() : body.roamCenter();
            if (anchor == null)
                return false;
            double range = body.getAttributeValue(Attributes.FOLLOW_RANGE);
            found = null;
            double best = Double.MAX_VALUE;
            for (var candidate : body.level().getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(range, range / 2, range)))
            {
                if (!candidate.isAlive() || !threat(owner, anchor, candidate) || !body.wantsToAttack(candidate) || !canAttack(candidate, TargetingConditions.DEFAULT))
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

        @Override
        public void start()
        {
            mob.setTarget(found);
            super.start();
        }
    }

    /** With Vigil, turns on a monster set on its maker or on it before the first blow lands. */
    static final class Watch extends Lookout
    {
        Watch(Abomination body)
        {
            super(body);
        }

        @Override
        boolean keepsWatch()
        {
            return body.design().has(OrganStop.VIGIL);
        }

        @Override
        boolean threat(@Nullable LivingEntity owner, Vec3 anchor, LivingEntity candidate)
        {
            return candidate instanceof Mob mob && (owner != null && mob.getTarget() == owner || mob.getTarget() == body)
                   && (body.sees(candidate) || body.hears(candidate));
        }
    }

    /** With Ferocity or while Aggressive, strays from its maker's side, or where it wanders, after any monster it sees, as far as its chase allows. */
    static final class Hunt extends Lookout
    {
        Hunt(Abomination body)
        {
            super(body);
        }

        @Override
        boolean keepsWatch()
        {
            return body.design().has(OrganStop.FEROCITY) || body.combat() == CombatStance.AGGRESSIVE;
        }

        @Override
        boolean threat(@Nullable LivingEntity owner, Vec3 anchor, LivingEntity candidate)
        {
            return Abomination.stirring(candidate) && body.sees(candidate) && candidate.position().distanceTo(anchor) <= body.stats().chaseRange();
        }
    }

    /**
     * With horns, lowers its head at a foe a run-up away in a clear line, stands a moment, then runs straight at where it was and strikes the first foe it
     * meets, throwing it. A wall it runs into ends the run.
     */
    static final class Ram extends Goal
    {
        private final Abomination  body;
        private       LivingEntity target;
        private       Vec3         heading = Vec3.ZERO;
        private       int          ticks;
        private       boolean      done;

        Ram(Abomination body)
        {
            this.body = body;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            if (!body.ramReady() || body.isVehicle() || body.isPassenger() || !body.onGround())
                return false;
            var foe = body.getTarget();
            if (foe == null || !foe.isAlive())
                return false;
            double distance = body.distanceTo(foe);
            if (distance < AbominationBalance.RAM_MIN || distance > AbominationBalance.RAM_MAX || !body.getSensing().hasLineOfSight(foe))
                return false;
            target = foe;
            return clearRun(foe);
        }

        /** Whether nothing stands in the way of its body at knee height, all the way to the foe. */
        private boolean clearRun(LivingEntity foe)
        {
            var from = body.position().add(0, Math.min(1, body.getBbHeight() / 2), 0);
            var to = new Vec3(foe.getX(), from.y, foe.getZ());
            return body.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body)).getType() == HitResult.Type.MISS;
        }

        @Override
        public boolean canContinueToUse()
        {
            return !done && ticks < AbominationBalance.RAM_WINDUP + AbominationBalance.RAM_RUN && target.isAlive() && !body.isStunned();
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
            done = false;
            body.getNavigation().stop();
            body.setRamming(true);
        }

        @Override
        public void tick()
        {
            // Running goals tick between the checks that would stop them, so nothing may start once this goal is due to stop
            if (!canContinueToUse())
                return;
            ticks++;
            if (ticks <= AbominationBalance.RAM_WINDUP)
            {
                // It squares up to where the foe stands now, and keeps that line once it runs
                var toward = new Vec3(target.getX() - body.getX(), 0, target.getZ() - body.getZ());
                if (toward.lengthSqr() > 1.0E-4)
                    heading = toward.normalize();
                body.getLookControl().setLookAt(target, 30, 30);
                face();
                return;
            }
            face();
            var motion = body.getDeltaMovement();
            body.setDeltaMovement(heading.x * AbominationBalance.RAM_SPEED, motion.y, heading.z * AbominationBalance.RAM_SPEED);
            if (!(body.level() instanceof ServerLevel level))
                return;
            // Only its foe or a monster stops the run: a bystander it brushes past, a villager, a beast or a stranger, is no foe
            for (var foe : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(0.4),
                    foe -> foe != body && foe.isAlive() && (foe == target || foe instanceof Enemy || Changelings.hostile(foe)) && body.wantsToAttack(foe)))
            {
                body.ramInto(level, foe, heading);
                done = true;
                return;
            }
            if (body.horizontalCollision)
                done = true;
        }

        private void face()
        {
            float yaw = (float) (Math.atan2(heading.z, heading.x) * (180 / Math.PI)) - 90;
            body.setYRot(yaw);
            body.setYBodyRot(yaw);
            body.setYHeadRot(yaw);
        }

        @Override
        public void stop()
        {
            body.setRamming(false);
            body.startRamCooldown();
            target = null;
        }
    }

    private static double sq(double value)
    {
        return value * value;
    }
}
