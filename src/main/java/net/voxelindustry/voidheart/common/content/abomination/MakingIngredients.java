package net.voxelindustry.voidheart.common.content.abomination;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;

/** Which items lay a design in the organ again: the frame of its size and form, and a reagent for each of its parts. */
public final class MakingIngredients
{
    private MakingIngredients()
    {
    }

    public static boolean isFrameOf(AbominationDesign design, ItemStack stack)
    {
        return stack.getItem() instanceof FrameItem frame && frame.size() == design.size() && frame.form() == design.form();
    }

    /** Whether this pays for one of a design's parts; its graft asks for a scion of the very strain it grew. */
    public static boolean pays(AbominationDesign design, AbominationPart part, ItemStack stack)
    {
        return AbominationPart.ofReagent(stack) == part && (part != AbominationPart.GRAFT || ScionItem.genome(stack).equals(design.graft()));
    }

    /** What a form's frame is pressed out of and leaves behind. */
    public static Item remains(FrameForm form)
    {
        return switch (form.kind())
        {
            case null -> form.behaviour().remains();
            case FLESH -> Items.ROTTEN_FLESH;
            case EARTH -> Items.CLAY_BALL;
            case METAL -> AbominationContent.LISTLESS_LEAD_NUGGET;
            case WRAITH -> Items.BONE;
        };
    }

    /** The frame of a design, to show. */
    public static ItemStack frame(AbominationDesign design)
    {
        return new ItemStack(AbominationContent.frameItem(design.size(), design.form()));
    }

    /** An item paying for one of a design's parts, to show; empty for an addon's part no item pays for. */
    public static ItemStack reagent(AbominationDesign design, AbominationPart part)
    {
        if (part == AbominationPart.GRAFT && design.graft() != null)
            return ScionItem.of(design.graft());
        for (var item : BuiltInRegistries.ITEM)
        {
            if (item instanceof ReagentItem reagent ? reagent.part() == part : part.reagents() != null && item.builtInRegistryHolder().is(part.reagents()))
                return new ItemStack(item);
        }
        return ItemStack.EMPTY;
    }
}
