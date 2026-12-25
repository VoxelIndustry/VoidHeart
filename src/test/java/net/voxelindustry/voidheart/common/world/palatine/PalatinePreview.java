package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws the halls round the origin without starting a game: plans at five storeys, how many walkable floors stand over each column, cuts, walls seen
 * straight on and vistas from where a player stands, both as grey clay to read the shapes and in the dark to judge the mood. Run with
 * {@code DUNGEON_PREVIEW=true}, images go to build/palatine-preview.
 */
@EnabledIfEnvironmentVariable(named = "DUNGEON_PREVIEW", matches = "true")
class PalatinePreview
{
    private static final long SEED = 1234L;
    private static final File FOLDER = new File("build/palatine-preview");
    private static final int WIDTH = 800;
    private static final int HEIGHT = 450;
    private static final double FOV = Math.toRadians(80);
    private static final double REACH = 480;
    /** The area drawn round the origin. */
    private static final int SIZE = 960;
    /** How far each way the seated court shown is searched for, since courts are few. */
    private static final int COURT_SEARCH = 1280;
    private static final int PLAN_SCALE = 2;
    private static final int[] STOREYS = { -4, -2, 0, 2, 4 };
    private static final int LABEL = 18;

    private static VolumePlan.Settled settled;
    private static List<PalatineVolumes.Volume> volumeList;
    private static List<PalatineVolumes.Rift> rifts;
    private static final List<CellPlan.Spot> spots = new ArrayList<>();
    private static final List<SealedDoor> doors = new ArrayList<>();
    private static PalatineRegion volumes;

    @BeforeAll
    static void plan()
    {
        FOLDER.mkdirs();
        int half = SIZE / 2;
        var field = PalatineVolumes.scatter(SEED, -half, -half, half - 1, half - 1);
        settled = VolumePlan.settle(field, v -> PalatineReach.fate(SEED, v));
        volumeList = settled.volumes();
        rifts = field.rifts();
        var low = NodePos.containing(-half, -half);
        var high = NodePos.containing(half - 1, half - 1);
        for (int j = low.j(); j <= high.j(); j++)
        {
            for (int i = low.i(); i <= high.i(); i++)
            {
                var cell = PalatinePlans.get(SEED, new NodePos(i, j));
                spots.addAll(cell.spots);
                for (var door : cell.doors)
                {
                    if (!doors.contains(door))
                        doors.add(door);
                }
            }
        }
        volumes = new PalatineRegion(SEED);
    }

    @Test
    void drawPlans() throws IOException
    {
        int panel = SIZE / PLAN_SCALE;
        var image = new BufferedImage(panel * STOREYS.length, panel + LABEL, BufferedImage.TYPE_INT_RGB);
        for (int index = 0; index < STOREYS.length; index++)
        {
            int y = Palatine.floorY(STOREYS[index]) + 1;
            for (int pz = 0; pz < panel; pz++)
            {
                for (int px = 0; px < panel; px++)
                    image.setRGB(index * panel + px, LABEL + pz, planColour(volumes, -SIZE / 2 + px * PLAN_SCALE, y, -SIZE / 2 + pz * PLAN_SCALE));
            }
            label(image, index * panel + 4, LABEL - 4, "storey " + STOREYS[index]);
        }
        ImageIO.write(image, "png", new File(FOLDER, "plans.png"));
    }

    /** How many floors one could walk on stand over each column, dark for none to pale for six or more. */
    @Test
    void drawStacks() throws IOException
    {
        int panel = SIZE / PLAN_SCALE;
        var image = new BufferedImage(panel, panel + LABEL, BufferedImage.TYPE_INT_RGB);
        int[] counts = new int[8];
        for (int pz = 0; pz < panel; pz++)
        {
            for (int px = 0; px < panel; px++)
            {
                int floors = floorsOver(volumes, -SIZE / 2 + px * PLAN_SCALE, -SIZE / 2 + pz * PLAN_SCALE);
                counts[Math.min(7, floors)]++;
                image.setRGB(px, LABEL + pz, stackColour(floors));
            }
        }
        label(image, 4, LABEL - 4, "floors over each column");
        ImageIO.write(image, "png", new File(FOLDER, "stacks.png"));
        System.out.println("Floors over a column, 0..7+: " + java.util.Arrays.toString(counts));
    }

