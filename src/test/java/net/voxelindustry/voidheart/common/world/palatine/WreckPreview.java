package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Comparator;

/** Draws the machines' sites nearest the origin into build/palatine-preview, a court's stand and a hall's skirmish. Run with {@code DUNGEON_PREVIEW=true}. */
@EnabledIfEnvironmentVariable(named = "DUNGEON_PREVIEW", matches = "true")
class WreckPreview
{
    private static final long SEED = 1234L;
    private static final File FOLDER = new File("build/palatine-preview");
    private static final int REACH = 1536;

    @Test
    void drawStand() throws IOException
    {
        draw(HallInterior.Kind.STAND);
    }

    @Test
    void drawSkirmish() throws IOException
    {
        draw(HallInterior.Kind.SKIRMISH);
    }

    private static void draw(HallInterior.Kind kind) throws IOException
    {
        FOLDER.mkdirs();
        String name = kind.name().toLowerCase(java.util.Locale.ROOT);
        var hall = PalatineVolumes.scatter(SEED, -REACH, -REACH, REACH, REACH).volumes().stream()
                .filter(v -> HallInterior.kindOf(SEED, v) == kind && PalatineReach.fate(SEED, v) == VolumePlan.Fate.KEPT)
                .sorted(Comparator.comparingDouble(v -> v.distanceTo(0, 0))).filter(v -> HallInterior.of(SEED, v, null) != null).findFirst().orElseThrow();
        var interior = HallInterior.of(SEED, hall, null);
        var site = interior.wrecks;
        System.out.println(name + " in " + hall + " " + site);
        var region = new PalatineRegion(SEED);
        int w = hall.x1() - hall.x0() + 17, d = hall.z1() - hall.z0() + 17, scale = 3;
        int[] heights = { 0, 1, 5 };
        var plan = new BufferedImage(w * scale * heights.length, d * scale, BufferedImage.TYPE_INT_RGB);
        for (int n = 0; n < heights.length; n++)
        {
            for (int pz = 0; pz < d * scale; pz++)
            {
                for (int px = 0; px < w * scale; px++)
                {
                    int x = hall.x0() - 8 + px / scale, z = hall.z0() - 8 + pz / scale;
                    int colour = heights[n] == 0 ? PalatinePreview.materialColour(region.get(x, hall.y0() - 1, z)) : PalatinePreview.planColour(region, x, hall.y0() + heights[n], z);
                    if (heights[n] == 1)
                    {
                        for (var pylon : site.pylons())
                        {
                            if (Math.max(Math.abs(pylon.x() - x), Math.abs(pylon.z() - z)) <= 4)
                                colour = 0xA040FF;
                        }
                        for (var wreck : site.wrecks())
                        {
                            if (wreck.x() == x && wreck.z() == z || wreck.cells().stream().anyMatch(cell -> cell.x() == x && cell.z() == z))
                                colour = wreck.kind() == Wreck.Kind.RAM ? 0xFF8020 : wreck.kind().mess() ? 0xFFD020 : 0xFF4060;
                        }
                    }
                    plan.setRGB(n * w * scale + px, pz, colour);
                }
            }
        }
        ImageIO.write(plan, "png", new File(FOLDER, "plan_" + name + ".png"));
        var pylon = site.pylons().getFirst();
        cut(region, name + "_cut_x", hall, PalatineVolumes.X, site.titan() != null ? site.titan().heart()[2] : pylon.z());
        cut(region, name + "_cut_z", hall, PalatineVolumes.Z, site.titan() != null ? site.titan().heart()[0] : pylon.x());
        if (site.titan() != null)
        {
            var titan = site.titan();
            for (int n = 0; n < 4; n++)
            {
                int far = n < 2 ? 120 : 75, across = new int[] { 0, 75, -65, 45 }[n], up = new int[] { 6, 40, 20, 34 }[n];
                double[] eye = at(titan, far, across);
                double[] look = at(titan, 20, n == 3 ? 24 : 0);
                double dx = look[0] - eye[0], dz = look[1] - eye[1];
                PalatinePreview.render(region, FOLDER, "stand_" + n, eye[0], hall.y0() + up, eye[1], Math.atan2(dz, dx), Math.atan2((n == 3 ? 20 : 42) - up, Math.hypot(dx, dz)));
            }
            var chamber = titan.chamber();
            double[] core = at(titan, 13, -3);
            double dx = core[0] - chamber.x() - 0.5, dz = core[1] - chamber.z() - 0.5;
            PalatinePreview.render(region, FOLDER, "stand_chamber", chamber.x() + 0.5, chamber.y() + 1.62, chamber.z() + 0.5, Math.atan2(dz, dx), 0.3);
        }
        var seen = interior.spots.stream().filter(spot -> spot.kindOf().equals(name)).findFirst().orElseThrow();
        for (int n = 0; n < 4; n++)
            PalatinePreview.render(region, FOLDER, name + "_floor_" + n, seen.x() + 0.5, seen.y() + 1.62, seen.z() + 0.5, n * Math.PI / 2 + 0.4, 0.15);
    }

    private static double[] at(Titan titan, int out, int across)
    {
        double along = titan.wall() + titan.out() * out + 0.5, middle = titan.middle() + across + 0.5;
        return titan.axis() == PalatineVolumes.X ? new double[] { along, middle } : new double[] { middle, along };
    }

    private static void cut(PalatineRegion region, String name, PalatineVolumes.Volume hall, int axis, int at) throws IOException
    {
        int a0 = hall.along0(axis) - 12, a1 = hall.along1(axis) + 12, y0 = hall.y0() - 12, y1 = Math.min(hall.y0() + 130, hall.y1() + 12), scale = 4;
        var image = new BufferedImage((a1 - a0 + 1) * scale, (y1 - y0 + 1) * scale, BufferedImage.TYPE_INT_RGB);
        for (int py = 0; py < image.getHeight(); py++)
        {
            for (int px = 0; px < image.getWidth(); px++)
            {
                int a = a0 + px / scale, y = y1 - py / scale;
                image.setRGB(px, py, PalatinePreview.cutColour(region, axis == PalatineVolumes.X ? a : at, y, axis == PalatineVolumes.X ? at : a));
            }
        }
        ImageIO.write(image, "png", new File(FOLDER, name + ".png"));
    }
}
