package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.voxelindustry.voidheart.client.render.conquest.FrontRow;
import net.voxelindustry.voidheart.client.render.conquest.LeanGrip;
import net.voxelindustry.voidheart.client.render.conquest.WarLean;
import net.voxelindustry.voidheart.client.render.conquest.WarWords;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.conquest.war.Account;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import org.joml.Vector2i;
import org.joml.Vector2ic;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight;
import net.voxelindustry.voidheart.common.content.conquest.lens.DominionTable;
import net.voxelindustry.voidheart.common.content.conquest.lens.FrontPayloads.Front;
import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;

/**
 * What lies over a player's view while they lean over a war: its chronicle on a tablet at the right, and the lines of whatever territory they point at.
 * It keeps the world in sight and never stops it.
 */
public class WarLeanScreen extends Screen
{
    /** How long a first press on hauling a world in waits for the second. */
    static final int SURE_TICKS = 80;

    private static final int    MARGIN       = 8;
    private static final int    PAD          = 7;
    private static final int    LINE         = 10;
    private static final int    HEAD_GAP     = 6;
    private static final int    ENTRY_GAP    = 3;
    private static final double PANEL_SHARE  = 0.34;
    private static final int    PANEL_MIN    = 130;
    private static final int    PANEL_MAX    = 220;
    private static final int    SCROLL_STEP  = LINE * 3;
    private static final int    THUMB_MIN    = 8;
    private static final int    MOST_ENTRIES = 200;
    private static final int    HOVERED_FILL = 0x30D6C9F5;
    private static final double ARROW_STEP   = 0.2;
    /** Its name and whose it is, the rest being told in the tablet. */
    private static final int    SAID_AT_POINTER = 2;
    private static final double PLACE_SHARE  = 0.66;
    private static final int    PLACE_BACK   = 0xFF0B0810;
    private static final int    COMPASS      = 10;
    private static final String[] SIDES      = { "south", "west", "north", "east" };
    private static final int    NORTH        = 2;
    /** Over the line at the foot of the screen. */
    private static final int    PLATES_UP    = 22;
    private static final int    TOLD_OVER    = 7;
    private static final int    HAUL_W       = 96;
    private static final int    HAUL_H       = 16;
    private static final int    DRIFT_W      = 72;
    private static final int    DRIFT_H      = 16;
    /** Under a war's globe, its name and the mark over that of the one shown. */
    private static final int    NAME_GAP     = 5;
    private static final int    NAME_LINES   = 2;
    private static final int    NAME_BACK    = 0xA00B0810;
    private static final int    MARK_W       = 20;
    /** How far the pointer may slip while a land is clicked, in GUI units, before it drags it. */
    private static final double CLICK_SLIP   = 3;

    private static boolean      moved;

    private final WarLean       lean;
    private final List<Row>     rows  = new ArrayList<>();
    private Bounds              panel = new Bounds(0, 0, 0, 0);
    private List<FormattedCharSequence> heading = List.of();
    private List<FormattedCharSequence> faring  = List.of();
    private List<FormattedCharSequence> hauling = List.of();
    private Optional<HaulSight> haulTold = Optional.empty();
    private ResearchButton      haul;
    private ResearchButton      drift;
    private FrontRow            row    = FrontRow.NONE;
    /** The war whose globe is pointed at. */
    private long                front  = DominionTable.DRIFT;
    /** Ticks left to press it again. */
    private int                 sure;
    private int                 told  = -1;
    private int                 toldAt = -1;
    private int                 rowsHeight;
    private int                 scroll;
    private RitePlates          plates = new RitePlates(0, 0);
    private @Nullable LeanGrip  grip;
    private double              gripX;
    private double              gripY;
    private boolean             dragged;
    private int                 pointed = WorldPlan.OUTSIDE;

    /** One line of the chronicle, with the gap over it and the territory it tells of, if any. */
    private record Row(FormattedCharSequence text, int color, int gap, int territory)
    {
    }

    public WarLeanScreen(WarLean lean)
    {
        super(Component.translatable("voidheart.conquest.title"));
        this.lean = lean;
    }

    public boolean over(WarLean lean)
    {
        return this.lean == lean;
    }

