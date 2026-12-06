package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorModuleItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import org.jspecify.annotations.Nullable;

/**
 * The items a slate is set into at the Graving Table: the Rune Staff, weapons, armor pieces and the Void Armor's Rune Mount. Each keeps the slate's rune, and
 * all but the mount a charge of its element: a mount's rune is paid from the frame it is set in.
 */
public final class RuneHolders
{
    /** The carriers a bare slate may be meant for, in the order its trigger is matched against them. */
    private static final RuneCarrier[] SLATE_CARRIERS = {RuneCarrier.STAFF, RuneCarrier.WEAPON, RuneCarrier.ARMOR, RuneCarrier.BODY, RuneCarrier.FACE};

    private RuneHolders()
    {
    }

    /**
     * The carrier an item is, or null when no slate can be set into it.
     */
    public static @Nullable RuneCarrier carrierOf(ItemStack stack)
    {
        if (stack.isEmpty())
            return null;
        if (stack.getItem() instanceof RuneStaffItem)
            return RuneCarrier.STAFF;
        if (stack.is(VoidHeartTags.RUNE_WEAPONS))
            return RuneCarrier.WEAPON;
        if (stack.is(VoidHeartTags.RUNE_ARMOR))
            return RuneCarrier.ARMOR;
        if (stack.getItem() instanceof ArmorModuleItem module && module.module() == ArmorModule.RUNE_MOUNT)
            return RuneCarrier.VOID_ARMOR;
        return null;
    }

    /**
     * The rune of the slate set in the item, or null when none is or the item carries nothing.
     */
    public static @Nullable Rune rune(ItemStack stack)
    {
        var carrier = carrierOf(stack);
        if (carrier == null)
            return null;
        var rune = stack.get(VoidHeartDataComponents.RUNE);
        return rune != null && rune.slate().fitsWithin(carrier.largest()) ? rune : null;
    }

    public static @Nullable Glyph element(ItemStack stack)
    {
        var rune = rune(stack);
        return rune == null ? null : rune.single(GlyphRole.ELEMENT).orElse(null);
    }

    /**
     * The essence of its rune's element an item can hold.
     */
    public static int capacity(RuneCarrier carrier)
    {
        return switch (carrier)
        {
            case WEAPON -> RuneBalance.WEAPON_CHARGE;
            case ARMOR -> RuneBalance.ARMOR_CHARGE;
            case VOID_ARMOR -> 0;
            default -> RuneBalance.STAFF_CHARGE;
        };
    }

    /**
     * Whether the item keeps a charge of its own that a Rune Pedestal refills: everything a slate is set into but a Rune Mount.
     */
    public static boolean keepsCharge(ItemStack stack)
    {
        return capacity(stack) > 0;
    }

    /**
     * The essence of its rune's element an item can hold. A staff holds more the more each cast of its rune draws, a litany's included.
     */
    public static int capacity(ItemStack stack)
    {
        var carrier = carrierOf(stack);
        if (carrier == null)
            return 0;
        var rune = carrier == RuneCarrier.STAFF ? rune(stack) : null;
        if (rune == null)
            return capacity(carrier);
        return RuneBalance.staffCapacity(Math.max(RuneBalance.castCost(rune), Litanies.demand(rune)));
    }

    public static int charge(ItemStack stack)
    {
        var element = element(stack);
        var charge = stack.get(VoidHeartDataComponents.RUNE_CHARGE);
        return element == null || charge == null ? 0 : charge.amountFor(element);
    }

    public static void setCharge(ItemStack stack, Glyph element, int amount)
    {
        stack.set(VoidHeartDataComponents.RUNE_CHARGE, new RuneCharge(element, Math.clamp(amount, 0, capacity(stack))));
    }

    /**
     * Takes a cost from the charge held. What a lighter slate or a cheaper star left above the capacity stays, spent down rather than cut off.
     */
    public static void spendCharge(ItemStack stack, Glyph element, int cost)
    {
        stack.set(VoidHeartDataComponents.RUNE_CHARGE, new RuneCharge(element, Math.max(0, charge(stack) - cost)));
    }

    /**
     * The carrier a bare slate is read against: the first that offers its trigger, or the staff when it has none, which needs none.
     */
    public static RuneCarrier meantFor(Rune rune)
    {
        var trigger = rune.single(GlyphRole.TRIGGER).orElse(null);
        if (trigger != null)
            for (var carrier : SLATE_CARRIERS)
                if (carrier.triggers().contains(trigger))
                    return carrier;
        return RuneCarrier.STAFF;
    }

    /**
     * Whether runes of this element keep a charge. Offering keeps none: it is paid in its user's experience as it gives.
     */
    public static boolean holdsCharge(@Nullable Glyph element)
    {
        return element != null && element != Glyph.OFFERING;
    }

    /**
     * How full an item's charge is, in words for its tooltip, or that it is paid in what its user gives up.
     */
    public static String fillWord(ItemStack stack)
    {
        if (element(stack) == Glyph.OFFERING)
            return "given";
        int capacity = capacity(stack);
        float fill = capacity == 0 ? 0 : charge(stack) / (float) capacity;
        return fill <= 0 ? "spent" : fill < 0.25F ? "low" : fill < 0.75F ? "holds" : "brims";
    }
}