    @Test
    void drawCuts() throws IOException
    {
        int[] offsets = { -240, 0, 240 };
        for (int index = 0; index < offsets.length; index++)
        {
            var image = new BufferedImage(SIZE, Palatine.HEIGHT + LABEL, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < Palatine.HEIGHT; y++)
            {
                for (int x = 0; x < SIZE; x++)
                    image.setRGB(x, LABEL + Palatine.HEIGHT - 1 - y, cutColour(volumes, -SIZE / 2 + x, Palatine.MIN_Y + y, offsets[index]));
            }
            label(image, 4, LABEL - 4, "cut along x at z " + offsets[index]);
            ImageIO.write(image, "png", new File(FOLDER, "cut_" + index + ".png"));
        }
        // Cuts across the loft, the scala and the rift nearest the middle, along whichever axis crosses them
        var loft = nearest(volumeList.stream().filter(volume -> volume.kind() == PalatineVolumes.Kind.LOFT).toList());
        var host = volumeList.stream().filter(volume -> volume.kind() == PalatineVolumes.Kind.HALL || volume.kind() == PalatineVolumes.Kind.COURT || volume.kind() == PalatineVolumes.Kind.WELL)
                .filter(volume -> PalatineVolumes.Rect.overlap(volume, loft) != null).findFirst().orElse(loft);
        int spillX = Math.abs(host.x0() + host.x1() - loft.x0() - loft.x1());
        int spillZ = Math.abs(host.z0() + host.z1() - loft.z0() - loft.z1());
        cutAcross("loft", loft, spillX >= spillZ ? PalatineVolumes.X : PalatineVolumes.Z);
        var scala = nearest(volumeList.stream().filter(volume -> volume.kind() == PalatineVolumes.Kind.SCALA).toList());
        cutAcross("scala", scala, scala.x1() - scala.x0() >= scala.z1() - scala.z0() ? PalatineVolumes.X : PalatineVolumes.Z);
        cutAcross("shaft", nearest(volumeList.stream().filter(volume -> volume.kind() == PalatineVolumes.Kind.SHAFT).toList()), PalatineVolumes.X);
        var rift = rifts.stream().min(Comparator.comparingDouble(r -> Math.hypot((r.rect().x0() + r.rect().x1()) / 2.0, (r.rect().z0() + r.rect().z1()) / 2.0))).orElseThrow();
        var box = new PalatineVolumes.Volume(PalatineVolumes.Kind.HALL, rift.rect().x0(), 0, rift.rect().z0(), rift.rect().x1(), 0, rift.rect().z1(), true, 0);
        cutAcross("rift", box, 1 - rift.axis());
        for (var kind : List.of(HallInterior.Kind.CARCERI, HallInterior.Kind.HYPOSTYLE, HallInterior.Kind.AUDIENCE))
            interior(kind);
    }