    @Override
    protected void init()
    {
        int wide = Math.clamp((int) (width * PANEL_SHARE), PANEL_MIN, PANEL_MAX);
        panel = new Bounds(width - wide - MARGIN, MARGIN, wide, height - MARGIN * 2);
        plates = new RitePlates(panel.x() / 2, height - PLATES_UP);
        haul = addRenderableWidget(new ResearchButton((panel.x() - HAUL_W) / 2, height - PLATES_UP - HAUL_H, HAUL_W, HAUL_H, true, pressed -> pressHaul()));
        showHaul();
        drift = addRenderableWidget(new ResearchButton(0, FrontRow.DOWN - DRIFT_H / 2, DRIFT_W, DRIFT_H, true, pressed -> lean.turnTo(DominionTable.DRIFT)));
        drift.setMessage(Component.translatable("voidheart.conquest.fronts.drift"));
        showFronts();
        lookOver();
    }

    /** Takes the view over the land shown from its start. */
    private void lookOver()
    {
        told = -1;
        scroll = 0;
        grip = null;
        lean.fit((double) (width - panel.x()) / width);
    }

    private void showFronts()
    {
        row = FrontRow.of(lean.fronts().stream().map(Front::war).toList(), lean.drifts(), panel.x() / 2, width, height);
        lean.hang(row, front);
        drift.visible = lean.over() && row.drift();
        drift.setX(row.driftAcross() - DRIFT_W / 2);
    }

    private void pressHaul()
    {
        if (sure > 0)
            lean.callHaul();
        sure = sure > 0 ? 0 : SURE_TICKS;
        showHaul();
    }

    private void showHaul()
    {
        var stage = lean.haul().map(HaulSight::stage).orElse(null);
        haul.active = stage == HaulSight.Stage.READY;
        haul.visible = lean.over() && lean.allied() && (haul.active || stage == HaulSight.Stage.ASKS);
        haul.setMessage(Component.translatable(sure > 0 && haul.active ? "voidheart.conquest.haul.sure" : "voidheart.conquest.haul"));
    }

    @Override
    public void tick()
    {
        sure = Math.max(0, sure - 1);
        if (lean.turned())
        {
            sure = 0;
            lean.take(null);
            lookOver();
        }
        showHaul();
        showFronts();
    }

    private double acrossOf(double x)
    {
        return x * 2 / width - 1;
    }

    private double upOf(double y)
    {
        return 1 - y * 2 / height;
    }

    private void tell(WarSight sight, WorldPlan plan)
    {
        var chronicle = lean.chronicle();
        if (told == chronicle.heard() && toldAt == sight.second() && haulTold.equals(lean.haul()))
            return;
        told = chronicle.heard();
        toldAt = sight.second();
        haulTold = lean.haul();
        int inner = panel.width() - PAD * 2;
        heading = font.split(WarWords.name(sight.spec()), inner);
        var fares = WarWords.world(sight);
        faring = font.split(ResearchScreen.marked(fares.text(), fares.tone().color), inner);
        hauling = haulTold.map(WarWords::haul).map(line -> font.split(ResearchScreen.marked(line.text(), line.tone().color), inner)).orElse(List.of());

        int before = rowsHeight;
        rows.clear();
        rowsHeight = 0;
        sight.account().filter(account -> !account.empty()).ifPresent(account -> tell(account, plan, inner));
        String age = "";
        for (var entry : chronicle.entries().subList(0, Math.min(MOST_ENTRIES, chronicle.entries().size())))
        {
            var report = entry.report();
            var when = WarWords.ago(sight.second() - report.second());
            boolean headed = !when.getString().equals(age);
            if (headed)
                add(when, ResearchScreen.MUTED_COLOR, rows.isEmpty() ? 0 : HEAD_GAP, WorldPlan.OUTSIDE, inner);
            age = when.getString();
            add(WarWords.report(plan, sight.names(), entry), WarWords.tone(report.kind()).color, ENTRY_GAP,
                    WarWords.placed(report.kind()) ? report.territory() : WorldPlan.OUTSIDE, inner);
        }
        // Whoever reads further down keeps their line as more is told over it
        scroll = Math.clamp(scroll > 0 ? scroll + rowsHeight - before : 0, 0, mostScroll());
    }

