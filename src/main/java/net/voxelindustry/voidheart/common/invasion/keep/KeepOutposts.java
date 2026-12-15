package net.voxelindustry.voidheart.common.invasion.keep;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;

/**
 * A keep's outposts: planted from its hangar on as {@link OutpostSites} says, each a {@link KeepBreach} of its own that rises and is manned as the keep is,
 * from {@link KeepPlan#outpost}. Each one standing with its beacon lit quickens its keep's clock. Its beacon broken, it falls: its troops crumble, its
 * masonry stays as a ruin, and its keep plants another a while later. Closing the keep fells every one.
 */
public final class KeepOutposts
{
    static final int CHECK_EVERY = 20;
    /** How far round an outpost its troops are looked for as it falls. */
    static final int TROOP_REACH = KeepPlan.OUTPOST_RING + 32;

    private KeepOutposts()
    {
    }

    public static void install()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == Level.OVERWORLD && level.getGameTime() % CHECK_EVERY == 0)
                check(level);
        });
    }

    /** Fells every risen outpost whose beacon is gone from its loaded roof, however it went. */
    private static void check(ServerLevel level)
    {
        var keeps = KeepState.get(level);
        if (keeps.isEmpty())
            return;
        for (var outpost : keeps.sites())
        {
            if (!outpost.isOutpost() || outpost.raised() == 0 || outpost.base() == KeepBreach.NO_BASE)
                continue;
            var beacon = beaconPos(outpost);
            if (level.isPositionEntityTicking(beacon) && !level.getBlockState(beacon).is(InvasionContent.OUTPOST_BEACON))
                fall(level, outpost);
        }
    }

    /** How many of a keep's outposts stand with their beacons lit, quickening its clock. */
    public static int standing(KeepState keeps, KeepBreach keep)
    {
        int count = 0;
        for (var outpost : keeps.outposts(keep.node()))
        {
            if (outpost.raised() > 0)
                count++;
        }
        return count;
    }

    /** Plants an outpost if one is due by the keep's clock. */
    static void plantDue(ServerLevel level, KeepBreach keep)
    {
        var keeps = KeepState.get(level);
        if (OutpostSites.due(keep.stage(), keep.progress(), keep.nextOutpost(), keeps.outposts(keep.node()).size()) && plant(level, keep) != null)
            keep.setNextOutpost(keep.progress() + KeepBalance.OUTPOST_EVERY);
    }

    /**
     * Plants an outpost of a keep now, in its first free slot, its gate facing the keep.
     *
     * @return the outpost, or null if every slot is taken
     */
    public static @Nullable KeepBreach plant(ServerLevel level, KeepBreach keep)
    {
        var keeps = KeepState.get(level);
        var held = keeps.outposts(keep.node());
        int slot = -1;
        for (int each = 0; each < KeepBreach.SLOTS && slot < 0; each++)
        {
            final int candidate = each;
            if (held.stream().noneMatch(outpost -> outpost.slot() == candidate))
                slot = each;
        }
        if (slot < 0)
            return null;
        var standing = new ArrayList<int[]>();
        for (var outpost : held)
            standing.add(new int[] { outpost.x() - keep.x(), outpost.z() - keep.z() });
        int[] site = OutpostSites.site(keep.seed(), keep.progress(), standing);
        long seed = KeepPlan.seedTurned(level.getRandom().nextLong(), OutpostSites.facing(site[0], site[1]));
        var outpost = new KeepBreach(KeepBreach.outpostId(keep.node(), slot), keep.x() + site[0], keep.z() + site[1], level.getGameTime(), seed,
                KeepStage.HANGAR.fromMinutes(), 0);
        keeps.addOutpost(outpost);
        return outpost;
    }

    /**
     * An outpost falls: forgotten, its troops crumble where they stand loaded and as they are next loaded elsewhere, its beacon goes out if it still
     * stands, and its keep plants another no sooner than {@link KeepBalance#OUTPOST_EVERY} minutes on.
     */
    public static void fall(ServerLevel level, KeepBreach outpost)
    {
        var keeps = KeepState.get(level);
        if (keeps.removeOutpost(outpost.node()) == null)
            return;
        var keep = keeps.get(outpost.keepNode());
        if (keep != null)
        {
            keep.setNextOutpost(Math.max(keep.nextOutpost(), keep.progress() + KeepBalance.OUTPOST_EVERY));
            keep.setOutposts(standing(keeps, keep));
            keeps.changed();
        }
        var area = new AABB(outpost.x(), level.getMinY(), outpost.z(), outpost.x() + 1, level.getMaxY(), outpost.z() + 1).inflate(TROOP_REACH, 0, TROOP_REACH);
        for (var mob : level.getEntitiesOfClass(Mob.class, area, mob -> mob.isAlive() && Long.valueOf(outpost.node()).equals(KeepHolding.keepOf(mob))))
            KeepHolding.crumble(level, mob);
        if (outpost.base() == KeepBreach.NO_BASE)
            return;
        var beacon = beaconPos(outpost);
        if (level.isLoaded(beacon))
        {
            var state = level.getBlockState(beacon);
            if (state.is(InvasionContent.OUTPOST_BEACON))
            {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), beacon.getX() + 0.5, beacon.getY() + 0.5, beacon.getZ() + 0.5, 30, 0.4, 0.4, 0.4,
                        0.15);
                level.setBlock(beacon, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            level.sendParticles(ParticleTypes.LARGE_SMOKE, beacon.getX() + 0.5, beacon.getY() + 0.8, beacon.getZ() + 0.5, 20, 0.5, 0.6, 0.5, 0.02);
            level.playSound(null, beacon, SoundEvents.BEACON_DEACTIVATE, SoundSource.HOSTILE, 4, 0.6F);
            level.playSound(null, beacon, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 2, 0.5F);
            KeepHolding.tell(level, beacon, "voidheart.keep.outpost_fell");
        }
    }

    /** Fells every outpost of a keep, as it closes or is cleared. */
    public static void fellAll(ServerLevel level, KeepBreach keep)
    {
        for (var outpost : KeepState.get(level).outposts(keep.node()))
            fall(level, outpost);
    }

    /** Its beacon has gone, broken or taken: the outpost it stood on falls. */
    static void beaconLost(ServerLevel level, BlockPos pos)
    {
        var outpost = at(level, pos);
        if (outpost != null)
            fall(level, outpost);
    }

    /** Where an outpost's beacon stands, once its base is found. */
    public static BlockPos beaconPos(KeepBreach outpost)
    {
        int[] beacon = outpost.plan().beacon();
        return new BlockPos(outpost.x() + beacon[0], outpost.base() + beacon[1], outpost.z() + beacon[2]);
    }

    /** The outpost whose beacon stands at a place, or null. */
    public static @Nullable KeepBreach at(ServerLevel level, BlockPos pos)
    {
        var keeps = KeepState.get(level);
        if (keeps.isEmpty())
            return null;
        for (var outpost : keeps.sites())
        {
            if (outpost.isOutpost() && outpost.base() != KeepBreach.NO_BASE && beaconPos(outpost).equals(pos))
                return outpost;
        }
        return null;
    }
}
