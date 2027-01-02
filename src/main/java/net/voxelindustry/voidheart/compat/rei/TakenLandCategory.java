package net.voxelindustry.voidheart.compat.rei;

import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateContent;
import net.voxelindustry.voidheart.common.content.conquest.portal.SpoilOdds;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.amount;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.line;

/** What each kind of land pays once it is steeped, what its people's seats add to it, and what a champion and a hauled world leave. */
public class TakenLandCategory implements DisplayCategory<TakenLandDisplay>
{
    private static final int TEXT       = 0xFF404040;
    private static final int TEXT_DARK  = 0xFFBBBBBB;
    private static final int TITLE      = 0xFF8A2E3C;
    private static final int TITLE_DARK = 0xFFE08A96;
    private static final int PER_ROW    = 9;
    private static final int SLOT       = 18;
    private static final int LINE       = 10;
    private static final int LINES      = 4;
    private static final int TEXT_TOP   = 6;
    private static final int SLOTS_TOP  = TEXT_TOP + LINES * LINE + 3;
    private static final int ROWS       = 2;

    @Override
    public CategoryIdentifier<? extends TakenLandDisplay> getCategoryIdentifier()
    {
        return TakenLandDisplay.CATEGORY;
    }

    @Override
    public Renderer getIcon()
    {
        return EntryStacks.of(GateContent.CORE);
    }

    @Override
    public Component getTitle()
    {
        return Component.translatable(MODID + ".rei.taken");
    }

    @Override
    public List<Widget> setupDisplay(TakenLandDisplay display, Rectangle bounds)
    {
        List<Widget> widgets = new ArrayList<>();
        int x = bounds.x + 8;
        var lines = lines(display.subject());
        for (int index = 0; index < lines.size(); index++)
            widgets.add(Widgets.createLabel(new Point(x, bounds.y + TEXT_TOP + index * LINE), lines.get(index)).leftAligned().noShadow()
                    .color(index == 0 ? TITLE : TEXT, index == 0 ? TITLE_DARK : TEXT_DARK));
        var pays = display.pays();
        for (int index = 0; index < pays.size(); index++)
        {
            var paid = pays.get(index);
            var shown = new ItemStack(BuiltInRegistries.ITEM.getValue(paid.item()), paid.most());
            widgets.add(Widgets.createSlot(new Point(x + index % PER_ROW * SLOT, bounds.y + SLOTS_TOP + index / PER_ROW * SLOT))
                    .entry(EntryStacks.of(shown).tooltip(odds(paid))).markOutput());
        }
        return widgets;
    }

    private static List<Component> odds(SpoilOdds paid)
    {
        var told = new ArrayList<Component>();
        if (paid.least() < paid.most())
            told.add(line("taken.count", paid.least(), paid.most()).copy().withStyle(ChatFormatting.GRAY));
        if (paid.odds() < 1)
            told.add(line("taken.odds", percent(paid.odds())).copy().withStyle(ChatFormatting.GRAY));
        return told;
    }

    private static String percent(float odds)
    {
        return odds < 0.01F ? String.format(Locale.ROOT, "%.1f", odds * 100) : Integer.toString(Math.round(odds * 100));
    }

    private static List<Component> lines(String subject)
    {
        if (subject.startsWith(TakenLandDisplay.LAND))
        {
            var kind = subject.substring(TakenLandDisplay.LAND.length());
            var lacks = Land.valueOf(kind.toUpperCase(Locale.ROOT)).lacks();
            return List.of(Component.translatable(MODID + ".adrift.land." + kind), line("taken.drinks", lacks.named()), line("taken.pays", GateBalance.PAYS),
                    line("taken.pace"));
        }
        if (subject.startsWith(TakenLandDisplay.SITE))
            return List.of(line("taken." + subject.replace('/', '.')), line("taken.site"), line("taken.pays", GateBalance.PAYS), line("taken.pace"));
        if (subject.equals(TakenLandDisplay.CHAMPION))
            return List.of(line("taken.champion"), line("taken.champion.desc"));
        var lines = new ArrayList<Component>();
        lines.add(line("taken.haul"));
        for (var size : WorldSize.values())
            lines.add(line("taken.haul." + size.name().toLowerCase(Locale.ROOT), HaulBalance.gives(size), amount(HaulBalance.asks(size))));
        return lines;
    }

    @Override
    public int getDisplayHeight()
    {
        return SLOTS_TOP + ROWS * SLOT + 6;
    }

    @Override
    public int getDisplayWidth(TakenLandDisplay display)
    {
        return PER_ROW * SLOT + 36;
    }
}
