package net.voxelindustry.voidheart.common.world.shores;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;

import static net.voxelindustry.voidheart.common.world.shores.ShoresTerrain.*;

/**
 * Draws the coast to review it without starting a game: the whole coast from above, one dominion at a block a pixel, cuts from the sea to the headlands
 * and along a border, a citadel from above, along its way and across its hall, a muster from above, along its road and across each kiln, and a strand's
 * wrecks from above with each kind cut both ways. Run with {@code DUNGEON_PREVIEW=true}, images go to build/shores-preview.
 */
@EnabledIfEnvironmentVariable(named = "DUNGEON_PREVIEW", matches = "true")
class ShoresPreview
{
    private static final File FOLDER = new File("build/shores-preview");
    private static final long SEED = 42;
    private static final int  OVERVIEW_STEP = 4;
    private static final int  VOID = 0x07050A;
    private static final int  UNDERSIDE = 0x2A2030;
    private static final int  PLAN_SCALE = 4;
    private static final int  CUT_HEIGHT = 200;
    private static final int  CITADEL_CUT_HEIGHT = 240;
    private static final int  MUSTER_CUT_HEIGHT = 110;
    private static final int  WRECK_SCALE = 8;
    private static final ShoresPlan PLAN = ShoresPlan.of(SEED);

    @Test
    void draw() throws IOException
    {
        FOLDER.mkdirs();
        var plan = ShoresPlan.of(SEED);
        ImageIO.write(overview(plan), "png", new File(FOLDER, "coast.png"));
        int dominion = 2;
        ImageIO.write(dominion(dominion), "png", new File(FOLDER, "dominion_" + dominion + ".png"));
        ImageIO.write(dominion(ShoresPlan.DOMINIONS - 1), "png", new File(FOLDER, "dominion_east_end.png"));
        int middle = VoidShores.landing(dominion).getX();
        ImageIO.write(cutInland(middle), "png", new File(FOLDER, "cut_inland.png"));
        for (int border = 1; border <= 2; border++)
        {
            int x = WEST + border * VoidShores.DOMINION_WIDTH;
            ImageIO.write(cutAlong(-400, x - 120, x + 120), "png",
                    new File(FOLDER, "cut_border_" + plan.borderWest(border).name().toLowerCase(Locale.ROOT) + ".png"));
        }
        ImageIO.write(cutAlong(-(int) PASS_AT, WEST + VoidShores.DOMINION_WIDTH - 120, WEST + VoidShores.DOMINION_WIDTH + 120), "png",
                new File(FOLDER, "cut_border_pass.png"));

        for (int shown : new int[] { dominion, ShoresPlan.PRECENTOR_DOMINION })
        {
            var citadel = plan.citadel(shown);
            String name = shown == ShoresPlan.PRECENTOR_DOMINION ? "precentor" : "dominion_" + shown;
            ImageIO.write(citadelPlan(citadel), "png", new File(FOLDER, "citadel_" + name + "_plan.png"));
            ImageIO.write(cutInland(citadel.axis(), ShoresCitadel.WAY_START - 30, citadel.forecourt() + ShoresCitadel.LENGTH + 20, CITADEL_CUT_HEIGHT), "png",
                    new File(FOLDER, "citadel_" + name + "_way.png"));
            ImageIO.write(cutAlong(-(citadel.forecourt() + 50), citadel.axis() - 40, citadel.axis() + 40, CITADEL_CUT_HEIGHT), "png",
                    new File(FOLDER, "citadel_" + name + "_hall.png"));

            var muster = plan.muster(shown);
            ImageIO.write(musterPlan(muster), "png", new File(FOLDER, "muster_" + name + "_plan.png"));
            ImageIO.write(cutInland(muster.axis(), ShoresMuster.ROAD_START - 20, ShoresCitadel.WAY_START + 40, MUSTER_CUT_HEIGHT), "png",
                    new File(FOLDER, "muster_" + name + "_road.png"));
            for (int index = 0; index < muster.kilns().size(); index++)
            {
                var kiln = muster.kilns().get(index);
                ImageIO.write(cutAlong(kiln[2], muster.axis() - ShoresMuster.CAMP_HALF - 8, muster.axis() + ShoresMuster.CAMP_HALF + 8, MUSTER_CUT_HEIGHT),
                        "png", new File(FOLDER, "muster_" + name + "_kiln_" + index + ".png"));
            }
        }

        var camp = plan.camp(ShoresLanding.SEALED);
        ImageIO.write(planView(camp.west() - ShoresCamp.BLEND - 4, camp.west() + ShoresCamp.WIDTH + ShoresCamp.BLEND + 4, ShoresCamp.SOUTH - ShoresCamp.BLEND - 4,
                ShoresCamp.SOUTH + ShoresCamp.DEPTH + ShoresCamp.BLEND + 4, camp.level()), "png", new File(FOLDER, "camp_plan.png"));
        ImageIO.write(cutAlong(-(ShoresCamp.SOUTH + 27), camp.west() - 24, camp.west() + ShoresCamp.WIDTH + 24, MUSTER_CUT_HEIGHT), "png",
                new File(FOLDER, "camp_cut_pavilion.png"));

        int west = VoidShores.dominionWest(dominion);
        ImageIO.write(planView(west, west + VoidShores.DOMINION_WIDTH, 0, STRAND, STRAND_TOP), "png", new File(FOLDER, "wrecks_dominion_" + dominion + ".png"));
        var drawn = new HashSet<String>();
        for (int shown = 0; shown < ShoresPlan.DOMINIONS; shown++)
        {
            for (var wreck : plan.wrecks(shown).wrecks())
            {
                String name = wreck.kind().name().toLowerCase(Locale.ROOT) + (wreck.tide() ? "_tide" : "");
                if (!drawn.add(name))
                    continue;
                ImageIO.write(wreckPlan(wreck), "png", new File(FOLDER, "wreck_" + name + "_plan.png"));
                ImageIO.write(wreckCut(wreck, true), "png", new File(FOLDER, "wreck_" + name + "_cut_x.png"));
                ImageIO.write(wreckCut(wreck, false), "png", new File(FOLDER, "wreck_" + name + "_cut_z.png"));
            }
        }
    }

