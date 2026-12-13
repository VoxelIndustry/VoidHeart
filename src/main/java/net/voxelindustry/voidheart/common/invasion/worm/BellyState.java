package net.voxelindustry.voidheart.common.invasion.worm;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.world.belly.BellyAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Every worm a breach sent out and its belly, kept with the dungeons' dimension: which worm each belly belongs to, where that worm was last seen, how
 * far its end has gone and who fought it; for each breach, when its next worm may come; and what fighters away at a worm's end are still owed. A belly's index is its place in this list, and is never
 * given twice.
 */
public final class BellyState extends SavedData
{
    /**
     * One worm and its belly.
     */
    public static final class Belly
    {
        static final Codec<Belly> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("worm").forGetter(b -> b.worm),
                Codec.LONG.optionalFieldOf("node", 0L).forGetter(b -> b.node),
                Codec.LONG.optionalFieldOf("instance", 0L).forGetter(b -> b.instance),
                Codec.BOOL.optionalFieldOf("sea", false).forGetter(b -> b.sea),
                GlobalPos.CODEC.optionalFieldOf("seen").forGetter(b -> Optional.ofNullable(b.seen)),
                Codec.BOOL.optionalFieldOf("heart_broken", false).forGetter(b -> b.heartBroken),
                Codec.BOOL.optionalFieldOf("worm_dead", false).forGetter(b -> b.wormDead),
                GlobalPos.CODEC.optionalFieldOf("maw").forGetter(b -> Optional.ofNullable(b.maw)),
                Codec.FLOAT.optionalFieldOf("maw_yaw", 0F).forGetter(b -> b.mawYaw),
                Codec.LONG.optionalFieldOf("portal_until", 0L).forGetter(b -> b.portalUntil),
                UUIDUtil.CODEC.listOf().optionalFieldOf("fighters", List.of()).forGetter(b -> List.copyOf(b.fighters)),
                Codec.BOOL.optionalFieldOf("rewarded", false).forGetter(b -> b.rewarded)
        ).apply(instance, Belly::new));

        private final UUID    worm;
        private final long    node;
        private final long    instance;
        private final boolean sea;
        private @Nullable GlobalPos seen;
        private boolean heartBroken;
        private boolean wormDead;
        private @Nullable GlobalPos maw;
        private float   mawYaw;
        private long    portalUntil;
        private final Set<UUID> fighters = new LinkedHashSet<>();
        private boolean rewarded;

        Belly(UUID worm, long node, long instance, boolean sea, Optional<GlobalPos> seen, boolean heartBroken, boolean wormDead, Optional<GlobalPos> maw,
              float mawYaw, long portalUntil, List<UUID> fighters, boolean rewarded)
        {
            this.worm = worm;
            this.node = node;
            this.instance = instance;
            this.sea = sea;
            this.seen = seen.orElse(null);
            this.heartBroken = heartBroken;
            this.wormDead = wormDead;
            this.maw = maw.orElse(null);
            this.mawYaw = mawYaw;
            this.portalUntil = portalUntil;
            this.fighters.addAll(fighters);
            this.rewarded = rewarded;
        }

        public UUID worm()
        {
            return worm;
        }

        public long node()
        {
            return node;
        }

        public long instance()
        {
            return instance;
        }

        public boolean sea()
        {
            return sea;
        }

        /** Where the worm was last seen outside, or where it died. */
        public @Nullable GlobalPos seen()
        {
            return seen;
        }

        /** Whether its heart no longer beats, so the belly holds nobody. */
        public boolean heartBroken()
        {
            return heartBroken;
        }

        public boolean wormDead()
        {
            return wormDead;
        }

        /** Where the cadaver's maw lies, through which its portal leads in, once the worm is dead. */
        public @Nullable GlobalPos maw()
        {
            return maw;
        }

        public float mawYaw()
        {
            return mawYaw;
        }

        /** The overworld's game time at which its portals close, or 0 before they open. */
        public long portalUntil()
        {
            return portalUntil;
        }

        public boolean portalsOpen(long now)
        {
            return portalUntil != 0 && now < portalUntil;
        }

        public Set<UUID> fighters()
        {
            return fighters;
        }

        public boolean rewarded()
        {
            return rewarded;
        }

        /** Whether it is over: worm and heart both dead. */
        public boolean over()
        {
            return heartBroken && wormDead;
        }
    }

    private record Next(long instance, long at)
    {
        static final Codec<Next> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("instance").forGetter(Next::instance),
                Codec.LONG.fieldOf("at").forGetter(Next::at)
        ).apply(instance, Next::new));
    }

    private record Owed(UUID player, int clots)
    {
        static final Codec<Owed> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("player").forGetter(Owed::player),
                Codec.INT.fieldOf("clots").forGetter(Owed::clots)
        ).apply(instance, Owed::new));
    }

    public static final Codec<BellyState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Belly.CODEC.listOf().optionalFieldOf("bellies", List.of()).forGetter(state -> state.bellies),
            Next.CODEC.listOf().optionalFieldOf("next", List.of()).forGetter(state -> state.next.entrySet().stream().map(e -> new Next(e.getKey(), e.getValue())).toList()),
            Owed.CODEC.listOf().optionalFieldOf("owed", List.of()).forGetter(state -> state.owed.entrySet().stream().map(e -> new Owed(e.getKey(), e.getValue())).toList())
    ).apply(instance, BellyState::new));

    public static final SavedDataType<BellyState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "bellies"), BellyState::new, CODEC, null);

    private final List<Belly>     bellies;
    private final Map<Long, Long> next = new HashMap<>();
    private final Map<UUID, Integer> owed = new HashMap<>();

    public BellyState()
    {
        bellies = new ArrayList<>();
    }

    private BellyState(List<Belly> bellies, List<Next> next, List<Owed> owed)
    {
        this.bellies = new ArrayList<>(bellies);
        for (var entry : next)
            this.next.put(entry.instance(), entry.at());
        for (var entry : owed)
            this.owed.merge(entry.player(), entry.clots(), Integer::sum);
    }

    public static BellyState get(MinecraftServer server)
    {
        return VoidDungeons.level(server).getDataStorage().computeIfAbsent(TYPE);
    }

    /** @return the index of a new worm's belly, or -1 once every place in the dimension's row is taken */
    public int add(UUID worm, long node, long instance, boolean sea, GlobalPos seen)
    {
        if (bellies.size() > BellyAddress.MAX_INDEX)
            return -1;
        bellies.add(new Belly(worm, node, instance, sea, Optional.of(seen), false, false, Optional.empty(), 0, 0, List.of(), false));
        setDirty();
        return bellies.size() - 1;
    }

    public @Nullable Belly get(int index)
    {
        return index >= 0 && index < bellies.size() ? bellies.get(index) : null;
    }

    public int size()
    {
        return bellies.size();
    }

    /** @return the index of a breach's worm still alive, or -1 */
    public int livingOf(long instance)
    {
        for (int i = bellies.size() - 1; i >= 0; i--)
        {
            var belly = bellies.get(i);
            if (belly.instance == instance && !belly.wormDead)
                return i;
        }
        return -1;
    }

    /** @return when a breach's next worm may come out, or 0 if it may now */
    public long nextWormAt(long instance)
    {
        return next.getOrDefault(instance, 0L);
    }

    public void seen(int index, GlobalPos where)
    {
        var belly = get(index);
        if (belly != null && !where.equals(belly.seen))
        {
            belly.seen = where;
            setDirty();
        }
    }

    public void fought(int index, Set<UUID> players)
    {
        var belly = get(index);
        if (belly != null && belly.fighters.addAll(players))
            setDirty();
    }

    public void breakHeart(int index)
    {
        var belly = get(index);
        if (belly != null && !belly.heartBroken)
        {
            belly.heartBroken = true;
            setDirty();
        }
    }

    /**
     * The worm died outside, or its heart broke and it will as it next loads: the next of its breach's worms comes after the rest, and its portals
     * open for a while.
     */
    public void wormDied(int index, GlobalPos maw, float mawYaw, long now)
    {
        var belly = get(index);
        if (belly == null || belly.wormDead)
            return;
        belly.wormDead = true;
        belly.maw = maw;
        belly.mawYaw = mawYaw;
        belly.seen = maw;
        belly.portalUntil = now + JormungandrBalance.PORTAL_TICKS;
        next.put(belly.instance, now + JormungandrBalance.RESPAWN_TICKS);
        setDirty();
    }

    /** The worm whose heart broke while it lay unloaded has now died where it lay: its maw is there. */
    public void moveMaw(int index, GlobalPos maw, float mawYaw)
    {
        var belly = get(index);
        if (belly == null)
            return;
        belly.maw = maw;
        belly.mawYaw = mawYaw;
        belly.seen = maw;
        setDirty();
    }

    public void rewarded(int index)
    {
        var belly = get(index);
        if (belly != null && !belly.rewarded)
        {
            belly.rewarded = true;
            setDirty();
        }
    }

    /** A fighter was away when a worm they fought came to its end: they are owed its clot and its litany when they come back. */
    public void owe(UUID player)
    {
        owed.merge(player, 1, Integer::sum);
        setDirty();
    }

    /** @return how many worms' clots a player is owed, now theirs to be paid, or 0 */
    public int takeOwed(UUID player)
    {
        Integer clots = owed.remove(player);
        if (clots == null)
            return 0;
        setDirty();
        return clots;
    }

    /** Lets a review run a breach's next worm at once. */
    public void forgetWait(long instance)
    {
        if (next.remove(instance) != null)
            setDirty();
    }

    /** Lets a review fight a belly again: its worm and heart alive, its portals shut. Does nothing to the world, which a command has to put back. */
    public void reset(int index)
    {
        var belly = get(index);
        if (belly == null)
            return;
        belly.heartBroken = false;
        belly.wormDead = false;
        belly.maw = null;
        belly.portalUntil = 0;
        belly.rewarded = false;
        belly.fighters.clear();
        setDirty();
    }
}
