package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class HoldTest
{
    private static final UUID ONE = new UUID(0, 1), OTHER = new UUID(0, 2);

    private static HolderLookup.Provider registries;
    private static GlobalPos             ours, theirs;

    @BeforeAll
    static void bootstrap()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = VanillaRegistries.createWorldLookup();
        ours = GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO);
        theirs = GlobalPos.of(Level.NETHER, BlockPos.ZERO);
        if (!Items.STICK.builtInRegistryHolder().areComponentsBound())
            BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(registries).forEach(DataComponentInitializers.PendingComponents::apply);
    }

    private static Hold filled(int slots)
    {
        var hold = new Hold();
        for (int slot = 0; slot < slots; slot++)
            hold.set(slot, new ItemStack(Items.COBBLESTONE, 64));
        return hold;
    }

    @Test
    void bring_givenRoom_thenItTopsUpWhatLiesThere()
    {
        var hold = new Hold();
        hold.set(4, new ItemStack(Items.EMERALD, 60));
        hold.bring(List.of(new ItemStack(Items.EMERALD, 10), ItemStack.EMPTY));

        assertThat(hold.get(4).getCount()).isEqualTo(64);
        assertThat(hold.get(0).getCount()).isEqualTo(6);
        assertThat(hold.full()).isFalse();
    }

    @Test
    void bring_givenNoRoom_thenItWaitsAndIsLaidDownOnceThereIs()
    {
        var hold = filled(GateBalance.HOLD);
        hold.bring(List.of(new ItemStack(Items.EMERALD, 5)));
        assertThat(hold.full()).isTrue();
        hold.settle();
        assertThat(hold.full()).isTrue();

        hold.take(9, 64);
        hold.settle();

        assertThat(hold.full()).isFalse();
        assertThat(hold.get(9).is(Items.EMERALD)).isTrue();
    }

    @Test
    void empty_givenWhatWaitsToo_thenAllOfItComesOut()
    {
        var hold = filled(GateBalance.HOLD);
        hold.bring(List.of(new ItemStack(Items.EMERALD, 5)));

        assertThat(hold.empty()).hasSize(GateBalance.HOLD + 1);
        assertThat(hold.isEmpty()).isTrue();
        assertThat(hold.full()).isFalse();
    }

    @Test
    void leave_givenTwoPortals_thenOnlyTheLastIsTheLast()
    {
        var hold = new Hold();
        hold.join(ours);
        assertThat(hold.only(ours)).isTrue();
        hold.join(theirs);

        assertThat(hold.only(ours)).isFalse();
        assertThat(hold.leave(ours)).isFalse();
        assertThat(hold.leave(theirs)).isTrue();
    }

    @Test
    void collect_givenShares_thenEachTakesTheirOwnOnce()
    {
        var hold = new Hold();
        hold.share(ONE);
        hold.share(OTHER);
        hold.share(ONE);

        assertThat(hold.collect(ONE)).isEqualTo(2);
        assertThat(hold.collect(ONE)).isZero();
        assertThat(hold.sharesOf(OTHER)).isOne();
    }

    @Test
    void told_givenAnyChange_thenItIsHeardAndCounted()
    {
        var told = new AtomicInteger();
        var hold = new Hold().telling(told::incrementAndGet);
        int before = hold.version();
        hold.bring(List.of(new ItemStack(Items.EMERALD)));
        assertThat(told.get()).isPositive();
        assertThat(hold.version()).isGreaterThan(before);

        int after = told.get();
        hold.settle();
        hold.collect(ONE);
        assertThat(told.get()).as("nothing changed").isEqualTo(after);
    }

    @Test
    void codec_givenAllOfIt_thenItIsReadBack()
    {
        var hold = filled(GateBalance.HOLD);
        hold.bring(List.of(new ItemStack(Items.EMERALD, 5)));
        hold.join(ours);
        hold.join(theirs);
        hold.share(OTHER);
        hold.setHauled(true);

        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        var read = Hold.CODEC.parse(ops, Hold.CODEC.encodeStart(ops, hold).getOrThrow()).getOrThrow();

        assertThat(read.full()).isTrue();
        assertThat(read.get(GateBalance.HOLD - 1).getCount()).isEqualTo(64);
        assertThat(read.only(ours)).isFalse();
        assertThat(read.sharesOf(OTHER)).isOne();
        assertThat(read.hauled()).isTrue();
    }
}
