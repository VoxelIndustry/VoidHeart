package net.voxelindustry.voidheart.common.content.shores.banner;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Which Covenant Banner each player has standing, kept in the overworld's saved data; any other they planted furls the next time it is loaded. */
public final class CovenantBanners extends SavedData
{
    private static final Codec<Map<UUID, UUID>> STANDING = Codec.unboundedMap(UUIDUtil.STRING_CODEC, UUIDUtil.CODEC);

    public static final SavedDataType<CovenantBanners> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "covenant_banners"),
            CovenantBanners::new,
            STANDING.xmap(CovenantBanners::new, banners -> banners.standing),
            null);

    private final Map<UUID, UUID> standing;

    public CovenantBanners()
    {
        this(Map.of());
    }

    private CovenantBanners(Map<UUID, UUID> standing)
    {
        this.standing = new HashMap<>(standing);
    }

    public static CovenantBanners get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public @Nullable UUID standing(UUID owner)
    {
        return standing.get(owner);
    }

    public boolean stands(UUID owner, UUID banner)
    {
        return banner.equals(standing.get(owner));
    }

    /** @return the banner it replaces, or null */
    public @Nullable UUID plant(UUID owner, UUID banner)
    {
        setDirty();
        return standing.put(owner, banner);
    }

    public void taken(UUID owner, UUID banner)
    {
        if (standing.remove(owner, banner))
            setDirty();
    }
}
