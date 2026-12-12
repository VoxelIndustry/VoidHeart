package net.voxelindustry.voidheart.common.energy.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.allicium.AlliciumContent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceStorage;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.energy.fissure.VoidFissureTile;
import org.jspecify.annotations.Nullable;

/**
 * One of a reactor's two intakes, which relays link to like any receiver. It holds one kind at a time: Contravoid, or one essence the reactor cancels
 * it against. Across the core, the other intake must hold the other side, so an empty intake takes only what its partner lacks.
 * <p>
 * It gives nothing back to the relays, so a Shatter Forge never draws its fuel away. Clients never need its contents, so it doesn't sync them.
 * <p>
 * In place of an essence, the intake across from the Contravoid may be fed allicium shards, by hand, through its screen or by a hopper. Each shard is
 * worth {@link ReactorBalance#SHARD_PAIRS} pairs, drawn into the burn one at a time, and while it holds them it takes no essence.
 * <p>
 * Once a failed reactor's wound stands where the core was, what the relays bring goes on into the wound instead, so it can be paid shut without
 * breaking the shell. The wound takes only Contravoid.
 */
public class ReactorIntakeTile extends TileBase implements IEssenceReceiver, WorldlyContainer
{
    private static final int[] SLOTS = { 0 };

    private EssenceStorage tank = new EssenceStorage(EssenceRegistry.EMPTY, ReactorBalance.INTAKE_TANK);
    private ItemStack shards = ItemStack.EMPTY;
    /** Pairs left of the shard drawn into the burn. */
    private int shardPairs;

    public ReactorIntakeTile(BlockPos pos, BlockState state)
    {
        super(ContravoidReactorContent.REACTOR_INTAKE_TILE, pos, state);
    }

    public static boolean isContravoid(EssenceType type)
    {
        return type == EssenceRegistry.CONTRAVOID;
    }

    @Nullable
    public static ReactorEssence essenceOf(EssenceType type)
    {
        if (type == EssenceRegistry.STILLNESS)
            return ReactorEssence.STILLNESS;
        if (type == EssenceRegistry.FIERY)
            return ReactorEssence.FIERY;
        if (type == EssenceRegistry.SUFFERING)
            return ReactorEssence.SUFFERING;
        return null;
    }

    public static EssenceType typeOf(ReactorEssence essence)
    {
        return switch (essence)
        {
            case STILLNESS -> EssenceRegistry.STILLNESS;
            case FIERY -> EssenceRegistry.FIERY;
            case SUFFERING -> EssenceRegistry.SUFFERING;
            case ALLICIUM -> EssenceRegistry.EMPTY;
        };
    }

    /**
     * What it holds, or EMPTY once it runs dry.
     */
    public EssenceType held()
    {
        return tank.amount() > 0 ? tank.type() : EssenceRegistry.EMPTY;
    }

    public int amount()
    {
        return tank.amount();
    }

    public boolean holdsContravoid()
    {
        return tank.amount() > 0 && isContravoid(tank.type());
    }

    public boolean holdsEssence()
    {
        return tank.amount() > 0 && essenceOf(tank.type()) != null || holdsAllicium();
    }

    public boolean holdsAllicium()
    {
        return !shards.isEmpty() || shardPairs > 0;
    }

    /**
     * What it burns against Contravoid, or null when it holds none.
     */
    @Nullable
    public ReactorEssence burnable()
    {
        if (holdsAllicium())
            return ReactorEssence.ALLICIUM;
        return tank.amount() > 0 ? essenceOf(tank.type()) : null;
    }

    /**
     * Fuel it holds in pairs: its Contravoid or essence, or every pair its allicium is worth.
     */
    public int fuel()
    {
        if (holdsAllicium())
            return (int) Math.min(Integer.MAX_VALUE, shardPairs + (long) shards.getCount() * ReactorBalance.SHARD_PAIRS);
        return tank.amount();
    }

    public int shardCount()
    {
        return shards.getCount();
    }

    public int shardPairs()
    {
        return shardPairs;
    }