    /** What a war that is over comes down to, over all that happened in it. */
    private void tell(Account account, WorldPlan plan, int inner)
    {
        add(Component.translatable("voidheart.conquest.account"), ResearchScreen.MUTED_COLOR, 0, WorldPlan.OUTSIDE, inner);
        for (var line : WarWords.account(plan, account))
            add(line.text(), line.tone().color, ENTRY_GAP, line.territory(), inner);
    }

    private void add(Component text, int color, int gap, int territory, int inner)
    {
        for (var line : font.split(ResearchScreen.marked(text, color), inner))
        {
            rows.add(new Row(line, color, gap, territory));
            rowsHeight += gap + LINE;
            gap = 0;
        }
    }

    private Bounds list()
    {
        int top = panel.y() + PAD + (heading.size() + faring.size() + hauling.size()) * LINE + PAD;
        return new Bounds(panel.x() + PAD, top, panel.width() - PAD * 2, panel.y() + panel.height() - PAD - top);
    }

    private int mostScroll()
    {
        return Math.max(0, rowsHeight - list().height());
    }

    /** The territory told of in the line under the pointer. */
    private int toldUnder(double x, double y)
    {
        var list = list();
        if (!list.contains(x, y))
            return WorldPlan.OUTSIDE;
        double at = y - list.y() + scroll;
        for (var row : rows)
        {
            at -= row.gap;
            if (at >= -row.gap && at < LINE)
                return row.territory;
            at -= LINE;
        }
        return WorldPlan.OUTSIDE;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial)
    {
        var sight = lean.sight();
        var plan = lean.plan();
        if (!lean.over())
            return;
        front = grip == null ? row.at(mouseX, mouseY, NAME_LINES * LINE, DominionTable.DRIFT) : DominionTable.DRIFT;
        extractFronts(graphics, mouseX, mouseY);
        if (sight == null || plan == null)
        {
            ResearchScreen.tablet(graphics, panel);
            return;
        }
        tell(sight, plan);
        extractCompass(graphics);
        var kept = lean.kept();
        if (lean.hand() != null && !ready(lean.hand()))
            lean.take(null);
        var plate = kept.isEmpty() || grip != null ? null : plates.at(mouseX, mouseY);
        boolean reading = panel.contains(mouseX, mouseY), calling = haul.visible && haul.isHovered();
        boolean turning = front != DominionTable.DRIFT || drift.visible && drift.isHovered();
        pointed = plate != null || calling || turning || grip != null && dragged ? WorldPlan.OUTSIDE : reading ? toldUnder(mouseX, mouseY) : lean.territory(acrossOf(mouseX), upOf(mouseY));
        lean.light(pointed);
        extractChronicle(graphics, sight);
        if (!kept.isEmpty())
            plates.extract(graphics, font, kept, lean.hand(), plate);
        if (plate != null)
        {
            var over = plates.plate(plate);
            var told = ResearchScreen.wrapped(font, WarWords.rite(plate, kept.get(plate.ordinal())).stream().map(WarLeanScreen::said).toList());
            // Over the plates rather than on them
            graphics.setTooltipForNextFrame(font, told, Optional.empty(), (screenWidth, screenHeight, x, y, wide, high) ->
                    new Vector2i(Math.max(MARGIN, over.x() + (over.width() - wide) / 2), over.y() - high - TOLD_OVER), mouseX, mouseY, false, null);
        }
        if (calling)
            extractHaulTold(graphics, mouseX, mouseY);
        if (!reading && pointed != WorldPlan.OUTSIDE)
        {
            var lines = WarWords.territory(plan, sight, lean.chronicle(), pointed);
            var atPointer = new ArrayList<>(lines.subList(0, SAID_AT_POINTER));
            if (lean.hand() != null)
                atPointer.add(WarWords.taking(lean.hand(), lean.taking(pointed)));
            var said = ResearchScreen.wrapped(font, atPointer.stream().map(WarLeanScreen::said).toList());
            graphics.setTooltipForNextFrame(font, said, Optional.empty(), this::offTablet, mouseX, mouseY, false, null);
            extractPlace(graphics, lines);
        }
        if (!moved)
            ResearchScreen.whisper(graphics, font, Component.translatable("voidheart.conquest.lean.hint"), ResearchScreen.MUTED_COLOR, panel.x() / 2, height);
    }

    /** Places a tooltip clear of the tablet, which it would lie over. */
    private Vector2ic offTablet(int screenWidth, int screenHeight, int x, int y, int wide, int high)
    {
        return DefaultTooltipPositioner.INSTANCE.positionTooltip(panel.x(), screenHeight, x, y, wide, high);
    }