    /**
     * The hall in the area drawn filled with the fullest interior of this kind, or the court nearest the middle holding the seat, which are fewer: cut
     * along both axes through its middle, and seen from above a storey at a time.
     */
    private static void interior(HallInterior.Kind kind) throws IOException
    {
        int inner = SIZE / 2 - 64;
        var candidates = kind == HallInterior.Kind.AUDIENCE ? PalatineVolumes.scatter(SEED, -COURT_SEARCH, -COURT_SEARCH, COURT_SEARCH, COURT_SEARCH).volumes()
                : volumeList.stream().filter(volume -> Math.abs(volume.centreX()) < inner && Math.abs(volume.centreZ()) < inner).toList();
        var filled = candidates.stream().filter(volume -> HallInterior.kindOf(SEED, volume) == kind).filter(volume -> HallInterior.of(SEED, volume, null) != null);
        var hall = (kind == HallInterior.Kind.AUDIENCE ? filled.min(Comparator.comparingDouble(volume -> volume.distanceTo(0, 0)))
                : filled.max(Comparator.comparingInt(volume -> HallInterior.of(SEED, volume, null).decks.size()))).orElse(null);
        if (hall == null)
            return;
        String name = kind.name().toLowerCase(java.util.Locale.ROOT);
        cutAcross(name + "_x", hall, PalatineVolumes.X);
        cutAcross(name + "_z", hall, PalatineVolumes.Z);
        int top = Math.min(hall.y1() + 1, Palatine.MAX_Y) / Palatine.STOREY;
        var storeys = new ArrayList<Integer>();
        for (int storey = hall.floorStorey(); storey < top; storey++)
            storeys.add(storey);
        int w = hall.x1() - hall.x0() + 1 + 16;
        int d = hall.z1() - hall.z0() + 1 + 16;
        var image = new BufferedImage(w * storeys.size(), d + LABEL, BufferedImage.TYPE_INT_RGB);
        for (int index = 0; index < storeys.size(); index++)
        {
            int y = Palatine.floorY(storeys.get(index)) + 1;
            for (int pz = 0; pz < d; pz++)
            {
                for (int px = 0; px < w; px++)
                    image.setRGB(index * w + px, LABEL + pz, planColour(volumes, hall.x0() - 8 + px, y, hall.z0() - 8 + pz));
            }
            label(image, index * w + 4, LABEL - 4, "storey " + storeys.get(index));
        }
        ImageIO.write(image, "png", new File(FOLDER, "plan_" + name + ".png"));
        System.out.println(name + " at " + hall.centreX() + " " + hall.centreZ() + ", " + w + " by " + d);
        // From its floor looking up across it, and from the highest place inside it one stands on, looking down
        var inside = HallInterior.of(SEED, hall, null).spots.stream().filter(spot -> volumes.canStand(spot.x(), spot.y(), spot.z())).toList();
        var low = inside.stream().filter(spot -> spot.kindOf().equals("floor")).min(Comparator.comparingDouble(spot -> Math.hypot(spot.x() - hall.centreX(), spot.z() - hall.centreZ())));
        var high = inside.stream().filter(spot -> !spot.kindOf().equals("floor")).max(Comparator.comparingInt(CellPlan.Spot::y));
        record View(CellPlan.Spot spot, double pitch, boolean toEdge, @org.jspecify.annotations.Nullable Double yaw)
        {
        }
        var views = new ArrayList<View>();
        if (kind == HallInterior.Kind.AUDIENCE)
        {
            // From the floor before the seat, looking at it, and from the lowest tier before it, under whatever crosses the court, looking across at it
            var audience = HallInterior.of(SEED, hall, null);
            double seatX = audience.solid.stream().mapToDouble(box -> box.minX() + box.maxX()).average().orElseThrow() / 2 + 0.5;
            double seatZ = audience.solid.stream().mapToDouble(box -> box.minZ() + box.maxZ()).average().orElseThrow() / 2 + 0.5;
            var dais = inside.stream().filter(spot -> spot.kindOf().equals("seat")).findFirst().orElseThrow();
            double aheadX = dais.x() + 0.5 - seatX;
            double aheadZ = dais.z() + 0.5 - seatZ;
            var before = inside.stream().filter(spot -> spot.kindOf().equals("floor"))
                    .max(Comparator.comparingDouble(spot -> (spot.x() - seatX) * aheadX + (spot.z() - seatZ) * aheadZ));
            before.ifPresent(spot -> views.add(new View(spot, 18, false, Math.atan2(seatZ - spot.z() - 0.5, seatX - spot.x() - 0.5))));
            var tiers = new ArrayList<CellPlan.Spot>();
            for (int j = Palatine.nodeOf(hall.z0()); j <= Palatine.nodeOf(hall.z1()); j++)
            {
                for (int i = Palatine.nodeOf(hall.x0()); i <= Palatine.nodeOf(hall.x1()); i++)
                {
                    for (var spot : PalatinePlans.get(SEED, new NodePos(i, j)).spots)
                    {
                        if (spot.kindOf().equals("tier") && hall.holds(spot.x(), spot.z()) && volumes.canStand(spot.x(), spot.y(), spot.z())
                                && (spot.x() - seatX) * aheadX + (spot.z() - seatZ) * aheadZ > 0)
                            tiers.add(spot);
                    }
                }
            }
            tiers.stream().min(Comparator.comparingInt(CellPlan.Spot::y)).ifPresent(spot ->
            {
                double run = Math.hypot(seatX - spot.x() - 0.5, seatZ - spot.z() - 0.5);
                double pitch = Math.toDegrees(Math.atan2(dais.y() + 60 - spot.y() - 1.62, run));
                views.add(new View(spot, pitch, true, Math.atan2(seatZ - spot.z() - 0.5, seatX - spot.x() - 0.5)));
            });
        }
        else
        {
            low.ifPresent(spot -> views.add(new View(spot, 20, false, null)));
            high.ifPresent(spot -> views.add(new View(spot, -25, true, null)));
        }
        for (var view : views)
        {
            var spot = view.spot();
            double yaw = view.yaw() != null ? view.yaw() : openest(volumes, spot, view.pitch());
            double[] eye = eye(volumes, spot, yaw, view.toEdge());
            String vista = name + "_" + spot.kindOf();
            render(volumes, FOLDER, vista, eye[0], eye[1], eye[2], yaw, Math.toRadians(view.pitch()));
            System.out.println("vista " + vista + " from " + Math.round(eye[0]) + " " + spot.y() + " " + Math.round(eye[2]) + " yaw " + Math.round(Math.toDegrees(yaw)));
        }
    }

    private static PalatineVolumes.Volume nearest(List<PalatineVolumes.Volume> candidates)
    {
        return candidates.stream().min(Comparator.comparingDouble(volume -> volume.distanceTo(0, 0))).orElseThrow();
    }

    /** A cut along the axis given, through the middle of the volume, the volume in the middle of the image. */
    private static void cutAcross(String name, PalatineVolumes.Volume volume, int axis) throws IOException
    {
        int cx = (volume.x0() + volume.x1()) / 2;
        int cz = (volume.z0() + volume.z1()) / 2;
        var image = new BufferedImage(SIZE, Palatine.HEIGHT + LABEL, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < Palatine.HEIGHT; y++)
        {
            for (int a = 0; a < SIZE; a++)
            {
                int x = axis == PalatineVolumes.X ? cx - SIZE / 2 + a : cx;
                int z = axis == PalatineVolumes.X ? cz : cz - SIZE / 2 + a;
                image.setRGB(a, LABEL + Palatine.HEIGHT - 1 - y, cutColour(volumes, x, Palatine.MIN_Y + y, z));
            }
        }
        label(image, 4, LABEL - 4, "cut along " + (axis == PalatineVolumes.X ? "x" : "z") + " through a " + name + " at " + cx + " " + cz);
        ImageIO.write(image, "png", new File(FOLDER, "cut_" + name + ".png"));
    }

