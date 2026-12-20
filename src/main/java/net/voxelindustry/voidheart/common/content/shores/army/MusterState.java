package net.voxelindustry.voidheart.common.content.shores.army;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.function.IntPredicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What has befallen each dominion's muster: which of its kilns are broken, which of its captives are gone from the pens, freed, killed or taken to the
 * kilns for a wave, and when it last sent a wave, its waves thinning with both; and how many people each of its moorings' worlds has sent down the drove
 * roads to fill its pens again, which a world never has back.
 */
public final class MusterState extends SavedData
{
    private record Muster(int brokenKilns, List<Integer> lost, long lastWave, List<Integer> sent)
    {
        static final Codec<Muster> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("broken_kilns", 0).forGetter(Muster::brokenKilns),
                Codec.INT.listOf().optionalFieldOf("lost", List.of()).forGetter(Muster::lost),
                Codec.LONG.optionalFieldOf("last_wave", NEVER).forGetter(Muster::lastWave),
                Codec.INT.listOf().optionalFieldOf("sent", List.of()).forGetter(Muster::sent)
        ).apply(instance, Muster::new));
    }

    private static final Codec<MusterState> CODEC = Muster.CODEC.listOf().xmap(MusterState::new, MusterState::musters);

    public static final SavedDataType<MusterState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "shores_musters"), MusterState::new,
            CODEC, null);

    /** A muster that has never sent a wave. */
    public static final long NEVER = Long.MIN_VALUE / 2;

    private final int[]    brokenKilns = new int[VoidShores.DOMINIONS];
    private final BitSet[] lost        = new BitSet[VoidShores.DOMINIONS];
    private final long[]   lastWave    = new long[VoidShores.DOMINIONS];
    /** By mooring, how many people its world has sent. */
    private final int[][]  sent        = new int[VoidShores.DOMINIONS][0];

    public MusterState()
    {
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            lost[dominion] = new BitSet();
            lastWave[dominion] = NEVER;
        }
    }

    private MusterState(List<Muster> musters)
    {
        this();
        for (int dominion = 0; dominion < Math.min(musters.size(), VoidShores.DOMINIONS); dominion++)
        {
            var muster = musters.get(dominion);
            brokenKilns[dominion] = muster.brokenKilns();
            muster.lost().forEach(lost[dominion]::set);
            lastWave[dominion] = muster.lastWave();
            sent[dominion] = muster.sent().stream().mapToInt(Integer::intValue).toArray();
        }
    }

    private List<Muster> musters()
    {
        var musters = new ArrayList<Muster>();
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            musters.add(new Muster(brokenKilns[dominion], lost[dominion].stream().boxed().toList(), lastWave[dominion],
                    Arrays.stream(sent[dominion]).boxed().toList()));
        return musters;
    }

    public static MusterState get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean kilnStands(int dominion, int kiln)
    {
        return (brokenKilns[dominion] & 1 << kiln) == 0;
    }

    public int kilnsStanding(int dominion)
    {
        return ShoresMuster.KILNS - Integer.bitCount(brokenKilns[dominion] & (1 << ShoresMuster.KILNS) - 1);
    }

    public void breakKiln(int dominion, int kiln)
    {
        if (!kilnStands(dominion, kiln))
            return;
        brokenKilns[dominion] |= 1 << kiln;
        setDirty();
    }

    /** Whether a captive is gone from its pen. */
    public boolean gone(int dominion, int captive)
    {
        return lost[dominion].get(captive);
    }

    /** Marks a captive gone from its pen: freed, killed or taken to the kilns. */
    public void lose(int dominion, int captive)
    {
        if (lost[dominion].get(captive))
            return;
        lost[dominion].set(captive);
        setDirty();
    }

    public int captivesLeft(int dominion, int captives)
    {
        return Math.max(0, captives - lost[dominion].get(0, captives).cardinality());
    }

    /** Takes so many captives still in the pens to the kilns, the lowest numbered first, and gives their numbers. */
    public List<Integer> take(int dominion, int count, int captives)
    {
        var taken = new ArrayList<Integer>();
        for (int captive = lost[dominion].nextClearBit(0); captive < captives && taken.size() < count; captive = lost[dominion].nextClearBit(captive + 1))
        {
            lost[dominion].set(captive);
            taken.add(captive);
        }
        if (!taken.isEmpty())
            setDirty();
        return taken;
    }

    /** Puts captives taken to the kilns for a wave that never formed back in their pens, and the muster's rest back as it was before it. */
    public void giveBack(int dominion, List<Integer> captives, long restedSince)
    {
        captives.forEach(lost[dominion]::clear);
        lastWave[dominion] = restedSince;
        setDirty();
    }

    /**
     * Puts captives brought down a drove road into the pens' empty places, the lowest numbered first, passing over any a predicate keeps, and gives their
     * numbers.
     */
    public List<Integer> refill(int dominion, int count, int captives, IntPredicate keep)
    {
        var filled = new ArrayList<Integer>();
        for (int captive = lost[dominion].nextSetBit(0); captive >= 0 && captive < captives && filled.size() < count;
                captive = lost[dominion].nextSetBit(captive + 1))
        {
            if (keep.test(captive))
                continue;
            filled.add(captive);
        }
        filled.forEach(lost[dominion]::clear);
        if (!filled.isEmpty())
            setDirty();
        return filled;
    }

    /** How many of the pens' places stand empty, but for any a predicate keeps. */
    public int penRoom(int dominion, int captives, IntPredicate keep)
    {
        int room = 0;
        for (int captive = lost[dominion].nextSetBit(0); captive >= 0 && captive < captives; captive = lost[dominion].nextSetBit(captive + 1))
        {
            if (!keep.test(captive))
                room++;
        }
        return room;
    }

    /** How many people a mooring's world has left to send, of so many it held. */
    public int peopleLeft(int dominion, int mooring, int people)
    {
        return Math.max(0, people - (mooring < sent[dominion].length ? sent[dominion][mooring] : 0));
    }

    /** Marks people sent from a mooring's world, or given back with a negative count when their coffle never came to be. */
    public void send(int dominion, int mooring, int count)
    {
        if (mooring >= sent[dominion].length)
            sent[dominion] = Arrays.copyOf(sent[dominion], mooring + 1);
        sent[dominion][mooring] = Math.max(0, sent[dominion][mooring] + count);
        setDirty();
    }

    /** Fills every mooring's world of a dominion again, for review. */
    public void refillWorlds(int dominion)
    {
        sent[dominion] = new int[0];
        setDirty();
    }

    public long lastWave(int dominion)
    {
        return lastWave[dominion];
    }

    public void waveSent(int dominion, long time)
    {
        lastWave[dominion] = time;
        setDirty();
    }

    /** Mends a muster for review: its kilns stand, its pens are full and it may send a wave at once. */
    public void mend(int dominion)
    {
        brokenKilns[dominion] = 0;
        lost[dominion].clear();
        lastWave[dominion] = NEVER;
        setDirty();
    }
}
