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
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.LineBalance;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.amount;
import static net.voxelindustry.voidheart.compat.rei.EnergyRei.line;

/** What a line of stations takes to make a soldier, a page to each size of each form. */
public class SoldierLineCategory implements DisplayCategory<SoldierLineDisplay>
{
    private static final int      TEXT      = 0xFF404040;
    private static final int      TEXT_DARK = 0xFFBBBBBB;
    private static final int      LINE      = 10;
    private static final int      LINES     = 4;
    private static final int      TEXT_TOP  = 30;
    /** Where each slot stands: the score, what is used up, then what is kept for a better blood. */
    private static final int[]    SLOTS     = { 0, 28, 48, 90, 110 };
    private static final String[] TOLD      = { "score", "press", "vat", "quickened", "ichor" };

    @Override
    public CategoryIdentifier<? extends SoldierLineDisplay> getCategoryIdentifier()
    {
        return SoldierLineDisplay.CATEGORY;
    }

    @Override
    public Renderer getIcon()
    {
        return EntryStacks.of(FactoryContent.SCORE_DRUM);
    }

    @Override
    public Component getTitle()
    {
        return Component.translatable(MODID + ".rei.soldier");
    }

    @Override
    public List<Widget> setupDisplay(SoldierLineDisplay display, Rectangle bounds)
    {
        List<Widget> widgets = new ArrayList<>();
        int x = bounds.x + 8, y = bounds.y + 6;
        for (int slot = 0; slot < SLOTS.length; slot++)
        {
            var told = line("soldier." + TOLD[slot]).copy().withStyle(ChatFormatting.GRAY);
            widgets.add(Widgets.createSlot(new Point(x + SLOTS[slot], y)).entries(display.getInputEntries().get(slot).map(stack -> stack.copy().tooltip(told))).markInput());
        }
        var lines = lines(display);
        for (int index = 0; index < lines.size(); index++)
            widgets.add(Widgets.createLabel(new Point(x, bounds.y + TEXT_TOP + index * LINE), lines.get(index)).leftAligned().noShadow().color(TEXT, TEXT_DARK));
        return widgets;
    }

    private static List<Component> lines(SoldierLineDisplay display)
    {
        var size = display.size();
        var essence = AmalgamationOrganTile.essenceOf(display.form());
        var bled = EssenceRegistry.SUFFERING;
        int formed = LineBalance.essence(Station.PRESS, size) + LineBalance.essence(Station.KILN, size), drunk = LineBalance.essence(Station.VAT, size);
        var lines = new ArrayList<Component>();
        lines.add(tinted("soldier.essence", essence == bled ? formed + drunk : formed, essence));
        if (essence != bled)
            lines.add(tinted("soldier.essence", drunk, bled));
        lines.add(tinted("soldier.part", LineBalance.essence(Station.ARMS, size), essence));
        lines.add(line("soldier.energy", amount((long) LineBalance.energy(size) * Station.KILN.beats() * ScoreDrumTile.BEAT)));
        return lines;
    }

    private static Component tinted(String key, int amount, EssenceType essence)
    {
        return line(key, amount(amount), essence.named()).copy().withColor(ReiAspects.color(essence));
    }

    @Override
    public int getDisplayHeight()
    {
        return TEXT_TOP + LINES * LINE + 6;
    }

    @Override
    public int getDisplayWidth(SoldierLineDisplay display)
    {
        return 190;
    }
}