    @Test
    void drawVistas() throws IOException
    {
        Map<String, double[]> pitches = new LinkedHashMap<>();
        pitches.put("floor", new double[] { 22, 0 });
        pitches.put("bridge", new double[] { -18, 1 });
        pitches.put("ring", new double[] { -30, 1 });
        pitches.put("tier", new double[] { -25, 1 });
        pitches.put("climb", new double[] { 8, 0 });
        pitches.put("loggia", new double[] { -5, 0 });
        pitches.put("landing", new double[] { 5, 0 });
        pitches.put("fold", new double[] { 12, 0 });
        pitches.put("turn", new double[] { 12, 0 });
        pitches.put("window", new double[] { -8, 1 });
        pitches.put("gallery", new double[] { 0, 0 });
        pitches.put("well", new double[] { -40, 1 });
        pitches.put("lightwell", new double[] { -55, 0 });
        pitches.put("shaft", new double[] { -45, 1 });
        pitches.put("shaft_foot", new double[] { 60, 0 });
        pitches.put("bay", new double[] { 5, 0 });
        pitches.put("loft", new double[] { -28, 1 });
        pitches.put("scala", new double[] { 14, 0 });
        pitches.put("rift", new double[] { -38, 1 });
        pitches.put("arcade", new double[] { -12, 0 });
        pitches.put("pier", new double[] { -15, 1 });
        pitches.put("terrace", new double[] { -10, 1 });
        int inner = SIZE / 2 - 64;
        for (var entry : pitches.entrySet())
        {
            var candidates = spots.stream().filter(spot -> spot.kindOf().equals(entry.getKey()))
                    .filter(spot -> Math.abs(spot.x()) < inner && Math.abs(spot.z()) < inner && volumes.canStand(spot.x(), spot.y(), spot.z()))
                    .sorted(Comparator.comparingDouble(spot -> Math.hypot(spot.x(), spot.z()))).limit(2).toList();
            for (int n = 0; n < candidates.size(); n++)
            {
                var spot = candidates.get(n);
                double pitch = entry.getValue()[0];
                double yaw = openest(volumes, spot, pitch);
                double[] eye = eye(volumes, spot, yaw, entry.getValue()[1] > 0);
                String name = entry.getKey() + "_" + n;
                render(volumes, FOLDER, name, eye[0], eye[1], eye[2], yaw, Math.toRadians(pitch));
                System.out.println("vista " + name + " from " + Math.round(eye[0]) + " " + spot.y() + " " + Math.round(eye[2]) + " yaw " + Math.round(Math.toDegrees(yaw)) + " pitch " + pitch);
            }
        }
        // The two shafts nearest the middle, seen from the air inside them: up from near the foot, down from near the top, and across from a wall
        var shafts = volumeList.stream().filter(volume -> volume.kind() == PalatineVolumes.Kind.SHAFT).sorted(Comparator.comparingDouble(volume -> volume.distanceTo(0, 0))).limit(2).toList();
        for (int n = 0; n < shafts.size(); n++)
        {
            var shaft = shafts.get(n);
            double cx = (shaft.x0() + shaft.x1() + 1) / 2.0;
            double cz = (shaft.z0() + shaft.z1() + 1) / 2.0;
            int mid = Palatine.STOREY / 2;
            render(volumes, FOLDER, "shaft_up_" + n, cx, PalatineVolumes.LOWEST_FLOOR * Palatine.STOREY + mid, cz, 0.4, Math.toRadians(78));
            render(volumes, FOLDER, "shaft_down_" + n, cx, (PalatineVolumes.HIGHEST_ROOF - 2) * Palatine.STOREY + mid, cz, 0.4, Math.toRadians(-78));
            render(volumes, FOLDER, "shaft_across_" + n, shaft.x0() + 2.5, 2 * Palatine.STOREY + mid, cz, 0, Math.toRadians(-20));
            System.out.println("shaft vistas " + n + " at " + Math.round(cx) + " " + Math.round(cz) + ", " + (shaft.x1() - shaft.x0() + 1) + " by " + (shaft.z1() - shaft.z0() + 1));
        }
        // The two sealed doors nearest the middle: from the gallery's far wall, and from down the gallery toward the door's middle
        var nearest = doors.stream().sorted(Comparator.comparingDouble(door -> door.gallery().distanceTo(0, 0))).limit(2).toList();
        for (int n = 0; n < nearest.size(); n++)
        {
            var door = nearest.get(n);
            var g = door.gallery();
            int axis = door.axis();
            double across = door.into() < 0 ? g.across1(axis) - 1.5 : g.across0(axis) + 2.5;
            double ahead = door.into() < 0 ? -1 : 1;
            double eyeY = door.floor() + 1.62;
            double nearU = door.middle() - 3.5;
            double yaw = axis == PalatineVolumes.X ? Math.atan2(ahead, 0) : Math.atan2(0, ahead);
            render("door_" + n, axis, nearU, eyeY, across, yaw, Math.toRadians(28));
            double back = Math.min(72, g.along1(axis) - door.middle() - 4);
            double dAcross = door.face() + 0.5 - across;
            double run = Math.hypot(back, dAcross);
            double farYaw = axis == PalatineVolumes.X ? Math.atan2(dAcross, -back) : Math.atan2(-back, dAcross);
            render("door_far_" + n, axis, door.middle() + back, eyeY, across, farYaw, Math.atan2(SealedDoor.HEIGHT / 2.0 - 1.62, run));
            System.out.println("door vistas " + n + " at " + (axis == PalatineVolumes.X ? door.middle() + " " + door.face() : door.face() + " " + door.middle()) + ", floor " + door.floor());
        }
        // The armillary nearest the middle, from inside its well beside it
        spots.stream().filter(spot -> spot.kindOf().equals("armillary")).min(Comparator.comparingDouble(spot -> Math.hypot(spot.x(), spot.z()))).ifPresent(spot ->
        {
            var well = volumeList.stream().filter(volume -> volume.kind() == PalatineVolumes.Kind.WELL && volume.holds(spot.x(), spot.z())).findFirst().orElseThrow();
            double x = well.x0() + 3.5;
            try
            {
                render(volumes, FOLDER, "armillary", x, spot.y() - 12, spot.z() + 0.5, 0, Math.toRadians(14));
            }
            catch (IOException e)
            {
                throw new RuntimeException(e);
            }
            System.out.println("armillary vista at " + spot.x() + " " + spot.y() + " " + spot.z());
        });
    }

