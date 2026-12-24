package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Usher;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Votary;
import net.voxelindustry.voidheart.common.content.underway.security.BreachPath;
import net.voxelindustry.voidheart.common.content.underway.security.KickRules;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * Brings a mob sent at an objective, such as a hatch's key or a trawl anchor, through whatever its defenders wall it in with. A walker shut out finds the
 * first wall on the way it would take and batters it down; one with ways of its own, that flies, crawls or crosses walls, goes on as it would and batters
 * what stops it. One that can do neither, the way barred by what nothing breaks or by a moat, sinks away and comes up beside the objective. It goes after
 * a defender who has drawn it off the same way. It holds to the mob griefing rule, without which it only resurfaces.
 */
public final class BatterGoal extends Goal
{
    private static final double SPEED = 1;
    /** How near where it batters from it must stand, as one block wide it may be searched for as two. */
    private static final double AT_STAND = 0.75;
    /** How near a path must end to what it hunts to count as leading there, as its prey may have moved a little since. */
    private static final double SAME_PLACE = 2;
    /** A boulder strikes from further than its body's reach. */
    private static final double BOULDER_REACH = 3;

    private final Mob          mob;
    private final LivingEntity objective;
    private final boolean      walks;

    private List<BlockPos> wall  = List.of();
    private @Nullable Vec3 stand;
    /** The lowest corner of the blocks it takes up at its stand, which its navigation goes by. */
    private BlockPos       corner = BlockPos.ZERO;
    private long           nextLook;
    private int            walking;
    private int            untilBlow;
    private int            struck;
    private int            stuck;
    private double         nearest = Double.MAX_VALUE;
    private @Nullable LivingEntity prey;

    private BatterGoal(Mob mob, LivingEntity objective)
    {
        this.mob = mob;
        this.objective = objective;
        walks = walks(mob);
        // One with ways of its own keeps to them while it batters
        if (walks)
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        // So a wave doesn't look for its way all at once
        nextLook = mob.level().getGameTime() + Math.floorMod(mob.getId() * 7, Battering.LOOK_EVERY);
    }

    /** Sets a mob to batter its way to an objective, if it isn't already. Goals aren't saved, so whoever sends it asks again now and then. */
    public static void attach(Mob mob, LivingEntity objective)
    {
        for (var goal : mob.getGoalSelector().getAvailableGoals())
        {
            if (goal.getGoal() instanceof BatterGoal batter && batter.objective == objective)
                return;
        }
        mob.getGoalSelector().addGoal(0, new BatterGoal(mob, objective));
    }

    private static boolean walks(Mob mob)
    {
        return mob.getNavigation() instanceof GroundPathNavigation && !(mob instanceof CrawlerMonster || mob instanceof MalignantBoulder || mob instanceof Wraith
                                                                       || mob instanceof WraithBeast || mob instanceof Votary || mob instanceof Usher);
    }

    @Override
    public boolean canUse()
    {
        if (!(mob.level() instanceof ServerLevel level) || !hunts() || level.getGameTime() < nextLook)
            return false;
        // One that finds its own way is watched all along
        if (!walks)
            return true;
        if (!mob.onGround() && !mob.isInWater())
            return false;
        nextLook = level.getGameTime() + Battering.LOOK_EVERY;
        var target = mob.getTarget();
        var goal = footing(level, target);
        if (hasReached(target) || isOnItsWay(goal) || BreachPath.isOpen(level, mob, goal, false))
        {
            stuck = 0;
            return false;
        }
        var breach = griefs(level) ? BreachPath.find(level, mob, goal, false) : null;
        if (breach == null)
        {
            shutOut(level, Battering.LOOK_EVERY);
            return false;
        }
        wall = breach.wall();
        corner = breach.stand();
        double half = (int) (mob.getBbWidth() + 1) / 2.0;
        stand = new Vec3(breach.stand().getX() + half, breach.stand().getY(), breach.stand().getZ() + half);
        return true;
    }

