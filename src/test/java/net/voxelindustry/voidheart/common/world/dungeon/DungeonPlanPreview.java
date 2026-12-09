package net.voxelindustry.voidheart.common.world.dungeon;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import static net.voxelindustry.voidheart.common.world.dungeon.DungeonMaterial.*;

/**
 * Draws cuts through generated dungeons to review layouts without starting a game. Run with {@code DUNGEON_PREVIEW=true}, images go to build/dungeon-preview.
 */
@EnabledIfEnvironmentVariable(named = "DUNGEON_PREVIEW", matches = "true")
class DungeonPlanPreview
{
    private static final int SCALE = 3;

    @Test
    void drawCuts() throws IOException
    {
        var folder = new File("build/dungeon-preview");
        folder.mkdirs();
        for (var size : DungeonSize.values())
        {
            for (var theme : DungeonTheme.values())
            {
                if (!theme.comesIn(size))
                    continue;

                for (var layout : DungeonLayout.values())
                {
                    if (theme.isAlwaysBuried() && layout == DungeonLayout.FLOATING)
                        continue;
                    long start = System.nanoTime();
                    var plan = DungeonPlan.generate(new DungeonBlueprint(size, theme, 3, layout, 1234L + theme.ordinal()));
                    System.out.printf("%s %s %s: %d ms, %d rooms, %d chests, %d traps, %d sentinels%n", size, theme, layout, (System.nanoTime() - start) / 1_000_000, plan.rooms().size(), plan.chests().size(),
                            plan.traps().size(), plan.mobs().stream().filter(mob -> mob.mob() == DungeonMob.SENTINEL_STATUE).count());
                    if (size != DungeonSize.LARGE || theme == DungeonTheme.TEMPLE || theme == DungeonTheme.FOREST || theme == DungeonTheme.SALT_PITS || theme == DungeonTheme.MONASTERY)
                        draw(plan, new File(folder, size.getSerializedName() + "_" + theme.getSerializedName() + "_" + layout.name().toLowerCase() + ".png"));
                }
            }
        }
    }

    private static void draw(DungeonPlan plan, File file) throws IOException
    {
        var grid = plan.grid();
        int edge = grid.width;
        int panel = edge * SCALE + 6;
        var image = new BufferedImage(panel * 3, panel, BufferedImage.TYPE_INT_RGB);

        int[] entry = plan.entry();
        drawSideCut(image, grid, entry[2], 0, SCALE);
        drawSideCut(image, grid, edge / 2, panel, SCALE);
        drawTopCut(image, grid, entry[1] + 2, panel * 2, SCALE);
        ImageIO.write(image, "png", file);
    }

    private static void drawSideCut(BufferedImage image, DungeonGrid grid, int z, int offsetX, int scale)
    {
        for (int y = 0; y < grid.height; y++)
        {
            for (int x = 0; x < grid.width; x++)
                paint(image, offsetX + x * scale, (grid.height - 1 - y) * scale, scale, color(grid.material(x, y, z)));
        }
    }

    private static void drawTopCut(BufferedImage image, DungeonGrid grid, int y, int offsetX, int scale)
    {
        for (int z = 0; z < grid.depth; z++)
        {
            for (int x = 0; x < grid.width; x++)
                paint(image, offsetX + x * scale, z * scale, scale, color(grid.material(x, y, z)));
        }
    }

    private static void paint(BufferedImage image, int px, int py, int scale, int color)
    {
        for (int dy = 0; dy < scale; dy++)
        {
            for (int dx = 0; dx < scale; dx++)
                image.setRGB(px + dx, py + dy, color);
        }
    }