    /**
     * Whether it would take allicium now: holding no Contravoid or essence, with no wound behind it, its partner holding neither essence nor
     * allicium, and its reactor not running on an essence, which only turns to a fusion by being lit again and paying its kindling.
     */
    public boolean takesAllicium()
    {
        if (tank.amount() > 0 || woundBeside() != null)
            return false;
        var partner = partner();
        if (partner != null && partner.holdsEssence())
            return false;
        var core = level == null ? null : ContravoidReactorTile.coreAround(level, worldPosition);
        return core == null || !core.phase().isRunning() || core.burning() == ReactorEssence.ALLICIUM;
    }

    /**
     * The intake across the core from this one, when a core stands between them.
     */
    @Nullable
    public ReactorIntakeTile partner()
    {
        if (level == null)
            return null;
        for (var direction : Direction.Plane.HORIZONTAL)
        {
            if (!level.getBlockState(worldPosition.relative(direction)).is(ContravoidReactorContent.CONTRAVOID_REACTOR_CORE))
                continue;
            if (level.getBlockEntity(worldPosition.relative(direction, 2)) instanceof ReactorIntakeTile other)
                return other;
        }
        return null;
    }

    /**
     * The wound beside it, where a failed reactor's core stood.
     */
    @Nullable
    public VoidFissureTile woundBeside()
    {
        if (level == null)
            return null;
        for (var direction : Direction.Plane.HORIZONTAL)
        {
            if (level.getBlockEntity(worldPosition.relative(direction)) instanceof VoidFissureTile wound && wound.isWound())
                return wound;
        }
        return null;
    }

    private boolean accepts(EssenceType type)
    {
        var contravoid = isContravoid(type);
        if (!contravoid && essenceOf(type) == null || holdsAllicium())
            return false;
        if (tank.amount() > 0)
            return tank.type() == type;

        var partner = partner();
        if (partner == null)
            return true;
        return contravoid ? !partner.holdsContravoid() : !partner.holdsEssence();
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        var wound = woundBeside();
        if (wound != null)
            return wound.spaceFor(type);
        return accepts(type) ? tank.maximumAmount() - tank.amount() : 0;
    }

    /**
     * Fed straight like any machine while the reactor stands, but a wound behind it is closed only through a relay, as a fissure is.
     */
    @Override
    public boolean directlyFed()
    {
        var wound = woundBeside();
        return wound == null || wound.directlyFed();
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        var wound = woundBeside();
        if (wound != null)
            return wound.receive(type, amount);
        if (amount <= 0 || !accepts(type))
            return 0;
        if (tank.amount() == 0 && tank.type() != type)
            tank.type(type);
        var received = tank.fill(type, amount);
        if (received > 0)
            setChanged();
        return received;
    }

    /**
     * None of it can be drawn back out.
     */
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

    /**
     * Takes fuel for the reactor's burn.
     */
    int burn(int amount)
    {
        if (amount <= 0)
            return 0;
        if (holdsAllicium())
            return burnAllicium(amount);
        if (tank.amount() == 0)
            return 0;
        var drained = tank.drain(tank.type(), amount);
        if (tank.amount() == 0)
            tank.type(EssenceRegistry.EMPTY);
        setChanged();
        return drained;
    }

    /**
     * Draws a shard into the burn whenever the one burning is spent.
     */
    private int burnAllicium(int amount)
    {
        var burned = 0;
        while (burned < amount)
        {
            if (shardPairs == 0)
            {
                if (shards.isEmpty())
                    break;
                shards.shrink(1);
                if (shards.isEmpty())
                    shards = ItemStack.EMPTY;
                shardPairs = ReactorBalance.SHARD_PAIRS;
            }
            var taken = Math.min(shardPairs, amount - burned);
            shardPairs -= taken;
            burned += taken;
        }
        setChanged();
        return burned;
    }

    /**
     * Takes Contravoid straight from the tank, as a fusion's kindling.
     */
    int burnContravoid(int amount)
    {
        return holdsContravoid() ? burn(amount) : 0;
    }

    /**
     * A failed reactor takes the fuel inside with it, allicium too.
     */
    void loseFuel()
    {
        tank.type(EssenceRegistry.EMPTY);
        shards = ItemStack.EMPTY;
        shardPairs = 0;
        setChanged();
    }

