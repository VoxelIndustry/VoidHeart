package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.NodeState;
import net.voxelindustry.voidheart.common.content.research.Astra;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.GoldenPath;
import net.voxelindustry.voidheart.common.content.research.Research;
import net.voxelindustry.voidheart.common.content.research.ResearchPage;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.function.Function;
import java.util.Set;
import java.util.TreeMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The hole in the slab: an eye that opens as knowledge fills, islands of research around it, and the dark between them. Over the eye stands the threshold,
 * and once it is finished the eye turns the map over onto the star's face, where a violet star stands in the eye's place, see {@link StarView}.
 * <p>
 * The map keeps its size on every screen. Where the screen is too small for it, it pans under the slab; where it is larger, the dark simply goes on.
 */
final class ResearchMapView
{
    static final Identifier SPRITES = Identifier.fromNamespaceAndPath(MODID, "textures/gui/research.png");
    static final int        ATLAS   = 256;

    static final int NODE_SIZE = 24;
    // The golden path, in brass set into the slab. Where its branch is drawn the branch itself is gilded; where it runs through what is still hidden, a
    // seam of its own carries it on to the beacon ahead, with a pinpoint at each hidden step so every bend has a reason
    private static final int    GILT_WALKED_ALPHA    = 150;
    private static final int    GILT_AHEAD_ALPHA     = 90;
    private static final float  GILT_HALF_WIDTH      = 1.8F;
    private static final int    SEAM_AHEAD_RGB       = 0x8A7A4A;
    private static final int    SEAM_AHEAD_ALPHA     = 140;
    /** Share of the hidden seam's light that is gone by the farthest step shown. */
    private static final float  SEAM_AHEAD_FADE      = 0.35F;
    /** The dark lip along one side of the hidden seam, which makes it read as metal set into the stone rather than paint on it. */
    private static final int    SEAM_EDGE_RGB        = 0x1A120A;
    private static final int    SEAM_EDGE_ALPHA      = 150;
    /** About one piece of a link in this many runs two pixels wide. */
    private static final int    SEAM_WIDE_EVERY      = 7;
    private static final int    PINPOINT_ALPHA       = 190;
    // A golden research wears a short arc of brass along the top of its frame, the next step's pulsing between two strengths
    private static final int    ARC_HALF_WIDTH       = 3;
    private static final int    ARC_ALPHA            = 170;
    private static final int    ARC_NEXT_RGB         = 0xCDC5A0;
    private static final long   ARC_PULSE_MILLIS     = 700;
    // While nothing runs, a glint runs from the last step walked to the next one; finishing the path sends one down its whole length
    private static final int    GLINT_RGB            = 0xFFF1C8;
    private static final int    GLINT_LENGTH         = 11;
    private static final int    GLINT_HALO_ALPHA     = 60;
    private static final long   GLINT_PERIOD_MILLIS  = 6_000;
    private static final long   GLINT_RUN_MILLIS     = 1_400;
    private static final long   SWEEP_MILLIS         = 3_000;
    // What is out of reach yet still shows is the unread node dimmed: a beacon's tinted brass, a clue's marked with a small chevron pointing below
    private static final int    SHADOW_ALPHA         = 120;
    private static final int    BEACON_ALPHA         = 210;
    private static final int    BELOW_MARK_RGB       = 0x9A8AB4;
    private static final int    BELOW_MARK_ALPHA     = 210;
    /** Halo alpha the running research gains per step of momentum. */
    private static final int    MOMENTUM_HALO        = 22;

    /** A mate's research past the reader's reach: a black node, a faint frame, and vapour off it. */
    private static final int    VEIL_FRAME_RGB   = 0x3A2D4D;
    private static final int    VEIL_FRAME_ALPHA = 190;
    private static final int    VEIL_FILL        = 0xFF050308;
    private static final int    VEIL_WISP_RGB    = 0x9A8AB4;
    private static final int    VEIL_WISP_ALPHA  = 150;
    private static final int    VEIL_WISPS       = 6;
    private static final int    VEIL_RISE        = 22;
    private static final double VEIL_RISE_MILLIS = 2600;

    private static final int GLYPH_ROW     = 24;
    private static final int EYE_ROW       = 48;
    private static final int SCLERA_W      = 56;
    private static final int SCLERA_H      = 36;
    private static final int IRIS_U        = 56;
    private static final int IRIS_SIZE     = 24;
    private static final int PUPIL_U       = 80;
    private static final int PUPIL_W       = 6;
    private static final int PUPIL_H       = 20;
    /** The eye is drawn at its sprite's own size on every screen, so it never dwarfs the researches around it. */
    static final int         EYE_SCALE     = 1;

    private static final float MIN_OPEN = 0.24F;
    private static final float LOWER_LID_REST = 0.5F;
    private static final int   UPPER_LID_EDGE = 2;
    private static final float LOWER_LID = 0.86F;

    private static final int  LABEL_WIDTH     = 78;
    static final int          BOTTOM_BAND     = 40;
    private static final int  MOTES_MAX       = 40;
    private static final int  MOTES_REACH     = 9;
    private static final float MOTES_SPEED    = 0.00011F;
    private static final int  LABEL_DROP      = 4;
    static final int          LABEL_BACK_COLOR = 0xC8050308;
    private static final int  TEAR_CLEARANCE  = 18;
    /** Kept clear of the eye beyond the insights circling it, so a research never crowds them. */
    private static final int  EYE_CLEARANCE   = 2;
    /** Where the insight button starts above the bottom of the screen: the map pans until a research can be brought above it. */
    static final int          INSIGHT_TOP     = 45;
    static final int          NAME_HEIGHT     = 10;
    /** How far the light around the eye and around each research reaches. */
    private static final double LIGHT_REACH   = 144;
    /** How far in from the slab's torn edge the map counts as shown, so a research panned to the edge is never half under the stone. */
    static final int          VIEW_INSET      = 12;
    /** Dark left beyond the map's edge when it is panned all the way. */
    private static final int  PAN_MARGIN      = 10;
    /** How long the map takes to glide most of the way to a research chosen from the keyboard or a link. */
    private static final float GLIDE_MILLIS   = 90;
    /** Kept clear between a watcher and the map, so the eyes in the dark never peer from under a research. */
    private static final int  WATCHER_CLEAR   = 20;
    private static final int  BLOOM_DOTS      = 32;
    private static final int  WATCHERS        = 9;
    private static final int  WATCHER_FLINCH  = 46;
    private static final long BLOOM_MILLIS    = 1100;
    private static final float BLOOM_REACH    = 44;
    private static final float FINISH_REACH   = 110;
    private static final long FINISH_MILLIS   = 1800;
    private static final long APPEAR_MILLIS   = 1200;
    private static final long BREATH_MILLIS   = 2600;
    private static final long BLINK_EVERY     = 8300;
    private static final long BLINK_MILLIS    = 190;

    private static final float GLOW_HALF_WIDTH = 1.6F;
    private static final float CORE_HALF_WIDTH = 0.55F;
    private static final float ROOT_STEP       = 1 / 64F;
    private static final int   DASH_PIECES     = 2;
    private static final float BRIDGE_STRENGTH = 0.6F;

    static final int           SIGIL_SIZE      = 9;
    private static final int   SIGIL_V         = 132;
    static final int           SIGIL_GAP       = 2;
    private static final int   NAME_REST_ALPHA = 165;
    /** How far from its core an astra takes the cursor, and how bright its name is at rest. */
    private static final int   ASTRA_NAME_ALPHA = 215;

    private record Link(Identifier parent, Identifier child, boolean bridge, float[] xs, float[] ys, float length)
    {
    }

    private record Watcher(int x, int y, float phase)
    {
    }

    private record Bloom(Identifier id, long start, boolean finished)
    {
    }

    /** What is laid out for one face of one tree in one frame, kept so that turning between faces never settles a map again. */
    private record Laid(Map<Identifier, Research> tree, ResearchMapPlan.Frame frame, ResearchMapPlan plan, Map<Identifier, ResearchMapPlan.Spot> thresholds)
    {
    }

    /** How the eye shows that it can be looked into: its iris turns the star's violet and its brackets show once the cursor is on it. */
    private static final int EYE_OPEN_RGB = 0xB58CF2;

    private final Font                      font;
    /** What this face shows: its islands, and on the eye's face the thresholds over the eye. */
    private final Map<Identifier, Research> tree;
    private final ResearchPage              page;
    private final ResearchMapPlan           plan;
    /** Where each research shown is, the plan's and the thresholds'. */
    private final Map<Identifier, ResearchMapPlan.Spot> nodes;
    private final StarView                  star = new StarView();
    private ResearchMapPlan.Bounds          depths;
    private int[]                           rangeX;
    private int[]                           rangeY;
    private int                             centerX;
    private int                             centerY;
    /** Where the eye is on screen now, and where it is gliding to. */
    private double                          eyeX;
    private double                          eyeY;
    private double                          goalX;
    private double                          goalY;
    private long                            glidedAt;
    private final List<ResearchMapPlan.Link> paths;
    private final MawView                   maw;
    private final List<Link>                links = new ArrayList<>();
    private final List<Watcher>             watchers = new ArrayList<>();
    private final List<Bloom>               blooms = new ArrayList<>();
    private final Map<Identifier, Long>     appeared = new HashMap<>();
    private final int                       left;
    private final int                       right;
    private final int                       mapWidth;
    private final int                       eyeScale;
    private final int                       height;
    private long                            startledAt = -1;

