package net.voxelindustry.voidheart.common.world.overworld;

import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;

/**
 * The shape a lone broken monolith takes in the overworld, drawn from its climate. Pure, so the odds can be tested without a world.
 *
 * @param kind      whether it still stands, sank into the ground or broke and fell
 * @param shown     blocks of the column above the ground
 * @param sunk      blocks of the column below the ground, only when buried
 * @param fall      the way the broken top fell, only when toppled
 * @param fallGap   air between the stump and the fallen piece
 * @param fallen    length of the fallen piece lying on the ground
 * @param rubble    loose voidstone pieces set into the ground around it
 */
public record MonolithRuin(Kind kind, int shown, int sunk, Direction fall, int fallGap, int fallen, int rubble)
{
    public enum Kind
    {
        STANDING,
        BURIED,
        TOPPLED
    }

    /**
     * What the land around a monolith adds to it: sand drifts against it in deserts and badlands, moss and vines grow over it where it is wet.
     */
    public enum Climate
    {
        TEMPERATE(4, 3, 3),
        SANDY(2, 5, 3),
        RED_SANDY(2, 5, 3),
        WET(3, 2, 5);

        private final int standing;
        private final int buried;
        private final int toppled;

        Climate(int standing, int buried, int toppled)
        {
            this.standing = standing;
            this.buried = buried;
            this.toppled = toppled;
        }

        Kind pick(RandomSource random)
        {
            int roll = random.nextInt(standing + buried + toppled);
            if (roll < standing)
                return Kind.STANDING;
            return roll < standing + buried ? Kind.BURIED : Kind.TOPPLED;
        }
    }

    public static final int MAX_FALLEN = 4;
    public static final int RUBBLE_RADIUS = 2;

    /**
     * @param minHeight lowest whole column, as the feature is configured
     * @param maxHeight highest whole column, exclusive
     */
    public static MonolithRuin plan(Climate climate, RandomSource random, int minHeight, int maxHeight)
    {
        int whole = minHeight + random.nextInt(Math.max(1, maxHeight - minHeight));
        var kind = climate.pick(random);
        int rubble = random.nextInt(4);
        return switch (kind)
        {
            case STANDING -> new MonolithRuin(kind, whole, 0, Direction.NORTH, 0, 0, rubble);
            case BURIED ->
            {
                int sunk = 1 + random.nextInt(2);
                yield new MonolithRuin(kind, Math.max(1, whole - sunk - 1), sunk, Direction.NORTH, 0, 0, rubble + 1);
            }
            case TOPPLED ->
            {
                int stump = 1 + random.nextInt(2);
                var fall = Direction.Plane.HORIZONTAL.getRandomDirection(random);
                int fallen = Math.min(MAX_FALLEN, Math.max(2, whole - stump));
                yield new MonolithRuin(kind, stump, 0, fall, random.nextInt(2), fallen, rubble + 1);
            }
        };
    }
}
