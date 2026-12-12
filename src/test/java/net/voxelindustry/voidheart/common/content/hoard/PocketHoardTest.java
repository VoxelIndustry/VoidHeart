package net.voxelindustry.voidheart.common.content.hoard;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A covenant's hoard sits beside its members' own and never mixes with them, even through a save. Items can't be named here, since Fabric's item
 * variants need the game's mixins, so room and essence stand for what each hoard holds; game tests cover items.
 */
class PocketHoardTest
{
    private static final UUID ID = UUID.fromString("6f1c2a52-0f43-4c7e-9a43-2d1f0b7e9c11");

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        if (EssenceRegistry.FIERY == null)
            EssenceRegistry.bootstrap();
    }

    @Test
    void aCovenantHoardNeverReachesAPlayersOwnWithTheSameId()
    {
        var hoards = new PocketHoard();
        var personal = hoards.of(ID);
        var covenant = hoards.ofCovenant(ID);
        personal.setCoffer(BlockPos.ZERO, 100);
        covenant.setCoffer(new BlockPos(1, 0, 0), 50);

        personal.insertEssence(EssenceRegistry.FIERY, 10);
        covenant.addVessel(new PocketReserve.SlotId(7, 0), EssenceRegistry.FIERY, 1_000, 3);

        assertThat(personal).isNotSameAs(covenant);
        assertThat(personal.reserve().amounts()).isEmpty();
        assertThat(covenant.reserve().amounts()).containsEntry(EssenceRegistry.FIERY, 3L);
        assertThat(personal.capacity()).isEqualTo(100);
        assertThat(covenant.capacity()).isEqualTo(50);
        assertThat(personal.key()).isEqualTo(HoardKey.personal(ID));
        assertThat(covenant.key()).isEqualTo(HoardKey.covenant(ID));
        assertThat(hoards.of(HoardKey.covenant(ID))).isSameAs(covenant);
        assertThat(hoards.of(HoardKey.personal(ID))).isSameAs(personal);
    }

    @Test
    void aPocketCountsEightCoffersAndSixteenOnceWidened()
    {
        assertThat(HoardBalance.cofferLimit(false)).isEqualTo(8);
        assertThat(HoardBalance.cofferLimit(true)).isEqualTo(16);
    }

    @Test
    void aPocketCountsItsCoffersWhichHoardTheyGiveRoomTo()
    {
        var hoards = new PocketHoard();
        var pocket = (java.util.function.Predicate<BlockPos>) pos -> pos.getX() < 100;
        hoards.of(ID).setCoffer(new BlockPos(1, 0, 0), 10);
        hoards.of(ID).setCoffer(new BlockPos(2, 0, 0), 10);
        hoards.ofCovenant(ID).setCoffer(new BlockPos(3, 0, 0), 10);
        hoards.ofCovenant(ID).setCoffer(new BlockPos(500, 0, 0), 10);

        assertThat(hoards.cofferCountIn(pocket, new BlockPos(9, 0, 0))).isEqualTo(3);
        assertThat(hoards.cofferCountIn(pocket, new BlockPos(1, 0, 0))).isEqualTo(2);
    }

    @Test
    void findingACovenantHoardDoesNotMakeOne()
    {
        var hoards = new PocketHoard();

        assertThat(hoards.findCovenant(ID)).isEmpty();
        hoards.ofCovenant(ID);
        assertThat(hoards.findCovenant(ID)).isPresent();
    }

    @Test
    void aStorageThatLeftWhileAwayAndRejoinsGetsItsShareBackInItsOwnSlot()
    {
        var hoards = new PocketHoard();
        var covenant = hoards.ofCovenant(ID);
        var slot = new PocketReserve.SlotId(BlockPos.ZERO.asLong(), 0);
        covenant.addVessel(slot, EssenceRegistry.EMPTY, 1_000, 0);
        covenant.insertEssence(EssenceRegistry.FIERY, 400);

        hoards.withdrawRoom(ID, pos -> false);
        // Unloaded all along, it still thinks itself empty as it joins again
        covenant.addVessel(slot, EssenceRegistry.EMPTY, 1_000, 0);

        assertThat(covenant.reserve().amounts()).containsEntry(EssenceRegistry.FIERY, 400L);
        var share = covenant.removeVessel(slot);
        assertThat(share.aspect()).isEqualTo(EssenceRegistry.FIERY);
        assertThat(share.amount()).isEqualTo(400L);
    }

    @Test
    void aSaveKeepsBothKindsApart()
    {
        var hoards = new PocketHoard();
        hoards.of(ID).setCoffer(BlockPos.ZERO, 100);
        var covenant = hoards.ofCovenant(ID);
        covenant.setCoffer(new BlockPos(1, 0, 0), 50);
        // Unattuned, since naming an aspect in a save needs the game's registries bound
        covenant.addVessel(new PocketReserve.SlotId(7, 0), EssenceRegistry.EMPTY, 1_000, 0);

        var loaded = reload(hoards);

        assertThat(loaded.of(ID).capacity()).isEqualTo(100);
        assertThat(loaded.of(ID).reserve().slots()).isEmpty();
        assertThat(loaded.findCovenant(ID)).isPresent();
        var loadedCovenant = loaded.ofCovenant(ID);
        assertThat(loadedCovenant.capacity()).isEqualTo(50);
        assertThat(loadedCovenant.reserve().freeCapacity()).isEqualTo(1_000);
    }

    @Test
    void aSaveFromBeforeCovenantHoardsLoads()
    {
        var hoards = new PocketHoard();
        hoards.of(ID).setCoffer(BlockPos.ZERO, 100);
        var tag = (CompoundTag) PocketHoard.CODEC.encodeStart(NbtOps.INSTANCE, hoards).getOrThrow();
        tag.remove("covenants");

        var loaded = PocketHoard.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();

        assertThat(loaded.of(ID).capacity()).isEqualTo(100);
        assertThat(loaded.findCovenant(ID)).isEmpty();
    }

    private static PocketHoard reload(PocketHoard hoards)
    {
        Tag tag = PocketHoard.CODEC.encodeStart(NbtOps.INSTANCE, hoards).getOrThrow();
        return PocketHoard.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }
}
