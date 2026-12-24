package net.voxelindustry.voidheart.common.content.palatine.boss;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What has befallen the bosses of the palatine halls: when each last fell, and for each player which they have seen fall, which still owe them a weapon, which
 * weapons they have been given and how many warp shards wait for them. The halls are one for the world, so it lives with the overworld's data.
 */
public final class PalatineBossState extends SavedData
{
    private record Witness(UUID player, int seen, int owed, int weapons, int shards)
    {
        static final Codec<Witness> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("player").forGetter(Witness::player),
                Codec.INT.optionalFieldOf("seen", 0).forGetter(Witness::seen),
                Codec.INT.optionalFieldOf("owed", 0).forGetter(Witness::owed),
                Codec.INT.optionalFieldOf("weapons", 0).forGetter(Witness::weapons),
                Codec.INT.optionalFieldOf("shards", 0).forGetter(Witness::shards)
        ).apply(instance, Witness::new));
    }

    private static final Witness NONE = new Witness(new UUID(0, 0), 0, 0, 0, 0);

    private static final Codec<PalatineBossState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(PalatineBoss.CODEC, Codec.LONG).optionalFieldOf("fell_at", Map.of()).forGetter(state -> Map.copyOf(state.fellAt)),
            Witness.CODEC.listOf().optionalFieldOf("witnesses", List.of()).forGetter(state -> new ArrayList<>(state.witnesses.values()))
    ).apply(instance, PalatineBossState::new));

    public static final SavedDataType<PalatineBossState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "palatine_bosses"), PalatineBossState::new,
            CODEC, null);

    private final Map<PalatineBoss, Long> fellAt = new EnumMap<>(PalatineBoss.class);
    private final Map<UUID, Witness> witnesses = new HashMap<>();

    public PalatineBossState()
    {
    }

    private PalatineBossState(Map<PalatineBoss, Long> fellAt, List<Witness> witnesses)
    {
        this.fellAt.putAll(fellAt);
        for (var witness : witnesses)
            this.witnesses.put(witness.player(), witness);
    }

    public static PalatineBossState get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private Witness of(UUID player)
    {
        return witnesses.getOrDefault(player, NONE);
    }

    private void put(UUID player, int seen, int owed, int weapons, int shards)
    {
        witnesses.put(player, new Witness(player, seen, owed, weapons, shards));
        setDirty();
    }

    /** How long a boss still stays away after its last fall, 0 for one that may be called. */
    public long awayFor(PalatineBoss boss, long now, long returnTicks)
    {
        var fell = fellAt.get(boss);
        // The clock may have been set back since
        return fell == null || now < fell ? 0 : Math.max(0, fell + returnTicks - now);
    }

    /** A boss falls: everyone who fought it saw it, and the first time is owed a weapon for it. */
    public void fall(PalatineBoss boss, long now, Collection<UUID> fighters, boolean arms, int shards)
    {
        fellAt.put(boss, now);
        for (var fighter : fighters)
        {
            var witness = of(fighter);
            boolean first = (witness.seen() & boss.bit()) == 0;
            put(fighter, witness.seen() | boss.bit(), arms && first ? witness.owed() | boss.bit() : witness.owed(), witness.weapons(), witness.shards() + shards);
        }
        setDirty();
    }

    /** Lets a boss be called again at once. */
    public void recall(PalatineBoss boss)
    {
        fellAt.remove(boss);
        setDirty();
    }

    public boolean saw(UUID player, PalatineBoss boss)
    {
        return (of(player).seen() & boss.bit()) != 0;
    }

    public boolean owes(UUID player, PalatineBoss boss)
    {
        return (of(player).owed() & boss.bit()) != 0;
    }

    /** Whether a boss still owes anybody a weapon. */
    public boolean owesAnyone(PalatineBoss boss)
    {
        return witnesses.values().stream().anyMatch(witness -> (witness.owed() & boss.bit()) != 0);
    }

    /** Whether a player has been given one of the weapons, by its place among them. */
    public boolean given(UUID player, int weapon)
    {
        return (of(player).weapons() & 1 << weapon) != 0;
    }

    public void give(UUID player, PalatineBoss boss, int weapon)
    {
        var witness = of(player);
        put(player, witness.seen(), witness.owed() & ~boss.bit(), witness.weapons() | 1 << weapon, witness.shards());
    }

    /** Takes the shards that wait for a player. */
    public int takeShards(UUID player)
    {
        var witness = of(player);
        if (witness.shards() > 0)
            put(player, witness.seen(), witness.owed(), witness.weapons(), 0);
        return witness.shards();
    }

    /** Forgets all a player saw and was given. */
    public void forget(UUID player)
    {
        witnesses.remove(player);
        setDirty();
    }
}
