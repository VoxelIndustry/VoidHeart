package net.voxelindustry.voidheart.common.invasion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Comparator;

/**
 * The flesh of a closed breach or of one of its nexuses dying back, from its middle outward a few columns a tick: what lay in the ground rots to barren
 * earth, and everything else of it is gone. It waits on columns not loaded, so it finishes once someone comes back.
 */
public final class BreachWithering
{
    public static final Codec<BreachWithering> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("x").forGetter(BreachWithering::x),
            Codec.INT.fieldOf("z").forGetter(BreachWithering::z),
            Codec.INT.fieldOf("radius").forGetter(BreachWithering::radius),
            Codec.INT.optionalFieldOf("done", 0).forGetter(BreachWithering::done)
    ).apply(instance, BreachWithering::new));

    // Columns ordered outward by distance, kept per radius since every one of a radius is the same
    private static final Int2ObjectOpenHashMap<int[]> RINGS = new Int2ObjectOpenHashMap<>();

    private final int x;
    private final int z;
    private final int radius;
    private       int done;

    public BreachWithering(int x, int z, int radius, int done)
    {
        this.x = x;
        this.z = z;
        this.radius = Math.clamp(radius, 0, 256);
        this.done = Math.max(0, done);
    }

    public int x()
    {
        return x;
    }

    public int z()
    {
        return z;
    }

    public int radius()
    {
        return radius;
    }

    public int done()
    {
        return done;
    }

    public boolean isDone()
    {
        return done >= ring(radius).length / 2;
    }

    /**
     * Withers the next few columns, waiting at the first not loaded and passing over land another invasion holds.
     *
     * @param held the land standing invasions hold, as {@link InvasionPurge#held}
     * @return whether it moved on
     */
    boolean tick(ServerLevel level, int columns, java.util.List<double[]> held)
    {
        var ring = ring(radius);
        int total = ring.length / 2;
        boolean moved = false;
        for (int step = 0; step < columns && done < total; step++)
        {
            int cx = x + ring[done * 2], cz = z + ring[done * 2 + 1];
            if (InvasionPurge.within(held, cx, cz, 0))
            {
                done++;
                moved = true;
                continue;
            }
            if (!level.isLoaded(new BlockPos(cx, level.getSeaLevel(), cz)))
                break;
            int changed = InvasionPurge.column(level, cx, cz, true);
            if (changed > 0)
                rot(level, cx, cz);
            done++;
            moved = true;
        }
        return moved;
    }

    private static void rot(ServerLevel level, int x, int z)
    {
        var random = level.getRandom();
        if (random.nextInt(6) != 0)
            return;
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), x + 0.5, y + 0.2, z + 0.5, 6,
                0.4, 0.2, 0.4, 0.02);
        level.sendParticles(ParticleTypes.SMOKE, x + 0.5, y + 0.3, z + 0.5, 2, 0.3, 0.1, 0.3, 0.01);
        if (random.nextInt(8) == 0)
            level.playSound(null, new BlockPos(x, y, z), SoundEvents.SCULK_BLOCK_BREAK, SoundSource.HOSTILE, 0.6F, 0.5F + random.nextFloat() * 0.2F);
    }

    /**
     * Every column within a radius as offsets, x then z, nearest first.
     */
    static synchronized int[] ring(int radius)
    {
        return RINGS.computeIfAbsent(radius, r ->
        {
            var cells = new ArrayList<int[]>();
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    if (dx * dx + dz * dz <= r * r)
                        cells.add(new int[] { dx, dz });
            cells.sort(Comparator.<int[]>comparingInt(cell -> cell[0] * cell[0] + cell[1] * cell[1]).thenComparingInt(cell -> cell[0])
                    .thenComparingInt(cell -> cell[1]));
            var flat = new int[cells.size() * 2];
            for (int i = 0; i < cells.size(); i++)
            {
                flat[i * 2] = cells.get(i)[0];
                flat[i * 2 + 1] = cells.get(i)[1];
            }
            return flat;
        });
    }
}
