package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLineChart;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLink;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A line map of the Underway, read on a tablet in the research slab: the lines through the window of districts round its sector, north up, the sector's own
 * in teal and the rest dim, blast gates as rose bars across them and cave-ins broken, its stations, posts and hub, the atelier the hub leads to and where
 * the map hangs, with a key beside it.
 */
public class LineMapScreen extends Screen
{
    private static final Identifier SLAB = Identifier.fromNamespaceAndPath(MODID, "dynamic/line_map_slab");
    private static final int DEEP_COLOR = 0xFF07050B;
    private static final int OURS_COLOR = ResearchScreen.FRONTIER_COLOR;
    private static final int GALLERY_COLOR = 0xFF2F8A78;
    private static final int AWAY_COLOR = 0xFF3A2E4C;
    private static final int GATE_COLOR = ResearchScreen.LACK_COLOR;
    /** A gate thrown open: its jambs either side of the way through, in the colour of what is done. */
    private static final int GATE_OPEN_COLOR = ResearchScreen.KNOWN_COLOR;
    private static final int HERE_COLOR = ResearchScreen.ACTIVE_COLOR;
    private static final int ATELIER_COLOR = ResearchScreen.KNOWN_COLOR;
    private static final int RIM_MIN = 20, RIM_MAX = 40;
    private static final int PAD = 12;
    private static final int CELL_MAX = 22, CELL_MIN = 10;
    private static final int KEY_WIDTH = 96;
    private static final int KEY_ROW = 14;
    private static final int DASH = 3;
    /** The height of a line of the whisper under the tablet, and the room it takes under its last line, as {@link ResearchScreen#whisper} draws it. */
    private static final int WHISPER_LINE = 10, WHISPER_FOOT = 8;

    private final UnderwayLineChart chart;
    private int left, right;
    private Bounds tablet;
    private int cell;
    private int gridX, gridY;
    private List<Component> whisper = List.of();

    public LineMapScreen(UnderwayLineChart chart)
    {
        super(Component.translatable(MODID + ".line_map.title"));
        this.chart = chart;
    }

    public static void open(UnderwayLineChart chart)
    {
        Minecraft.getInstance().gui.setScreen(new LineMapScreen(chart));
    }

