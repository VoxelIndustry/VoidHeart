package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.hoard.HoardKey;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.hoard.ReserveVessels;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * Six aspects, each slot showing on its own face of the matrix, its column reaching out as it fills. Standing in a pocket, each slot pours into the
 * pocket's reserve and shows its fill, as a single storage does.
 */
public class RavenousStorageMatrixTile extends TileBase implements IEssenceReceiver, ReserveVessels.Vessel
{
    public static final int CAPACITY = 32_000;

    private MultiEssenceStorage storage = new MultiEssenceStorage(CAPACITY, 6);
    private boolean vessel;
    /** The reserve it joined, or null if none, or its pocket owner's if it joined before covenants were kept. */
    @Nullable
    private HoardKey joinedKey;
    /** The covenant its pocket's owner widened it to, or null while it is kept for them. */
    @Nullable
    private UUID widenedTo;
    /**
     * Whether it is set to empty itself into the other stores its relays reach, or in a pocket what the reserve has no room for without it.
     */
    private boolean emptying;

    public RavenousStorageMatrixTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.RAVENOUS_STORAGE_MATRIX, pos, state);
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        return emptying ? 0 : storingSpaceFor(type);
    }

    @Override
    public int storingSpaceFor(EssenceType type)
    {
        return vessel ? 0 : storage.spaceFor(type);
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        if (vessel)
            return 0;
        var received = storage.fill(type, amount);
        if (received > 0)
            changed();
        return received;
    }

    /**
     * A vessel emptying gives out of the reserve only what the other slots have no room for.
     */
    @Override
    public int amountOf(EssenceType type)
    {
        if (vessel)
            return emptying ? joinedHoard().map(hoard -> ReserveVessels.giving(hoard, worldPosition, storage.storageCount(), type)).orElse(0) : 0;
        return storage.amountOf(type);
    }

    /**
     * A vessel leaves the relays, but for emptying through them.
     */
    @Override
    public boolean linkable()
    {
        return !vessel || emptying;
    }

    @Override
    public boolean isStore()
    {
        return true;
    }

    @Override
    public boolean empties()
    {
        return emptying;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        if (vessel)
        {
            var giving = amountOf(type);
            return giving <= 0 ? 0 : joinedHoard().map(hoard -> (int) hoard.extractEssence(type, Math.min(amount, giving))).orElse(0);
        }
        var extracted = storage.drain(type, amount);
        if (extracted > 0)
            changed();
        return extracted;
    }

    @Override
    public void restore(EssenceType type, int amount)
    {
        if (!vessel)
            receive(type, amount);
        else if (amount > 0)
            joinedHoard().ifPresent(hoard -> hoard.restoreEssence(type, amount));
    }

    /**
     * A vessel draws on its reserve, so it never empties into a store opening onto that reserve.
     */
    @Override
    public Object essencePool()
    {
        return joinedHoard().<Object>map(hoard -> hoard).orElse(this);
    }

    private java.util.Optional<PocketHoard.Hoard> joinedHoard()
    {
        return vessel && serverLevel() != null ? ReserveVessels.joinedHoard(serverLevel(), worldPosition, joinedKey) : java.util.Optional.empty();
    }

    @Override
    protected void loadAdditional(ValueInput nbt)
    {
        super.loadAdditional(nbt);

        storage = nbt.read("storage", MultiEssenceStorage.CODEC).orElse(storage);
        vessel = nbt.getBooleanOr("vessel", false);
        joinedKey = nbt.read("joined", HoardKey.CODEC).orElse(null);
        widenedTo = nbt.read("widened_to", UUIDUtil.CODEC).orElse(null);
        emptying = nbt.getBooleanOr("emptying", false);
    }

    @Override
    protected void saveAdditional(ValueOutput nbt)
    {
        super.saveAdditional(nbt);

        nbt.store("storage", MultiEssenceStorage.CODEC, storage);
        if (vessel)
            nbt.putBoolean("vessel", true);
        if (vessel && joinedKey != null)
            nbt.store("joined", HoardKey.CODEC, joinedKey);
        if (widenedTo != null)
            nbt.store("widened_to", UUIDUtil.CODEC, widenedTo);
        if (emptying)
            nbt.putBoolean("emptying", true);
    }

    // As a vessel of its pocket's reserve

    @Override
    public void clearRemoved()
    {
        super.clearRemoved();
        if (level instanceof ServerLevel)
            ReserveVessels.track(this);
    }

    @Override
    public ServerLevel serverLevel()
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

    @Override
    public @Nullable UUID widenedTo()
    {
        return widenedTo;
    }

    /**
     * For a player who sneak-clicked it: anywhere but a pocket, turns it between storing and emptying. In a pocket it steps from kept to kept and
     * emptying, to widened, to widened and emptying and back to kept, its room in the reserve emptying into the other storages' while it empties.
     */
    public void sneakUse(ServerPlayer player)
    {
        var inPocket = serverLevel() != null && ReserveVessels.pocketAt(serverLevel(), worldPosition).isPresent();
        if (inPocket && emptying)
        {
            // Stops emptying before it leaves for the other reserve, so it takes its whole share along
            setEmptying(false);
            var before = widenedTo;
            toggleWidening(player);
            if (Objects.equals(before, widenedTo))
                player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("voidheart.ravenous_storage.storing"));
            return;
        }
        setEmptying(!emptying);
        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable(emptying ? "voidheart.ravenous_storage.emptying" : "voidheart.ravenous_storage.storing"));
    }

    private void setEmptying(boolean emptying)
    {
        this.emptying = emptying;
        setChanged();
        if (vessel && serverLevel() != null)
            ReserveVessels.joinedHoard(serverLevel(), worldPosition, joinedKey).ifPresent(this::markEmptying);
    }

    private void markEmptying(PocketHoard.Hoard hoard)
    {
        for (int slot = 0; slot < storage.storageCount(); slot++)
            hoard.setVesselEmptying(ReserveVessels.slot(worldPosition, slot), emptying);
    }

    public boolean emptying()
    {
        return emptying;
    }

    /**
     * Flips it between its pocket's owner and their covenant, for a player who sneak-clicked it.
     */
    public void toggleWidening(ServerPlayer player)
    {
        var next = ReserveVessels.toggle(this, player);
        if (!Objects.equals(next, widenedTo))
        {
            widenedTo = next;
            net.voxelindustry.voidheart.common.content.hoard.CovenantLook.show(level, worldPosition, widenedTo != null, false);
            setChanged();
        }
    }

    private static EssenceType typeOrEmpty(EssenceType type)
    {
        return type == null ? EssenceRegistry.EMPTY : type;
    }

    @Override
    public void refreshVessel(ServerLevel level, PocketHoard.Hoard hoard)
    {
        var count = storage.storageCount();
        for (int slot = 0; slot < count; slot++)
        {
            var id = ReserveVessels.slot(worldPosition, slot);
            if (!vessel || !hoard.reserve().slots().containsKey(id))
                hoard.addVessel(id, typeOrEmpty(storage.types()[slot]), CAPACITY, vessel ? 0 : storage.amounts()[slot]);
        }
        if (!vessel)
        {
            vessel = true;
            joinedKey = hoard.key();
            setChanged();
        }
        markEmptying(hoard);

        var shown = new MultiEssenceStorage(CAPACITY, count);
        var differs = false;
        for (int slot = 0; slot < count; slot++)
        {
            var share = hoard.reserve().shown(ReserveVessels.slot(worldPosition, slot));
            var type = share.aspect();
            var amount = (int) Math.min(CAPACITY, share.amount());
            shown.set(slot, type, amount);
            differs |= typeOrEmpty(type) != typeOrEmpty(storage.types()[slot]) || amount != storage.amounts()[slot];
        }
        if (differs)
        {
            storage = shown;
            changed();
        }
    }

    /**
     * Leaves the reserve it joined, each slot taking its share back into itself, as it is broken or dropped or its reserve changes.
     */
    @Override
    public void leaveReserve()
    {
        if (!vessel || !(level instanceof ServerLevel server))
            return;
        vessel = false;
        var hoard = ReserveVessels.joinedHoard(server, worldPosition, joinedKey);
        joinedKey = null;
        var held = new MultiEssenceStorage(CAPACITY, storage.storageCount());
        for (int slot = 0; slot < storage.storageCount(); slot++)
        {
            var id = ReserveVessels.slot(worldPosition, slot);
            var share = hoard.map(pocket -> pocket.removeVessel(id)).orElse(null);
            if (share != null && share.aspect() != null)
                held.set(slot, share.aspect(), (int) Math.min(CAPACITY, share.amount()));
        }
        storage = held;
        setChanged();
    }

    @Override
    public void showHeld()
    {
        changed();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        leaveReserve();
        super.preRemoveSideEffects(pos, state);
    }

    public void restoreStorage(MultiEssenceStorage source)
    {
        storage = source.copy();
        changed();
    }

    private void changed()
    {
        setChanged();
        if (level == null || level.isClientSide())
            return;
        sync();
        refreshColumns();
    }

    /**
     * Raises or lowers each column to the fill of the slot on its face.
     */
    public void refreshColumns()
    {
        if (level == null || level.isClientSide())
            return;

        var faces = RavenousStorageMatrixBlock.FACES;
        for (int slot = 0; slot < faces.length && slot < storage.storageCount(); slot++)
        {
            var pos = worldPosition.relative(faces[slot]);
            var state = level.getBlockState(pos);
            if (!RavenousStorageMatrixBlock.isColumnOf(state, pos, worldPosition))
                continue;
            var fill = StorageFill.fillOf(storage.amounts()[slot], storage.maximumAmount(), StorageFill.MATRIX_MAX_FILL);
            if (state.getValue(RavenousStorageMatrixBlock.FILL) != fill)
                level.setBlock(pos, state.setValue(RavenousStorageMatrixBlock.FILL, fill), Block.UPDATE_CLIENTS);
        }
    }

    public MultiEssenceStorage storage()
    {
        return storage;
    }
}