    private static int color(DungeonMaterial material)
    {
        if (material.isCrystal())
        {
            return switch (material.crystalKind())
            {
                case AZURIUM -> 0x33AAFF;
                case RUBRUM -> 0xFF3344;
                case MEMORIAM -> 0xFFEE66;
            };
        }
        if (material == UNSET || material == AIR)
            return 0x0B0B12;
        if (material == POCKET_WALL)
            return 0x000000;
        if (material == ROCK)
            return 0x2A2A38;
        if (material == ROCK_NATIVE)
            return 0x4A4638;
        if (material == VEIN || material == VEIN_WRITHING || material == VEIN_BLOSSOM || material == VEIN_MAW)
            return 0x6A2A9A;
        if (material == TEMPLATE)
            return 0x7A5AC8;
        if (material == FLUID)
            return 0x2FBF6F;
        if (material == CHEST)
            return 0xFF9900;
        if (material == TRAPPED_CHEST || material == TRAP_TILE)
            return 0xFF2244;
        if (material == PORTCULLIS_HOUSING)
            return 0xFFF040;
        if (material == TREANT)
            return 0xE02060;
        if (material == LANTERN || material == GLOW || material == CANDLE || material == CAMPFIRE)
            return 0xFFDD88;
        if (material.name().startsWith("METAL"))
            return 0xD8C050;
        if (material == LEAVES || material == PLANT || material == TALL_PLANT || material == HANGING || material == SOIL)
            return 0x4C8A3A;
        if (material == LOG || material == STEM || material == PLANKS || material == FRAME || material == ROOF_STAIRS)
            return 0x8A5A30;
        if (material == CAP || material == CAP_GILL || material == CAP_GLOW)
            return 0xC83A20;
        if (material == CORAL_BLOCK || material == CORAL_GROWTH || material == ANEMONE)
            return 0xD86AB0;
        if (material == KELP || material == KELP_TIP || material == DRIFT_ALGAE || material == DRIFT_ALGAE_TIP || material == GLOW_ALGAE)
            return 0x2FAF8F;
        if (material == SMOKER_VENT || material == VENT_CHIMNEY)
            return 0xFF5A1A;
        if (material == WHALE_BONE)
            return 0xF0E8D0;
        if (material == ICICLE_BASE || material == ICICLE_MIDDLE || material == ICICLE_TIP)
            return 0xBFE4FF;
        if (material == BREACH)
            return 0x40C0FF;
        if (material == EFFIGY)
            return 0x7A5CFF;
        if (material == CRUMBLE)
            return 0xFF40A0;
        if (material == NET)
            return 0xE0E0E0;
        if (material == GUST)
            return 0x40FFC0;
        if (material == SALT_GLOW)
            return 0xF6D2B8;
        if (material == FIREDAMP_SEEP || material == FIREDAMP_LAMP)
            return 0x4AD0FF;
        if (material == ORE_CART || material == RAIL || material == RAIL_SLOPE)
            return 0xC3713F;
        if (material == ROTTEN_TIMBER)
            return 0x5A3A1A;
        if (material == STAIRS || material == LADDER)
            return 0xE0E0FF;
        if (material == GEODE_RIND)
            return 0x5A3A78;
        if (material == CANOPY)
            return 0x8FD8C8;
        if (material.name().endsWith("AZURIUM") || material.name().endsWith("AZURIUM_HABITED"))
            return material.name().startsWith("RESONANT") || material.name().startsWith("SINGING") ? 0xA8E0FF : 0x33AAFF;
        if (material.name().endsWith("RUBRUM") || material.name().endsWith("RUBRUM_HABITED"))
            return material.name().startsWith("RESONANT") || material.name().startsWith("SINGING") ? 0xFFA0B0 : 0xFF3344;
        if (material == VELVET || material == SEAT)
            return 0xA3203A;
        if (material == BOARDS)
            return 0x6A4428;
        if (material == MARBLE || material == MARBLE_INLAY)
            return 0xE8E4DC;
        if (material == FRESCO)
            return 0xD89AA0;
        if (material == STAGE_TRAP)
            return 0xFF7A1A;
        if (material == STAGE_LIFT || material == LIFT_WINCH)
            return 0x40E0C0;
        if (material == CHANDELIER)
            return 0xFFE060;
        if (material == LIMELIGHT)
            return 0xFFFFFF;
        return 0x9A9AA6;
    }
}
