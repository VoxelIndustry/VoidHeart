package net.voxelindustry.voidheart.common.content.creation;

import lombok.Getter;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.hoard.CovenantLook;
import net.voxelindustry.voidheart.common.content.hoard.HoardKey;
import net.voxelindustry.voidheart.common.content.hoard.HoardReach;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.hoard.Widening;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Holds up to {@link StasisBalance#CAPACITY} strands and threads of creation. While the field round it draws void energy and it has Stillness to burn,
 * time passes in it at a quarter of its pace. It lends what it holds to its placer's hoard, or their covenant's once widened: the hoard shows and gives
 * them, pays its Stillness when relays leave it short, and, while the field works, gives it the strands and threads it keeps.
 */
public class StasisFieldTile extends TileBase implements IEssenceReceiver, PocketHoard.LentStore
{
    @Getter
    @Nullable
    private UUID owner;
    @Getter
    @Nullable
    private UUID widenedTo;

    private final List<ItemStack> held = new ArrayList<>();
    private int     stillness;
    @Getter
    private boolean working;

    /** The hoard it lends itself to, null while lent to none. */
    private @Nullable HoardKey lentTo;

    public StasisFieldTile(BlockPos pos, BlockState state)
    {
        super(CreationContent.STASIS_FIELD_TILE, pos, state);
    }

    public void setOwner(UUID owner)
    {
        this.owner = owner;
        setChanged();
    }

    public int count()
    {
        return held.stream().mapToInt(ItemStack::getCount).sum();
    }

    public int room()
    {
        return StasisBalance.CAPACITY - count();
    }

    public List<ItemStack> held()
    {
        return List.copyOf(held);
    }

    public int stillness()
    {
        return stillness;
    }

    /**
     * Takes in what it can of a strand or thread, merging with what it holds alike.
     *
     * @return what is left of the stack
     */
    public ItemStack insert(ItemStack stack)
    {
        if (!(stack.getItem() instanceof CreationStrandItem) || stack.isEmpty() || level == null)
            return stack;
        stack = CreationStrandItem.settle(stack.copy(), level.getGameTime());
        if (!(stack.getItem() instanceof CreationStrandItem))
            return stack;
        int moved = Math.min(room(), stack.getCount());
        if (moved <= 0)
            return stack;
        put(stack.copyWithCount(moved));
        stack.shrink(moved);
        changed();
        return stack;
    }

    private void put(ItemStack stack)
    {
        for (var kept : held)
        {
            if (ItemStack.isSameItemSameComponents(kept, stack) && kept.getCount() < kept.getMaxStackSize())
            {
                int merged = Math.min(stack.getCount(), kept.getMaxStackSize() - kept.getCount());
                kept.grow(merged);
                stack.shrink(merged);
                if (stack.isEmpty())
                    return;
            }
        }
        while (!stack.isEmpty())
            held.add(stack.split(stack.getMaxStackSize()));
    }

    /**
     * @return the last stack put in, which it no longer holds, or empty
     */
    public ItemStack takeLast()
    {
        if (held.isEmpty())
            return ItemStack.EMPTY;
        var taken = held.removeLast();
        changed();
        return taken;
    }

    private void changed()
    {
        setChanged();
        sync();
        var hoard = lentHoard();
        if (hoard != null)
            hoard.lentChanged();
    }

    // Lent to the hoard

    @Override
    public Map<ItemVariant, Long> lent()
    {
        var view = new LinkedHashMap<ItemVariant, Long>();
        for (var stack : held)
            view.merge(ItemVariant.of(stack), (long) stack.getCount(), Long::sum);
        return view;
    }

    /**
     * Takes what matches exactly first, then the same strands under an older stamp: a working field pushes its stamps on each period, so a screen or a
     * plan that read the hoard a moment ago still names them by the stamp they had.
     */
    @Override
    public long take(ItemVariant variant, long amount)
    {
        long taken = take(variant, amount, true);
        if (taken < amount)
            taken += take(variant, amount - taken, false);
        if (taken > 0)
        {
            setChanged();
            sync();
        }
        return taken;
    }

    private long take(ItemVariant variant, long amount, boolean exact)
    {
        long taken = 0;
        for (var iterator = held.iterator(); iterator.hasNext() && taken < amount; )
        {
            var stack = iterator.next();
            if (exact ? !variant.matches(stack) : !sameButStamp(variant, stack))
                continue;
            int part = (int) Math.min(stack.getCount(), amount - taken);
            stack.shrink(part);
            taken += part;
            if (stack.isEmpty())
                iterator.remove();
        }
        return taken;
    }

    private static boolean sameButStamp(ItemVariant variant, ItemStack stack)
    {
        if (!variant.isOf(stack.getItem()))
            return false;
        var wanted = variant.toStack();
        wanted.remove(CreationContent.DECAYS_AT);
        var kept = stack.copy();
        kept.remove(CreationContent.DECAYS_AT);
        return ItemStack.isSameItemSameComponents(wanted, kept);
    }

    private GlobalPos lendingId()
    {
        return GlobalPos.of(level.dimension(), worldPosition);
    }

    private PocketHoard.@Nullable Hoard lentHoard()
    {
        if (lentTo == null || !(level instanceof ServerLevel serverLevel))
            return null;
        return PocketHoard.get(serverLevel.getServer()).of(lentTo);
    }

    /**
     * @return the hoard it opens onto, or null on the client, without a placer, for a placer without a pocket, once its covenant is left, or where
     * hoards can't be reached
     */
    public PocketHoard.@Nullable Hoard hoard()
    {
        if (!(level instanceof ServerLevel serverLevel) || HoardReach.forbidden(serverLevel))
            return null;
        var key = hoardKey();
        if (key.isEmpty())
            return null;
        if (!key.get().isCovenant() && !VoidPocketState.getVoidPocketState(serverLevel).hasPocket(owner))
            return null;
        return PocketHoard.get(serverLevel.getServer()).of(key.get());
    }

    public Optional<HoardKey> hoardKey()
    {
        if (!(level instanceof ServerLevel serverLevel))
            return Optional.empty();
        return Widening.keyOf(serverLevel.getServer(), owner, widenedTo);
    }

    public void toggleWidening(ServerPlayer player)
    {
        var outcome = Widening.toggle(player, owner, widenedTo);
        if (!outcome.changed())
            return;
        widenedTo = outcome.widenedTo();
        relend();
        showLook();
        setChanged();
        sync();
    }

    /** Lends itself to the hoard it now opens onto, and takes itself back from any other. */
    private void relend()
    {
        var hoard = hoard();
        var key = hoard == null ? null : hoard.key();
        if (java.util.Objects.equals(key, lentTo))
            return;
        var old = lentHoard();
        if (old != null)
            old.unlend(lendingId());
        lentTo = key;
        if (hoard != null)
            hoard.lend(lendingId(), this);
    }

    @Override
    public void setRemoved()
    {
        var old = lentHoard();
        if (old != null)
            old.unlend(lendingId());
        lentTo = null;
        super.setRemoved();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null)
        {
            for (var stack : held)
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
            held.clear();
        }
        super.preRemoveSideEffects(pos, state);
    }

    // Working

    public static void tick(Level level, BlockPos pos, BlockState state, StasisFieldTile field)
    {
        if (level.getGameTime() % StasisBalance.PERIOD != Math.floorMod(pos.asLong(), StasisBalance.PERIOD) || !(level instanceof ServerLevel serverLevel))
            return;
        field.relend();
        field.work(serverLevel);
        field.showLook();
    }

    private void work(ServerLevel level)
    {
        long now = level.getGameTime();
        var hoard = lentHoard();
        boolean wanted = !held.isEmpty() || (hoard != null && hasStrands(hoard));
        boolean wasWorking = working;
        working = wanted && pay(level, hoard);

        // Time slows for what it holds while it works; what came undone anyway turns inert and goes into the hoard, or out of it if there is none
        boolean moved = false;
        boolean pushed = false;
        var spent = new ArrayList<ItemStack>();
        for (var iterator = held.listIterator(); iterator.hasNext(); )
        {
            var stack = iterator.next();
            var decaysAt = stack.get(CreationContent.DECAYS_AT);
            if (working && decaysAt != null)
            {
                stack.set(CreationContent.DECAYS_AT, CreationDecay.held(decaysAt, StasisBalance.PERIOD));
                pushed = true;
            }
            var settled = CreationStrandItem.settle(stack, now);
            if (settled != stack)
            {
                iterator.remove();
                spent.add(settled);
                moved = true;
            }
        }
        for (var stack : spent)
            giveAway(stack, hoard);

        if (working && hoard != null)
            moved |= drawFrom(hoard, now);

        if (moved || working != wasWorking)
        {
            setChanged();
            sync();
            if (moved && hoard != null)
                hoard.lentChanged();
        }
        // The stamps it pushed on are saved, or a reload would take back the time it held
        else if (pushed)
            setChanged();
    }

    private void giveAway(ItemStack stack, PocketHoard.@Nullable Hoard hoard)
    {
        if (hoard != null)
            stack.shrink((int) hoard.insert(ItemVariant.of(stack), stack.getCount()));
        if (!stack.isEmpty())
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, stack);
    }

    private static boolean hasStrands(PocketHoard.Hoard hoard)
    {
        return hoard.kept().keySet().stream().anyMatch(variant -> variant.getItem() instanceof CreationStrandItem);
    }

    /** Takes the strands and threads the hoard keeps into itself, as room allows. */
    private boolean drawFrom(PocketHoard.Hoard hoard, long now)
    {
        boolean moved = false;
        for (var entry : List.copyOf(hoard.kept().entrySet()))
        {
            int room = room();
            if (room <= 0)
                break;
            var variant = entry.getKey();
            if (!(variant.getItem() instanceof CreationStrandItem))
                continue;
            var stack = CreationStrandItem.settle(variant.toStack((int) Math.min(room, entry.getValue())), now);
            if (!(stack.getItem() instanceof CreationStrandItem))
                continue;
            // Only what the hoard keeps itself: taking through extract could take back from this very field
            int taken = (int) hoard.extractKept(variant, stack.getCount());
            if (taken <= 0)
                continue;
            put(stack.copyWithCount(taken));
            moved = true;
        }
        return moved;
    }

    /**
     * Pays a period of work: void energy from the field round it, Stillness from what relays gave it, topped up from its hoard's reserve.
     */
    private boolean pay(ServerLevel level, PocketHoard.@Nullable Hoard hoard)
    {
        if (stillness < StasisBalance.STILLNESS_PER_PERIOD && hoard != null)
            stillness += (int) hoard.extractEssence(EssenceRegistry.STILLNESS, StasisBalance.STILLNESS_CAPACITY - stillness);
        if (stillness < StasisBalance.STILLNESS_PER_PERIOD)
            return false;
        if (VoidEnergy.available(level, worldPosition) < StasisBalance.ENERGY_PER_PERIOD)
            return false;
        if (VoidEnergy.draw(level, worldPosition, StasisBalance.ENERGY_PER_PERIOD) < StasisBalance.ENERGY_PER_PERIOD)
            return false;
        stillness -= StasisBalance.STILLNESS_PER_PERIOD;
        return true;
    }

    private void showLook()
    {
        CovenantLook.show(level, worldPosition, widenedTo != null, working);
    }

    // Stillness from relays

    @Override
    public int spaceFor(EssenceType type)
    {
        return type == EssenceRegistry.STILLNESS ? StasisBalance.STILLNESS_CAPACITY - stillness : 0;
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int taken = Math.min(amount, spaceFor(type));
        if (taken > 0)
        {
            stillness += taken;
            setChanged();
        }
        return taken;
    }

    @Override
    public int amountOf(EssenceType type)
    {
        return 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    // Saving

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        widenedTo = tag.read("widened_to", UUIDUtil.CODEC).orElse(null);
        held.clear();
        tag.read("held", ItemStack.CODEC.listOf()).ifPresent(stacks -> stacks.forEach(stack -> held.add(stack.copy())));
        stillness = Math.clamp(tag.getIntOr("stillness", 0), 0, StasisBalance.STILLNESS_CAPACITY);
        working = tag.getBooleanOr("working", false);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        if (owner != null)
            tag.store("owner", UUIDUtil.CODEC, owner);
        if (widenedTo != null)
            tag.store("widened_to", UUIDUtil.CODEC, widenedTo);
        tag.store("held", ItemStack.CODEC.listOf(), List.copyOf(held));
        tag.putInt("stillness", stillness);
        tag.putBoolean("working", working);
        super.saveAdditional(tag);
    }
}
