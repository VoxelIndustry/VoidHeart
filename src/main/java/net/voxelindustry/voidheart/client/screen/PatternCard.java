package net.voxelindustry.voidheart.client.screen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravenTabletItem;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.GravingPrice;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneSlateItem;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPattern;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The card a pinned pattern leaves on the screen, as wide as a litany's: its name, its graph as the Graving Table draws one, and what laying it takes, each
 * marked by whether the player has it. Once it is laid on a tablet the player carries or has on the table, the card says instead where each rune goes in the
 * world. Hovering a rune says both what it is and where it goes.
 */
final class PatternCard
{
    static final int WIDTH = LitanyCard.WIDTH;

    private static final int PAD         = 5;
    private static final int HEADER      = 20;
    private static final int LINE        = 10;
    private static final int LABEL       = 11;
    private static final int SLOT        = 18;
    private static final int GAP         = 4;
    private static final int ICON        = 9;
    private static final int INNER       = WIDTH - 2 * PAD;
    private static final int CTA_HEIGHT  = 14;
    private static final int PER_ROW     = INNER / SLOT;
    private static final int GRAPH_ROW   = 26;
    /** The least a row of the graph takes, its runes nearly touching those above. */
    private static final int LEAST_ROW   = GravingScreen.NODE + 4;
    private static final int NUMBER_W    = 9;

    private static final int CARD_COLOR      = 0xE00B0810;
    private static final int RULE_COLOR      = 0xFF4A3860;
    private static final int TEXT_COLOR      = 0xFFEDE6FF;
    private static final int MUTED_COLOR     = 0xFFA899BC;
    private static final int CARRIED_COLOR   = ResearchScreen.FRONTIER_COLOR;
    private static final int REACHABLE_COLOR = 0xFF6AA6FF;

    /** What stands within reach besides what the player carries. */
    interface Reach
    {
        /** Only what the player carries, as out in the world, where the essence a table holds can't be told. */
        Reach NOTHING = new Reach()
        {
        };

        default int slates(SlateSize size)
        {
            return 0;
        }

        default int memoriam()
        {
            return 0;
        }

        default int ink()
        {
            return 0;
        }

        default int shards(Glyph temper)
        {
            return 0;
        }

        /** What the table and the reserves behind it hold of an element's essence, or -1 where that can't be told. */
        default int essence(Glyph element)
        {
            return -1;
        }
    }

    /**
     * One thing laying the pattern takes.
     *
     * @param element  the element whose essence it is, or null for an item
     * @param carried  what the player carries of it, or -1 where it can't be told
     * @param reached  what stands within reach, what they carry included
     */
    record Need(Component name, ItemStack icon, @Nullable Glyph element, int count, int carried, int reached)
    {
        int lacking()
        {
            return carried < 0 ? 0 : Math.max(0, count - reached);
        }
    }

    private record Slot(Need need, ResearchItemPage.Rect bounds)
    {
    }

    private @Nullable ComplexPattern shown;
    private ResearchItemPage.Rect    pin   = new ResearchItemPage.Rect(0, 0, 0, 0);
    private final List<ResearchItemPage.Rect> nodes = new ArrayList<>();
    private final List<Slot>         slots = new ArrayList<>();

