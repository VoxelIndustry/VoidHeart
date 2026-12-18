package net.voxelindustry.voidheart.client.screen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.VoidBeamRender;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CradleResearch;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.crystal.HabitEffects;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import net.voxelindustry.voidheart.common.content.research.Research;
import net.voxelindustry.voidheart.common.content.crystal.CrystalContent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The guide to crystal habits: a matrix of every habit against the three crystals, each row saying how the habit is grown, with the essence that teaches it
 * beside its icon and the research that lets it settle, each cell a bundle of that crystal in that habit, its effects beside it and its tooltip under the
 * cursor. A habit whose research is still hidden, and a crystal not yet known, are only their constellation's sigil and the word Unknown.
 */
final class CrystalHabitsGuide
{
    private static final String KEY = MODID + ".guide.crystal_habits";

    /** The order the rows read in: the line's own habit, the seep's two, the essences' three, then the void's and the glebe's. */
    static final List<CrystalHabit> HABITS = List.of(CrystalHabit.CLEAR, CrystalHabit.FOULED, CrystalHabit.SCOURED, CrystalHabit.SEARING, CrystalHabit.STILL,
            CrystalHabit.WRUNG, CrystalHabit.DEEP, CrystalHabit.VERDANT);

    private static final int HEADER      = 24;
    private static final int PAD         = 8;
    private static final int LINE        = 10;
    private static final int SLOT        = 18;
    private static final int MARGIN      = 6;
    private static final int MAX_WIDTH   = 470;
    private static final int COLUMN_GAP  = 6;
    private static final int ROW_GAP     = 5;
    private static final int SECTION_GAP = 7;
    private static final int CLOSE_SIZE  = 16;
    private static final int CLOSE_U     = 50;
    private static final int ICON        = 9;
    private static final int SCROLL_STEP = 24;

    private static final int TABLET_COLOR = 0xFF0B0810;
    private static final int RULE_COLOR   = 0xFF4A3860;
    private static final int ROW_RULE     = 0xFF2A2036;
    private static final int TEXT_COLOR   = 0xFFEDE6FF;
    private static final int MUTED_COLOR  = 0xFFA899BC;
    private static final int ICON_COLOR   = 0xFFA899BC;
    private static final int ICON_HOVER   = 0xFFEDE6FF;
    private static final int BARE_CELL    = 0xFF241E2C;

