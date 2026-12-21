package net.voxelindustry.voidheart.common.world.palatine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * Draws the halls without starting a game: a plan at every storey, cuts through a well and a nave, and vistas from where a player stands, both as grey clay to read the shapes and in the dark to judge the mood. Run with {@code DUNGEON_PREVIEW=true}, images go to build/palatine-preview.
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
    private static final int PLAN_SCALE = 2;

    @Test
    void drawPlans() throws IOException
    {
        FOLDER.mkdirs();
        var centre = firstOf(NodeKind.WELL);
        var region = new PalatineRegion(SEED);
        int minX = centre.minX() - Palatine.PITCH;
        int minZ = centre.minZ() - Palatine.PITCH;
        int size = Palatine.PITCH * 3;
        int panel = size / PLAN_SCALE;
        int columns = 5;
        int storeys = Palatine.MAX_STOREY - Palatine.MIN_STOREY + 1;
        var image = new BufferedImage(panel * columns, panel * Math.ceilDiv(storeys, columns), BufferedImage.TYPE_INT_RGB);
        for (int index = 0; index < storeys; index++)
        {
            int y = Palatine.floorY(Palatine.MIN_STOREY + index) + 1;
            int ox = (index % columns) * panel;
            int oy = (index / columns) * panel;
            for (int pz = 0; pz < panel; pz++)
            {
                for (int px = 0; px < panel; px++)
                    image.setRGB(ox + px, oy + pz, planColour(region, minX + px * PLAN_SCALE, y, minZ + pz * PLAN_SCALE));
            }
        }
        ImageIO.write(image, "png", new File(FOLDER, "plans.png"));
    }

    @Test
    void drawCuts() throws IOException
    {
        FOLDER.mkdirs();
        for (var kind : NodeKind.values())
        {
            var node = firstOf(kind);
            var region = new PalatineRegion(SEED);
            int minX = node.minX() - Palatine.PITCH;
            int width = Palatine.PITCH * 3;
            var image = new BufferedImage(width, Palatine.HEIGHT, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < Palatine.HEIGHT; y++)
            {
                for (int x = 0; x < width; x++)
                    image.setRGB(x, Palatine.HEIGHT - 1 - y, cutColour(region, minX + x, Palatine.MIN_Y + y, node.centreZ() + 20));
            }
            ImageIO.write(image, "png", new File(FOLDER, kind.getSerializedName() + "_cut.png"));
        }
    }

    @Test
    void drawVistas() throws IOException
    {
        FOLDER.mkdirs();
        var well = PalatinePlans.get(SEED, firstOf(NodeKind.WELL));
        var nave = PalatinePlans.get(SEED, firstOf(NodeKind.NAVE));
        int wellX = well.well.centreX();
        int wellZ = well.well.centreZ();

        var gallery = nave.spots.stream().filter(spot -> spot.kindOf().equals("gallery")).findFirst().orElseThrow();
        vista("gallery", gallery, yawAlong(nave, gallery), -2);

        var arcade = nave.spots.stream().filter(spot -> spot.kindOf().equals("arcade")).findFirst().orElseThrow();
        vista("arcade", arcade, yawOut(nave, arcade), -12, true);

        var mouth = well.spots.stream().filter(spot -> spot.kindOf().equals("mouth")).max(Comparator.comparingInt(CellPlan.Spot::y)).orElseThrow();
        vista("mouth", mouth, yawTo(mouth, wellX, wellZ), -14, true);

        var high = well.spots.stream().filter(spot -> spot.kindOf().equals("terrace")).max(Comparator.comparingInt(CellPlan.Spot::y)).orElseThrow();
        vista("well_down", high, yawTo(high, wellX, wellZ), -55, true);

        var low = well.spots.stream().filter(spot -> spot.kindOf().equals("terrace")).min(Comparator.comparingInt(CellPlan.Spot::y)).orElseThrow();
        vista("well_up", low, yawTo(low, wellX, wellZ), 50, true);

        var bridge = IntStream.range(0, 6).mapToObj(i -> PalatinePlans.get(SEED, firstOf(NodeKind.NAVE).offset(i % 3, i / 3)))
                .flatMap(plan -> plan.spots.stream()).filter(spot -> spot.kindOf().equals("bridge")).findFirst().orElseThrow();
        var probe = new PalatineRegion(SEED);
        double along = probe.canStand(bridge.x() + 12, bridge.y(), bridge.z()) && probe.canStand(bridge.x() - 12, bridge.y(), bridge.z()) ? 0 : Math.PI / 2;
        vista("bridge", bridge, along + 0.35, -6);
        vista("bridge_down", bridge, along + Math.PI / 2, -40, true);

        var carceri = PalatinePlans.get(SEED, firstOf(NodeKind.CARCERI));
        int vaultX = carceri.node.centreX();
        int vaultZ = carceri.node.centreZ();
        var door = carceri.spots.stream().filter(spot -> spot.kindOf().equals("mouth")).max(Comparator.comparingInt(CellPlan.Spot::y)).orElseThrow();
        vista("carceri_mouth", door, yawTo(door, vaultX, vaultZ), -8, true);
        // A landing's spot is on its ledge's low corner, so from a pier past the middle on both axes the way to the middle is clear of it
        var landings = carceri.spots.stream().filter(spot -> spot.kindOf().equals("landing") && spot.x() > vaultX && spot.z() > vaultZ)
                .sorted(Comparator.comparingInt(CellPlan.Spot::y)).toList();
        var middle = landings.get(landings.size() / 2);
        vista("carceri_across", middle, yawTo(middle, vaultX, vaultZ), 0, true);
        var highest = landings.getLast();
        vista("carceri_down", highest, yawTo(highest, vaultX, vaultZ), -50, true);
        var bay = carceri.spots.stream().filter(spot -> spot.kindOf().equals("floor")).findFirst().orElseThrow();
        vista("carceri_up", bay, yawTo(bay, vaultX + 40, vaultZ + 40), 55, true);

        var hypostyle = PalatinePlans.get(SEED, firstOf(NodeKind.HYPOSTYLE));
        int hallX = hypostyle.node.centreX();
        int hallZ = hypostyle.node.centreZ();
        var entry = hypostyle.spots.stream().filter(spot -> spot.kindOf().equals("mouth")).max(Comparator.comparingInt(CellPlan.Spot::y)).orElseThrow();
        vista("hypostyle_mouth", entry, yawTo(entry, hallX, hallZ), -10, true);
        var decks = hypostyle.spots.stream().filter(spot -> spot.kindOf().equals("deck")).sorted(Comparator.comparingInt(CellPlan.Spot::y)).toList();
        // A deck's spot is in its cell's corner, with the column on the diagonal to the middle, so look down the aisle beside it
        var deck = decks.get(decks.size() / 2);
        vista("hypostyle_deck", deck, deck.x() < hallX ? 0 : Math.PI, 0, true);
        vista("hypostyle_down", decks.getLast(), decks.getLast().x() < hallX ? 0 : Math.PI, -40, true);
        vista("hypostyle_up", decks.getFirst(), decks.getFirst().x() < hallX ? 0 : Math.PI, 40, true);

        var audience = PalatinePlans.get(SEED, firstOf(NodeKind.AUDIENCE));
        int courtX = audience.node.centreX();
        int courtZ = audience.node.centreZ();
        var gate = audience.spots.stream().filter(spot -> spot.kindOf().equals("mouth")).max(Comparator.comparingInt(CellPlan.Spot::y)).orElseThrow();
        vista("audience_mouth", gate, yawTo(gate, courtX, courtZ), -12, true);
        var tiers = audience.spots.stream().filter(spot -> spot.kindOf().equals("tier")).sorted(Comparator.comparingInt(CellPlan.Spot::y)).toList();
        var tier = tiers.get(tiers.size() / 2);
        vista("audience_tier", tier, yawTo(tier, courtX, courtZ), -15, true);
        // Before the seat on the court, back along the flight up its dais, and from a corner of the court
        var seat = audience.spots.stream().filter(spot -> spot.kindOf().equals("seat")).findFirst().orElseThrow();
        double frontX = Integer.signum(seat.x() - courtX);
        double frontZ = Integer.signum(seat.z() - courtZ);
        var before = new CellPlan.Spot(courtX + (int) frontX * 88, Audience.FLOOR, courtZ + (int) frontZ * 88, "floor");
        vista("audience_seat", before, yawTo(before, courtX, courtZ), 22);
        var corner = new CellPlan.Spot(courtX - 84, Audience.FLOOR, courtZ - 84, "floor");
        vista("audience_up", corner, yawTo(corner, courtX, courtZ), 45);

        var crossing = nave.spots.stream().filter(spot -> spot.kindOf().equals("gallery")).min(Comparator.comparingDouble(spot -> Math.hypot(spot.x() - nave.node.centreX(), spot.z() - nave.node.centreZ()))).orElseThrow();
        vista("crossing_up", crossing, yawAlong(nave, crossing) + 0.3, 30);
    }

    private static NodePos firstOf(NodeKind kind)
    {
        for (int i = 0; ; i++)
        {
            var node = new NodePos(i % 5, i / 5 + 4);
            if (NodeKind.at(node) == kind)
                return node;
        }
    }

    private static double yawTo(CellPlan.Spot spot, int x, int z)
    {
        return Math.atan2(z - spot.z(), x - spot.x());
    }

    /** Along the gallery the spot stands in: down x when it lies in a row's band, else down z. */
    private static double yawAlong(CellPlan plan, CellPlan.Spot spot)
    {
        return Math.abs(spot.z() - plan.node.centreZ()) <= Palatine.BAND ? 0 : Math.PI / 2;
    }

    /** Out of the arcade the spot stands in, away from its gallery's middle. */
    private static double yawOut(CellPlan plan, CellPlan.Spot spot)
    {
        if (Math.abs(spot.z() - plan.node.centreZ()) <= Palatine.BAND && Math.abs(spot.x() - plan.node.centreX()) > Palatine.BAND)
        {
            int middle = Lanes.of(SEED, Lane.Axis.X, plan.node.j()).stream().min(Comparator.comparingInt(lane -> Math.abs(lane.middle() - spot.z()))).orElseThrow().middle();
            return spot.z() > middle ? Math.PI / 2 : -Math.PI / 2;
        }
        int middle = Lanes.of(SEED, Lane.Axis.Z, plan.node.i()).stream().min(Comparator.comparingInt(lane -> Math.abs(lane.middle() - spot.x()))).orElseThrow().middle();
        return spot.x() > middle ? 0 : Math.PI;
    }

    private void vista(String name, CellPlan.Spot spot, double yaw, double pitchDegrees) throws IOException
    {
        vista(name, spot, yaw, pitchDegrees, false);
    }

    /**
     * @param toEdge whether to walk from the spot along the gaze to where its floor ends first, to look over the edge
     */
    private void vista(String name, CellPlan.Spot spot, double yaw, double pitchDegrees, boolean toEdge) throws IOException
    {
        var region = new PalatineRegion(SEED);
        double pitch = Math.toRadians(pitchDegrees);
        double ox = spot.x() + 0.5;
        double oy = spot.y() + 1.62;
        double oz = spot.z() + 0.5;
        if (toEdge)
        {
            for (int step = 0; step < 160; step++)
            {
                double nx = ox + Math.cos(yaw);
                double nz = oz + Math.sin(yaw);
                int bx = (int) Math.floor(nx);
                int bz = (int) Math.floor(nz);
                if (!region.canStand(bx, spot.y(), bz))
                    break;
                ox = nx;
                oz = nz;
            }
        }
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
        ImageIO.write(clay, "png", new File(FOLDER, "vista_" + name + "_clay.png"));
        ImageIO.write(night, "png", new File(FOLDER, "vista_" + name + "_night.png"));
        System.out.println("vista " + name + " from " + Math.round(ox) + " " + spot.y() + " " + Math.round(oz) + " (" + spot.kindOf() + ") yaw " + Math.round(Math.toDegrees(yaw)) + " pitch " + pitchDegrees);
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

    // Night: dark stone read by its lines of light, against the abyss's glow below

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

    private static int planColour(PalatineRegion region, int x, int y, int z)
    {
        var at = region.get(x, y, z);
        if (!at.isAir())
            return materialColour(at);
        var below = region.get(x, y - 1, z);
        if (below.isGround())
            return below == PalatineMaterial.LIGHT ? 0x60E0A0 : below.isStair() ? 0xE0D080 : 0x506058;
        return 0x08090C;
    }

    private static int cutColour(PalatineRegion region, int x, int y, int z)
    {
        var at = region.get(x, y, z);
        return at.isAir() ? (y < Palatine.ABYSS_TOP ? 0x061410 : 0x0A0C10) : materialColour(at);
    }

    private static int materialColour(PalatineMaterial material)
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
