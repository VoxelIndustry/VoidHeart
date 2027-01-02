package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

/**
 * An upright opening in a ring of blocks. A place in it is told by how far along it lies, how far up, and how far out of its plane. Pure and unit tested.
 */
public record GateShape(BlockPos low, int wide, int tall, Axis along)
{
    static final int MOST = 16;

    public static final Codec<GateShape> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("low").forGetter(GateShape::low),
            Codec.INT.fieldOf("wide").forGetter(GateShape::wide),
            Codec.INT.fieldOf("tall").forGetter(GateShape::tall),
            Axis.CODEC.fieldOf("along").forGetter(GateShape::along)
    ).apply(instance, GateShape::new));

    /** What a ring lacks to hold a portal, the least of it last. */
    public enum Trouble
    {
        OPEN,
        BLOCKED,
        SMALL,
        NONE
    }

    /** @param shape what was found, null with any trouble */
    public record Found(@Nullable GateShape shape, Trouble trouble)
    {
    }

    /** Looks for the opening a block of its ring lies against. */
    public static Found find(BlockPos core, Predicate<BlockPos> frame, Predicate<BlockPos> clear)
    {
        var best = new Found(null, Trouble.OPEN);
        for (var along : List.of(Axis.X, Axis.Z))
            for (var toward : List.of(Direction.UP, Direction.DOWN, side(along, false), side(along, true)))
            {
                var found = against(core, core.relative(toward), along, frame, clear);
                if (found.shape() != null)
                    return found;
                if (found.trouble().ordinal() > best.trouble().ordinal())
                    best = found;
            }
        return best;
    }

    private static Found against(BlockPos core, BlockPos from, Axis along, Predicate<BlockPos> frame, Predicate<BlockPos> clear)
    {
        if (!clear.test(from))
            return new Found(null, Trouble.OPEN);
        int left = reach(from, side(along, false), clear), right = reach(from, side(along, true), clear);
        int down = reach(from, Direction.DOWN, clear), up = reach(from, Direction.UP, clear);
        if (left < 0 || right < 0 || down < 0 || up < 0 || left + right >= MOST || down + up >= MOST)
            return new Found(null, Trouble.OPEN);
        var shape = new GateShape(from.relative(side(along, false), left).below(down), left + right + 1, down + up + 1, along);
        if (!shape.ringed(pos -> pos.equals(core) || frame.test(pos)))
            return new Found(null, Trouble.OPEN);
        if (!shape.opening().stream().allMatch(clear))
            return new Found(null, Trouble.BLOCKED);
        return shape.wide < GateBalance.LEAST_WIDE || shape.tall < GateBalance.LEAST_TALL ? new Found(null, Trouble.SMALL) : new Found(shape, Trouble.NONE);
    }

    /** How many clear blocks lie past one before something stands in the way, or -1 with nothing there. */
    private static int reach(BlockPos from, Direction toward, Predicate<BlockPos> clear)
    {
        for (int far = 0; far < MOST; far++)
            if (!clear.test(from.relative(toward, far + 1)))
                return far;
        return -1;
    }

    private static Direction side(Axis along, boolean high)
    {
        return Direction.fromAxisAndDirection(along, high ? AxisDirection.POSITIVE : AxisDirection.NEGATIVE);
    }


    public int blocks()
    {
        return wide * tall;
    }

    public Axis through()
    {
        return along == Axis.X ? Axis.Z : Axis.X;
    }

    private BlockPos block(int across, int up)
    {
        return low.relative(side(along, true), across).above(up);
    }

    public List<BlockPos> opening()
    {
        return BlockPos.betweenClosedStream(low, block(wide - 1, tall - 1)).map(BlockPos::immutable).toList();
    }

    /** The way to the opening from a block of its ring, null for one that isn't of it. Its corners aren't. */
    public @Nullable Direction inward(BlockPos pos)
    {
        int across = pos.get(along) - low.get(along), up = pos.getY() - low.getY();
        if (pos.get(through()) != low.get(through()))
            return null;
        if (across >= 0 && across < wide)
            return up == -1 ? Direction.UP : up == tall ? Direction.DOWN : null;
        if (up >= 0 && up < tall)
            return across == -1 ? side(along, true) : across == wide ? side(along, false) : null;
        return null;
    }

    public List<BlockPos> ring()
    {
        return BlockPos.betweenClosedStream(block(-1, -1), block(wide, tall)).map(BlockPos::immutable).filter(pos -> inward(pos) != null).toList();
    }

    public boolean ringed(Predicate<BlockPos> frame)
    {
        return ring().stream().allMatch(frame);
    }


    public double across(Vec3 at)
    {
        return at.get(along) - low.get(along);
    }

    public double up(Vec3 at)
    {
        return at.y - low.getY();
    }

    /** How far out of its plane a place lies, on one side or, below zero, the other. */
    public double out(Vec3 at)
    {
        return at.get(through()) - low.get(through()) - 0.5;
    }

    public Vec3 at(double across, double up, double out)
    {
        double run = low.get(along) + across, off = low.get(through()) + 0.5 + out;
        return along == Axis.X ? new Vec3(run, low.getY() + up, off) : new Vec3(off, low.getY() + up, run);
    }

    public Vec3 outward(double side)
    {
        double out = side < 0 ? -1 : 1;
        return along == Axis.X ? new Vec3(0, 0, out) : new Vec3(out, 0, 0);
    }

    public Vec3 middle()
    {
        return at(wide / 2D, tall / 2D, 0);
    }

    /** The whole of it, up to so far out on both sides. */
    public AABB box(double out)
    {
        return new AABB(at(0, 0, -out), at(wide, tall, out));
    }

    /** Where a way crosses its plane, null for one that doesn't or that passes beside it. */
    public @Nullable Vec3 crosses(Vec3 from, Vec3 to)
    {
        double before = out(from), after = out(to);
        if (before == 0 || before > 0 == after > 0)
            return null;
        var at = from.lerp(to, before / (before - after));
        double across = across(at), up = up(at);
        return across < 0 || across > wide || up < 0 || up > tall ? null : at;
    }

    /** Where the middle of a column crosses, side by side with another from {@link GateBalance#TWO_SQUADS} wide on. */
    public double lane(int lane)
    {
        return lanes() == 1 ? wide / 2D : wide * (0.25 + 0.5 * lane);
    }

    public int lanes()
    {
        return wide >= GateBalance.TWO_SQUADS ? 2 : 1;
    }
}
