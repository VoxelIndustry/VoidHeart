package net.voxelindustry.voidheart.common.invasion.keep;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Locale;

/**
 * Draws a keep's fortress to review it without starting a game: from above at each stage, and cut through the keep both ways. Run with
 * {@code DUNGEON_PREVIEW=true}, images go to build/keep-preview.
 */
@EnabledIfEnvironmentVariable(named = "DUNGEON_PREVIEW", matches = "true")
class KeepPreview
{
    private static final File FOLDER = new File("build/keep-preview");
    private static final long SEED   = 0;
    private static final int  SCALE  = 6;
    private static final int  LAND   = 0x4A5A3A;
    private static final int  SKY    = 0x1A1E28;
    private static final int  LOW    = -8;
    private static final int  HIGH   = KeepPlan.KEEP_ROOF + 4;

    @Test
    void draw() throws IOException
    {
        FOLDER.mkdirs();
        var plan = KeepPlan.of(SEED);
        for (var stage : KeepStage.values())
            ImageIO.write(fromAbove(plan, stage), "png", new File(FOLDER, "plan_" + stage.name().toLowerCase(Locale.ROOT) + ".png"));
        ImageIO.write(cut(plan, true), "png", new File(FOLDER, "cut_along_x.png"));
        ImageIO.write(cut(plan, false), "png", new File(FOLDER, "cut_along_z.png"));
    }

    private static BufferedImage fromAbove(KeepPlan plan, KeepStage stage)
    {
        int reach = KeepPlan.REACH + 2;
        int size = (reach * 2 + 1) * SCALE;
        var image = new BufferedImage(size, size, BufferedImage.TYPE_INT_RGB);
        var grid = risen(plan, stage);
        for (int x = -reach; x <= reach; x++)
        {
            for (int z = -reach; z <= reach; z++)
            {
                int colour = LAND;
                for (int y = HIGH; y >= LOW; y--)
                {
                    int code = grid.code(x, y, z);
                    var block = KeepBlock.of(code);
                    if (block == KeepBlock.NONE || block == KeepBlock.AIR)
                    {
                        if (block == KeepBlock.AIR && y == 0 && grid.code(x, -1, z) == 0)
                            colour = shade(LAND, -1);
                        continue;
                    }
                    if (y < 0 && block == KeepBlock.FOUNDATION)
                        continue;
                    colour = shade(colour(block), y);
                    break;
                }
                fill(image, (x + reach) * SCALE, (z + reach) * SCALE, colour);
            }
        }
        return image;
    }

    private static BufferedImage cut(KeepPlan plan, boolean alongX)
    {
        int reach = KeepPlan.REACH + 2;
        int width = (reach * 2 + 1) * SCALE;
        int height = (HIGH - LOW + 1) * SCALE;
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        var grid = risen(plan, KeepStage.HANGAR);
        for (int along = -reach; along <= reach; along++)
        {
            for (int y = LOW; y <= HIGH; y++)
            {
                int code = alongX ? grid.code(along, y, 0) : grid.code(0, y, along);
                var block = KeepBlock.of(code);
                int colour = block == KeepBlock.NONE ? y < 0 ? LAND : SKY : block == KeepBlock.AIR ? 0x05060A : colour(block);
                fill(image, (along + reach) * SCALE, (HIGH - y) * SCALE, colour);
            }
        }
        return image;
    }

    /** The fortress as it stands once every piece up to a stage has risen. */
    private static Grid risen(KeepPlan plan, KeepStage stage)
    {
        var grid = new Grid();
        for (var piece : plan.pieces())
        {
            if (piece.stage().compareTo(stage) > 0)
                break;
            for (int at = 0; at < piece.size(); at++)
                grid.codes.put(piece.places()[at], piece.codes()[at]);
        }
        return grid;
    }

    private static final class Grid
    {
        final it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap codes = new it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap();

        int code(int x, int y, int z)
        {
            return codes.get(KeepPlan.pack(x, y, z));
        }
    }

    private static int colour(KeepBlock block)
    {
        return switch (block)
        {
            case FOUNDATION -> 0x2A2630;
            case MASONRY -> 0x4C4656;
            case TRIM, PILLAR -> 0x6A6276;
            case BAND -> 0x6E5A3C;
            case FLOOR -> 0x3A3644;
            case PAVING -> 0x5A5462;
            case STAIRS, SLAB -> 0x8A7FA0;
            case RAIL, BARS, GRATING -> 0x7A7A80;
            case ROOF -> 0x3E2E2A;
            case LAMP -> 0xFFB040;
            case SPIKE -> 0xC0C0C8;
            case BEACON -> 0xFFB040;
            default -> 0xFF00FF;
        };
    }

    private static int shade(int colour, int y)
    {
        float light = Math.clamp(0.75F + y * 0.02F, 0.4F, 1.4F);
        int r = Math.min(255, (int) ((colour >> 16 & 0xFF) * light));
        int g = Math.min(255, (int) ((colour >> 8 & 0xFF) * light));
        int b = Math.min(255, (int) ((colour & 0xFF) * light));
        return r << 16 | g << 8 | b;
    }

    private static void fill(BufferedImage image, int x, int y, int colour)
    {
        for (int dx = 0; dx < SCALE; dx++)
        {
            for (int dy = 0; dy < SCALE; dy++)
                image.setRGB(x + dx, y + dy, colour);
        }
    }
}