    @Override
    protected void init()
    {
        int rim = Math.clamp((int) (width * 0.045F), RIM_MIN, RIM_MAX);
        left = rim;
        right = width - rim;
        ResearchVoid.bakeSlab(minecraft, SLAB, width, height, left, right, height, false, chart.minX() * 31 + chart.minZ());

        // The whisper keeps to one line where it fits and wraps where the screen is narrow, the tablet rising to leave it room
        whisper = font.getSplitter().splitLines(Component.translatable(whisperKey()), right - left - PAD * 2, Style.EMPTY).stream()
                .map(line -> (Component) Component.literal(line.getString())).toList();
        int below = WHISPER_FOOT + whisper.size() * WHISPER_LINE;
        int head = font.lineHeight + PAD;
        int room = Math.min(right - left - PAD * 5 - KEY_WIDTH, height - PAD * 6 - head - (whisper.size() - 1) * WHISPER_LINE);
        cell = Mth.clamp(room / chart.size(), CELL_MIN, CELL_MAX);
        int grid = cell * chart.size();
        int tabletWidth = PAD * 3 + grid + KEY_WIDTH;
        int tabletHeight = head + PAD * 2 + Math.max(grid, KEY_ROW * 9);
        int top = Math.max(0, Math.min((height - tabletHeight) / 2, height - below - PAD / 2 - tabletHeight));
        tablet = new Bounds((width - tabletWidth) / 2, top, tabletWidth, tabletHeight);
        gridX = tablet.x() + PAD;
        gridY = tablet.y() + head + PAD;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
    {
        graphics.fill(left, 0, right, height, DEEP_COLOR);
        graphics.blit(RenderPipelines.GUI_TEXTURED, SLAB, 0, 0, 0, 0, width, height, width, height);
        ResearchScreen.tablet(graphics, tablet);

        graphics.centeredText(font, title, tablet.x() + tablet.width() / 2, tablet.y() + PAD, ResearchScreen.KNOWN_COLOR);
        int rule = tablet.y() + PAD + font.lineHeight + PAD / 2;
        graphics.fill(tablet.x() + PAD, rule, tablet.x() + tablet.width() - PAD, rule + 1, ResearchScreen.RULE_COLOR);

        float time = minecraft.level != null ? GameClock.looping(minecraft.level.getGameTime(), a) : 0;
        drawGrid(graphics);
        drawLines(graphics);
        drawGalleries(graphics);
        drawStops(graphics, time);
        drawKey(graphics);

        for (int i = 0; i < whisper.size(); i++)
            ResearchScreen.whisper(graphics, font, whisper.get(i), ResearchScreen.MUTED_COLOR, width / 2, height - (whisper.size() - 1 - i) * WHISPER_LINE);
    }

    private String whisperKey()
    {
        boolean shut = true;
        for (int i = 0; i < chart.cells().length; i++)
            shut &= chart.cells()[i] != UnderwayLineChart.KIND_HUB;
        return shut ? MODID + (opensOurs() ? ".line_map.whisper.shut_opened" : ".line_map.whisper.shut") : chart.atelier() >= 0 ? MODID + ".line_map.whisper.atelier" : MODID + ".line_map.whisper.crossing";
    }

    /** @return whether a gate thrown open leads out of the map's own sector */
    private boolean opensOurs()
    {
        for (int z = 0; z < chart.size(); z++)
        {
            for (int x = 0; x < chart.size(); x++)
            {
                if (chart.isOpened(x, z, true) && (chart.isOurs(x, z) || x + 1 < chart.size() && chart.isOurs(x + 1, z))
                    || chart.isOpened(x, z, false) && (chart.isOurs(x, z) || z + 1 < chart.size() && chart.isOurs(x, z + 1)))
                    return true;
            }
        }
        return false;
    }

    private int centreX(int x)
    {
        return gridX + x * cell + cell / 2;
    }

    private int centreY(int z)
    {
        return gridY + z * cell + cell / 2;
    }

    private void drawGrid(GuiGraphicsExtractor graphics)
    {
        for (int z = 0; z < chart.size(); z++)
            for (int x = 0; x < chart.size(); x++)
                graphics.fill(centreX(x), centreY(z), centreX(x) + 1, centreY(z) + 1, AWAY_COLOR);
    }

    private void drawLines(GuiGraphicsExtractor graphics)
    {
        for (int z = 0; z < chart.size(); z++)
        {
            for (int x = 0; x < chart.size(); x++)
            {
                for (boolean east : new boolean[] { true, false })
                {
                    var link = chart.link(x, z, east);
                    if (link == UnderwayLink.NONE)
                        continue;
                    int nx = east ? x + 1 : x, nz = east ? z : z + 1;
                    boolean inside = nx < chart.size() && nz < chart.size();
                    boolean ours = chart.isOurs(x, z) && inside && chart.isOurs(nx, nz) && link.canBeWalked();
                    int x0 = centreX(x), y0 = centreY(z);
                    int x1 = inside ? centreX(nx) : east ? gridX + chart.size() * cell : x0;
                    int y1 = inside ? centreY(nz) : east ? y0 : gridY + chart.size() * cell;
                    int colour = ours ? OURS_COLOR : AWAY_COLOR;
                    if (link == UnderwayLink.COLLAPSED)
                        dashed(graphics, x0, y0, x1, y1, 1, colour);
                    else
                        bar(graphics, x0, y0, x1, y1, 1, colour);
                    if (link == UnderwayLink.GATED && chart.isOpened(x, z, east))
                    {
                        int mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
                        int half = Math.max(3, cell / 4);
                        // Drawn up out of the way: only its jambs stand, clear of the line
                        if (east)
                        {
                            graphics.fill(mx - 1, my - half, mx + 1, my - 2, GATE_OPEN_COLOR);
                            graphics.fill(mx - 1, my + 3, mx + 1, my + half + 1, GATE_OPEN_COLOR);
                        }
                        else
                        {
                            graphics.fill(mx - half, my - 1, mx - 2, my + 1, GATE_OPEN_COLOR);
                            graphics.fill(mx + 3, my - 1, mx + half + 1, my + 1, GATE_OPEN_COLOR);
                        }
                    }
                    else if (link == UnderwayLink.GATED)
                    {
                        int mx = (x0 + x1) / 2, my = (y0 + y1) / 2;
                        int half = Math.max(3, cell / 4);
                        if (east)
                            graphics.fill(mx - 1, my - half, mx + 1, my + half + 1, GATE_COLOR);
                        else
                            graphics.fill(mx - half, my - 1, mx + half + 1, my + 1, GATE_COLOR);
                    }
                }
            }
        }
    }

    /** Each post's gallery runs straight to the line it serves, and the hub's to its atelier round the corner, both thin. */
    private void drawGalleries(GuiGraphicsExtractor graphics)
    {
        for (int z = 0; z < chart.size(); z++)
        {
            for (int x = 0; x < chart.size(); x++)
            {
                byte kind = chart.cell(x, z);
                if (!UnderwayLineChart.isPost(kind))
                    continue;
                int side = kind - UnderwayLineChart.KIND_POST;
                int sx = x, sz = z;
                do
                {
                    sx += Compass.dx(side);
                    sz += Compass.dz(side);
                } while (sx >= 0 && sz >= 0 && sx < chart.size() && sz < chart.size() && UnderwayLineChart.isPost(chart.cell(sx, sz)));
                bar(graphics, centreX(x), centreY(z), centreX(Mth.clamp(sx, 0, chart.size() - 1)), centreY(Mth.clamp(sz, 0, chart.size() - 1)), 0, GALLERY_COLOR);
            }
        }
        if (chart.atelier() < 0)
            return;
        int ax = chart.atelier() % chart.size(), az = chart.atelier() / chart.size();
        for (int z = 0; z < chart.size(); z++)
        {
            for (int x = 0; x < chart.size(); x++)
            {
                if (chart.cell(x, z) != UnderwayLineChart.KIND_HUB)
                    continue;
                dashed(graphics, centreX(x), centreY(z), centreX(x), centreY(az), 0, ATELIER_COLOR);
                dashed(graphics, centreX(x), centreY(az), centreX(ax), centreY(az), 0, ATELIER_COLOR);
            }
        }
    }

    private void drawStops(GuiGraphicsExtractor graphics, float time)
    {
        for (int z = 0; z < chart.size(); z++)
        {
            for (int x = 0; x < chart.size(); x++)
            {
                int cx = centreX(x), cy = centreY(z);
                switch (chart.cell(x, z))
                {
                    case UnderwayLineChart.KIND_STATION -> square(graphics, cx, cy, 2, ResearchScreen.TEXT_COLOR);
                    case UnderwayLineChart.KIND_STATION_AWAY -> square(graphics, cx, cy, 1, AWAY_COLOR);
                    case UnderwayLineChart.KIND_HUB -> ring(graphics, cx, cy, 4, ResearchScreen.TEXT_COLOR);
                    case UnderwayLineChart.KIND_HUB_AWAY -> ring(graphics, cx, cy, 3, AWAY_COLOR);
                    default ->
                    {
                        if (UnderwayLineChart.isPost(chart.cell(x, z)))
                            square(graphics, cx, cy, 1, GALLERY_COLOR);
                    }
                }
            }
        }
        if (chart.atelier() >= 0)
            astrolabe(graphics, centreX(chart.atelier() % chart.size()), centreY(chart.atelier() / chart.size()), ATELIER_COLOR);
        int hx = centreX(chart.here() % chart.size()), hy = centreY(chart.here() / chart.size());
        // The mark of where the map hangs breathes, so it is the first thing found
        int reach = 3 + (int) (Mth.sin(time * 0.15F) + 1);
        diamond(graphics, hx, hy, reach, HERE_COLOR);
    }

    private void drawKey(GuiGraphicsExtractor graphics)
    {
        int x = gridX + chart.size() * cell + PAD;
        int y = gridY;
        int glyph = x + 5;
        int text = x + 14;
        diamond(graphics, glyph, y + 4, 3, HERE_COLOR);
        keyLine(graphics, text, y, "here");
        y += KEY_ROW;
        square(graphics, glyph, y + 4, 2, ResearchScreen.TEXT_COLOR);
        keyLine(graphics, text, y, "station");
        y += KEY_ROW;
        ring(graphics, glyph, y + 4, 4, ResearchScreen.TEXT_COLOR);
        keyLine(graphics, text, y, "crossing");
        y += KEY_ROW;
        square(graphics, glyph, y + 4, 1, GALLERY_COLOR);
        keyLine(graphics, text, y, "post");
        y += KEY_ROW;
        astrolabe(graphics, glyph, y + 4, ATELIER_COLOR);
        keyLine(graphics, text, y, "atelier");
        y += KEY_ROW;
        bar(graphics, glyph - 5, y + 4, glyph + 5, y + 4, 1, AWAY_COLOR);
        graphics.fill(glyph - 1, y, glyph + 1, y + 9, GATE_COLOR);
        keyLine(graphics, text, y, "gate");
        y += KEY_ROW;
        bar(graphics, glyph - 5, y + 4, glyph + 5, y + 4, 1, AWAY_COLOR);
        graphics.fill(glyph - 1, y, glyph + 1, y + 2, GATE_OPEN_COLOR);
        graphics.fill(glyph - 1, y + 7, glyph + 1, y + 9, GATE_OPEN_COLOR);
        keyLine(graphics, text, y, "gate_open");
        y += KEY_ROW;
        dashed(graphics, glyph - 5, y + 4, glyph + 5, y + 4, 1, OURS_COLOR);
        keyLine(graphics, text, y, "cave_in");
        y += KEY_ROW;
        bar(graphics, glyph - 5, y + 4, glyph + 5, y + 4, 1, AWAY_COLOR);
        keyLine(graphics, text, y, "away");
    }

    private void keyLine(GuiGraphicsExtractor graphics, int x, int y, String key)
    {
        graphics.text(font, Component.translatable(MODID + ".line_map." + key), x, y, ResearchScreen.MUTED_COLOR);
    }

    /** A straight run between two points on a row or a column, {@code half} pixels either side of its middle. */
    private static void bar(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int half, int colour)
    {
        graphics.fill(Math.min(x0, x1) - half, Math.min(y0, y1) - half, Math.max(x0, x1) + half + 1, Math.max(y0, y1) + half + 1, colour);
    }

    private static void dashed(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, int half, int colour)
    {
        int length = Math.abs(x1 - x0) + Math.abs(y1 - y0);
        int sx = Integer.signum(x1 - x0), sy = Integer.signum(y1 - y0);
        for (int at = 0; at <= length; at += DASH * 2)
        {
            int end = Math.min(length, at + DASH - 1);
            bar(graphics, x0 + sx * at, y0 + sy * at, x0 + sx * end, y0 + sy * end, half, colour);
        }
    }

    private static void square(GuiGraphicsExtractor graphics, int x, int y, int half, int colour)
    {
        graphics.fill(x - half, y - half, x + half + 1, y + half + 1, colour);
    }

    private static void ring(GuiGraphicsExtractor graphics, int x, int y, int radius, int colour)
    {
        graphics.outline(x - radius, y - radius, radius * 2 + 1, radius * 2 + 1, colour);
        square(graphics, x, y, 1, colour);
    }

    private static void diamond(GuiGraphicsExtractor graphics, int x, int y, int reach, int colour)
    {
        for (int row = -reach; row <= reach; row++)
        {
            int half = reach - Math.abs(row);
            graphics.fill(x - half, y + row, x + half + 1, y + row + 1, colour);
        }
    }

    /** The astrolabe the atelier's makers marked it with: a ring, a rule across it and a star at its heart. */
    private static void astrolabe(GuiGraphicsExtractor graphics, int x, int y, int colour)
    {
        graphics.outline(x - 4, y - 4, 9, 9, colour);
        for (int i = -3; i <= 3; i++)
            graphics.fill(x + i, y - i, x + i + 1, y - i + 1, colour);
        square(graphics, x, y, 1, ResearchScreen.FRONTIER_COLOR);
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    @Override
    public void removed()
    {
        super.removed();
        minecraft.getTextureManager().release(SLAB);
    }

    /** The chart shown, for game tests. */
    public UnderwayLineChart chart()
    {
        return chart;
    }
}