    /**
     * Walls seen straight on, each block the first one met marching from inside the space toward the wall, darker the deeper it lies behind the wall's
     * face: the sealed door's wall, a gallery's arcades, and a hall's walls up through its tiers.
     */
    @Test
    void drawWalls() throws IOException
    {
        if (!doors.isEmpty())
        {
            var door = doors.getFirst();
            var g = door.gallery();
            int axis = door.axis();
            int inside = (g.across0(axis) + g.across1(axis)) / 2;
            elevation("wall_door", axis, Math.max(g.along0(axis), door.middle() - 160), Math.min(g.along1(axis), door.middle() + 160), g.y0() - 8, g.roof() + 4, inside, door.into(), door.face(), 2);
        }
        var gallery = volumeList.stream().filter(v -> v.kind() == PalatineVolumes.Kind.GALLERY && v.storeys() == 3 && !VolumePlan.hasLoggia(SEED, v) && v.along1(VolumeOrnament.longAxis(v)) - v.along0(VolumeOrnament.longAxis(v)) > 240)
                .min(Comparator.comparingDouble(v -> v.distanceTo(0, 0))).orElseThrow();
        int axis = VolumeOrnament.longAxis(gallery);
        elevation("wall_gallery", axis, gallery.along0(axis), gallery.along1(axis), gallery.y0() - 8, gallery.roof() + 4, (gallery.across0(axis) + gallery.across1(axis)) / 2, -1, gallery.across0(axis) - 1, 2);
        var hall = volumeList.stream().filter(v -> v.kind() == PalatineVolumes.Kind.HALL && v.floored() && settled.levels().getOrDefault(v, List.of()).size() >= 3)
                .min(Comparator.comparingDouble(v -> v.distanceTo(0, 0))).orElseThrow();
        elevation("wall_hall", PalatineVolumes.X, hall.x0() - 8, hall.x1() + 8, hall.y0() - 8, hall.roof() + 4, (hall.z0() + hall.z1()) / 2, -1, hall.z0() - 1, 2);
        System.out.println("walls: gallery at " + gallery.x0() + " " + gallery.y0() + " " + gallery.z0() + ", hall at " + hall.x0() + " " + hall.y0() + " " + hall.z0() + " with levels " + settled.levels().getOrDefault(hall, List.of()));
    }

