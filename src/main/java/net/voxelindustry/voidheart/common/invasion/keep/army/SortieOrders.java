package net.voxelindustry.voidheart.common.invasion.keep.army;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.invasion.keep.KeepBalance;
import net.voxelindustry.voidheart.common.invasion.keep.KeepPlan;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What one of a sortie is about: its way out to whoever it goes for, the fight round them, and its way home to the courtyard, where it falls back into the
 * keep and is gone. Saved with it, so a sortie unloaded on its march takes up where it was.
 */
public final class SortieOrders
{
    public enum Phase implements StringRepresentable
    {
        OUT("out"),
        FIGHT("fight"),
        HOME("home");

        public static final Codec<Phase> CODEC = StringRepresentable.fromEnum(Phase::values);

        private final String name;

        Phase(String name)
        {
            this.name = name;
        }

        @Override
        public String getSerializedName()
        {
            return name;
        }
    }

    public static final Codec<SortieOrders> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("node").forGetter(orders -> orders.node),
            BlockPos.CODEC.fieldOf("keep").forGetter(orders -> orders.keep),
            BlockPos.CODEC.fieldOf("target").forGetter(orders -> orders.target),
            BlockPos.CODEC.listOf().fieldOf("out").forGetter(orders -> orders.out),
            BlockPos.CODEC.listOf().fieldOf("home").forGetter(orders -> orders.home),
            Phase.CODEC.fieldOf("phase").forGetter(orders -> orders.phase),
            Codec.INT.fieldOf("next").forGetter(orders -> orders.next),
            Codec.LONG.fieldOf("until").forGetter(orders -> orders.until)
    ).apply(instance, SortieOrders::new));

    private final long          node;
    /** The tear's column, at the keep's base. */
    private final BlockPos      keep;
    private final BlockPos      target;
    private final List<BlockPos> out;
    private final List<BlockPos> home;
    private Phase phase;
    private int   next;
    private long  until;

    private SortieOrders(long node, BlockPos keep, BlockPos target, List<BlockPos> out, List<BlockPos> home, Phase phase, int next, long until)
    {
        this.node = node;
        this.keep = keep;
        this.target = target;
        this.out = List.copyOf(out);
        this.home = List.copyOf(home);
        this.phase = phase;
        this.next = next;
        this.until = until;
    }

    /** Orders to march a planned sortie from now. */
    public static SortieOrders of(long node, BlockPos keep, BlockPos target, KeepSorties.Plan plan, long now)
    {
        return new SortieOrders(node, keep, target, columns(plan.out()), columns(plan.home()), Phase.OUT, 0, now + KeepBalance.SORTIE_MARCH);
    }

    private static List<BlockPos> columns(List<int[]> points)
    {
        var columns = new ArrayList<BlockPos>(points.size());
        for (var point : points)
            columns.add(new BlockPos(point[0], 0, point[1]));
        return columns;
    }

    public long node()
    {
        return node;
    }

    /** The tear's column, at the keep's base. */
    public BlockPos keep()
    {
        return keep;
    }

    public BlockPos target()
    {
        return target;
    }

    public Phase phase()
    {
        return phase;
    }

    public long until()
    {
        return until;
    }

    /** Where it walks to next, or null once its way in this phase is walked. */
    public @Nullable Vec3 waypoint(ServerLevel level)
    {
        var way = phase == Phase.HOME ? home : out;
        if (phase == Phase.FIGHT || next >= way.size())
            return null;
        var column = way.get(next);
        return new Vec3(column.getX() + 0.5, groundAt(level, column.getX(), column.getZ()), column.getZ() + 0.5);
    }

    /** Whether it is on the last stretch of its way, so the stop it walks to is its end. */
    public boolean lastStop()
    {
        var way = phase == Phase.HOME ? home : out;
        return next >= way.size() - 1;
    }

    public void reached()
    {
        next++;
    }

    public void fight(long now)
    {
        phase = Phase.FIGHT;
        next = 0;
        until = now + KeepBalance.SORTIE_FIGHT;
    }

    public void goHome()
    {
        phase = Phase.HOME;
        next = 0;
    }

    /** Whether it has walked its whole way home. */
    public boolean isHome()
    {
        return phase == Phase.HOME && next >= home.size();
    }

    /**
     * Where feet stand in a column on its way: the keep's own paving within its walls, where the land's top would be a roof, or the land's top outside.
     */
    private int groundAt(ServerLevel level, int x, int z)
    {
        if (Math.max(Math.abs(x - keep.getX()), Math.abs(z - keep.getZ())) <= KeepPlan.CURTAIN + 2)
            return keep.getY();
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }
}
