package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.world.shores.ShoresFolio;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What has befallen the pilgrims: for each dominion, whether its pilgrim has fallen and when, and which one stands in its hall; for each player, which
 * pilgrims they have seen fall, whose relics they have taken and whose they are still owed, and which of the atelier's maker's folios they have taken. The coast is one for the world, so it lives with the
 * overworld's data.
 */
public final class PilgrimState extends SavedData
{
    private record Dominion(boolean fallen, long fellAt, Optional<UUID> pilgrim)
    {
        static final Codec<Dominion> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("fallen", false).forGetter(Dominion::fallen),
                Codec.LONG.optionalFieldOf("fell_at", 0L).forGetter(Dominion::fellAt),
                UUIDUtil.STRING_CODEC.optionalFieldOf("pilgrim").forGetter(Dominion::pilgrim)
        ).apply(instance, Dominion::new));
    }

    private record Witness(UUID player, int seen, int relics, int owed, int folios)
    {
        static final Codec<Witness> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("player").forGetter(Witness::player),
                Codec.INT.optionalFieldOf("seen", 0).forGetter(Witness::seen),
                Codec.INT.optionalFieldOf("relics", 0).forGetter(Witness::relics),
                Codec.INT.optionalFieldOf("owed", 0).forGetter(Witness::owed),
                Codec.INT.optionalFieldOf("folios", 0).forGetter(Witness::folios)
        ).apply(instance, Witness::new));
    }

    private static final Codec<PilgrimState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Dominion.CODEC.listOf().optionalFieldOf("dominions", List.of()).forGetter(PilgrimState::dominions),
            Witness.CODEC.listOf().optionalFieldOf("witnesses", List.of()).forGetter(PilgrimState::witnesses)
    ).apply(instance, PilgrimState::new));

    public static final SavedDataType<PilgrimState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "shores_pilgrims"), PilgrimState::new,
            CODEC, null);

    private final boolean[] fallen  = new boolean[VoidShores.DOMINIONS];
    private final long[]    fellAt  = new long[VoidShores.DOMINIONS];
    private final UUID[]    pilgrim = new UUID[VoidShores.DOMINIONS];

    private static final int SEEN = 0, RELICS = 1, OWED = 2, FOLIOS = 3, MARKS = 4;

    private final Map<UUID, int[]> witnesses = new HashMap<>();

    public PilgrimState()
    {
    }

    private PilgrimState(List<Dominion> dominions, List<Witness> witnesses)
    {
        for (int dominion = 0; dominion < Math.min(dominions.size(), VoidShores.DOMINIONS); dominion++)
        {
            var saved = dominions.get(dominion);
            fallen[dominion] = saved.fallen();
            fellAt[dominion] = saved.fellAt();
            pilgrim[dominion] = saved.pilgrim().orElse(null);
        }
        for (var witness : witnesses)
            this.witnesses.put(witness.player(), new int[] { witness.seen(), witness.relics(), witness.owed(), witness.folios() });
    }

    private List<Dominion> dominions()
    {
        var dominions = new ArrayList<Dominion>();
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
            dominions.add(new Dominion(fallen[dominion], fellAt[dominion], Optional.ofNullable(pilgrim[dominion])));
        return dominions;
    }

    private List<Witness> witnesses()
    {
        var list = new ArrayList<Witness>();
        witnesses.forEach((player, marks) -> list.add(new Witness(player, marks[SEEN], marks[RELICS], marks[OWED], marks[FOLIOS])));
        return list;
    }

    public static PilgrimState get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** Whether a dominion's pilgrim stands, its throne watching and its muster sending waves. */
    public boolean stands(int dominion)
    {
        return !fallen[dominion];
    }

    /** Which dominions' pilgrims have fallen, a bit for each. */
    public int fallenMask()
    {
        int mask = 0;
        for (int dominion = 0; dominion < VoidShores.DOMINIONS; dominion++)
        {
            if (fallen[dominion])
                mask |= 1 << dominion;
        }
        return mask;
    }

    public long fellAt(int dominion)
    {
        return fellAt[dominion];
    }

    /** The pilgrim standing in a dominion's hall, if one has been raised there. */
    public @Nullable UUID pilgrim(int dominion)
    {
        return pilgrim[dominion];
    }

    public void setPilgrim(int dominion, @Nullable UUID id)
    {
        pilgrim[dominion] = id;
        setDirty();
    }

    /** A dominion's pilgrim falls: everyone who fought it saw it fall, and is owed its relic unless they took one before. */
    public void fall(int dominion, ShoresPilgrim kind, long now, Collection<UUID> fighters)
    {
        fallen[dominion] = true;
        fellAt[dominion] = now;
        pilgrim[dominion] = null;
        int bit = 1 << kind.ordinal();
        for (var fighter : fighters)
        {
            var marks = witnesses.computeIfAbsent(fighter, id -> new int[MARKS]);
            marks[SEEN] |= bit;
            if ((marks[RELICS] & bit) == 0)
                marks[OWED] |= bit;
        }
        setDirty();
    }

    /** A dominion's pilgrim re-forms, bound in the void: its throne watches again. */
    public void reform(int dominion)
    {
        fallen[dominion] = false;
        setDirty();
    }

    /** Whether a player has seen a pilgrim fall. */
    public boolean seen(UUID player, ShoresPilgrim kind)
    {
        var marks = witnesses.get(player);
        return marks != null && (marks[SEEN] & 1 << kind.ordinal()) != 0;
    }

    /** Which pilgrims a player has seen fall, a bit for each pilgrim's ordinal. */
    public int seenMask(UUID player)
    {
        var marks = witnesses.get(player);
        return marks == null ? 0 : marks[SEEN];
    }

    /** Marks a player as having seen a pilgrim fall without owing them its relic, for review. */
    public void see(UUID player, ShoresPilgrim kind)
    {
        witnesses.computeIfAbsent(player, id -> new int[MARKS])[SEEN] |= 1 << kind.ordinal();
        setDirty();
    }

    /** Whose relics a player is owed, a bit for each pilgrim's ordinal. */
    public int owed(UUID player)
    {
        var marks = witnesses.get(player);
        return marks == null ? 0 : marks[OWED];
    }

    /** Whether a player has taken a pilgrim's relic. */
    public boolean took(UUID player, ShoresPilgrim kind)
    {
        var marks = witnesses.get(player);
        return marks != null && (marks[RELICS] & 1 << kind.ordinal()) != 0;
    }

    /** A player takes the relic they were owed. */
    public void give(UUID player, ShoresPilgrim kind)
    {
        var marks = witnesses.computeIfAbsent(player, id -> new int[MARKS]);
        int bit = 1 << kind.ordinal();
        marks[RELICS] |= bit;
        marks[OWED] &= ~bit;
        setDirty();
    }

    /** Whether a player has taken a folio. */
    public boolean has(UUID player, ShoresFolio folio)
    {
        var marks = witnesses.get(player);
        return marks != null && (marks[FOLIOS] & 1 << folio.ordinal()) != 0;
    }

    /** A player takes a folio from where it lies, which they do only once: whether they had not taken it before. */
    public boolean take(UUID player, ShoresFolio folio)
    {
        var marks = witnesses.computeIfAbsent(player, id -> new int[MARKS]);
        int bit = 1 << folio.ordinal();
        if ((marks[FOLIOS] & bit) != 0)
            return false;
        marks[FOLIOS] |= bit;
        setDirty();
        return true;
    }

    /** Forgets what a player saw and took, for review. */
    public void forget(UUID player)
    {
        if (witnesses.remove(player) != null)
            setDirty();
    }
}
