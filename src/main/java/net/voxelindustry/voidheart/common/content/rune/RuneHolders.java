package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorModuleItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The items a slate is set into at the Graving Table: the Rune Staff, weapons, armor pieces and the Void Armor's Rune Mount and Assault Staff. Each keeps the
 * slate's rune, and all but the frame's pieces a charge of its element: theirs is paid from the frame they are set in.
 */
public final class RuneHolders
{
    /** The mod's own carriers a bare slate may be meant for, in the order its trigger is matched against them, before addons' own. */
    private static final RuneCarrier[] SLATE_CARRIERS = {RuneCarrier.STAFF, RuneCarrier.WEAPON, RuneCarrier.ARMOR, RuneCarrier.BODY, RuneCarrier.FACE};

    /** A carrier's id as an item names it, where one without a namespace is the mod's own. */
    public static final Codec<Identifier> CARRIER_ID_CODEC = Codec.STRING.comapFlatMap(RuneHolders::readCarrierId,
            id -> id.getNamespace().equals(MODID) ? id.getPath() : id.toString());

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
        // An item naming a carrier is that carrier, unless the addon naming it is gone. Only a staff, weapon, armor piece or addon's carrier may be named:
        // the rest are a frame's modules, the body and the world
        var named = VoidHeartDataComponents.RUNE_CARRIER == null ? null : stack.get(VoidHeartDataComponents.RUNE_CARRIER);
        if (named != null)
        {
            var carrier = RuneCarrier.byId(named);
            if (carrier != null && nameable(carrier))
                return carrier;
        }
        if (stack.getItem() instanceof RuneStaffItem)
            return RuneCarrier.STAFF;
        if (stack.is(VoidHeartTags.RUNE_WEAPONS))
            return RuneCarrier.WEAPON;
        if (stack.is(VoidHeartTags.RUNE_ARMOR))
            return RuneCarrier.ARMOR;
        if (stack.getItem() instanceof ArmorModuleItem module && module.module() == ArmorModule.RUNE_MOUNT)
            return RuneCarrier.VOID_ARMOR;
        if (stack.getItem() instanceof ArmorModuleItem module && module.module() == ArmorModule.ASSAULT_STAFF)
            return RuneCarrier.ASSAULT_STAFF;
        for (var carrier : RuneCarrier.all())
            if (carrier.items() != null && stack.is(carrier.items()))
                return carrier;
        return null;
    }

    /** Whether an item may name the carrier as its own through {@link VoidHeartDataComponents#RUNE_CARRIER}. */
    public static boolean nameable(RuneCarrier carrier)
    {
        return carrier.kind() == null || carrier == RuneCarrier.STAFF || carrier == RuneCarrier.WEAPON || carrier == RuneCarrier.ARMOR;
    }

    private static DataResult<Identifier> readCarrierId(String name)
    {
        var id = Identifier.tryParse(name.contains(":") ? name : MODID + ":" + name);
        return id == null ? DataResult.error(() -> "Not a rune carrier's id: " + name) : DataResult.success(id);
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
        return carrier.charge();
    }

    /**
     * Whether the item keeps a charge of its own that a Rune Pedestal refills: everything a slate is set into but a Rune Mount.
     */
    public static boolean keepsCharge(ItemStack stack)
    {
        return capacity(stack) > 0;
    }

    /**
     * The essence of its rune's element an item can hold. A staff, weapon or armor piece holds more the more each answer of its rune draws, a staff's litany
     * included.
     */
    public static int capacity(ItemStack stack)
    {
        var carrier = carrierOf(stack);
        if (carrier == null)
            return 0;
        var rune = carrier == RuneCarrier.STAFF || carrier == RuneCarrier.WEAPON || carrier == RuneCarrier.ARMOR ? rune(stack) : null;
        if (rune == null)
            return capacity(carrier);
        return capacity(carrier, rune);
    }

    /**
     * What a staff, weapon or armor piece holds for this rune, sized by what each answer draws; any other carrier holds its flat charge.
     */
    public static int capacity(RuneCarrier carrier, Rune rune)
    {
        if (carrier == RuneCarrier.STAFF)
            return RuneBalance.staffCapacity(Math.max(RuneBalance.castCost(rune), Litanies.demand(rune)));
        if (carrier == RuneCarrier.WEAPON)
            return RuneBalance.weaponCapacity(RuneBalance.castCost(rune));
        if (carrier == RuneCarrier.ARMOR)
            return RuneBalance.armorCapacity(RuneBalance.armorCost(rune));
        return capacity(carrier);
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
        {
            for (var carrier : SLATE_CARRIERS)
                if (carrier.triggers().contains(trigger))
                    return carrier;
            for (var carrier : RuneCarrier.all())
                if (carrier.kind() == null && carrier.triggers().contains(trigger))
                    return carrier;
        }
        return RuneCarrier.STAFF;
    }

    /**
     * Whether runes of this element keep a charge. Every element does.
     */
    public static boolean holdsCharge(@Nullable Glyph element)
    {
        return element != null;
    }

    /**
     * How full an item's charge is, in words for its tooltip.
     */
    public static String fillWord(ItemStack stack)
    {
        int capacity = capacity(stack);
        float fill = capacity == 0 ? 0 : charge(stack) / (float) capacity;
        return fill <= 0 ? "spent" : fill < 0.25F ? "low" : fill < 0.75F ? "holds" : "brims";
    }
}