    private record Rect(int x, int y, int width, int height)
    {
        boolean contains(double px, double py)
        {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    /** What the cursor finds over a cell or a header: a stack whose tooltip is shown, or lines of its own. */
    private record Hover(Rect bounds, @Nullable ItemStack stack, List<Component> lines)
    {
    }

    private final Font                                          font;
    private final Map<Identifier, Research>                     tree;
    private final Function<Identifier, ResearchScreen.NodeState> stateOf;
    private final Function<Identifier, Optional<Constellation>>  concealedIn;
    private final Predicate<Constellation>                      constellationShown;
    private final ResearchText.Knowing                          knowing;
    private final Constellation                                 constellation;

    private final List<Hover>               hovers = new ArrayList<>();
    private final List<ResearchText.Placed> placed = new ArrayList<>();
    private Rect tablet = new Rect(0, 0, 0, 0);
    private Rect close  = new Rect(0, 0, 0, 0);
    private Rect pin    = new Rect(0, 0, 0, 0);
    private Rect share  = new Rect(0, 0, 0, 0);
    /** Whether the guide offers to pin itself to the screen: not while reading a mate's repository beyond the reader's own reach. */
    private boolean pinnable;
    private Rect rowsView = new Rect(0, 0, 0, 0);
    private int  scroll;
    private int  scrollMax;

    CrystalHabitsGuide(Font font, Map<Identifier, Research> tree, Function<Identifier, ResearchScreen.NodeState> stateOf,
                       Function<Identifier, Optional<Constellation>> concealedIn, Predicate<Constellation> constellationShown, ResearchText.Knowing knowing)
    {
        this.font = font;
        this.tree = tree;
        this.stateOf = stateOf;
        this.concealedIn = concealedIn;
        this.constellationShown = constellationShown;
        this.knowing = knowing;
        constellation = tree.get(CradleResearch.CRYSTAL_CRADLE).constellation();
    }

    /** Whether a habit's row is shown: once the research that lets it settle is in sight. */
    private boolean known(CrystalHabit habit)
    {
        var research = CradleResearch.researchFor(habit);
        return research != null && tree.containsKey(research) && stateOf.apply(research) != ResearchScreen.NodeState.HIDDEN;
    }

    private Optional<Constellation> concealed(CrystalKind kind)
    {
        return concealedIn.apply(BuiltInRegistries.ITEM.getKey(CrystalBundles.shard(kind)));
    }

    /**
     * The lines of a row's first column: the habit, how it is grown, the essence that teaches it and the research it needs.
     */
    private List<FormattedCharSequence> labelLines(CrystalHabit habit, int width)
    {
        var lines = new ArrayList<FormattedCharSequence>();
        var research = CradleResearch.researchFor(habit);
        if (!known(habit))
        {
            // As in the cells, a constellation not yet named on the map is given away by no sigil
            boolean named = research != null && tree.containsKey(research) && constellationShown.test(tree.get(research).constellation());
            lines.addAll(font.split(named ? ResearchText.unknown(tree.get(research)) : Component.translatable("voidheart.research.link.unknown"), width));
            return lines;
        }
        lines.addAll(font.split(HabitEffects.name(habit).withStyle(ChatFormatting.BOLD), width));
        lines.addAll(font.split(Component.translatable(KEY + ".source." + habit.getSerializedName()).withColor(MUTED_COLOR), width));
        var essence = CrystalCradleTile.essenceOf(habit);
        if (essence != null)
            lines.addAll(font.split(Component.translatable(KEY + ".essence", essence.named().withColor(VoidBeamRender.aspectColor(essence))).withColor(MUTED_COLOR), width));
        lines.addAll(font.split(Component.translatable(KEY + ".research", ResearchText.mention(research, knowing)).withColor(MUTED_COLOR), width));
        return lines;
    }

    /**
     * What a bundle of this crystal in this habit does, as its tooltip says it, but with each place it acts named once above the changes it makes there,
     * so a narrow cell doesn't repeat it.
     */
    private static List<Component> effects(CrystalHabit habit, CrystalKind kind)
    {
        var effects = new ArrayList<Component>();
        String where = null;
        for (var effect : HabitEffects.of(habit, kind))
        {
            if (!effect.where().equals(where))
            {
                where = effect.where();
                effects.add(Component.translatable(MODID + ".habit.where." + where).withColor(MUTED_COLOR));
            }
            effects.add(effect.onBlock());
        }
        if (kind == CrystalKind.MEMORIAM && habit == CrystalHabit.SCOURED)
        {
            effects.add(Component.translatable(MODID + ".habit.scoured.blank").withStyle(ChatFormatting.WHITE));
            effects.add(Component.translatable(MODID + ".habit.where.ward").withColor(MUTED_COLOR));
            effects.add(Component.translatable(KEY + ".keeps_out").withStyle(ChatFormatting.WHITE));
        }
        if (effects.isEmpty())
            effects.add(Component.translatable(KEY + ".nothing").withColor(MUTED_COLOR));
        return effects;
    }

    private List<FormattedCharSequence> cellLines(CrystalHabit habit, CrystalKind kind, int width)
    {
        if (!known(habit) || concealed(kind).isPresent() || !habit.takenBy(kind))
            return List.of();
        var lines = new ArrayList<FormattedCharSequence>();
        effects(habit, kind).forEach(effect -> lines.addAll(font.split(effect, width)));
        return lines;
    }

    private int rowHeight(CrystalHabit habit, int labelWidth, int textWidth)
    {
        int height = labelLines(habit, labelWidth).size() * LINE;
        for (var kind : CrystalKind.values())
            height = Math.max(height, Math.max(SLOT, cellLines(habit, kind, textWidth).size() * LINE));
        return height;
    }

    void extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int screenWidth, int left, int right, int windowBottom)
    {
        int width = Math.min(Math.min((int) (screenWidth * 0.9F), right - left), MAX_WIDTH);
        int inner = width - PAD * 2;
        int labelWidth = inner * 3 / 10;
        int cellWidth = (inner - labelWidth - COLUMN_GAP * 3) / 3;
        int textWidth = cellWidth - SLOT - 3;

        var intro = font.split(ResearchText.of(KEY + ".intro", knowing), inner);
        int introHeight = intro.size() * LINE + ROW_GAP;
        int rowsHeight = introHeight;
        int[] rowHeights = new int[HABITS.size()];
        for (int index = 0; index < HABITS.size(); index++)
        {
            rowHeights[index] = rowHeight(HABITS.get(index), labelWidth, textWidth) + ROW_GAP * 2;
            rowsHeight += rowHeights[index];
        }
        int above = LINE + 4 + SLOT + 4;
        int height = Math.min(HEADER + PAD * 2 + above + rowsHeight, windowBottom - MARGIN);
        tablet = new Rect((left + right - width) / 2, MARGIN + (windowBottom - MARGIN - height) / 2, width, height);
        close = new Rect(tablet.x() + width - CLOSE_SIZE - 2, tablet.y() + 2, CLOSE_SIZE, CLOSE_SIZE);
        pin = pinnable ? new Rect(close.x() - CLOSE_SIZE, close.y(), CLOSE_SIZE, CLOSE_SIZE) : new Rect(0, 0, 0, 0);
        share = pinnable ? new Rect(pin.x() - CLOSE_SIZE, close.y(), CLOSE_SIZE, CLOSE_SIZE) : new Rect(0, 0, 0, 0);
        hovers.clear();
        placed.clear();

        graphics.fill(tablet.x(), tablet.y(), tablet.x() + width, tablet.y() + height, TABLET_COLOR);
        graphics.outline(tablet.x(), tablet.y(), width, height, RULE_COLOR);
        graphics.fill(tablet.x() + PAD - 3, tablet.y() + 3, tablet.x() + PAD + 15, tablet.y() + 21, ResearchItemPage.SLOT_PLATE);
        graphics.item(new ItemStack(CrystalContent.CRYSTAL_CRADLE), tablet.x() + PAD - 2, tablet.y() + 4);
        graphics.text(font, Component.translatable(KEY), tablet.x() + PAD + 18, tablet.y() + 8, TEXT_COLOR);
        int tint = close.contains(mouseX, mouseY) ? ICON_HOVER : ICON_COLOR;
        graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, close.x() + (CLOSE_SIZE - ICON) / 2, close.y() + (CLOSE_SIZE - ICON) / 2, CLOSE_U,
                ResearchItemPage.ICON_V, ICON, ICON, ResearchMapView.ATLAS, ResearchMapView.ATLAS, tint);
        if (pinnable)
        {
            int pinTint = pinnedNow() ? ResearchScreen.FRONTIER_COLOR : pin.contains(mouseX, mouseY) ? ICON_HOVER : ICON_COLOR;
            graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, pin.x() + (CLOSE_SIZE - ICON) / 2, pin.y() + (CLOSE_SIZE - ICON) / 2,
                    ResearchItemPage.PIN_U, ResearchItemPage.ICON_V, ICON, ICON, ResearchMapView.ATLAS, ResearchMapView.ATLAS, pinTint);
            int shareTint = share.contains(mouseX, mouseY) ? ICON_HOVER : ICON_COLOR;
            graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, share.x() + (CLOSE_SIZE - ICON) / 2, share.y() + (CLOSE_SIZE - ICON) / 2,
                    ResearchItemPage.SHARE_U, ResearchItemPage.ICON_V, ICON, ICON, ResearchMapView.ATLAS, ResearchMapView.ATLAS, shareTint);
        }
        graphics.fill(tablet.x() + 1, tablet.y() + HEADER - 1, tablet.x() + width - 1, tablet.y() + HEADER, RULE_COLOR);

        int x = tablet.x() + PAD;
        int y = tablet.y() + HEADER + PAD;
        int bottom = tablet.y() + height - PAD;
        ResearchMapView.sigil(graphics, constellation, x, y - 1, 255);
        graphics.text(font, Component.translatable(constellation.nameKey()), x + ResearchMapView.SIGIL_SIZE + ResearchMapView.SIGIL_GAP, y,
                0xFF000000 | ConstellationLook.of(constellation).rgb());
        y += LINE + 4;

        // The crystals head their columns and stay while the text and rows scroll under them
        int columnsX = x + labelWidth + COLUMN_GAP;
        for (var kind : CrystalKind.values())
        {
            int cellX = columnsX + kind.ordinal() * (cellWidth + COLUMN_GAP);
            extractColumnHead(graphics, kind, cellX, y, cellWidth);
        }
        y += SLOT + 2;
        graphics.fill(x, y, x + inner, y + 1, RULE_COLOR);
        y += 2;

        rowsView = new Rect(x, y, inner, Math.max(0, bottom - y));
        scrollMax = Math.max(0, rowsHeight - rowsView.height());
        scroll = Math.clamp(scroll, 0, scrollMax);

        graphics.enableScissor(rowsView.x(), rowsView.y(), rowsView.x() + rowsView.width() + PAD / 2, rowsView.y() + rowsView.height());
        int rowY = rowsView.y() - scroll + ROW_GAP;
        for (var line : intro)
        {
            if (rowY + LINE > rowsView.y() && rowY < rowsView.y() + rowsView.height())
            {
                graphics.text(font, line, x, rowY, TEXT_COLOR, false);
                if (rowY >= rowsView.y() && rowY + LINE <= rowsView.y() + rowsView.height())
                    placed.add(new ResearchText.Placed(line, x, rowY));
            }
            rowY += LINE;
        }
        graphics.fill(x, rowY - 1, x + inner, rowY, ROW_RULE);
        for (int index = 0; index < HABITS.size(); index++)
        {
            var habit = HABITS.get(index);
            int rowHeight = rowHeights[index];
            if (rowY + rowHeight > rowsView.y() && rowY < rowsView.y() + rowsView.height())
                extractRow(graphics, habit, x, rowY + ROW_GAP, labelWidth, columnsX, cellWidth, textWidth);
            rowY += rowHeight;
            if (index < HABITS.size() - 1)
                graphics.fill(x, rowY - 1, x + inner, rowY, ROW_RULE);
        }
        graphics.disableScissor();

        if (scrollMax > 0)
        {
            int barX = tablet.x() + width - PAD / 2 - 1;
            int barHeight = Math.min(rowsView.height(), Math.max(12, rowsView.height() * rowsView.height() / rowsHeight));
            int barY = rowsView.y() + (rowsView.height() - barHeight) * scroll / scrollMax;
            graphics.fill(barX, rowsView.y(), barX + 2, rowsView.y() + rowsView.height(), ROW_RULE);
            graphics.fill(barX, barY, barX + 2, barY + barHeight, RULE_COLOR);
        }
    }

    private void extractColumnHead(GuiGraphicsExtractor graphics, CrystalKind kind, int x, int y, int width)
    {
        var bounds = new Rect(x, y, SLOT - 1, SLOT - 1);
        var concealed = concealed(kind);
        graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), ResearchItemPage.SLOT_PLATE);
        if (concealed.isPresent())
        {
            extractSigil(graphics, concealed.get(), bounds);
            graphics.text(font, Component.translatable("voidheart.research.link.unknown"), x + SLOT + 3, y + 5, MUTED_COLOR, false);
            hovers.add(new Hover(new Rect(x, y, width, SLOT), null, List.of(Component.translatable("voidheart.research.link.unknown"))));
            return;
        }
        var shard = new ItemStack(CrystalBundles.shard(kind));
        graphics.item(shard, bounds.x(), bounds.y());
        var name = Component.translatable(KEY + ".crystal." + kind.getSerializedName());
        graphics.text(font, name, x + SLOT + 3, y + 5, TEXT_COLOR, false);
        hovers.add(new Hover(new Rect(x, y, width, SLOT), null, List.of(name, Component.translatable(KEY + ".crystal." + kind.getSerializedName() + ".nature").withColor(MUTED_COLOR))));
    }

    private void extractRow(GuiGraphicsExtractor graphics, CrystalHabit habit, int x, int y, int labelWidth, int columnsX, int cellWidth, int textWidth)
    {
        int lineY = y;
        for (var line : labelLines(habit, labelWidth))
        {
            graphics.text(font, line, x, lineY, TEXT_COLOR, false);
            if (lineY >= rowsView.y() && lineY + LINE <= rowsView.y() + rowsView.height())
                placed.add(new ResearchText.Placed(line, x, lineY));
            lineY += LINE;
        }

        boolean known = known(habit);
        var research = CradleResearch.researchFor(habit);
        for (var kind : CrystalKind.values())
        {
            int cellX = columnsX + kind.ordinal() * (cellWidth + COLUMN_GAP);
            var bounds = new Rect(cellX, y, SLOT - 1, SLOT - 1);
            var concealed = !known && research != null && tree.containsKey(research) ? Optional.of(tree.get(research).constellation()) : concealed(kind);
            if (!known || concealed.isPresent())
            {
                graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), BARE_CELL);
                concealed.ifPresent(constellation -> extractSigil(graphics, constellation, bounds));
                hover(bounds, null, List.of(Component.translatable("voidheart.research.link.unknown")));
                continue;
            }
            if (!habit.takenBy(kind))
            {
                graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), BARE_CELL);
                hover(new Rect(cellX, y, cellWidth, SLOT), null, List.of(Component.translatable(KEY + ".never",
                        Component.translatable(KEY + ".crystal." + kind.getSerializedName()), HabitEffects.name(habit)).withColor(MUTED_COLOR)));
                continue;
            }

            var bundle = CrystalBundles.bundleItem(kind, BundleSize.LARGE, habit);
            graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), ResearchItemPage.SLOT_PLATE);
            graphics.item(bundle, bounds.x(), bounds.y());
            var lines = cellLines(habit, kind, textWidth);
            int textY = y + (lines.size() == 1 ? 4 : 0);
            for (var line : lines)
            {
                graphics.text(font, line, cellX + SLOT + 3, textY, TEXT_COLOR, false);
                textY += LINE;
            }
            hover(new Rect(cellX, y, cellWidth, Math.max(SLOT, lines.size() * LINE)), bundle, List.of());
        }
    }

    /** Only the part of a cell inside the scrolled rows answers the cursor. */
    private void hover(Rect bounds, @Nullable ItemStack stack, List<Component> lines)
    {
        int top = Math.max(bounds.y(), rowsView.y());
        int bottom = Math.min(bounds.y() + bounds.height(), rowsView.y() + rowsView.height());
        if (bottom > top)
            hovers.add(new Hover(new Rect(bounds.x(), top, bounds.width(), bottom - top), stack, lines));
    }

    /** A constellation not yet named on the map leaves the cell blank, giving nothing away. */
    private void extractSigil(GuiGraphicsExtractor graphics, Constellation concealed, Rect bounds)
    {
        if (constellationShown.test(concealed))
            ResearchMapView.sigil(graphics, concealed, bounds.x() + (bounds.width() - ResearchMapView.SIGIL_SIZE) / 2,
                    bounds.y() + (bounds.height() - ResearchMapView.SIGIL_SIZE) / 2, 255);
    }

    /**
     * @return whether the scroll was over the rows and moved them
     */
    boolean scroll(double mouseX, double mouseY, double scrollY)
    {
        if (!tablet.contains(mouseX, mouseY) || scrollMax == 0)
            return false;
        int before = scroll;
        scroll = Math.clamp(scroll - (int) Math.signum(scrollY) * SCROLL_STEP, 0, scrollMax);
        return scroll != before;
    }

    void pinnable(boolean pinnable)
    {
        this.pinnable = pinnable;
    }

    boolean pinnedNow()
    {
        return PinnedPage.isGuidePinned(ResearchGuides.CRYSTAL_HABITS);
    }

    /** Pins the guide, or unpins it if it was pinned. */
    void togglePin()
    {
        PinnedPage.toggleGuide(ResearchGuides.CRYSTAL_HABITS);
    }

    boolean overPin(double mouseX, double mouseY)
    {
        return pinnable && pin.contains(mouseX, mouseY);
    }

    int[] pinPosition()
    {
        return new int[] { pin.x() + pin.width() / 2, pin.y() + pin.height() / 2 };
    }

    boolean overShare(double mouseX, double mouseY)
    {
        return pinnable && share.contains(mouseX, mouseY);
    }

    /** Sends the guide to chat, for others to open in their own research. */
    void share()
    {
        SharedPageLinks.share(net.voxelindustry.voidheart.common.content.research.SharedPages.Kind.GUIDE, ResearchGuides.CRYSTAL_HABITS);
    }

    int[] sharePosition()
    {
        return new int[] { share.x() + share.width() / 2, share.y() + share.height() / 2 };
    }

    boolean overClose(double mouseX, double mouseY)
    {
        return close.contains(mouseX, mouseY);
    }

    Optional<ResearchText.Link> mentionAt(double mouseX, double mouseY)
    {
        return ResearchText.linkAt(font, placed, mouseX, mouseY);
    }

    List<Component> tooltip(double mouseX, double mouseY)
    {
        if (close.contains(mouseX, mouseY))
            return List.of(Component.translatable("voidheart.page.back"));
        if (overPin(mouseX, mouseY))
            return List.of(Component.translatable(pinnedNow() ? "voidheart.page.unpin" : "voidheart.page.pin"));
        if (overShare(mouseX, mouseY))
            return List.of(Component.translatable("voidheart.page.share"));
        var mention = mentionAt(mouseX, mouseY);
        if (mention.isPresent())
            return List.of(mention.get().tooltip().copy().withColor(MUTED_COLOR));
        for (var hover : hovers)
        {
            if (!hover.bounds().contains(mouseX, mouseY))
                continue;
            if (hover.stack() != null)
                return Screen.getTooltipFromItem(Minecraft.getInstance(), hover.stack());
            return hover.lines();
        }
        return List.of();
    }

    /** The middle of the bundle drawn for this habit and crystal, for tests, or empty while it isn't drawn. */
    Optional<int[]> cellPosition(CrystalHabit habit, CrystalKind kind)
    {
        var bundle = CrystalBundles.bundleItem(kind, BundleSize.LARGE, habit);
        return hovers.stream().filter(hover -> hover.stack() != null && ItemStack.isSameItemSameComponents(hover.stack(), bundle)).findFirst()
                .map(hover -> new int[] { hover.bounds().x() + 8, hover.bounds().y() + 8 });
    }

    int[] closePosition()
    {
        return new int[] { close.x() + close.width() / 2, close.y() + close.height() / 2 };
    }
}
