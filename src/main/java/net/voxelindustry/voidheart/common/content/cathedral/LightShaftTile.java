package net.voxelindustry.voidheart.common.content.cathedral;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;

/**
 * The light through a broken lancet, following {@link LightShaft}. Where it falls is worked out on each side from the window, the floor under it and the
 * game time, so nothing is synced. A Fallen standing in it takes {@link #WARD} of the damage dealt to it, and gleams on the client.
 */
public class LightShaftTile extends TileBase
{
    /** The share of damage a Fallen in the light still takes. */
    public static final float WARD = 0.5F;
    /** The furthest the light reaches across a room, in blocks from the wall. */
    public static final int MOST_REACH = 12;
    private static final int MEASURE_EVERY_TICKS = 200;
    private static final int GLEAM_EVERY_TICKS = 4;

    private final long seed;
    private double floor = Double.NaN;
    private double reach;
    private long measuredAt = Long.MIN_VALUE;

    public LightShaftTile(BlockPos pos, BlockState state)
    {
        super(CathedralContent.LIGHT_SHAFT_TILE, pos, state);
        seed = LightShaft.seed(pos);
    }

    public Direction facing()
    {
        var state = getBlockState();
        return state.hasProperty(BrokenLancetBlock.FACING) ? state.getValue(BrokenLancetBlock.FACING) : Direction.SOUTH;
    }

    /** The y of the floor the light falls on, or NaN if there is none near under the window. */
    public double floor(BlockGetter level, long time)
    {
        if (time - measuredAt >= MEASURE_EVERY_TICKS || Double.isNaN(floor) && measuredAt == Long.MIN_VALUE)
            measure(level, time);
        return floor;
    }

    public double reach()
    {
        return reach;
    }

    private void measure(BlockGetter level, long time)
    {
        measuredAt = time;
        floor = Double.NaN;
        reach = 0;
        var facing = facing();
        var front = getBlockPos().relative(facing).mutable();
        for (int fall = 0; fall < 8; fall++)
        {
            var shape = level.getBlockState(front).getCollisionShape(level, front);
            if (!shape.isEmpty())
            {
                floor = front.getY() + shape.max(Direction.Axis.Y);
                break;
            }
            front.move(0, -1, 0);
        }
        if (Double.isNaN(floor))
            return;
        // Open floor runs out from the wall until something stands in the light's way at head height
        var cursor = new BlockPos.MutableBlockPos();
        int feet = (int) Math.floor(floor + 0.01);
        while (reach < MOST_REACH)
        {
            int step = (int) reach + 1;
            cursor.set(getBlockPos().getX() + facing.getStepX() * step, feet, getBlockPos().getZ() + facing.getStepZ() * step);
            var above = cursor.above();
            if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty() && !level.getBlockState(above).getCollisionShape(level, above).isEmpty())
                break;
            reach++;
        }
    }

    /** How far from the wall's inner face the lit patch's middle lies, at this time. */
    public double distance(BlockGetter level, double time)
    {
        double ground = floor(level, (long) time);
        if (Double.isNaN(ground))
            return Double.NaN;
        double height = getBlockPos().getY() + 0.5 - ground;
        return LightShaft.distance(seed, time, height, reach);
    }

    /** Whether the entity stands in this light now. */
    public boolean lights(Level level, Entity entity)
    {
        double distance = distance(level, level.getGameTime());
        if (Double.isNaN(distance))
            return false;
        var facing = facing();
        var pos = getBlockPos();
        // The wall's inner face, at the window's middle
        double faceX = pos.getX() + 0.5 + facing.getStepX() * 0.5;
        double faceZ = pos.getZ() + 0.5 + facing.getStepZ() * 0.5;
        double dx = entity.getX() - faceX, dz = entity.getZ() - faceZ;
        double along = dx * facing.getStepX() + dz * facing.getStepZ();
        double across = dx * facing.getStepZ() - dz * facing.getStepX();
        if (!LightShaft.lights(along, across, entity.getY() - floor, distance))
            return false;
        // The patch is measured only now and then, so a wall built across the light since must still cast its shadow
        var window = new Vec3(faceX + facing.getStepX() * 0.05, pos.getY() + 0.5, faceZ + facing.getStepZ() * 0.05);
        var hit = level.clip(new ClipContext(window, entity.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        return hit.getType() == HitResult.Type.MISS;
    }

    void clientTick(Level level)
    {
        if (level.getGameTime() % GLEAM_EVERY_TICKS != 0)
            return;
        var facing = facing();
        var pos = getBlockPos();
        var around = new AABB(pos).expandTowards(facing.getStepX() * MOST_REACH, -6, facing.getStepZ() * MOST_REACH).inflate(1.5, 1, 1.5);
        for (var entity : level.getEntities((Entity) null, around, LightShafts::isFallen))
        {
            if (!lights(level, entity))
                continue;
            var random = level.getRandom();
            level.addParticle(ParticleTypes.END_ROD, entity.getX() + (random.nextDouble() - 0.5) * entity.getBbWidth(),
                    entity.getY() + random.nextDouble() * entity.getBbHeight(), entity.getZ() + (random.nextDouble() - 0.5) * entity.getBbWidth(), 0, 0.02, 0);
        }
    }

    /** The light shafts in the chunks around a position. */
    static Iterable<LightShaftTile> near(Level level, BlockPos pos)
    {
        var found = new java.util.ArrayList<LightShaftTile>();
        var centre = ChunkPos.containing(pos);
        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dz = -1; dz <= 1; dz++)
            {
                var chunk = level.getChunkSource().getChunkNow(centre.x() + dx, centre.z() + dz);
                if (chunk == null)
                    continue;
                for (var tile : chunk.getBlockEntities().values())
                {
                    if (tile instanceof LightShaftTile shaft)
                        found.add(shaft);
                }
            }
        }
        return found;
    }
}