    /** The name under each war's globe, the one shown marked and one whose landing is stormed in rose. */
    private void extractFronts(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        if (row.wars().isEmpty())
            return;
        for (var other : lean.fronts())
        {
            if (!row.wars().contains(other.war()))
                continue;
            int across = row.across(other.war()), y = FrontRow.DOWN + FrontRow.RADIUS + NAME_GAP;
            boolean shown = other.war() == lean.shown();
            if (shown)
                graphics.fill(across - MARK_W / 2, y - 2, across + MARK_W / 2, y - 1, ResearchScreen.KNOWN_COLOR);
            int color = other.storm() != Storm.NONE ? ResearchScreen.LACK_COLOR : shown ? ResearchScreen.KNOWN_COLOR
                    : other.war() == front ? ResearchScreen.TEXT_COLOR : ResearchScreen.MUTED_COLOR;
            var lines = font.split(WarWords.land(other.spec()), row.apart() - MARGIN);
            int half = lines.stream().mapToInt(font::width).max().orElse(0) / 2 + NAME_GAP;
            graphics.fill(across - half, y - 1, across + half, y + lines.size() * LINE - 1, NAME_BACK);
            for (var line : lines)
            {
                graphics.centeredText(font, line, across, y, color);
                y += LINE;
            }
            if (other.war() != front)
                continue;
            // Under its name, or it would lie over the other globes
            int under = FrontRow.DOWN + FrontRow.RADIUS + NAME_GAP + NAME_LINES * LINE + TOLD_OVER;
            graphics.setTooltipForNextFrame(font, ResearchScreen.wrapped(font, WarWords.front(other, shown, lean.allied()).stream().map(WarLeanScreen::said).toList()),
                    Optional.empty(), (screenWidth, screenHeight, x, top, wide, high) ->
                            new Vector2i(Math.max(MARGIN, Math.min(across - wide / 2, panel.x() - MARGIN - wide)), under), mouseX, mouseY, false, null);
        }
    }

