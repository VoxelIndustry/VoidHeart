package net.voxelindustry.voidheart.common.content.conquest.factory;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylight;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylit;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.IntStream;

/**
 * A station a drum's line goes through, and what it is supplied with: essence, what it uses up, and what is given to it for good, such as the reagents hung on a
 * rack for moulds. Hoppers and relays bring it only what the scores on its line ask for, and breaking it gives its items back.
 */
public class StationTile extends TileBase implements WorldlyContainer, IEssenceReceiver, Supplied
{
    private static final Codec<Map<EssenceType, Integer>> ESSENCE = Codec.unboundedMap(EssenceRegistry.ASPECT_CODEC, Codec.INT);
    private static final float REACH       = 8;
    /** How many bodies' worth an Officiant keeps a station in. */
    protected static final int LAID_BODIES = 3;

    protected final NonNullList<ItemStack>    items;
    private final   Map<EssenceType, Integer> essence = new HashMap<>();
    /** The drum whose line it stands on, found by that drum as it walks its rail, and what its line makes. */
    private @Nullable ScoreDrumTile drum;
    private List<AbominationDesign> designs = List.of();

    public StationTile(BlockEntityType<?> type, BlockPos pos, BlockState state)
    {
        super(type, pos, state);
        items = NonNullList.withSize(StationStock.slots(station()), ItemStack.EMPTY);
    }

    public Station station()
    {
        return getBlockState().getBlock() instanceof StationBlock block ? block.station() : Station.ARMS;
    }

    // On its line -----------------------------------------------------------------------------------------------------

    void joinLine(ScoreDrumTile drum, List<AbominationDesign> designs)
    {
        this.drum = drum;
        this.designs = designs;
    }

    public @Nullable ScoreDrumTile drum()
    {
        return drum == null || drum.isRemoved() || drum.path().stopAtFoot(worldPosition) == null ? null : drum;
    }

    /** Every design its line has scores for or bodies of, none while it stands on no line. */
    public List<AbominationDesign> designs()
    {
        return drum() == null ? List.of() : designs;
    }

    /** What hangs in it. */
    public @Nullable HungBody hung()
    {
        var on = drum();
        var stop = on == null ? null : on.path().stopAtFoot(worldPosition);
        return stop == null ? null : on.run().at(on.path().cells().get(stop.cell()));
    }

    // Working ---------------------------------------------------------------------------------------------------------

    /** What it lacks for the next beat of its work on a body, or null for nothing. */
    public @Nullable Lack lack(ServerLevel level, HungBody body, Direction way)
    {
        var design = body.design();
        var stuff = StationStock.stuff(station(), design);
        if (body.worked() == 0 && stuff != null && countItem(stuff) < StationStock.stuffFor(station(), design))
            return Lack.STUFF;
        var type = StationStock.essence(station(), design);
        return type != null && held(type) < share(body) ? Lack.ESSENCE : null;
    }

    /** Pays for the next beat of its work on a body, which it has been found to lack nothing for. */
    void pay(HungBody body)
    {
        var design = body.design();
        var stuff = StationStock.stuff(station(), design);
        if (body.worked() == 0 && stuff != null)
            ContainerHelper.clearOrCountMatchingItems(this, stack -> stack.is(stuff), StationStock.stuffFor(station(), design), false);
        var type = StationStock.essence(station(), design);
        if (type != null)
            essence.merge(type, -share(body), Integer::sum);
        setChanged();
    }

    private int share(HungBody body)
    {
        return LineBalance.share(LineBalance.essence(station(), body.design().size()), station().beats(), body.worked());
    }

    // Moulds and cultures ---------------------------------------------------------------------------------------------

    /** What hangs on its rack, place by place, empty ones included. */
    public List<ItemStack> moulds()
    {
        return station() == Station.ARMS ? List.copyOf(items) : List.of();
    }

    /** Where the mould of one of a design's parts hangs on its rack, or -1. */
    public int mouldOf(AbominationDesign design, AbominationPart part)
    {
        return StationStock.mouldOf(moulds(), design, part);
    }

    boolean cultured(AbominationDesign design)
    {
        var culture = StationStock.culture(design.blood());
        return culture == null || countItem(culture) > 0;
    }

    private int slotFor(ItemStack stack)
    {
        for (int slot = 0; slot < items.size(); slot++)
            if (roomIn(slot, stack) > 0)
                return slot;
        return -1;
    }