    /** An elevation of the wall whose face lies at {@code face} across the axis, marched to from {@code from} the way {@code sense} says. */
    private static void elevation(String name, int axis, int u0, int u1, int y0, int y1, int from, int sense, int face, int scale) throws IOException
    {
        int width = u1 - u0 + 1;
        int height = y1 - y0 + 1;
        var image = new BufferedImage(width * scale, height * scale + LABEL, BufferedImage.TYPE_INT_RGB);
        for (int y = y0; y <= y1; y++)
        {
            for (int u = u0; u <= u1; u++)
            {
                int colour = 0x0A0C10;
                for (int d = 0; d < 64; d++)
                {
                    int c = from + sense * d;
                    var material = axis == PalatineVolumes.X ? volumes.get(u, y, c) : volumes.get(c, y, u);
                    if (material.isAir())
                        continue;
                    int behind = (c - face) * sense;
                    double shade = Math.clamp(1 - 0.16 * behind, 0.35, 1.15);
                    int rgb = materialColour(material);
                    colour = (int) Math.min(255, (rgb >> 16 & 0xFF) * shade) << 16 | (int) Math.min(255, (rgb >> 8 & 0xFF) * shade) << 8 | (int) Math.min(255, (rgb & 0xFF) * shade);
                    break;
                }
                for (int py = 0; py < scale; py++)
                {
                    for (int px = 0; px < scale; px++)
                        image.setRGB((u - u0) * scale + px, LABEL + (y1 - y) * scale + py, colour);
                }
            }
        }
        label(image, 4, LABEL - 4, name + ": " + (axis == PalatineVolumes.X ? "x " + u0 + " to " + u1 + ", face z " + face : "z " + u0 + " to " + u1 + ", face x " + face) + ", y " + y0 + " to " + y1);
        ImageIO.write(image, "png", new File(FOLDER, name + ".png"));
    }

    /** A vista from a point given along an axis and across it. */
    private static void render(String name, int axis, double along, double y, double across, double yaw, double pitch) throws IOException
    {
        render(volumes, FOLDER, name, axis == PalatineVolumes.X ? along : across, y, axis == PalatineVolumes.X ? across : along, yaw, pitch);
    }

