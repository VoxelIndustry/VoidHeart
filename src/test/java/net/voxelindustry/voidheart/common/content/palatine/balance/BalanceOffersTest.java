package net.voxelindustry.voidheart.common.content.palatine.balance;

import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryGifts.Bundle;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BalanceOffersTest
{
    /** A mask is answered with every other and never itself. */
    @Test
    void aMaskForAnother()
    {
        for (var mask : KeeperMask.values())
            assertThat(BalanceOffers.masks(mask)).hasSize(BalanceOffers.MOST).doesNotContain(mask).doesNotHaveDuplicates();
    }

    /** A shard is answered with three bundles, never designs, the same each time it is laid down until one is taken, and another way for others and elsewhere. */
    @Test
    void aShardForABundle()
    {
        var player = new UUID(12, 34);
        var seen = EnumSet.noneOf(Bundle.class);
        var seeds = new HashSet<Long>();
        for (int trades = 0; trades < 64; trades++)
        {
            long seed = BalanceOffers.seed(player, 99, trades);
            seeds.add(seed);
            var offers = BalanceOffers.bundles(seed);
            assertThat(offers).hasSize(BalanceOffers.BUNDLES).isEqualTo(BalanceOffers.bundles(seed));
            assertThat(offers).extracting(BalanceOffers.Offered::bundle).doesNotHaveDuplicates().doesNotContain(Bundle.DESIGNED);
            offers.forEach(offer -> seen.add(offer.bundle()));
        }
        assertThat(seeds).hasSize(64).doesNotContain(BalanceOffers.seed(new UUID(12, 35), 99, 0), BalanceOffers.seed(player, 98, 0));
        assertThat(seen).hasSize(Bundle.values().length - 1);
    }
}
