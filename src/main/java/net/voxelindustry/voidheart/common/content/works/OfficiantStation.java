package net.voxelindustry.voidheart.common.content.works;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A station as an Officiant works it: whether it is free and can pay for a recipe, starting a craft with the ingredients taken from the hoard, and
 * what comes back once it is over.
 */
interface OfficiantStation
{
    /**
     * @param finished whether the craft is over, done or failed
     * @param failed   whether it never ran, so its craft should count again
     * @param items    what goes back to the hoard: results, remainders, or the ingredients of a craft that never ran
     */
    record Outcome(boolean finished, boolean failed, List<ItemStack> items)
    {
        static final Outcome RUNNING = new Outcome(false, false, List.of());

        static Outcome done(List<ItemStack> items)
        {
            return new Outcome(true, false, items);
        }

        static Outcome failed(List<ItemStack> items)
        {
            return new Outcome(true, true, items);
        }
    }

    /**
     * Where a fold opens for a step: the block it lies on, the height above that block the item floats at, and the height its opening lies at, the
     * block's top unless it opens lower.
     */
    record Fold(BlockPos pos, float rest, float plane)
    {
        Fold(BlockPos pos, float rest)
        {
            this(pos, rest, 1);
        }
    }

    /**
     * @param placed whether the step was laid; when not, its ingredient is still the Officiant's
     * @param back   what comes back to the hoard: a table's result, or a player's item found where the step was laid
     * @param grid   for a table, what each of its nine slots held, row by row, for the fold to show; empty otherwise
     */
    /**
     * @param at where the fold opened for a laying that takes from somewhere of its own, as a Trellis takes from the cell it picked, its result sinking
     *           into it; null for the station's own fold
     */
    record Laid(boolean placed, List<ItemStack> back, List<ItemStack> grid, @org.jspecify.annotations.Nullable Fold at)
    {
        Laid(boolean placed, List<ItemStack> back)
        {
            this(placed, back, List.of(), null);
        }

        Laid(boolean placed, List<ItemStack> back, List<ItemStack> grid)
        {
            this(placed, back, grid, null);
        }
    }

    StationKind kind();

    /**
     * @return the station's own block, where its result is found
     */
    BlockPos pos();

    /**
     * @param source the station's own recipe, from {@link WorksCatalogue#source}
     */
    boolean canRun(Object source);

    /**
     * @param scope the hoard the craft is for, whose essence reserve a station may attune its own supply from
     */
    default boolean canRun(Object source, net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
    {
        return canRun(source);
    }

    /**
     * @return whether nothing runs on the station, so a craft can be laid out
     */
    boolean isFree();

    /**
     * @return whether the station can pay the recipe's essence and experience now
     */
    boolean canSupply(Object source);

    /**
     * @param scope the hoard the craft is for, whose essence reserve a station may drink from
     */
    default boolean canSupply(Object source, net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
    {
        return canSupply(source);
    }

    /**
     * Tells the station which hoard's essence reserve it drinks from for the craft about to be laid.
     */
    default void supplyFrom(net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
    {
    }

    /**
     * Clears the station before a craft is laid out.
     *
     * @return what was on it before and must go back to the hoard
     */
    List<ItemStack> clear();

    /**
     * @return how many steps laying these ingredients out takes, one item each where the station shows them
     */
    int steps(List<ItemStack> ingredients);

    /**
     * Lays one step out; the last starts the craft.
     *
     * @param ingredients all of the craft's ingredients, in the order of the recipe's inputs
     * @param ticket      marks the craft on the station, so its result is told from anything else set there
     */
    Laid lay(int step, UUID owner, String recipeId, Object source, List<ItemStack> ingredients, @Nullable UUID ticket);

    /**
     * @return whether the station is still whole enough for a step to be laid, such as an altar still standing among eight pillars
     */
    boolean ready(int step, int steps);

    /**
     * @return where the fold of a step opens
     */
    Fold foldOf(int step, int steps);

    /**
     * @return where the fold taking the result back opens
     */
    Fold resultFold();

    /**
     * @param waited ticks since the craft was laid out, after which one that never started is taken back
     * @param ticket the craft's mark, null for one laid before crafts were marked
     */
    Outcome poll(Object source, int waited, @Nullable UUID ticket);
}
