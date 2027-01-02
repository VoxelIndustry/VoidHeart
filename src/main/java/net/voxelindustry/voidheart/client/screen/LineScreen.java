package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.MakingIngredients;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineBalance;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineMenu;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineSight;
import net.voxelindustry.voidheart.common.content.conquest.factory.SoldierScoreItem;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationStock;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.ACTIVE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.FRONTIER_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.KNOWN_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.LACK_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.MUTED_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.RULE_COLOR;
import static net.voxelindustry.voidheart.client.screen.ResearchScreen.TEXT_COLOR;

/**
 * A line of stations in one screen: the scores its drum plays with the body of the one pointed at, the whole line as a row of plates under a rail its bodies
 * hang from, and what the station chosen holds and lacks. Per frame: one blit for the baked slab, a plate a slot, some ten plates of stations and one body.
 */
public class LineScreen extends AbstractContainerScreen<LineMenu>
{
    private static final int PANEL_W = 248, PANEL_H = 236, PAD = 10, TITLE_Y = 7;
    private static final int MOUTH_X = 6, MOUTH_Y = 55, MOUTH_W = 236, MOUTH_H = 84, TEAR = 3;
    private static final int TOLD_X = 80, TOLD_Y = 19, TOLD_W = 118, LINE_H = 11;
    private static final int BODY_X = 202, BODY_Y = 7, BODY_W = 36, BODY_H = 46;

    private static final int RAIL_Y = 59, MARK_W = 4, MARK_H = 6, HOOKS_H = 2;
    private static final int PLATE = 20, PLATE_Y = 67, STRIP_X = 14, STRIP_W = 220, MOST_PLATES = 9, NEAREST = 25, FARTHEST = 38;

    private static final int NAME_Y = 91, WHISPER_Y = 142;
    private static final int GAUGE_H = 3, GAUGE_STEP = 9, WORDED_STEP = 14, WORDED_W = 90, GAUGES_RIGHT = 234, MOST_GAUGES = 4;

    private static final int SLOT_BACK    = 0xF40B0810;
    private static final int CELL_LINE    = 0xFF2A2038;
    private static final int TRACK_COLOR  = 0xFF08050C;
    private static final int VEIL         = 0x900B0810;
    private static final int ENERGY_COLOR = 0xFFB08CF5;
    private static final int MOUTH_RGB    = 0x4A2A6E;
    private static final int OUTLINE      = 0xFF040208;
    private static final int HOOKS_COLOR = 0xFF8A8098, PRESSED_COLOR = 0xFFD8CBB4, BLED_COLOR = 0xFFB8383C;

    private static final Identifier PANEL = Identifier.fromNamespaceAndPath(MODID, "dynamic/conquest_line_panel");

    private final Map<AbominationDesign, Abomination> bodies = new HashMap<>();
    private final List<StopPlate>                     plates = new ArrayList<>();
    /** How many plates of a long line lie off its left. */
    private       int                                 scrolled;

    /** A gauge of what the station chosen holds: its colour, how much of how much, and what it is. */
    private record Gauge(Component name, int color, long held, long most)
    {
    }

