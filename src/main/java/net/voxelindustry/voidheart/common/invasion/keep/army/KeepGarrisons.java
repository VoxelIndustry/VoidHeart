package net.voxelindustry.voidheart.common.invasion.keep.army;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBreach;
import net.voxelindustry.voidheart.common.invasion.keep.KeepHolding;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPost;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Mans each loaded keep's posts as {@link KeepGarrison} says, and counts a post's troop fallen when it dies. Each troop carries a tag naming its keep and
 * post, saved with it, so even the clergy, who know nothing of keeps, are counted. A troop gone without dying, as peaceful takes monsters away, is counted
 * fallen once two looks a while apart find its post loaded and nobody of its keep near it.
 */
public final class KeepGarrisons
{
    static final String TAG = "voidheart_keep_post:";
    private static final int EVERY = 20;
    /** How often manned posts are looked over for a troop gone without dying. */
    private static final int MUSTER_EVERY = 20 * 60;
    /** How far from its post a troop is looked for, past its leash. */
    private static final double MUSTER_REACH = KeepTroop.LEASH + 8;
    /** How far round its post one of the clergy wanders, keeping to its hall. */
    private static final int CLERGY_HOME = 5;

    /** Posts found empty once, by keep node and post, waiting for a second look. */
    private static final LongSet MISSING = new LongOpenHashSet();

    private KeepGarrisons()
    {
    }

