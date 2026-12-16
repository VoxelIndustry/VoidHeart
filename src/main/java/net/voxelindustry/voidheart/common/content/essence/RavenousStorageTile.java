package net.voxelindustry.voidheart.common.content.essence;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageBlock.RavenousStoragePart;
import net.voxelindustry.voidheart.common.content.hoard.HoardKey;
import net.voxelindustry.voidheart.common.content.hoard.PocketHoard;
import net.voxelindustry.voidheart.common.content.hoard.ReserveVessels;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

/**
 * A vat of one aspect. Standing in a pocket, it pours what it holds into the pocket's reserve, leaves the relays, and shows the reserve's fill for its
 * aspect instead; taken away, it takes its share of the reserve with it.
 */
public class RavenousStorageTile extends TileBase implements IEssenceReceiver, ReserveVessels.Vessel
{
    public static final int CAPACITY = 32_000;

    private EssenceStorage storage = new EssenceStorage(EssenceRegistry.EMPTY, CAPACITY);
    /**
     * Whether it has joined its pocket's reserve, its storage then only showing the reserve's fill.
     */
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

    public RavenousStorageTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.RAVENOUS_STORAGE, pos, state);
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        return emptying ? 0 : storingSpaceFor(type);
    }

    @Override
    public int storingSpaceFor(EssenceType type)
    {
        if (vessel)
            return 0;
        if (storage.isUnattuned())
            return storage.maximumAmount();
        return type == storage.type() ? storage.spaceLeft() : 0;
    }

    /**
     * An unattuned storage attunes to the first aspect it receives.
     */
    @Override
    public int receive(EssenceType type, int amount)
    {
        if (vessel)
            return 0;
        if (storage.isUnattuned())
            storage.attune(type);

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
            return emptying ? joinedHoard().map(hoard -> ReserveVessels.giving(hoard, worldPosition, 1, type)).orElse(0) : 0;
        return type == storage.type() ? storage.amount() : 0;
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

    /**
     * Saved, shown to clients drawing the essence held, and raised or lowered on the pillars.
     */
    private void changed()
    {
        setChanged();
        if (level == null || level.isClientSide())
            return;

        sync();
        var fill = StorageFill.fillOf(storage.amount(), storage.maximumAmount());
        setFill(worldPosition, fill);
        var above = worldPosition.above();
        if (level.getBlockState(above).is(getBlockState().getBlock()) && level.getBlockState(above).getValue(RavenousStorageBlock.PART) == RavenousStoragePart.PILLAR)
            setFill(above, fill);
    }

    private void setFill(BlockPos pos, int fill)
    {
        var state = level.getBlockState(pos);
        if (state.hasProperty(RavenousStorageBlock.FILL) && state.getValue(RavenousStorageBlock.FILL) != fill)
            level.setBlock(pos, state.setValue(RavenousStorageBlock.FILL, fill), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void loadAdditional(ValueInput nbt)
    {
        super.loadAdditional(nbt);

        storage = nbt.read("storage", EssenceStorage.CODEC).orElse(storage);
        vessel = nbt.getBooleanOr("vessel", false);
        joinedKey = nbt.read("joined", HoardKey.CODEC).orElse(null);
        widenedTo = nbt.read("widened_to", UUIDUtil.CODEC).orElse(null);
        emptying = nbt.getBooleanOr("emptying", false);
    }

    @Override
    protected void saveAdditional(ValueOutput nbt)
    {
        super.saveAdditional(nbt);

        nbt.store("storage", EssenceStorage.CODEC, storage);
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
        hoard.setVesselEmptying(ReserveVessels.slot(worldPosition, 0), emptying);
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

    @Override
    public void refreshVessel(ServerLevel level, PocketHoard.Hoard hoard)
    {
        var id = ReserveVessels.slot(worldPosition, 0);
        if (!vessel || !hoard.reserve().slots().containsKey(id))
        {
            hoard.addVessel(id, storage.type(), CAPACITY, vessel ? 0 : storage.amount());
            vessel = true;
            joinedKey = hoard.key();
            setChanged();
        }
        markEmptying(hoard);
        var shown = hoard.reserve().shown(id);
        var type = shown.aspect() == null ? EssenceRegistry.EMPTY : shown.aspect();
        if (type != storage.type() || shown.amount() != storage.amount())
            showing(type, (int) Math.min(CAPACITY, shown.amount()));
    }

    private void showing(EssenceType type, int amount)
    {
        var held = new EssenceStorage(type, CAPACITY);
        if (type != EssenceRegistry.EMPTY && amount > 0)
            held.fill(type, amount);
        storage = held;
        changed();
    }

    /**
     * Leaves the reserve it joined, taking its share back into itself, as it is broken or dropped or its reserve changes.
     */
    @Override
    public void leaveReserve()
    {
        if (!vessel || !(level instanceof ServerLevel server))
            return;
        vessel = false;
        var share = ReserveVessels.joinedHoard(server, worldPosition, joinedKey).map(hoard -> hoard.removeVessel(ReserveVessels.slot(worldPosition, 0)));
        joinedKey = null;
        var type = share.map(taken -> taken.aspect()).orElse(null);
        var amount = share.map(taken -> taken.amount()).orElse(0L);
        var held = new EssenceStorage(type == null ? storage.type() : type, CAPACITY);
        if (type != null && amount > 0)
            held.fill(type, (int) Math.min(CAPACITY, amount));
        storage = held;
        setChanged();
    }

    @Override
    public void showHeld()
    {
        changed();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, net.minecraft.world.level.block.state.BlockState state)
    {
        leaveReserve();
        super.preRemoveSideEffects(pos, state);
    }

    public void restoreStorage(EssenceStorage source)
    {
        storage = source.copy();
        changed();
    }

    public EssenceStorage storage()
    {
        return storage;
    }
}
