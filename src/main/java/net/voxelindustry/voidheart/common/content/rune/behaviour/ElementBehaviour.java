package net.voxelindustry.voidheart.common.content.rune.behaviour;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.rune.FormDelivery;
import net.voxelindustry.voidheart.common.content.rune.RuneColour;
import net.voxelindustry.voidheart.common.content.rune.RuneOutcome;
import net.voxelindustry.voidheart.common.content.rune.RuneTempering;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * An addon's element: what it does to the creatures, blocks and items its rune reaches. It answers every form by its delivery, an addon's form included, and
 * a Scoured rune never asks it what it does to a creature, which is cleansed instead.
 */
public non-sealed interface ElementBehaviour extends GlyphBehaviour
{
    /** The essence its charge is paid in and a Graving Table holds for it. */
    EssenceType essence();

    /** Whether ley carries it, so a face rune laid with it refills from the ley under it. */
    default boolean drawsLey()
    {
        return false;
    }

    /** The colour its marks and lines are drawn in, by default its essence's. */
    default int rgb()
    {
        return essence().colour();
    }

    /**
     * What it does to one creature a rune reaches: a Touch, a Bolt, a link of a Chain or a creature on a Beam's line.
     *
     * @param link how many links of a Chain came before it
     */
    List<RuneOutcome.Effect> landing(FormDelivery delivery, RuneTempering tempering, RuneColour colour, int link);

    /**
     * What it does to each creature round a Burst's or Gullet's point.
     *
     * @param throat whether a Gullet drew it in
     */
    default List<RuneOutcome.Effect> spread(RuneTempering tempering, boolean throat)
    {
        return landing(throat ? FormDelivery.GULLET : FormDelivery.BURST, tempering, RuneColour.PLAIN, 0);
    }

    /** What a Ward of it does each pulse to a creature inside. */
    default List<RuneOutcome.Effect> pulse(RuneTempering tempering)
    {
        return List.of();
    }

    /** The element that undoes this one where their runes meet, or null when none does. Should it name one, that one should name this. */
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

    /** Whether a rune of it laid in the world acts on a block. */
    default boolean actsOn(ServerLevel level, BlockPos pos, BlockState state)
    {
        return false;
    }

    default void onBlock(ServerLevel level, BlockPos pos, BlockState state)
    {
    }

    /** Whether a rune of it laid in the world acts on an item lying there. */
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
