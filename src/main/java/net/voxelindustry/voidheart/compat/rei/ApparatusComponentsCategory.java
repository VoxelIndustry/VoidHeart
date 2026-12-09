package net.voxelindustry.voidheart.compat.rei;

import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The components a Shielding Apparatus takes, in rows under its three tiers as catalysts. Each slot's tooltip gives what the piece adds and its shape.
 */
public class ApparatusComponentsCategory implements DisplayCategory<ApparatusComponentsDisplay>
{
    public static final CategoryIdentifier<ApparatusComponentsDisplay> IDENTIFIER = ApparatusComponentsDisplay.CATEGORY;

    private static final int PER_ROW = 8;
    private static final int SLOT    = 18;

    @Override
    public CategoryIdentifier<? extends ApparatusComponentsDisplay> getCategoryIdentifier()
    {
        return IDENTIFIER;
    }

    @Override
    public Renderer getIcon()
    {
        return EntryStacks.of(VoidHeartItems.LESSER_SHIELDING_APPARATUS);
    }

    @Override
    public Component getTitle()
    {
        return Component.translatable(MODID + ".rei.apparatus_components");
    }

    @Override
    public List<Widget> setupDisplay(ApparatusComponentsDisplay display, Rectangle bounds)
    {
        List<Widget> widgets = new ArrayList<>();
        var inputs = display.getInputEntries();
        int x0 = bounds.getCenterX() - PER_ROW * SLOT / 2 + 1;
        int y0 = bounds.y + 6;
        for (int i = 0; i < inputs.size(); i++)
            widgets.add(Widgets.createSlot(new Point(x0 + i % PER_ROW * SLOT, y0 + i / PER_ROW * SLOT)).entries(inputs.get(i)).markInput());
        return widgets;
    }

    @Override
    public int getDisplayHeight()
    {
        int rows = Math.ceilDiv(VoidHeartItems.APPARATUS_COMPONENTS.size(), PER_ROW);
        return rows * SLOT + 12;
    }

    @Override
    public int getDisplayWidth(ApparatusComponentsDisplay display)
    {
        return PER_ROW * SLOT + 12;
    }
}
