package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.component.ResolvableProfile;
import net.voxelindustry.voidheart.client.render.VoidBeamRender;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.hoard.HoardLedger;
import net.voxelindustry.voidheart.common.content.hoard.HoardLogPayloads;
import net.voxelindustry.voidheart.common.content.hoard.HoardMenu;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.ACTIVE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.FRONTIER_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.RULE_COLOR;

/**
 * The covenant's log in the hoard screen's hole: a timeline down its left, each member's period a node with their face, then what they put in, took
 * out, made and called off, a row of plates each. Things the reader has yet to learn show as dark plates with vapour rising off them. Older events
 * are asked for as the reader scrolls near the end of those held.
 * <p>
 * Per frame: only the events in view, at most some forty plates, a face each and a few lines of text. Where each event sits is worked out again only
 * when the events change.
 */
final class HoardLogView
{
    private static final int RAIL_X      = 9;
    private static final int HEAD        = 10;
    private static final int NAME_X      = 20;
    private static final int HEADER_H    = 12;
    private static final int LABEL_W     = 44;
    private static final int PLATE       = 18;
    private static final int EVENT_GAP   = 6;
    private static final int TOP         = 4;
    private static final int SCROLL_STEP = 14;
    /** How near the end of the events held, in pixels, an ask goes out for older ones. */
    private static final int ASK_AHEAD   = 60;

    private static final int RAIL_COLOR     = RULE_COLOR;
    private static final int HEAD_BACK      = 0xFF040208;
    private static final int PLATE_BACK     = 0xB00B0810;
    private static final int PLATE_LINE     = 0xFF2A2038;
    private static final int PLATE_HOVER    = 0xFF7CE8D6;
    private static final int VEILED_BACK    = 0xFF050308;
    private static final int VEILED_LINE    = 0x402A2038;
    private static final int VAPOUR_COLOR   = 0x70A899BC;
    private static final int VAPOUR_WISPS   = 3;
    private static final int VAPOUR_TICKS   = 30;
    private static final int GEM            = 8;
    private static final int GEM_OUTLINE    = 0xFF040208;
    private static final int SCROLL_COLOR   = 0xFF4A3860;