    private void extractHaulTold(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable("voidheart.conquest.haul.desc").withColor(ResearchScreen.MUTED_COLOR));
        lean.haul().filter(sight -> sight.stage() == HaulSight.Stage.ASKS).ifPresent(sight ->
        {
            lines.add(said(WarWords.haul(sight)));
            lines.add(Component.translatable("voidheart.line.amount", sight.held(), sight.asks()).withColor(0xFF000000 | EssenceRegistry.CONTRAVOID.textColour()));
        });
        graphics.setTooltipForNextFrame(font, ResearchScreen.wrapped(font, lines), Optional.empty(), (screenWidth, screenHeight, x, y, wide, high) ->
                new Vector2i(Math.max(MARGIN, haul.getX() + (haul.getWidth() - wide) / 2), haul.getY() - high - TOLD_OVER), mouseX, mouseY, false, null);
    }

    private static Component said(WarWords.Line line)
    {
        return ResearchScreen.marked(line.text(), line.tone().color).copy().withColor(line.tone().color);
    }

    private boolean ready(Aid aid)
    {
        var kept = lean.kept();
        return !kept.isEmpty() && kept.get(aid.ordinal()) >= aid.price;
    }

    /** Takes a rite in hand, or puts it down again. */
    private void pick(Aid aid)
    {
        if (!ready(aid))
            return;
        lean.take(lean.hand() == aid ? null : aid);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, lean.hand() == null ? 0.8F : 1));
    }

    /** Which way the land lies, as the chronicle tells where things happened by it. */
    private void extractCompass(GuiGraphicsExtractor graphics)
    {
        int x = MARGIN + COMPASS + LINE / 2;
        int y = MARGIN + COMPASS + LINE / 2;
        graphics.fill(x, y - COMPASS / 2, x + 1, y + COMPASS / 2 + 1, ResearchScreen.RULE_COLOR);
        graphics.fill(x - COMPASS / 2, y, x + COMPASS / 2 + 1, y + 1, ResearchScreen.RULE_COLOR);
        for (int turn = 0; turn < SIDES.length; turn++)
        {
            int side = (lean.facing() + turn) % SIDES.length;
            int across = turn == 1 ? COMPASS : turn == 3 ? -COMPASS : 0;
            int down = turn == 0 ? -COMPASS : turn == 2 ? COMPASS : 0;
            graphics.centeredText(font, Component.translatable("voidheart.conquest.side." + SIDES[side]), x + across + 1, y + down - font.lineHeight / 2 + 1,
                    side == NORTH ? ResearchScreen.TEXT_COLOR : ResearchScreen.MUTED_COLOR);
        }
    }

    /** All there is to tell of the territory pointed at, over the foot of the chronicle rather than over the land. */
    private void extractPlace(GuiGraphicsExtractor graphics, List<WarWords.Line> lines)
    {
        int inner = panel.width() - PAD * 2;
        int most = (int) (panel.height() * PLACE_SHARE) / LINE;
        var told = new ArrayList<Row>();
        for (var line : lines)
        {
            var split = font.split(ResearchScreen.marked(line.text(), line.tone().color), inner);
            if (told.size() + split.size() > most)
                break;
            split.forEach(text -> told.add(new Row(text, line.tone().color, 0, WorldPlan.OUTSIDE)));
        }
        int high = told.size() * LINE + PAD * 2;
        var place = new Bounds(panel.x(), panel.y() + panel.height() - high, panel.width(), high);
        graphics.fill(place.x(), place.y(), place.x() + place.width(), place.y() + place.height(), PLACE_BACK);
        ResearchScreen.tablet(graphics, place);
        for (int row = 0; row < told.size(); row++)
            graphics.text(font, told.get(row).text, place.x() + PAD, place.y() + PAD + row * LINE, told.get(row).color);
    }

    private void extractChronicle(GuiGraphicsExtractor graphics, WarSight sight)
    {
        ResearchScreen.tablet(graphics, panel);
        int x = panel.x() + PAD;
        int y = panel.y() + PAD;
        for (var line : heading)
        {
            graphics.text(font, line, x, y, ResearchScreen.KNOWN_COLOR);
            y += LINE;
        }
        for (var line : faring)
        {
            graphics.text(font, line, x, y, WarWords.world(sight).tone().color);
            y += LINE;
        }
        for (var line : hauling)
        {
            graphics.text(font, line, x, y, WarWords.haul(haulTold.orElseThrow()).tone().color);
            y += LINE;
        }
        var list = list();
        graphics.fill(x, list.y() - PAD / 2 - 1, x + list.width(), list.y() - PAD / 2, ResearchScreen.RULE_COLOR);
        if (rows.isEmpty())
            graphics.text(font, Component.translatable("voidheart.conquest.quiet"), x, list.y(), ResearchScreen.MUTED_COLOR);

        int bottom = list.y() + list.height();
        graphics.enableScissor(panel.x() + 1, list.y(), panel.x() + panel.width() - 1, bottom);
        y = list.y() - scroll;
        for (var row : rows)
        {
            y += row.gap;
            if (y + LINE > list.y() && y < bottom)
            {
                if (row.territory != WorldPlan.OUTSIDE && row.territory == pointed)
                    graphics.fill(x - 3, y - 1, x + list.width() + 3, y + LINE - 1, HOVERED_FILL);
                graphics.text(font, row.text, x, y, row.color);
            }
            y += LINE;
        }
        graphics.disableScissor();
        if (mostScroll() > 0)
        {
            int bar = panel.x() + panel.width() - PAD / 2 - 1;
            int thumb = Math.max(THUMB_MIN, list.height() * list.height() / rowsHeight);
            int at = list.y() + (list.height() - thumb) * scroll / mostScroll();
            graphics.fill(bar, list.y(), bar + ResearchScreen.SCROLL_BAR_W, bottom, ResearchScreen.BAR_BACK_COLOR);
            graphics.fill(bar, at, bar + ResearchScreen.SCROLL_BAR_W, at + thumb, ResearchScreen.MUTED_COLOR);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT || minecraft.options.keyUse.matchesMouse(event))
        {
            leaveOrPutDown();
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT || !lean.over())
            return false;
        if (haul.isMouseOver(event.x(), event.y()) || drift.isMouseOver(event.x(), event.y()))
            return super.mouseClicked(event, doubleClick);
        long turned = row.at(event.x(), event.y(), NAME_LINES * LINE, DominionTable.DRIFT);
        if (turned != DominionTable.DRIFT)
        {
            lean.turnTo(turned);
            return true;
        }
        var plate = lean.kept().isEmpty() ? null : plates.at(event.x(), event.y());
        if (plate != null)
            pick(plate);
        else if (!panel.contains(event.x(), event.y()))
        {
            grip = lean.grip(acrossOf(event.x()), upOf(event.y()));
            gripX = event.x();
            gripY = event.y();
            dragged = false;
        }
        else
        {
            int territory = toldUnder(event.x(), event.y());
            if (territory != WorldPlan.OUTSIDE)
                lean.lookAt(territory);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double byX, double byY)
    {
        if (grip == null)
            return false;
        dragged |= Math.hypot(event.x() - gripX, event.y() - gripY) > CLICK_SLIP;
        if (!dragged)
            return true;
        grip.drag(acrossOf(event.x()), upOf(event.y()));
        moved = true;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        boolean clicked = grip != null && !dragged;
        grip = null;
        var hand = lean.hand();
        if (clicked && hand != null)
        {
            int territory = lean.territory(acrossOf(event.x()), upOf(event.y()));
            if (lean.taking(territory) == Aid.Taking.TAKES)
            {
                lean.cast(hand, territory);
                lean.take(null);
            }
        }
        return true;
    }

    private void leaveOrPutDown()
    {
        if (lean.hand() == null)
            onClose();
        else
            pick(lean.hand());
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY)
    {
        if (!lean.over())
            return false;
        if (panel.contains(x, y))
            scroll = Math.clamp(scroll - (int) Math.round(scrollY * SCROLL_STEP), 0, mostScroll());
        else
        {
            lean.closer(scrollY, acrossOf(x), upOf(y));
            moved = true;
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        int across = event.isRight() ? 1 : event.isLeft() ? -1 : 0;
        int up = event.isUp() ? 1 : event.isDown() ? -1 : 0;
        if (across != 0 || up != 0)
        {
            if (lean.over())
                lean.grip(across * ARROW_STEP, up * ARROW_STEP).drag(0, 0);
            return true;
        }
        int plate = event.key() - InputConstants.KEY_1;
        if (plate >= 0 && plate < Aid.values().length && lean.over())
        {
            pick(Aid.values()[plate]);
            return true;
        }
        if (event.isEscape() || minecraft.options.keyInventory.matches(event) || minecraft.options.keyUse.matches(event))
        {
            leaveOrPutDown();
            return true;
        }
        return super.keyPressed(event);
    }

    /** What the pointer is on, for game tests, as what follows. */
    public int pointed()
    {
        return pointed;
    }

    public WarLean lean()
    {
        return lean;
    }

    /** The middle of a rite's plate, in GUI units. */
    public int[] plate(Aid aid)
    {
        var plate = plates.plate(aid);
        return new int[] { plate.x() + plate.width() / 2, plate.y() + plate.height() / 2 };
    }

    /** The middle of the plate that calls a world in, in GUI units, or null while it isn't to be pressed. */
    public int @Nullable [] haulPlate()
    {
        return haul.visible && haul.active ? new int[] { haul.getX() + HAUL_W / 2, haul.getY() + HAUL_H / 2 } : null;
    }

    /** Where in the chronicle the first line telling of a place is, in GUI units. */
    public int[] firstPlaced()
    {
        int y = list().y() - scroll;
        for (var row : rows)
        {
            y += row.gap;
            if (row.territory != WorldPlan.OUTSIDE)
                return new int[] { list().x() + PAD, y + LINE / 2 };
            y += LINE;
        }
        throw new IllegalStateException("No line tells of a place");
    }

    /** Where a war's globe stands, in GUI units, or null while none is hung for it. */
    public int @Nullable [] globe(long war)
    {
        return row.wars().contains(war) ? new int[] { row.across(war), FrontRow.DOWN } : null;
    }

    /** The middle of the plate that turns the table to the worlds adrift, in GUI units, or null while it can't be. */
    public int @Nullable [] driftPlate()
    {
        return drift.visible ? new int[] { drift.getX() + DRIFT_W / 2, FrontRow.DOWN } : null;
    }

    public int scrolled()
    {
        return scroll;
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    /** The view over the table is still the game's, so subtitles go on being told. */
    @Override
    public boolean isInGameUi()
    {
        return true;
    }
}
