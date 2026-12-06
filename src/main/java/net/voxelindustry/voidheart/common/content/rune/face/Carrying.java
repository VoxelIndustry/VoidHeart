package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Suffering and Void acting on blocks and items inside a complex, where an edge is a path things travel along. Suffering takes: it breaks blocks for their
 * drops, lifts items from where they lie or from the container at its own place, and gives all of it to the places of the runes its edges point to. Void
 * folds: it moves a block, or items as they are, to the face of the rune it points to. A rune with no edge out gives to its own place instead, since the edge
 * that woke it brought it what it takes.
 * <p>
 * A rune's place is the container it lies on, reached from the face it is graved on, or else the container standing in front of it; with neither, what it
 * gives is laid down in front of its face.
 */
public final class Carrying
{
    /**
     * Where a rune of a complex gives what it carries: the block it lies on and the way its face looks.
     */
    public record Place(BlockPos on, Direction facing)
    {
        public BlockPos front()
        {
            return on.relative(facing);
        }

        /** Just off the middle of its face, where what it gives is laid down. */
        public Vec3 drop()
        {
            var middle = Vec3.atCenterOf(on);
            double out = facing == Direction.UP ? 0.55 : 0.75;
            return middle.add(facing.getStepX() * out, facing.getStepY() * out - (facing.getAxis() == Direction.Axis.Y ? 0 : 0.25), facing.getStepZ() * out);
        }
    }

    private Carrying()
    {
    }

