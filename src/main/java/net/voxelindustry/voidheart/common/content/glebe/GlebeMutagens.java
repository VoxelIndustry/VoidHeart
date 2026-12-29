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

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Which items the Grafting Bench takes as mutagens and the allele each forces, from vanilla, dungeon loot and the Glebe's own making. No two push the
 * same change, save the forms of one mutagen: any sin metal nugget, any coalesced essence. A Strand of Creation forces the allele chosen at the bench. An addon's gene names
 * its mutagens by a tag, behind the mod's own.
 */
public final class GlebeMutagens
{
    /** An allele and the items that force it, looked up once the game's items exist. */
    private record Push(Allele allele, Supplier<List<Item>> items)
    {
    }

    /** Every mutagen but the strand, in the order REI lists them. */
    private static final List<Push> TABLE = List.of(
            new Push(Allele.RUNNER, () -> List.of(Items.BONE_MEAL)),
            new Push(Allele.STALK, () -> List.of(Items.TORCHFLOWER_SEEDS)),
            new Push(Allele.CANOPY, () -> List.of(Items.PITCHER_POD)),
            new Push(Allele.DARK, () -> List.of(Items.INK_SAC)),
            new Push(Allele.WATER, () -> List.of(Items.PRISMARINE_CRYSTALS)),
            new Push(Allele.CARRION, () -> List.of(Items.ROTTEN_FLESH)),
            new Push(Allele.SEEP, () -> List.of(VoidHeartItems.BLACK_BLOOD)),
            new Push(Allele.BLOOD, () -> List.of(VoidHeartItems.PILGRIM_CLOTH)),
            new Push(Allele.GLOW, () -> List.of(Items.GLOW_INK_SAC)),
            new Push(Allele.SHADE, () -> List.of(VoidHeartItems.WRAITH_INK)),
            new Push(Allele.ARMED, () -> List.of(Items.CACTUS)),
            new Push(Allele.ESSENCE, () -> Arrays.stream(VesselFill.values()).filter(fill -> fill != VesselFill.EMPTY).map(CoalescenceContent::coalesced).toList()),
            new Push(Allele.SOPORIFIC, () -> List.of(Items.FERMENTED_SPIDER_EYE)),
            new Push(Allele.THORNED, () -> List.of(VoidHeartItems.RAVENOUS_GOLD_NUGGET, AbominationContent.LISTLESS_LEAD_NUGGET,
                    SaltPitsContent.COVETOUS_COPPER_NUGGET)),
            new Push(Allele.NOURISHING, () -> List.of(Items.GLISTERING_MELON_SLICE)),
            new Push(Allele.HUNGRY, () -> List.of(AbominationContent.VOID_CLOT)),
            new Push(Allele.HOLDS, () -> List.of(GlebeContent.ROGATION_ASH)),
            new Push(Allele.SYMBIONT, () -> List.of(Items.GLOW_LICHEN)),
            new Push(Allele.OVERGROWS, () -> List.of(Items.MOSS_BLOCK)),
            new Push(Allele.PARASITIC, () -> List.of(GlebeContent.SOUR_SAP)),
            new Push(Allele.FIXED, () -> List.of(Items.HONEYCOMB)),
            new Push(Allele.WILD, () -> List.of(Items.ECHO_SHARD)),
            new Push(Allele.BARREN, () -> List.of(GlebeContent.FALLOW_SALT)));

    private static @Nullable Map<Item, Allele> pushes;

    private GlebeMutagens()
    {
    }

    /** The mod's own alleles some mutagen but the strand forces. */
    static List<Allele> forced()
    {
        return TABLE.stream().map(Push::allele).toList();
    }

    /** Every mutagen but the strand, in the order REI lists them. */
    public static Map<Item, Allele> pushes()
    {
        if (pushes == null)
        {
            var map = new LinkedHashMap<Item, Allele>();
            for (var push : TABLE)
                push.items().get().forEach(item -> map.put(item, push.allele()));
            pushes = map;
        }
        return pushes;
    }

    public static boolean isStrand(ItemStack stack)
    {
        return stack.is(CreationContent.STRAND_OF_CREATION);
    }

    /** Whether a mutagen never misses, however heavy the child. */
    public static boolean isSure(ItemStack stack)
    {
        return isStrand(stack) || stack.is(GlebeContent.FALLOW_SALT);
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