    public LineScreen(LineMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title, PANEL_W, PANEL_H);
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(LineSight.TYPE, (sight, context) ->
        {
            if (context.player().containerMenu instanceof LineMenu menu)
                menu.see(sight);
        });
    }

    @Override
    protected void init()
    {
        super.init();
        bakePanel();
        plates.clear();
        for (int place = 0; place < MOST_PLATES; place++)
            plates.add(addRenderableWidget(new StopPlate(place)));
        layPlates();
    }

    @Override
    public void removed()
    {
        minecraft.getTextureManager().release(PANEL);
        super.removed();
    }

    private void bakePanel()
    {
        var stone = ResearchVoid.readStone(minecraft);
        var image = new NativeImage(PANEL_W, PANEL_H, false);
        long seed = minecraft.player == null ? 0 : minecraft.player.getUUID().getLeastSignificantBits() ^ 0x11E;
        var lights = List.of(new ResearchVoid.Light(MOUTH_X + MOUTH_W / 2D, RAIL_Y, MOUTH_W * 0.5, 0.8, MOUTH_RGB));
        for (int y = 0; y < PANEL_H; y++)
            for (int x = 0; x < PANEL_W; x++)
            {
                int hole = ResearchVoid.tornHoleDepth(x, y, MOUTH_X, MOUTH_Y, MOUTH_W, MOUTH_H, TEAR, seed);
                int rim = Math.min(Math.min(x, y), Math.min(PANEL_W - 1 - x, PANEL_H - 1 - y));
                image.setPixel(x, y, hole >= 0 ? ResearchVoid.voidAt(x, y, hole, 0, lights, seed)
                        : rim == 0 ? OUTLINE : ResearchVoid.stoneAt(stone, x, y, Math.min(-hole, rim), seed));
            }
        if (stone != null)
            stone.close();
        ResearchVoid.upload(minecraft, PANEL, image);
    }

    // The strip -------------------------------------------------------------------------------------------------------

    private List<LineSight.Stop> stops()
    {
        return menu.sight().stops();
    }

    private LineSight.@Nullable Stop chosen()
    {
        return stops().isEmpty() ? null : stops().get(Math.clamp(menu.chosen(), 0, stops().size() - 1));
    }

    private int apart()
    {
        int shown = Math.min(MOST_PLATES, stops().size());
        return shown < 2 ? 0 : Math.clamp((STRIP_W - PLATE) / (shown - 1), NEAREST, FARTHEST);
    }

    /** Where a stop's plate starts, whether it is in sight or not. */
    private int plateX(int stop)
    {
        int shown = Math.min(MOST_PLATES, stops().size());
        return leftPos + STRIP_X + (STRIP_W - PLATE - apart() * Math.max(0, shown - 1)) / 2 + (stop - scrolled) * apart();
    }

    private void layPlates()
    {
        scrolled = Math.clamp(scrolled, 0, Math.max(0, stops().size() - MOST_PLATES));
        for (var plate : plates)
        {
            int stop = plate.place + scrolled;
            plate.visible = stop < stops().size();
            if (plate.visible)
            {
                plate.setPosition(plateX(stop), topPos + PLATE_Y);
                plate.setMessage(FactoryContent.block(stops().get(stop).station()).getName());
            }
        }
    }

    @Override
    protected void containerTick()
    {
        super.containerTick();
        layPlates();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (stops().size() <= MOST_PLATES || mouseY < topPos + RAIL_Y || mouseY >= topPos + PLATE_Y + PLATE)
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        scrolled -= (int) Math.signum(scrollY);
        layPlates();
        return true;
    }

    private void choose(int place)
    {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, place + scrolled);
    }

    /** Bodies hang from the rail between the plates as far along as they are between the stations. */
    private void extractStrip(GuiGraphicsExtractor graphics)
    {
        int shown = Math.min(MOST_PLATES, stops().size());
        if (!menu.sight().onLine() || shown == 0)
            return;
        int left = plateX(scrolled), right = plateX(scrolled + shown - 1) + PLATE;
        int y = topPos + RAIL_Y;
        graphics.fill(left, y, right, y + 1, RULE_COLOR);
        graphics.fill(left, y + 1, right, y + 2, TRACK_COLOR);
        for (var body : menu.sight().bodies())
        {
            int x = markX(body.cell());
            if (x < left || x + MARK_W > right)
                continue;
            int height = body.stage() == HungBody.Stage.HOOKS ? HOOKS_H : MARK_H;
            graphics.fill(x - 1, y + 1, x + MARK_W + 1, y + 3 + height, OUTLINE);
            graphics.fill(x, y + 2, x + MARK_W, y + 2 + height,
                    switch (body.stage())
                    {
                        case HOOKS -> HOOKS_COLOR;
                        case PRESSED -> PRESSED_COLOR;
                        case BLED -> BLED_COLOR;
                    });
        }
    }

    private int markX(int cell)
    {
        int middle = (PLATE - MARK_W) / 2;
        for (int stop = 0; stop < stops().size() - 1; stop++)
        {
            int from = stops().get(stop).cell(), to = stops().get(stop + 1).cell();
            if (cell <= to)
                return plateX(stop) + middle + Math.round(apart() * (cell - from) / (float) Math.max(1, to - from));
        }
        return plateX(stops().size() - 1) + middle;
    }

    // Scores ----------------------------------------------------------------------------------------------------------

    /** The score pointed at, or else the first laid in the drum. */
    private int shownScore()
    {
        var scores = menu.scores();
        if (hoveredSlot != null && hoveredSlot.index < scores.size() && hoveredSlot.hasItem())
            return hoveredSlot.index;
        for (int slot = 0; slot < scores.size(); slot++)
            if (!scores.get(slot).isEmpty())
                return slot;
        return -1;
    }

    private Component troubleOf(int score)
    {
        var troubles = menu.sight().troubles();
        return score >= 0 && score < troubles.size() ? troubles.get(score) : CommonComponents.EMPTY;
    }

    private static boolean told(Component line)
    {
        return !line.getString().isEmpty();
    }

    private void extractScore(GuiGraphicsExtractor graphics, int mouseX, int mouseY)
    {
        int score = shownScore();
        if (score < 0)
        {
            var hint = Component.translatable(MODID + (menu.sight().onLine() ? ".line.no_score" : ".line.alone"));
            int y = topPos + TOLD_Y;
            for (var line : font.split(hint, menu.sight().onLine() ? TOLD_W : PANEL_W - TOLD_X - PAD))
            {
                graphics.text(font, line, leftPos + TOLD_X, y, MUTED_COLOR, false);
                y += LINE_H;
            }
            return;
        }
        var stack = menu.scores().get(score);
        var design = SoldierScoreItem.written(stack);
        if (design == null)
            return;
        var trouble = troubleOf(score);
        write(graphics, stack.getHoverName(), TOLD_Y, TEXT_COLOR);
        if (told(trouble))
            writeTrouble(graphics, trouble);
        else
        {
            write(graphics, SoldierScoreItem.kind(design), TOLD_Y + LINE_H, MUTED_COLOR);
            write(graphics, Component.translatable(MODID + ".line.sound"), TOLD_Y + 2 * LINE_H, FRONTIER_COLOR);
        }
        var body = bodyOf(design);
        if (body == null)
            return;
        int scale = switch (design.size())
        {
            case SMALL -> design.biped() ? 24 : 28;
            case MEDIUM -> design.biped() ? 16 : 19;
            case LARGE -> design.biped() ? 10 : 11;
        };
        InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, leftPos + BODY_X, topPos + BODY_Y, leftPos + BODY_X + BODY_W, topPos + BODY_Y + BODY_H, scale, 0.0625F,
                mouseX, mouseY, body);
    }

    private void write(GuiGraphicsExtractor graphics, Component line, int y, int color)
    {
        graphics.text(font, cut(line, TOLD_W), leftPos + TOLD_X, topPos + y, color, false);
    }

    /** Over the two lines under its name, its kind being told by its tooltip anyway. */
    private void writeTrouble(GuiGraphicsExtractor graphics, Component trouble)
    {
        var lines = font.split(trouble, TOLD_W);
        for (int line = 0; line < Math.min(2, lines.size()); line++)
            graphics.text(font, lines.get(line), leftPos + TOLD_X, topPos + TOLD_Y + (line + 1) * LINE_H, LACK_COLOR, false);
    }

    private String cut(Component line, int width)
    {
        var whole = line.getString();
        return font.width(whole) <= width ? whole : font.plainSubstrByWidth(whole, width - font.width(CommonComponents.ELLIPSIS)) + CommonComponents.ELLIPSIS.getString();
    }

    private @Nullable Abomination bodyOf(AbominationDesign design)
    {
        return bodies.computeIfAbsent(design, wanted ->
        {
            var body = minecraft.level == null ? null : Abomination.typeOf(wanted.size()).create(minecraft.level, EntitySpawnReason.LOAD);
            if (body == null)
                return null;
            // Its render state reads an id, which only joining a world would give it
            body.setId(-0x11E0 - bodies.size());
            body.form(wanted, null);
            return body;
        });
    }

    // The station chosen ----------------------------------------------------------------------------------------------

    private List<Gauge> gauges()
    {
        var stop = chosen();
        var gauges = new ArrayList<Gauge>();
        if (stop == null)
            return gauges;
        designs().stream().map(design -> StationStock.essence(stop.station(), design)).filter(Objects::nonNull).distinct()
                .forEach(type -> gauges.add(new Gauge(Component.translatable(type.translationKey()), 0xFF000000 | type.textColour(), stop.essence().getOrDefault(type, 0), LineBalance.TANK)));
        if (stop.room() > 0)
            gauges.add(new Gauge(Component.translatable(MODID + ".line.void_energy"), ENERGY_COLOR, stop.charge(), stop.room()));
        return gauges.subList(0, Math.min(MOST_GAUGES, gauges.size()));
    }

    private List<AbominationDesign> designs()
    {
        return menu.scores().stream().map(SoldierScoreItem::written).filter(Objects::nonNull).toList();
    }

    private int gaugesX()
    {
        int slots = menu.station() == null || menu.station() == Station.DRUM ? 0 : Math.min(LineMenu.STOCK_ROW, StationStock.slots(menu.station()));
        return LineMenu.STOCK_X + slots * LineMenu.SLOT + (slots == 0 ? 0 : slots == LineMenu.STOCK_ROW ? 6 : 14);
    }

    private boolean worded()
    {
        return GAUGES_RIGHT - gaugesX() >= WORDED_W;
    }

    private void extractGauges(GuiGraphicsExtractor graphics)
    {
        int x0 = leftPos + gaugesX(), x1 = leftPos + GAUGES_RIGHT;
        int y = topPos + LineMenu.STOCK_Y;
        for (var gauge : gauges())
        {
            if (worded())
            {
                var amount = Component.translatable(MODID + ".line.amount", gauge.held(), gauge.most());
                graphics.text(font, gauge.name(), x0, y, gauge.color(), false);
                graphics.text(font, amount, x1 - font.width(amount), y, MUTED_COLOR, false);
                y += font.lineHeight;
            }
            graphics.fill(x0, y, x1, y + GAUGE_H, TRACK_COLOR);
            graphics.fill(x0, y, x0 + (int) Math.ceil((x1 - x0) * Math.clamp(gauge.held() / (double) gauge.most(), 0, 1)), y + GAUGE_H, gauge.color());
            y += worded() ? WORDED_STEP - font.lineHeight + GAUGE_H : GAUGE_STEP;
        }
    }

    private @Nullable Gauge gaugeAt(int mouseX, int mouseY)
    {
        if (worded() || mouseX < leftPos + gaugesX() || mouseX >= leftPos + GAUGES_RIGHT)
            return null;
        int at = Math.floorDiv(mouseY - topPos - LineMenu.STOCK_Y + (GAUGE_STEP - GAUGE_H) / 2, GAUGE_STEP);
        return at < 0 || at >= gauges().size() ? null : gauges().get(at);
    }

    /** What the scores laid ask of the station chosen for good or to use up that it doesn't hold, each with the bare slot it would lie in. */
    private Map<Integer, ItemStack> wanting()
    {
        var station = menu.station();
        var wanting = new HashMap<Integer, ItemStack>();
        if (station == null || station == Station.DRUM)
            return wanting;
        var held = new ArrayList<>(menu.stocked());
        if (station == Station.ARMOURY)
        {
            // Any weapon will do, so it only asks for one while it has none
            if (designs().stream().anyMatch(AbominationDesign::biped))
                for (int first : new int[] { 0, StationStock.WEAPONS })
                    if (held.subList(first, first == 0 ? StationStock.WEAPONS : held.size()).stream().allMatch(ItemStack::isEmpty))
                        wanting.put(first, new ItemStack(first == 0 ? Items.IRON_SWORD : Items.SHIELD));
            return wanting;
        }
        for (var design : designs())
            for (var wanted : asked(station, design))
                for (int slot = 0; slot < StationStock.slots(station) && held.stream().noneMatch(stack -> ItemStack.isSameItemSameComponents(stack, wanted)); slot++)
                    if (held.get(slot).isEmpty() && StationStock.mayLie(station, held, slot, wanted))
                    {
                        held.set(slot, wanted);
                        wanting.put(slot, wanted);
                    }
        return wanting;
    }

    private static List<ItemStack> asked(Station station, AbominationDesign design)
    {
        return switch (station)
        {
            case DRUM, ARMOURY, KILN -> List.of();
            case PRESS -> List.of(new ItemStack(MakingIngredients.remains(design.form())));
            case VAT ->
            {
                var culture = StationStock.culture(design.blood());
                yield culture == null ? List.of(new ItemStack(Items.ROTTEN_FLESH)) : List.of(new ItemStack(Items.ROTTEN_FLESH), new ItemStack(culture));
            }
            case ARMS -> design.parts().stream().map(part -> MakingIngredients.reagent(design, part)).filter(stack -> !stack.isEmpty()).toList();
        };
    }

    // Drawing ---------------------------------------------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(RenderPipelines.GUI_TEXTURED, PANEL, leftPos, topPos, 0, 0, PANEL_W, PANEL_H, PANEL_W, PANEL_H);
        var wanting = wanting();
        for (var slot : menu.slots)
        {
            if (!slot.isActive())
                continue;
            int x = leftPos + slot.x, y = topPos + slot.y;
            graphics.fill(x - 1, y - 1, x + 17, y + 17, SLOT_BACK);
            graphics.outline(x - 1, y - 1, 18, 18, slot.index < menu.scores().size() && told(troubleOf(slot.index)) ? LACK_COLOR : CELL_LINE);
            var wanted = slot.index < menu.scores().size() || slot.container == minecraft.player.getInventory() ? null : wanting.get(slot.getContainerSlot());
            if (wanted == null)
                continue;
            graphics.fakeItem(wanted, x, y);
            graphics.fill(x, y, x + 16, y + 16, VEIL);
        }
        extractStrip(graphics);
        extractGauges(graphics);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int xm, int ym)
    {
        graphics.text(font, title, PAD, TITLE_Y, KNOWN_COLOR, false);
        var stop = chosen();
        if (stop != null)
            graphics.text(font, FactoryContent.block(stop.station()).getName(), LineMenu.STOCK_X, NAME_Y, TEXT_COLOR, false);
    }

    @Override
    public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractContents(graphics, mouseX, mouseY, partialTick);
        extractScore(graphics, mouseX, mouseY);
        extractWhisper(graphics);
        var lines = menu.getCarried().isEmpty() ? tooltip(mouseX, mouseY) : List.<Component>of();
        if (!lines.isEmpty())
            ResearchScreen.wrappedTooltip(graphics, font, lines, mouseX, mouseY);
    }

    private void extractWhisper(GuiGraphicsExtractor graphics)
    {
        var stop = chosen();
        if (stop == null)
            return;
        int color = colorOf(stop);
        var line = cut(ResearchScreen.marked(stateOf(stop), color), PANEL_W - 2 * PAD);
        graphics.text(font, line, leftPos + (PANEL_W - font.width(line)) / 2, topPos + WHISPER_Y, color, false);
    }

    /** What a station is at, or what it lacks. */
    private Component stateOf(LineSight.Stop stop)
    {
        if (!menu.sight().onLine())
            return Component.translatable(MODID + ".line.alone");
        if (stop.station() == Station.DRUM)
            return Component.translatable(MODID + (designs().isEmpty() ? ".line.no_score" : ".line.bodies"), menu.sight().bodies().size());
        return stop.lack().orElseGet(() -> Component.translatable(MODID + (stop.worked() > 0 ? ".line.working" : ".line.idle")));
    }

    private int colorOf(LineSight.Stop stop)
    {
        if (stop.lack().isPresent())
            return LACK_COLOR;
        boolean drumming = stop.station() == Station.DRUM && !menu.sight().bodies().isEmpty();
        return stop.worked() > 0 || drumming ? ACTIVE_COLOR : MUTED_COLOR;
    }

    private List<Component> tooltip(int mouseX, int mouseY)
    {
        for (var plate : plates)
            if (plate.visible && plate.isHovered())
            {
                var stop = stops().get(plate.place + scrolled);
                return List.of(FactoryContent.block(stop.station()).getName(), stateOf(stop).copy().withColor(colorOf(stop)));
            }
        int score = shownScore();
        if (told(troubleOf(score)) && mouseX >= leftPos + TOLD_X && mouseX < leftPos + TOLD_X + TOLD_W && mouseY >= topPos + TOLD_Y && mouseY < topPos + TOLD_Y + 3 * LINE_H)
            return List.of(troubleOf(score).copy().withColor(LACK_COLOR));
        var gauge = gaugeAt(mouseX, mouseY);
        if (gauge != null)
            return List.of(gauge.name().copy().withColor(gauge.color()), Component.translatable(MODID + ".line.amount", gauge.held(), gauge.most()).withColor(MUTED_COLOR));
        if (hoveredSlot == null || hoveredSlot.hasItem())
            return List.of();
        if (hoveredSlot.index < menu.scores().size())
            return List.of(Component.translatable(MODID + ".line.slot.score"));
        if (menu.station() == Station.ARMOURY && hoveredSlot.container != minecraft.player.getInventory())
            return List.of(Component.translatable(MODID + (hoveredSlot.getContainerSlot() < StationStock.WEAPONS ? ".line.slot.weapon" : ".line.slot.shield")));
        var wanted = hoveredSlot.container == minecraft.player.getInventory() ? null : wanting().get(hoveredSlot.getContainerSlot());
        if (wanted == null || menu.station() == null)
            return List.of();
        boolean kept = StationStock.keepsOne(menu.station(), hoveredSlot.getContainerSlot());
        return List.of(wanted.getHoverName(), Component.translatable(MODID + (kept ? ".line.slot.kept" : ".line.slot.used")).withColor(MUTED_COLOR));
    }

    /** One station of the strip, its item on a plate rimmed by how it fares. */
    private final class StopPlate extends Button
    {
        private final int place;

        private StopPlate(int place)
        {
            super(0, 0, PLATE, PLATE, Component.empty(), pressed -> choose(place), DEFAULT_NARRATION);
            this.place = place;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
        {
            if (place + scrolled >= stops().size())
                return;
            var stop = stops().get(place + scrolled);
            boolean chosen = stop == chosen();
            graphics.fill(getX(), getY(), getX() + PLATE, getY() + PLATE, SLOT_BACK);
            graphics.fakeItem(new ItemStack(FactoryContent.block(stop.station())), getX() + 2, getY() + 2);
            int rim = stop.lack().isPresent() ? LACK_COLOR : stop.worked() > 0 ? ACTIVE_COLOR : chosen || isHoveredOrFocused() ? KNOWN_COLOR : CELL_LINE;
            graphics.outline(getX(), getY(), PLATE, PLATE, rim);
            if (chosen)
                graphics.fill(getX() + 3, getY() + PLATE + 1, getX() + PLATE - 3, getY() + PLATE + 2, KNOWN_COLOR);
            if (stop.worked() <= 0)
                return;
            int done = Math.round((PLATE - 4) * stop.worked() / (float) stop.station().beats());
            graphics.fill(getX() + 2, getY() + PLATE - 4, getX() + PLATE - 2, getY() + PLATE - 2, TRACK_COLOR);
            graphics.fill(getX() + 2, getY() + PLATE - 4, getX() + 2 + done, getY() + PLATE - 2, ACTIVE_COLOR);
        }
    }
}