    /** @return whether it already follows a path that gets there, rather than one that only strolls about or backs away from what it hunts */
    private boolean isOnItsWay(BlockPos goal)
    {
        var path = mob.getNavigation().getPath();
        return path != null && path.canReach() && !path.isDone() && path.getTarget().closerThan(goal, SAME_PLACE);
    }

    private boolean hunts()
    {
        var target = mob.getTarget();
        return objective.isAlive() && target != null && target.isAlive() && !mob.isNoAi() && !mob.noPhysics;
    }

    @Override
    public boolean canContinueToUse()
    {
        return hunts() && (!walks || stand != null);
    }

    @Override
    public boolean requiresUpdateEveryTick()
    {
        return true;
    }

    @Override
    public void start()
    {
        walking = 0;
        struck = 0;
        untilBlow = Battering.BLOW_EVERY / 2;
        prey = null;
        if (stand != null)
            mob.getNavigation().moveTo(mob.getNavigation().createPath(corner, 0), SPEED);
    }

    @Override
    public void stop()
    {
        if (walks)
            mob.getNavigation().stop();
        letBe();
        stand = null;
    }

    @Override
    public void tick()
    {
        // Running goals tick between the checks that would stop them
        if (!canContinueToUse())
            return;
        var level = (ServerLevel) mob.level();
        if (walks)
            walkUp(level);
        else
            pressOn(level);
    }

    private void walkUp(ServerLevel level)
    {
        // Down, or gone some other way: it looks again at once for what stands behind
        if (isDown(level))
        {
            stand = null;
            nextLook = 0;
            return;
        }
        if (Math.hypot(stand.x - mob.getX(), stand.z - mob.getZ()) > AT_STAND)
        {
            // Its navigation leaves off a little short, so the last of the way is walked straight
            if (mob.getNavigation().isDone())
                mob.getMoveControl().setWantedPosition(stand.x, stand.y, stand.z, SPEED);
            if (++walking > Battering.WALK_TICKS)
            {
                stand = null;
                shutOut(level, Battering.WALK_TICKS);
            }
            return;
        }
        mob.getNavigation().stop();
        blow(level);
    }

    /** Leaves a mob to its own ways, and batters what stands before it once they get it no nearer. */
    private void pressOn(ServerLevel level)
    {
        var target = mob.getTarget();
        double distance = mob.distanceTo(target);
        if (target != prey || hasReached(target) || distance < nearest - Battering.PROGRESS)
        {
            prey = target;
            nearest = distance;
            stuck = 0;
            letBe();
            return;
        }
        stuck++;
        if (stuck >= Battering.STUCK_TICKS && isDown(level))
        {
            letBe();
            if (stuck % Battering.BLOW_EVERY == 0 && griefs(level))
                wall = inTheWay(level, target);
        }
        switch (Battering.next(stuck, !wall.isEmpty()))
        {
            case BATTER -> blow(level);
            case RESURFACE -> shutOut(level, 0);
            case GO_ON ->
            {
            }
        }
    }

    /** @return the blocks a mob would have to go through next to come at its target: those its body meets a step on, or else the first its sight meets in reach */
    private List<BlockPos> inTheWay(ServerLevel level, LivingEntity target)
    {
        var to = target.getBoundingBox().getCenter().subtract(mob.getBoundingBox().getCenter());
        if (to.lengthSqr() < 1.0E-4)
            return List.of();
        var ahead = to.normalize();
        // Walking along the floor it leaves the floor be, unless its target lies under it
        boolean onALevel = Math.abs(to.y) < mob.getBbHeight() / 2 + 1;
        var box = mob.getBoundingBox().deflate(0.05).move(ahead.x, onALevel ? 0 : ahead.y, ahead.z);
        var found = blocks(level, box);
        if (!found.isEmpty())
            return found;
        var eye = mob.getEyePosition();
        var sight = target.getEyePosition().subtract(eye).normalize().scale(Battering.REACH + mob.getBbWidth() / 2);
        var hit = level.clip(new ClipContext(eye, eye.add(sight), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob));
        return hit.getType() == HitResult.Type.BLOCK && BreachPath.gives(level, hit.getBlockPos(), level.getBlockState(hit.getBlockPos()))
               ? List.of(hit.getBlockPos().immutable()) : List.of();
    }