    private static final Map<ResearchPage, Laid> LAID = new java.util.EnumMap<>(ResearchPage.class);

    /**
     * The plan laid out last time for this face's tree and frame, which holds until a data pack changes the tree, so that the screen does not settle the
     * whole map again each time it opens or turns. Kept here rather than in the planner, which stays pure. Only for the render thread.
     */
    private static Laid laid(ResearchPage page, Map<Identifier, Research> islands, Map<Identifier, Research> thresholds, ResearchMapPlan.Frame frame)
    {
        var last = LAID.get(page);
        if (last == null || !frame.equals(last.frame()) || !islands.equals(last.tree()) || !last.thresholds().keySet().equals(thresholds.keySet()))
        {
            var plan = ResearchMapPlan.plan(islands, frame);
            last = new Laid(Map.copyOf(islands), frame, plan, Map.copyOf(ThresholdPlace.place(List.copyOf(thresholds.keySet()), plan, frame)));
            LAID.put(page, last);
        }
        return last;
    }

    /**
     * @param panX how far the eye was panned from where it rests, carried over from the last time the map was shown
     * @param panY likewise
     */
    ResearchMapView(Font font, Map<Identifier, Research> wholeTree, ResearchPage page, int left, int right, int height, long seed, double panX, double panY)
    {
        this.font = font;
        this.page = page.face();
        var islands = ResearchPage.laidOut(wholeTree, this.page);
        var thresholds = this.page == ResearchPage.EYE ? ResearchPage.thresholds(wholeTree) : Map.<Identifier, Research>of();
        var shown = new TreeMap<>(islands);
        shown.putAll(thresholds);
        this.tree = shown;
        this.left = left;
        this.right = right;
        this.height = height;
        this.mapWidth = right - left;
        this.eyeScale = EYE_SCALE;

        var nameWidths = new HashMap<Constellation, Integer>();
        boolean astras = this.page == ResearchPage.STAR;
        for (var constellation : constellations(islands))
        {
            int text = font.width(Component.translatable(constellation.nameKey()));
            // On the star's face a constellation's astra stands over its name in place of its sigil, so its place is laid out to hold both
            nameWidths.put(constellation, astras ? Math.max(text, AstraView.SIZE) : SIGIL_SIZE + SIGIL_GAP + text);
        }
        var frame = new ResearchMapPlan.Frame(eyeHalfWidth(eyeScale), eyeHalfHeight(eyeScale), NODE_SIZE, nameWidths, astras ? AstraView.SIZE + NAME_HEIGHT : NAME_HEIGHT);
        var laid = laid(this.page, islands, thresholds, frame);
        this.plan = laid.plan();
        var placed = new HashMap<>(plan.nodes());
        placed.putAll(laid.thresholds());
        this.nodes = Map.copyOf(placed);
        var routes = new ArrayList<>(plan.links());
        laid.thresholds().forEach((id, spot) -> routes.add(ThresholdPlace.root(id, spot, frame)));
        this.paths = List.copyOf(routes);
        this.maw = new MawView(tree, nodes, seed);

        fit(panX, panY);
        var bounds = covered();

        var random = new Random(seed);
        for (int i = 0; i < WATCHERS * 12 && watchers.size() < WATCHERS; i++)
        {
            int x = depths.minX() + 14 + random.nextInt(Math.max(1, depths.width() - 28));
            int y = depths.minY() + 12 + random.nextInt(Math.max(1, depths.height() - 24));
            boolean clear = x < bounds.minX() - WATCHER_CLEAR || x > bounds.maxX() + WATCHER_CLEAR || y < bounds.minY() - WATCHER_CLEAR || y > bounds.maxY() + WATCHER_CLEAR
                    || nodes.values().stream().allMatch(node -> Math.abs(node.x() - x) > NODE_SIZE + WATCHER_CLEAR || Math.abs(node.y() - y) > NODE_SIZE + WATCHER_CLEAR)
                    && Math.abs(x) > eyeHalfWidth(eyeScale) + WATCHER_CLEAR * 2;
            if (clear)
                watchers.add(new Watcher(x, y, random.nextFloat()));
        }
    }

    /**
     * Works out how far the map can pan: over the researches and names, and over Maw too once it has come through, since it grows beyond them.
     */
    private void fit(double panX, double panY)
    {
        var bounds = covered();
        var mouth = maw.bounds();
        if (mouth != null)
            bounds = new ResearchMapPlan.Bounds(Math.min(bounds.minX(), mouth.minX()), Math.min(bounds.minY(), mouth.minY()), Math.max(bounds.maxX(), mouth.maxX()),
                    Math.max(bounds.maxY(), mouth.maxY()));
        int viewLeft = left + VIEW_INSET;
        int viewRight = right - VIEW_INSET;
        // The star's face has an astra near its top, which has to stay clear of the search plate to be worked
        int viewTop = page == ResearchPage.STAR ? ResearchSearchPlate.BOTTOM : VIEW_INSET;
        int viewBottom = height - INSIGHT_TOP;
        rangeX = ResearchMapPlan.eyeRange(bounds.minX(), bounds.maxX(), viewLeft, viewRight, PAN_MARGIN);
        rangeY = ResearchMapPlan.eyeRange(bounds.minY(), bounds.maxY(), viewTop, viewBottom, PAN_MARGIN);
        // At rest the eye is as near the middle as the map allows, and a map that fits is never panned
        centerX = Math.clamp((viewLeft + viewRight) / 2, rangeX[0], rangeX[1]);
        centerY = Math.clamp((viewTop + viewBottom) / 2, rangeY[0], rangeY[1]);
        if (bounds.width() + PAN_MARGIN * 2 <= viewRight - viewLeft)
            rangeX[0] = rangeX[1] = centerX;
        if (bounds.height() + PAN_MARGIN * 2 <= viewBottom - viewTop)
            rangeY[0] = rangeY[1] = centerY;

        // The dark is painted once for every place the map can be panned to, so that panning never repaints it
        depths = new ResearchMapPlan.Bounds(left - rangeX[1], -rangeY[1], right - rangeX[0], height - rangeY[0]);
        links.clear();
        place(centerX + panX, centerY + panY);
        goalX = eyeX;
        goalY = eyeY;
    }

    /** What the plan covers, with the thresholds over the eye. */
    private ResearchMapPlan.Bounds covered()
    {
        var bounds = plan.bounds();
        int half = NODE_SIZE / 2;
        for (var id : tree.keySet())
        {
            if (plan.nodes().containsKey(id))
                continue;
            var spot = nodes.get(id);
            bounds = new ResearchMapPlan.Bounds(Math.min(bounds.minX(), spot.x() - half), Math.min(bounds.minY(), spot.y() - half), Math.max(bounds.maxX(), spot.x() + half),
                    Math.max(bounds.maxY(), spot.y() + half));
        }
        return bounds;
    }

    /** Pans again over what the map now covers, once Maw has come further through, keeping where the player had it. */
    void refit()
    {
        fit(panX(), panY());
    }

    /** Half the width the map keeps clear for the eye and the insights circling it. The researches keep their spacing either way, only the space around the eye changes. */
    static double eyeHalfWidth(int scale)
    {
        return SCLERA_W * scale / 2D + MOTES_REACH + EYE_CLEARANCE;
    }

    static double eyeHalfHeight(int scale)
    {
        return SCLERA_H * scale / 2D + MOTES_REACH + EYE_CLEARANCE;
    }

    /** Puts the eye at this point of the screen, as far as the map can be panned, and moves everything with it. */
    private void place(double x, double y)
    {
        double clampedX = Math.clamp(x, rangeX[0], rangeX[1]);
        double clampedY = Math.clamp(y, rangeY[0], rangeY[1]);
        if (!links.isEmpty() && Math.round(clampedX) == Math.round(eyeX) && Math.round(clampedY) == Math.round(eyeY))
        {
            eyeX = clampedX;
            eyeY = clampedY;
            return;
        }
        eyeX = clampedX;
        eyeY = clampedY;
        links.clear();
        for (var link : paths)
            links.add(linkOf(link));
    }

    /** Drags the map along with the cursor. */
    void panBy(double dx, double dy)
    {
        place(eyeX + dx, eyeY + dy);
        goalX = eyeX;
        goalY = eyeY;
    }

    /** Glides the map until a research is in view, if it is not already. */
    void reveal(Identifier id)
    {
        var node = nodes.get(id);
        if (node != null)
            revealBox(node.x() - NODE_SIZE / 2, node.y() - NODE_SIZE / 2, node.x() + NODE_SIZE / 2, node.y() + NODE_SIZE / 2);
    }

    /** Glides the map until a constellation's name is in view, if it is not already. */
    void revealConstellation(Constellation constellation)
    {
        var place = plan.names().get(constellation);
        if (place != null)
            revealBox(place.x(), place.y(), place.x() + place.width(), place.y() + place.height());
    }

