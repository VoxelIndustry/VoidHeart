package net.voxelindustry.voidheart.common.content.works;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.altar.VoidAltarTile;
import net.voxelindustry.voidheart.common.content.athanor.AthanorTile;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeGathering;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.energy.furnace.VoidFurnaceTile;
import net.voxelindustry.voidheart.common.recipe.AltarRecipe;
import net.voxelindustry.voidheart.common.recipe.AthanorRecipe;
import net.voxelindustry.voidheart.common.recipe.ShatterForgeRecipe;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The stations an Officiant can stand under: a Void Altar, the source pillar of a Shatter Forge, a crafting table, a stonecutter, a smithing table, a Void
 * Furnace, or an athanor's aspect intake.
 */
final class Stations
{
    /** How long a laid out craft may wait to start before it is taken back. */
    static final int START_TIMEOUT_TICKS = 200;
    /** How long a crafting table rests after a craft, as long as the fold laying its grid out and taking its result back. */
    static final int TABLE_REST_TICKS = 44;
    /** How long a brew laid out may wait for the aspects it lacks before it is taken back. */
    static final int GATHER_TIMEOUT_TICKS = 1200;

    /** Heights above their block that items float at: a pillar's, a forge source pillar's, the altar's catalyst, a table's result. */
    static final float PILLAR_REST       = 1.1F;
    static final float FORGE_SOURCE_REST = 1.2F;
    static final float ALTAR_REST        = 1 + 2 / 16F;
    static final float TABLE_REST        = 1.25F;
    /** Over the stonecutter's blade, which stands lower than a full block. */
    static final float STONECUTTER_REST  = 0.95F;
    static final float FURNACE_REST      = 1.2F;
    static final float CRUCIBLE_REST     = 1.1F;
    /** Over the alembic standing on the core, where the brew rises out. */
    static final float ATHANOR_REST      = 2.2F;

    private Stations()
    {
    }

    /**
     * @return the Shatter Forge whose source pillar stands on top of the Officiant, or null
     */
    static @Nullable ShatterForgeTile forgeAbove(Level level, BlockPos officiant)
    {
        if (level.getBlockEntity(officiant.above()) instanceof VoidPillarTile pillar && pillar.isForgeSource()
                && level.getBlockEntity(pillar.getSourceOfForge()) instanceof ShatterForgeTile forge)
            return forge;
        return null;
    }

    /**
     * @return the station on top of the Officiant, or null when it stands under nothing it serves
     */
    static @Nullable OfficiantStation above(Level level, BlockPos officiant)
    {
        var top = officiant.above();
        if (level.getBlockEntity(top) instanceof VoidAltarTile altar)
            return new Altar(altar);
        if (level.getBlockEntity(top) instanceof VoidPillarTile pillar && pillar.isForgeSource()
                && level.getBlockEntity(pillar.getSourceOfForge()) instanceof ShatterForgeTile forge)
            return new Forge(forge, pillar);
        if (level.getBlockState(top).is(Blocks.CRAFTING_TABLE))
            return new Table(level, top);
        if (level.getBlockState(top).is(Blocks.STONECUTTER))
            return new Stonecutter(level, top);
        if (level.getBlockState(top).is(Blocks.SMITHING_TABLE))
            return new Smithing(level, top);
        if (level.getBlockEntity(top) instanceof VoidFurnaceTile furnace && level instanceof ServerLevel serverLevel)
            return new Furnace(serverLevel, furnace);
        var athanor = athanorAbove(level, officiant);
        if (athanor != null)
            return new Athanor(athanor);
        if (level.getBlockState(top).is(GlebeContent.TRELLIS) && level instanceof ServerLevel serverLevel)
            return new Trellis(serverLevel, officiant, top);
        return null;
    }

    /**
     * @return the athanor whose aspect intake stands on top of the Officiant, or null
     */
    static @Nullable AthanorTile athanorAbove(Level level, BlockPos officiant)
    {
        var top = officiant.above();
        if (level.getBlockState(top).is(VoidHeartBlocks.ASPECT_INTAKE) && level.getBlockEntity(top.above()) instanceof AthanorTile athanor)
            return athanor;
        return null;
    }

