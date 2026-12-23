package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Which potted plants each player has standing, the oldest first, kept in the overworld's saved data. Any other they set wilts where it stands, the next
 * time it is loaded if it isn't now.
 */
public final class GlebePots extends SavedData
{
    private static final Codec<Map<UUID, List<UUID>>> STANDING = Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.CODEC.listOf());

    public static final SavedDataType<GlebePots> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "glebe_pots"),
            GlebePots::new,
            STANDING.xmap(GlebePots::new, pots -> pots.standing),
            null);

    private final Map<UUID, List<UUID>> standing = new HashMap<>();

    public GlebePots()
    {
        this(Map.of());
    }

    private GlebePots(Map<UUID, List<UUID>> standing)
    {
        standing.forEach((owner, pots) -> this.standing.put(owner, new ArrayList<>(pots)));
    }

    public static GlebePots get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** A player's standing pots, the oldest first. */
    public List<UUID> standing(UUID owner)
    {
        return List.copyOf(standing.getOrDefault(owner, List.of()));
    }

    public boolean stands(UUID owner, UUID pot)
    {
        return standing.getOrDefault(owner, List.of()).contains(pot);
    }

    /** @return the pot that has to wilt for this one to stand, or null while there is room */
    public @Nullable UUID set(UUID owner, UUID pot)
    {
        var pots = standing.computeIfAbsent(owner, any -> new ArrayList<>());
        pots.remove(pot);
        pots.add(pot);
        setDirty();
        return pots.size() > GlebeBalance.POTS_STANDING ? pots.removeFirst() : null;
    }

    /** Lets a pot go that was taken up, broken or spent. */
    public void gone(UUID owner, UUID pot)
    {
        var pots = standing.get(owner);
        if (pots == null || !pots.remove(pot))
            return;
        if (pots.isEmpty())
            standing.remove(owner);
        setDirty();
    }
}