    /** A wreck's box from above, its highest block in each column shaded by its height over the land, chests red and stairs blue. */
    private static BufferedImage wreckPlan(ShoresWreck wreck)
    {
        int width = wreck.maxX() - wreck.minX() + 1;
        int depth = wreck.maxZ() - wreck.minZ() + 1;
        var image = new BufferedImage(width * WRECK_SCALE, depth * WRECK_SCALE, BufferedImage.TYPE_INT_RGB);
        for (int z = wreck.minZ(); z <= wreck.maxZ(); z++)
        {
            for (int x = wreck.minX(); x <= wreck.maxX(); x++)
            {
                int land = wreck.land(x, z);
                int color = scale(0xCFC3A4, 0.8F);
                var span = wreck.span(x, z);
                if (span != null)
                {
                    for (int y = span[1]; y >= span[0]; y--)
                    {
                        int code = wreck.code(x, y, z);
                        if (code != 0 || y <= land)
                        {
                            if (code != 0)
                                color = scale(wreckColor(wreck, code), 0.6F + (y - land) / 20F);
                            break;
                        }
                    }
                }
                fill(image, (x - wreck.minX()) * WRECK_SCALE, (z - wreck.minZ()) * WRECK_SCALE, color);
            }
        }
        return image;
    }

    /** A cut through a wreck's middle, along x or along z, with the land under it. */
    private static BufferedImage wreckCut(ShoresWreck wreck, boolean alongX)
    {
        int[] foot = wreck.footprint();
        int across = alongX ? (foot[1] + foot[3]) / 2 : (foot[0] + foot[2]) / 2;
        int from = alongX ? wreck.minX() : wreck.minZ();
        int to = alongX ? wreck.maxX() : wreck.maxZ();
        int low = wreck.minY();
        int high = wreck.maxY();
        var image = new BufferedImage((to - from + 1) * WRECK_SCALE, (high - low + 1) * WRECK_SCALE, BufferedImage.TYPE_INT_RGB);
        for (int at = from; at <= to; at++)
        {
            int x = alongX ? at : across;
            int z = alongX ? across : at;
            int land = wreck.land(x, z);
            for (int y = low; y <= high; y++)
            {
                int code = wreck.code(x, y, z);
                int color = code != 0 ? wreckColor(wreck, code) : y <= land ? 0x8A8070 : VOID;
                fill(image, (at - from) * WRECK_SCALE, (high - y) * WRECK_SCALE, color);
            }
        }
        return image;
    }