    private static List<BlockPos> blocks(ServerLevel level, AABB box)
    {
        var found = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ)))
        {
            if (BreachPath.gives(level, pos, level.getBlockState(pos)))
                found.add(pos.immutable());
        }
        return found;
    }

    private void blow(ServerLevel level)
    {
        var middle = Vec3.atCenterOf(wall.get(wall.size() / 2));
        mob.getLookControl().setLookAt(middle.x, middle.y, middle.z, 40, 40);
        if (--untilBlow > 0)
            return;
        untilBlow = Battering.BLOW_EVERY;
        int needed = 1;
        for (var pos : wall)
        {
            var state = level.getBlockState(pos);
            if (BreachPath.gives(level, pos, state))
                needed = Math.max(needed, Battering.blows(state.getDestroySpeed(level, pos)));
        }
        mob.swingForAttack(InteractionHand.MAIN_HAND);
        if (++struck < needed)
        {
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, mob.getSoundSource(), 1, 0.7F);
            crack(level, KickRules.cracks(struck, needed));
            return;
        }
        crack(level, -1);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, mob.getSoundSource(), 1, 0.7F);
        // The Daedalus' own walls knit after it, but no one is blamed for its digging
        KnittingWalls.unheard(() ->
        {
            for (var pos : wall)
            {
                if (BreachPath.gives(level, pos, level.getBlockState(pos)))
                    level.destroyBlock(pos, true, mob, Block.UPDATE_LIMIT);
            }
        });
        struck = 0;
        // It is given a moment to go through before it strikes at the next
        stuck = walks ? 0 : Battering.STUCK_TICKS - Battering.BLOW_EVERY;
        nearest = mob.getTarget() == null ? Double.MAX_VALUE : mob.distanceTo(mob.getTarget());
    }

    /** Counts how long it has been shut out with nothing to break, and once that is long enough brings it up on the other side. */
    private void shutOut(ServerLevel level, int ticks)
    {
        stuck += ticks;
        if (stuck < Battering.RESURFACE_TICKS)
            return;
        // With no room beside the objective it tries again before long
        stuck = Resurfacing.resurface(level, mob, objective) ? 0 : Battering.RESURFACE_TICKS - Battering.LOOK_EVERY;
        nearest = Double.MAX_VALUE;
    }

    private boolean hasReached(LivingEntity target)
    {
        if (!mob.getSensing().hasLineOfSight(target))
            return false;
        // An eye circles what it hunts, and those heads work from a distance: seeing it is enough
        if (mob instanceof FloatingEye || mob instanceof Votary || mob instanceof Usher)
            return true;
        return mob.isWithinMeleeAttackRange(target)
               || mob instanceof MalignantBoulder && mob.getBoundingBox().inflate(BOULDER_REACH).intersects(target.getBoundingBox());
    }

    private static boolean griefs(ServerLevel level)
    {
        return level.getGameRules().get(GameRules.MOB_GRIEFING);
    }

    private boolean isDown(ServerLevel level)
    {
        return wall.stream().noneMatch(pos -> BreachPath.gives(level, pos, level.getBlockState(pos)));
    }

    /** The floor under someone, who may be in the middle of a jump. */
    private static BlockPos footing(ServerLevel level, LivingEntity target)
    {
        var pos = target.blockPosition();
        for (int i = 0; i < 3 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); i++)
            pos = pos.below();
        return pos;
    }

    private void letBe()
    {
        if (!wall.isEmpty() && struck > 0)
            crack((ServerLevel) mob.level(), -1);
        wall = List.of();
        struck = 0;
    }

    /** Shows how far each block has cracked, or clears the cracks at -1. Each block's cracks need an id of their own, which no entity has. */
    private void crack(ServerLevel level, int cracks)
    {
        for (int i = 0; i < Math.min(wall.size(), 32); i++)
            level.destroyBlockProgress(-(mob.getId() * 32 + i + 1), wall.get(i), cracks);
    }
}
