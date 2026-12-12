package net.voxelindustry.voidheart.common.content.trawler;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The last anchor each crown made, so an older one set in a bubble knows it is dead while its crown lies unloaded. */
public final class AnchorSerials extends SavedData
{
    private static final Codec<AnchorSerials> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT)
            .xmap(AnchorSerials::new, serials -> Map.copyOf(serials.last));

    public static final SavedDataType<AnchorSerials> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "anchor_serials"), AnchorSerials::new,
            CODEC, null);

    private final Map<UUID, Integer> last = new HashMap<>();

    private AnchorSerials()
    {
    }

    private AnchorSerials(Map<UUID, Integer> last)
    {
        this.last.putAll(last);
    }

    public static AnchorSerials get(MinecraftServer server)
    {
        return VoidDungeons.level(server).getDataStorage().computeIfAbsent(TYPE);
    }

    public void made(UUID crown, int serial)
    {
        last.put(crown, serial);
        setDirty();
    }

    public void forget(UUID crown)
    {
        if (last.remove(crown) != null)
            setDirty();
    }

    /** Whether its crown still stands and has made no anchor since; one no crown made, from a command, answers to nothing and is never stale. */
    public boolean isCurrent(AnchorCharge charge)
    {
        return charge.crown().map(crown -> Integer.valueOf(charge.serial()).equals(last.get(crown))).orElse(true);
    }
}