    private static void fill(BufferedImage image, int px, int py, int color)
    {
        for (int dx = 0; dx < WRECK_SCALE; dx++)
            for (int dy = 0; dy < WRECK_SCALE; dy++)
                image.setRGB(px + dx, py + dy, color);
    }

    /** A wreck's block by its kind, each code a shade of its own so the wreck's parts read, chests red, stairs blue and drifts sand. */
    private static int wreckColor(ShoresWreck wreck, int code)
    {
        if ((code & ShoresWreck.CHEST) != 0)
            return 0xE04040;
        if ((code & ShoresWreck.DRIFT) != 0)
            return 0xE8DCB8;
        if (wreck.isStair(code))
            return 0x40B0E0;
        int base = switch (wreck.kind())
        {
            case DUNGEON -> 0x8E78B0;
            case DAEDALUS -> 0xC9A36A;
            case OVERWORLD -> 0x6FA04A;
        };
        int raw = code & 0xFF;
        return scale(base, 0.6F + raw * 37 % 17 / 30F);
    }

    /** A citadel and the way's top from above, each block four pixels, the highest thing in each column shaded by its height. */
    private static BufferedImage citadelPlan(ShoresCitadel citadel)
    {
        return planView(citadel.axis() - ShoresCitadel.HALF - 8, citadel.axis() + ShoresCitadel.HALF + 8, citadel.forecourt() - 60,
                citadel.forecourt() + ShoresCitadel.LENGTH + 10, citadel.level());
    }

    /** A muster from above, from the road's end at the tide to the way's first gate. */
    private static BufferedImage musterPlan(ShoresMuster muster)
    {
        return planView(muster.axis() - ShoresMuster.CAMP_HALF - 16, muster.axis() + ShoresMuster.CAMP_HALF + 16, ShoresMuster.ROAD_START - 8,
                ShoresCitadel.WAY_START + 16, muster.terraces().getFirst().level());
    }

    /** What was built from above, each block four pixels, the highest thing in each column shaded by its height over a base. */
    private static BufferedImage planView(int west, int east, int from, int to, int base)
    {
        var image = new BufferedImage((east - west) * PLAN_SCALE, (to - from) * PLAN_SCALE, BufferedImage.TYPE_INT_RGB);
        for (int x = west; x < east; x++)
        {
            for (int inland = from; inland < to; inland++)
            {
                int color = shade(x, -inland, 1);
                int top = surface(PLAN, x, -inland);
                int land = top(PLAN, x, -inland);
                search:
                for (var structure : PLAN.structures(dominionNear(x)))
                {
                    var span = structure.builtSpan(x, -inland);
                    if (span == null)
                        continue;
                    for (int y = span[1]; y >= span[0]; y--)
                    {
                        var build = structure.at(x, y, -inland, land);
                        if (build.solid() || build == ShoresBuild.EMPTY && y <= top)
                        {
                            if (build == ShoresBuild.WRECK)
                                color = scale(wreckColor(((ShoresWrecks) structure).wreckAt(x, -inland), ((ShoresWrecks) structure).wreckAt(x, -inland)
                                        .code(x, y, -inland)), 0.55F + (y - base) / 20F);
                            else if (build == ShoresBuild.CAMP)
                                color = scale(campColor(((ShoresCamp) structure).code(x, y, -inland)), 0.8F + (y - base) / 20F);
                            else if (build.solid())
                                color = scale(color(build), 0.55F + (y - base) / 90F);
                            break search;
                        }
                    }
                }
                for (int dx = 0; dx < PLAN_SCALE; dx++)
                    for (int dy = 0; dy < PLAN_SCALE; dy++)
                        image.setRGB((x - west) * PLAN_SCALE + dx, (to - 1 - inland) * PLAN_SCALE + dy, color);
            }
        }
        return image;
    }

