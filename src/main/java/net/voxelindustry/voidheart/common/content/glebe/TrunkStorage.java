package net.voxelindustry.voidheart.common.content.glebe;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageView;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Iterator;
import java.util.List;

/**
 * A canopy's trunk as hands and hoppers find it: fruit is taken out of it as it is, and sap only into glass bottles, which may be put in for it. It holds
 * its {@link TrunkLarder} for the glebe that keeps it.
 */
final class TrunkStorage extends SnapshotParticipant<TrunkLarder> implements Storage<ItemVariant>, StorageView<ItemVariant>
{
    private final GlebeState state;
    private       TrunkLarder holds;

    TrunkStorage(GlebeState state, TrunkLarder holds)
    {
        this.state = state;
        this.holds = holds;
    }

    TrunkLarder holds()
    {
        return holds;
    }

    void set(TrunkLarder holds)
    {
        if (this.holds.equals(holds))
            return;
        this.holds = holds;
        state.setDirty();
    }

    /** One of what it holds, a bottle of it for sap. */
    static ItemStack one(TrunkLarder holds)
    {
        return holds.sap() ? GlebeSapItem.of(holds.from()) : GlebeFruitItem.of(holds.from());
    }

    @Override
    public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction)
    {
        StoragePreconditions.notBlankNotNegative(resource, maxAmount);
        int fits = !resource.isOf(Items.GLASS_BOTTLE) || resource.hasComponents() || !holds.sap() ? 0
                : (int) Math.min(maxAmount, GlebeBalance.LARDER_BOTTLES - holds.bottles());
        if (fits <= 0)
            return 0;
        updateSnapshots(transaction);
        holds = holds.withBottles(holds.bottles() + fits);
        return fits;
    }

    @Override
    public long extract(ItemVariant resource, long maxAmount, TransactionContext transaction)
    {
        StoragePreconditions.notBlankNotNegative(resource, maxAmount);
        int given = resource.equals(getResource()) ? (int) Math.min(maxAmount, getAmount()) : 0;
        if (given <= 0)
            return 0;
        updateSnapshots(transaction);
        holds = holds.sap() ? holds.withBottles(holds.bottles() - given).less(given) : holds.less(given);
        return given;
    }

    @Override
    public boolean isResourceBlank()
    {
        return getAmount() == 0;
    }

    @Override
    public ItemVariant getResource()
    {
        return getAmount() == 0 ? ItemVariant.blank() : ItemVariant.of(one(holds));
    }

    /** What may be taken out: sap only as far as there are bottles for it. */
    @Override
    public long getAmount()
    {
        return holds.sap() ? Math.min(holds.held(), holds.bottles()) : holds.held();
    }

    @Override
    public long getCapacity()
    {
        return GlebeBalance.LARDER_HOLDS;
    }

    @Override
    public Iterator<StorageView<ItemVariant>> iterator()
    {
        return List.<StorageView<ItemVariant>>of(this).iterator();
    }

    @Override
    protected TrunkLarder createSnapshot()
    {
        return holds;
    }

    @Override
    protected void readSnapshot(TrunkLarder snapshot)
    {
        holds = snapshot;
    }

    @Override
    protected void onFinalCommit()
    {
        state.setDirty();
    }
}
