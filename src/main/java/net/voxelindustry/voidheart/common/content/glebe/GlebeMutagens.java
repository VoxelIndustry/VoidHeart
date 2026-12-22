package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.coalescence.CoalescenceContent;
import net.voxelindustry.voidheart.common.content.coalescence.VesselFill;
import net.voxelindustry.voidheart.common.content.creation.CreationContent;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Which items the Grafting Bench takes as mutagens and the allele each forces, from vanilla, dungeon loot and the Glebe's own making. No two push the
 * same change, save the forms of one mutagen: any sin metal nugget, any coalesced essence. A Strand of Creation forces the allele chosen at the bench. An addon's gene names
 * its mutagens by a tag, behind the mod's own.
 */
public final class GlebeMutagens
{
    private static @Nullable Map<Item, Allele> pushes;

    private GlebeMutagens()
    {
    }

    /** Every mutagen but the strand, in the order REI lists them. */
    public static Map<Item, Allele> pushes()
    {
        if (pushes == null)
        {
            var map = new LinkedHashMap<Item, Allele>();
            map.put(Items.BONE_MEAL, Allele.RUNNER);
            map.put(Items.TORCHFLOWER_SEEDS, Allele.STALK);
            map.put(Items.PITCHER_POD, Allele.CANOPY);
            map.put(Items.INK_SAC, Allele.DARK);
            map.put(Items.PRISMARINE_CRYSTALS, Allele.WATER);
            map.put(Items.ROTTEN_FLESH, Allele.CARRION);
            map.put(VoidHeartItems.BLACK_BLOOD, Allele.SEEP);
            map.put(VoidHeartItems.PILGRIM_CLOTH, Allele.BLOOD);
            map.put(Items.GLOW_INK_SAC, Allele.GLOW);
            map.put(VoidHeartItems.WRAITH_INK, Allele.SHADE);
            map.put(Items.CACTUS, Allele.ARMED);
            for (var fill : VesselFill.values())
            {
                if (fill != VesselFill.EMPTY)
                    map.put(CoalescenceContent.coalesced(fill), Allele.ESSENCE);
            }
            map.put(Items.FERMENTED_SPIDER_EYE, Allele.SOPORIFIC);
            map.put(VoidHeartItems.RAVENOUS_GOLD_NUGGET, Allele.THORNED);
            map.put(AbominationContent.LISTLESS_LEAD_NUGGET, Allele.THORNED);
            map.put(SaltPitsContent.COVETOUS_COPPER_NUGGET, Allele.THORNED);
            map.put(AbominationContent.VOID_CLOT, Allele.HUNGRY);
            map.put(GlebeContent.ROGATION_ASH, Allele.HOLDS);
            map.put(GlebeContent.SOUR_SAP, Allele.PARASITIC);
            map.put(Items.HONEYCOMB, Allele.FIXED);
            map.put(Items.ECHO_SHARD, Allele.WILD);
            pushes = map;
        }
        return pushes;
    }

    public static boolean isStrand(ItemStack stack)
    {
        return stack.is(CreationContent.STRAND_OF_CREATION);
    }

    public static boolean isMutagen(ItemStack stack)
    {
        return isStrand(stack) || push(stack, null) != null;
    }

    /** The allele a mutagen forces, the strand's from the bench's choice, or null for no mutagen or a strand with nothing chosen. */
    public static @Nullable Allele push(ItemStack stack, @Nullable Allele strandChoice)
    {
        if (isStrand(stack))
            return strandChoice;
        var push = pushes().get(stack.getItem());
        if (push != null || stack.isEmpty())
            return push;
        for (var allele : Allele.all())
        {
            if (allele.brought() != null && stack.is(allele.brought().mutagens()))
                return allele;
        }
        return null;
    }
}
