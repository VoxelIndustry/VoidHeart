package net.voxelindustry.voidheart.common.world.overworld.ruin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Rotation;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexLayout;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPattern;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPatterns;
import net.voxelindustry.voidheart.common.content.rune.complex.FaceSurface;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * An overworld ruin whose rune complex still runs, as blocks round its own corner and the faces its runes lie on. Its floor lies at height 0, level with the
 * land. Pure, so the complex can be proven to fit however the ruin crumbled and whichever way it is turned. Always small enough to lie within one chunk, so its
 * complex is laid whole as that chunk loads.
 *
 * @param pins the faces the complex's runes after the first lie on, by their number in its pattern
 */
public record RuneRuinPlan(Kind kind, int width, int depth, Map<BlockPos, Part> parts, RuneFace start, Map<Integer, RuneFace> pins)
{
    public enum Kind implements StringRepresentable
    {
        /** A plot still sown, reaped and stored by a Crop Farm. */
        PLOT("plot", 13, 9, "crop_farm"),
        /** A smeltery still fed and emptied by a Kiln Line. */
        KILN("kiln", 11, 8, "kiln_line");

        public static final StringRepresentable.EnumCodec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        private final String name;
        private final int    width;
        private final int    depth;
        private final String pattern;

        Kind(String name, int width, int depth, String pattern)
        {
            this.name = name;
            this.width = width;
            this.depth = depth;
            this.pattern = pattern;
        }

        public ComplexPattern pattern()
        {
            return ComplexPatterns.named(pattern);
        }

        /** How far the ruin runs along x once turned. */
        public int width(Rotation turn)
        {
            return turned(turn) ? depth : width;
        }

        public int depth(Rotation turn)
        {
            return turned(turn) ? width : depth;
        }

        private static boolean turned(Rotation turn)
        {
            return turn == Rotation.CLOCKWISE_90 || turn == Rotation.COUNTERCLOCKWISE_90;
        }

        @Override
        public String getSerializedName()
        {
            return name;
        }
    }

    public enum Part
    {
        BRICK(true),
        CRACKED(true),
        /** The dressed stone the runes were cut into. */
        POLISHED(true),
        PILLAR(true),
        SLAB(false),
        SOIL(false),
        WATER(false),
        CROP(false),
        /** Barrels, by what is rolled into them. */
        SEEDS(true),
        HARVEST(true),
        ORE(true),
        SMELTED(true);

        private final boolean solid;

        Part(boolean solid)
        {
            this.solid = solid;
        }

        /** Whether every side of it bears a rune. */
        public boolean solid()
        {
            return solid;
        }

        public boolean barrel()
        {
            return this == SEEDS || this == HARVEST || this == ORE || this == SMELTED;
        }
    }

    /** The tallest a ruin stands over its floor, all of it cleared of the land. */
    public static final int HEIGHT = 6;
    /** The most blocks a ruin takes along either side, a chunk's less one each way. */
    public static final int MOST = 14;

    public RuneRuinPlan
    {
        parts = Map.copyOf(parts);
        pins = Map.copyOf(pins);
    }

    public static RuneRuinPlan of(Kind kind, long seed)
    {
        var random = RandomSource.create(seed);
        return kind == Kind.PLOT ? plot(random) : kiln(random);
    }

    /** One row of crops between the barrel that sows it and the wall that reaps it, with the harvest's barrel down that wall. */
    private static RuneRuinPlan plot(RandomSource random)
    {
        var kind = Kind.PLOT;
        var parts = new HashMap<BlockPos, Part>();
        floor(parts, kind, random);
        for (int x = 2; x <= 9; x++)
        {
            parts.put(new BlockPos(x, 0, 4), Part.SOIL);
            // A gap here and there, so whoever comes sees it sown again
            if (random.nextInt(4) > 0)
                parts.put(new BlockPos(x, 1, 4), Part.CROP);
        }
        // The slab keeps the water from freezing over
        parts.put(new BlockPos(5, 0, 3), Part.WATER);
        parts.put(new BlockPos(5, 1, 3), Part.SLAB);

        wall(parts, random, 1, 2, 6, 1, 2);
        wall(parts, random, 10, 2, 7, 2, 4);
        for (int z = 4; z <= 6; z++)
        {
            parts.put(new BlockPos(1, 1, z), Part.POLISHED);
            parts.put(new BlockPos(10, 1, z), Part.POLISHED);
        }
        parts.put(new BlockPos(1, 1, 4), Part.SEEDS);
        parts.put(new BlockPos(10, 1, 6), Part.HARVEST);
        corners(parts, kind, random);
        return new RuneRuinPlan(kind, kind.width, kind.depth, parts, RuneFace.of(1, 1, 4, Direction.EAST),
                Map.of(1, RuneFace.of(10, 1, 4, Direction.WEST), 2, RuneFace.of(10, 1, 6, Direction.WEST)));
    }

