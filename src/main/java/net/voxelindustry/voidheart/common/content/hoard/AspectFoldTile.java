package net.voxelindustry.voidheart.common.content.hoard;

import net.minecraft.world.level.Level;
import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.common.world.VoidPocketState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * A store on the relays opening onto its placer's essence reserve, or once they have widened it, their covenant's, wherever it stands: collectors fill it and machines draw from it as from any store.
 * What enters pays a toll in void energy from the field around it, Contravoid ten times as much; what leaves is free. Without void energy it closes.
 */
public class AspectFoldTile extends TileBase implements IEssenceReceiver
{
    @Getter
    @Nullable
    private UUID owner;
    /** The covenant its placer widened it to, or null while it opens onto their own reserve. */
    @Getter
    @Nullable
    private UUID widenedTo;

    public AspectFoldTile(BlockPos pos, BlockState state)
    {
        super(HoardContent.ASPECT_FOLD_TILE, pos, state);
    }

    public void setOwner(UUID owner)
    {
        this.owner = owner;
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

    public static void tick(Level level, BlockPos pos, BlockState state, AspectFoldTile fold)
    {
        if (level.getGameTime() % LOOK_PERIOD == Math.floorMod(pos.asLong(), LOOK_PERIOD))
            fold.showLook();
    }

    /**
     * Shows whom it serves, lit while its hoard can be reached: it opens onto one, and the field around it pays the way.
     */
    private void showLook()
    {
        CovenantLook.show(level, worldPosition, widenedTo != null, hoard() != null && energy() > 0);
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

    private long energy()
    {
        return level instanceof ServerLevel serverLevel ? VoidEnergy.available(serverLevel, worldPosition) : 0;
    }

    /**
     * @return whether the field around it can keep it open
     */
    public boolean isOpen()
    {
        return energy() > 0;
    }

    private static boolean contravoid(EssenceType type)
    {
        return type == EssenceRegistry.CONTRAVOID;
    }

    private static int clamp(long amount)
    {
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, amount));
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        var hoard = hoard();
        if (hoard == null || type == EssenceRegistry.EMPTY)
            return 0;
        var energy = energy();
        if (energy <= 0)
            return 0;
        return clamp(Math.min(hoard.reserve().room(type), HoardBalance.affordableEssence(contravoid(type), energy)));
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        var wanted = Math.min(amount, spaceFor(type));
        if (wanted <= 0 || !(level instanceof ServerLevel serverLevel))
            return 0;
        var paid = VoidEnergy.draw(serverLevel, worldPosition, HoardBalance.toll(contravoid(type), wanted));
        var letIn = Math.min(wanted, HoardBalance.affordableEssence(contravoid(type), paid));
        var hoard = hoard();
        var put = clamp(hoard.insertEssence(type, letIn));
        HoardLogs.essence(serverLevel.getServer(), hoard.key(), owner, HoardLedger.Kind.PUT, type, put);
        return put;
    }

    @Override
    public int amountOf(EssenceType type)
    {
        var hoard = hoard();
        if (hoard == null || !isOpen())
            return 0;
        return clamp(hoard.reserve().amountOf(type));
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        var hoard = hoard();
        if (hoard == null || !isOpen())
            return 0;
        var taken = clamp(hoard.extractEssence(type, amount));
        if (level instanceof ServerLevel serverLevel)
            HoardLogs.essence(serverLevel.getServer(), hoard.key(), owner, HoardLedger.Kind.TOOK, type, taken);
        return taken;
    }

    /**
     * What was just taken out goes back free of the toll, past the reserve's room if need be.
     */
    @Override
    public void restore(EssenceType type, int amount)
    {
        var hoard = hoard();
        if (hoard != null && amount > 0)
        {
            hoard.restoreEssence(type, amount);
            // Given back as soon as taken, so it was never taken
            if (level instanceof ServerLevel serverLevel)
                HoardLogs.essence(serverLevel.getServer(), hoard.key(), owner, HoardLedger.Kind.TOOK, type, -amount);
        }
    }

    @Override
    public boolean isStore()
    {
        return true;
    }

    /**
     * Every Aspect Fold of one pocket opens onto the same reserve.
     */
    @Override
    public Object essencePool()
    {
        var hoard = hoard();
        return hoard == null ? this : hoard;
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        owner = tag.read("owner", UUIDUtil.CODEC).orElse(null);
        widenedTo = tag.read("widened_to", UUIDUtil.CODEC).orElse(null);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        if (owner != null)
            tag.store("owner", UUIDUtil.CODEC, owner);
        if (widenedTo != null)
            tag.store("widened_to", UUIDUtil.CODEC, widenedTo);
    }
}
