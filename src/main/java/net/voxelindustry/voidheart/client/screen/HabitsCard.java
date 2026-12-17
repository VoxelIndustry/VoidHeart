package net.voxelindustry.voidheart.client.screen;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.VoidBeamRender;
import net.voxelindustry.voidheart.common.content.crystal.BundleSize;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalCradleTile;
import net.voxelindustry.voidheart.common.content.crystal.CrystalContent;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.crystal.HabitEffects;
import net.voxelindustry.voidheart.common.content.research.Constellation;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The card the pinned Chart of Habits leaves on the screen: each habit against the three crystals, a small bundle where the crystal takes the habit, and
 * the icon of the essence that teaches it beside its name. Beside a screen, a bundle shows its tooltip and a habit's name how it is grown. What the reader
 * has not yet found stays Unknown, as on the chart.
 */
final class HabitsCard
{
    static final int WIDTH = ResearchItemPage.CARD_WIDTH;

    private static final String KEY = MODID + ".guide.crystal_habits";

    private static final int PAD    = 5;
    private static final int HEADER = 20;
    private static final int ROW    = 12;
    private static final int CELL   = 11;
    private static final int GAP    = 4;
    private static final int LINE   = 10;
    private static final int ICON   = 9;
    private static final int INNER  = WIDTH - 2 * PAD;
    /** The crystals' columns, right of the habits' names. */
    private static final int COLUMNS = 3 * (CELL + 2);
    /** An item drawn into a cell, shrunk from its 16 units. */
    private static final float ITEM_SCALE = 10 / 16F;

    private static final int CARD_COLOR  = 0xE00B0810;
    private static final int RULE_COLOR  = 0xFF4A3860;
    private static final int ROW_RULE    = 0xFF2A2036;
    private static final int TEXT_COLOR  = 0xFFEDE6FF;
    private static final int MUTED_COLOR = 0xFFA899BC;
    private static final int ICON_HOVER  = 0xFFEDE6FF;
    private static final int BARE_CELL   = 0xFF241E2C;
    private static final int CELL_PLATE  = 0xFF3A3346;

    /** The chart as the reader knows it. */
    record Model(List<Column> columns, List<Row> rows)
    {
    }

    /** A crystal heading its column, or the constellation hiding it. */
    record Column(CrystalKind kind, @Nullable Constellation concealed)
    {
    }

    /**
     * A habit's row.
     *
     * @param known      whether the research letting it settle is in sight
     * @param hiddenIn   the constellation of that research while it is hidden, or null to show no sigil
     * @param settlesWith the research letting it settle, named as the reader knows it
     */
    record Row(CrystalHabit habit, boolean known, @Nullable Constellation hiddenIn, @Nullable Component settlesWith)
    {
    }

    private record Hover(ResearchItemPage.Rect bounds, @Nullable ItemStack stack, List<Component> lines)
    {
    }

    private final List<Hover> hovers = new ArrayList<>();
    private ResearchItemPage.Rect pin = new ResearchItemPage.Rect(0, 0, 0, 0);

    static int height(Model model, @Nullable Component footer, Font font)
    {
        int height = HEADER + PAD + ROW + 2 + model.rows().size() * ROW + PAD;
        if (footer != null)
            height += GAP + font.split(footer, INNER).size() * LINE;
        return height;
    }