    /**
     * @return the most crucibles of any of the athanors able to brew at all, -1 when none has its alembic
     */
    static int mostCrucibles(java.util.Collection<AthanorTile> athanors)
    {
        return athanors.stream().filter(athanor -> athanor.getLayout().canBrew()).mapToInt(athanor -> athanor.crucibles().size()).max().orElse(-1);
    }

    /**
     * @return what is left of the craft with that ticket at a station's block the Officiant no longer stands under, taken off: the finished result of a
     * forge whose source pillar was taken away or of an athanor whose intake was, or a furnace's whole batch, its results first; empty when there is none
     */
    static Left leftAt(Level level, @Nullable BlockPos at, @Nullable UUID ticket)
    {
        if (at != null && ticket != null && level.getBlockEntity(at) instanceof VoidFurnaceTile furnace && ticket.equals(furnace.getTicket()))
        {
            var done = furnace.smelted();
            return new Left(furnace.takeBatch(), done);
        }
        if (at != null && ticket != null && level.getBlockEntity(at) instanceof AthanorTile athanor && ticket.equals(athanor.getTicket()))
        {
            var brewed = athanor.takeBrewed();
            return brewed.isEmpty() ? new Left(List.of(), 0) : new Left(List.of(brewed), 1);
        }
        var result = forgeLeft(level, at, ticket);
        return result.isEmpty() ? new Left(List.of(), 0) : new Left(List.of(result), 1);
    }

    /**
     * @param done how many of the claim's crafts were made
     */
    record Left(List<ItemStack> items, int done)
    {
    }

    private static ItemStack forgeLeft(Level level, @Nullable BlockPos at, @Nullable UUID ticket)
    {
        if (at != null && ticket != null && level.getBlockEntity(at) instanceof ShatterForgeTile forge && ticket.equals(forge.getTicket()) && !forge.isCrafting())
        {
            // Unpinned before the output is taken, which lets the forge try to start again
            forge.pin(null);
            return forge.takeOutput();
        }
        return ItemStack.EMPTY;
    }

    private record Altar(VoidAltarTile altar) implements OfficiantStation
    {
        @Override
        public StationKind kind()
        {
            return StationKind.ALTAR;
        }

        @Override
        public BlockPos pos()
        {
            return altar.getBlockPos();
        }

        @Override
        public boolean canRun(Object source)
        {
            return source instanceof AltarRecipe;
        }

        @Override
        public boolean isFree()
        {
            return altar.isVacant() && altar.pillarsAround().size() == 8;
        }

        @Override
        public boolean canSupply(Object source)
        {
            return source instanceof AltarRecipe recipe && altar.canSupply(recipe);
        }

