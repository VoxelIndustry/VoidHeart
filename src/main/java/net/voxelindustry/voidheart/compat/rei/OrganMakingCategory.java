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
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What the Amalgamation Organ makes with, a page each: a frame and what it asks of the organ, a part's reagent and what it weighs, a blood and what it
 * carries. A frame or a part shows the creature it gives in a jar.
 */
public class OrganMakingCategory implements DisplayCategory<OrganMakingDisplay>
{
    public static final CategoryIdentifier<OrganMakingDisplay> IDENTIFIER = OrganMakingDisplay.CATEGORY;

    private static final int TEXT       = 0xFF404040;
    private static final int TEXT_DARK  = 0xFFBBBBBB;
    private static final int TITLE      = 0xFF8A2E3C;
    private static final int TITLE_DARK = 0xFFE08A96;
    private static final int LINE       = 10;
    private static final int TEXT_TOP   = 30;
    private static final int LINES      = 5;

    @Override
    public CategoryIdentifier<? extends OrganMakingDisplay> getCategoryIdentifier()
    {
        return IDENTIFIER;
    }

    @Override
    public Renderer getIcon()
    {
        return EntryStacks.of(AbominationContent.AMALGAMATION_ORGAN);
    }

    @Override
    public Component getTitle()
    {
        return Component.translatable(MODID + ".rei.organ");
    }

    @Override
    public List<Widget> setupDisplay(OrganMakingDisplay display, Rectangle bounds)
    {
        List<Widget> widgets = new ArrayList<>();
        int x = bounds.x + 8;
        int y = bounds.y + 6;
        widgets.add(Widgets.createSlot(new Point(x, y)).entries(display.getInputEntries().getFirst()).markInput());
        if (!display.getOutputEntries().isEmpty())
        {
            widgets.add(Widgets.createArrow(new Point(x + 26, y)));
            widgets.add(Widgets.createResultSlotBackground(new Point(x + 60, y)));
            widgets.add(Widgets.createSlot(new Point(x + 60, y)).entries(display.getOutputEntries().getFirst()).disableBackground().markOutput());
        }

        var lines = lines(display.subject());
        for (int index = 0; index < lines.size(); index++)
        {
            boolean title = index == 0 && !display.subject().startsWith("frame/");
            widgets.add(Widgets.createLabel(new Point(x, bounds.y + TEXT_TOP + index * LINE), lines.get(index)).leftAligned().noShadow()
                    .color(title ? TITLE : TEXT, title ? TITLE_DARK : TEXT_DARK));
        }
        return widgets;
    }

    private static List<Component> lines(String subject)
    {
        var parts = subject.split("/");
        return switch (parts[0])
        {
            case "frame" -> frame(FrameSize.valueOf(parts[1].toUpperCase(Locale.ROOT)), java.util.Objects.requireNonNull(FrameForm.byId(net.minecraft.resources.Identifier.parse(parts[2]))));
            case "part" -> part(OrganMakingDisplay.part(parts[1]));
            default -> blood(BloodTier.valueOf(parts[1].toUpperCase(Locale.ROOT)));
        };
    }

    private static List<Component> frame(FrameSize size, FrameForm form)
    {
        var essence = AmalgamationOrganTile.essenceOf(form);
        return List.of(
                line("organ.ranks", size.ranks(), size.slots()),
                line("organ.blood", AbominationBalance.baseBlood(size)),
                Component.translatable(MODID + ".rei.organ.essence", AbominationBalance.essence(size), essence.named()).withColor(ReiAspects.color(essence)),
                line("organ.hymn", AbominationBalance.hymnTicks(size) / 20),
                line(size == FrameSize.SMALL ? "organ.bloods.any" : "organ.bloods.bottled"));
    }

    private static List<Component> part(AbominationPart part)
    {
        if (part == AbominationPart.GRAFT)
            return List.of(
                    Component.translatable(part.translationKey()),
                    line("organ.graft_weight", net.voxelindustry.voidheart.common.content.abomination.GraftRules.HEAVY_STRAIN),
                    line("organ.graft_forms"),
                    researched(part.research()));
        return List.of(
                Component.translatable(part.translationKey()),
                line("organ.weight", part.weight()),
                researched(part.research()));
    }

    private static List<Component> blood(BloodTier blood)
    {
        var name = Component.translatable(MODID + ".blood." + OrganMakingDisplay.name(blood));
        var budget = line("organ.budget", AbominationBalance.budget(blood));
        if (blood == BloodTier.MAKER)
            return List.of(name, budget, line("organ.bled"));
        return List.of(name, budget, line("organ.bottle", AbominationBalance.BOTTLE_DRAUGHTS), researched(Identifier.fromNamespaceAndPath(MODID, blood == BloodTier.QUICKENED ? "quickened_blood" : "ichor")));
    }

    private static Component researched(Identifier research)
    {
        return Component.translatable(MODID + ".research.locked", Component.translatable("research." + research.getNamespace() + "." + research.getPath()));
    }

    private static Component line(String key, Object... args)
    {
        return Component.translatable(MODID + ".rei." + key, args);
    }

    @Override
    public int getDisplayHeight()
    {
        return TEXT_TOP + LINES * LINE + 4;
    }

    @Override
    public int getDisplayWidth(OrganMakingDisplay display)
    {
        return 190;
    }
}