    public static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD && level.getGameTime() % EVERY == 0)
                tick(level);
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> fell(entity));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> MISSING.clear());
    }

    private static void tick(ServerLevel level)
    {
        var keeps = KeepState.get(level);
        if (keeps.isEmpty() || level.getDifficulty() == Difficulty.PEACEFUL)
            return;
        long now = level.getGameTime();
        boolean muster = now % MUSTER_EVERY == 0;
        for (var keep : keeps.sites())
        {
            if (keep.base() == KeepBreach.NO_BASE || keep.raised() == 0)
                continue;
            var plan = keep.plan();
            if (muster)
                lookOver(level, keep, plan);
            boolean changed = false;
            for (int index : KeepGarrison.toMan(plan, keep.garrison(), keep.raised(), keep.stage(), now, keep.lastReman()))
            {
                var pos = postPos(keep, plan.posts().get(index));
                if (!level.isPositionEntityTicking(pos))
                    continue;
                boolean again = KeepGarrison.state(keep.garrison(), index) != KeepGarrison.NEVER;
                if (again && seen(level, pos))
                    continue;
                if (man(level, keep, plan, index) == null)
                    continue;
                keep.setPost(index, KeepGarrison.MANNED);
                if (again)
                    keep.setLastReman(now);
                changed = true;
            }
            if (changed)
                keeps.changed();
        }
    }

    /** Where feet stand at a post of a keep. */
    public static BlockPos postPos(KeepBreach keep, KeepPost post)
    {
        return new BlockPos(keep.x() + post.x(), keep.base() + post.y(), keep.z() + post.z());
    }

    /** The yaw a post faces, from its compass way: north first, clockwise. */
    public static float yaw(KeepPost post)
    {
        return post.facing() * 90F + 180F;
    }

    /** Stands a post's troop at it now, whatever the keep remembers of it. */
    public static @Nullable Mob man(ServerLevel level, KeepBreach keep, KeepPlan plan, int index)
    {
        var troop = KeepGarrison.troop(plan, index);
        if (troop == null)
            return null;
        var post = plan.posts().get(index);
        var mob = type(troop).create(level, EntitySpawnReason.EVENT);
        if (mob == null)
            return null;
        var pos = postPos(keep, post);
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw(post), 0);
        mob.setYHeadRot(yaw(post));
        mob.setYBodyRot(yaw(post));
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
        mob.setPersistenceRequired();
        mob.addTag(tag(keep.node(), index));
        KeepHolding.stamp(mob, keep);
        if (mob instanceof KeepTroop soldier)
            soldier.setPost(pos, yaw(post));
        else if (mob instanceof KeepEngine engine)
            engine.setPost(pos, yaw(post));
        else
            mob.setHomeTo(pos, CLERGY_HOME);
        level.addFreshEntity(mob);
        return mob;
    }

    public static EntityType<? extends Mob> type(KeepGarrison.Troop troop)
    {
        return switch (troop)
        {
            case GUARD -> VoidHeartEntities.FALLEN_GUARD;
            case HALLEBARDIER -> VoidHeartEntities.FALLEN_HALLEBARDIER;
            case KNIGHT -> VoidHeartEntities.FALLEN_KNIGHT;
            case NOVICE -> VoidHeartEntities.FALLEN_NOVICE;
            case ADEPT -> VoidHeartEntities.FALLEN_ADEPT;
            case ELDER -> VoidHeartEntities.FALLEN_ELDER;
            case BALLISTA -> VoidHeartEntities.KEEP_BALLISTA;
            case TURRET -> VoidHeartEntities.KEEP_TURRET;
        };
    }

    static String tag(long node, int index)
    {
        return TAG + node + ":" + index;
    }

    /** The keep node and post a troop stands for, from its tag, or null for anything else. */
    public static long @Nullable [] postOf(Entity entity)
    {
        for (var tag : entity.entityTags())
        {
            if (!tag.startsWith(TAG))
                continue;
            var parts = tag.substring(TAG.length()).split(":");
            if (parts.length != 2)
                return null;
            try
            {
                return new long[] { Long.parseLong(parts[0]), Integer.parseInt(parts[1]) };
            }
            catch (NumberFormatException e)
            {
                return null;
            }
        }
        return null;
    }

    private static void fell(LivingEntity entity)
    {
        if (!(entity.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD)
            return;
        var at = postOf(entity);
        if (at == null)
            return;
        var keeps = KeepState.get(level);
        var keep = keeps.get(at[0]);
        if (keep == null || KeepHolding.ofEarlier(entity, keep))
            return;
        keep.setPost((int) at[1], KeepGarrison.fell(level.getGameTime()));
        keeps.changed();
    }

    /** Counts fallen the troops of manned posts found missing twice in a row with their posts loaded. */
    private static void lookOver(ServerLevel level, KeepBreach keep, KeepPlan plan)
    {
        var standing = new LongOpenHashSet();
        var area = new AABB(keep.x(), keep.base() - 16, keep.z(), keep.x(), keep.base() + KeepPlan.KEEP_ROOF + 16, keep.z())
                .inflate(KeepPlan.REACH + MUSTER_REACH);
        for (var mob : level.getEntitiesOfClass(Mob.class, area, mob -> postOf(mob) != null))
        {
            var at = postOf(mob);
            if (at[0] == keep.node())
                standing.add(at[1]);
        }
        boolean changed = false;
        for (int index = 0; index < plan.posts().size(); index++)
        {
            if (KeepGarrison.state(keep.garrison(), index) != KeepGarrison.MANNED)
                continue;
            long key = keep.node() * 31 + index;
            if (standing.contains(index) || !level.isPositionEntityTicking(postPos(keep, plan.posts().get(index))))
            {
                MISSING.remove(key);
                continue;
            }
            if (MISSING.add(key))
                continue;
            MISSING.remove(key);
            keep.setPost(index, KeepGarrison.fell(level.getGameTime()));
            changed = true;
        }
        if (changed)
            KeepState.get(level).changed();
    }

    /** Whether a player near enough sees a post, so its troop can't be stood back up there unnoticed. */
    private static boolean seen(ServerLevel level, BlockPos pos)
    {
        var at = Vec3.atCenterOf(pos);
        for (var player : level.players())
        {
            if (player.isSpectator() || player.distanceToSqr(at) > KeepBalance.REMAN_UNSEEN * KeepBalance.REMAN_UNSEEN)
                continue;
            var sight = level.clip(new ClipContext(player.getEyePosition(), at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
            if (sight.getType() == HitResult.Type.MISS || sight.getBlockPos().equals(pos))
                return true;
        }
        return false;
    }

    /** Sends a keep's whole garrison away and forgets it, as the keep is cleared or raised again for review. */
    public static void disband(ServerLevel level, KeepBreach keep)
    {
        var area = new AABB(keep.x(), level.getMinY(), keep.z(), keep.x(), level.getMaxY(), keep.z()).inflate(KeepPlan.REACH + MUSTER_REACH, 0, KeepPlan.REACH + MUSTER_REACH);
        List<Mob> troops = new ArrayList<>(level.getEntitiesOfClass(Mob.class, area, mob ->
        {
            var at = postOf(mob);
            return at != null && at[0] == keep.node();
        }));
        troops.forEach(Entity::discard);
        KeepSortieMarch.disband(level, keep);
        net.voxelindustry.voidheart.common.invasion.keep.wyvern.KeepWyverns.disband(level, keep);
        keep.clearGarrison();
        KeepState.get(level).changed();
    }
}
