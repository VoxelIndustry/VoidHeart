package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Sends an overgrowth's Suitors out by {@link SuitorRules}, picks what each goes after, and where the pods they lead to open. */
public final class Suitors
{
    /** What a Suitor takes the pollen of. */
    public static final TagKey<Block> POLLEN = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "suitor_pollen"));

    /** How many creatures at most it is worked out for whether they can be come to, and how many places are looked at for a plant. */
    private static final int TRIED = 8, LOOKED_AT = 512;
    /** How near its Monstrance and how far off a pod opens, how far up or down, how far from the next, and how many places are tried for one. */
    private static final int NEAREST = 5, FURTHEST = 18, RISES = 5, APART = 4, BEDS = 60;

    private Suitors()
    {
    }

    /** Loads its tags with the mod. */
    static void register()
    {
    }

    static void tick(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        overgrowth.out.removeIf(Suitor::isRemoved);
        if (overgrowth.sated > 0)
            overgrowth.sated--;
        if (overgrowth.rests > 0)
        {
            overgrowth.rests--;
            return;
        }
        var stage = overgrowth.tally.stage();
        if (overgrowth.out.size() >= SuitorRules.out(stage))
            return;
        overgrowth.rests = SuitorRules.AGAIN;
        for (var quarry : SuitorRules.looks(stage, level.getRandom().nextInt(SuitorRules.PLANTS_ODDS), overgrowth.sated > 0 || expects(level, overgrowth), kept(level, overgrowth)))
            if (send(level, overgrowth, quarry))
            {
                overgrowth.rests = SuitorRules.EVERY;
                return;
            }
    }

    /** Whether a kind it hasn't taken is on its way to it. */
    private static boolean expects(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        return sought(level, overgrowth).stream().anyMatch(kind -> !overgrowth.tally.has(kind));
    }

    /** Gives it what a Suitor brought, which sates it a while where it is new to it. */
    static void bring(ServerLevel level, OvergrowthState.Overgrowth overgrowth, KindTally.Kind kind)
    {
        if (Monstrances.take(level, overgrowth, kind))
            overgrowth.sated = SuitorRules.sated(overgrowth.tally.stage());
    }

    /** False with nothing of the sort to go after. */
    static boolean send(ServerLevel level, OvergrowthState.Overgrowth overgrowth, SuitorRules.Quarry quarry)
    {
        var sought = sought(level, overgrowth);
        if (quarry == SuitorRules.Quarry.PLANT)
        {
            var plant = plant(level, overgrowth, sought);
            if (plant == null)
                return false;
            overgrowth.out.add(Suitor.after(level, overgrowth, plant, plant(level.getBlockState(plant))));
            return true;
        }
        var spot = Vec3.atCenterOf(overgrowth.spot);
        double reach = overgrowth.spread + SuitorRules.PAST;
        var near = level.getEntitiesOfClass(Mob.class, new AABB(overgrowth.spot).inflate(reach), mob ->
        {
            if (mob.position().subtract(spot).horizontalDistance() > reach || !Sleepwalkers.courted(mob) || courtedAlready(overgrowth, mob))
                return false;
            var kind = Sleepwalkers.kind(mob);
            return quarry == SuitorRules.Quarry.KIND ? !overgrowth.tally.has(kind) && !sought.contains(kind) : overgrowth.tally.has(kind) && Changelings.takes(mob);
        });
        near.sort(Comparator.comparingDouble(mob -> mob.position().distanceToSqr(spot)));
        // The nearest may all be shut in, so some of those further off are tried each time
        if (near.size() > TRIED)
            Util.shuffle(near.subList(TRIED / 2, near.size()), level.getRandom());
        for (var mob : near.subList(0, Math.min(TRIED, near.size())))
        {
            var way = Sleepwalkers.wayTo(level, mob);
            if (way == null)
                continue;
            overgrowth.out.add(Suitor.after(level, overgrowth, mob, way));
            return true;
        }
        return false;
    }

    static boolean courtedAlready(OvergrowthState.Overgrowth overgrowth, Mob mob)
    {
        return overgrowth.out.stream().anyMatch(suitor -> suitor.sought() == mob);
    }

    /** The kinds others of its Suitors are after, or that a pod is shutting on. */
    private static Set<KindTally.Kind> sought(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var sought = new HashSet<KindTally.Kind>();
        for (var suitor : overgrowth.out)
            if (!suitor.isRemoved() && suitor.after() != null)
                sought.add(suitor.after());
        for (var pod : pods(level, overgrowth))
            if (pod.sleeper() != null)
                sought.add(Sleepwalkers.kind(pod.sleeper()));
        return sought;
    }

    static List<SleeperPod> pods(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        return level.getEntitiesOfClass(SleeperPod.class, new AABB(overgrowth.spot).inflate(FURTHEST + RISES), pod -> pod.of(overgrowth));
    }

    /** How many Changelings it has, with those to be: asleep in a pod or on their way to one. */
    static int kept(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        return changelings(level, overgrowth)
                + (int) pods(level, overgrowth).stream().filter(pod -> pod.sleeper() != null && Changelings.HOSTS.contains(pod.sleeper().getType())).count()
                + (int) overgrowth.out.stream().filter(suitor -> suitor.courts() && suitor.sought() != null && Changelings.HOSTS.contains(suitor.sought().getType())).count();
    }

    static int changelings(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        return level.getEntitiesOfClass(Mob.class, new AABB(overgrowth.spot).inflate(overgrowth.tally.stage().reach + SuitorRules.PAST), Changelings::holds).size();
    }

    static boolean bears(BlockState state)
    {
        return state.is(POLLEN);
    }

    static KindTally.Kind plant(BlockState state)
    {
        return Monstrances.plant(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
    }

    /** One it has no kind of yet, out of many places looked at round it. */
    private static @Nullable BlockPos plant(ServerLevel level, OvergrowthState.Overgrowth overgrowth, Set<KindTally.Kind> sought)
    {
        var random = level.getRandom();
        double reach = overgrowth.spread + SuitorRules.PAST;
        for (int i = 0; i < LOOKED_AT; i++)
        {
            double around = random.nextDouble() * Mth.TWO_PI, far = Math.sqrt(random.nextDouble()) * reach;
            int x = overgrowth.spot.getX() + (int) (Math.cos(around) * far), z = overgrowth.spot.getZ() + (int) (Math.sin(around) * far);
            if (!level.isLoaded(new BlockPos(x, overgrowth.spot.getY(), z)))
                continue;
            var at = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1, z);
            var state = level.getBlockState(at);
            if (!bears(state))
                continue;
            var kind = plant(state);
            if (!overgrowth.tally.has(kind) && !sought.contains(kind))
                return at;
        }
        return null;
    }

    /** Where the pod for a creature opens: level ground in the Verdure, under the open sky, clear of its Monstrance and of other pods. */
    static @Nullable BlockPos bed(ServerLevel level, OvergrowthState.Overgrowth overgrowth, Mob mob)
    {
        var random = level.getRandom();
        var pods = pods(level, overgrowth);
        double furthest = Mth.clamp(overgrowth.spread - 1, NEAREST + 3, FURTHEST);
        int half = PodSize.of(mob.getBbWidth(), mob.getBbHeight()).across() > 1.2F ? 1 : 0;
        for (int i = 0; i < BEDS; i++)
        {
            double around = random.nextDouble() * Mth.TWO_PI, far = Mth.lerp(random.nextDouble(), NEAREST, furthest);
            int x = overgrowth.spot.getX() + (int) Math.round(Math.cos(around) * far), z = overgrowth.spot.getZ() + (int) Math.round(Math.sin(around) * far);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            var at = new BlockPos(x, y, z);
            if (Math.abs(y - overgrowth.spot.getY()) > RISES || !lies(level, at, half) || pods.stream().anyMatch(pod -> pod.blockPosition().closerThan(at, APART))
                    || overgrowth.out.stream().anyMatch(suitor -> suitor.bed() != null && suitor.bed().closerThan(at, APART)))
                continue;
            return at;
        }
        return null;
    }

    /** Whether the ground about a place is level so many blocks each way, with nothing on it. */
    static boolean lies(ServerLevel level, BlockPos at, int half)
    {
        for (var each : BlockPos.betweenClosed(at.offset(-half, 0, -half), at.offset(half, 0, half)))
        {
            var under = each.below();
            if (level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, each.getX(), each.getZ()) != at.getY()
                    || !level.getBlockState(under).isFaceSturdy(level, under, Direction.UP) || !level.getBlockState(each).getCollisionShape(level, each).isEmpty())
                return false;
        }
        return true;
    }
}