    /** Which way from the spot, looking at this pitch, the gaze runs farthest before meeting anything. */
    private static double openest(PalatineRegion region, CellPlan.Spot spot, double pitchDegrees)
    {
        double best = 0;
        double bestYaw = 0;
        double pitch = Math.toRadians(Math.clamp(pitchDegrees, -10, 10));
        for (int azimuth = 0; azimuth < 32; azimuth++)
        {
            double yaw = Math.PI * 2 * azimuth / 32;
            var hit = PalatineRays.cast(region, spot.x() + 0.5, spot.y() + 1.62, spot.z() + 0.5, Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch), Math.sin(yaw) * Math.cos(pitch), 480);
            if (hit.distance() > best)
            {
                best = hit.distance();
                bestYaw = yaw;
            }
        }
        return bestYaw;
    }

    /** A deck's top, bare or laid in mosaic. */
    private static boolean floor(PalatineMaterial material)
    {
        return material == PalatineMaterial.DECK || material == PalatineMaterial.MOSAIC_SLATE || material == PalatineMaterial.MOSAIC_GREEN;
    }

    private static int floorsOver(PalatineRegion region, int x, int z)
    {
        int count = 0;
        for (int y = Palatine.ABYSS_TOP; y < Palatine.MAX_Y; y++)
        {
            if (floor(region.get(x, y - 1, z)) && region.isAir(x, y, z) && region.isAir(x, y + 1, z))
                count++;
        }
        return count;
    }

    private static int stackColour(int floors)
    {
        if (floors == 0)
            return 0x08090C;
        int[] ramp = { 0x1E3A34, 0x2F6150, 0x46876A, 0x6BAF86, 0x9AD3A4, 0xCDEFC8 };
        return ramp[Math.min(ramp.length, floors) - 1];
    }

    private static void label(BufferedImage image, int x, int y, String text)
    {
        var graphics = image.createGraphics();
        graphics.setColor(new Color(0xE0E6E0));
        graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
        graphics.drawString(text, x, y);
        graphics.dispose();
    }

    /**
     * Where the eyes are standing at the spot, or, to the edge, walked from it along the gaze to where its floor ends first, to look over the edge.
     */
    static double[] eye(PalatineRegion region, CellPlan.Spot spot, double yaw, boolean toEdge)
    {
        double ox = spot.x() + 0.5;
        double oz = spot.z() + 0.5;
        if (toEdge)
        {
            for (int step = 0; step < 160; step++)
            {
                double nx = ox + Math.cos(yaw);
                double nz = oz + Math.sin(yaw);
                if (!region.canStand((int) Math.floor(nx), spot.y(), (int) Math.floor(nz)))
                    break;
                ox = nx;
                oz = nz;
            }
        }
        return new double[] { ox, spot.y() + 1.62, oz };
    }

    /** Draws what the eyes see looking along yaw and pitch, in radians, as grey clay and in the dark, into the folder. */
    static void render(PalatineRegion region, File folder, String name, double ox, double oy, double oz, double yaw, double pitch) throws IOException
    {
        double[] forward = { Math.cos(yaw) * Math.cos(pitch), Math.sin(pitch), Math.sin(yaw) * Math.cos(pitch) };
        double[] right = { -Math.sin(yaw), 0, Math.cos(yaw) };
        double[] up = cross(right, forward);
        double scale = Math.tan(FOV / 2);
        var clay = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        var night = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        for (int px = 0; px < WIDTH; px++)
        {
            for (int py = 0; py < HEIGHT; py++)
            {
                double sx = (2.0 * (px + 0.5) / WIDTH - 1) * scale;
                double sy = (1 - 2.0 * (py + 0.5) / HEIGHT) * scale * HEIGHT / WIDTH;
                double dx = forward[0] + right[0] * sx + up[0] * sy;
                double dy = forward[1] + right[1] * sx + up[1] * sy;
                double dz = forward[2] + right[2] * sx + up[2] * sy;
                double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
                dx /= length;
                dy /= length;
                dz /= length;
                var hit = PalatineRays.cast(region, ox, oy, oz, dx, dy, dz, REACH);
                clay.setRGB(px, py, clayColour(hit, dy));
                night.setRGB(px, py, nightColour(hit, dy, oy));
            }
        }
        ImageIO.write(clay, "png", new File(folder, "vista_" + name + "_clay.png"));
        ImageIO.write(night, "png", new File(folder, "vista_" + name + "_night.png"));
    }

    private static double[] cross(double[] a, double[] b)
    {
        return new double[] { a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0] };
    }

    // Clay: the shapes in grey under a high light, walkways warmer, light lines green

    private static int clayColour(PalatineRays.Hit hit, double dy)
    {
        double[] fog = { 0.80, 0.82, 0.85 };
        if (hit.missed())
            return rgb(fog[0] - 0.25 * Math.max(0, dy), fog[1] - 0.22 * Math.max(0, dy), fog[2] - 0.15 * Math.max(0, dy));
        double[] albedo = switch (hit.material())
        {
            case DECK, STAIR_NORTH, STAIR_EAST, STAIR_SOUTH, STAIR_WEST -> new double[] { 0.78, 0.70, 0.58 };
            case LIGHT -> new double[] { 0.30, 1.00, 0.55 };
            case GREEN -> new double[] { 0.25, 0.65, 0.45 };
            case SOCKET -> new double[] { 0.85, 0.70, 0.30 };
            case CONDUIT -> new double[] { 0.35, 0.45, 0.55 };
            case MOSAIC_SLATE -> new double[] { 0.62, 0.60, 0.52 };
            case MOSAIC_GREEN, GLYPH -> new double[] { 0.30, 0.72, 0.50 };
            case CARVED -> new double[] { 0.42, 0.60, 0.52 };
            case CARVED_DARK -> new double[] { 0.50, 0.52, 0.52 };
            case REEDED -> new double[] { 0.47, 0.48, 0.51 };
            case METAL -> new double[] { 0.36, 0.40, 0.48 };
            case CRACKED -> new double[] { 0.44, 0.42, 0.42 };
            case SCORCHED -> new double[] { 0.20, 0.19, 0.19 };
            case PLATE, WRECK_STAIR_NORTH, WRECK_STAIR_EAST, WRECK_STAIR_SOUTH, WRECK_STAIR_WEST -> new double[] { 0.66, 0.56, 0.44 };
            case PLATE_TORN -> new double[] { 0.42, 0.34, 0.27 };
            case GIRDER -> new double[] { 0.30, 0.26, 0.24 };
            case GRILLE -> new double[] { 0.70, 0.48, 0.24 };
            case EYE -> new double[] { 0.36, 0.20, 0.50 };
            default -> new double[] { 0.55, 0.56, 0.58 };
        };
        double shade = switch (hit.face())
        {
            case PalatineRays.UP -> 1.0;
            case PalatineRays.DOWN -> 0.45;
            case PalatineRays.WEST, PalatineRays.EAST -> 0.72;
            default -> 0.85;
        };
        if (hit.material() == PalatineMaterial.LIGHT)
            shade = 1;
        double haze = 1 - Math.exp(-hit.distance() / 300);
        double glass = Math.pow(0.8, hit.glass());
        double[] colour = new double[3];
        for (int c = 0; c < 3; c++)
            colour[c] = (albedo[c] * shade * glass) * (1 - haze) + fog[c] * haze;
        return rgb(colour[0], colour[1], colour[2]);
    }

    // The halls: dark stone read by its lines of light, against the abyss's glow below

    private static final double[] STONE = { 0.010, 0.014, 0.016 };
    private static final double[] DECK = { 0.016, 0.021, 0.022 };
    private static final double[] LIGHT = { 0.24, 1.00, 0.62 };
    private static final double[] GREEN = { 0.020, 0.140, 0.075 };
    private static final double[] SOCKET = { 0.003, 0.006, 0.005 };
    private static final double[] CONDUIT = { 0.010, 0.030, 0.026 };
    private static final double[] GLYPH = { 0.030, 0.200, 0.110 };
    private static final double[] CARVED = { 0.016, 0.090, 0.050 };
    private static final double[] CARVED_DARK = { 0.012, 0.016, 0.017 };
    private static final double[] SLATE = { 0.022, 0.027, 0.027 };
    private static final double[] MOSAIC_GREEN = { 0.012, 0.075, 0.042 };
    private static final double[] REEDED = { 0.013, 0.017, 0.019 };
    private static final double[] METAL = { 0.020, 0.024, 0.030 };

    private static double[] abyss(double dy)
    {
        double down = Math.max(0, -dy);
        double glow = Math.pow(down, 0.8);
        double up = Math.max(0, dy);
        return new double[] { Math.max(0.002, 0.004 + 0.010 * glow - 0.003 * up), Math.max(0.003, 0.007 + 0.075 * glow - 0.005 * up), Math.max(0.003, 0.008 + 0.045 * glow - 0.005 * up) };
    }

    private static int nightColour(PalatineRays.Hit hit, double dy, double eyeY)
    {
        double[] haze = abyss(dy);
        if (hit.missed())
            return rgb(haze[0], haze[1], haze[2]);
        boolean light = hit.material() == PalatineMaterial.LIGHT || hit.material() == PalatineMaterial.GLYPH || hit.material() == PalatineMaterial.CARVED;
        double[] albedo = switch (hit.material())
        {
            case DECK, STAIR_NORTH, STAIR_EAST, STAIR_SOUTH, STAIR_WEST -> DECK;
            case LIGHT -> LIGHT;
            case GREEN -> GREEN;
            case SOCKET -> SOCKET;
            case CONDUIT -> CONDUIT;
            case GLYPH -> GLYPH;
            case CARVED -> CARVED;
            case CARVED_DARK -> CARVED_DARK;
            case MOSAIC_SLATE -> SLATE;
            case MOSAIC_GREEN -> MOSAIC_GREEN;
            case REEDED -> REEDED;
            case METAL -> METAL;
            default -> STONE;
        };
        double depth = Math.clamp((256.0 - hit.y()) / 640, 0, 1);
        double shade = switch (hit.face())
        {
            case PalatineRays.UP -> 0.9;
            case PalatineRays.DOWN -> 0.6 + 0.6 * depth;
            case PalatineRays.WEST, PalatineRays.EAST -> 0.75;
            default -> 0.85;
        };
        double fade = 1 - Math.exp(-hit.distance() / (light ? 1400 : 380));
        double glass = Math.pow(0.6, hit.glass());
        double[] colour = new double[3];
        for (int c = 0; c < 3; c++)
        {
            double surface = light ? albedo[c] : albedo[c] * shade;
            if (!light && hit.face() == PalatineRays.DOWN)
                surface += haze[c] * 0.8;
            colour[c] = surface * glass * (1 - fade) + haze[c] * fade + (glass < 1 ? 0.004 * hit.glass() : 0);
        }
        return rgb(colour[0], colour[1], colour[2]);
    }

    // Plans and cuts

    static int planColour(PalatineRegion region, int x, int y, int z)
    {
        var at = region.get(x, y, z);
        if (!at.isAir())
            return materialColour(at);
        var below = region.get(x, y - 1, z);
        if (below.isGround())
            return below == PalatineMaterial.LIGHT ? 0x60E0A0 : below.isStair() ? 0xE0D080 : 0x506058;
        return 0x08090C;
    }

    static int cutColour(PalatineRegion region, int x, int y, int z)
    {
        var at = region.get(x, y, z);
        return at.isAir() ? (y < Palatine.ABYSS_TOP ? 0x061410 : 0x0A0C10) : materialColour(at);
    }

    static int materialColour(PalatineMaterial material)
    {
        return switch (material)
        {
            case AIR -> 0x0A0C10;
            case STONE -> 0x5A6266;
            case DECK -> 0xA8B0A0;
            case GLASS -> 0x4070A0;
            case LIGHT -> 0x40FF90;
            case GREEN -> 0x20A060;
            case SOCKET -> 0xD0B040;
            case CONDUIT -> 0x305868;
            case MOSAIC_SLATE -> 0x8C8A78;
            case MOSAIC_GREEN, GLYPH -> 0x40B070;
            case CARVED -> 0x608878;
            case CARVED_DARK -> 0x4E5A58;
            case REEDED -> 0x4A5054;
            case METAL -> 0x506078;
            case CRACKED -> 0x70685F;
            case SCORCHED -> 0x302C2A;
            case LIGHT_DEAD, GLYPH_DEAD -> 0x3A4440;
            case PLATE -> 0xB09070;
            case PLATE_TORN -> 0x705840;
            case GIRDER -> 0x50443C;
            case GRILLE -> 0xC08040;
            case EYE -> 0x9050D0;
            default -> 0xE0D080;
        };
    }

    private static int rgb(double r, double g, double b)
    {
        return channel(r) << 16 | channel(g) << 8 | channel(b);
    }

    private static int channel(double value)
    {
        double encoded = value <= 0.0031308 ? 12.92 * value : 1.055 * Math.pow(value, 1 / 2.4) - 0.055;
        return (int) Math.round(Math.clamp(encoded, 0, 1) * 255);
    }
}
