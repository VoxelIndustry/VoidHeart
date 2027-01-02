package net.voxelindustry.voidheart.client.render.conquest.portal;

import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.ArrayList;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class FarSightTest
{
    private static final int   RAYS = 1500, FAR = 410;
    private static final float STEP = 0.04F, BESIDE = 0.12F;

    /** Looks in along many ways and finds, wherever one comes to something, that a face was laid there. */
    @ParameterizedTest
    @EnumSource(Land.class)
    void whateverIsLookedAtIsLaid(Land land)
    {
        var random = new Random(land.ordinal() * 31L + 7);
        var missed = new ArrayList<String>();
        int met = 0;
        for (float[] opening : new float[][] { { 1, 3 }, { 2.5F, 5 }, { 8, 16 } })
        {
            var landing = new FarLanding(WorldSpec.of(random.nextInt(1000), WorldSize.MIDDLING, land, People.FEUDAL), opening[0], opening[1]);
            var boxes = boxes(landing.mesh());
            for (int ray = 0; ray < RAYS; ray++)
            {
                float x = (random.nextFloat() * 2 - 1) * opening[0], y = random.nextFloat() * opening[1];
                double turn = (random.nextDouble() - 0.5) * 2.6, lift = (random.nextDouble() - 0.6) * 0.5;
                float[] hit = hit(landing, x, y, Math.sin(turn), lift, -Math.cos(turn));
                if (hit == null)
                    continue;
                met++;
                if (!laid(boxes, hit))
                    missed.add("%.1f wide, from %.2f %.2f, at %.2f %.2f %.2f".formatted(opening[0] * 2, x, y, hit[0], hit[1], hit[2]));
            }
        }
        assertThat(met).isGreaterThan(RAYS);
        assertThat(missed).isEmpty();
    }

    private static float[] hit(FarLanding landing, float x, float y, double alongX, double alongY, double alongZ)
    {
        for (float far = STEP; far < FAR; far += STEP)
        {
            float[] at = { (float) (x + alongX * far), (float) (y + alongY * far), (float) (alongZ * far) };
            int blockX = (int) Math.floor(at[0]), blockY = (int) Math.floor(at[1]), blockZ = (int) Math.floor(at[2]);
            if (at[1] > FarGrid.HIGH || Math.abs(at[0]) > FAR || at[2] < -FAR)
                return null;
            if (FarGrid.holds(blockX, blockY, blockZ) ? !landing.grid.empty(blockX, blockY, blockZ) : at[1] < landing.drawn(blockX, blockZ))
                return at;
        }
        return null;
    }

    private static float[][] boxes(int[] mesh)
    {
        var boxes = new float[mesh.length / FarMesh.PER_QUAD][];
        for (int quad = 0; quad < boxes.length; quad++)
        {
            float[] box = { 1e9F, 1e9F, 1e9F, -1e9F, -1e9F, -1e9F };
            for (int corner = 0; corner < 4; corner++)
                for (int axis = 0; axis < 3; axis++)
                {
                    float at = Float.intBitsToFloat(mesh[quad * FarMesh.PER_QUAD + corner * FarMesh.INTS + axis]);
                    box[axis] = Math.min(box[axis], at);
                    box[axis + 3] = Math.max(box[axis + 3], at);
                }
            boxes[quad] = box;
        }
        return boxes;
    }

    private static boolean laid(float[][] boxes, float[] at)
    {
        for (var box : boxes)
        {
            boolean within = true;
            for (int axis = 0; axis < 3 && within; axis++)
                within = at[axis] >= box[axis] - BESIDE && at[axis] <= box[axis + 3] + BESIDE;
            if (within)
                return true;
        }
        return false;
    }
}
