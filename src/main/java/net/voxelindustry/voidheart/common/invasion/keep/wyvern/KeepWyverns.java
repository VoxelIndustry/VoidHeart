package net.voxelindustry.voidheart.common.invasion.keep.wyvern;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBreach;
import net.voxelindustry.voidheart.common.invasion.keep.KeepHolding;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPost;
import net.voxelindustry.voidheart.common.invasion.keep.KeepState;
import net.voxelindustry.voidheart.common.invasion.keep.army.FallenKnight;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrisons;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds and sends out each loaded keep's Wyverns as {@link WyvernBays} says: in each bay due, a Wyvern stands growing from its frame, then flies out with a
 * Knight on its back, and once downed its bay builds it again. Its Wyverns are never saved, so a bay whose Wyvern flies but isn't loaded sends it out again
 * as its hangar is next loaded. Each Wyvern and its Knight carry a tag naming their keep and bay, so they crumble with the keep.
 */
public final class KeepWyverns
{
    public static final String TAG = "voidheart_keep_wyvern:";
    private static final int EVERY = 20;
    /** How far from its bay a Knight that jumped clear is looked for, to ride the bay's next Wyvern. */
    private static final double KNIGHT_REACH = 24;

    private KeepWyverns()
    {
    }

    public static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD && level.getGameTime() % EVERY == 0)
                tick(level);
        });
    }

    private static void tick(ServerLevel level)
    {
        var keeps = KeepState.get(level);
        if (keeps.isEmpty())
            return;
        for (var keep : List.copyOf(keeps.all()))
        {
            if (keep.base() == KeepBreach.NO_BASE || keep.raised() == 0)
                continue;
            if (work(level, keep, clock(keep)))
                keeps.changed();
        }
    }

    /** The keep's clock in ticks, which its bays build on, so a hangar left unloaded builds at the keep's pace, not the world's. */
    static long clock(KeepBreach keep)
    {
        return (long) (keep.progress() * 20 * 60);
    }

    /** Settles and works a keep's bays; tells whether it has more to remember. */
    private static boolean work(ServerLevel level, KeepBreach keep, long now)
    {
        var plan = keep.plan();
        var bays = bays(plan);
        int due = WyvernBays.due(keep.stage(), keep.outposts());
        boolean changed = false;
        for (int bay = 0; bay < bays.size(); bay++)
        {
            var post = plan.posts().get(bays.getInt(bay));
            long state = keep.wyvern(bay);
            long settled = WyvernBays.settle(state, bay, due, post.piece() < keep.raised(), now);
            if (settled != state)
            {
                keep.setWyvern(bay, settled);
                changed = true;
            }
            var pos = KeepGarrisons.postPos(keep, post);
            if (!level.isPositionEntityTicking(pos))
                continue;
            var wyvern = find(level, keep, bay);
            if (WyvernBays.isBuilding(settled))
            {
                if (wyvern == null)
                    wyvern = stand(level, keep, bay, post);
                if (wyvern == null || wyvern.phase() != Wyvern.Phase.ASSEMBLING)
                    continue;
                wyvern.assemble(WyvernBays.built(settled, now));
                if (WyvernBays.ready(settled, now))
                {
                    send(level, keep, bay, wyvern);
                    changed = true;
                }
            }
            else if (settled == WyvernBays.FLYING && wyvern == null)
            {
                var again = stand(level, keep, bay, post);
                if (again != null)
                    send(level, keep, bay, again);
            }
        }
        return changed;
    }

    /** The plan's hangar bays, in order: the posts of its kind. */
    public static IntList bays(KeepPlan plan)
    {
        var out = new IntArrayList();
        for (int index = 0; index < plan.posts().size(); index++)
        {
            if (plan.posts().get(index).kind() == KeepPost.Kind.WYVERN_BAY)
                out.add(index);
        }
        return out;
    }

    /** The bay's Wyvern, loaded and not downed. */
    public static @Nullable Wyvern find(ServerLevel level, KeepBreach keep, int bay)
    {
        for (var wyvern : level.getEntities(VoidHeartEntities.WYVERN, wyvern -> wyvern.keepNode() == keep.node() && wyvern.bay() == bay && !wyvern.isDowned()))
            return wyvern;
        return null;
    }

    /** Every Wyvern of a keep loaded, downed or not. */
    public static List<Wyvern> all(ServerLevel level, KeepBreach keep)
    {
        return new ArrayList<>(level.getEntities(VoidHeartEntities.WYVERN, wyvern -> wyvern.keepNode() == keep.node()));
    }

    /** Stands a bay's Wyvern in it, its frame bare, to grow there or fly out at once. */
    private static @Nullable Wyvern stand(ServerLevel level, KeepBreach keep, int bay, KeepPost post)
    {
        var wyvern = VoidHeartEntities.WYVERN.create(level, EntitySpawnReason.EVENT);
        if (wyvern == null)
            return null;
        var pos = KeepGarrisons.postPos(keep, post);
        float yaw = KeepGarrisons.yaw(post);
        wyvern.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        wyvern.setYHeadRot(yaw);
        wyvern.setYBodyRot(yaw);
        wyvern.serve(keep.node(), bay, new Vec3(keep.x() + 0.5, keep.base(), keep.z() + 0.5), yaw);
        wyvern.assemble(0);
        wyvern.addTag(tag(keep, bay));
        level.addFreshEntity(wyvern);
        return wyvern;
    }

    /** Puts a Knight on a bay's Wyvern, the one that last jumped clear of it if it is near, and sends it out. */
    private static void send(ServerLevel level, KeepBreach keep, int bay, Wyvern wyvern)
    {
        var knight = knightFor(level, keep, bay, wyvern);
        if (knight != null)
            wyvern.mount(knight);
        wyvern.launch();
        keep.setWyvern(bay, WyvernBays.FLYING);
    }

    private static @Nullable FallenKnight knightFor(ServerLevel level, KeepBreach keep, int bay, Wyvern wyvern)
    {
        String tag = tag(keep, bay);
        var near = new AABB(wyvern.blockPosition()).inflate(KNIGHT_REACH);
        for (var knight : level.getEntitiesOfClass(FallenKnight.class, near, knight -> knight.isAlive() && !knight.isPassenger() && knight.entityTags().contains(tag)
                && !KeepHolding.ofEarlier(knight, keep)))
            return knight;
        var knight = VoidHeartEntities.FALLEN_KNIGHT.create(level, EntitySpawnReason.EVENT);
        if (knight == null)
            return null;
        knight.snapTo(wyvern.getX(), wyvern.getY(), wyvern.getZ(), wyvern.getYRot(), 0);
        knight.finalizeSpawn(level, level.getCurrentDifficultyAt(wyvern.blockPosition()), EntitySpawnReason.EVENT, null);
        knight.setPersistenceRequired();
        knight.addTag(tag);
        KeepHolding.stamp(knight, keep);
        level.addFreshEntity(knight);
        return knight;
    }

    /** A Wyvern was downed: its bay builds it again from now, if it is still due. */
    static void downed(ServerLevel level, Wyvern wyvern)
    {
        var keeps = KeepState.get(level);
        var keep = keeps.get(wyvern.keepNode());
        if (keep == null || wyvern.bay() < 0)
            return;
        keep.setWyvern(wyvern.bay(), WyvernBays.downed(wyvern.bay(), WyvernBays.due(keep.stage(), keep.outposts()), clock(keep)));
        keeps.changed();
    }

    /** Its Knight jumped clear of a downed Wyvern: it fights on afoot, then keeps to the hangar, its post the bay. */
    static void dismounted(ServerLevel level, Wyvern wyvern, FallenKnight knight, @Nullable LivingEntity foe)
    {
        var keep = KeepState.get(level).get(wyvern.keepNode());
        if (keep == null || wyvern.bay() < 0)
            return;
        var plan = keep.plan();
        var bays = bays(plan);
        if (wyvern.bay() >= bays.size())
            return;
        var post = plan.posts().get(bays.getInt(wyvern.bay()));
        knight.fightOn(KeepGarrisons.postPos(keep, post), KeepGarrisons.yaw(post), foe);
    }

    /** Sends a keep's Wyverns away, as the keep is cleared or raised again for review. */
    public static void disband(ServerLevel level, KeepBreach keep)
    {
        for (var wyvern : all(level, keep))
        {
            // A Knight in the saddle rides with its wits set aside; set down, it has them back
            for (var rider : wyvern.getPassengers())
            {
                if (rider instanceof Mob mob)
                    mob.setNoAi(false);
            }
            wyvern.ejectPassengers();
            wyvern.discard();
        }
    }

    static String tag(KeepBreach keep, int bay)
    {
        return TAG + keep.node() + ":" + bay;
    }

    /** For review: the bay's Wyvern, built whole and sent out now; tells whether one went. */
    public static boolean launchNow(ServerLevel level, KeepBreach keep, int bay)
    {
        var plan = keep.plan();
        var bays = bays(plan);
        if (bay < 0 || bay >= bays.size())
            return false;
        var wyvern = find(level, keep, bay);
        if (wyvern != null && wyvern.phase() != Wyvern.Phase.ASSEMBLING)
            return false;
        if (wyvern == null)
            wyvern = stand(level, keep, bay, plan.posts().get(bays.getInt(bay)));
        if (wyvern == null)
            return false;
        send(level, keep, bay, wyvern);
        KeepState.get(level).changed();
        return true;
    }

    /**
     * For review: sets a bay's build so far along, beginning it if need be; tells whether it could, which it can't while the bay's Wyvern is out.
     */
    public static boolean buildTo(ServerLevel level, KeepBreach keep, int bay, float share)
    {
        var out = find(level, keep, bay);
        if (out != null && out.phase() != Wyvern.Phase.ASSEMBLING)
            return false;
        keep.setWyvern(bay, WyvernBays.building(clock(keep) - (long) (share * WyvernBalance.BUILD_TICKS)));
        KeepState.get(level).changed();
        return true;
    }

    /** Whether an entity belongs to a keep's Wyverns, as a Wyvern or its Knight, by its tag; for the keep's crumbling. */
    public static boolean isOf(Entity entity, long node)
    {
        String prefix = TAG + node + ":";
        for (var tag : entity.entityTags())
        {
            if (tag.startsWith(prefix))
                return true;
        }
        return false;
    }
}
