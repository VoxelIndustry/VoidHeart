package net.voxelindustry.voidheart.common.world.dungeon;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;

/**
 * The part of a wave a made creature brings in: a share of its placements, never less than one, taking placements made together, as a Legionary
 * pair, whole or not at all.
 */
public final class WaveShare
{
    private WaveShare()
    {
    }

    /**
     * @param groups the group of each placement in the wave, in order; placements sharing one come together
     * @param share  the part of the wave brought, from 0 to 1
     * @param seed   picks which groups, the same for the same creature and wave
     * @return the indices brought, in rising order
     */
    public static List<Integer> pick(List<Integer> groups, double share, long seed)
    {
        if (groups.isEmpty() || share <= 0)
            return List.of();
        int wanted = Math.max(1, (int) Math.round(groups.size() * Math.min(1, share)));

        var byGroup = new LinkedHashMap<Integer, List<Integer>>();
        for (int index = 0; index < groups.size(); index++)
            byGroup.computeIfAbsent(groups.get(index), group -> new ArrayList<>()).add(index);
        var order = new ArrayList<>(byGroup.values());
        Collections.shuffle(order, new Random(seed));

        var picked = new ArrayList<Integer>();
        for (var group : order)
        {
            if (picked.size() >= wanted)
                break;
            picked.addAll(group);
        }
        picked.sort(Integer::compare);
        return List.copyOf(picked);
    }

    /**
     * Each placement its own group, as a dungeon's are.
     */
    public static List<Integer> loose(int size)
    {
        var groups = new ArrayList<Integer>(size);
        for (int index = 0; index < size; index++)
            groups.add(index);
        return groups;
    }
}
