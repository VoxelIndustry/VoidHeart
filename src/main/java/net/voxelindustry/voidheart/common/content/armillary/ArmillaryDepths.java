package net.voxelindustry.voidheart.common.content.armillary;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * How far down each player's armillaries can feel, kept with the player rather than the core so a broken or moved armillary loses nothing. A chart only
 * makes out the shallows at first, and feels one depth further down once its owner has opened enough bubbles at the deepest depth it reaches. Past the
 * deepest bubbles lies the strata.
 */
public final class ArmillaryDepths extends SavedData
{
    private static final int DEPTHS = DungeonAddress.MAX_DIFFICULTY - DungeonAddress.MIN_DIFFICULTY + 1;
    /** The reach at which the strata under the deepest bubbles is felt. */
    public static final int STRATA_REACH = DEPTHS + 1;

    public static final Codec<ArmillaryDepths> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT.listOf())
            .xmap(ArmillaryDepths::new, depths -> depths.opened)
            .fieldOf("opened").codec();

    public static final SavedDataType<ArmillaryDepths> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "armillary_depths"),
            ArmillaryDepths::new,
            CODEC,
            null);

    /** Bubbles opened at each depth, shallowest first. */
    private final Map<UUID, List<Integer>> opened;

    public ArmillaryDepths()
    {
        this(Map.of());
    }

    private ArmillaryDepths(Map<UUID, List<Integer>> opened)
    {
        this.opened = new HashMap<>();
        opened.forEach((player, counts) -> this.opened.put(player, new ArrayList<>(counts)));
    }

    public static ArmillaryDepths get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /**
     * How many depths down a chart can feel, from 1 for the shallows alone to {@link #STRATA_REACH} once the strata is felt.
     *
     * @param opened bubbles opened at each depth, shallowest first
     * @param needed openings at a depth that let the chart feel the next one
     */
    public static int reach(List<Integer> opened, int needed)
    {
        int reach = 1;
        while (reach < STRATA_REACH && reach <= opened.size() && opened.get(reach - 1) >= needed)
            reach++;
        return reach;
    }

    public int reachOf(UUID player, int needed)
    {
        return reach(opened.getOrDefault(player, List.of()), needed);
    }

    public int openedAt(UUID player, int difficulty)
    {
        var counts = opened.getOrDefault(player, List.of());
        int depth = difficulty - DungeonAddress.MIN_DIFFICULTY;
        return depth >= 0 && depth < counts.size() ? counts.get(depth) : 0;
    }

    /**
     * Counts a bubble the player opened.
     */
    public void opened(UUID player, int difficulty)
    {
        int depth = difficulty - DungeonAddress.MIN_DIFFICULTY;
        if (depth < 0 || depth >= DEPTHS)
            return;
        var counts = countsOf(player);
        counts.set(depth, counts.get(depth) + 1);
        setDirty();
    }

    /**
     * Lets the player's charts feel down to at least this reach, as if enough had been opened on the way. For charts that went deep before depth was
     * earned by openings, and for tests.
     */
    public void grantReach(UUID player, int reach, int needed)
    {
        var counts = countsOf(player);
        for (int depth = 0; depth < Math.min(reach - 1, DEPTHS); depth++)
            counts.set(depth, Math.max(counts.get(depth), needed));
        setDirty();
    }

    public void clear(UUID player)
    {
        if (opened.remove(player) != null)
            setDirty();
    }

    private List<Integer> countsOf(UUID player)
    {
        var counts = opened.computeIfAbsent(player, key -> new ArrayList<>());
        while (counts.size() < DEPTHS)
            counts.add(0);
        return counts;
    }
}
