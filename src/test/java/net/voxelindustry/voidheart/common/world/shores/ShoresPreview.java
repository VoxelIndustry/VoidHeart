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
 * wrecks from above with each kind cut both ways, a dominion's moorings from above and cut along their chains, and the Weeper's marks over its dominion
 * and close. Run with {@code DUNGEON_PREVIEW=true}, images go to build/shores-preview.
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
        // The drove roads from its moorings to its muster's road, with their cairns
        ImageIO.write(planView(west, west + VoidShores.DOMINION_WIDTH, ShoresDroves.SEA_EDGE - 8, ShoresMuster.CAMP_START + 24, STRAND_TOP), "png",
                new File(FOLDER, "droves_dominion_" + dominion + ".png"));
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

    @Test
    void drawMoorings() throws IOException
    {
        FOLDER.mkdirs();
        var drawn = new HashSet<String>();
        for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
        {
            for (var mooring : PLAN.moorings(dominion).moorings())
            {
                String name = mooring.world() == null ? "snapped" : mooring.world().kind().name().toLowerCase(Locale.ROOT);
                if (!drawn.add(name))
                    continue;
                ImageIO.write(mooringCut(mooring), "png", new File(FOLDER, "mooring_" + name + "_cut.png"));
                if (mooring.world() != null)
                {
                    ImageIO.write(wreckPlan(mooring.world()), "png", new File(FOLDER, "mooring_" + name + "_plan.png"));
                    ImageIO.write(wreckCut(mooring.world(), true), "png", new File(FOLDER, "mooring_" + name + "_world_cut_x.png"));
                }
            }
        }
        int west = VoidShores.dominionWest(2);
        ImageIO.write(planView(west, west + VoidShores.DOMINION_WIDTH, -160, STRAND, STRAND_TOP), "png", new File(FOLDER, "moorings_dominion_2.png"));
    }

    @Test
    void drawTombs() throws IOException
    {
        FOLDER.mkdirs();
        var drawn = new HashSet<String>();
        for (int dominion = 0; dominion < ShoresPlan.DOMINIONS; dominion++)
        {
            for (var tomb : PLAN.tombs(dominion).tombs())
            {
                String name = tomb.approach().name().toLowerCase(Locale.ROOT) + "_" + tomb.chambers().size();
                if (!drawn.add(name))
                    continue;
                int x = tomb.x();
                int feet = tomb.feet();
                int back = -tomb.bounds()[2] + 8;
                int near = Math.min(tomb.front() - ShoresTomb.LEDGE, tomb.stairEnd().inland()) - 8;
                int far = Math.max(back, tomb.stairEnd().inland() + 8);
                ImageIO.write(tombSlice(far - near, feet + 30 - (feet - 30), (a, b) -> new int[] { x, feet + 30 - b, -(near + a) }), "png",
                        new File(FOLDER, "tomb_" + name + "_cut_inland.png"));
                ImageIO.write(tombSlice(60, 60, (a, b) -> new int[] { x - 30 + a, feet + 30 - b, -tomb.front() }), "png",
                        new File(FOLDER, "tomb_" + name + "_front.png"));
                ImageIO.write(tombSlice(60, far - near, (a, b) -> new int[] { x - 30 + a, feet + 1, -(far - b) }), "png",
                        new File(FOLDER, "tomb_" + name + "_plan.png"));
            }
        }
    }

    @Test
    void drawMarks() throws IOException
    {
        FOLDER.mkdirs();
        for (var pilgrim : new ShoresPilgrim[] { ShoresPilgrim.WEEPER, ShoresPilgrim.FERRYMAN, ShoresPilgrim.LAMPLIGHTER, ShoresPilgrim.TALLYMAN,
                                                     ShoresPilgrim.ALMONER, ShoresPilgrim.THURIFER, ShoresPilgrim.PRECENTOR })
        {
            int dominion = PLAN.dominionOf(pilgrim);
            var marks = PLAN.marks(dominion).marks();
            int west = VoidShores.dominionWest(dominion);
            int from = STRAND - 16;
            int to = WAY + 16;
            // The muster and way bands from above, each mark ringed by the land it counts as covering
            var image = planView(west, west + VoidShores.DOMINION_WIDTH, from, to, STRAND_TOP);
            var graphics = image.createGraphics();
            graphics.setColor(new Color(0xC8, 0xB8, 0x90, 0x90));
            int cover = (int) ShoresMarks.COVER * PLAN_SCALE;
            for (var mark : marks)
            {
                int px = (mark.x() - west) * PLAN_SCALE;
                int py = (to - 1 + mark.z()) * PLAN_SCALE;
                graphics.drawOval(px - cover, py - cover, cover * 2, cover * 2);
                graphics.fillOval(px - 6, py - 6, 12, 12);
            }
            graphics.dispose();
            ImageIO.write(image, "png", new File(FOLDER, "marks_dominion_" + dominion + ".png"));
            // The first few close: from above, the higher a block the paler, and cut through the tallest stone's eyes toward the hollow, or along a
            // barque's keel
            String name = pilgrim.getSerializedName();
            for (int index = 0; index < Math.min(3, marks.size()); index++)
            {
                var mark = marks.get(index);
                int x = mark.x();
                int z = mark.z();
                int feet = mark.feet();
                int r = mark.reach();
                ImageIO.write(markTop(mark), "png", new File(FOLDER, "mark_" + name + "_" + index + "_plan.png"));
                boolean alongX;
                int cutX = x, cutZ = z;
                if (mark instanceof BellFrame frame)
                {
                    // Along its piers and wings, through the urn, the rope and the bell
                    alongX = frame.head().getAxis() != net.minecraft.core.Direction.Axis.X;
                    cutX = frame.urn()[0];
                    cutZ = frame.urn()[2];
                }
                else if (mark instanceof WeepingStones stones)
                {
                    int[] eye = stones.tallest().eye();
                    alongX = stones.tallest().face().getAxis() == net.minecraft.core.Direction.Axis.X;
                    cutX = eye[0];
                    cutZ = eye[2];
                }
                else if (mark instanceof CenserCourt court)
                {
                    // Down its stair, through the urn on its step and the censer hung over it
                    alongX = court.head().getAxis() == net.minecraft.core.Direction.Axis.X;
                    cutX = court.urn()[0];
                    cutZ = court.urn()[2];
                }
                else if (mark instanceof AlmsShrine shrine)
                {
                    // Up its flight, over the table and through the urn under its lintel to the back wall
                    alongX = shrine.head().getAxis() == net.minecraft.core.Direction.Axis.X;
                    cutX = shrine.urn()[0];
                    cutZ = shrine.urn()[2];
                }
                else if (mark instanceof TallyField field)
                {
                    // Along the field, through the ledger and the urn
                    alongX = field.head().getAxis() == net.minecraft.core.Direction.Axis.X;
                    cutX = field.urn()[0];
                    cutZ = field.urn()[2];
                }
                else if (mark instanceof LampAvenue avenue)
                {
                    // Along one row of its posts, through the shrine's piers on that side
                    alongX = avenue.head().getAxis() == net.minecraft.core.Direction.Axis.X;
                    cutX = x + LampAvenue.ROW * avenue.head().getClockWise().getStepX();
                    cutZ = z + LampAvenue.ROW * avenue.head().getClockWise().getStepZ();
                }
                else
                    alongX = ((StoneBarque) mark).bow().getAxis() == net.minecraft.core.Direction.Axis.X;
                int atX = cutX, atZ = cutZ;
                int over = mark instanceof BellFrame ? 10 : 7;
                ImageIO.write(tombSlice(r * 2 + 1, over + 5, (a, b) -> alongX ? new int[] { x - r + a, feet + over - b, atZ } : new int[] { atX, feet + over - b, z - r + a }),
                        "png", new File(FOLDER, "mark_" + name + "_" + index + "_cut.png"));
            }
        }
    }

    @Test
    void drawCrossings() throws IOException
    {
        FOLDER.mkdirs();
        boolean hold = false, bridge = false;
        for (int border = 1; border < ShoresPlan.DOMINIONS; border++)
        {
            int line = WEST + border * VoidShores.DOMINION_WIDTH;
            if (!hold && PLAN.hold(border) != null)
            {
                hold = true;
                var laid = PLAN.hold(border);
                int pass = laid.pass();
                int high = laid.base() + ShoresHold.TALL + 4;
                int low = laid.floor() - 8;
                // From above, across the wall along the track and along the wall through the gate and the tower
                ImageIO.write(crossingTop(line - 46, line + 46, pass - 26, pass + 26, low, high), "png", new File(FOLDER, "hold_plan.png"));
                ImageIO.write(tombSlice(93, high - low, (a, b) -> new int[] { line - 46 + a, high - b, -pass }), "png", new File(FOLDER, "hold_cut_track.png"));
                ImageIO.write(tombSlice(53, high - low, (a, b) -> new int[] { line, high - b, -(pass - 26 + a) }), "png", new File(FOLDER, "hold_cut_wall.png"));
            }
            if (!bridge && PLAN.bridge(border) != null)
            {
                bridge = true;
                var laid = PLAN.bridge(border);
                int pass = laid.pass();
                int high = laid.deck() + 5;
                int low = laid.deck() - 24;
                int from = laid.west() - ShoresBridge.APPROACH - 4;
                int to = laid.east() + ShoresBridge.APPROACH + 4;
                ImageIO.write(crossingTop(from, to, pass - 10, pass + 10, low, high), "png", new File(FOLDER, "bridge_plan.png"));
                ImageIO.write(tombSlice(to - from + 1, high - low, (a, b) -> new int[] { from + a, high - b, -pass }), "png", new File(FOLDER, "bridge_cut.png"));
                ImageIO.write(tombSlice(to - from + 1, high - low, (a, b) -> new int[] { from + a, high - b, -(pass + ShoresBridge.WIDE_HALF) }), "png",
                        new File(FOLDER, "bridge_face.png"));
            }
        }
    }

    @Test
    void drawLandmarks() throws IOException
    {
        FOLDER.mkdirs();
        // The survey from the landing to the camp, its marks the brick red of the rods' paint
        var survey = PLAN.survey();
        var camp = PLAN.camp(ShoresLanding.SEALED);
        int west = camp.west() - 8;
        int east = survey.start()[0] + 24;
        int near = -survey.start()[1] - 16;
        int far = ShoresCamp.SOUTH + ShoresCamp.DEPTH + 8;
        ImageIO.write(crossingTop(west, east, near, far, ShoresTerrain.STRAND_TOP - 6, ShoresTerrain.STRAND_TOP + 40, 3), "png", new File(FOLDER, "survey_plan.png"));
        int cairns = (int) survey.marks().stream().filter(ShoresSurvey.Mark::cairn).count();
        System.out.println("Survey: " + survey.marks().size() + " marks, " + cairns + " cairns of " + survey.stations().size() + " stations");

        for (boolean end : new boolean[] { true, false })
        {
            var tower = PLAN.isletTower(end);
            if (tower == null)
                continue;
            var mooring = tower.mooring();
            var chain = mooring.chain();
            String name = end ? "west" : "east";
            int high = mooring.deck() + ShoresMooring.ROOF + 4;
            int low = chain.bottom(chain.cells() - 1) - 6;
            ImageIO.write(crossingTop(mooring.x() - 70, mooring.x() + 70, -chain.lastZ() - 10, mooring.south() + 90, low, high, 3), "png",
                    new File(FOLDER, "islet_tower_" + name + "_plan.png"));
            int from = -chain.lastZ() - 4;
            int to = mooring.south() + ShoresMooring.TOWER_LENGTH + 6;
            ImageIO.write(tombSlice(to - from + 1, high - low, (a, b) -> new int[] { mooring.x(), high - b, -(to - a) }), "png",
                    new File(FOLDER, "islet_tower_" + name + "_cut.png"));
            System.out.println("Islet tower " + name + ": x " + mooring.x() + " fray " + ShoresTerrain.fray(mooring.x()) + " inland " + mooring.south()
                               + ", chain " + chain.cells() + " cells");
        }
    }

    /** A box of the coast from above, six pixels a block, each column the colour of its highest written block, darker the lower it lies. */
    private static BufferedImage crossingTop(int west, int east, int nearInland, int farInland, int low, int high)
    {
        return crossingTop(west, east, nearInland, farInland, low, high, 6);
    }

    private static BufferedImage crossingTop(int west, int east, int nearInland, int farInland, int low, int high, int scale)
    {
        var image = new BufferedImage((east - west + 1) * scale, (farInland - nearInland + 1) * scale, BufferedImage.TYPE_INT_RGB);
        for (int x = west; x <= east; x++)
        {
            for (int inland = nearInland; inland <= farInland; inland++)
            {
                int z = -inland;
                int color = VOID;
                for (int y = high; y >= low; y--)
                {
                    int written = writtenColor(x, y, z);
                    if (written != VOID)
                    {
                        color = scale(written, 0.5F + (y - low) / (float) (high - low) * 0.6F);
                        break;
                    }
                }
                int px = (x - west) * scale, py = (farInland - inland) * scale;
                for (int da = 0; da < scale; da++)
                    for (int db = 0; db < scale; db++)
                        image.setRGB(px + da, py + db, (da == 0 || db == 0) && color != VOID ? scale(color, 0.85F) : color);
            }
        }
        return image;
    }

    /** A mark from above, six pixels a block, each column the colour of its highest written block, darker the lower it lies. */
    private static BufferedImage markTop(ShoresMark mark)
    {
        final int scale = 6;
        int r = mark.reach();
        int size = r * 2 + 1;
        var image = new BufferedImage(size * scale, size * scale, BufferedImage.TYPE_INT_RGB);
        for (int a = 0; a < size; a++)
        {
            for (int b = 0; b < size; b++)
            {
                int x = mark.x() - r + a;
                int z = mark.z() - r + b;
                int color = VOID;
                for (int y = mark.feet() + Math.max(WeepingStones.TALLEST, StoneBarque.POST_MOST) + 1; y >= mark.feet() - 3; y--)
                {
                    int written = writtenColor(x, y, z);
                    if (written != VOID)
                    {
                        color = scale(written, 0.6F + (y - mark.feet()) * 0.1F);
                        break;
                    }
                }
                for (int da = 0; da < scale; da++)
                    for (int db = 0; db < scale; db++)
                        image.setRGB(a * scale + da, b * scale + db, (da == 0 || db == 0) && color != VOID ? scale(color, 0.85F) : color);
            }
        }
        return image;
    }

    /** A slice through the coast as it is written, six pixels a block, each pixel's block given by where it falls on the slice. */
    private static BufferedImage tombSlice(int across, int down, java.util.function.BiFunction<Integer, Integer, int[]> block)
    {
        final int scale = 6;
        var image = new BufferedImage(across * scale, down * scale, BufferedImage.TYPE_INT_RGB);
        for (int a = 0; a < across; a++)
        {
            for (int b = 0; b < down; b++)
            {
                int[] at = block.apply(a, b);
                int color = writtenColor(at[0], at[1], at[2]);
                for (int da = 0; da < scale; da++)
                    for (int db = 0; db < scale; db++)
                        image.setRGB(a * scale + da, b * scale + db, (da == 0 || db == 0) && color != VOID ? scale(color, 0.85F) : color);
            }
        }
        return image;
    }

    /** What the chunk writer puts at a block: the last structure over the others, else the levelled land. */
    private static int writtenColor(int x, int y, int z)
    {
        var structures = PLAN.structures(dominionNear(x));
        int land = top(PLAN, x, z);
        for (int index = structures.size() - 1; index >= 0; index--)
        {
            var span = structures.get(index).builtSpan(x, z);
            if (span == null || y < span[0] || y > span[1])
                continue;
            var build = structures.get(index).at(x, y, z, land);
            if (build != ShoresBuild.EMPTY)
                return build == ShoresBuild.AIR ? VOID : structures.get(index) instanceof ShoresTransport wreck ? transportColor(wreck.code(x, y, z)) : color(build);
        }
        int surface = surface(PLAN, x, z);
        if (surface == NONE || y > surface || y < bottom(SEED, x, z, surface))
            return VOID;
        return y == surface ? 0x4A3D56 : 0x3A2F44;
    }

    /**
     * A cut along a mooring's chain from its tower out to the far side of its world, each block four pixels, the chain's links drawn from their boxes so its
     * half-block steps and hanging rings show.
     */
    private static BufferedImage mooringCut(ShoresMooring mooring)
    {
        final int scale = 4;
        var chain = mooring.chain();
        var world = mooring.world();
        int x = mooring.x();
        int from = -(mooring.south() + ShoresMooring.TOWER_LENGTH + 8);
        int to = world == null ? chain.lastZ() + 8 : world.maxZ() + 4;
        int low = (world == null ? chain.bottom(chain.cells() - 1) : world.minY()) - 4;
        int high = mooring.deck() + ShoresMooring.ROOF + 6;
        var image = new BufferedImage((to - from + 1) * scale, (high - low + 1) * scale, BufferedImage.TYPE_INT_RGB);
        for (int z = from; z <= to; z++)
        {
            int land = top(PLAN, x, z);
            int surface = surface(PLAN, x, z);
            for (int y = low; y <= high; y++)
            {
                int color = VOID;
                var build = mooring.at(x, y, z);
                if (build == ShoresBuild.MOORED)
                    color = wreckColor(world, world.code(x, y, z));
                else if (build != ShoresBuild.EMPTY && build != ShoresBuild.CHAIN)
                    color = build == ShoresBuild.AIR ? VOID : color(build);
                else if (build == ShoresBuild.EMPTY)
                {
                    var wreck = PLAN.wrecks(dominionNear(x)).wreckAt(x, z);
                    if (wreck != null && wreck.code(x, y, z) != 0)
                        color = wreckColor(wreck, wreck.code(x, y, z));
                    else if (surface != NONE && y <= surface && y >= bottom(SEED, x, z, surface))
                        color = y > surface - 2 ? 0xCFC3A4 : 0x3A2F44;
                }
                if (y == (int) Math.ceil(ShoresTide.SURFACE) - 1 && color == VOID && land != NONE && -z < ShoresTerrain.TIDE)
                    color = 0x241A40;
                for (int dz = 0; dz < scale; dz++)
                    for (int dy = 0; dy < scale; dy++)
                        image.setRGB((z - from) * scale + dz, (high - y) * scale + dy, color);
                var piece = chain.at(x, y, z);
                if (piece != null)
                {
                    for (var box : MooringChain.boxes(piece.shape()))
                    {
                        for (int bz = box.z0(); bz < box.z1(); bz += 16 / scale)
                            for (int by = box.y0(); by < box.y1(); by += 16 / scale)
                                image.setRGB((z - from) * scale + bz * scale / 16, (high - y) * scale + scale - 1 - by * scale / 16,
                                        piece.shape().joint() ? 0x7A4A30 : 0x5A5660);
                    }
                }
            }
        }
        return image;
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
                // A moored world brought its own ground, and shades from it
                int land = wreck.moored() ? wreck.entry()[1] - 1 : wreck.land(x, z);
                int color = wreck.moored() ? VOID : scale(0xCFC3A4, 0.8F);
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
                            else if (build == ShoresBuild.TRANSPORT)
                                color = scale(transportColor(((ShoresTransport) structure).code(x, y, -inland)), 0.6F + (y - base) / 40F);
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
            case TRANSPORT -> 0x58565B;
            case CHAIN -> 0x2C2A30;
            case MOORED -> 0xC08E5A;
            case TRACK -> 0x4A4650;
            case SARCOPHAGUS -> 0x9A8A6A;
            case ALLICIUM -> 0xA06CC8;
            case MENHIR -> 0xD8D2C0;
            case CRUST -> 0x1E1218;
            case URN -> 0xF4E6B0;
            case BARQUE -> 0xB8B0A0;
            case AVENUE -> 0x5A5248;
            case STELA -> 0xCBC4B0;
            case ALMS -> 0xC9A447;
            case CENSER -> 0x5A4A3E;
            case BELL -> 0x7A5A30;
            case HOLD -> 0xA89A78;
            case SURVEY -> 0xC0503C;
            case FELLED -> 0x4F6FA0;
            case CRACKED -> 0x9A7F66;
            case GLASS -> 0x221D2A;
            case WINDOW -> 0x9A5CFF;
            case EMPTY, AIR -> VOID;
        };
    }

    private static int transportColor(int code)
    {
        return switch (TransportBlock.of(code))
        {
            case HULL, HULL_STAIRS -> 0x7F7C84;
            case SCORCHED -> 0x4A3C38;
            case DECK, DECK_STAIRS -> 0x5A3E28;
            case WINDOW -> 0x4060A0;
            case SPAR -> 0x3A2A1C;
            case CANVAS -> 0xB8AE98;
            case VAULT -> 0x3E4A6A;
            case VAULT_TRIM -> 0xC9A040;
            case SLAG -> 0x1A1420;
            case ROCK -> 0x5A5060;
            case ATELIER_PROP -> 0xE0B848;
            case UNDERWAY_PROP -> 0x6EA06A;
            case NONE -> VOID;
        };
    }

    /** The wrecked transport: from above, cut along its keel and off it, and across its hull, its vault and its troops' hold. */
    @Test
    void drawTransport() throws IOException
    {
        FOLDER.mkdirs();
        var wreck = PLAN.transport(ShoresLanding.SEALED);
        int south = ShoresTransport.SOUTH;
        ImageIO.write(planView(wreck.keel() - 56, wreck.keel() + 56, south - 60, south + 125, wreck.level()), "png", new File(FOLDER, "transport_plan.png"));
        for (int a : new int[] { 0, 3, 8 })
            ImageIO.write(tombSlice(190, 60, (px, py) -> new int[] { wreck.keel() + a, wreck.level() + 30 - py, -(south - 60 + px) }), "png",
                    new File(FOLDER, "transport_along_" + a + ".png"));
        for (int h : new int[] { 0, 1, 6 })
            ImageIO.write(tombSlice(80, 120, (px, py) -> new int[] { wreck.keel() - 40 + px, wreck.level() + h, -(south + 100 - py) }), "png",
                    new File(FOLDER, "transport_level_" + h + ".png"));
        for (int s : new int[] { 9, 19, 24, 47, 60, 72, 82 })
            ImageIO.write(tombSlice(110, 50, (px, py) -> new int[] { wreck.keel() - 55 + px, wreck.level() + 30 - py, -(south + s) }), "png",
                    new File(FOLDER, "transport_across_" + s + ".png"));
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
