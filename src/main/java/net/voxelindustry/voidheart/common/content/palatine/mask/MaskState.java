package net.voxelindustry.voidheart.common.content.palatine.mask;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Whose masks each player has been given and whose they are still owed, so each leaves them one only once. Kept with the overworld's data. */
public final class MaskState extends SavedData
{
    private record Bearer(UUID player, int given, int owed)
    {
        static final Codec<Bearer> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("player").forGetter(Bearer::player),
                Codec.INT.optionalFieldOf("given", 0).forGetter(Bearer::given),
                Codec.INT.optionalFieldOf("owed", 0).forGetter(Bearer::owed)
        ).apply(instance, Bearer::new));
    }

    private static final Codec<MaskState> CODEC = Bearer.CODEC.listOf().optionalFieldOf("bearers", List.of()).codec().xmap(MaskState::new, MaskState::bearers);

    public static final SavedDataType<MaskState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "palatine_masks"), MaskState::new, CODEC, null);

    private static final int GIVEN = 0, OWED = 1;

    private final Map<UUID, int[]> players = new HashMap<>();

    public MaskState()
    {
    }

    private MaskState(List<Bearer> saved)
    {
        saved.forEach(bearer -> players.put(bearer.player(), new int[] { bearer.given(), bearer.owed() }));
    }

    private List<Bearer> bearers()
    {
        var list = new ArrayList<Bearer>();
        players.forEach((player, marks) -> list.add(new Bearer(player, marks[GIVEN], marks[OWED])));
        return list;
    }

    public static MaskState get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** A keeper fell: each of those who fought it is owed its mask unless they were given one before. */
    public void owe(Collection<UUID> fighters, KeeperMask mask)
    {
        for (var fighter : fighters)
        {
            var marks = players.computeIfAbsent(fighter, id -> new int[2]);
            if ((marks[GIVEN] & mask.bit()) == 0)
                marks[OWED] |= mask.bit();
        }
        setDirty();
    }

    public boolean owes(UUID player)
    {
        var marks = players.get(player);
        return marks != null && marks[OWED] != 0;
    }

    /** The masks a player is owed, which count as given from now on. */
    public List<KeeperMask> give(UUID player)
    {
        var given = new ArrayList<KeeperMask>();
        var marks = players.get(player);
        if (marks == null)
            return given;
        for (var mask : KeeperMask.values())
        {
            if ((marks[OWED] & mask.bit()) != 0)
                given.add(mask);
        }
        marks[GIVEN] |= marks[OWED];
        marks[OWED] = 0;
        setDirty();
        return given;
    }

    /** Forgets what a player was given, for review. */
    public void forget(UUID player)
    {
        if (players.remove(player) != null)
            setDirty();
    }
}
