package net.voxelindustry.voidheart.common.content.palatine.balance;

import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryGifts.Bundle;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * What the halls' balances answer with: for a keeper's mask any other, and for a warp shard three of the bundles a reliquary might hold. The same offers come
 * back however often a thing is laid down and taken up again, until one is taken. Pure and unit tested.
 */
public final class BalanceOffers
{
    /** How many bundles answer a shard, and how many things a balance offers at most. */
    public static final int BUNDLES = 3;
    public static final int MOST = 4;

    /** A bundle, and what it is rolled from. */
    public record Offered(Bundle bundle, long seed)
    {
    }

    private BalanceOffers()
    {
    }

    public static List<KeeperMask> masks(KeeperMask laid)
    {
        return List.of(KeeperMask.values()).stream().filter(mask -> mask != laid).toList();
    }

    /** A trade's seed, by who weighs, on which balance and how many times they have taken something from it. */
    public static long seed(UUID player, long balance, int trades)
    {
        long mixed = player.getMostSignificantBits() * 31 + player.getLeastSignificantBits();
        return (mixed ^ balance * 0x9E3779B97F4A7C15L) + trades * 0xBF58476D1CE4E5B9L;
    }

    public static List<Offered> bundles(long seed)
    {
        var random = new Random(seed);
        var bundles = new ArrayList<>(List.of(Bundle.values()));
        // Designs are a reliquary's to give
        bundles.remove(Bundle.DESIGNED);
        Collections.shuffle(bundles, random);
        return bundles.subList(0, BUNDLES).stream().map(bundle -> new Offered(bundle, random.nextLong())).toList();
    }
}