    private static int color(ShoresBuild build)
    {
        return switch (build)
        {
            case ASHLAR -> 0xE3DDCA;
            case BLED, BLED_END -> 0x2A1A22;
            case RUNE -> 0x7CE39A;
            case FLAGSTONE -> 0xCFC9B6;
            case STAIR, STAIR_SOUTH -> 0xB0A996;
            case NICHE_BASE, NICHE_SHAFT, NICHE_ARCH -> 0x4A443C;
            case FILL -> 0x3A2F44;
            case KILN -> 0x5FD889;
            case WRECK -> 0x8E78B0;
            case LAMP -> 0xE8F2C8;
            case TALLY -> 0x9CF6B5;
            case GRILLE -> 0x8E8A7E;
            case APPARATUS -> 0x6B5530;
            case LECTERN -> 0x5A3E2A;
            case RELIEF -> 0xE8DFC4;
            case CAMP -> 0x8A7C64;
            case EMPTY, AIR -> VOID;
        };
    }

    private static int campColor(int code)
    {
        return switch (CampBlock.of(code))
        {
            case DECK -> 0x4A3424;
            case POLE, LOG -> 0x2E2016;
            case CANVAS, CANVAS_STAIRS, CANVAS_SLAB -> 0xB8AE98;
            case CAMPFIRE -> 0xC0502A;
            case ATELIER_PROP -> 0xC9A040;
            case UNDERWAY_PROP -> 0x6E8A6A;
            case NONE -> VOID;
        };
    }

