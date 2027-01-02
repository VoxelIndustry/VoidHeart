package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.conquest.war.War;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * What a war pays: each territory a number of times, one after another, from when it has drunk its fill, and its champion once. Whatever the hold has no
 * room for waits. Pure and unit tested.
 */
public final class Spoils
{
    public static final Codec<Spoils> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.listOf().fieldOf("since").forGetter(spoils -> spoils.laid(spoils.since)),
            Codec.INT.listOf().fieldOf("owed").forGetter(spoils -> spoils.laid(spoils.owed)),
            Codec.BOOL.optionalFieldOf("champion", false).forGetter(spoils -> spoils.championPaid)
    ).apply(instance, Spoils::new));

    /** Seconds since each territory was steeped, up to when it has paid all, and how many times over it still owes. */
    private final Map<Integer, Integer> since = new HashMap<>(), owed = new HashMap<>();
    private boolean championPaid;

    public Spoils()
    {
    }

    private Spoils(List<Integer> since, List<Integer> owed, boolean championPaid)
    {
        this.championPaid = championPaid;
        for (int territory = 0; territory < since.size(); territory++)
            this.since.put(territory, since.get(territory));
        for (int territory = 0; territory < owed.size(); territory++)
            if (owed.get(territory) > 0)
                this.owed.put(territory, owed.get(territory));
    }

    private List<Integer> laid(Map<Integer, Integer> counts)
    {
        int most = counts.keySet().stream().mapToInt(territory -> territory + 1).max().orElse(0);
        return IntStream.range(0, most).mapToObj(territory -> counts.getOrDefault(territory, 0)).toList();
    }

    public void step(War war)
    {
        for (int territory = 0; territory < war.plan().size(); territory++)
        {
            int before = since.getOrDefault(territory, 0);
            if (before >= GateBalance.PAYS * GateBalance.PAYS_EVERY_SECONDS || !war.yields(territory))
                continue;
            since.put(territory, before + 1);
            if ((before + 1) % GateBalance.PAYS_EVERY_SECONDS == 0)
                owed.merge(territory, 1, Integer::sum);
        }
    }

    /** Has every territory owe at once whatever it would have paid in time. */
    public void hasten(War war)
    {
        for (int territory = 0; territory < war.plan().size(); territory++)
        {
            int before = since.getOrDefault(territory, 0);
            int left = GateBalance.PAYS - before / GateBalance.PAYS_EVERY_SECONDS;
            if (!war.yields(territory) || left <= 0)
                continue;
            since.put(territory, GateBalance.PAYS * GateBalance.PAYS_EVERY_SECONDS);
            owed.merge(territory, left, Integer::sum);
        }
    }

    /** The territories with something to bring, those with the most first. */
    public List<Integer> owing()
    {
        var owing = new ArrayList<>(owed.keySet());
        owing.sort((one, other) -> owed.get(one).equals(owed.get(other)) ? Integer.compare(one, other) : Integer.compare(owed.get(other), owed.get(one)));
        return owing;
    }

    public void paid(int territory)
    {
        owed.computeIfPresent(territory, (land, count) -> count > 1 ? count - 1 : null);
    }

    /** Whether what the world's champion left hasn't been brought yet. */
    public boolean championOwed(War war)
    {
        return war.championFell() && !championPaid;
    }

    public void championPaid()
    {
        championPaid = true;
    }

    public boolean over(War war)
    {
        return owed.isEmpty() && !championOwed(war) && IntStream.range(0, war.plan().size()).filter(war::yields).allMatch(territory ->
                since.getOrDefault(territory, 0) >= GateBalance.PAYS * GateBalance.PAYS_EVERY_SECONDS);
    }
}