    private int roomIn(int slot, ItemStack stack)
    {
        var there = items.get(slot);
        if (!StationStock.mayLie(station(), items, slot, stack) || !there.isEmpty() && !ItemStack.isSameItemSameComponents(there, stack))
            return 0;
        return (StationStock.keepsOne(station(), slot) ? 1 : Math.min(LineBalance.STACK, stack.getMaxStackSize())) - there.getCount();
    }

    public boolean takes(ItemStack stack)
    {
        return !stack.isEmpty() && slotFor(stack) >= 0;
    }

    /** Lays as much of a stack in it as there is room for in one place. */
    @Override
    public void give(ItemStack stack, @Nullable Player giver)
    {
        int slot = slotFor(stack);
        if (slot < 0)
            return;
        int given = Math.min(stack.getCount(), roomIn(slot, stack));
        var laid = stack.copyWithCount(items.get(slot).getCount() + given);
        if (giver == null || !giver.hasInfiniteMaterials())
            stack.shrink(given);
        setItem(slot, laid);
    }

    @Override
    public boolean lacks(ItemStack stack)
    {
        if (!asksFor(stack) || slotFor(stack) < 0)
            return false;
        int most = designs().stream().filter(design -> stack.is(StationStock.stuff(station(), design)))
                .mapToInt(design -> StationStock.stuffFor(station(), design)).max().orElse(0);
        return StationStock.keepsOne(station(), slotFor(stack)) || countItem(stack.getItem()) < most * LAID_BODIES;
    }

    @Override
    public boolean asks()
    {
        return !designs().isEmpty();
    }

    protected boolean asksFor(ItemStack stack)
    {
        return designs().stream().anyMatch(design -> StationStock.asks(station(), design, stack));
    }

    // Container -------------------------------------------------------------------------------------------------------

    @Override
    public int getContainerSize()
    {
        return items.size();
    }

    @Override
    public boolean isEmpty()
    {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot)
    {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount)
    {
        var taken = ContainerHelper.removeItem(items, slot, amount);
        if (!taken.isEmpty())
            changed();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot)
    {
        var taken = ContainerHelper.takeItem(items, slot);
        changed();
        return taken;
    }

    @Override
    public void setItem(int slot, ItemStack stack)
    {
        items.set(slot, stack);
        changed();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack)
    {
        return roomIn(slot, stack) > 0;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return Container.stillValidBlockEntity(this, player, REACH);
    }

    @Override
    public void clearContent()
    {
        items.replaceAll(stack -> ItemStack.EMPTY);
        changed();
    }

    /** A drum's scores are laid in it by hand alone. */
    @Override
    public int[] getSlotsForFace(Direction side)
    {
        return IntStream.range(0, station() == Station.DRUM ? 0 : items.size()).toArray();
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side)
    {
        return canPlaceItem(slot, stack) && asksFor(stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side)
    {
        return false;
    }

    // Essence ---------------------------------------------------------------------------------------------------------

    public int held(EssenceType type)
    {
        return essence.getOrDefault(type, 0);
    }

    /** All the essence it holds, by kind. */
    public Map<EssenceType, Integer> essence()
    {
        return Map.copyOf(essence);
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        return designs().stream().anyMatch(design -> type.equals(StationStock.essence(station(), design))) ? Math.max(0, LineBalance.TANK - held(type)) : 0;
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int taken = Math.min(amount, spaceFor(type));
        if (taken <= 0)
            return 0;
        essence.merge(type, taken, Integer::sum);
        setChanged();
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

    // Kept ------------------------------------------------------------------------------------------------------------

    protected void changed()
    {
        setChanged();
        if (level != null && !level.isClientSide())
            sync();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        super.preRemoveSideEffects(pos, state);
        if (level == null || level.isClientSide())
            return;
        Containers.dropContents(level, pos, items);
        items.replaceAll(stack -> ItemStack.EMPTY);
        if (this instanceof Daylit lit)
            Daylight.giveBack(level, pos, lit.daylight());
        if (state.getBlock() instanceof StationBlock block)
            block.takeUp(level, pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.store("essence", ESSENCE, essence);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        items.replaceAll(stack -> ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items);
        essence.clear();
        tag.read("essence", ESSENCE).ifPresent(held -> held.entrySet().stream().filter(kind -> Objects.requireNonNullElse(kind.getValue(), 0) > 0)
                .forEach(kind -> essence.put(kind.getKey(), kind.getValue())));
    }
}