    /** A back wall with a barrel of ore at one end and one of metal at the other, and the rune that smelts on the floor between them. */
    private static RuneRuinPlan kiln(RandomSource random)
    {
        var kind = Kind.KILN;
        var parts = new HashMap<BlockPos, Part>();
        floor(parts, kind, random);
        for (int x = 1; x <= 9; x++)
        {
            int height = 2 + random.nextInt(3);
            for (int y = 1; y <= height; y++)
                parts.put(new BlockPos(x, y, 2), y == 1 ? Part.POLISHED : brick(random));
        }
        // What is left of its flue, tallest over the rune
        int flue = 4 + random.nextInt(2);
        for (int y = 1; y <= flue; y++)
            parts.put(new BlockPos(5, y, 1), Part.PILLAR);
        for (int x = 3; x <= 7; x++)
            for (int z = 3; z <= 5; z++)
                parts.put(new BlockPos(x, 0, z), Part.POLISHED);
        parts.put(new BlockPos(2, 1, 2), Part.ORE);
        parts.put(new BlockPos(8, 1, 2), Part.SMELTED);
        corners(parts, kind, random);
        return new RuneRuinPlan(kind, kind.width, kind.depth, parts, RuneFace.of(2, 1, 2, Direction.SOUTH),
                Map.of(1, RuneFace.of(5, 0, 4, Direction.UP), 2, RuneFace.of(8, 1, 2, Direction.SOUTH)));
    }

    /** The paving, whole inside and crumbling away along its rim. */
    private static void floor(Map<BlockPos, Part> parts, Kind kind, RandomSource random)
    {
        for (int x = 0; x < kind.width; x++)
            for (int z = 0; z < kind.depth; z++)
            {
                boolean rim = x == 0 || z == 0 || x == kind.width - 1 || z == kind.depth - 1;
                if (!rim || random.nextInt(5) < 3)
                    parts.put(new BlockPos(x, 0, z), brick(random));
            }
    }

    /** A broken wall along z, each column of it a height of its own. */
    private static void wall(Map<BlockPos, Part> parts, RandomSource random, int x, int fromZ, int toZ, int least, int most)
    {
        for (int z = fromZ; z <= toZ; z++)
        {
            int height = least + random.nextInt(most - least + 1);
            for (int y = 1; y <= height; y++)
                parts.put(new BlockPos(x, y, z), brick(random));
        }
    }

    /** A pillar at each corner, one of them always broken off low. */
    private static void corners(Map<BlockPos, Part> parts, Kind kind, RandomSource random)
    {
        int broken = random.nextInt(4);
        for (int corner = 0; corner < 4; corner++)
        {
            int x = (corner & 1) == 0 ? 0 : kind.width - 1;
            int z = (corner & 2) == 0 ? 0 : kind.depth - 1;
            int height = corner == broken ? 1 : 2 + random.nextInt(3);
            parts.put(new BlockPos(x, 0, z), Part.BRICK);
            for (int y = 1; y <= height; y++)
                parts.put(new BlockPos(x, y, z), Part.PILLAR);
        }
    }

    private static Part brick(RandomSource random)
    {
        return random.nextInt(3) == 0 ? Part.CRACKED : Part.BRICK;
    }

    /** The ruin turned as a structure is, still lying round its own corner. */
    public RuneRuinPlan turned(Rotation turn)
    {
        var turned = new HashMap<BlockPos, Part>();
        parts.forEach((pos, part) -> turned.put(turned(pos, turn), part));
        var moved = new HashMap<Integer, RuneFace>();
        pins.forEach((node, face) -> moved.put(node, turned(face, turn)));
        return new RuneRuinPlan(kind, kind.width(turn), kind.depth(turn), turned, turned(start, turn), moved);
    }

    private RuneFace turned(RuneFace face, Rotation turn)
    {
        return new RuneFace(turned(face.block(), turn), turn.rotate(face.facing()));
    }

    private BlockPos turned(BlockPos pos, Rotation turn)
    {
        return switch (turn)
        {
            case NONE -> pos;
            case CLOCKWISE_90 -> new BlockPos(depth - 1 - pos.getZ(), pos.getY(), pos.getX());
            case CLOCKWISE_180 -> new BlockPos(width - 1 - pos.getX(), pos.getY(), depth - 1 - pos.getZ());
            case COUNTERCLOCKWISE_90 -> new BlockPos(pos.getZ(), pos.getY(), width - 1 - pos.getX());
        };
    }

    /** The faces of its own stone that look onto the open, never the land's round it, which nobody can foretell. */
    FaceSurface surface()
    {
        Set<RuneFace> faces = new HashSet<>();
        parts.forEach((pos, part) ->
        {
            if (!part.solid())
                return;
            for (var side : Direction.values())
            {
                var front = pos.relative(side);
                // A rune looks out over a crop, as it would once one grew before it
                if (front.getY() > 0 && parts.getOrDefault(front, Part.CROP) == Part.CROP)
                    faces.add(new RuneFace(pos, side));
            }
        });
        return new FaceSurface(faces);
    }

    /** Where its complex lies, the same each time it is asked for. */
    public ComplexLayout layout()
    {
        return ComplexLayout.solve(kind.pattern().design().graph(), surface(), start, ComplexLayout.Reach.DEFAULT, pins);
    }
}
