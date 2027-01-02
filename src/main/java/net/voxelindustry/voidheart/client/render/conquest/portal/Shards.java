package net.voxelindustry.voidheart.client.render.conquest.portal;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** The surface of a portal whose landing fell, broken into shards that slip out of its frame and fall. Pure but for being drawn, and unit tested. */
final class Shards
{
    private static final float PIECES   = 1.5F, STRAYS = 0.62F;
    private static final float WAITS    = 9, FALL = 0.028F, DRIFT = 0.035F, TURN = 0.09F;
    private static final float LINE     = 0.035F, STAR = 1 / 32F, LIFT = 0.006F;
    /** The shares of shards a little paler and with a star on them, and of sides that catch the light. */
    private static final float LIT      = 0.3F, STARRED = 0.7F, GLINTS = 0.4F;
    private static final int   NIGHT    = 0xFF0E0819, NIGHT_LIT = 0xFF1C1130, EDGE = 0xFF8B5AD6, EDGE_DIM = 0xFF3A2466, STARLIT = 0xFFCDBBF2;

    /** @param corners three places on the surface, from its own middle */
    record Shard(float x, float y, float[][] corners, float waits, float drift, float out, Vector3f axis, float turn, float shade)
    {
        /** Where it is so many ticks after the surface broke. */
        Matrix4f at(float ticks)
        {
            float since = Math.max(0, ticks - waits);
            return new Matrix4f().translation(x + drift * since, y - FALL * since * since, out * since).rotate(turn * since, axis);
        }
    }

    final List<Shard> all = new ArrayList<>();

    Shards(int wide, int tall, long seed)
    {
        var noise = new FarNoise(seed);
        int across = Math.round(wide * PIECES), up = Math.round(tall * PIECES);
        for (int row = 0; row < up; row++)
            for (int column = 0; column < across; column++)
            {
                float[] low = node(noise, column, row, across, up, wide, tall), right = node(noise, column + 1, row, across, up, wide, tall);
                float[] high = node(noise, column, row + 1, across, up, wide, tall), far = node(noise, column + 1, row + 1, across, up, wide, tall);
                boolean leans = noise.grain(column, row + 90) < 0.5F;
                shard(noise, column * 2, row, leans ? new float[][] { low, right, far } : new float[][] { low, right, high });
                shard(noise, column * 2 + 1, row, leans ? new float[][] { low, far, high } : new float[][] { right, far, high });
            }
    }

    private static float[] node(FarNoise noise, int column, int row, int across, int up, int wide, int tall)
    {
        float strayX = column == 0 || column == across ? 0 : (noise.grain(column, row + 10) - 0.5F) * STRAYS;
        float strayY = row == 0 || row == up ? 0 : (noise.grain(column, row + 50) - 0.5F) * STRAYS;
        return new float[] { (column + strayX) * wide / across - wide / 2F, (row + strayY) * tall / up };
    }

    private void shard(FarNoise noise, int x, int y, float[][] corners)
    {
        float middleX = (corners[0][0] + corners[1][0] + corners[2][0]) / 3, middleY = (corners[0][1] + corners[1][1] + corners[2][1]) / 3;
        for (int corner = 0; corner < 3; corner++)
            corners[corner] = new float[] { corners[corner][0] - middleX, corners[corner][1] - middleY };
        var axis = new Vector3f(noise.grain(x, y + 200) - 0.5F, (noise.grain(x, y + 240) - 0.5F) * 0.5F, (noise.grain(x, y + 280) - 0.5F) * 0.6F + 0.01F).normalize();
        all.add(new Shard(middleX, middleY, corners, noise.grain(x, y + 320) * WAITS, (noise.grain(x, y + 360) - 0.5F) * DRIFT, (noise.grain(x, y + 400) - 0.5F) * DRIFT * 2,
                axis, (0.4F + noise.grain(x, y + 440)) * TURN, noise.grain(x, y + 480)));
    }

    /** @param ground what none is seen under, where nothing else hides them */
    void draw(PoseStack.Pose pose, VertexConsumer buffer, float ticks, float ground)
    {
        for (var shard : all)
        {
            var at = shard.at(ticks);
            if (at.m31() < ground)
                continue;
            for (int side = -1; side <= 1; side += 2)
            {
                var corners = shard.corners;
                face(pose, buffer, at, side, 0, shard.shade < LIT ? NIGHT_LIT : NIGHT, corners[0], corners[1], corners[2], corners[2]);
                for (int edge = 0; edge < 3; edge++)
                    edge(pose, buffer, at, side, shard, edge);
                if (shard.shade > STARRED)
                    face(pose, buffer, at, side, LIFT, STARLIT, new float[] { -STAR, -STAR }, new float[] { STAR, -STAR }, new float[] { STAR, STAR }, new float[] { -STAR, STAR });
            }
        }
    }

    /** A strip as wide along the whole of one side of a shard, the light caught on some and not on others. */
    private static void edge(PoseStack.Pose pose, VertexConsumer buffer, Matrix4f at, int side, Shard shard, int edge)
    {
        float[] from = shard.corners[edge], to = shard.corners[(edge + 1) % 3];
        float glint = shard.shade * 7 + edge * 0.37F;
        int colour = glint - (float) Math.floor(glint) < GLINTS ? EDGE : EDGE_DIM;
        face(pose, buffer, at, side, LIFT, colour, from, to, inward(to), inward(from));
    }

    /** From a corner toward the shard's middle, which lies at nothing. */
    private static float[] inward(float[] corner)
    {
        float in = 1 - LINE * 2 / (float) Math.hypot(corner[0], corner[1]);
        return new float[] { corner[0] * in, corner[1] * in };
    }

    private static void face(PoseStack.Pose pose, VertexConsumer buffer, Matrix4f at, int side, float lift, int colour, float[]... corners)
    {
        for (int i = 0; i < 4; i++)
        {
            float[] corner = corners[side > 0 ? i : 3 - i];
            var to = at.transformPosition(corner[0], corner[1], lift * side, new Vector3f());
            buffer.addVertex(pose, to.x, to.y, to.z).setColor(colour);
        }
    }
}
