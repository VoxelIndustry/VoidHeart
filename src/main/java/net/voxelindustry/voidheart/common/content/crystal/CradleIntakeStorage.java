package net.voxelindustry.voidheart.common.content.crystal;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.StoragePreconditions;
import net.fabricmc.fabric.api.transfer.v1.storage.base.InsertionOnlyStorage;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A cradle seen by hoppers, pipes and inserters: it takes azurium only while it pours into a pearl, as a hand would seed it, and gives nothing back.
 * What is taken is seeded once the outermost transaction commits, so a simulated or aborted move changes nothing.
 */
final class CradleIntakeStorage extends SnapshotParticipant<Integer> implements InsertionOnlyStorage<ItemVariant>
{
    private record Taken(CradleIntake.Offer offer, ItemStack stack)
    {
    }

    private final CrystalCradleTile cradle;
    /** Items taken in the transactions still open, in order, one each. */
    private final List<Taken>       pending = new ArrayList<>();

    CradleIntakeStorage(CrystalCradleTile cradle)
    {
        this.cradle = cradle;
    }

    @Override
    public long insert(ItemVariant resource, long maxAmount, TransactionContext transaction)
    {
        StoragePreconditions.notBlankNotNegative(resource, maxAmount);
        var stack = resource.toStack();
        var offer = offerOf(stack);
        if (offer == null || !cradle.takesPoured())
            return 0;
        int fits = CradleIntake.fits(cradle.growth().save(), pending.stream().map(Taken::offer).toList(), offer, maxAmount);
        if (fits <= 0)
            return 0;
        updateSnapshots(transaction);
        for (int i = 0; i < fits; i++)
            pending.add(new Taken(offer, stack.copyWithCount(1)));
        return fits;
    }

    /** What an item is worth to a cradle, or null when it is no crystal or has drawn taint in, which would start over empty. */
    private static CradleIntake.@Nullable Offer offerOf(ItemStack stack)
    {
        if (CrystalBundles.soakOf(stack) > 0)
            return null;
        var shard = CrystalBundles.kindOfShard(stack);
        if (shard != null)
            return new CradleIntake.Offer(shard, 1, CrystalBundles.habitOf(stack));
        var bundle = CrystalBundles.bundleOf(stack);
        var kind = bundle == null ? null : CrystalBundles.kindOfBundle(bundle);
        var size = bundle == null ? null : CrystalBundles.sizeOf(bundle);
        return kind == null || size == null ? null : new CradleIntake.Offer(kind, size.worth(), CrystalBundles.habitOf(stack));
    }

    @Override
    protected Integer createSnapshot()
    {
        return pending.size();
    }

    @Override
    protected void readSnapshot(Integer snapshot)
    {
        while (pending.size() > snapshot)
            pending.removeLast();
    }

    @Override
    protected void onFinalCommit()
    {
        var taken = List.copyOf(pending);
        pending.clear();
        for (var item : taken)
            cradle.seedFromPipe(item.offer(), item.stack());
    }
}