    static List<Need> needs(GravingPrice price, Player player, Reach reach)
    {
        var needs = new ArrayList<Need>();
        // Memoriam a temper's shards must be paid from pays for no slate as well
        int promised = 0;
        for (var shard : price.shards().entrySet())
        {
            var habit = shard.getKey().habit();
            int plain = carried(player, stack -> GravingMenu.isShardOf(stack, habit) && !GravingMenu.isMemoriam(stack)) + reach.shards(shard.getKey());
            promised += Math.min(Math.max(0, shard.getValue() - plain), carried(player, stack -> GravingMenu.isShardOf(stack, habit) && GravingMenu.isMemoriam(stack)));
        }
        price.slates().forEach((size, count) -> needs.add(item(new ItemStack(RuneContent.slate(size)), count, player,
                stack -> GravingMenu.isBlankSlate(stack, size), reach.slates(size))));
        if (price.memoriam() > 0)
            needs.add(item(new ItemStack(VoidHeartItems.MEMORIAM_SHARD), price.memoriam(), player, GravingMenu::isMemoriam, reach.memoriam() - promised));
        if (price.ink() > 0)
            needs.add(item(new ItemStack(RuneContent.GRAVING_INK), price.ink(), player, stack -> stack.is(RuneContent.GRAVING_INK), reach.ink()));
        price.shards().forEach((temper, count) -> needs.add(item(CrystalBundles.shards(CrystalKind.AZURIUM, 1, temper.habit()), count, player,
                stack -> GravingMenu.isShardOf(stack, temper.habit()), reach.shards(temper))));
        price.essence().forEach((element, count) ->
        {
            int held = reach.essence(element);
            needs.add(new Need(Component.translatable(MODID + ".pattern_card.essence", RuneText.name(element)), ItemStack.EMPTY, element, count, held, held));
        });
        return needs;
    }

    private static Need item(ItemStack icon, int count, Player player, Predicate<ItemStack> matches, int beyond)
    {
        int carried = carried(player, matches);
        return new Need(icon.getHoverName(), icon, null, count, Math.min(carried, carried + beyond), carried + beyond);
    }

    private static int carried(Player player, Predicate<ItemStack> matches)
    {
        int carried = 0;
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            if (matches.test(inventory.getItem(slot)))
                carried += inventory.getItem(slot).getCount();
        return carried;
    }