    private static BufferedImage overview(ShoresPlan plan)
    {
        int west = WEST - FRAY;
        int width = (EAST + FRAY - west) / OVERVIEW_STEP;
        int height = (DEPTH + 40 + 20) / OVERVIEW_STEP;
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int px = 0; px < width; px++)
        {
            for (int py = 0; py < height; py++)
            {
                int x = west + px * OVERVIEW_STEP;
                int z = -(DEPTH + 40) + py * OVERVIEW_STEP;
                image.setRGB(px, py, shade(x, z, OVERVIEW_STEP));
            }
        }
        var graphics = image.createGraphics();
        graphics.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
        {
            int px = (VoidShores.dominionWest(dominion) - west) / OVERVIEW_STEP;
            graphics.setColor(new Color(0x80FFFFFF, true));
            graphics.drawLine(px, 0, px, 6);
            graphics.setColor(Color.WHITE);
            graphics.drawString(plan.pilgrim(dominion).getSerializedName(), px + 4, 12);
            var landing = VoidShores.landing(dominion);
            graphics.setColor(new Color(0x4FC86A));
            graphics.fillRect((landing.getX() - west) / OVERVIEW_STEP - 1, (landing.getZ() + DEPTH + 40) / OVERVIEW_STEP - 1, 3, 3);
        }
        graphics.dispose();
        return image;
    }

    private static BufferedImage dominion(int dominion)
    {
        int west = VoidShores.dominionWest(dominion) - 64;
        int width = VoidShores.DOMINION_WIDTH + 128 + (dominion == ShoresPlan.DOMINIONS - 1 ? FRAY : 0);
        int height = DEPTH + 60;
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        for (int px = 0; px < width; px++)
        {
            for (int py = 0; py < height; py++)
                image.setRGB(px, py, shade(west + px, -(DEPTH + 40) + py, 1));
        }
        return image;
    }

    /** A column's ground shaded by its height and lit from the north-west, so slopes and cliffs read. */
    private static int shade(int x, int z, int step)
    {
        int top = surface(PLAN, x, z);
        if (top == NONE)
            return VOID;
        int north = surface(PLAN, x, z - step);
        int west = surface(PLAN, x - step, z);
        int steep = 0;
        for (int[] offset : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
        {
            int other = surface(PLAN, x + offset[0], z + offset[1]);
            if (other != NONE)
                steep = Math.max(steep, Math.abs(other - top));
        }
        int color = switch (ground(SEED, x, z, steep))
        {
            case BONE_SAND -> 0xCFC3A4;
            case BLACK_GLASS -> 0x1A1622;
            case ASH -> 0x77727A;
            case ROCK -> 0x4A3D56;
        };
        float light = 0.55F + (top - STRAND_TOP) / 160F;
        if (north != NONE && west != NONE)
            light += ((north - top) + (west - top)) * -0.06F / step;
        return scale(color, Math.clamp(light, 0.25F, 1.4F));
    }

    private static BufferedImage cutInland(int x)
    {
        return cutInland(x, -20, DEPTH + 40, CUT_HEIGHT);
    }

    private static BufferedImage cutInland(int x, int from, int to, int height)
    {
        var image = new BufferedImage(to - from, height, BufferedImage.TYPE_INT_RGB);
        for (int px = 0; px < to - from; px++)
            column(image, px, x, -(from + px), height);
        return image;
    }

    private static BufferedImage cutAlong(int z, int fromX, int toX)
    {
        return cutAlong(z, fromX, toX, CUT_HEIGHT);
    }

    private static BufferedImage cutAlong(int z, int fromX, int toX, int height)
    {
        var image = new BufferedImage(toX - fromX, height, BufferedImage.TYPE_INT_RGB);
        for (int px = 0; px < toX - fromX; px++)
            column(image, px, fromX + px, z, height);
        return image;
    }

    private static void column(BufferedImage image, int px, int x, int z, int height)
    {
        int top = surface(PLAN, x, z);
        for (int py = 0; py < height; py++)
            image.setRGB(px, py, VOID);
        if (top == NONE)
            return;
        int bottom = bottom(SEED, x, z, top);
        var ground = ground(SEED, x, z, 0);
        for (int y = bottom; y <= top; y++)
        {
            int py = height - 1 - y;
            if (py < 0 || py >= height)
                continue;
            int depth = top - y;
            int color = depth < ground.depth ? switch (ground)
            {
                case BONE_SAND -> 0xCFC3A4;
                case BLACK_GLASS -> 0x1A1622;
                case ASH -> 0x77727A;
                case ROCK -> 0x4A3D56;
            } : y == bottom ? UNDERSIDE : 0x3A2F44;
            image.setRGB(px, py, color);
        }
        int land = top(PLAN, x, z);
        for (var structure : PLAN.structures(dominionNear(x)))
        {
            var span = structure.builtSpan(x, z);
            if (span == null)
                continue;
            for (int y = span[0]; y <= span[1]; y++)
            {
                int py = height - 1 - y;
                var build = structure.at(x, y, z, land);
                if (py >= 0 && py < height && build != ShoresBuild.EMPTY)
                    image.setRGB(px, py, build == ShoresBuild.AIR ? VOID : color(build));
            }
        }
        int strand = height - 1 - VoidShores.STRAND_Y;
        if ((image.getRGB(px, strand) & 0xFFFFFF) == VOID && px % 4 == 0)
            image.setRGB(px, strand, 0x302838);
    }

    private static int scale(int color, float light)
    {
        int r = Math.min(255, Math.round((color >> 16 & 0xFF) * light));
        int g = Math.min(255, Math.round((color >> 8 & 0xFF) * light));
        int b = Math.min(255, Math.round((color & 0xFF) * light));
        return r << 16 | g << 8 | b;
    }
}
