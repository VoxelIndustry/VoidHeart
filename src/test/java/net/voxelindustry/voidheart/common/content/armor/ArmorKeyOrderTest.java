package net.voxelindustry.voidheart.common.content.armor;

import com.mojang.serialization.JavaOps;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorKeys.Capability;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import org.junit.jupiter.api.Test;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.ARC_CONDUCTOR;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.NIGHT_VISION;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.RUNE_MOUNT;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.SPECTRAL_LENS;
import static net.voxelindustry.voidheart.common.content.armor.ArmorModule.WALKING_PYLON;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The order a wearer sets the frame's keys in: swapping two keeps the rest, it survives capabilities coming and going, and it picks which get a key.
 */
class ArmorKeyOrderTest
{
    private static Rune cast(Glyph element)
    {
        return new Rune(SlateSize.GREATER, List.of(new Rune.Placement(element, 0, 0, 0), new Rune.Placement(Glyph.TOUCH, 2, 0, 0),
                new Rune.Placement(Glyph.CAST, 3, 0, 0)));
    }

    private static final Placement FIERY     = new Placement(RUNE_MOUNT, 0, 0, 0, cast(Glyph.FIERY));
    private static final Placement STILLNESS = new Placement(RUNE_MOUNT, 3, 0, 0, cast(Glyph.STILLNESS));

    private static final ArmorStats SIGHT_AND_ARC = new ArmorStats(0, true, false, 0, false, false, true, false);
    private static final ArmorStats EVERYTHING    = new ArmorStats(0, true, true, 0, false, false, true, true);

    private static List<ArmorModule> modules(List<Capability> capabilities)
    {
        return capabilities.stream().map(Capability::module).toList();
    }

    @Test
    void noOrderKeepsTheFramesOwn()
    {
        var keys = ArmorKeys.capabilities(SIGHT_AND_ARC, List.of(FIERY), ArmorKeyOrder.EMPTY);
        assertThat(modules(keys)).containsExactly(NIGHT_VISION, ARC_CONDUCTOR, RUNE_MOUNT);
    }

    @Test
    void swappingTwoKeysLeavesTheRestWhereTheyWere()
    {
        var all = ArmorKeys.all(SIGHT_AND_ARC, List.of(FIERY));
        var order = ArmorKeyOrder.EMPTY.swapped(all, 0, 2);
        var keys = ArmorKeys.capabilities(SIGHT_AND_ARC, List.of(FIERY), order);
        assertThat(modules(keys)).containsExactly(RUNE_MOUNT, ARC_CONDUCTOR, NIGHT_VISION);

        var again = order.swapped(keys, 1, 2);
        assertThat(modules(again.arrange(all))).containsExactly(RUNE_MOUNT, NIGHT_VISION, ARC_CONDUCTOR);
    }

    @Test
    void twoMountsAreToldApartByWhereTheySit()
    {
        var all = ArmorKeys.all(SIGHT_AND_ARC, List.of(FIERY, STILLNESS));
        var order = ArmorKeyOrder.EMPTY.swapped(all, 2, 3);
        assertThat(order.arrange(all)).extracting(Capability::mount).containsExactly(null, null, STILLNESS, FIERY);
    }

    @Test
    void aCapabilityAddedLaterTakesTheNextKey_andOneTakenOutLeavesTheOthersInOrder()
    {
        var all = ArmorKeys.all(SIGHT_AND_ARC, List.of(FIERY));
        var order = ArmorKeyOrder.EMPTY.swapped(all, 0, 2);

        // The pylon comes in: it sorts after everything the order names, though the frame's own order would put it before the mount
        var withPylon = new ArmorStats(0, true, false, 0, false, false, true, true);
        assertThat(modules(ArmorKeys.capabilities(withPylon, List.of(FIERY), order))).containsExactly(RUNE_MOUNT, ARC_CONDUCTOR, NIGHT_VISION, WALKING_PYLON);

        // The arc goes out: the others keep their order
        var noArc = new ArmorStats(0, true, false, 0, false, false, false, false);
        assertThat(modules(ArmorKeys.capabilities(noArc, List.of(FIERY), order))).containsExactly(RUNE_MOUNT, NIGHT_VISION);
    }

    @Test
    void theOrderPicksWhichCapabilitiesGetAKey()
    {
        var mounts = List.of(FIERY, STILLNESS);
        var all = ArmorKeys.all(EVERYTHING, mounts);
        assertThat(all).hasSize(ArmorKeys.KEYS + 1);
        assertThat(ArmorKeys.capabilities(EVERYTHING, mounts, ArmorKeyOrder.EMPTY)).extracting(Capability::mount).doesNotContain(STILLNESS);

        // Swapping the unkeyed mount onto the lens's key gives the mount the key and leaves the lens without one
        var order = ArmorKeyOrder.EMPTY.swapped(all, 1, ArmorKeys.KEYS);
        var keys = ArmorKeys.capabilities(EVERYTHING, mounts, order);
        assertThat(keys).hasSize(ArmorKeys.KEYS);
        assertThat(keys.get(1).mount()).isEqualTo(STILLNESS);
        assertThat(modules(keys)).doesNotContain(SPECTRAL_LENS);
    }

    @Test
    void aSwapOffTheListChangesNothing()
    {
        var all = ArmorKeys.all(SIGHT_AND_ARC, List.of());
        assertThat(ArmorKeyOrder.EMPTY.swapped(all, 0, 5)).isSameAs(ArmorKeyOrder.EMPTY);
        assertThat(ArmorKeyOrder.EMPTY.swapped(all, -1, 0)).isSameAs(ArmorKeyOrder.EMPTY);
        assertThat(ArmorKeyOrder.EMPTY.swapped(all, 1, 1)).isSameAs(ArmorKeyOrder.EMPTY);
    }

    @Test
    void theOrderSaves()
    {
        var order = ArmorKeyOrder.EMPTY.swapped(ArmorKeys.all(SIGHT_AND_ARC, List.of(FIERY)), 0, 2);
        var saved = ArmorKeyOrder.CODEC.encodeStart(JavaOps.INSTANCE, order).getOrThrow();
        assertThat(ArmorKeyOrder.CODEC.parse(JavaOps.INSTANCE, saved).getOrThrow()).isEqualTo(order);
    }
}
