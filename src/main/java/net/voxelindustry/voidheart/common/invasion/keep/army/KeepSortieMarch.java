package net.voxelindustry.voidheart.common.invasion.keep.army;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBreach;
import net.voxelindustry.voidheart.common.invasion.keep.KeepHolding;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Sends each loaded keep's sorties out as {@link KeepSorties} plans them: once someone has stood within its reach a while and its last sortie is long
 * enough gone, a muster forms in its courtyard, marches round its walls to them and fights there, then walks home and falls back into the keep. One sortie
 * of a keep is out at a time, loaded or not: the keep counts its troops out and down as each is killed or falls back in, and those still out long after
 * are taken back once loaded. Its troops carry tags naming their keep and when they set out, saved with them, and their own orders.
 */
public final class KeepSortieMarch
{
    static final String TAG = "voidheart_keep_sortie:";
    static final String SET_OUT = "voidheart_keep_sortie_at:";
    private static final int EVERY = 20;
    /** How far past its reach a keep's sortie is looked for. */
    private static final int STRAY = 64;
    /** How widely a sortie forms in the courtyard. */
    private static final int RANKS = 3;

    private KeepSortieMarch()
    {
    }

    public static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD && level.getGameTime() % EVERY == 0)
                tick(level);
        });
        ServerEntityEvents.ENTITY_UNLOAD.register(KeepSortieMarch::gone);
    }

    /** Counts a sortie's troop down as it is killed or falls back into the keep, not as its ground unloads. */
    private static void gone(Entity entity, ServerLevel level)
    {
        var reason = entity.getRemovalReason();
        if (reason == null || !reason.shouldDestroy())
            return;
        long node = tagged(entity, TAG);
        if (node == Long.MIN_VALUE)
            return;
        var keeps = KeepState.get(level);
        var keep = keeps.get(node);
        if (keep == null || keep.sortieOut() <= 0 || setOut(entity) != keep.lastSortie())
            return;
        keep.setSortieOut(keep.sortieOut() - 1);
        keeps.changed();
    }

    /** The number after a tag's prefix on an entity, or {@link Long#MIN_VALUE} without one. */
    private static long tagged(Entity entity, String prefix)
    {
        for (var tag : entity.entityTags())
        {
            if (!tag.startsWith(prefix))
                continue;
            try
            {
                return Long.parseLong(tag.substring(prefix.length()));
            }
            catch (NumberFormatException ignored)
            {
                return Long.MIN_VALUE;
            }
        }
        return Long.MIN_VALUE;
    }

    /** When a troop's sortie set out, or its keep's last sortie for one that set out before this was kept. */
    private static long setOut(Entity entity)
    {
        return tagged(entity, SET_OUT);
    }

    /** Takes back what is loaded of a keep's sorties past their time, or of one before its last. */
    private static void takeBackOverdue(ServerLevel level, KeepBreach keep, long now)
    {
        for (var mob : members(level, keep))
        {
            long setOut = setOut(mob);
            if (setOut == Long.MIN_VALUE)
                setOut = keep.lastSortie();
            if (setOut != keep.lastSortie() || KeepSorties.overdue(now, setOut))
                mob.discard();
        }
    }

    private static void tick(ServerLevel level)
    {
        var keeps = KeepState.get(level);
        if (keeps.isEmpty() || level.getDifficulty() == Difficulty.PEACEFUL)
            return;
        long now = level.getGameTime();
        for (var keep : keeps.all())
        {
            if (keep.base() == KeepBreach.NO_BASE || !KeepSorties.sallies(keep.stage()))
                continue;
            takeBackOverdue(level, keep, now);
            var plan = KeepPlan.of(keep.seed());
            if (!level.isPositionEntityTicking(musterPos(keep, plan)))
                continue;
            var target = KeepSorties.choose(keep.x(), keep.z(), keep.stage(), places(level));
            if (target == null)
            {
                keep.setNoticedFrom(-1);
                continue;
            }
            if (keep.noticedFrom() < 0)
                keep.setNoticedFrom(now);
            if (!KeepSorties.due(now, keep.lastSortie(), keep.noticedFrom()) || !KeepSorties.lastIsOver(now, keep.lastSortie(), keep.sortieOut())
                    || !members(level, keep).isEmpty())
                continue;
            launch(level, keep, plan, target);
            keeps.changed();
        }
    }

    /** The columns of everyone a sortie goes for. */
    private static List<int[]> places(ServerLevel level)
    {
        var places = new ArrayList<int[]>();
        for (var player : level.players())
        {
            if (hunted(player))
                places.add(new int[] { player.getBlockX(), player.getBlockZ() });
        }
        return places;
    }

    private static boolean hunted(ServerPlayer player)
    {
        return player.isAlive() && !player.isSpectator() && !player.isCreative();
    }

    /** Where a keep's sorties form, feet on its courtyard. */
    public static BlockPos musterPos(KeepBreach keep, KeepPlan plan)
    {
        var muster = plan.muster();
        return new BlockPos(keep.x() + muster[0], keep.base() + muster[1], keep.z() + muster[2]);
    }

    /** Forms a sortie of a keep against a column now, whatever its clock says, and sounds its horn. */
    public static List<Mob> launch(ServerLevel level, KeepBreach keep, KeepPlan plan, int[] target)
    {
        long now = level.getGameTime();
        var way = KeepSorties.plan(plan, keep.x(), keep.z(), target);
        var muster = KeepSorties.muster(keep.stage());
        var types = new ArrayList<EntityType<? extends Mob>>();
        if (muster.ram())
            types.add(VoidHeartEntities.KEEP_SIEGE_RAM);
        for (var troop : muster.troops())
            types.add(KeepGarrisons.type(troop));
        for (int i = 0; i < muster.sappers(); i++)
            types.add(VoidHeartEntities.KEEP_SAPPER);

        var at = musterPos(keep, plan);
        var keepColumn = new BlockPos(keep.x(), keep.base(), keep.z());
        var targetPos = new BlockPos(target[0], at.getY(), target[1]);
        var out = plan.outward();
        float yaw = (float) Math.toDegrees(Math.atan2(out[2], out[0])) - 90;
        var sortie = new ArrayList<Mob>();
        for (int i = 0; i < types.size(); i++)
        {
            var mob = types.get(i).create(level, EntitySpawnReason.EVENT);
            if (mob == null)
                continue;
            int across = i % RANKS - RANKS / 2;
            int back = i / RANKS;
            // Ranks across the way out, the first nearest the gate
            double x = at.getX() + 0.5 - out[0] * back * 2 + out[2] * across * 1.5;
            double z = at.getZ() + 0.5 - out[2] * back * 2 - out[0] * across * 1.5;
            mob.snapTo(x, at.getY(), z, yaw, 0);
            mob.setYHeadRot(yaw);
            mob.setYBodyRot(yaw);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
            mob.setPersistenceRequired();
            mob.addTag(TAG + keep.node());
            mob.addTag(SET_OUT + now);
            KeepHolding.stamp(mob, keep);
            if (mob instanceof KeepTroop troop)
                troop.setOrders(SortieOrders.of(keep.node(), keepColumn, targetPos, way, now));
            level.addFreshEntity(mob);
            sortie.add(mob);
        }
        keep.setLastSortie(now);
        keep.setSortieOut(sortie.size());
        keep.setNoticedFrom(-1);
        KeepState.get(level).changed();
        level.playSound(null, at, VoidHeartSounds.KEEP_SORTIE_HORN, SoundSource.HOSTILE, 8, 1);
        return sortie;
    }

    /** Sends a keep's sortie home now, wherever it stands. */
    public static int recall(ServerLevel level, KeepBreach keep)
    {
        int recalled = 0;
        for (var mob : members(level, keep))
        {
            if (mob instanceof KeepTroop troop && troop.orders() != null)
            {
                troop.orders().goHome();
                troop.setTarget(null);
                recalled++;
            }
        }
        return recalled;
    }

    /** A keep's sortie, those of it loaded. */
    public static List<Mob> members(ServerLevel level, KeepBreach keep)
    {
        int reach = KeepSorties.reach(keep.stage()) + STRAY;
        var area = new AABB(keep.x(), level.getMinY(), keep.z(), keep.x(), level.getMaxY(), keep.z()).inflate(reach, 0, reach);
        String tag = TAG + keep.node();
        return level.getEntitiesOfClass(Mob.class, area, mob -> mob.isAlive() && mob.entityTags().contains(tag));
    }

    /** Sends a keep's sortie away, and the charges they set, as the keep is cleared or raised again for review. */
    public static void disband(ServerLevel level, KeepBreach keep)
    {
        members(level, keep).forEach(Entity::discard);
        keep.setSortieOut(0);
        int reach = KeepSorties.reach(keep.stage()) + STRAY;
        var area = new AABB(keep.x(), level.getMinY(), keep.z(), keep.x(), level.getMaxY(), keep.z()).inflate(reach, 0, reach);
        // Only its own: another keep's sapper may have set one within reach
        level.getEntitiesOfClass(SapperCharge.class, area, charge -> charge.keep().getX() == keep.x() && charge.keep().getZ() == keep.z())
                .forEach(Entity::discard);
    }

    /** Whom a sortie fighting round a place takes up next: the nearest it hunts, seen or not. */
    public static @Nullable ServerPlayer foeNear(ServerLevel level, BlockPos around)
    {
        ServerPlayer nearest = null;
        double best = KeepBalance.SORTIE_HUNT * KeepBalance.SORTIE_HUNT;
        var centre = Vec3.atBottomCenterOf(around);
        for (var player : level.players())
        {
            if (!hunted(player))
                continue;
            double dx = player.getX() - centre.x;
            double dz = player.getZ() - centre.z;
            double distance = dx * dx + dz * dz;
            if (distance <= best)
            {
                best = distance;
                nearest = player;
            }
        }
        return nearest;
    }
}