    /**
     * Shards still whole come out when it is broken; the one drawn into the burn is lost.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null && !level.isClientSide() && !shards.isEmpty())
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), shards.copy());
        shards = ItemStack.EMPTY;
        super.preRemoveSideEffects(pos, state);
    }

    //
    // Allicium, as a container of one slot for hoppers and its screen
    //

    @Override
    public int[] getSlotsForFace(Direction side)
    {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack)
    {
        return stack.is(AlliciumContent.ALLICIUM_SHARD) && (holdsAllicium() || takesAllicium());
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side)
    {
        return canPlaceItem(slot, stack);
    }

    /**
     * Hoppers never take it back out; a hand may, through the screen.
     */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side)
    {
        return false;
    }

    @Override
    public int getContainerSize()
    {
        return 1;
    }

    @Override
    public int getMaxStackSize()
    {
        return ReactorBalance.INTAKE_SHARDS;
    }

    @Override
    public boolean isEmpty()
    {
        return shards.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot)
    {
        return slot == 0 ? shards : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount)
    {
        if (slot != 0 || shards.isEmpty() || amount <= 0)
            return ItemStack.EMPTY;
        var taken = shards.split(amount);
        if (shards.isEmpty())
            shards = ItemStack.EMPTY;
        setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot)
    {
        if (slot != 0)
            return ItemStack.EMPTY;
        var taken = shards;
        shards = ItemStack.EMPTY;
        return taken;
    }

    @Override
    public void setItem(int slot, ItemStack stack)
    {
        if (slot != 0)
            return;
        shards = stack.isEmpty() ? ItemStack.EMPTY : stack;
        if (shards.getCount() > getMaxStackSize())
            shards.setCount(getMaxStackSize());
        setChanged();
    }

    /**
     * Puts shards from a hand in, as many as fit.
     *
     * @return how many went in
     */
    public int insertShards(ItemStack stack)
    {
        if (!canPlaceItem(0, stack))
            return 0;
        var moved = Math.min(getMaxStackSize() - shards.getCount(), stack.getCount());
        if (moved <= 0)
            return 0;
        if (shards.isEmpty())
            shards = stack.copyWithCount(moved);
        else
            shards.grow(moved);
        stack.shrink(moved);
        setChanged();
        return moved;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return net.minecraft.world.Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent()
    {
        shards = ItemStack.EMPTY;
        setChanged();
    }

    public EssenceStorage tank()
    {
        return tank;
    }

    /**
     * Restores what a broken intake carried.
     */
    public void restore(EssenceStorage carried)
    {
        tank = new EssenceStorage(EssenceRegistry.EMPTY, ReactorBalance.INTAKE_TANK);
        var type = carried.type();
        if (carried.amount() > 0 && (isContravoid(type) || essenceOf(type) != null))
        {
            tank.type(type);
            tank.fill(type, carried.amount());
        }
        setChanged();
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        tank = tag.read("tank", EssenceStorage.CODEC)
                .filter(read -> read.amount() > 0 && (isContravoid(read.type()) || essenceOf(read.type()) != null))
                .map(read ->
                {
                    var fresh = new EssenceStorage(read.type(), ReactorBalance.INTAKE_TANK);
                    fresh.fill(read.type(), read.amount());
                    return fresh;
                })
                .orElseGet(() -> new EssenceStorage(EssenceRegistry.EMPTY, ReactorBalance.INTAKE_TANK));
        shards = tag.read("shards", ItemStack.CODEC).filter(stack -> stack.is(AlliciumContent.ALLICIUM_SHARD)).orElse(ItemStack.EMPTY);
        if (shards.getCount() > ReactorBalance.INTAKE_SHARDS)
            shards.setCount(ReactorBalance.INTAKE_SHARDS);
        shardPairs = Math.clamp(tag.getIntOr("shardPairs", 0), 0, ReactorBalance.SHARD_PAIRS);
        // Both held at once can't be told apart from a bad save: the allicium is kept, since it can't be had again
        if (holdsAllicium() && tank.amount() > 0)
            tank = new EssenceStorage(EssenceRegistry.EMPTY, ReactorBalance.INTAKE_TANK);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        if (tank.amount() > 0)
            tag.store("tank", EssenceStorage.CODEC, tank);
        if (!shards.isEmpty())
            tag.store("shards", ItemStack.CODEC, shards);
        if (shardPairs > 0)
            tag.putInt("shardPairs", shardPairs);
    }
}
