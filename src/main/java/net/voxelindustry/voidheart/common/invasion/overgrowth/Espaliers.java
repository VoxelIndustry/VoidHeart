package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Has three of an overgrowth's idle Changelings come together now and then, by {@link EspalierRules}, and an Espalier rise between them. */
public final class Espaliers
{
    private static final int[][] ORDERS = { { 0, 1, 2 }, { 0, 2, 1 }, { 1, 0, 2 }, { 1, 2, 0 }, { 2, 0, 1 }, { 2, 1, 0 } };
    /** How many places are tried for one, and how far from where the three stand, in blocks. */
    private static final int PLACES = 80, ROUND = 12;

    private Espaliers()
    {
    }

    /** Three on their way to where one is to rise. */
    static final class Gathering
    {
        private final List<Mob>    hosts;
        private final List<Genome> strains;
        private final Vec3         place;
        private final float        yaw;
        private final int          seed;
        private int                age;

        private Gathering(List<Mob> hosts, List<Genome> strains, Vec3 place, float yaw, int seed)
        {
            this.hosts = hosts;
            this.strains = strains;
            this.place = place;
            this.yaw = yaw;
            this.seed = seed;
        }

        private Vec3 lies(int arm)
        {
            return Espalier.world(place, yaw, EspalierShape.lies(seed, arm));
        }
    }

    static void tick(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        if (overgrowth.gathering != null)
        {
            gathers(level, overgrowth, overgrowth.gathering);
            return;
        }
        if (--overgrowth.graftsIn > 0)
            return;
        overgrowth.graftsIn = EspalierRules.AGAIN;
        if (standing(level, overgrowth) < EspalierRules.most(overgrowth.tally.stage()))
            gather(level, overgrowth);
    }

    private static int standing(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        return level.getEntitiesOfClass(Espalier.class, new AABB(overgrowth.spot).inflate(overgrowth.tally.stage().reach + SuitorRules.PAST), tree -> tree.of(overgrowth)).size();
    }

    private static void gathers(ServerLevel level, OvergrowthState.Overgrowth overgrowth, Gathering gathering)
    {
        boolean there = true;
        for (int arm = 0; arm < EspalierShape.ARMS; arm++)
        {
            var host = gathering.hosts.get(arm);
            if (host.isRemoved() || !Changelings.idles(host) || gathering.age > EspalierRules.GATHERS_TICKS)
            {
                scatter(overgrowth);
                return;
            }
            there &= host.position().distanceTo(gathering.lies(arm)) < ChangelingMind.ARRIVES + 0.3;
        }
        gathering.age++;
        if (!there)
            return;
        scatter(overgrowth);
        overgrowth.graftsIn = EspalierRules.RESTS;
        Espalier.raise(level, overgrowth.spot, gathering.place, gathering.yaw, gathering.seed, gathering.hosts, gathering.strains, false);
    }

    private static void scatter(OvergrowthState.Overgrowth overgrowth)
    {
        for (var host : overgrowth.gathering.hosts)
            Changelings.bid(host, null);
        overgrowth.gathering = null;
        overgrowth.graftsIn = EspalierRules.AGAIN;
    }

    /** Calls three together. False with no three near one another, or no level ground for them. */
    static boolean gather(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        var idle = level.getEntitiesOfClass(Mob.class, new AABB(overgrowth.spot).inflate(overgrowth.tally.stage().reach + SuitorRules.PAST), Changelings::idles);
        for (var one : idle)
        {
            var near = idle.stream().filter(other -> other.distanceTo(one) <= EspalierRules.GATHERS).sorted(Comparator.comparingDouble(one::distanceToSqr)).limit(8).toList();
            if (near.size() < EspalierShape.ARMS)
                continue;
            var three = three(near);
            var middle = three.stream().map(Mob::position).reduce(Vec3.ZERO, Vec3::add).scale(1.0 / three.size());
            var place = place(level, middle);
            if (place == null)
                continue;
            int seed = level.getRandom().nextInt(1 << 16);
            var strains = strains(overgrowth.strains, seed);
            var out = Vec3.atBottomCenterOf(place).subtract(Vec3.atBottomCenterOf(overgrowth.spot));
            var gathering = new Gathering(arranged(three, strains), strains, Vec3.atBottomCenterOf(place), (float) Math.toDegrees(Math.atan2(-out.x, out.z)), seed);
            if (overgrowth.gathering != null)
                scatter(overgrowth);
            overgrowth.gathering = gathering;
            for (int arm = 0; arm < EspalierShape.ARMS; arm++)
                Changelings.bid(gathering.hosts.get(arm), gathering.lies(arm));
            return true;
        }
        return false;
    }

    /** The nearest three, of different strains where there are such. */
    private static List<Mob> three(List<Mob> near)
    {
        var three = new ArrayList<Mob>();
        var strains = new ArrayList<Genome>();
        for (var mob : near)
            if (three.size() < EspalierShape.ARMS && !strains.contains(strain(mob)))
            {
                three.add(mob);
                strains.add(strain(mob));
            }
        for (var mob : near)
            if (three.size() < EspalierShape.ARMS && !three.contains(mob))
                three.add(mob);
        return three;
    }

    private static Genome strain(Mob host)
    {
        return host.getAttachedOrThrow(ChangelingGraft.GRAFT).strain();
    }

    /** Which lineage each of its arms is of. */
    static List<Genome> strains(List<Genome> garden, int seed)
    {
        int first = Math.floorMod(seed >> 1, garden.size());
        return List.of(garden.get(first), garden.get((first + 1) % garden.size()), garden.get((first + 2) % garden.size()));
    }

    /** Whom each arm bears: one that goes upright in the crown, if any does, and each its own strain's as far as may be. */
    static List<Mob> arranged(List<? extends Mob> three, List<Genome> strains)
    {
        List<Mob> best = List.of();
        int most = -1;
        for (var order : ORDERS)
        {
            int fits = Espalier.upright(three.get(order[EspalierShape.CROWN])) ? 4 : 0;
            for (int arm = 0; arm < EspalierShape.ARMS; arm++)
                fits += strain(three.get(order[arm])).equals(strains.get(arm)) ? 1 : 0;
            if (fits > most)
            {
                most = fits;
                best = List.of(three.get(order[0]), three.get(order[1]), three.get(order[2]));
            }
        }
        return best;
    }

    /** Level ground under nothing but leaves, wide enough for its arms, or for its trunk alone failing that. */
    private static @Nullable BlockPos place(ServerLevel level, Vec3 round)
    {
        var random = level.getRandom();
        for (int i = 0; i < PLACES; i++)
        {
            double around = random.nextDouble() * Mth.TWO_PI, far = random.nextDouble() * ROUND * (i + 1) / PLACES;
            int x = Mth.floor(round.x + Math.cos(around) * far), z = Mth.floor(round.z + Math.sin(around) * far);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            var at = new BlockPos(x, y, z);
            if (Math.abs(y - round.y) < 6 && Suitors.lies(level, at, i < PLACES / 2 ? 2 : 1))
                return at;
        }
        return null;
    }
}
