package net.voxelindustry.voidheart.common.content.underway.security;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.underway.SecurityBalance;
import net.voxelindustry.voidheart.common.content.underway.UnderwayCellBlock;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * Walled in, a machine kicks its way out toward whoever it hunts, or toward someone it hears through the wall. It walks up to the wall, draws its foot back,
 * which is the tell, and kicks. Harder blocks crack first and take more kicks. A wall one block thick goes flying as {@link KickedBlock}s; a thicker one
 * crumbles a layer at a time. It never kicks while an open way leads there, and nothing gives while mobs may not change the world.
 */
class KickGoal extends Goal
{
    private static final double SPEED = 1;
    /** How near where it kicks from it must stand. One block wide but searched for as two, a machine shut in a single block is half a block off each way. */
    private static final double AT_STAND = 0.75;

    private final SecurityMob mob;
    private final boolean     opensDoors;
    private BreachPath.@Nullable Breach breach;
    private @Nullable LivingEntity quarry;
    private long nextLook;
    private int  walking;
    private int  kick;
    private int  kicked;

    /** @param opensDoors whether the machine opens doors by hand, and so has no need to kick them */
    KickGoal(SecurityMob mob, boolean opensDoors)
    {
        this.mob = mob;
        this.opensDoors = opensDoors;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse()
    {
        if (!(mob.level() instanceof ServerLevel level) || !mob.isUnderPressure() || !mob.onGround())
            return false;
        long now = level.getGameTime();
        if (now < nextLook)
            return false;
        nextLook = now + SecurityBalance.KICK_LOOK_EVERY;
        if (!level.getGameRules().get(GameRules.MOB_GRIEFING))
            return false;
        quarry = quarry(level);
        if (quarry == null)
            return false;
        var to = footing(level, quarry);
        if (BreachPath.isOpen(level, mob, to, opensDoors))
            return false;
        breach = BreachPath.find(level, mob, to, opensDoors);
        if (breach == null)
            nextLook = now + SecurityBalance.KICK_GIVE_UP_TICKS;
        return breach != null;
    }

    /** Whom it hunts, or else the nearest player it hears, within its leash either way. */
    private @Nullable LivingEntity quarry(ServerLevel level)
    {
        var target = mob.getTarget();
        if (target != null)
            return target.isAlive() ? target : null;
        Player nearest = null;
        double best = SecurityBalance.KICK_HEARS * SecurityBalance.KICK_HEARS;
        for (var player : level.getEntitiesOfClass(Player.class, mob.getBoundingBox().inflate(SecurityBalance.KICK_HEARS), EntitySelector.NO_CREATIVE_OR_SPECTATOR))
        {
            double distance = mob.distanceToSqr(player);
            if (distance > best || !player.isAlive() || !mob.canAttack(player))
                continue;
            if (mob.post() != null && !player.blockPosition().closerThan(mob.post(), SecurityBalance.AUTOMATON_LEASH))
                continue;
            best = distance;
            nearest = player;
        }
        return nearest;
    }

    /** The floor under someone, who may be in the middle of a jump. */
    private static BlockPos footing(ServerLevel level, LivingEntity quarry)
    {
        var pos = quarry.blockPosition();
        for (int i = 0; i < 3 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); i++)
            pos = pos.below();
        return pos;
    }

    @Override
    public boolean canContinueToUse()
    {
        return breach != null && mob.isUnderPressure();
    }

    /** @return whether it has begun on a wall, from its first kick until the wall is down */
    boolean isKicking()
    {
        return breach != null && (kick > 0 || kicked > 0);
    }

    /** A kick once begun lands. */
    @Override
    public boolean isInterruptable()
    {
        return kick == 0;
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
        kick = 0;
        kicked = 0;
        var stand = breach.stand();
        mob.getNavigation().moveTo(mob.getNavigation().createPath(stand, 0), SPEED);
    }

    @Override
    public void stop()
    {
        mob.getNavigation().stop();
        if (breach != null)
            crack((ServerLevel) mob.level(), breach, -1);
        breach = null;
        quarry = null;
        kick = 0;
    }