    private static final DateTimeFormatter DAY_FORMAT  = DateTimeFormatter.ofPattern("MMM d", Locale.ROOT);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.ROOT);

    /** Where an event sits, from the top of the timeline, and its rows of plates. */
    private record Placed(HoardLogPayloads.Event event, int y, int height, List<Row> rows)
    {
    }

    private record Row(HoardLedger.Kind kind, boolean labelled, List<HoardLogPayloads.Line> lines)
    {
    }

    private final HoardMenu menu;
    private final Map<UUID, ResolvableProfile> faces = new HashMap<>();
    private List<Placed> placed = List.of();
    private int placedListing = -1;
    private int contentHeight;
    int scroll;

    /** The hole the log shows in, shared with the works, which grows with the screen. */
    private final HoardFrame frame;
    /** How many plates a row held when the events were last placed, so a resize places them again. */
    private int placedColumns;

    HoardLogView(HoardMenu menu, HoardFrame frame)
    {
        this.menu = menu;
        this.frame = frame;
    }

    private int plateColumns()
    {
        return (frame.regionWidth() - NAME_X - LABEL_W - 4) / PLATE;
    }

    private List<Placed> placed()
    {
        if (menu.getLogListing() == placedListing && plateColumns() == placedColumns)
            return placed;
        placedListing = menu.getLogListing();
        placedColumns = plateColumns();
        var all = new ArrayList<Placed>();
        int y = TOP;
        for (var event : menu.getLogEvents())
        {
            var rows = new ArrayList<Row>();
            for (var kind : HoardLedger.Kind.values())
            {
                var lines = event.lines().stream().filter(line -> line.kind() == kind).toList();
                for (int from = 0; from < lines.size(); from += plateColumns())
                    rows.add(new Row(kind, from == 0, lines.subList(from, Math.min(lines.size(), from + plateColumns()))));
            }
            int height = HEADER_H + rows.size() * PLATE + EVENT_GAP;
            all.add(new Placed(event, y, height, rows));
            y += height;
        }
        placed = all;
        contentHeight = y;
        scroll = Math.clamp(scroll, 0, maxScroll());
        return placed;
    }

    private int maxScroll()
    {
        return Math.max(0, contentHeight - frame.regionHeight());
    }

    /**
     * @return the ask for older events to send, once the reader scrolled near the end of those held
     */
    @Nullable HoardLogPayloads.Ask wanted()
    {
        if (!menu.isLogFetched())
            return menu.askLog(false);
        if (menu.getLogEvents().isEmpty())
            return null;
        placed();
        if (scroll + frame.regionHeight() + ASK_AHEAD < contentHeight)
            return null;
        return menu.askLog(true);
    }

    boolean scrolled(int left, int top, double mouseX, double mouseY, double amount)
    {
        if (!inRegion(left, top, mouseX, mouseY))
            return false;
        placed();
        scroll = Math.clamp(scroll - (int) Math.signum(amount) * SCROLL_STEP, 0, maxScroll());
        return true;
    }

    private boolean inRegion(int left, int top, double mouseX, double mouseY)
    {
        return mouseX >= left + WorksView.REGION_X && mouseX < left + WorksView.REGION_X + frame.regionWidth()
                && mouseY >= top + WorksView.REGION_Y && mouseY < top + WorksView.REGION_Y + frame.regionHeight();
    }

    static int kindColor(HoardLedger.Kind kind)
    {
        return switch (kind)
        {
            case PUT -> FRONTIER_COLOR;
            case TOOK -> ACTIVE_COLOR;
            case CRAFTED -> KNOWN_COLOR;
            case CANCELLED -> LACK_COLOR;
        };
    }

    private static Component kindLabel(HoardLedger.Kind kind)
    {
        return Component.translatable(MODID + ".hoard.log.kind." + kind.name().toLowerCase(Locale.ROOT));
    }

    /**
     * When the event happened, near ones as how long ago, a whole day as its date.
     */
    static Component when(HoardLogPayloads.Event event, long now)
    {
        var zone = ZoneId.systemDefault();
        if (event.day())
            return Component.translatable(MODID + ".hoard.log.day", DAY_FORMAT.format(Instant.ofEpochMilli(event.start()).atZone(zone)));
        long ago = Math.max(0, now - event.start());
        long minutes = ago / HoardLedger.MINUTE;
        if (minutes < 1)
            return Component.translatable(MODID + ".hoard.log.now");
        if (minutes < 60)
            return Component.translatable(MODID + ".hoard.log.minutes", minutes);
        if (minutes < 24 * 60)
            return Component.translatable(MODID + ".hoard.log.hours", minutes / 60);
        return Component.literal(TIME_FORMAT.format(Instant.ofEpochMilli(event.start()).atZone(zone)));
    }

    private Component nameOf(HoardLogPayloads.Event event)
    {
        return event.name().isEmpty() ? Component.translatable(MODID + ".covenant.unknown") : Component.literal(event.name());
    }

    /**
     * @param rim draws the slab's stone over the hole's torn edge, so what scrolls past it goes under the stone
     */
    void extract(GuiGraphicsExtractor graphics, Font font, int left, int top, int mouseX, int mouseY, long gameTime, Runnable rim)
    {
        var events = placed();
        int x0 = left + WorksView.REGION_X;
        int y0 = top + WorksView.REGION_Y;
        int width = frame.regionWidth();
        int height = frame.regionHeight();

        if (events.isEmpty())
        {
            var text = Component.translatable(MODID + (menu.isLogAsked() ? ".hoard.log.loading" : ".hoard.log.empty"));
            var line = font.plainSubstrByWidth(text.getString(), width - 8);
            graphics.text(font, line, x0 + (width - font.width(line)) / 2, y0 + height / 2 - font.lineHeight / 2, MUTED_COLOR, false);
            return;
        }

        graphics.enableScissor(x0, y0, x0 + width, y0 + height);
        int railX = x0 + RAIL_X;
        int railTop = y0 + TOP + HEAD / 2 - scroll;
        int railBottom = menu.isLogMore() ? y0 + height : y0 + events.getLast().y() + HEAD / 2 - scroll;
        graphics.fill(railX, Math.max(y0, railTop), railX + 1, Math.min(y0 + height, railBottom), RAIL_COLOR);

        // A date to set against the server's, which stamps the ledger in real time; it times no animation
        long now = Instant.now().toEpochMilli();
        List<FormattedCharSequence> tooltip = null;
        for (var placed : events)
        {
            int y = y0 + placed.y() - scroll;
            if (y + placed.height() < y0 || y > y0 + height)
                continue;
            var event = placed.event();

            // The member's face, a node on the rail
            graphics.fill(railX - HEAD / 2, y, railX - HEAD / 2 + HEAD, y + HEAD, HEAD_BACK);
            PlayerFaceExtractor.extractRenderState(graphics, faces.computeIfAbsent(event.member(), ResolvableProfile::createUnresolved), railX - HEAD / 2 + 1, y + 1,
                    HEAD - 2);
            var when = when(event, now).getString();
            int whenX = x0 + width - 4 - font.width(when);
            var name = font.plainSubstrByWidth(nameOf(event).getString(), whenX - (x0 + NAME_X) - 4);
            graphics.text(font, name, x0 + NAME_X, y + 1, KNOWN_COLOR, false);
            graphics.text(font, when, whenX, y + 1, MUTED_COLOR, false);

            int rowY = y + HEADER_H;
            for (var row : placed.rows())
            {
                if (row.labelled())
                    graphics.text(font, font.plainSubstrByWidth(kindLabel(row.kind()).getString(), LABEL_W - 2), x0 + NAME_X, rowY + 5, kindColor(row.kind()), false);
                int plateX = x0 + NAME_X + LABEL_W;
                for (var line : row.lines())
                {
                    boolean hovered = mouseX >= plateX && mouseX < plateX + PLATE && mouseY >= rowY && mouseY < rowY + PLATE
                            && mouseY >= y0 && mouseY < y0 + height;
                    extractPlate(graphics, font, line, plateX, rowY, hovered, gameTime);
                    if (hovered)
                        tooltip = tooltipOf(font, line);
                    plateX += PLATE;
                }
                rowY += PLATE;
            }
        }
        rim.run();
        graphics.disableScissor();

        if (maxScroll() > 0)
        {
            int trackX = x0 + width + 2;
            int barH = Math.max(6, height * height / contentHeight);
            int barY = y0 + (height - barH) * scroll / maxScroll();
            graphics.fill(trackX, barY, trackX + 2, barY + barH, SCROLL_COLOR);
        }
        if (tooltip != null)
            graphics.setTooltipForNextFrame(font, tooltip, mouseX, mouseY);
    }

    /**
     * A plate of something the reader has yet to learn: blacked out, its frame barely there, vapour rising off it.
     */
    static void extractVeiled(GuiGraphicsExtractor graphics, int x, int y, boolean hovered, long gameTime)
    {
        graphics.fill(x + 1, y + 1, x + PLATE - 1, y + PLATE - 1, VEILED_BACK);
        graphics.outline(x + 1, y + 1, PLATE - 2, PLATE - 2, hovered ? PLATE_HOVER : VEILED_LINE);
        for (int wisp = 0; wisp < VAPOUR_WISPS; wisp++)
        {
            int phase = (int) ((gameTime + wisp * 11L + x * 7L) % VAPOUR_TICKS);
            int wispX = x + 4 + (wisp * 5 + (phase / 6) % 2) % (PLATE - 8);
            int wispY = y + PLATE - 3 - phase * (PLATE - 6) / VAPOUR_TICKS;
            graphics.fill(wispX, wispY, wispX + 1, wispY + 2, VAPOUR_COLOR);
        }
    }

    private static void extractPlate(GuiGraphicsExtractor graphics, Font font, HoardLogPayloads.Line line, int x, int y, boolean hovered, long gameTime)
    {
        if (line.veiled())
            extractVeiled(graphics, x, y, hovered, gameTime);
        else
        {
            graphics.fill(x + 1, y + 1, x + PLATE - 1, y + PLATE - 1, PLATE_BACK);
            graphics.outline(x + 1, y + 1, PLATE - 2, PLATE - 2, hovered ? PLATE_HOVER : PLATE_LINE);
            if (line.item().isPresent())
                graphics.item(line.item().get().toStack(), x + 1, y + 1);
            else
            {
                // Essence as a gem of its aspect's colour
                int color = line.aspect().filter(EssenceRegistry.ESSENCE_REGISTRY::containsKey)
                        .map(id -> 0xFF000000 | VoidBeamRender.aspectColor(EssenceRegistry.ESSENCE_REGISTRY.getValue(id))).orElse(MUTED_COLOR);
                int gemX = x + (PLATE - GEM) / 2;
                int gemY = y + (PLATE - GEM) / 2;
                graphics.fill(gemX - 1, gemY - 1, gemX + GEM + 1, gemY + GEM + 1, GEM_OUTLINE);
                graphics.fill(gemX, gemY, gemX + GEM, gemY + GEM, color);
            }
        }
        HoardScreen.extractCount(graphics, font, HoardScreen.countText(line.count()), x + PLATE - 1, y + PLATE - 1);
    }

    private static List<FormattedCharSequence> tooltipOf(Font font, HoardLogPayloads.Line line)
    {
        Component what;
        if (line.item().isPresent())
            what = line.item().get().toStack().getHoverName();
        else if (line.aspect().isPresent() && EssenceRegistry.ESSENCE_REGISTRY.containsKey(line.aspect().get()))
            what = EssenceRegistry.ESSENCE_REGISTRY.getValue(line.aspect().get()).named();
        else
            what = Component.translatable(MODID + ".hoard.log.veiled");
        var kind = line.kind().name().toLowerCase(Locale.ROOT);
        return List.of(what.getVisualOrderText(),
                Component.translatable(MODID + ".hoard.log.line." + kind, line.count()).withColor(kindColor(line.kind())).getVisualOrderText());
    }

    /**
     * @return how many events are held, for tests
     */
    int held()
    {
        return menu.getLogEvents().size();
    }

    /**
     * Scrolls to the end of the events held, for tests.
     */
    void scrollToEnd()
    {
        placed();
        scroll = maxScroll();
    }
}