    /**
     * Whether a block can be broken for its drops or folded elsewhere: anything solid enough to stand and empty of a block entity, never bedrock, and never
     * one half of a door or tall plant, whose other half would vanish without dropping anything.
     */
    public static boolean movable(ServerLevel level, BlockPos pos, BlockState state)
    {
        return !state.isAir() && state.getFluidState().isEmpty() && !state.hasBlockEntity() && state.getDestroySpeed(level, pos) >= 0
                && !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF);
    }

    public static @Nullable Storage<ItemVariant> storage(ServerLevel level, Place place)
    {
        var on = ItemStorage.SIDED.find(level, place.on(), place.facing());
        if (on != null)
            return on;
        return ItemStorage.SIDED.find(level, place.front(), place.facing().getOpposite());
    }

    /**
     * Suffering on blocks: breaks each it can and gives its drops away.
     *
     * @return what it touched, or null when it broke nothing
     */
    public static @Nullable Touched harvest(ServerLevel level, List<BlockPos> blocks, List<Place> to)
    {
        var taken = new ArrayList<BlockPos>();
        var dropped = new ArrayList<ItemEntity>();
        var received = new ArrayList<Place>();
        var stored = new ArrayList<Touched.Stored>();
        for (var pos : blocks)
        {
            var state = level.getBlockState(pos);
            if (!movable(level, pos, state))
                continue;
            var drops = Block.getDrops(state, level, pos, null);
            level.destroyBlock(pos, false);
            taken.add(pos);
            for (var stack : drops)
                dropped.addAll(give(level, stack, to, received, stored));
        }
        if (taken.isEmpty())
            return null;
        return new Touched(null, taken, dropped, landed(received, to), stored);
    }

    /**
     * Suffering on items: lifts the items given, or with none, takes from the container at its own place, and gives them away.
     *
     * @return what it touched, or null when it moved nothing
     */
    public static @Nullable Touched takeItems(ServerLevel level, List<ItemEntity> items, @Nullable Place source, List<Place> to)
    {
        var dropped = new ArrayList<ItemEntity>();
        var received = new ArrayList<Place>();
        var stored = new ArrayList<Touched.Stored>();
        boolean moved = false;
        if (items.isEmpty() && source != null)
        {
            var from = storage(level, source);
            if (from == null || !from.supportsExtraction())
                return null;
            long left = RuneBalance.SUFFERING_TAKE;
            for (var place : to)
            {
                if (left <= 0)
                    break;
                if (place.equals(source))
                    continue;
                var into = storage(level, place);
                long gone = 0;
                if (into != null)
                {
                    // One kind at a time, so the rune there is told what it was given
                    var kinds = new LinkedHashSet<ItemVariant>();
                    from.nonEmptyViews().forEach(view -> kinds.add(view.getResource()));
                    for (var kind : kinds)
                    {
                        if (gone >= left)
                            break;
                        long went = StorageUtil.move(from, into, kind::equals, left - gone, null);
                        if (went > 0)
                            stored.add(new Touched.Stored(place, kind.toStack((int) went)));
                        gone += went;
                    }
                }
                else
                {
                    var stack = extract(from, left);
                    gone = stack.getCount();
                    if (!stack.isEmpty())
                        dropped.add(lay(level, stack, place));
                }
                left -= gone;
                if (gone > 0)
                {
                    moved = true;
                    received.add(place);
                }
            }
        }
        else
            for (var item : items)
            {
                if (!item.isAlive() || item.getItem().isEmpty())
                    continue;
                var stack = item.getItem().copy();
                item.discard();
                dropped.addAll(give(level, stack, to, received, stored));
                moved = true;
            }
        if (!moved)
            return null;
        return new Touched(null, List.of(), dropped, landed(received, to), stored);
    }

    /**
     * Suffering or Void on what the rune upstream carried into the container at this rune's own place: takes out only that, never what else it holds, and
     * gives it on to the places past it, or for Void lays it before the first of them.
     *
     * @return what it touched, or null when none of it was there to move on
     */
    public static @Nullable Touched passStored(ServerLevel level, List<Touched.Stored> delivered, Place source, List<Place> to, boolean fold)
    {
        var from = storage(level, source);
        var onward = to.stream().filter(place -> !place.equals(source)).toList();
        if (from == null || !from.supportsExtraction() || onward.isEmpty())
            return null;
        var dropped = new ArrayList<ItemEntity>();
        var received = new ArrayList<Place>();
        var stored = new ArrayList<Touched.Stored>();
        for (var given : delivered)
        {
            ItemStack stack;
            try (var transaction = Transaction.openOuter())
            {
                long taken = from.extract(ItemVariant.of(given.stack()), given.stack().getCount(), transaction);
                transaction.commit();
                stack = given.stack().copyWithCount((int) taken);
            }
            if (stack.isEmpty())
                continue;
            if (fold)
            {
                dropped.add(lay(level, stack, onward.getFirst()));
                received.add(onward.getFirst());
            }
            else
                dropped.addAll(give(level, stack, onward, received, stored));
        }
        if (dropped.isEmpty() && received.isEmpty())
            return null;
        if (fold)
            folded(level, onward.getFirst().drop());
        return new Touched(null, List.of(), dropped, landed(received, onward), stored);
    }

    /**
     * Void on blocks: folds the first block it can into the open space before the first place that has room.
     *
     * @return what it touched, or null when nothing could be folded
     */
    public static @Nullable Touched foldBlock(ServerLevel level, List<BlockPos> blocks, List<Place> to)
    {
        for (var place : to)
        {
            var into = place.front();
            if (!level.getBlockState(into).canBeReplaced() || !level.getFluidState(into).isEmpty())
                continue;
            for (var pos : blocks)
            {
                var state = level.getBlockState(pos);
                if (pos.equals(into) || pos.equals(place.on()) || !movable(level, pos, state))
                    continue;
                level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
                // A block that can't stand where it would go, a torch over air, resolves to nothing there, so it goes back rather than being lost
                var resolved = Block.updateFromNeighbourShapes(state, level, into);
                if (resolved.isAir())
                {
                    level.setBlockAndUpdate(pos, state);
                    continue;
                }
                level.setBlockAndUpdate(into, resolved);
                folded(level, Vec3.atCenterOf(pos));
                folded(level, Vec3.atCenterOf(into));
                return new Touched(null, List.of(into), List.of(), Vec3.atCenterOf(into));
            }
        }
        return null;
    }

    /**
     * Void on items: folds them, as they are, to just before the first place.
     *
     * @return what it touched, or null when there was nothing to fold
     */
    public static @Nullable Touched foldItems(ServerLevel level, List<ItemEntity> items, List<Place> to)
    {
        var moved = items.stream().filter(ItemEntity::isAlive).toList();
        if (moved.isEmpty() || to.isEmpty())
            return null;
        var at = to.getFirst().drop();
        for (var item : moved)
        {
            folded(level, item.position());
            item.teleportTo(at.x, at.y, at.z);
            item.setDeltaMovement(Vec3.ZERO);
        }
        folded(level, at);
        return new Touched(null, List.of(), moved, at);
    }

    /**
     * Gives a stack to the first places with room for it, and lays what is left before the first.
     *
     * @param received gathers the places that took any of it
     * @param stored   gathers what each container took
     * @return the items it laid down
     */
    static List<ItemEntity> give(ServerLevel level, ItemStack stack, List<Place> to, List<Place> received, List<Touched.Stored> stored)
    {
        var left = stack.copy();
        for (var place : to)
        {
            if (left.isEmpty())
                return List.of();
            var into = storage(level, place);
            if (into == null || !into.supportsInsertion())
                continue;
            try (var transaction = Transaction.openOuter())
            {
                long inserted = into.insert(ItemVariant.of(left), left.getCount(), transaction);
                transaction.commit();
                if (inserted > 0)
                {
                    received.add(place);
                    stored.add(new Touched.Stored(place, left.copyWithCount((int) inserted)));
                }
                left.shrink((int) inserted);
            }
        }
        if (left.isEmpty() || to.isEmpty())
            return List.of();
        received.add(to.getFirst());
        return List.of(lay(level, left, to.getFirst()));
    }

    /** Where what was carried went first, for a rune downstream to look around: the first place that took any, else the first place. */
    private static Vec3 landed(List<Place> received, List<Place> to)
    {
        return (received.isEmpty() ? to.getFirst() : received.getFirst()).drop();
    }

    private static ItemEntity lay(ServerLevel level, ItemStack stack, Place place)
    {
        var at = place.drop();
        var item = new ItemEntity(level, at.x, at.y, at.z, stack);
        item.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(item);
        return item;
    }

    /** Takes up to this many of whatever the storage gives first. */
    private static ItemStack extract(Storage<ItemVariant> from, long most)
    {
        try (var transaction = Transaction.openOuter())
        {
            var resource = StorageUtil.findExtractableResource(from, transaction);
            if (resource == null)
                return ItemStack.EMPTY;
            long taken = from.extract(resource, Math.min(most, resource.toStack().getMaxStackSize()), transaction);
            transaction.commit();
            return resource.toStack((int) taken);
        }
    }

    private static void folded(ServerLevel level, Vec3 at)
    {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.x, at.y, at.z, 12, 0.25, 0.25, 0.25, 0.02);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 0.3F, 1.6F);
    }
}
