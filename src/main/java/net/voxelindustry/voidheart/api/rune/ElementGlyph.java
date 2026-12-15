package net.voxelindustry.voidheart.api.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.api.essence.Essence;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * An addon's element: what its runes do to the creatures, blocks and items they reach. It must answer every form, an addon's included, which it tells apart
 * by {@link FormDelivery}. A Scoured rune never asks it, and only cleanses.
 */
@ApiStatus.Experimental
public non-sealed interface ElementGlyph extends GlyphBehaviour
{
    /** The essence it is graved with and its charge paid in, VoidHeart's or one the addon registered. */
    Essence essence();

    /** Whether ley carries it, so a face rune laid with it refills from the ley under it. */
    default boolean drawsLey()
    {
        return false;
    }

    /** Its marks' and lines' colour, as 0xRRGGBB, by default its essence's. */
    default int rgb()
    {
        return essence().colour();
    }

    /**
     * What it does to one creature its rune reaches: a Touch, a Bolt, a link of a Chain or a creature on a Beam's line.
     *
     * @param link how many links of a Chain came before it
     */
    List<RuneEffect> landing(FormDelivery delivery, Tempering tempering, int link);

    /** What it does to each creature round a Burst's or Gullet's point, by default as it lands. */
    default List<RuneEffect> spread(Tempering tempering, boolean throat)
    {
        return landing(throat ? FormDelivery.GULLET : FormDelivery.BURST, tempering, 0);
    }

    /** What a Ward of it does each pulse to a creature inside. */
    default List<RuneEffect> pulse(Tempering tempering)
    {
        return List.of();
    }

    /** The element that undoes it where their runes meet, which should name this one in turn, or null for none. */
    default @Nullable Identifier opposed()
    {
        return null;
    }

    /**
     * Takes away what it left on a creature, as its opposite reaches it.
     *
     * @return whether there was anything to take, which quenches the opposite
     */
    default boolean undo(LivingEntity target)
    {
        return false;
    }

    /** Whether a rune of it laid in the world acts on a block it reaches. */
    default boolean actsOn(ServerLevel level, BlockPos pos, BlockState state)
    {
        return false;
    }

    default void onBlock(ServerLevel level, BlockPos pos, BlockState state)
    {
    }

    /** Whether a rune of it laid in the world acts on an item lying where it reaches. */
    default boolean actsOn(ServerLevel level, ItemStack stack)
    {
        return false;
    }

    /**
     * @return items it laid beside this one, which a rune downstream reaches too
     */
    default List<ItemEntity> onItem(ServerLevel level, ItemEntity item)
    {
        return List.of();
    }
}
