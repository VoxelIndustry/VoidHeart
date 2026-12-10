package net.voxelindustry.voidheart.common.content.hoard;

import net.minecraft.world.level.Level;
import lombok.Getter;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * A place folded onto its placer's hoard. It takes anything put into it, and gives back the one item it was shown, each item paid for in void energy
 * from the field around it.
 */
public class FoldTile extends TileBase
{
    @Getter
    @Nullable
    private UUID owner;
    /** The covenant its placer widened it to, or null while it opens onto their own hoard. */
    @Getter
    @Nullable
    private UUID widenedTo;
    /**
     * The only item the Fold gives back, null while it only takes.
     */
    @Getter
    @Nullable
    private ItemVariant attuned;

    private final FoldStorage storage = new FoldStorage(this);

    public FoldTile(BlockPos pos, BlockState state)
    {
        super(HoardContent.FOLD_TILE, pos, state);
    }

    public Storage<ItemVariant> storage()
    {
        return storage;
    }

    @Nullable UUID owner()
    {
        return owner;
    }

    public void setOwner(UUID owner)
    {
        this.owner = owner;
        setChanged();
        sync();
    }

    /**
     * @param attuned the item to give back from now on, or null to only take
     */
    public void attune(@Nullable ItemVariant attuned)
    {
        this.attuned = attuned == null || attuned.isBlank() ? null : attuned;
        setChanged();
        sync();
    }

    /**
     * @return the hoard it opens onto: its placer's, their covenant's once widened, or none on the client, without a placer, or once they have left
     * the covenant it was widened to
     */
    public Optional<HoardKey> hoardKey()
    {
        if (!(level instanceof ServerLevel serverLevel))
            return Optional.empty();
        return Widening.keyOf(serverLevel.getServer(), owner, widenedTo);
    }

    /**
     * Flips it between its placer and their covenant, for a player who sneak-clicked it.
     */
    public void toggleWidening(ServerPlayer player)
    {
        var outcome = Widening.toggle(player, owner, widenedTo);
        if (!outcome.changed())
            return;
        widenedTo = outcome.widenedTo();
        showLook();
        setChanged();
        sync();
    }

    /** How often it looks again at whether its hoard can be reached. */
    private static final int LOOK_PERIOD = 20;

    public static void tick(Level level, BlockPos pos, BlockState state, FoldTile fold)
    {
        if (level.getGameTime() % LOOK_PERIOD == Math.floorMod(pos.asLong(), LOOK_PERIOD))
            fold.showLook();
    }

    /**
     * Shows whom it serves, lit while its hoard can be reached: it opens onto one, and the field around it pays the way.
     */
    private void showLook()
    {
        CovenantLook.show(level, worldPosition, widenedTo != null, hoard() != null && availableEnergy() > 0);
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
        // A covenant's hoard takes its room from its members' pockets, so its own placer needs none
        if (!key.get().isCovenant() && !VoidPocketState.getVoidPocketState(serverLevel).hasPocket(owner))
            return null;
        return PocketHoard.get(serverLevel.getServer()).of(key.get());
    }

    /**
     * @return the energy the field around the Fold can give this tick
     */
    long availableEnergy()
    {
        if (!(level instanceof ServerLevel serverLevel))
            return 0;
        return VoidEnergy.available(serverLevel, worldPosition);
    }

    /**
     * @return the part of {@link #availableEnergy} no other draw competes for
     */
    long exclusiveEnergy()
    {
        if (!(level instanceof ServerLevel serverLevel))
            return 0;
        return VoidEnergy.exclusive(serverLevel, worldPosition);
    }

    /**
     * @return names for what pays the Fold's tolls, which Folds whose names don't meet never share
     */
    java.util.Set<Object> drawsFrom()
    {
        if (!(level instanceof ServerLevel serverLevel))
            return java.util.Set.of();
        return VoidEnergy.drawsFrom(serverLevel, worldPosition);
    }

    void pay(long items)
    {
        if (items > 0 && level instanceof ServerLevel serverLevel)
            VoidEnergy.draw(serverLevel, worldPosition, items * HoardBalance.FOLD_COST_PER_ITEM);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        widenedTo = tag.read("widened_to", UUIDUtil.CODEC).orElse(null);
        attuned = tag.read("attuned", ItemVariant.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        if (owner != null)
            tag.store("owner", UUIDUtil.CODEC, owner);
        if (widenedTo != null)
            tag.store("widened_to", UUIDUtil.CODEC, widenedTo);
        if (attuned != null)
            tag.store("attuned", ItemVariant.CODEC, attuned);
        super.saveAdditional(tag);
    }
}
