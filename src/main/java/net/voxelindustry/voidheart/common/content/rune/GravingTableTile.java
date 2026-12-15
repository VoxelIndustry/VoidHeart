package net.voxelindustry.voidheart.common.content.rune;

import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.essence.MultiEssenceStorage;
import net.voxelindustry.voidheart.common.content.hoard.HoardReach;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * Holds the essence element glyphs are paid in, one small tank for each of the six, filled by Ravenous Relays like any machine. Nothing is drawn back out.
 * <p>
 * It also keeps the slate or staff laid on it, saved and synced so it is drawn above the table for anyone to see, and dropped only when the table breaks.
 * <p>
 * Like a Fold, it is bound to the hoard of whoever placed it: when they grave at it, what their inventory and its tanks lack is drawn from their hoard and
 * their pocket's essence reserve.
 */
public class GravingTableTile extends TileBase implements IEssenceReceiver
{
    private @Nullable UUID owner;
    /** Which way the slate's top edge points, away from whoever placed the table, so they read it upright. */
    private Direction facing = Direction.NORTH;
    private MultiEssenceStorage tanks = new MultiEssenceStorage(RuneBalance.TABLE_TANK, aspects());
    private final SimpleContainer work = new SimpleContainer(1)
    {
        @Override
        public void setChanged()
        {
            super.setChanged();
            laidChanged();
        }
    };

    public GravingTableTile(BlockPos pos, BlockState state)
    {
        super(RuneContent.GRAVING_TABLE_TILE, pos, state);
    }

    public void setOwner(UUID owner)
    {
        this.owner = owner;
        setChanged();
        sync();
    }

    public void setFacing(Direction facing)
    {
        this.facing = facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        setChanged();
        sync();
    }

    public Direction getFacing()
    {
        return facing;
    }

    public @Nullable UUID getOwner()
    {
        return owner;
    }

    /**
     * The hoard a player graving here may draw on: the owner's own, on the server, where hoards can be reached and the owner has a pocket. Null for anyone
     * else, so a shared table never spends one player's hoard on another's runes.
     */
    public PocketHoard.@Nullable Hoard hoardFor(Player player)
    {
        if (owner == null || !owner.equals(player.getUUID()) || !(level instanceof ServerLevel serverLevel) || HoardReach.forbidden(serverLevel))
            return null;
        if (!VoidPocketState.getVoidPocketState(serverLevel).hasPocket(owner))
            return null;
        return PocketHoard.get(serverLevel.getServer()).of(owner);
    }

    private void laidChanged()
    {
        setChanged();
        if (level != null && !level.isClientSide())
            sync();
    }

    /**
     * What lies on the table, the slot its grid edits.
     */
    public SimpleContainer work()
    {
        return work;
    }

    public ItemStack laid()
    {
        return work.getItem(0);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null)
            Containers.dropContents(level, pos, work);
        super.preRemoveSideEffects(pos, state);
    }

    /**
     * The essence an element's charge is paid in. Hunger is charged with Suffering, the ley element it doubles.
     */
    public static @Nullable EssenceType essenceOf(Glyph element)
    {
        return switch (element.kind())
        {
            case FIERY -> EssenceRegistry.FIERY;
            case STILLNESS -> EssenceRegistry.STILLNESS;
            case SUFFERING, HUNGER -> EssenceRegistry.SUFFERING;
            case CONTRAVOID -> EssenceRegistry.CONTRAVOID;
            case VOID -> EssenceRegistry.VOID;
            case OFFERING -> EssenceRegistry.OFFERING;
            case null -> element.element().essence();
            default -> null;
        };
    }

    /**
     * Whether ley carries this element, so a face rune laid on it refills from the ley under it. Void and Offering never run in ley.
     */
    public static boolean drawsLey(Glyph element)
    {
        return switch (element.kind())
        {
            case FIERY, STILLNESS, SUFFERING, HUNGER, CONTRAVOID -> true;
            case null -> element.element().drawsLey();
            default -> false;
        };
    }

    /** The essences elements are paid in, an addon's included, each of which it keeps a tank of. */
    private static java.util.@Nullable Set<EssenceType> essences;

    private static java.util.Set<EssenceType> essences()
    {
        if (GravingTableTile.essences != null)
            return GravingTableTile.essences;
        var essences = new java.util.HashSet<EssenceType>();
        for (var element : Glyph.of(GlyphRole.ELEMENT))
        {
            var essence = essenceOf(element);
            if (essence != null)
                essences.add(essence);
        }
        // Elements are all registered before the first table is made
        GravingTableTile.essences = java.util.Set.copyOf(essences);
        return GravingTableTile.essences;
    }

    private static int aspects()
    {
        return essences().size();
    }

    private static boolean taken(EssenceType type)
    {
        return essences().contains(type);
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        return taken(type) ? tanks.spaceFor(type) : 0;
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        if (amount <= 0 || !taken(type))
            return 0;
        int received = tanks.fill(type, amount);
        if (received > 0)
            setChanged();
        return received;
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

    public int held(EssenceType type)
    {
        return tanks.amountOf(type);
    }

    /**
     * @return whether it held this much and spent it
     */
    public boolean spend(EssenceType type, int amount)
    {
        if (amount <= 0)
            return true;
        if (tanks.amountOf(type) < amount)
            return false;
        tanks.drain(type, amount);
        setChanged();
        return true;
    }

    /** Fresh tanks holding what was read, keeping only the essences this block takes. */
    private static MultiEssenceStorage restored(@Nullable MultiEssenceStorage read)
    {
        var fresh = new MultiEssenceStorage(RuneBalance.TABLE_TANK, aspects());
        if (read != null)
            for (var type : read.types())
                if (type != null && taken(type))
                    fresh.fill(type, read.amountOf(type));
        return fresh;
    }

    /** Placed from an item that was broken full, it takes its essence back. */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components)
    {
        super.applyImplicitComponents(components);
        var read = components.get(VoidHeartDataComponents.MULTI_ESSENCE_STORAGE);
        if (read != null)
            tanks = restored(read);
    }

    /** Its essence goes onto the item it drops, which the loot table copies; empty tanks leave a plain item that stacks. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components)
    {
        super.collectImplicitComponents(components);
        if (!tanks.isEmpty())
            components.set(VoidHeartDataComponents.MULTI_ESSENCE_STORAGE, tanks.copy());
    }

    @Override
    public void removeComponentsFromTag(ValueOutput output)
    {
        super.removeComponentsFromTag(output);
        output.discard("tanks");
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        tanks = restored(tag.read("tanks", MultiEssenceStorage.CODEC).orElse(null));
        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        facing = tag.read("facing", Direction.CODEC).filter(direction -> direction.getAxis().isHorizontal()).orElse(Direction.NORTH);
        // Set straight into the list, so reading it doesn't sync it back
        work.getItems().set(0, tag.read("work", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        tag.store("tanks", MultiEssenceStorage.CODEC, tanks);
        if (owner != null)
            tag.store("owner", UUIDUtil.CODEC, owner);
        tag.store("facing", Direction.CODEC, facing);
        tag.store("work", ItemStack.OPTIONAL_CODEC, laid());
    }
}
