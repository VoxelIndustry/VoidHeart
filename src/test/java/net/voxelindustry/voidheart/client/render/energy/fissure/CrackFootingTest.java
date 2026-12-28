package net.voxelindustry.voidheart.client.render.energy.fissure;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CrackFootingTest
{
    private static final int   COUNT = 6;
    private static final float REACH = 0.8F;

    @Test
    void pointsLieBetweenTheEdgesOfEveryCrack()
    {
        for (long seed = 1; seed <= 200; seed++)
        {
            for (int width = 1; width <= 5; width++)
                check(seed * 0x9E3779B97F4A7C15L, CrackShape.fissureLength(width), CrackShape.fissureHalf(width), false, 0);
            check(seed, CrackShape.woundLength(false), CrackShape.woundHalf(false), true, 0);
            check(seed, CrackShape.woundLength(true), CrackShape.woundHalf(true), true, 0);
            check(seed, CrackShape.fissureLength(3), CrackShape.fissureHalf(3), false, 0.6F);
        }
    }

    private static void check(long seed, float length, float half, boolean wound, float closed)
    {
        var shape = new CrackShape();
        shape.build(seed, length, half, wound, (joint, edge) -> 0, closed);
        for (int i = 0; i < COUNT; i++)
        {
            float along = CrackFooting.along(i, COUNT, REACH, length, closed);
            float across = shape.centerAt(along);
            int joint = 0;
            while (joint < CrackShape.JOINTS - 2 && along > shape.along[joint + 1])
                joint++;
            float share = (along - shape.along[joint]) / (shape.along[joint + 1] - shape.along[joint]);
            float left = shape.left[joint] + share * (shape.left[joint + 1] - shape.left[joint]);
            float right = shape.right[joint] + share * (shape.right[joint + 1] - shape.right[joint]);
            assertTrue(share >= 0 && share <= 1, "A point should lie within the crack's length, at " + along + " of " + length);
            assertTrue(across < left && across > right, "A point should lie in the open crack, " + across + " between " + right + " and " + left);
        }
    }
}