    /** Whether the player carries the pattern laid already, on a tablet, or on a slate for one of a single rune. */
    static boolean carries(Player player, ComplexPattern pattern)
    {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            var stack = inventory.getItem(slot);
            if (stack.getItem() instanceof GravenTabletItem && pattern.matches(GravenTabletItem.design(stack))
                    || stack.getItem() instanceof RuneSlateItem slate && pattern.matches(slate.rune(stack)))
                return true;
        }
        return false;
    }

    /** How to lay it in the world, once it is on a tablet or slate. */
    static List<Component> laying(ComplexPattern pattern)
    {
        var lines = new ArrayList<Component>();
        lines.add(Component.translatable(MODID + ".pattern_card." + (pattern.single() ? "place_one" : "place")));
        pattern.keying().ifPresent(lines::add);
        return lines;
    }

    /** The lines that say where each rune goes, each after its number. */
    private static List<Placing> placings(Font font, ComplexPattern pattern)
    {
        var placings = new ArrayList<Placing>();
        for (int node = 0; node < pattern.design().size(); node++)
        {
            boolean first = true;
            for (var line : font.split(pattern.place(node), INNER - NUMBER_W))
            {
                placings.add(new Placing(first ? String.valueOf(node + 1) : "", line));
                first = false;
            }
        }
        return placings;
    }

    private record Placing(String number, FormattedCharSequence line)
    {
    }

    /**
     * @param needs  what laying it takes, or null once it is laid, to say where its runes go instead
     * @param notes  lines under it, such as what keeps it from being laid
     * @param cta    the plate that lays it, or null
     * @param mouseX where the cursor stands, or -1 where nothing can press the card
     * @return the card's height
     */
    int extract(GuiGraphicsExtractor graphics, Font font, int x, int y, int maxHeight, ComplexPattern pattern, @Nullable List<Need> needs, List<Component> notes,
                @Nullable ResearchButton cta, int mouseX, int mouseY, float partialTick)
    {
        shown = pattern;
        nodes.clear();
        slots.clear();
        var design = pattern.design();
        int rows = Arrays.stream(ComplexGraphView.rows(design)).max().orElse(0) + 1;
        int graph = rows * GRAPH_ROW;
        var does = font.split(pattern.does(), INNER);
        var said = notes.stream().flatMap(note -> font.split(note, INNER).stream()).toList();
        var placings = needs == null ? placings(font, pattern) : List.<Placing>of();
        int needRows = needs == null ? 0 : (needs.size() + PER_ROW - 1) / PER_ROW;

        int rest = HEADER + PAD + GAP + (needs == null ? placings.size() * LINE + GAP : LABEL + needRows * SLOT + GAP) + (said.isEmpty() ? 0 : said.size() * LINE + GAP)
                   + (cta == null ? 0 : CTA_HEIGHT + GAP) + PAD - GAP;
        int doing = does.size() * LINE + GAP;
        // Short of room, what it does gives way first, as its name says most of it, then the graph draws closer
        boolean doesFit = rest + graph + doing <= maxHeight;
        if (!doesFit)
            graph = Math.max(rows * LEAST_ROW, Math.min(graph, maxHeight - rest));
        // Once laid, the words on where to lay it matter more than the graph, which the table and the tablet show
        if (needs == null && rest + graph > maxHeight)
            graph = -GAP;
        int height = Math.min(maxHeight, rest + graph + (doesFit ? doing : 0));
        int right = x + WIDTH;
        int bottom = y + height - PAD;
        graphics.fill(x, y, right, y + height, CARD_COLOR);
        graphics.outline(x, y, WIDTH, height, RULE_COLOR);

        graphics.fill(x + PAD - 2, y + 2, x + PAD + 14, y + 18, ResearchItemPage.SLOT_PLATE);
        graphics.item(pattern.icon(), x + PAD - 2, y + 2);
        int titleX = x + PAD + 18;
        int pinX = right - PAD - ICON;
        graphics.text(font, Language.getInstance().getVisualOrder(font.substrByWidth(pattern.name(), pinX - 3 - titleX)), titleX, y + 6, TEXT_COLOR, false);
        pin = new ResearchItemPage.Rect(pinX - 2, y + 3, ICON + 4, ICON + 4);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, pinX, y + 5, ResearchItemPage.PIN_U, ResearchItemPage.ICON_V, ICON, ICON,
                ResearchMapView.ATLAS, ResearchMapView.ATLAS, pin.contains(mouseX, mouseY) ? TEXT_COLOR : ResearchScreen.FRONTIER_COLOR);
        graphics.fill(x + 1, y + HEADER - 1, right - 1, y + HEADER, RULE_COLOR);

        int inner = x + PAD;
        int top = y + HEADER + PAD;
        if (graph > 0)
            extractGraph(graphics, font, pattern, inner, top, graph, mouseX, mouseY);
        top += graph + GAP;
        if (doesFit)
        {
            for (var line : does)
            {
                graphics.text(font, line, inner, top, MUTED_COLOR, false);
                top += LINE;
            }
            top += GAP;
        }

        if (needs != null && top + LABEL + needRows * SLOT <= bottom)
        {
            graphics.text(font, Component.translatable(MODID + ".pattern_card.takes"), inner, top, MUTED_COLOR, false);
            top += LABEL;
            for (int index = 0; index < needs.size(); index++)
                extractNeed(graphics, font, needs.get(index), inner + index % PER_ROW * SLOT, top + index / PER_ROW * SLOT);
            top += needRows * SLOT + GAP;
        }
        int ctaRoom = cta != null ? CTA_HEIGHT + GAP : 0;
        for (var placing : placings)
        {
            if (top + LINE > bottom - ctaRoom + 2)
                break;
            graphics.text(font, placing.number(), inner, top, ResearchScreen.KNOWN_COLOR, false);
            graphics.text(font, placing.line(), inner + NUMBER_W, top, TEXT_COLOR, false);
            top += LINE;
        }
        if (!placings.isEmpty())
            top += GAP;
        for (var line : said)
        {
            if (top + LINE > bottom - ctaRoom + 2)
                break;
            graphics.text(font, line, inner, top, MUTED_COLOR, false);
            top += LINE;
        }
        if (cta != null)
        {
            cta.setPosition(inner, bottom - CTA_HEIGHT);
            cta.setWidth(INNER);
            cta.setHeight(CTA_HEIGHT);
            cta.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
        return height;
    }

    private void extractGraph(GuiGraphicsExtractor graphics, Font font, ComplexPattern pattern, int x, int y, int height, int mouseX, int mouseY)
    {
        var design = pattern.design();
        int node = GravingScreen.NODE;
        var points = ComplexGraphView.positions(design, INNER, height, INNER / (node + 3), Math.max(1, height / LEAST_ROW));
        for (var edge : design.edges())
        {
            var from = points.get(edge.from());
            var to = points.get(edge.to());
            GravingScreen.extractEdge(graphics, x + from.x(), y + from.y(), x + to.x(), y + to.y(), GravingScreen.EDGE_COLOR);
        }
        for (int at = 0; at < points.size(); at++)
        {
            var bounds = new ResearchItemPage.Rect(x + points.get(at).x() - node / 2, y + points.get(at).y() - node / 2, node, node);
            nodes.add(bounds);
            GravingScreen.extractNode(graphics, font, design.nodes().get(at), at, bounds.x(), bounds.y(), bounds.contains(mouseX, mouseY) ? GravingScreen.FITS_COLOR : 0);
        }
    }

    private void extractNeed(GuiGraphicsExtractor graphics, Font font, Need need, int x, int y)
    {
        int side = SLOT - 1;
        graphics.fill(x, y, x + side, y + side, ResearchItemPage.SLOT_PLATE);
        var essence = need.element() == null ? null : GravingTableTile.essenceOf(need.element());
        if (essence != null)
        {
            if (essence.glyph() != null)
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.fromNamespaceAndPath(essence.identifier().getNamespace(),
                        "essence/" + essence.identifier().getPath()), x + 4, y, 8, 8);
            var amount = need.count() >= 1000 ? need.count() / 1000 + "k" : String.valueOf(need.count());
            graphics.text(font, amount, x + (side - font.width(amount)) / 2 + 1, y + 8, TEXT_COLOR, true);
        }
        else
        {
            graphics.item(need.icon(), x, y);
            graphics.itemDecorations(font, need.icon(), x, y, String.valueOf(need.count()));
        }
        if (need.carried() >= 0)
        {
            int mark = need.carried() >= need.count() ? CARRIED_COLOR : need.reached() >= need.count() ? REACHABLE_COLOR : ResearchScreen.LACK_COLOR;
            graphics.fill(x, y + side - 1, x + side, y + side, mark);
        }
        slots.add(new Slot(need, new ResearchItemPage.Rect(x, y, side, side)));
    }

    boolean overPin(double mouseX, double mouseY)
    {
        return pin.contains(mouseX, mouseY);
    }

    int[] pinPosition()
    {
        return middle(pin);
    }

    /** The middle of a rune of the graph as last drawn, for tests that hover it. */
    int @Nullable [] nodePosition(int node)
    {
        return node < nodes.size() ? middle(nodes.get(node)) : null;
    }

    private static int[] middle(ResearchItemPage.Rect bounds)
    {
        return new int[] { bounds.x() + bounds.width() / 2, bounds.y() + bounds.height() / 2 };
    }

    /** What the cursor stands over, said as a tooltip: a rune with its glyphs and its place, or something the pattern takes. */
    List<Component> tooltip(double mouseX, double mouseY)
    {
        if (shown == null)
            return List.of();
        if (pin.contains(mouseX, mouseY))
            return List.of(Component.translatable(MODID + ".page.unpin"));
        for (int node = 0; node < nodes.size(); node++)
            if (nodes.get(node).contains(mouseX, mouseY))
                return List.of(Component.translatable(MODID + ".graving_screen.complex.node", node + 1),
                        RuneText.describe(shown.design().nodes().get(node)).copy().withStyle(ChatFormatting.GRAY),
                        shown.place(node).copy().withColor(ResearchScreen.KNOWN_COLOR));
        for (var slot : slots)
            if (slot.bounds().contains(mouseX, mouseY))
            {
                var need = slot.need();
                var lines = new ArrayList<Component>();
                lines.add(Component.translatable(MODID + ".pattern_card.need", need.count(), need.name()));
                if (need.carried() >= 0)
                    lines.add(Component.translatable(MODID + ".pattern_card.at_hand", need.reached())
                            .withColor(need.lacking() > 0 ? ResearchScreen.LACK_COLOR : MUTED_COLOR));
                return lines;
            }
        return List.of();
    }
}