        @Override
        public boolean canSupply(Object source, net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
        {
            return source instanceof AltarRecipe recipe && altar.canSupply(recipe, scope);
        }

        @Override
        public void supplyFrom(net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
        {
            altar.supplyFrom(scope);
        }

        /**
         * Takes what lies on the pillars, unless a rite runs: a player may have started one on what was laid, and it still needs its pillars.
         */
        @Override
        public List<ItemStack> clear()
        {
            if (altar.isCrafting())
                return List.of();
            var strays = new ArrayList<ItemStack>();
            for (var pillar : altar.pillarsAround())
            {
                if (!pillar.getStack().isEmpty())
                {
                    strays.add(pillar.getStack());
                    pillar.setStack(ItemStack.EMPTY);
                }
            }
            return strays;
        }

        @Override
        public int steps(List<ItemStack> ingredients)
        {
            return ingredients.size();
        }

        /**
         * One pillar each step, the catalyst last, so a rite never starts as a smaller recipe sharing its catalyst.
         */
        @Override
        public Laid lay(int step, UUID owner, String recipeId, Object source, List<ItemStack> ingredients, @Nullable UUID ticket)
        {
            if (step >= ingredients.size() - 1)
                return new Laid(altar.layCatalyst(owner, ingredients.getFirst(), net.minecraft.resources.Identifier.parse(recipeId), ticket), List.of());
            // Something a player set on the pillar since it was cleared goes to the hoard rather than under the ingredient
            var pillar = altar.pillarsAround().get(step);
            var found = pillar.getStack();
            pillar.setStack(ingredients.get(step + 1));
            return new Laid(true, found.isEmpty() ? List.of() : List.of(found));
        }

        @Override
        /**
         * A rite a player started on what was laid so far stops the laying, so no later step replaces what that rite needs.
         */
        public boolean ready(int step, int steps)
        {
            return !altar.isCrafting() && altar.pillarsAround().size() == 8 && (step < steps - 1 || altar.isVacant());
        }

        @Override
        public Fold foldOf(int step, int steps)
        {
            if (step < steps - 1)
                return new Fold(altar.pillarsAround().get(step).getBlockPos(), PILLAR_REST);
            return resultFold();
        }

        @Override
        public Fold resultFold()
        {
            return new Fold(altar.getBlockPos(), ALTAR_REST);
        }

        @Override
        public Outcome poll(Object source, int waited, @Nullable UUID ticket)
        {
            // An altar put in place of the one the craft was laid on, or an item a player set down since, is never the craft's result
            if (ticket != null && !ticket.equals(altar.getTicket()))
                return Outcome.failed(List.of());
            if (altar.isCrafting())
                return Outcome.RUNNING;
            if (altar.getPinned() == null)
            {
                // A rite always leaves its result; an empty altar is one put in place of the one the craft was laid on, so the craft counts again
                var result = altar.takeResult();
                return result.isEmpty() ? Outcome.failed(List.of()) : Outcome.done(List.of(result));
            }
            if (waited < START_TIMEOUT_TICKS)
                return Outcome.RUNNING;

            // It never started: the catalyst and what lies on the pillars go back
            var back = new ArrayList<ItemStack>();
            var catalyst = altar.takeResult();
            if (!catalyst.isEmpty())
                back.add(catalyst);
            for (var pillar : altar.pillarsAround())
            {
                if (!pillar.getStack().isEmpty())
                {
                    back.add(pillar.getStack());
                    pillar.setStack(ItemStack.EMPTY);
                }
            }
            return Outcome.failed(back);
        }
    }

    /**
     * @param pillar the source pillar the Officiant stands under, one of those ending the forge's tracks, all of which it lays the ingredients on
     */
    private record Forge(ShatterForgeTile forge, VoidPillarTile pillar) implements OfficiantStation
    {
        /**
         * @return every source pillar of the forge, the Officiant's own among them
         */
        private List<VoidPillarTile> sources()
        {
            var sources = new java.util.ArrayList<VoidPillarTile>();
            for (var pos : forge.getSourcePillars())
            {
                if (forge.getLevel().getBlockEntity(pos) instanceof VoidPillarTile source)
                    sources.add(source);
            }
            if (!sources.contains(pillar))
                sources.add(pillar);
            return sources;
        }

        @Override
        public StationKind kind()
        {
            return StationKind.FORGE;
        }

        @Override
        public BlockPos pos()
        {
            return forge.getBlockPos();
        }

        @Override
        public boolean canRun(Object source)
        {
            return source instanceof ShatterForgeRecipe recipe && forge.runnableRecipes().stream().anyMatch(runnable -> runnable.getId().equals(recipe.getId()));
        }

        @Override
        public boolean canRun(Object source, net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
        {
            return source instanceof ShatterForgeRecipe recipe && forge.runnableRecipes(true).stream().anyMatch(runnable -> runnable.getId().equals(recipe.getId()));
        }

        @Override
        public boolean canSupply(Object source, net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
        {
            return source instanceof ShatterForgeRecipe recipe && forge.canSupply(recipe, scope);
        }

        @Override
        public void supplyFrom(net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
        {
            forge.supplyFrom(scope);
        }

        @Override
        public boolean isFree()
        {
            return !forge.isCrafting() && forge.getStack().isEmpty() && sources().stream().allMatch(source -> source.getStack().isEmpty());
        }

        @Override
        public boolean canSupply(Object source)
        {
            return source instanceof ShatterForgeRecipe recipe && forge.canSupply(recipe);
        }

        @Override
        public List<ItemStack> clear()
        {
            return List.of();
        }

        @Override
        public int steps(List<ItemStack> ingredients)
        {
            return 1;
        }

        @Override
        public Laid lay(int step, UUID owner, String recipeId, Object source, List<ItemStack> ingredients, @Nullable UUID ticket)
        {
            var found = forge.takeLaid(owner);
            forge.pin(net.minecraft.resources.Identifier.parse(recipeId));
            var placed = forge.placeInputs(ingredients, owner);
            if (placed)
                forge.setTicket(ticket, owner);
            else
                forge.pin(null);
            return new Laid(placed, found);
        }

        @Override
        public boolean ready(int step, int steps)
        {
            return !forge.isCrafting() && forge.getStack().isEmpty();
        }

        @Override
        public Fold foldOf(int step, int steps)
        {
            return resultFold();
        }

        @Override
        public Fold resultFold()
        {
            return new Fold(pillar.getBlockPos(), FORGE_SOURCE_REST);
        }

        @Override
        public Outcome poll(Object source, int waited, @Nullable UUID ticket)
        {
            // A forge put in place of the one the craft was laid on, or whose input or output a hand took, is never the craft's result
            if (ticket != null && !ticket.equals(forge.getTicket()))
                return Outcome.failed(List.of());
            // Unpinned before the output is taken, which lets the forge try to start again, so a player's own input is never held to this recipe
            if (!forge.isCrafting() && !forge.getStack().isEmpty())
            {
                forge.pin(null);
                return Outcome.done(List.of(forge.takeOutput()));
            }
            if (forge.isCrafting() || waited < START_TIMEOUT_TICKS)
                return Outcome.RUNNING;
            var inputs = forge.takeLaid(forge.getTicketOwner());
            forge.setTicket(null, null);
            forge.pin(null);
            return Outcome.failed(inputs);
        }
    }

    /**
     * A Void Furnace smelts a batch of one item laid in its input in one step, and its results come back once the input is empty. It must hold nothing
     * when the batch is laid, so a player's or a hopper's items are never mixed in.
     */
    private record Furnace(ServerLevel level, VoidFurnaceTile furnace) implements OfficiantStation
    {
        @Override
        public StationKind kind()
        {
            return StationKind.FURNACE;
        }

        @Override
        public BlockPos pos()
        {
            return furnace.getBlockPos();
        }

        @Override
        public boolean canRun(Object source)
        {
            return source instanceof RecipeHolder<?> holder && holder.value() instanceof SmeltingRecipe;
        }

        @Override
        public boolean isFree()
        {
            return furnace.isEmptied() && furnace.getTicket() == null;
        }

        /**
         * A furnace no field reaches would never start; its batch waits in the hoard instead.
         */
        @Override
        public boolean canSupply(Object source)
        {
            return VoidEnergy.available(level, furnace.getBlockPos()) > 0;
        }

        /**
         * The batch's Fiery, should the furnace's own tank run short, comes out of the hoard's essence reserve.
         */
        @Override
        public void supplyFrom(net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
        {
            furnace.supplyFrom(scope);
        }

        @Override
        public List<ItemStack> clear()
        {
            return List.of();
        }

        @Override
        public int steps(List<ItemStack> ingredients)
        {
            return 1;
        }

        /**
         * Lays the batch only when the furnace would run the very recipe ordered on it, so an input two recipes share never makes the other's result.
         */
        @Override
        public Laid lay(int step, UUID owner, String recipeId, Object source, List<ItemStack> ingredients, @Nullable UUID ticket)
        {
            if (ticket == null || ingredients.isEmpty() || !(source instanceof RecipeHolder<?> holder)
                    || !holder.id().equals(furnace.recipeFor(level, ingredients.getFirst())))
                return new Laid(false, List.of());
            return new Laid(furnace.lay(ingredients.getFirst(), ticket, owner), List.of());
        }

        @Override
        public boolean ready(int step, int steps)
        {
            return furnace.isEmptied();
        }

        @Override
        public Fold foldOf(int step, int steps)
        {
            return resultFold();
        }

        @Override
        public Fold resultFold()
        {
            return new Fold(furnace.getBlockPos(), FURNACE_REST);
        }

        @Override
        public Outcome poll(Object source, int waited, @Nullable UUID ticket)
        {
            // A furnace put in place of the one the batch was laid in, or whose slots a hand or a hopper touched, holds nothing of the batch
            if (ticket == null || !ticket.equals(furnace.getTicket()))
                return Outcome.failed(List.of());
            if (furnace.batchDone())
                return Outcome.done(furnace.takeBatch());
            // Nothing smelted long after it was laid: no field reaches it any more, so the batch goes back and counts again
            if (!furnace.hasProgressed() && waited >= START_TIMEOUT_TICKS)
                return Outcome.failed(furnace.takeBatch());
            return Outcome.RUNNING;
        }
    }

    /**
     * An athanor brews from its crucibles' reagents, one laid in each, then its base set inside the core, which starts the brew once the intake has
     * gathered the aspects. Its product comes back from the core.
     */
    private record Athanor(AthanorTile athanor) implements OfficiantStation
    {
        @Override
        public StationKind kind()
        {
            return StationKind.ATHANOR;
        }

        @Override
        public BlockPos pos()
        {
            return athanor.getBlockPos();
        }

        @Override
        public boolean canRun(Object source)
        {
            return source instanceof AthanorRecipe recipe && athanor.getLayout().canBrew() && athanor.crucibles().size() >= recipe.getReagents().size();
        }

        @Override
        public boolean isFree()
        {
            return athanor.getStack().isEmpty() && !athanor.isBrewing();
        }

        @Override
        public boolean canSupply(Object source)
        {
            return source instanceof AthanorRecipe recipe && athanor.canSupply(recipe);
        }

        @Override
        public boolean canSupply(Object source, net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
        {
            return source instanceof AthanorRecipe recipe && athanor.canSupply(recipe, scope);
        }

        /**
         * The brew's aspects come out of the hoard's essence reserve as far as it holds them, the relays making up the rest.
         */
        @Override
        public void supplyFrom(net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
        {
            athanor.supplyFrom(scope);
        }

        /**
         * Empties the crucibles, so a stray reagent or shard never turns the brew into another, unless a brew runs: a player may have started one on what
         * was laid, and it still needs its crucibles.
         */
        @Override
        public List<ItemStack> clear()
        {
            if (athanor.isBrewing())
                return List.of();
            var strays = new ArrayList<ItemStack>();
            for (var crucible : athanor.crucibles())
            {
                if (!crucible.getStack().isEmpty())
                {
                    strays.add(crucible.getStack());
                    crucible.setStack(ItemStack.EMPTY);
                }
            }
            return strays;
        }

        @Override
        public int steps(List<ItemStack> ingredients)
        {
            return ingredients.size();
        }

        /**
         * One crucible each step, the base last, so a brew never starts on part of its reagents.
         */
        @Override
        public Laid lay(int step, UUID owner, String recipeId, Object source, List<ItemStack> ingredients, @Nullable UUID ticket)
        {
            if (step >= ingredients.size() - 1)
                return new Laid(ticket != null && athanor.lay(owner, ingredients.getFirst(), ticket), List.of());
            var crucible = athanor.crucibles().get(step);
            var found = crucible.getStack();
            crucible.setStack(ingredients.get(step + 1));
            return new Laid(true, found.isEmpty() ? List.of() : List.of(found));
        }

        @Override
        public boolean ready(int step, int steps)
        {
            return !athanor.isBrewing() && athanor.crucibles().size() >= steps - 1 && (step < steps - 1 || athanor.getStack().isEmpty());
        }

        @Override
        public Fold foldOf(int step, int steps)
        {
            if (step < steps - 1)
                return new Fold(athanor.crucibles().get(step).getBlockPos(), CRUCIBLE_REST);
            return resultFold();
        }

        @Override
        public Fold resultFold()
        {
            return new Fold(athanor.getBlockPos(), ATHANOR_REST);
        }

        @Override
        public Outcome poll(Object source, int waited, @Nullable UUID ticket)
        {
            // An athanor put in place of the one the brew was laid in, or whose base a hand took, holds nothing of the brew
            if (ticket == null || !ticket.equals(athanor.getTicket()))
                return Outcome.failed(List.of());
            if (athanor.isBrewed())
                return Outcome.done(List.of(athanor.takeBrewed()));
            if (athanor.isBrewing())
                return Outcome.RUNNING;
            // Matched and gathering its aspects, it is given longer than a brew that never matched
            int timeout = athanor.getCurrentRecipe() != null ? GATHER_TIMEOUT_TICKS : START_TIMEOUT_TICKS;
            if (waited < timeout)
                return Outcome.RUNNING;

            // It never started: the base and what lies in the crucibles go back
            var back = new ArrayList<ItemStack>();
            var base = athanor.takeBase();
            if (!base.isEmpty())
                back.add(base);
            back.addAll(clear());
            return Outcome.failed(back);
        }
    }

    /**
     * A crafting table crafts at once: the ingredients are set in its grid and the result and remainders go straight back. It then rests a moment, so
     * the fold showing the result can close.
     */
    private record Table(Level level, BlockPos pos) implements OfficiantStation
    {
        @Override
        public StationKind kind()
        {
            return StationKind.TABLE;
        }

        @Override
        public boolean canRun(Object source)
        {
            return source instanceof RecipeHolder<?> holder && holder.value() instanceof CraftingRecipe;
        }

        @Override
        public boolean isFree()
        {
            return true;
        }

        @Override
        public boolean canSupply(Object source)
        {
            return true;
        }

        @Override
        public List<ItemStack> clear()
        {
            return List.of();
        }

        @Override
        public int steps(List<ItemStack> ingredients)
        {
            return 1;
        }

        @Override
        public Fold foldOf(int step, int steps)
        {
            return resultFold();
        }

        @Override
        public Fold resultFold()
        {
            return new Fold(pos, TABLE_REST);
        }

        @Override
        public boolean ready(int step, int steps)
        {
            return true;
        }

        /**
         * Fills the grid with a way of giving every slot an item it accepts, then crafts. With no such way, nothing is crafted and the ingredients stay
         * the Officiant's.
         */
        @Override
        public Laid lay(int step, UUID owner, String recipeId, Object source, List<ItemStack> ingredients, @Nullable UUID ticket)
        {
            var recipe = (CraftingRecipe) ((RecipeHolder<?>) source).value();
            var slots = WorksCatalogue.slotsOf(recipe);
            if (slots == null)
                return new Laid(false, List.of());
            var pool = new ArrayList<ItemStack>();
            ingredients.forEach(stack -> pool.add(stack.copy()));
            var needs = slots.stream().filter(java.util.Optional::isPresent).map(slot -> (java.util.function.Predicate<ItemStack>) slot.get()::test).toList();
            var counts = pool.stream().mapToInt(ItemStack::getCount).toArray();
            var picks = SlotAssignment.assign(needs, pool, counts);
            if (picks == null)
                return new Laid(false, List.of());

            var chosen = new ArrayList<ItemStack>();
            for (var pick : picks)
                chosen.add(pool.get(pick).split(1));
            var next = chosen.iterator();
            var input = WorksCatalogue.inputOf(recipe, slots, ingredient -> next.next());
            if (!recipe.matches(input, level))
                return new Laid(false, List.of());

            var back = new ArrayList<ItemStack>();
            back.add(recipe.assemble(input));
            recipe.getRemainingItems(input).stream().filter(stack -> !stack.isEmpty()).forEach(back::add);
            pool.stream().filter(stack -> !stack.isEmpty()).forEach(back::add);
            return new Laid(true, back, gridOf(input));
        }

        /**
         * @return the craft's grid as the table's nine slots, row by row: a shape centred on it, or a shapeless craft's items in reading order
         */
        private static List<ItemStack> gridOf(net.minecraft.world.item.crafting.CraftingInput input)
        {
            var grid = new ArrayList<ItemStack>(java.util.Collections.nCopies(9, ItemStack.EMPTY));
            if (input.width() <= 3 && input.height() <= 3)
            {
                int left = (3 - input.width()) / 2;
                int top = (3 - input.height()) / 2;
                for (int row = 0; row < input.height(); row++)
                    for (int column = 0; column < input.width(); column++)
                        grid.set((top + row) * 3 + left + column, input.getItem(column, row).copyWithCount(1));
                return grid;
            }
            int slot = 0;
            for (var stack : input.items())
                if (!stack.isEmpty() && slot < 9)
                    grid.set(slot++, stack.copyWithCount(1));
            return grid;
        }

        @Override
        public Outcome poll(Object source, int waited, @Nullable UUID ticket)
        {
            return waited < TABLE_REST_TICKS ? Outcome.RUNNING : Outcome.done(List.of());
        }
    }

    /**
     * A stonecutter cuts a batch of one stone at once: the batch is laid on its blade and the results go straight back. It then rests a moment, as a
     * crafting table does, so the fold showing the result can close.
     */
    private record Stonecutter(Level level, BlockPos pos) implements OfficiantStation
    {
        @Override
        public StationKind kind()
        {
            return StationKind.STONECUTTER;
        }

        @Override
        public boolean canRun(Object source)
        {
            return source instanceof RecipeHolder<?> holder && holder.value() instanceof StonecutterRecipe;
        }

        @Override
        public boolean isFree()
        {
            return true;
        }

        @Override
        public boolean canSupply(Object source)
        {
            return true;
        }

        @Override
        public List<ItemStack> clear()
        {
            return List.of();
        }

        @Override
        public int steps(List<ItemStack> ingredients)
        {
            return 1;
        }

        @Override
        public Fold foldOf(int step, int steps)
        {
            return resultFold();
        }

        @Override
        public Fold resultFold()
        {
            return new Fold(pos, STONECUTTER_REST);
        }

        @Override
        public boolean ready(int step, int steps)
        {
            return true;
        }

        /**
         * Cuts every item of the batch by the recipe ordered. A batch the recipe doesn't take is not cut, and stays the Officiant's.
         */
        @Override
        public Laid lay(int step, UUID owner, String recipeId, Object source, List<ItemStack> ingredients, @Nullable UUID ticket)
        {
            if (ingredients.isEmpty() || !(source instanceof RecipeHolder<?> holder) || !(holder.value() instanceof StonecutterRecipe recipe))
                return new Laid(false, List.of());
            var batch = ingredients.getFirst();
            var input = new SingleRecipeInput(batch.copyWithCount(1));
            if (batch.isEmpty() || !recipe.matches(input, level))
                return new Laid(false, List.of());

            var cut = recipe.assemble(input);
            var back = new ArrayList<ItemStack>();
            long total = (long) cut.getCount() * batch.getCount();
            while (total > 0)
            {
                int count = (int) Math.min(total, cut.getMaxStackSize());
                back.add(cut.copyWithCount(count));
                total -= count;
            }
            ingredients.stream().skip(1).filter(stack -> !stack.isEmpty()).forEach(back::add);
            // The blade shows the stone it cuts in the middle of the fold's grid
            var grid = new ArrayList<ItemStack>(java.util.Collections.nCopies(9, ItemStack.EMPTY));
            grid.set(4, batch.copyWithCount(1));
            return new Laid(true, back, grid);
        }

        @Override
        public Outcome poll(Object source, int waited, @Nullable UUID ticket)
        {
            return waited < TABLE_REST_TICKS ? Outcome.RUNNING : Outcome.done(List.of());
        }
    }

    /**
     * A smithing table upgrades at once: the template, base and addition are set in its slots and the result goes straight back, keeping what the base
     * carried. It then rests a moment, as a crafting table does, so the fold showing the result can close.
     */
    private record Smithing(Level level, BlockPos pos) implements OfficiantStation
    {
        @Override
        public StationKind kind()
        {
            return StationKind.SMITHING;
        }

        @Override
        public boolean canRun(Object source)
        {
            return source instanceof RecipeHolder<?> holder && holder.value() instanceof SmithingTransformRecipe;
        }

        @Override
        public boolean isFree()
        {
            return true;
        }

        @Override
        public boolean canSupply(Object source)
        {
            return true;
        }

        @Override
        public List<ItemStack> clear()
        {
            return List.of();
        }

        @Override
        public int steps(List<ItemStack> ingredients)
        {
            return 1;
        }

        @Override
        public Fold foldOf(int step, int steps)
        {
            return resultFold();
        }

        @Override
        public Fold resultFold()
        {
            return new Fold(pos, TABLE_REST);
        }

        @Override
        public boolean ready(int step, int steps)
        {
            return true;
        }

        /**
         * Upgrades by the recipe ordered. Slots the recipe doesn't take are not smithed, and stay the Officiant's.
         */
        @Override
        public Laid lay(int step, UUID owner, String recipeId, Object source, List<ItemStack> ingredients, @Nullable UUID ticket)
        {
            if (!(source instanceof RecipeHolder<?> holder) || !(holder.value() instanceof SmithingTransformRecipe recipe))
                return new Laid(false, List.of());
            var input = WorksCatalogue.smithingInput(recipe, ingredients);
            if (input == null || !recipe.matches(input, level))
                return new Laid(false, List.of());

            var back = new ArrayList<ItemStack>();
            back.add(recipe.assemble(input));
            for (var stack : ingredients)
                if (stack.getCount() > 1)
                    back.add(stack.copyWithCount(stack.getCount() - 1));
            // The fold shows the three slots across its middle row
            var grid = new ArrayList<ItemStack>(java.util.Collections.nCopies(9, ItemStack.EMPTY));
            grid.set(3, input.template());
            grid.set(4, input.base());
            grid.set(5, input.addition());
            return new Laid(true, back, grid);
        }

        @Override
        public Outcome poll(Object source, int waited, @Nullable UUID ticket)
        {
            return waited < TABLE_REST_TICKS ? Outcome.RUNNING : Outcome.done(List.of());
        }
    }

    /**
     * A Trellis: its Officiant gathers from the nearest ripe cell within the Trellis's reach that gives what the craft wants, planted by someone allied with
     * the Trellis's setter, setting it back to grown. The fold opens low over that cell and what it gathered sinks into it, then goes straight back, as a table's result does; it
     * waits while no such cell stands ripe.
     */
    private record Trellis(ServerLevel level, BlockPos officiant, BlockPos pos) implements OfficiantStation
    {
        /** Over a cell, low, as if the fold knelt to it. */
        static final float CELL_REST = 0.4F;
        /** Its opening, as far under what it gathered as a table's lies under its item. */
        static final float CELL_PLANE = CELL_REST - (TABLE_REST - 1);

        @Override
        public StationKind kind()
        {
            return StationKind.GLEBE;
        }

        private @Nullable BlockPos cell(Object source)
        {
            if (!(source instanceof GlebeGathering.Gathered gathered))
                return null;
            var owner = level.getBlockEntity(officiant) instanceof OfficiantTile tile ? tile.getOwner() : null;
            return GlebeGathering.ripeFor(level, pos, officiant, owner, gathered);
        }

        @Override
        public boolean canRun(Object source)
        {
            return cell(source) != null;
        }

        @Override
        public boolean isFree()
        {
            return true;
        }

        @Override
        public boolean canSupply(Object source)
        {
            return true;
        }

        @Override
        public List<ItemStack> clear()
        {
            return List.of();
        }

        @Override
        public int steps(List<ItemStack> ingredients)
        {
            return 1;
        }

        @Override
        public boolean ready(int step, int steps)
        {
            return true;
        }

        @Override
        public Fold foldOf(int step, int steps)
        {
            return resultFold();
        }

        @Override
        public Fold resultFold()
        {
            return new Fold(pos, TABLE_REST);
        }

        @Override
        public Laid lay(int step, UUID owner, String recipeId, Object source, List<ItemStack> ingredients, @Nullable UUID ticket)
        {
            var at = cell(source);
            if (at == null || !(source instanceof GlebeGathering.Gathered gathered))
                return new Laid(false, List.of());
            if (gathered.bottled() && (ingredients.isEmpty() || !ingredients.getFirst().is(net.minecraft.world.item.Items.GLASS_BOTTLE)))
                return new Laid(false, List.of());
            var taken = GlebeGathering.take(level, at, gathered);
            if (taken.isEmpty())
                return new Laid(false, List.of());
            var back = new ArrayList<ItemStack>();
            back.add(taken);
            // A bottle spent on sap is used up; anything else laid goes back
            ingredients.stream().skip(gathered.bottled() ? 1 : 0).filter(stack -> !stack.isEmpty()).forEach(back::add);
            // The fold kneels to the cell it took from, and what it gathered sinks into it there
            return new Laid(true, back, List.of(), new Fold(at, CELL_REST, CELL_PLANE));
        }

        @Override
        public Outcome poll(Object source, int waited, @Nullable UUID ticket)
        {
            return waited < TABLE_REST_TICKS ? Outcome.RUNNING : Outcome.done(List.of());
        }
    }

    /**
     * @return the ingredients a craft interrupted at a step has not laid out yet, which go back to the hoard
     */
    static List<ItemStack> unlaid(StationKind kind, int step, List<ItemStack> ingredients)
    {
        if (ingredients.isEmpty())
            return List.of();
        if (kind != StationKind.ALTAR && kind != StationKind.ATHANOR)
            return step == 0 ? List.copyOf(ingredients) : List.of();
        // The altar lays its pillars first, the catalyst last, and the athanor its crucibles first, the base last
        var unlaid = new ArrayList<ItemStack>();
        if (step < ingredients.size())
            unlaid.add(ingredients.getFirst());
        for (int index = step + 1; index < ingredients.size(); index++)
            unlaid.add(ingredients.get(index));
        return unlaid;
    }
}