    /** Glides the map until this box of the plan is in view, its top left first if it cannot all be. */
    private void revealBox(int planLeft, int planTop, int planRight, int planBottom)
    {
        double x0 = originX() + planLeft;
        double y0 = originY() + planTop;
        double x1 = originX() + planRight;
        double y1 = originY() + planBottom;
        double minX = left + VIEW_INSET + PAN_MARGIN;
        double maxX = right - VIEW_INSET - PAN_MARGIN;
        double minY = VIEW_INSET + PAN_MARGIN;
        double maxY = height - INSIGHT_TOP - PAN_MARGIN;
        double towardX = x0 < minX ? minX - x0 : x1 > maxX ? Math.max(maxX - x1, minX - x0) : 0;
        double towardY = y0 < minY ? minY - y0 : y1 > maxY ? Math.max(maxY - y1, minY - y0) : 0;
        goalX = Math.clamp(eyeX + towardX, rangeX[0], rangeX[1]);
        goalY = Math.clamp(eyeY + towardY, rangeY[0], rangeY[1]);
        glidedAt = Util.getMillis();
    }

    private void glide(long now)
    {
        if (Math.abs(goalX - eyeX) < 0.5 && Math.abs(goalY - eyeY) < 0.5)
            return;
        float share = 1 - (float) Math.exp(-Math.max(0, now - glidedAt) / GLIDE_MILLIS);
        glidedAt = now;
        place(eyeX + (goalX - eyeX) * share, eyeY + (goalY - eyeY) * share);
    }

    /** How far the eye is from where it rests, to carry over to the next time the map is shown. */
    double panX()
    {
        return goalX - centerX;
    }

    double panY()
    {
        return goalY - centerY;
    }

    boolean canPan()
    {
        return rangeX[0] != rangeX[1] || rangeY[0] != rangeY[1];
    }

    private int originX()
    {
        return (int) Math.round(eyeX);
    }

    private int originY()
    {
        return (int) Math.round(eyeY);
    }

    /** What the dark behind the map is painted over, in the map's own units around the eye. */
    ResearchMapPlan.Bounds depths()
    {
        return depths;
    }