    /**
     * @param footer a line under the rows, or null
     * @param mouseX where the cursor stands, to light the pin's mark under it, or -1 where nothing can press it
     * @return the card's height
     */
    int extract(GuiGraphicsExtractor graphics, Font font, int x, int y, int maxHeight, Model model, @Nullable Component footer, int mouseX, int mouseY)
    {
        hovers.clear();
        int height = Math.min(maxHeight, height(model, footer, font));
        int right = x + WIDTH;
        int bottom = y + height - PAD;
        graphics.fill(x, y, right, y + height, CARD_COLOR);
        graphics.outline(x, y, WIDTH, height, RULE_COLOR);

        graphics.fill(x + PAD - 2, y + 2, x + PAD + 14, y + 18, ResearchItemPage.SLOT_PLATE);
        graphics.item(new ItemStack(CrystalContent.CRYSTAL_CRADLE), x + PAD - 2, y + 2);
        int titleX = x + PAD + 18;
        int pinX = right - PAD - ICON;
        var title = Component.translatable(KEY);
        graphics.text(font, Language.getInstance().getVisualOrder(font.substrByWidth(title, pinX - 3 - titleX)), titleX, y + 6, TEXT_COLOR, false);
        pin = new ResearchItemPage.Rect(pinX - 2, y + 3, ICON + 4, ICON + 4);
        int pinTint = pin.contains(mouseX, mouseY) ? ICON_HOVER : ResearchScreen.FRONTIER_COLOR;
        graphics.blit(RenderPipelines.GUI_TEXTURED, ResearchMapView.SPRITES, pinX, y + 5, ResearchItemPage.PIN_U, ResearchItemPage.ICON_V, ICON, ICON,
                ResearchMapView.ATLAS, ResearchMapView.ATLAS, pinTint);
        graphics.fill(x + 1, y + HEADER - 1, right - 1, y + HEADER, RULE_COLOR);

        int inner = x + PAD;
        int columnsX = inner + INNER - COLUMNS;
        int top = y + HEADER + PAD;
        int footerRoom = footer == null ? 0 : GAP + font.split(footer, INNER).size() * LINE;
        int rowsBottom = bottom - footerRoom;

        for (var column : model.columns())
        {
            var bounds = cell(columnsX, column.kind(), top);
            if (column.concealed() != null)
            {
                graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), BARE_CELL);
                hovers.add(new Hover(bounds, null, List.of(Component.translatable("voidheart.research.link.unknown"))));
                continue;
            }
            item(graphics, new ItemStack(CrystalBundles.shard(column.kind())), bounds);
            hovers.add(new Hover(bounds, null, List.of(Component.translatable(KEY + ".crystal." + column.kind().getSerializedName()),
                    Component.translatable(KEY + ".crystal." + column.kind().getSerializedName() + ".nature").withColor(MUTED_COLOR))));
        }
        top += ROW;
        graphics.fill(inner, top, inner + INNER, top + 1, RULE_COLOR);
        top += 2;

        for (int index = 0; index < model.rows().size(); index++)
        {
            // Short of room, the last rows give way
            if (top + ROW > rowsBottom + 1)
                break;
            var row = model.rows().get(index);
            extractRow(graphics, font, model, row, inner, columnsX, top);
            top += ROW;
            if (index < model.rows().size() - 1 && top + ROW <= rowsBottom + 1)
                graphics.fill(inner, top - 1, columnsX - 2, top, ROW_RULE);
        }

        if (footer != null)
        {
            int footerY = Math.max(top + GAP, bottom - footerRoom + GAP);
            for (var line : font.split(footer, INNER))
            {
                if (footerY + LINE > bottom + 1)
                    break;
                graphics.text(font, line, inner, footerY, MUTED_COLOR, false);
                footerY += LINE;
            }
        }
        return height;
    }

    private void extractRow(GuiGraphicsExtractor graphics, Font font, Model model, HabitsCard.Row row, int x, int columnsX, int y)
    {
        var nameBounds = new ResearchItemPage.Rect(x, y, columnsX - 2 - x, ROW);
        if (!row.known())
        {
            int textX = x;
            if (row.hiddenIn() != null)
            {
                ResearchMapView.sigil(graphics, row.hiddenIn(), x, y + (ROW - ResearchMapView.SIGIL_SIZE) / 2, 255);
                textX += ResearchMapView.SIGIL_SIZE + ResearchMapView.SIGIL_GAP;
            }
            graphics.text(font, Component.translatable("voidheart.research.link.unknown"), textX, y + 2, MUTED_COLOR, false);
            hovers.add(new Hover(nameBounds, null, List.of(Component.translatable("voidheart.research.link.unknown"))));
            for (var column : model.columns())
            {
                var bounds = cell(columnsX, column.kind(), y);
                graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), BARE_CELL);
            }
            return;
        }

        var essence = CrystalCradleTile.essenceOf(row.habit());
        Component name = HabitEffects.name(row.habit());
        if (essence != null && essence.iconText() != null)
            name = Component.empty().append(essence.iconText()).append(" ").append(name);
        graphics.text(font, Language.getInstance().getVisualOrder(font.substrByWidth(name, nameBounds.width())), x, y + 2, TEXT_COLOR, false);
        var lines = new ArrayList<Component>();
        lines.add(HabitEffects.name(row.habit()).withStyle(ChatFormatting.BOLD));
        lines.add(Component.translatable(KEY + ".source." + row.habit().getSerializedName()).withColor(MUTED_COLOR));
        if (essence != null)
            lines.add(Component.translatable(KEY + ".essence", essence.named().withColor(VoidBeamRender.aspectColor(essence))).withColor(MUTED_COLOR));
        if (row.settlesWith() != null)
            lines.add(Component.translatable(KEY + ".research", row.settlesWith()).withColor(MUTED_COLOR));
        hovers.add(new Hover(nameBounds, null, lines));

        for (var column : model.columns())
        {
            var bounds = cell(columnsX, column.kind(), y);
            if (column.concealed() != null)
            {
                graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), BARE_CELL);
                hovers.add(new Hover(bounds, null, List.of(Component.translatable("voidheart.research.link.unknown"))));
                continue;
            }
            if (!row.habit().takenBy(column.kind()))
            {
                graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), BARE_CELL);
                hovers.add(new Hover(bounds, null, List.of(Component.translatable(KEY + ".never",
                        Component.translatable(KEY + ".crystal." + column.kind().getSerializedName()), HabitEffects.name(row.habit())).withColor(MUTED_COLOR))));
                continue;
            }
            var bundle = CrystalBundles.bundleItem(column.kind(), BundleSize.LARGE, row.habit());
            item(graphics, bundle, bounds);
            hovers.add(new Hover(bounds, bundle, List.of()));
        }
    }

    private static ResearchItemPage.Rect cell(int columnsX, CrystalKind kind, int y)
    {
        return new ResearchItemPage.Rect(columnsX + kind.ordinal() * (CELL + 2), y, CELL, CELL);
    }

    private static void item(GuiGraphicsExtractor graphics, ItemStack stack, ResearchItemPage.Rect bounds)
    {
        graphics.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), CELL_PLATE);
        graphics.pose().pushMatrix();
        graphics.pose().translate(bounds.x() + (bounds.width() - 16 * ITEM_SCALE) / 2, bounds.y() + (bounds.height() - 16 * ITEM_SCALE) / 2);
        graphics.pose().scale(ITEM_SCALE);
        graphics.item(stack, 0, 0);
        graphics.pose().popMatrix();
    }

    boolean overPin(double mouseX, double mouseY)
    {
        return pin.contains(mouseX, mouseY);
    }

    int[] pinPosition()
    {
        return new int[] { pin.x() + pin.width() / 2, pin.y() + pin.height() / 2 };
    }

    /** The middle of the bundle drawn for this habit and crystal as last drawn, for tests, or null while it isn't drawn. */
    int @Nullable [] cellPosition(CrystalHabit habit, CrystalKind kind)
    {
        var bundle = CrystalBundles.bundleItem(kind, BundleSize.LARGE, habit);
        return hovers.stream().filter(hover -> hover.stack() != null && ItemStack.isSameItemSameComponents(hover.stack(), bundle)).findFirst()
                .map(hover -> new int[] { hover.bounds().x() + hover.bounds().width() / 2, hover.bounds().y() + hover.bounds().height() / 2 }).orElse(null);
    }

    /** What the cursor stands over: the pin, a bundle's own tooltip, a crystal, or how a habit is grown. */
    List<Component> tooltip(double mouseX, double mouseY)
    {
        if (pin.contains(mouseX, mouseY))
            return List.of(Component.translatable(MODID + ".page.unpin"));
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

    /**
     * The chart as a reader knows it, the same as the guide shows it.
     *
     * @param known     whether a habit's row is in sight
     * @param hiddenIn  the constellation shown for a hidden row, or null for none
     * @param concealed the constellation hiding a crystal, or null once it is known
     * @param settles   the research a known habit settles with, named
     */
    static Model of(java.util.function.Predicate<CrystalHabit> known, java.util.function.Function<CrystalHabit, @Nullable Constellation> hiddenIn,
                    java.util.function.Function<CrystalKind, @Nullable Constellation> concealed, java.util.function.Function<CrystalHabit, @Nullable Component> settles)
    {
        var columns = new ArrayList<Column>();
        for (var kind : CrystalKind.values())
            columns.add(new Column(kind, concealed.apply(kind)));
        var rows = new ArrayList<Row>();
        for (var habit : CrystalHabitsGuide.HABITS)
        {
            boolean shown = known.test(habit);
            rows.add(new Row(habit, shown, shown ? null : hiddenIn.apply(habit), shown ? settles.apply(habit) : null));
        }
        return new Model(columns, rows);
    }
}