    @Override
    public void tick()
    {
        if (breach == null)
            return;
        var level = (ServerLevel) mob.level();
        var way = breach.way();
        if (kick == 0)
        {
            // Down, or gone some other way: it looks again at once for what stands behind
            if (isDown(level, breach))
            {
                breach = null;
                nextLook = 0;
                return;
            }
            var stand = stand(breach.stand());
            double off = Math.hypot(stand.x - mob.getX(), stand.z - mob.getZ());
            if (off > AT_STAND)
            {
                // Its navigation leaves off a little short, so the last of the way is walked straight
                if (mob.getNavigation().isDone())
                    mob.getMoveControl().setWantedPosition(stand.x, stand.y, stand.z, SPEED);
                if (++walking > SecurityBalance.KICK_WALK_TICKS)
                    breach = null;
                return;
            }
            mob.getNavigation().stop();
            mob.showKick();
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.PISTON_CONTRACT, mob.getSoundSource(), 1.0F, 0.7F);
        }
        var middle = mob.getEyePosition().add(way.getStepX() * 4, 0, way.getStepZ() * 4);
        mob.getLookControl().setLookAt(middle.x, middle.y, middle.z, 40, 40);
        mob.setYRot(way.toYRot());
        mob.setYBodyRot(way.toYRot());
        kick++;
        if (kick == SecurityBalance.KICK_WIND_TICKS)
            strike(level, breach);
        else if (kick >= SecurityBalance.KICK_TICKS)
            kick = 0;
    }

    private static boolean isDown(ServerLevel level, BreachPath.Breach breach)
    {
        return breach.wall().stream().noneMatch(pos -> BreachPath.gives(level, pos, level.getBlockState(pos)));
    }

    /** Where the middle of the machine stands when it takes up the blocks from a corner. */
    private Vec3 stand(BlockPos corner)
    {
        double half = (int) (mob.getBbWidth() + 1) / 2.0;
        return new Vec3(corner.getX() + half, corner.getY(), corner.getZ() + half);
    }

    private void strike(ServerLevel level, BreachPath.Breach breach)
    {
        // It knows now where whoever it heard is
        if (mob.getTarget() == null && quarry != null && quarry.isAlive() && mob.canAttack(quarry))
            mob.setTarget(quarry);
        int needed = 1;
        for (var pos : breach.wall())
        {
            var state = level.getBlockState(pos);
            if (BreachPath.gives(level, pos, state))
                needed = Math.max(needed, KickRules.kicks(state.getDestroySpeed(level, pos)));
        }
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.IRON_GOLEM_ATTACK, mob.getSoundSource(), 1.5F, 0.6F);
        if (++kicked < needed)
        {
            level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ANVIL_LAND, mob.getSoundSource(), 0.6F, 0.6F);
            crack(level, breach, KickRules.cracks(kicked, needed));
            return;
        }
        crack(level, breach, -1);
        level.playSound(null, mob.getX(), mob.getY(), mob.getZ(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, mob.getSoundSource(), 1.5F, 0.6F);
        // Which fly is settled before any goes, so what one takes down with it changes nothing for the rest
        var flying = breach.wall().stream().filter(pos -> isThin(level, pos, breach.way())).toList();
        for (var pos : breach.wall())
        {
            // An armed case answers a kick as it does any blow
            if (!BreachPath.gives(level, pos, level.getBlockState(pos)) || UnderwayCellBlock.cook(level, pos, 1))
                continue;
            if (flying.contains(pos))
                KickedBlock.kick(level, mob, pos, breach.way());
            else
                level.destroyBlock(pos, true, mob, Block.UPDATE_LIMIT);
        }
    }

    /** Whether nothing stands behind a block to hold it up. */
    private static boolean isThin(ServerLevel level, BlockPos pos, Direction way)
    {
        var behind = pos.relative(way);
        return level.getBlockState(behind).getCollisionShape(level, behind).isEmpty();
    }

    /** Shows how far each block has cracked, or clears the cracks at -1. Each block's cracks need an id of their own, which no entity has. */
    private void crack(ServerLevel level, BreachPath.Breach breach, int cracks)
    {
        for (int i = 0; i < breach.wall().size(); i++)
            level.destroyBlockProgress(-(mob.getId() * 32 + i + 1), breach.wall().get(i), cracks);
    }
}
