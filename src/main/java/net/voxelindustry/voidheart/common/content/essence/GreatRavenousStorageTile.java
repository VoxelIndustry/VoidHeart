package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.GreatStorageLayout.Part;
import net.voxelindustry.voidheart.common.content.hoard.HoardKey;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.hoard.ReserveVessels;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * One block of a Great Ravenous Storage, holding its share of the cube's essence. The cube's lowest north-west block
 * answers relays for all eight, and only while the cube is whole. Standing whole in a pocket, the cube pours what it holds into the pocket's reserve
 * through that block, leaves the relays and shows the reserve's fill, as a single storage does; broken, it takes its share back into its blocks.
 */
public class GreatRavenousStorageTile extends TileBase implements IEssenceReceiver, ReserveVessels.Vessel
{
    public static final int CAPACITY       = RavenousStorageTile.CAPACITY * 128;
    public static final int SHARE_CAPACITY = CAPACITY / GreatStorageLayout.BLOCKS;

    private EssenceStorage share = new EssenceStorage(EssenceRegistry.EMPTY, SHARE_CAPACITY);
    /**
     * Whether the cube is set to empty itself into the other stores its relays reach, kept by the cube's holder.
     */
    private boolean emptying;
    /**
     * Whether the cube has joined its pocket's reserve, its blocks' shares then only showing the reserve's fill, kept by the cube's holder.
     */
    private boolean vessel;
    /** The reserve the cube joined, or null if none, kept by the cube's holder. */
    @Nullable
    private HoardKey joinedKey;
    /** The covenant its pocket's owner widened the cube to, or null while it is kept for them, kept by the cube's holder. */
    @Nullable
    private UUID widenedTo;

