package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;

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
    /** How long a laid item is followed through the stacks it merges into, well past any message's way down a line. */
    private static final long FOLLOW_TICKS = 1200;
    /** Laid items followed through merges, and the stacks they merged into, with the tick each began to be followed. */
    private static final Map<UUID, Long>        FOLLOWED = new HashMap<>();
    /** Where each followed item gave its items on merging: the stack it gave into and how many. */
    private static final Map<UUID, List<Merge<UUID>>> MERGES   = new HashMap<>();

    /** Every merge followed so far, in order, so a merge is told from what came before or after it. */
    private static long mergeOrder;

    /**
     * One stack giving some of its items to another on merging.
     *
     * @param order when it happened among all merges followed, past the {@link #order()} of any drop laid before it
     */
    record Merge<K>(K into, int count, long order)
    {
    }

    /** Where merges have got to: a drop laid now goes by only the merges after this. */
    static long order()
    {
        return mergeOrder;
    }

    /**
     * Where a rune of a complex gives what it carries: the block it lies on and the way its face looks. A place is told apart by those alone.
     *
     * @param key what the rune there is keyed to, the only kind its place takes, or null for any
     */
    public record Place(BlockPos on, Direction facing, @Nullable Identifier key)
    {
        public Place(BlockPos on, Direction facing)
        {
            this(on, facing, null);
        }

        public boolean takes(ItemStack stack)
        {
            return RuneKeys.admits(key, stack);
        }

        public boolean takes(ItemVariant kind)
        {
            return RuneKeys.admits(key, kind.getItem());
        }

        @Override
        public boolean equals(Object other)
        {
            return other instanceof Place place && on.equals(place.on) && facing == place.facing;
        }

        @Override
        public int hashCode()
        {
            return 31 * on.hashCode() + facing.hashCode();
        }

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

    /**
     * Items of one kind a rune carried into the container at a place.
     *
     * @param before how many of that kind the container held before they went in
     */
    record Delivered<K>(K kind, long count, long before)
    {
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

    /** The container a rune's place opens onto, or null, never loading a chunk to find one. */
    public static @Nullable Storage<ItemVariant> storage(ServerLevel level, Place place)
    {
        var on = level.isLoaded(place.on()) ? ItemStorage.SIDED.find(level, place.on(), place.facing()) : null;
        if (on != null)
            return on;
        return !level.isLoaded(place.front()) ? null : ItemStorage.SIDED.find(level, place.front(), place.facing().getOpposite());
    }

    /**
     * Suffering on blocks: breaks each it can and gives its drops away.
     *
     * @return what it touched, or null when it broke nothing
     */
    public static @Nullable Touched harvest(ServerLevel level, List<BlockPos> blocks, List<Place> to)
    {
        return harvest(level, blocks, to, null);
    }

    /**
     * Suffering on blocks, breaking with the tool the container at the rune's own place holds, if any: the drops are the tool's, Fortune and Silk Touch
     * included, the tool wears as it would in a hand, and what a block gives besides its drops, an ore's experience, is let out where it stood.
     *
     * @param source the rune's own place, whose container lends the tool, or null for none
     */
    public static @Nullable Touched harvest(ServerLevel level, List<BlockPos> blocks, List<Place> to, @Nullable Place source)
    {
        var taken = new ArrayList<BlockPos>();
        var dropped = new ArrayList<Touched.Dropped>();
        var received = new ArrayList<Place>();
        var stored = new ArrayList<Touched.Stored>();
        var tools = source == null ? null : storage(level, source);
        for (var pos : blocks)
        {
            var state = level.getBlockState(pos);
            if (!movable(level, pos, state))
                continue;
            var tool = tools == null ? null : lent(tools, state);
            var held = tool == null ? ItemStack.EMPTY : tool.toStack();
            var drops = Block.getDrops(state, level, pos, null, null, held);
            // With every place's container full, the block stays where it is rather than being laid on the floor to rot
            if (!room(level, drops, to))
                break;
            level.destroyBlock(pos, false);
            state.spawnAfterBreak(level, pos, held, true);
            if (tool != null)
                wear(level, pos, state, tools, tool);
            taken.add(pos);
            for (var stack : drops)
                give(level, stack, to, received, stored, dropped);
        }
        if (taken.isEmpty())
            return null;
        return Touched.carried(taken, landed(received, to), stored, dropped);
    }

    /**
     * Suffering on items: lifts the items given, or with none, takes from the container at its own place, and gives them away.
     *
     * @return what it touched, or null when it moved nothing
     */
    public static @Nullable Touched takeItems(ServerLevel level, List<ItemEntity> items, @Nullable Place source, List<Place> to)
    {
        var dropped = new ArrayList<Touched.Dropped>();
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
                    from.nonEmptyViews().forEach(view ->
                    {
                        if (source.takes(view.getResource()) && place.takes(view.getResource()))
                            kinds.add(view.getResource());
                    });
                    for (var kind : kinds)
                    {
                        if (gone >= left)
                            break;
                        long went;
                        long before = held(into, kind);
                        try (var transaction = Transaction.openOuter())
                        {
                            long had = held(from, kind);
                            went = StorageUtil.move(from, into, kind::equals, left - gone, transaction);
                            if (went <= 0)
                                continue;
                            // A place whose container is the one taken from, as a chest two runes look into, takes nothing and is passed by
                            if (held(from, kind) != had - went)
                                break;
                            transaction.commit();
                        }
                        if (shows(into, kind, before, went))
                            stored.add(new Touched.Stored(place, kind.toStack((int) went), before));
                        gone += went;
                    }
                }
                else
                {
                    var stack = extract(from, left, kind -> source.takes(kind) && place.takes(kind));
                    gone = stack.getCount();
                    if (!stack.isEmpty())
                        dropped.add(new Touched.Dropped(place, lay(level, stack, place)));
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
                give(level, stack, to, received, stored, dropped);
                moved = true;
            }
        if (!moved)
            return null;
        return Touched.carried(List.of(), landed(received, to), stored, dropped);
    }

    /**
     * Suffering or Void on what the rune upstream carried into the container at this rune's own place: takes out only that, never what else it holds, and
     * gives it on to the places past it, or for Void lays it before the first of them.
     * <p>
     * A container's items carry no mark of where they came from, so what goes on is the items of each kind it holds above what it held before the delivery,
     * never more than was delivered. Items of that kind put in since in place of the ones delivered go on in their stead; the container's own stock never
     * does.
     *
     * @return what it touched, or null when none of it was there to move on
     */
    public static @Nullable Touched passStored(ServerLevel level, List<Touched.Stored> delivered, Place source, List<Place> to, boolean fold)
    {
        var from = storage(level, source);
        var onward = to.stream().filter(place -> !place.equals(source)).toList();
        if (from == null || !from.supportsExtraction() || onward.isEmpty())
            return null;
        var dropped = new ArrayList<Touched.Dropped>();
        var received = new ArrayList<Place>();
        var stored = new ArrayList<Touched.Stored>();
        var inserts = delivered.stream().map(given -> new Delivered<>(ItemVariant.of(given.stack()), given.stack().getCount(), given.before())).toList();
        for (var given : byKind(inserts))
        {
            var kind = given.kind();
            if (!source.takes(kind))
                continue;
            long still = still(given, held(from, kind));
            if (still <= 0)
                continue;
            long taken;
            try (var transaction = Transaction.openOuter())
            {
                taken = from.extract(kind, still, transaction);
                transaction.commit();
            }
            int most = kind.toStack().getMaxStackSize();
            for (long left = taken; left > 0; left -= most)
            {
                var stack = kind.toStack((int) Math.min(left, most));
                if (fold)
                {
                    dropped.add(new Touched.Dropped(onward.getFirst(), lay(level, stack, onward.getFirst())));
                    received.add(onward.getFirst());
                }
                else
                    give(level, stack, onward, received, stored, dropped, from);
            }
        }
        if (dropped.isEmpty() && received.isEmpty())
            return null;
        if (fold)
            folded(level, onward.getFirst().drop());
        return Touched.carried(List.of(), landed(received, onward), stored, dropped);
    }

    /**
     * Everything of a kind carried into one container in one act counted together, against what it held before the first of it went in, since each later
     * insert of that kind was counted against what the earlier ones had already added. Kinds keep the order they first went in.
     */
    static <K> List<Delivered<K>> byKind(List<Delivered<K>> inserts)
    {
        var kinds = new LinkedHashMap<K, Delivered<K>>();
        for (var insert : inserts)
            kinds.merge(insert.kind(), insert, (first, more) -> new Delivered<>(first.kind(), first.count() + more.count(), first.before()));
        return List.copyOf(kinds.values());
    }

    /**
     * How many of what was carried in are still there to go on: never more than went in, and none of the container's own stock should some of them have been
     * taken out since.
     */
    static long still(Delivered<?> delivered, long held)
    {
        return Math.max(0, Math.min(delivered.count(), held - delivered.before()));
    }

    /**
     * The items a rune upstream laid before a place, each in an entity holding only those. One that merged into another stack is followed into the very stack
     * it gave its items to, as many as it gave, and one that took another stack in has only its own split off, so what else lay there stays. One picked up,
     * burnt or swallowed by a hopper is gone.
     */
    static List<ItemEntity> stillLying(ServerLevel level, List<Touched.Dropped> dropped)
    {
        var lying = new HashMap<UUID, ItemEntity>();
        Function<UUID, Integer> holding = id ->
        {
            if (!(level.getEntity(id) instanceof ItemEntity item) || !item.isAlive())
                return 0;
            lying.put(id, item);
            return item.getItem().getCount();
        };
        var left = new HashMap<UUID, Integer>();
        var through = new IdentityHashMap<Merge<UUID>, Integer>();
        var laidCounts = new HashMap<UUID, Integer>();
        var since = new HashMap<UUID, Long>();
        for (var laid : dropped)
        {
            laidCounts.merge(laid.item().getUUID(), laid.stack().getCount(), Integer::sum);
            since.merge(laid.item().getUUID(), laid.since(), Math::min);
        }
        var kept = kept(laidCounts, since, MERGES);
        var taken = new LinkedHashMap<UUID, Integer>();
        for (var laid : dropped)
            claims(laid.item().getUUID(), laid.stack().getCount(), laid.since(), MERGES, left, through, kept, holding)
                    .forEach((id, count) -> taken.merge(id, count, Integer::sum));
        var found = new ArrayList<ItemEntity>();
        taken.forEach((id, count) ->
        {
            var item = lying.get(id);
            var holds = item.getItem();
            if (count >= holds.getCount())
            {
                found.add(item);
                return;
            }
            item.setItem(holds.copyWithCount(holds.getCount() - count));
            var split = new ItemEntity(level, item.getX(), item.getY(), item.getZ(), holds.copyWithCount(count));
            split.setDeltaMovement(Vec3.ZERO);
            level.addFreshEntity(split);
            found.add(split);
        });
        return found;
    }

    /**
     * How many of a laid item's own each stack still lying holds: up to the count laid, from the item itself while it lies there, and on along each merge it
     * gave into after it was laid, never more than went that way, through stacks gone since as well, until stacks still lying are reached. At each stack only
     * the merges after the laid items came into it are followed, since what it gave before held none of them.
     *
     * @param since   the {@link #order()} the laid item was laid at
     * @param left    what each stack still lying holds beyond what earlier claims took, filled from {@code holding} as stacks are reached
     * @param through what each merge still carries beyond what earlier claims took along it, by the merge itself, so claims that meet in one stack share
     *                what went on from it
     * @param kept    how many of the laid items each stack still keeps beyond what earlier claims took there, from {@link #kept}
     * @param holding what a stack holds, none once it is gone
     */
    static <K> Map<K, Integer> claims(K start, int count, long since, Map<K, List<Merge<K>>> merges, Map<K, Integer> left, Map<Merge<K>, Integer> through,
                                      Map<K, Integer> kept, Function<K, Integer> holding)
    {
        var taken = new LinkedHashMap<K, Integer>();
        claim(start, count, since, merges, left, through, kept, holding, taken, new HashSet<>());
        return taken;
    }

    /**
     * How many of the laid items each stack keeps: what was laid as it, and what merges reaching it from the laid items brought, less what it gave on after
     * the first of them came into it. Items an unfollowed stack merged in never count, what a stack gave before the laid items came never does either, and
     * what it gave after is counted once however many claims meet there.
     *
     * @param since when each laid item was laid, by {@link #order()}
     */
    static <K> Map<K, Integer> kept(Map<K, Integer> laid, Map<K, Long> since, Map<K, List<Merge<K>>> merges)
    {
        // When the laid items first came into each stack they reach
        var arrived = new HashMap<K, Long>(since);
        boolean moved = true;
        while (moved)
        {
            moved = false;
            for (var from : List.copyOf(arrived.keySet()))
                for (var merge : merges.getOrDefault(from, List.of()))
                    if (merge.order() > arrived.get(from) && merge.order() < arrived.getOrDefault(merge.into(), Long.MAX_VALUE))
                    {
                        arrived.put(merge.into(), merge.order());
                        moved = true;
                    }
        }
        var kept = new HashMap<K, Integer>(laid);
        arrived.forEach((from, at) ->
        {
            for (var merge : merges.getOrDefault(from, List.of()))
                if (merge.order() > at)
                {
                    kept.merge(merge.into(), merge.count(), Integer::sum);
                    kept.merge(from, -merge.count(), Integer::sum);
                }
        });
        kept.replaceAll((stack, count) -> Math.max(0, count));
        return kept;
    }

    private static <K> int claim(K at, int count, long after, Map<K, List<Merge<K>>> merges, Map<K, Integer> left, Map<Merge<K>, Integer> through,
                                 Map<K, Integer> kept, Function<K, Integer> holding, Map<K, Integer> taken, Set<K> seen)
    {
        if (count <= 0 || !seen.add(at))
            return 0;
        int claimed = Math.min(count, Math.min(kept.getOrDefault(at, 0), left.computeIfAbsent(at, holding)));
        if (claimed > 0)
        {
            left.merge(at, -claimed, Integer::sum);
            kept.merge(at, -claimed, Integer::sum);
            taken.merge(at, claimed, Integer::sum);
        }
        for (var merge : merges.getOrDefault(at, List.of()))
        {
            int carries = through.computeIfAbsent(merge, Merge::count);
            if (claimed >= count || carries <= 0 || merge.order() <= after)
                continue;
            int went = claim(merge.into(), Math.min(count - claimed, carries), merge.order(), merges, left, through, kept, holding, taken, seen);
            through.put(merge, carries - went);
            claimed += went;
        }
        return claimed;
    }

    /** Follows an item laid or moved by a rune through what it merges into, for the rune downstream. */
    static void follow(ItemEntity item)
    {
        long now = item.level().getGameTime();
        if (FOLLOWED.size() > 64)
        {
            FOLLOWED.values().removeIf(since -> now - since > FOLLOW_TICKS || since > now);
            MERGES.keySet().retainAll(FOLLOWED.keySet());
        }
        FOLLOWED.put(item.getUUID(), now);
    }

    /** Called as one item lying about gives some of its items to another, as items lying together do. */
    public static void merged(ItemEntity from, ItemEntity into, int count)
    {
        if (count <= 0 || !(from.level() instanceof ServerLevel) || !FOLLOWED.containsKey(from.getUUID()))
            return;
        MERGES.computeIfAbsent(from.getUUID(), id -> new ArrayList<>()).add(new Merge<>(into.getUUID(), count, ++mergeOrder));
        // The stack it gave into is followed in turn, should it merge on again
        follow(into);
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
            if (!open(level, place))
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
        moved.forEach(Carrying::follow);
        return Touched.carried(List.of(), at, List.of(), moved.stream().map(item -> new Touched.Dropped(to.getFirst(), item)).toList());
    }

    /**
     * Gives a stack to the first places with room for it, and lays what is left before the first.
     *
     * @param received gathers the places that took any of it
     * @param stored   gathers what each container took
     * @param dropped  gathers the items it laid down
     */
    static void give(ServerLevel level, ItemStack stack, List<Place> to, List<Place> received, List<Touched.Stored> stored, List<Touched.Dropped> dropped)
    {
        give(level, stack, to, received, stored, dropped, null);
    }

    /**
     * @param source the container the stack was taken from, which a place looking into the same container gives nothing back to
     */
    private static void give(ServerLevel level, ItemStack stack, List<Place> to, List<Place> received, List<Touched.Stored> stored, List<Touched.Dropped> dropped,
                             @Nullable Storage<ItemVariant> source)
    {
        var left = stack.copy();
        for (var place : to)
        {
            if (left.isEmpty())
                return;
            var into = storage(level, place);
            if (into == null || !into.supportsInsertion() || !place.takes(left))
                continue;
            var kind = ItemVariant.of(left);
            long before = held(into, kind);
            try (var transaction = Transaction.openOuter())
            {
                long had = source == null ? 0 : held(source, kind);
                long inserted = into.insert(kind, left.getCount(), transaction);
                // A place whose container is the one the stack came from, as a chest two runes look into, would only take it back, and is passed by
                if (source != null && inserted > 0 && held(source, kind) != had)
                    continue;
                transaction.commit();
                if (inserted > 0)
                {
                    received.add(place);
                    if (shows(into, kind, before, inserted))
                        stored.add(new Touched.Stored(place, left.copyWithCount((int) inserted), before));
                }
                left.shrink((int) inserted);
            }
        }
        if (left.isEmpty() || to.isEmpty())
            return;
        // Laid where it is welcome and lies open first, rather than before a full container that takes it too
        var at = to.stream().filter(place -> place.takes(left) && storage(level, place) == null).findFirst()
                .or(() -> to.stream().filter(place -> place.takes(left)).findFirst()).orElse(to.getFirst());
        received.add(at);
        dropped.add(new Touched.Dropped(at, lay(level, left, at)));
    }

    /**
     * Whether the places can take all of a block's drops. A drop fits when a place without a container takes it, since it is laid down there, or when no
     * place takes it at all, since it is laid down too and must not hold the block back; else only when the containers that take it hold it all.
     */
    static boolean room(ServerLevel level, List<ItemStack> drops, List<Place> to)
    {
        var stores = new ArrayList<@Nullable Storage<ItemVariant>>();
        for (var place : to)
            stores.add(storage(level, place));
        try (var transaction = Transaction.openOuter())
        {
            for (var stack : drops)
            {
                boolean taken = false;
                boolean open = false;
                for (int i = 0; i < to.size(); i++)
                    if (to.get(i).takes(stack))
                    {
                        taken = true;
                        open |= stores.get(i) == null;
                    }
                if (!taken || open)
                    continue;
                long left = stack.getCount();
                var kind = ItemVariant.of(stack);
                for (int i = 0; i < to.size() && left > 0; i++)
                    if (to.get(i).takes(stack) && stores.get(i) != null && stores.get(i).supportsInsertion())
                        left -= stores.get(i).insert(kind, left, transaction);
                if (left > 0)
                    return false;
            }
            // Only asked: closing the transaction unasked gives everything back
            return true;
        }
    }

    /** Whether the places can take what a block would drop, broken as {@link #harvest} would break it. */
    static boolean roomFor(ServerLevel level, BlockPos pos, List<Place> to, Place source)
    {
        var state = level.getBlockState(pos);
        var tools = storage(level, source);
        var tool = tools == null ? null : lent(tools, state);
        return room(level, Block.getDrops(state, level, pos, null, null, tool == null ? ItemStack.EMPTY : tool.toStack()), to);
    }

    /** Whether the space before a place is open for a block folded there, never so in a chunk that isn't loaded. */
    static boolean open(ServerLevel level, Place place)
    {
        return level.isLoaded(place.front()) && level.getBlockState(place.front()).canBeReplaced() && level.getFluidState(place.front()).isEmpty();
    }

    /** The kinds a container gives up that a rune there is keyed to take. */
    static List<ItemVariant> offered(Storage<ItemVariant> from, Place source)
    {
        var kinds = new LinkedHashSet<ItemVariant>();
        for (var view : from.nonEmptyViews())
            if (source.takes(view.getResource()))
                kinds.add(view.getResource());
        kinds.removeIf(kind -> StorageUtil.simulateExtract(from, kind, 1, null) <= 0);
        return List.copyOf(kinds);
    }

    /**
     * Why none of these kinds would leave a container for any of the places: {@link RuneWait#FULL} when one welcomes a kind but has no room for it,
     * {@link RuneWait#REFUSED} when none welcomes any, or null when something would go.
     */
    static @Nullable RuneWait refusal(ServerLevel level, List<ItemVariant> kinds, List<Place> to, Place source)
    {
        boolean welcome = false;
        for (var place : to)
            for (var kind : kinds)
            {
                if (place.equals(source) || !place.takes(kind))
                    continue;
                var into = storage(level, place);
                if (into == null || into.supportsInsertion() && StorageUtil.simulateInsert(into, kind, 1, null) > 0)
                    return null;
                welcome = true;
            }
        return welcome ? RuneWait.FULL : RuneWait.REFUSED;
    }

    /**
     * Whether a container shows what was just put in it on top of what it showed before, so that count is true to go by. One that takes items it does not show,
     * as a Fold not shown that item, keeps no receipt, and what went in is not passed on from it.
     */
    private static boolean shows(Storage<ItemVariant> storage, ItemVariant kind, long before, long added)
    {
        return held(storage, kind) == before + added;
    }

    /** How many of an item a container holds. */
    private static long held(Storage<ItemVariant> storage, ItemVariant kind)
    {
        long count = 0;
        for (var view : storage.nonEmptyViews())
            if (view.getResource().equals(kind))
                count += view.getAmount();
        return count;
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
        follow(item);
        return item;
    }

    /** The tool a container lends, never one it shows but won't give, as an unpowered Fold, so its enchantments never work unworn. */
    private static @Nullable ItemVariant lent(Storage<ItemVariant> tools, BlockState state)
    {
        var tool = tool(tools, state);
        return tool != null && StorageUtil.simulateExtract(tools, tool, 1, null) == 1 ? tool : null;
    }

    /** The tool a container holds for breaking a block: one right for the block's drops first, else any that wears. */
    static @Nullable ItemVariant tool(Storage<ItemVariant> tools, BlockState state)
    {
        ItemVariant any = null;
        for (var view : tools.nonEmptyViews())
        {
            var kind = view.getResource();
            var stack = kind.toStack();
            if (!stack.isDamageableItem() || !stack.has(DataComponents.TOOL))
                continue;
            if (stack.isCorrectToolForDrops(state))
                return kind;
            if (any == null)
                any = kind;
        }
        return any;
    }

    /**
     * Wears a lent tool as breaking the block by hand would: not at all for a block that breaks at once, else by what the tool loses per block. It goes back
     * unless it broke.
     */
    private static void wear(ServerLevel level, BlockPos pos, BlockState state, Storage<ItemVariant> tools, ItemVariant tool)
    {
        var rule = tool.toStack().get(DataComponents.TOOL);
        if (rule == null || rule.damagePerBlock() <= 0 || state.getDestroySpeed(level, pos) == 0)
            return;
        try (var transaction = Transaction.openOuter())
        {
            if (tools.extract(tool, 1, transaction) != 1)
                return;
            var worn = tool.toStack();
            worn.hurtAndBreak(rule.damagePerBlock(), level, null, item -> { });
            if (!worn.isEmpty() && tools.insert(ItemVariant.of(worn), 1, transaction) != 1)
                return;
            transaction.commit();
        }
    }

    /** Takes up to this many of whatever the storage gives first of the kinds wanted. */
    private static ItemStack extract(Storage<ItemVariant> from, long most, Predicate<ItemVariant> wanted)
    {
        try (var transaction = Transaction.openOuter())
        {
            var resource = StorageUtil.findExtractableResource(from, wanted, transaction);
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
