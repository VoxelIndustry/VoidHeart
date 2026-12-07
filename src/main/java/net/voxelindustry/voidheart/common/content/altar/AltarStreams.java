package net.voxelindustry.voidheart.common.content.altar;

import com.mojang.math.Axis;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/**
 * The curving streams of items and experience drawn from pillars and skulls into an altar.
 */
public final class AltarStreams
{
    /**
     * Blocks over the altar's foot where its rift opens.
     */
    public static final float RIFT_HEIGHT = 3;

    private AltarStreams()
    {
    }

    /**
     * Where the item on an altar floats, which the streams flow into.
     */
    public static Vector3f altarTop(BlockPos altar)
    {
        return new Vector3f(altar.getX() + 0.5F, altar.getY() + 1 + 4 / 16F, altar.getZ() + 0.5F);
    }

    /**
     * Where a void altar's rift opens over it, which the offerings stream into and which pours into the catalyst.
     */
    public static Vector3f riftCenter(BlockPos altar)
    {
        return new Vector3f(altar.getX() + 0.5F, altar.getY() + RIFT_HEIGHT, altar.getZ() + 0.5F);
    }

    /**
     * @return both inner control points of a stream from the given start to the given end: it swings out to one side, back across to the other, and
     * rises or dips on the way
     */
    public static Vector3f[] controlPoints(RandomSource random, Vector3fc start, Vector3fc end)
    {
        var forward = new Vector3f(end).sub(start);
        float length = forward.length();
        forward.normalize();

        float dispersion = (random.nextBoolean() ? 1 : -1) * (random.nextFloat() * 50 + 20);
        var swing = Axis.YP.rotationDegrees(dispersion);
        var first = new Vector3f(forward).rotate(swing).mul(length * (random.nextFloat() / 3 + 0.2F)).add(start);
        var second = new Vector3f(forward).rotate(new Quaternionf(swing).conjugate()).mul(length * (random.nextFloat() / 3 + 0.5F)).add(start);

        float lift = random.nextBoolean() ? 1 : -1;
        first.add(0, lift * random.nextFloat() * 1.25F, 0);
        second.add(0, -lift * random.nextFloat() * 1.25F, 0);
        return new Vector3f[]{first, second};
    }
}
