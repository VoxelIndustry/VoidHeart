package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BipedArms;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.MakingIngredients;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/** What lies in which slot of each station, and what a design asks of it. */
public final class StationStock
{
    public static final int MOST_SLOTS = StationGeometry.MOULD_COLUMNS * StationGeometry.MOULD_ROWS;

    private static final int PRESS_SLOTS = 3, FLESH = 0, VOID_CLOT = 1, GILDED_CLOT = 2, VAT_SLOTS = 3;
    /** An Armoury's places for weapons, and the shields' after them. */
    public static final int WEAPONS = 6, SHIELDS = 3;

    private StationStock()
    {
    }

    public static int slots(Station station)
    {
        return switch (station)
        {
            case DRUM -> ScoreDrumTile.SCORES;
            case PRESS -> PRESS_SLOTS;
            case VAT -> VAT_SLOTS;
            case ARMS -> MOST_SLOTS;
            case ARMOURY -> WEAPONS + SHIELDS;
            case KILN -> 0;
        };
    }

    /** Where among a rack's moulds that of one of a design's parts hangs, or -1. */
    public static int mouldOf(List<ItemStack> moulds, AbominationDesign design, AbominationPart part)
    {
        for (int i = 0; i < moulds.size(); i++)
            if (MakingIngredients.pays(design, part, moulds.get(i)))
                return i;
        return -1;
    }

    /** Whether a slot keeps one thing for good rather than what is used up. */
    public static boolean keepsOne(Station station, int slot)
    {
        return station == Station.DRUM || station == Station.ARMS || station == Station.VAT && slot != FLESH;
    }

    /** Whether an item may lie in a slot beside what the station holds already, which is never two of a kind. */
    public static boolean mayLie(Station station, List<ItemStack> held, int slot, ItemStack stack)
    {
        if (slot >= slots(station))
            return false;
        return switch (station)
        {
            case DRUM -> SoldierScoreItem.written(stack) != null;
            case PRESS -> Arrays.stream(FrameForm.values()).anyMatch(form -> stack.is(MakingIngredients.remains(form))) && alone(held, slot, stack);
            case VAT -> stack.is(switch (slot)
            {
                case FLESH -> Items.ROTTEN_FLESH;
                case VOID_CLOT -> AbominationContent.VOID_CLOT;
                default -> AbominationContent.GILDED_CLOT;
            });
            case ARMS -> AbominationPart.ofReagent(stack) != null && alone(held, slot, stack);
            case ARMOURY -> slot < WEAPONS ? HeldArms.isWeapon(stack) : BipedArms.isShield(stack);
            case KILN -> false;
        };
    }

    private static boolean alone(List<ItemStack> held, int slot, ItemStack stack)
    {
        for (int other = 0; other < held.size(); other++)
            if (other != slot && !held.get(other).isEmpty() && same(held.get(other), stack))
                return false;
        return true;
    }

    /** Two reagents of one part make one mould, but for scions, whose strains are each a part of their own. */
    private static boolean same(ItemStack one, ItemStack other)
    {
        var part = AbominationPart.ofReagent(one);
        return part == null || part == AbominationPart.GRAFT ? ItemStack.isSameItemSameComponents(one, other) : part.equals(AbominationPart.ofReagent(other));
    }

    /** Whether a body of this design is made with some of it here. */
    public static boolean asks(Station station, AbominationDesign design, ItemStack stack)
    {
        return switch (station)
        {
            case DRUM, KILN -> false;
            case PRESS -> stack.is(MakingIngredients.remains(design.form()));
            case VAT -> stack.is(Items.ROTTEN_FLESH) || culture(design.blood()) != null && stack.is(culture(design.blood()));
            case ARMS -> design.parts().stream().anyMatch(part -> MakingIngredients.pays(design, part, stack));
            case ARMOURY -> design.biped() && (HeldArms.isWeapon(stack) || BipedArms.isShield(stack));
        };
    }

    /** The clot a blood is grown from in the vat, or null for the plainest, which needs none. */
    public static @Nullable Item culture(BloodTier blood)
    {
        return switch (blood)
        {
            case MAKER -> null;
            case QUICKENED -> AbominationContent.VOID_CLOT;
            case ICHOR -> AbominationContent.GILDED_CLOT;
        };
    }

    public static @Nullable EssenceType essence(Station station, AbominationDesign design)
    {
        return switch (station)
        {
            case DRUM, ARMOURY -> null;
            case VAT -> EssenceRegistry.SUFFERING;
            case PRESS, ARMS, KILN -> AmalgamationOrganTile.essenceOf(design.form());
        };
    }

    /** What a station uses up of items on a body, or null for nothing. */
    public static @Nullable Item stuff(Station station, AbominationDesign design)
    {
        return switch (station)
        {
            case PRESS -> MakingIngredients.remains(design.form());
            case VAT -> Items.ROTTEN_FLESH;
            case DRUM, ARMS, ARMOURY, KILN -> null;
        };
    }

    public static int stuffFor(Station station, AbominationDesign design)
    {
        return switch (station)
        {
            case PRESS -> LineBalance.bulk(design.size());
            case VAT -> LineBalance.flesh(design.size());
            case DRUM, ARMS, ARMOURY, KILN -> 0;
        };
    }
}