    public GreatRavenousStorageTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.GREAT_RAVENOUS_STORAGE, pos, state);
    }

    /**
     * The eight blocks of the cube this one belongs to, in the order of {@link Part#CORNERS}, or null while it is loose
     * or the cube is not whole.
     */
    public GreatRavenousStorageTile @Nullable [] cube()
    {
        return level == null ? null : cubeAt(level, worldPosition, getBlockState());
    }

    public static GreatRavenousStorageTile @Nullable [] cubeAt(BlockGetter level, BlockPos pos, BlockState state)
    {
        if (!(state.getBlock() instanceof GreatRavenousStorageBlock) || state.getValue(GreatRavenousStorageBlock.PART) == Part.LOOSE)
            return null;
        var origin = GreatRavenousStorageBlock.origin(pos, state.getValue(GreatRavenousStorageBlock.PART));
        var tiles = new GreatRavenousStorageTile[GreatStorageLayout.BLOCKS];
        for (var index = 0; index < tiles.length; index++)
        {
            var part = Part.CORNERS.get(index);
            var member = origin.offset(part.dx(), part.dy(), part.dz());
            // A cube across a chunk border is not whole while half of it is unloaded
            if (level instanceof Level world && !world.isLoaded(member))
                return null;
            var memberState = level.getBlockState(member);
            if (!(memberState.getBlock() instanceof GreatRavenousStorageBlock) || memberState.getValue(GreatRavenousStorageBlock.PART) != part
                    || !(level.getBlockEntity(member) instanceof GreatRavenousStorageTile tile))
                return null;
            tiles[index] = tile;
        }
        return tiles;
    }

    private GreatRavenousStorageTile @Nullable [] heldCube()
    {
        return getBlockState().getValue(GreatRavenousStorageBlock.PART).isHolder() ? cube() : null;
    }

    /**
     * The aspect of a whole cube: that of its blocks, which join attuned to one aspect or none.
     */
    private static EssenceType aspect(GreatRavenousStorageTile[] cube)
    {
        for (var tile : cube)
        {
            if (!tile.share.isUnattuned())
                return tile.share.type();
        }
        return EssenceRegistry.EMPTY;
    }

    static int[] amounts(GreatRavenousStorageTile[] cube)
    {
        var amounts = new int[cube.length];
        for (var index = 0; index < cube.length; index++)
            amounts[index] = cube[index].share.amount();
        return amounts;
    }

    private static int total(GreatRavenousStorageTile[] cube)
    {
        var total = 0;
        for (var tile : cube)
            total += tile.share.amount();
        return total;
    }

    @Override
    public boolean isStore()
    {
        return heldCube() != null;
    }

    /**
     * A cube in the reserve leaves the relays, but for emptying through them.
     */
    @Override
    public boolean linkable()
    {
        return isStore() && (!vessel || emptying);
    }

    @Override
    public boolean empties()
    {
        return emptying && heldCube() != null;
    }

    /**
     * A cube in the reserve draws on it, so it never empties into a store opening onto that reserve.
     */
    @Override
    public Object essencePool()
    {
        return joinedHoard().<Object>map(hoard -> hoard).orElse(this);
    }

    private Optional<PocketHoard.Hoard> joinedHoard()
    {
        return vessel && serverLevel() != null ? ReserveVessels.joinedHoard(serverLevel(), worldPosition, joinedKey) : Optional.empty();
    }

    /**
     * @return whether the whole cube this block belongs to is emptying, for Jade on any of its blocks
     */
    public boolean cubeEmpties()
    {
        var cube = cube();
        if (cube == null)
            return false;
        for (var tile : cube)
        {
            if (tile.empties())
                return true;
        }
        return false;
    }

    /**
     * For a player who sneak-clicked any block of the whole cube: anywhere but a pocket, turns it between storing and emptying. In a pocket it steps
     * from kept to kept and emptying, to widened, to widened and emptying and back to kept, as a single storage does.
     */
    public static void sneakUse(GreatRavenousStorageTile[] cube, ServerPlayer player)
    {
        for (var tile : cube)
        {
            if (tile.getBlockState().getValue(GreatRavenousStorageBlock.PART).isHolder())
                tile.sneakUse(player);
        }
    }

    private void sneakUse(ServerPlayer player)
    {
        var inPocket = serverLevel() != null && ReserveVessels.pocketAt(serverLevel(), worldPosition).isPresent();
        if (inPocket && emptying)
        {
            // Stops emptying before it leaves for the other reserve, so it takes its whole share along
            setEmptying(false);
            var before = widenedTo;
            var next = ReserveVessels.toggle(this, player);
            if (!Objects.equals(next, widenedTo))
            {
                widenedTo = next;
                setChanged();
                showCovenant();
            }
            if (Objects.equals(before, widenedTo))
                player.sendOverlayMessage(Component.translatable("voidheart.ravenous_storage.storing"));
            return;
        }
        setEmptying(!emptying);
        player.sendOverlayMessage(Component.translatable(emptying ? "voidheart.ravenous_storage.emptying" : "voidheart.ravenous_storage.storing"));
    }

    private void setEmptying(boolean emptying)
    {
        this.emptying = emptying;
        setChanged();
        joinedHoard().ifPresent(this::markEmptying);
    }

    private void markEmptying(PocketHoard.Hoard hoard)
    {
        hoard.setVesselEmptying(ReserveVessels.slot(worldPosition, 0), emptying);
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        return emptying ? 0 : storingSpaceFor(type);
    }

    @Override
    public int storingSpaceFor(EssenceType type)
    {
        var cube = heldCube();
        if (cube == null || vessel)
            return 0;
        var aspect = aspect(cube);
        return aspect == EssenceRegistry.EMPTY || aspect == type ? CAPACITY - total(cube) : 0;
    }

    /**
     * An unattuned cube attunes all its blocks to the first aspect it receives.
     */
    @Override
    public int receive(EssenceType type, int amount)
    {
        var cube = heldCube();
        if (cube == null || vessel || type == EssenceRegistry.EMPTY)
            return 0;
        var aspect = aspect(cube);
        if (aspect == EssenceRegistry.EMPTY)
        {
            for (var tile : cube)
                tile.share.attune(type);
        }
        else if (aspect != type)
            return 0;

        var added = GreatStorageShares.fill(amounts(cube), SHARE_CAPACITY, amount);
        var received = 0;
        for (var index = 0; index < cube.length; index++)
            received += cube[index].share.fill(type, added[index]);
        if (received > 0)
            changed(cube, added);
        return received;
    }

    @Override
    public int amountOf(EssenceType type)
    {
        var cube = heldCube();
        if (cube == null)
            return 0;
        // A cube in the reserve gives out of it only what the other storages have no room for, while it empties
        if (vessel)
            return emptying ? joinedHoard().map(hoard -> ReserveVessels.giving(hoard, worldPosition, 1, type)).orElse(0) : 0;
        return aspect(cube) == type ? total(cube) : 0;
    }

    @Override
    public void restore(EssenceType type, int amount)
    {
        if (!vessel)
            receive(type, amount);
        else if (amount > 0)
            joinedHoard().ifPresent(hoard -> hoard.restoreEssence(type, amount));
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        var cube = heldCube();
        if (cube == null)
            return 0;
        if (vessel)
        {
            var giving = amountOf(type);
            return giving <= 0 ? 0 : joinedHoard().map(hoard -> (int) hoard.extractEssence(type, Math.min(amount, giving))).orElse(0);
        }
        if (aspect(cube) != type)
            return 0;

        var taken = GreatStorageShares.drain(amounts(cube), amount);
        var extracted = 0;
        for (var index = 0; index < cube.length; index++)
            extracted += cube[index].share.drain(type, taken[index]);
        if (extracted > 0)
            changed(cube, taken);
        return extracted;
    }

    /**
     * What the whole cube holds, for Jade and the renderer, or this block's share while it is loose.
     */
    public EssenceStorage held()
    {
        var cube = cube();
        if (cube == null)
            return share;
        var held = new EssenceStorage(aspect(cube), CAPACITY);
        held.fill(held.type(), total(cube));
        return held;
    }

    /**
     * Saves and shows the blocks whose share moved, and raises or lowers the pillars of all eight.
     */
    private void changed(GreatRavenousStorageTile[] cube, int[] moved)
    {
        for (var index = 0; index < cube.length; index++)
        {
            if (moved[index] == 0)
                continue;
            cube[index].setChanged();
            if (!level.isClientSide())
                cube[index].sync();
        }
        if (!level.isClientSide())
            setFill(cube, StorageFill.fillOf(total(cube), CAPACITY));
    }

    static void setFill(GreatRavenousStorageTile[] cube, int fill)
    {
        for (var tile : cube)
        {
            // Read from the level, so a block being broken out of the cube is never set back
            var state = tile.level.getBlockState(tile.worldPosition);
            if (state.getBlock() instanceof GreatRavenousStorageBlock && state.getValue(GreatRavenousStorageBlock.FILL) != fill)
                tile.level.setBlock(tile.worldPosition, state.setValue(GreatRavenousStorageBlock.FILL, fill), Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Joins eight loose blocks into a cube: their essence is pooled, spread evenly over their shares, and all are
     * attuned to its aspect, or to none when they hold nothing.
     */
    static void join(GreatRavenousStorageTile[] blocks, EssenceType aspect)
    {
        long total = 0;
        for (var tile : blocks)
            total += tile.share.amount();
        var shares = GreatStorageShares.spread(total, blocks.length);
        for (var index = 0; index < blocks.length; index++)
        {
            var tile = blocks[index];
            tile.share = new EssenceStorage(aspect, SHARE_CAPACITY);
            tile.share.fill(aspect, shares[index]);
            tile.setChanged();
            tile.sync();
        }
    }

    static List<EssenceType> aspects(GreatRavenousStorageTile[] blocks)
    {
        var aspects = new ArrayList<EssenceType>();
        for (var tile : blocks)
            aspects.add(tile.share.type());
        return aspects;
    }

    public EssenceStorage share()
    {
        return share;
    }

    /**
     * Takes back the share an item carried. A share saved with another capacity keeps its essence up to this one.
     */
    public void restoreShare(EssenceStorage source)
    {
        restoreLoaded(source);
        setChanged();
        if (level != null && !level.isClientSide())
            sync();
    }

    @Override
    protected void loadAdditional(ValueInput nbt)
    {
        super.loadAdditional(nbt);

        nbt.read("share", EssenceStorage.CODEC).ifPresent(this::restoreLoaded);
        emptying = nbt.getBooleanOr("emptying", false);
        vessel = nbt.getBooleanOr("vessel", false);
        joinedKey = nbt.read("joined", HoardKey.CODEC).orElse(null);
        widenedTo = nbt.read("widened_to", UUIDUtil.CODEC).orElse(null);
    }

    private void restoreLoaded(EssenceStorage loaded)
    {
        // An aspect no longer registered leaves the share unattuned
        var type = loaded.type() == null ? EssenceRegistry.EMPTY : loaded.type();
        share = new EssenceStorage(type, SHARE_CAPACITY);
        if (type != EssenceRegistry.EMPTY)
            share.fill(type, loaded.amount());
    }

    @Override
    protected void saveAdditional(ValueOutput nbt)
    {
        super.saveAdditional(nbt);

        nbt.store("share", EssenceStorage.CODEC, share);
        if (emptying)
            nbt.putBoolean("emptying", true);
        if (vessel)
            nbt.putBoolean("vessel", true);
        if (vessel && joinedKey != null)
            nbt.store("joined", HoardKey.CODEC, joinedKey);
        if (widenedTo != null)
            nbt.store("widened_to", UUIDUtil.CODEC, widenedTo);
    }

    // As a vessel of its pocket's reserve, through the cube's holder

    @Override
    public void clearRemoved()
    {
        super.clearRemoved();
        if (level instanceof ServerLevel)
            ReserveVessels.track(this);
    }

    @Override
    public @Nullable ServerLevel serverLevel()
    {
        return level instanceof ServerLevel server ? server : null;
    }

    @Override
    public BlockPos vesselPos()
    {
        return worldPosition;
    }

    @Override
    public boolean isVessel()
    {
        return vessel;
    }

    @Override
    public @Nullable HoardKey joinedTo()
    {
        return vessel ? joinedKey : null;
    }

    /**
     * The cube's, kept by its holder, so each of its blocks shows the sigil.
     */
    @Override
    public @Nullable UUID widenedTo()
    {
        var part = getBlockState().getValue(GreatRavenousStorageBlock.PART);
        if (part == Part.LOOSE || part.isHolder() || level == null)
            return widenedTo;
        return level.getBlockEntity(GreatRavenousStorageBlock.origin(worldPosition, part)) instanceof GreatRavenousStorageTile holder ? holder.widenedTo : null;
    }

    /**
     * Shows the covenant's sigil on the whole cube while it is widened to one.
     */
    private void showCovenant()
    {
        var cube = heldCube();
        if (cube == null)
            return;
        for (var tile : cube)
            net.voxelindustry.voidheart.common.content.hoard.CovenantLook.show(level, tile.worldPosition, widenedTo != null, false);
    }

    /**
     * Only the holder of a whole cube joins, pouring in all eight blocks' essence as one slot.
     */
    @Override
    public void refreshVessel(ServerLevel level, PocketHoard.Hoard hoard)
    {
        var cube = heldCube();
        if (cube == null)
            return;
        var id = ReserveVessels.slot(worldPosition, 0);
        if (!vessel || !hoard.reserve().slots().containsKey(id))
        {
            hoard.addVessel(id, aspect(cube), CAPACITY, vessel ? 0 : total(cube));
            vessel = true;
            joinedKey = hoard.key();
            setChanged();
        }
        markEmptying(hoard);
        var shown = hoard.reserve().shown(id);
        var type = shown.aspect() == null ? EssenceRegistry.EMPTY : shown.aspect();
        var amount = Math.min(CAPACITY, shown.amount());
        if (type != aspect(cube) || amount != total(cube))
            spreadOver(cube, type, amount);
    }

    @Override
    public void leaveReserve()
    {
        var cube = heldCube();
        if (cube != null)
            leaveInto(cube);
    }

    /**
     * Leaves the reserve, spreading the share the cube takes over its blocks, those listed standing in for any already gone.
     */
    private void leaveInto(GreatRavenousStorageTile[] cube)
    {
        if (!vessel || !(level instanceof ServerLevel server))
            return;
        vessel = false;
        var share = ReserveVessels.joinedHoard(server, worldPosition, joinedKey).map(hoard -> hoard.removeVessel(ReserveVessels.slot(worldPosition, 0)));
        joinedKey = null;
        setChanged();
        var type = share.map(taken -> taken.aspect()).orElse(null);
        var amount = share.map(taken -> taken.amount()).orElse(0L);
        spreadOver(cube, type == null ? EssenceRegistry.EMPTY : type, type == null ? 0 : Math.min(CAPACITY, amount));
    }

    /**
     * Sets every block's share to an even part of an amount, and shows it.
     */
    private static void spreadOver(GreatRavenousStorageTile[] cube, EssenceType type, long amount)
    {
        var shares = GreatStorageShares.spread(amount, cube.length);
        for (var index = 0; index < cube.length; index++)
        {
            var tile = cube[index];
            tile.share = new EssenceStorage(type, SHARE_CAPACITY);
            if (type != EssenceRegistry.EMPTY && shares[index] > 0)
                tile.share.fill(type, shares[index]);
            tile.setChanged();
            if (!tile.isRemoved())
                tile.sync();
        }
        if (cube[0].level != null && !cube[0].level.isClientSide())
            setFill(cube, StorageFill.fillOf(Math.toIntExact(amount), CAPACITY));
    }

    @Override
    public void showHeld()
    {
        var cube = heldCube();
        if (cube != null && !level.isClientSide())
        {
            for (var tile : cube)
                tile.sync();
            setFill(cube, StorageFill.fillOf(total(cube), CAPACITY));
        }
    }

    /**
     * A block taken out of a cube in the reserve first has the cube leave it, so the block carries its part of the cube's share away and the other
     * seven keep theirs. The removed block no longer stands, so the cube is gathered by hand, this block in its place.
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level instanceof ServerLevel server && state.getBlock() instanceof GreatRavenousStorageBlock
                && state.getValue(GreatRavenousStorageBlock.PART) != Part.LOOSE)
        {
            var origin = GreatRavenousStorageBlock.origin(pos, state.getValue(GreatRavenousStorageBlock.PART));
            var holder = origin.equals(pos) ? this : server.getBlockEntity(origin) instanceof GreatRavenousStorageTile tile ? tile : null;
            if (holder != null && holder.vessel)
            {
                var cube = new GreatRavenousStorageTile[GreatStorageLayout.BLOCKS];
                var whole = true;
                for (var index = 0; index < cube.length; index++)
                {
                    var part = Part.CORNERS.get(index);
                    var member = origin.offset(part.dx(), part.dy(), part.dz());
                    cube[index] = member.equals(pos) ? this : server.getBlockEntity(member) instanceof GreatRavenousStorageTile tile ? tile : null;
                    whole &= cube[index] != null;
                }
                if (whole)
                    holder.leaveInto(cube);
            }
            if (holder != null)
            {
                // The cube is gone, so what was set on it goes too
                holder.emptying = false;
                holder.widenedTo = null;
                holder.setChanged();
            }
        }
        super.preRemoveSideEffects(pos, state);
    }
}