    /** Draws the dark behind the map where the map is panned to now. */
    void extractDepths(GuiGraphicsExtractor graphics, Identifier texture, int color)
    {
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, originX() + depths.minX(), originY() + depths.minY(), 0, 0, depths.width(), depths.height(),
                depths.width(), depths.height(), color);
    }

    /** How far Maw has come through behind the map, or -1 while the Deities are hidden. */
    int mawStage()
    {
        return maw.stage();
    }

    int eyeX()
    {
        return originX();
    }

    int eyeY()
    {
        return originY();
    }

    private Link linkOf(ResearchMapPlan.Link link)
    {
        float length = 0;
        for (int i = 1; i < link.xs().length; i++)
            length += (float) Math.hypot(link.xs()[i] - link.xs()[i - 1], link.ys()[i] - link.ys()[i - 1]);
        boolean bridge = link.parent() != null && tree.get(link.parent()).constellation() != tree.get(link.child()).constellation();
        var xs = new float[link.xs().length];
        var ys = new float[link.ys().length];
        for (int i = 0; i < xs.length; i++)
        {
            xs[i] = link.xs()[i] + originX();
            ys[i] = link.ys()[i] + originY();
        }
        return new Link(link.parent(), link.child(), bridge, xs, ys, length);
    }

    int nodeX(Identifier id)
    {
        return nodes.get(id).x() + originX();
    }

    int nodeY(Identifier id)
    {
        return nodes.get(id).y() + originY();
    }

    /** Whether this face shows the research, as an island's or over the eye. */
    boolean shows(Identifier id)
    {
        return nodes.containsKey(id);
    }

    ResearchPage page()
    {
        return page;
    }

    /** Whether the cursor is on the eye, or on the star in its place. */
    boolean overEye(double mouseX, double mouseY)
    {
        return mouseX >= left && mouseX < right && Math.abs(mouseX - originX()) <= SCLERA_W * eyeScale / 2D && Math.abs(mouseY - originY()) <= SCLERA_H * eyeScale / 2D;
    }

    /**
     * Where the light falls: around the eye, and around all that is known or within reach. In the map's own units, as the dark is painted.
     */
    List<ResearchVoid.Light> lights()
    {
        var lights = new ArrayList<ResearchVoid.Light>();
        double reach = LIGHT_REACH * 0.5;
        if (page == ResearchPage.STAR)
            star.addLight(lights, reach);
        else
            lights.add(new ResearchVoid.Light(0, 0, reach * 0.9, 0.95, ResearchVoid.LIT_RGB));
        maw.addLight(lights);
        tree.forEach((id, research) ->
        {
            var state = ResearchScreen.stateOf(id, research);
            if (state != NodeState.HIDDEN)
                lights.add(new ResearchVoid.Light(nodes.get(id).x(), nodes.get(id).y(), reach * (state == NodeState.UNKNOWN ? 0.42 : 0.62), state == NodeState.UNKNOWN ? 0.34 : 0.62, ConstellationLook.of(research.constellation()).lightRgb()));
        });
        return lights;
    }

    void bloom(Identifier id, boolean finished)
    {
        blooms.add(new Bloom(id, Util.getMillis(), finished));
    }

    int bloomCount()
    {
        return blooms.size();
    }

    void appear(Identifier id)
    {
        appeared.put(id, Util.getMillis());
    }

    Optional<Identifier> nodeAt(double mouseX, double mouseY)
    {
        return tree.entrySet().stream()
                .filter(entry -> ResearchScreen.stateOf(entry.getKey(), entry.getValue()) != NodeState.HIDDEN)
                .filter(entry -> mouseX >= left && mouseX < right)
                .filter(entry -> Math.abs(mouseX - nodeX(entry.getKey())) <= NODE_SIZE / 2D && Math.abs(mouseY - nodeY(entry.getKey())) <= NODE_SIZE / 2D)
                .map(Map.Entry::getKey)
                .findFirst();
    }

    /**
     * Where an insight joins the others circling the eye.
     */
    int orbitY()
    {
        return originY() - SCLERA_H * eyeScale / 2 - MOTES_REACH;
    }

    void startle(long at)
    {
        startledAt = at;
    }

    /** The tone the dark behind this face is painted in. */
    ResearchVoid.Tone tone()
    {
        return page == ResearchPage.STAR ? ResearchVoid.STAR_TONE : ResearchVoid.EYE_TONE;
    }

    /**
     * @param eyeOpen    whether the eye can be looked into, or the star looked away from
     * @param eyeHovered whether the cursor is on it meanwhile
     * @param crown      how far the crown in the star has formed, from 0 to 1
     */
    void extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY, Identifier background, int screenH,
                 float fullness, boolean flowing, boolean canRefine, Identifier selected, Identifier hovered, boolean eyeOpen, boolean eyeHovered, float crown,
                 Function<Constellation, AstraShown> astras)
    {
        long now = Util.getMillis();
        glide(now);
        maw.extract(graphics, originX(), originY(), mouseX, mouseY, now);
        var lineage = new HashSet<Identifier>();
        addLineage(selected, lineage);
        addLineage(hovered, lineage);
        var running = new HashSet<Identifier>();
        ResearchScreen.snapshot.active().ifPresent(active -> addLineage(active, running));

        extractWatchers(graphics, mouseX, mouseY, now);
        extractEmbers(graphics, now);
        extractSeam(graphics, now);
        links.forEach(link -> extractLink(graphics, link, lineage, running, flowing, now));
        if (page == ResearchPage.STAR)
        {
            star.extract(graphics, originX(), originY(), fullness, canRefine, startleAt(now), crown, now);
            extractRoots(graphics, running, originX(), originY(), StarView.CORE_RADIUS, StarView.CORE_RADIUS, 1, 1);
        }
        else
            extractEye(graphics, running, mouseX, mouseY, background, fullness, canRefine, eyeOpen, now);
        extractInsights(graphics, now);
        if (eyeOpen && eyeHovered)
            brackets(graphics, originX(), originY(), SCLERA_W * eyeScale / 2 + 2, SCLERA_H * eyeScale / 2 + 2, ResearchScreen.TEXT_COLOR);
        extractNames(graphics, selected, hovered, astras, now);
        tree.forEach((id, research) -> extractNode(graphics, id, research, now));
        extractShadows(graphics);
        extractArcs(graphics, now);
        extractVeiled(graphics, now);
        extractMarks(graphics, selected, hovered);
        tree.forEach((id, research) -> extractLabel(graphics, id, research, selected, hovered, screenH));
        shadowAt(mouseX, mouseY).ifPresent(id -> extractShadowLabel(graphics, id, screenH));
        extractBlooms(graphics, screenH, now);
    }

    private void addLineage(Identifier id, Set<Identifier> into)
    {
        for (var at = id; at != null && tree.containsKey(at) && into.add(at); at = ResearchMapPlan.parentOf(tree.get(at), tree))
        {
        }
    }

    /**
     * Pairs of eyes in the dark. They close when the cursor comes near.
     */
    private void extractWatchers(GuiGraphicsExtractor graphics, int mouseX, int mouseY, long now)
    {
        for (var watcher : watchers)
        {
            float wave = (float) Math.sin((now / 7000D + watcher.phase()) * Math.PI * 2);
            int x = watcher.x() + originX();
            int y = watcher.y() + originY();
            if (wave < 0.35F || Math.hypot(mouseX - x, mouseY - y) < WATCHER_FLINCH)
                continue;

            int color = ARGB.color((int) (70 + 150 * (wave - 0.35F) / 0.65F), ResearchScreen.KNOWN_RGB);
            graphics.fill(x, y, x + 1, y + 3, color);
            graphics.fill(x + 4, y, x + 5, y + 3, color);
        }
    }

    private void extractEmbers(GuiGraphicsExtractor graphics, long now)
    {
        var steps = GoldenPath.steps(tree);
        int shown = shownSteps(steps);
        tree.forEach((id, research) ->
        {
            // A hidden golden step on the shown part of the path shows as the seam's pinpoint instead
            if (ResearchScreen.stateOf(id, research) != NodeState.HIDDEN || ResearchScreen.veiled(id) || ResearchScreen.shadowed(id, research, tree)
                || research.guide().isGolden() && !ResearchScreen.visiting() && steps.indexOf(id) <= shown)
                return;

            float wave = 0.5F + 0.5F * (float) Math.sin(now / 1900D + id.hashCode() * 0.7);
            int x = nodeX(id);
            int y = nodeY(id);
            graphics.fill(x - 1, y - 1, x + 1, y + 1, ARGB.color((int) (70 + 90 * wave), ResearchScreen.REVEALED_RGB));
            graphics.fill(x - 3, y, x + 3, y + 1, ARGB.color((int) (18 + 26 * wave), ResearchScreen.REVEALED_RGB));
            graphics.fill(x, y - 3, x + 1, y + 3, ARGB.color((int) (18 + 26 * wave), ResearchScreen.REVEALED_RGB));
        });
    }

    /**
     * The golden links as far as the path shows: up to the farthest golden research that is known, in reach or a shadow, so the way runs on through what
     * is still hidden and ends at the beacon ahead.
     */
    private List<Link> goldenLinks(List<Identifier> steps)
    {
        int shown = shownSteps(steps);
        var golden = new ArrayList<Link>();
        for (int index = 0; index <= shown; index++)
        {
            var step = steps.get(index);
            links.stream().filter(link -> link.child().equals(step) && GoldenPath.onPath(link.parent(), link.child(), tree)).findFirst().ifPresent(golden::add);
        }
        return golden;
    }

    /** The index of the farthest golden research that shows, or -1. */
    private int shownSteps(List<Identifier> steps)
    {
        int shown = -1;
        for (int index = 0; index < steps.size(); index++)
        {
            var id = steps.get(index);
            if (ResearchScreen.stateOf(id, tree.get(id)) != NodeState.HIDDEN || ResearchScreen.shadowed(id, tree.get(id), tree))
                shown = index;
        }
        return shown;
    }

    /** Whether a link is drawn as a branch, which leaves the gilding to the branch, or runs through what is hidden, where the seam carries it. */
    private boolean drawnAsBranch(Link link)
    {
        return ResearchScreen.stateOf(link.child(), tree.get(link.child())) != NodeState.HIDDEN
               && (link.parent() == null || ResearchScreen.stateOf(link.parent(), tree.get(link.parent())) != NodeState.HIDDEN);
    }

    /** The brass under a golden branch: a wider soft line beneath its core, strong where walked and faint ahead. */
    private void gild(GuiGraphicsExtractor graphics, Link link, NodeState state, float fadeStart, float fadeEnd)
    {
        if (ResearchScreen.visiting() || !GoldenPath.onPath(link.parent(), link.child(), tree))
            return;
        int alpha = state == NodeState.DONE ? GILT_WALKED_ALPHA : GILT_AHEAD_ALPHA;
        for (int i = 0; i < ResearchMapPlan.LINK_PIECES; i++)
        {
            float fade = fadeStart + (fadeEnd - fadeStart) * (i + 1) / ResearchMapPlan.LINK_PIECES;
            TravelMapScreen.line(graphics, link.xs()[i], link.ys()[i], link.xs()[i + 1], link.ys()[i + 1], GILT_HALF_WIDTH, ARGB.color((int) (alpha * fade), ResearchScreen.GOLDEN_RGB));
        }
    }

    /**
     * The golden path where no branch is drawn yet: a seam of brass with a dark lip, fading toward the beacon, and a pinpoint at each hidden step. A glint
     * runs to the next step while nothing is running, and once the whole path is walked a single one runs its full length.
     */
    private void extractSeam(GuiGraphicsExtractor graphics, long now)
    {
        if (ResearchScreen.visiting())
            return;
        var steps = GoldenPath.steps(tree);
        var golden = goldenLinks(steps);
        var completed = ResearchScreen.snapshot.completed();
        var next = GoldenPath.nextStep(tree, completed);
        boolean done = next.isEmpty() && !steps.isEmpty();
        if (pathDone != null && !pathDone && done)
            sweepAt = now;
        pathDone = done;
        if (golden.isEmpty())
            return;

        int from = next.map(steps::indexOf).orElse(steps.size());
        int last = golden.stream().mapToInt(link -> steps.indexOf(link.child())).max().orElse(0);
        for (var link : golden)
        {
            if (drawnAsBranch(link))
                continue;
            float ahead = last <= from ? 0 : Math.max(0, steps.indexOf(link.child()) - from) / (float) (last - from);
            seamLink(graphics, link, ARGB.color((int) (SEAM_AHEAD_ALPHA * (1 - SEAM_AHEAD_FADE * ahead)), SEAM_AHEAD_RGB));
        }
        for (var link : golden)
        {
            var step = link.child();
            if (ResearchScreen.stateOf(step, tree.get(step)) == NodeState.HIDDEN && !ResearchScreen.shadowed(step, tree.get(step), tree))
                graphics.fill(nodeX(step) - 1, nodeY(step) - 1, nodeX(step) + 1, nodeY(step) + 1, ARGB.color(PINPOINT_ALPHA, ResearchScreen.GOLDEN_RGB));
        }

        if (sweepAt >= 0 && now - sweepAt < SWEEP_MILLIS)
        {
            for (var branch : branches(golden))
                glint(graphics, branch, totalLength(branch) * (now - sweepAt) / (float) SWEEP_MILLIS, 1);
        }
        else if (next.isPresent() && ResearchScreen.snapshot.active().isEmpty())
        {
            var step = next.get();
            golden.stream().filter(link -> link.child().equals(step)).findFirst().ifPresent(link ->
            {
                long since = now % GLINT_PERIOD_MILLIS;
                if (since < GLINT_RUN_MILLIS)
                    glint(graphics, List.of(link), link.length() * since / (float) GLINT_RUN_MILLIS, 1);
            });
        }
    }

    /** Whether the whole golden path was walked as of the last frame, null before the first; turning true while the map is open sends the sweep. */
    private @org.jspecify.annotations.Nullable Boolean pathDone;
    private long                                       sweepAt = -1;

    /** The golden links from the eye out to the end of each of their branches, so a fork carries the sweep down both ways. */
    private static List<List<Link>> branches(List<Link> golden)
    {
        var byChild = new HashMap<Identifier, Link>();
        golden.forEach(link -> byChild.put(link.child(), link));
        var parents = new HashSet<Identifier>();
        golden.forEach(link -> { if (link.parent() != null) parents.add(link.parent()); });

        var branches = new ArrayList<List<Link>>();
        for (var leaf : golden)
        {
            if (parents.contains(leaf.child()))
                continue;
            var branch = new ArrayList<Link>();
            var link = leaf;
            while (link != null)
            {
                branch.addFirst(link);
                link = link.parent() == null ? null : byChild.get(link.parent());
            }
            branches.add(branch);
        }
        return branches;
    }

    private static float totalLength(List<Link> branch)
    {
        float total = 0;
        for (var link : branch)
            total += link.length();
        return total;
    }

    /** One pixel of brass along each piece, now and then two wide across it, with a dark lip below so it sits in the stone. */
    private static void seamLink(GuiGraphicsExtractor graphics, Link link, int color)
    {
        int seed = link.child().hashCode();
        int edge = ARGB.color(SEAM_EDGE_ALPHA * ARGB.alpha(color) / 255, SEAM_EDGE_RGB);
        int lastX = Integer.MIN_VALUE;
        int lastY = Integer.MIN_VALUE;
        for (int piece = 0; piece < ResearchMapPlan.LINK_PIECES; piece++)
        {
            boolean wide = Math.floorMod(seed * 31 + piece * 17, SEAM_WIDE_EVERY) == 0;
            float x0 = link.xs()[piece];
            float y0 = link.ys()[piece];
            float dx = link.xs()[piece + 1] - x0;
            float dy = link.ys()[piece + 1] - y0;
            boolean flat = Math.abs(dx) >= Math.abs(dy);
            int steps = Math.max(1, Math.round(Math.max(Math.abs(dx), Math.abs(dy))));
            for (int step = 0; step <= steps; step++)
            {
                int x = Math.round(x0 + dx * step / steps);
                int y = Math.round(y0 + dy * step / steps);
                if (x == lastX && y == lastY)
                    continue;
                lastX = x;
                lastY = y;
                // The lip lies across the seam, below a flat run and to the right of a steep one
                int lipX = flat ? x : x + (wide ? 2 : 1);
                int lipY = flat ? y + (wide ? 2 : 1) : y;
                graphics.fill(lipX, lipY, lipX + 1, lipY + 1, edge);
                graphics.fill(x, y, x + 1, y + 1, color);
                if (wide)
                {
                    if (flat)
                        graphics.fill(x, y + 1, x + 1, y + 2, color);
                    else
                        graphics.fill(x + 1, y, x + 2, y + 1, color);
                }
            }
        }
    }

    /** A pale light with a soft halo, its head this far along the links and its tail behind it. */
    private static void glint(GuiGraphicsExtractor graphics, List<Link> links, float along, float strength)
    {
        for (int back = 0; back < GLINT_LENGTH; back++)
        {
            var point = pointAlong(links, along - back);
            if (point == null)
                continue;
            float tail = 1 - back / (float) GLINT_LENGTH;
            int x = Math.round(point[0]);
            int y = Math.round(point[1]);
            graphics.fill(x - 1, y - 1, x + 2, y + 2, ARGB.color((int) (GLINT_HALO_ALPHA * strength * tail), GLINT_RGB));
            graphics.fill(x, y, x + 1, y + 1, ARGB.color((int) (255 * strength * tail), GLINT_RGB));
        }
    }

    private static float[] pointAlong(List<Link> links, float along)
    {
        if (along < 0)
            return null;
        for (var link : links)
        {
            if (along > link.length())
            {
                along -= link.length();
                continue;
            }
            float t = along / Math.max(1E-3F, link.length()) * ResearchMapPlan.LINK_PIECES;
            int piece = Math.min(ResearchMapPlan.LINK_PIECES - 1, (int) t);
            float within = t - piece;
            return new float[] { link.xs()[piece] + (link.xs()[piece + 1] - link.xs()[piece]) * within,
                                 link.ys()[piece] + (link.ys()[piece + 1] - link.ys()[piece]) * within };
        }
        return null;
    }

    /** A short arc of brass along the top of each golden research's frame, the next step's pulsing between two strengths so it can't be missed. */
    private void extractArcs(GuiGraphicsExtractor graphics, long now)
    {
        if (ResearchScreen.visiting())
            return;
        var next = GoldenPath.nextStep(tree, ResearchScreen.snapshot.completed()).orElse(null);
        tree.forEach((id, research) ->
        {
            if (!research.guide().isGolden())
                return;
            if (ResearchScreen.stateOf(id, research) == NodeState.HIDDEN && !ResearchScreen.shadowed(id, research, tree))
                return;
            int x = nodeX(id);
            int y = nodeY(id) - NODE_SIZE / 2 - 1;
            int color = !id.equals(next) ? ARGB.color(ARC_ALPHA, ResearchScreen.GOLDEN_RGB)
                    : ARGB.color((now / ARC_PULSE_MILLIS) % 2 == 0 ? 255 : ARC_ALPHA, ARC_NEXT_RGB);
            graphics.fill(x - ARC_HALF_WIDTH, y, x + ARC_HALF_WIDTH + 1, y + 1, color);
            graphics.fill(x - ARC_HALF_WIDTH - 1, y + 1, x - ARC_HALF_WIDTH, y + 2, color);
            graphics.fill(x + ARC_HALF_WIDTH + 1, y + 1, x + ARC_HALF_WIDTH + 2, y + 2, color);
        });
    }

    /**
     * What is out of reach yet still shows: the unread node dimmed, the same look it takes once in reach. A beacon's is tinted brass; one waiting on
     * something found below carries a small chevron pointing down.
     */
    private void extractShadows(GuiGraphicsExtractor graphics)
    {
        tree.forEach((id, research) ->
        {
            if (!ResearchScreen.shadowed(id, research, tree))
                return;
            int x = nodeX(id) - NODE_SIZE / 2;
            int y = nodeY(id) - NODE_SIZE / 2;
            boolean clue = ResearchScreen.waitsOnClue(research);
            sprite(graphics, 3, x, y, clue ? ARGB.color(SHADOW_ALPHA, 0xFFFFFF) : ARGB.color(BEACON_ALPHA, ResearchScreen.GOLDEN_RGB));
            if (clue)
            {
                int markX = nodeX(id);
                int markY = y + NODE_SIZE + 1;
                int color = ARGB.color(BELOW_MARK_ALPHA, BELOW_MARK_RGB);
                for (int side = -2; side <= 2; side++)
                    graphics.fill(markX + side, markY + 2 - Math.abs(side), markX + side + 1, markY + 3 - Math.abs(side), color);
            }
        });
    }

    Optional<Identifier> shadowAt(double mouseX, double mouseY)
    {
        if (mouseX < left || mouseX >= right)
            return Optional.empty();
        return tree.entrySet().stream()
                .filter(entry -> ResearchScreen.shadowed(entry.getKey(), entry.getValue(), tree))
                .filter(entry -> Math.abs(mouseX - nodeX(entry.getKey())) <= NODE_SIZE / 2D && Math.abs(mouseY - nodeY(entry.getKey())) <= NODE_SIZE / 2D)
                .map(Map.Entry::getKey)
                .findFirst();
    }

    /** That what it waits on is found below, unless its clue is a sign rather than an item, which says where it is felt. */
    private static Component clueHint(Research research)
    {
        return research.guide().clues().stream()
                .filter(clue -> !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(clue))
                .findFirst()
                .<Component>map(sign -> Component.translatableWithFallback("voidheart.research.shadow." + sign.getPath(),
                        net.minecraft.locale.Language.getInstance().getOrDefault("voidheart.research.shadow.found_below")))
                .orElseGet(() -> Component.translatable("voidheart.research.shadow.found_below"));
    }

    /** A shadow's name, and only that something it needs is found below, or that it is the way down; above the node when the bottom is near. */
    private void extractShadowLabel(GuiGraphicsExtractor graphics, Identifier id, int screenH)
    {
        var research = tree.get(id);
        var lines = new ArrayList<net.minecraft.util.FormattedCharSequence>();
        lines.addAll(font.split(Component.translatable(Research.nameKey(id)), SHADOW_LABEL_WIDTH));
        var why = ResearchScreen.waitsOnClue(research) ? clueHint(research) : Component.translatable("voidheart.research.beacon");
        lines.addAll(font.split(why, SHADOW_LABEL_WIDTH));
        if (research.strain() > 0)
            lines.addAll(font.split(Component.translatable("voidheart.research.shadow.strain", research.strain()), SHADOW_LABEL_WIDTH));

        int widest = lines.stream().mapToInt(font::width).max().orElse(0);
        int centerX = Math.clamp(nodeX(id), left + TEAR_CLEARANCE + widest / 2, Math.max(left + TEAR_CLEARANCE + widest / 2, right - TEAR_CLEARANCE - widest / 2));
        int height = lines.size() * font.lineHeight;
        int top = nodeY(id) + NODE_SIZE / 2 + LABEL_DROP;
        if (top + height > screenH - BOTTOM_BAND)
            top = nodeY(id) - NODE_SIZE / 2 - LABEL_DROP - height;
        for (int line = 0; line < lines.size(); line++)
        {
            int textY = top + line * font.lineHeight;
            int halfWidth = font.width(lines.get(line)) / 2 + 2;
            graphics.fill(centerX - halfWidth, textY - 1, centerX + halfWidth, textY + font.lineHeight - 1, LABEL_BACK_COLOR);
            graphics.centeredText(font, lines.get(line), centerX, textY, line == 0 ? ResearchScreen.MUTED_COLOR : ResearchScreen.READOUT_COLOR);
        }
    }

    private static final int SHADOW_LABEL_WIDTH = LABEL_WIDTH * 3;

    /**
     * In a mate's repository, what they know past the reader's reach: the node blacked out, its frame barely there, and vapour rising off it, so the
     * reader sees that something is known there, never what.
     */
    private void extractVeiled(GuiGraphicsExtractor graphics, long now)
    {
        if (!ResearchScreen.visiting())
            return;
        for (var id : ResearchScreen.visit.veiled())
        {
            if (!tree.containsKey(id))
                continue;
            int x = nodeX(id) - NODE_SIZE / 2;
            int y = nodeY(id) - NODE_SIZE / 2;
            // The node's own disc, filled black, under its frame barely lit
            sprite(graphics, 5, x, y, VEIL_FILL);
            sprite(graphics, 3, x, y, ARGB.color(VEIL_FRAME_ALPHA, VEIL_FRAME_RGB));

            int seed = id.hashCode();
            for (int wisp = 0; wisp < VEIL_WISPS; wisp++)
            {
                // Each wisp rises from the node and thins out, on its own clock so they never move as one
                double period = VEIL_RISE_MILLIS + (Math.floorMod(seed + wisp * 977, 600));
                double phase = ((now + Math.floorMod(seed * 31 + wisp * 1543, (int) period)) % period) / period;
                double sway = Math.sin(phase * Math.PI * 2 + wisp * 1.7 + seed) * 3;
                int wx = (int) Math.round(nodeX(id) - NODE_SIZE / 2D + 5 + Math.floorMod(seed >> (wisp * 3), NODE_SIZE - 10) + sway);
                int wy = (int) Math.round(y + NODE_SIZE - 6 - phase * VEIL_RISE);
                int alpha = (int) (VEIL_WISP_ALPHA * Math.sin(phase * Math.PI));
                // A puff two wide, its tail one wide trailing below, thinner as it climbs
                graphics.fill(wx, wy, wx + 2, wy + 2, ARGB.color(alpha, VEIL_WISP_RGB));
                graphics.fill(wx + (wisp % 2), wy + 2, wx + 1 + (wisp % 2), wy + 4, ARGB.color(alpha / 2, VEIL_WISP_RGB));
            }
        }
    }

    private void extractLink(GuiGraphicsExtractor graphics, Link link, Set<Identifier> lineage, Set<Identifier> running, boolean flowing, long now)
    {
        var child = tree.get(link.child());
        var state = ResearchScreen.stateOf(link.child(), child);
        if (state == NodeState.HIDDEN)
            return;
        if (link.parent() != null && ResearchScreen.stateOf(link.parent(), tree.get(link.parent())) == NodeState.HIDDEN)
            return;

        boolean walked = link.parent() == null || ResearchScreen.snapshot.completed().contains(link.parent());
        boolean burning = running.contains(link.child());
        boolean traced = lineage.contains(link.child());
        int rgb = burning ? ResearchScreen.ACTIVE_RGB : state == NodeState.DONE ? ResearchScreen.KNOWN_RGB : walked ? ResearchScreen.FRONTIER_RGB : ResearchScreen.REVEALED_RGB;
        float strength = traced || burning ? 1 : (state == NodeState.DONE ? 0.62F : walked ? 0.78F : 0.3F) * (link.bridge() ? BRIDGE_STRENGTH : 1);

        // The golden path's branches are gilded beneath, whole even where they cross to another constellation
        gild(graphics, link, state, 1, state == NodeState.UNKNOWN ? 0.38F : 1);
        for (int i = 0; i < ResearchMapPlan.LINK_PIECES; i++)
        {
            // Within a constellation its figure is drawn whole, and what crosses to another is only a thread of dashes
            if (link.bridge() && i / DASH_PIECES % 2 == 1)
                continue;

            float fade = strength;
            // What has not been read yet is only reached for, the branch thinning out before it arrives
            if (state == NodeState.UNKNOWN)
                fade *= 1 - 0.62F * (i + 1) / ResearchMapPlan.LINK_PIECES;
            TravelMapScreen.line(graphics, link.xs()[i], link.ys()[i], link.xs()[i + 1], link.ys()[i + 1], GLOW_HALF_WIDTH, ARGB.color((int) (48 * fade), rgb));
            TravelMapScreen.line(graphics, link.xs()[i], link.ys()[i], link.xs()[i + 1], link.ys()[i + 1], CORE_HALF_WIDTH, ARGB.color((int) (235 * fade), rgb));
        }

        if (burning)
            extractMotes(graphics, link, ResearchScreen.ACTIVE_RGB, flowing ? 20 : 34, flowing ? 26 : 5, 230, now);
        else if (link.bridge())
            return;
        else if (state == NodeState.DONE)
            extractMotes(graphics, link, ResearchScreen.KNOWN_RGB, 64, 7, 110, now);
        else if (walked)
            extractMotes(graphics, link, ResearchScreen.FRONTIER_RGB, 34, 13, state == NodeState.UNKNOWN ? 120 : 190, now);
    }

    /**
     * Always flowing from the eye outward, so the eye reads as where all of it comes from.
     */
    private void extractMotes(GuiGraphicsExtractor graphics, Link link, int rgb, float spacing, float speed, int alpha, long now)
    {
        float drift = (now % 10_000_000L) / 1000F * speed;
        for (float along = drift % spacing; along < link.length(); along += spacing)
        {
            float t = along / link.length() * ResearchMapPlan.LINK_PIECES;
            int piece = Math.min(ResearchMapPlan.LINK_PIECES - 1, (int) t);
            float within = t - piece;
            float x = link.xs()[piece] + (link.xs()[piece + 1] - link.xs()[piece]) * within;
            float y = link.ys()[piece] + (link.ys()[piece + 1] - link.ys()[piece]) * within;
            float angle = (float) Math.atan2(link.ys()[piece + 1] - link.ys()[piece], link.xs()[piece + 1] - link.xs()[piece]);
            float ends = Math.min(1, Math.min(along, link.length() - along) / 8);
            mote(graphics, x, y, angle, rgb, (int) (alpha * ends));
        }
    }

    /**
     * A little light with its tail behind it, which hides the pixel steps a dot would show at this speed.
     */
    static void mote(GuiGraphicsExtractor graphics, float x, float y, float angle, int rgb, int alpha)
    {
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.rotate(angle - (float) (Math.PI / 2));
        pose.scale(0.6F, 1);
        graphics.fillGradient(-1, -6, 1, 0, ARGB.color(0, rgb), ARGB.color(alpha, rgb));
        pose.popMatrix();
    }

    /**
     * Lids are the background itself drawn back over the eye a column at a time, so they cut any curve at no more than a few hundred quads.
     */
    /** How startled the eye is now, by a research read or finished or an insight arriving, from 0 to 1. */
    private float startleAt(long now)
    {
        float startle = 0;
        for (var bloom : blooms)
            startle = Math.max(startle, 1 - (now - bloom.start()) / (float) (bloom.finished() ? FINISH_MILLIS : BLOOM_MILLIS));
        if (startledAt >= 0 && now >= startledAt)
            startle = Math.max(startle, 1 - (now - startledAt) / (float) BLOOM_MILLIS);
        return Math.clamp(startle, 0, 1);
    }

    private void extractEye(GuiGraphicsExtractor graphics, Set<Identifier> running, int mouseX, int mouseY, Identifier background, float fullness, boolean canRefine,
                            boolean eyeOpen, long now)
    {
        int centerX = originX();
        int centerY = originY();
        int depthsX = centerX + depths.minX();
        int depthsY = centerY + depths.minY();
        int halfW = SCLERA_W * eyeScale / 2;
        int halfH = SCLERA_H * eyeScale / 2;

        float blink = 1;
        long intoBlink = now % BLINK_EVERY;
        if (intoBlink < BLINK_MILLIS)
            blink = Math.abs(intoBlink / (BLINK_MILLIS / 2F) - 1);

        float startle = startleAt(now);

        // The upper lid carries the closing, so a hungry eye looks hooded rather than squashed
        float open = Math.clamp(MIN_OPEN + (1 - MIN_OPEN) * fullness + startle * 0.5F, 0, 1);
        float upperOpen = open * blink;
        float lowerOpen = (LOWER_LID_REST + (1 - LOWER_LID_REST) * open) * LOWER_LID * blink;

        graphics.blit(RenderPipelines.GUI_TEXTURED, SPRITES, centerX - halfW, centerY - halfH, 0, EYE_ROW, SCLERA_W * eyeScale, SCLERA_H * eyeScale, SCLERA_W, SCLERA_H, ATLAS, ATLAS);

        float gazeX = Math.clamp((mouseX - centerX) / 150F, -1, 1) * 11 * eyeScale;
        float gazeY = Math.clamp((mouseY - centerY) / 110F, -1, 1) * 4 * eyeScale;
        int irisSize = IRIS_SIZE * eyeScale;
        int irisX = centerX + (int) gazeX - irisSize / 2;
        int irisY = centerY + (int) gazeY - irisSize / 2;
        // Once it can be looked into, its iris takes the violet of what lies behind it, whatever runs
        int irisRgb = eyeOpen ? EYE_OPEN_RGB : ResearchScreen.snapshot.active().isPresent() ? ResearchScreen.ACTIVE_RGB : ResearchScreen.FRONTIER_RGB;
        graphics.blit(RenderPipelines.GUI_TEXTURED, SPRITES, irisX, irisY, IRIS_U, EYE_ROW, irisSize, irisSize, IRIS_SIZE, IRIS_SIZE, ATLAS, ATLAS, ARGB.color(255, irisRgb));

        int pupilW = Math.max(2, Math.round((2 + 4 * (1 - fullness) + startle * -2) * eyeScale));
        int pupilH = PUPIL_H * eyeScale;
        graphics.blit(RenderPipelines.GUI_TEXTURED, SPRITES, centerX + (int) gazeX - pupilW / 2, centerY + (int) gazeY - pupilH / 2, PUPIL_U, EYE_ROW, pupilW, pupilH, PUPIL_W, PUPIL_H, ATLAS, ATLAS);

        // Knowledge enough for an insight shows as a lid breathing towards the frontier's colour
        float ready = canRefine ? 0.5F + 0.5F * (float) Math.sin(now * Math.PI * 2 / BREATH_MILLIS) : 0;
        int lidColor = ARGB.srgbLerp(ready, ResearchScreen.LID_COLOR, 0xFF000000 | ResearchScreen.FRONTIER_RGB);

        for (int column = -halfW; column < halfW; column += eyeScale)
        {
            float across = (column + eyeScale / 2F) / halfW;
            int upper = Math.round(lidHeight(across, halfH, upperOpen));
            int lower = Math.round(lidHeight(across, halfH, lowerOpen));
            int x = centerX + column;

            graphics.blit(RenderPipelines.GUI_TEXTURED, background, x, centerY - halfH - 1, x - depthsX, centerY - halfH - 1 - depthsY, eyeScale, halfH + 1 - upper, depths.width(), depths.height());
            graphics.blit(RenderPipelines.GUI_TEXTURED, background, x, centerY + lower, x - depthsX, centerY + lower - depthsY, eyeScale, halfH + 1 - lower, depths.width(), depths.height());
        }

        // Between the background and the lids' edges, so that a branch ends tucked under the lid whatever its slant
        extractRoots(graphics, running, centerX, centerY, halfW, halfH, upperOpen, lowerOpen);

        for (int column = -halfW; column < halfW; column += eyeScale)
        {
            float across = (column + eyeScale / 2F) / halfW;
            int upper = Math.round(lidHeight(across, halfH, upperOpen));
            int lower = Math.round(lidHeight(across, halfH, lowerOpen));
            int x = centerX + column;

            graphics.fill(x, centerY - upper - eyeScale * UPPER_LID_EDGE, x + eyeScale, centerY - upper, lidColor);
            graphics.fill(x, centerY + lower, x + eyeScale, centerY + lower + eyeScale, ResearchScreen.LID_LOW_COLOR);
        }
    }

    /**
     * Insights kept are motes circling the eye, so that having them is seen rather than read.
     */
    private void extractInsights(GuiGraphicsExtractor graphics, long now)
    {
        int count = Math.min(ResearchScreen.snapshot.insights(), MOTES_MAX);
        double radiusX = SCLERA_W * eyeScale / 2D + MOTES_REACH;
        double radiusY = SCLERA_H * eyeScale / 2D + MOTES_REACH;
        for (int mote = 0; mote < count; mote++)
        {
            double angle = mote * Math.PI * 2 / count + now * MOTES_SPEED;
            int x = (int) (originX() + Math.cos(angle) * radiusX);
            int y = (int) (originY() + Math.sin(angle) * radiusY);
            graphics.fill(x, y, x + 2, y + 2, ARGB.color(230, ResearchScreen.FRONTIER_RGB));
        }
    }

    private static float lidHeight(float across, int halfH, float open)
    {
        return halfH * open * (float) Math.pow(Math.max(0, 1 - across * across), 0.72);
    }

    /**
     * Root branches start outside of the eye at its widest, so they are carried in to wherever the lids are now.
     */
    private void extractRoots(GuiGraphicsExtractor graphics, Set<Identifier> running, int centerX, int centerY, int halfW, int halfH, float upperOpen, float lowerOpen)
    {
        for (var link : links)
        {
            if (link.parent() != null || ResearchScreen.stateOf(link.child(), tree.get(link.child())) == NodeState.HIDDEN)
                continue;

            float dx = link.xs()[0] - centerX;
            float dy = Math.abs(link.ys()[0] - centerY);
            float side = link.ys()[0] < centerY ? -1 : 1;
            float open = side < 0 ? upperOpen : lowerOpen;
            float tuck = side < 0 ? eyeScale * UPPER_LID_EDGE / 2F : eyeScale / 2F;

            // Follows the branch's own line in until it meets the lid, which itself depends on where along the eye that is
            float along = 1;
            while (along > 0 && (Math.abs(dx * along) >= halfW || dy * along > lidHeight(dx * along / halfW, halfH, open)))
                along -= ROOT_STEP;
            float x = centerX + dx * along;
            float y = centerY + (dy * along + tuck) * side;

            var state = ResearchScreen.stateOf(link.child(), tree.get(link.child()));
            int rgb = running.contains(link.child()) ? ResearchScreen.ACTIVE_RGB : state == NodeState.DONE ? ResearchScreen.KNOWN_RGB : ResearchScreen.FRONTIER_RGB;
            if (!ResearchScreen.visiting() && GoldenPath.onPath(null, link.child(), tree))
                TravelMapScreen.line(graphics, x, y, link.xs()[0], link.ys()[0], GILT_HALF_WIDTH,
                        ARGB.color(state == NodeState.DONE ? GILT_WALKED_ALPHA : GILT_AHEAD_ALPHA, ResearchScreen.GOLDEN_RGB));
            TravelMapScreen.line(graphics, x, y, link.xs()[0], link.ys()[0], GLOW_HALF_WIDTH, ARGB.color(40, rgb));
            TravelMapScreen.line(graphics, x, y, link.xs()[0], link.ys()[0], CORE_HALF_WIDTH, ARGB.color(190, rgb));
        }
    }

    private void extractNode(GuiGraphicsExtractor graphics, Identifier id, Research research, long now)
    {
        var state = ResearchScreen.stateOf(id, research);
        if (state == NodeState.HIDDEN)
            return;

        int x = nodeX(id) - NODE_SIZE / 2;
        int y = nodeY(id) - NODE_SIZE / 2;
        float presence = 1;
        var since = appeared.get(id);
        if (since != null)
            presence = Math.min(1, (now - since) / (float) APPEAR_MILLIS);

        boolean ready = state == NodeState.UNKNOWN && ResearchScreen.canReveal(research, tree);
        if (state == NodeState.ACTIVE || state == NodeState.REVEALED || ready)
        {
            float breath = 0.5F + 0.5F * (float) Math.sin(now * Math.PI * 2 / BREATH_MILLIS + id.hashCode());
            // The running research's halo burns brighter with each step of momentum it has built
            int momentum = state == NodeState.ACTIVE ? ResearchScreen.snapshot.upgrades().pace().momentum() : 0;
            sprite(graphics, 6, x, y, ARGB.color(Math.min(255, (int) (presence * (40 + 150 * breath + MOMENTUM_HALO * momentum))),
                    state == NodeState.ACTIVE ? ResearchScreen.ACTIVE_RGB : ResearchScreen.FRONTIER_RGB));
        }

        int cell = switch (state)
        {
            case DONE -> 0;
            case REVEALED -> 1;
            case ACTIVE -> 2;
            default -> ready ? 4 : 3;
        };
        sprite(graphics, cell, x, y, ARGB.color((int) (presence * 255), 0xFFFFFF));

        double progress = ResearchScreen.snapshot.progress().getOrDefault(id, 0D) / ResearchScreen.snapshot.knowledgeCost(id, research);
        if (state != NodeState.DONE && progress > 0)
        {
            int filled = (int) Math.ceil(NODE_SIZE * Math.min(1, progress));
            graphics.enableScissor(x, y + NODE_SIZE - filled, x + NODE_SIZE, y + NODE_SIZE);
            sprite(graphics, 5, x, y, ARGB.color(state == NodeState.ACTIVE ? 170 : 90, state == NodeState.ACTIVE ? ResearchScreen.ACTIVE_RGB : ResearchScreen.FRONTIER_RGB));
            graphics.disableScissor();
        }

        if (state != NodeState.UNKNOWN)
            graphics.item(iconOf(research), x + 4, y + 4);
        sigil(graphics, research.constellation(), x + NODE_SIZE - SIGIL_SIZE + 1, y + NODE_SIZE - SIGIL_SIZE + 1, (int) (presence * 255));
    }

    /** Every constellation a research of the tree is in, the mod's own and any an addon brought. */
    static List<Constellation> constellations(Map<Identifier, Research> tree)
    {
        return tree.values().stream().map(Research::constellation).filter(Constellation::isNamed).distinct().sorted().toList();
    }

    static void sigil(GuiGraphicsExtractor graphics, Constellation constellation, int x, int y, int alpha)
    {
        // What is in no constellation wears no sigil
        if (!constellation.isNamed())
            return;
        var look = ConstellationLook.of(constellation);
        if (look.sigil() != null)
            graphics.blit(RenderPipelines.GUI_TEXTURED, look.sigil(), x, y, 0, 0, SIGIL_SIZE, SIGIL_SIZE, SIGIL_SIZE, SIGIL_SIZE, ARGB.color(alpha, look.rgb()));
        else
            graphics.blit(RenderPipelines.GUI_TEXTURED, SPRITES, x, y, look.sigilU(), SIGIL_V, SIGIL_SIZE, SIGIL_SIZE, ATLAS, ATLAS, ARGB.color(alpha, look.rgb()));
    }

    /** Whether a constellation shows on the map yet: once one of its researches does. */
    private boolean nameShown(Constellation constellation)
    {
        return tree.entrySet().stream().anyMatch(entry -> entry.getValue().constellation() == constellation && ResearchScreen.stateOf(entry.getKey(), entry.getValue()) != NodeState.HIDDEN);
    }

    /** What the screen tells of each astra while it is drawn: the astra as it stands now, and how it should answer the cursor. */
    /**
     * @param bracket the colour of the brackets drawn round it, when the cursor is on it or on a plate that would spend what it holds, or 0
     * @param canFeed whether a click would feed it, which turns its orbit teal
     */
    record AstraShown(Astra astra, long flareAge, long feedAge, int bracket, boolean canFeed)
    {
    }

    /** Where the core of a constellation's astra is on screen, on the star's face, once its constellation shows. */
    Optional<int[]> astraCenter(Constellation constellation)
    {
        var place = plan.names().get(constellation);
        if (page != ResearchPage.STAR || place == null || !nameShown(constellation))
            return Optional.empty();
        return Optional.of(new int[] { place.x() + originX() + place.width() / 2, place.y() + originY() + AstraView.CORE_DROP });
    }

    /** The constellation whose astra is under the cursor, on the star's face. */
    Optional<Constellation> astraAt(double mouseX, double mouseY)
    {
        if (page != ResearchPage.STAR || mouseX < left || mouseX >= right)
            return Optional.empty();
        for (var constellation : constellations(tree))
        {
            var center = astraCenter(constellation);
            if (center.isPresent() && Math.abs(mouseX - center.get()[0]) <= AstraView.REACH && Math.abs(mouseY - center.get()[1]) <= AstraView.REACH)
                return Optional.of(constellation);
        }
        return Optional.empty();
    }

    /** The constellations shown with an astra on this face. */
    List<Constellation> astras()
    {
        return page != ResearchPage.STAR ? List.of() : constellations(tree).stream().filter(this::nameShown).toList();
    }

    /**
     * A constellation goes unnamed until one of its researches shows, and its name wakes while the player looks at something in it. On the star's face its
     * astra stands over its name instead of its sigil.
     */
    private void extractNames(GuiGraphicsExtractor graphics, Identifier selected, Identifier hovered, Function<Constellation, AstraShown> astras, long now)
    {
        for (var constellation : constellations(tree))
        {
            if (!nameShown(constellation))
                continue;

            boolean looked = selected != null && tree.get(selected).constellation() == constellation || hovered != null && tree.get(hovered).constellation() == constellation;
            int alpha = looked ? 255 : NAME_REST_ALPHA;
            var look = ConstellationLook.of(constellation);
            var place = plan.names().get(constellation);
            if (place == null)
                continue;

            int x = place.x() + originX();
            int y = place.y() + originY();
            if (page == ResearchPage.STAR)
            {
                var shown = astras.apply(constellation);
                int centerX = x + place.width() / 2;
                int coreY = y + AstraView.CORE_DROP;
                AstraView.extract(graphics, font, AstraForm.of(constellation), centerX, coreY, shown.astra(), look.rgb(), shown.flareAge(), shown.feedAge(), shown.canFeed(), now);
                if (shown.bracket() != 0)
                    brackets(graphics, centerX, coreY, AstraView.REACH + 1, shown.bracket());
                // Its name never fades on this face: the astra is worked from it, not only looked at
                graphics.centeredText(font, Component.translatable(constellation.nameKey()), centerX, y + AstraView.SIZE + 1,
                        ARGB.color(shown.bracket() != 0 || looked ? 255 : ASTRA_NAME_ALPHA, look.rgb()));
                continue;
            }
            sigil(graphics, constellation, x, y, alpha);
            graphics.text(font, Component.translatable(constellation.nameKey()), x + SIGIL_SIZE + SIGIL_GAP, y + 1, ARGB.color(alpha, look.rgb()));
        }
    }

    /**
     * A name only shows for what is running and for what the cursor is on. It never leaves the hole in the stone,
     * and the running name gives way rather than cover another research or a constellation's name.
     */
    private void extractLabel(GuiGraphicsExtractor graphics, Identifier id, Research research, Identifier selected, Identifier hovered, int screenH)
    {
        var state = ResearchScreen.stateOf(id, research);
        boolean isHovered = id.equals(hovered);
        if (state == NodeState.HIDDEN || id.equals(selected) || !isHovered && state != NodeState.ACTIVE)
            return;

        var lines = font.split(state == NodeState.UNKNOWN && !ResearchScreen.named(research) ? Component.translatable("voidheart.research.unread")
                : Component.translatable(Research.nameKey(id)), LABEL_WIDTH);
        int shown = Math.min(2, lines.size());
        int color = state == NodeState.UNKNOWN ? ResearchScreen.MUTED_COLOR : state == NodeState.DONE ? ResearchScreen.KNOWN_COLOR : state == NodeState.ACTIVE ? ResearchScreen.ACTIVE_COLOR : ResearchScreen.FRONTIER_COLOR;
        int widest = lines.stream().limit(shown).mapToInt(font::width).max().orElse(0);
        int centerX = Math.clamp(nodeX(id), left + TEAR_CLEARANCE + widest / 2, Math.max(left + TEAR_CLEARANCE + widest / 2, right - TEAR_CLEARANCE - widest / 2));

        int height = shown * font.lineHeight;
        int top = nodeY(id) + NODE_SIZE / 2 + LABEL_DROP;
        if (top + height > screenH - 2 || coversResearch(id, centerX, top, widest, height))
        {
            int above = nodeY(id) - NODE_SIZE / 2 - LABEL_DROP - height;
            if (above >= 2 && !coversResearch(id, centerX, above, widest, height))
                top = above;
            else if (!isHovered)
                return;
        }

        for (int line = 0; line < shown; line++)
        {
            int textY = top + line * font.lineHeight;
            int halfWidth = font.width(lines.get(line)) / 2 + 2;
            graphics.fill(centerX - halfWidth, textY - 1, centerX + halfWidth, textY + font.lineHeight - 1, LABEL_BACK_COLOR);
            graphics.centeredText(font, lines.get(line), centerX, textY, color);
        }
    }

    private boolean coversResearch(Identifier id, int centerX, int top, int width, int height)
    {
        if (Math.abs(centerX - originX()) < width / 2D + SCLERA_W * eyeScale / 2D && Math.abs(top + height / 2D - originY()) < height / 2D + SCLERA_H * eyeScale / 2D)
            return true;
        for (var name : plan.names().values())
        {
            int nameX = name.x() + originX();
            int nameY = name.y() + originY();
            if (Math.abs(centerX - (nameX + name.width() / 2D)) < (width + name.width()) / 2D && top < nameY + name.height() && nameY < top + height)
                return true;
        }
        for (var other : tree.keySet())
        {
            if (other.equals(id) || ResearchScreen.stateOf(other, tree.get(other)) == NodeState.HIDDEN)
                continue;
            if (Math.abs(nodeX(other) - centerX) < width / 2 + NODE_SIZE / 2 && nodeY(other) + NODE_SIZE / 2 > top && nodeY(other) - NODE_SIZE / 2 < top + height)
                return true;
        }
        return false;
    }

    static void sprite(GuiGraphicsExtractor graphics, int cell, int x, int y, int color)
    {
        graphics.blit(RenderPipelines.GUI_TEXTURED, SPRITES, x, y, cell * NODE_SIZE, 0, NODE_SIZE, NODE_SIZE, ATLAS, ATLAS, color);
    }

    static void glyph(GuiGraphicsExtractor graphics, boolean open, int x, int y)
    {
        graphics.blit(RenderPipelines.GUI_TEXTURED, SPRITES, x, y, open ? 16 : 0, GLYPH_ROW, 16, 16, ATLAS, ATLAS);
    }

    static void glyph(GuiGraphicsExtractor graphics, boolean open, int x, int y, int scale, int color)
    {
        graphics.blit(RenderPipelines.GUI_TEXTURED, SPRITES, x, y, open ? 16 : 0, GLYPH_ROW, 16 * scale, 16 * scale, 16, 16, ATLAS, ATLAS, color);
    }

    static ItemStack iconOf(Research research)
    {
        return new ItemStack(BuiltInRegistries.ITEM.getValue(research.icon()));
    }

    private void extractMarks(GuiGraphicsExtractor graphics, Identifier selected, Identifier hovered)
    {
        if (selected != null && tree.containsKey(selected))
            brackets(graphics, selected, ResearchScreen.TEXT_COLOR);
        if (hovered != null && !hovered.equals(selected) && tree.containsKey(hovered))
            brackets(graphics, hovered, ResearchScreen.MUTED_COLOR);
    }

    private void brackets(GuiGraphicsExtractor graphics, Identifier id, int color)
    {
        brackets(graphics, nodeX(id), nodeY(id), NODE_SIZE / 2 + 2, color);
    }

    static void brackets(GuiGraphicsExtractor graphics, int x, int y, int reach, int color)
    {
        brackets(graphics, x, y, reach, reach, color);
    }

    static void brackets(GuiGraphicsExtractor graphics, int x, int y, int reachX, int reachY, int color)
    {
        int arm = 4;
        for (int sx = -1; sx <= 1; sx += 2)
        {
            for (int sy = -1; sy <= 1; sy += 2)
            {
                int cornerX = x + sx * reachX;
                int cornerY = y + sy * reachY;
                graphics.fill(Math.min(cornerX, cornerX - sx * arm), cornerY, Math.max(cornerX, cornerX - sx * arm) + 1, cornerY + 1, color);
                graphics.fill(cornerX, Math.min(cornerY, cornerY - sy * arm), cornerX + 1, Math.max(cornerY, cornerY - sy * arm) + 1, color);
            }
        }
    }

    /**
     * A ring of light leaving a research at the moment it is read or finished.
     */
    private void ring(GuiGraphicsExtractor graphics, Bloom bloom, float t, float reach)
    {
        if (t <= 0)
            return;

        float eased = 1 - (1 - t) * (1 - t) * (1 - t);
        float radius = NODE_SIZE / 2F + eased * reach;
        int dots = bloom.finished() ? BLOOM_DOTS * 2 : BLOOM_DOTS;
        int color = ARGB.color((int) (255 * (1 - t)), bloom.finished() ? ResearchScreen.KNOWN_RGB : ResearchScreen.FRONTIER_RGB);
        dotRing(graphics, nodeX(bloom.id()), nodeY(bloom.id()), radius, dots, eased, color);
    }

    static void dotRing(GuiGraphicsExtractor graphics, float centerX, float centerY, float radius, int dots, float turn, int color)
    {
        for (int dot = 0; dot < dots; dot++)
        {
            double angle = dot * Math.PI * 2 / dots + turn;
            int x = (int) (centerX + Math.cos(angle) * radius);
            int y = (int) (centerY + Math.sin(angle) * radius);
            graphics.fill(x, y, x + 2, y + 2, color);
        }
    }

    private void extractBlooms(GuiGraphicsExtractor graphics, int screenH, long now)
    {
        blooms.removeIf(bloom -> now - bloom.start() > (bloom.finished() ? FINISH_MILLIS : BLOOM_MILLIS));
        graphics.enableScissor(left, 0, right, screenH);
        for (var bloom : blooms)
        {
            if (!tree.containsKey(bloom.id()))
                continue;

            float t = (now - bloom.start()) / (float) (bloom.finished() ? FINISH_MILLIS : BLOOM_MILLIS);
            ring(graphics, bloom, t, bloom.finished() ? FINISH_REACH : BLOOM_REACH);
            if (bloom.finished())
            {
                ring(graphics, bloom, t - 0.14F, FINISH_REACH * 0.8F);
                ring(graphics, bloom, t - 0.28F, FINISH_REACH * 0.6F);
            }
        }
        graphics.disableScissor();
    }
}
