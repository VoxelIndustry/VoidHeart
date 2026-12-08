package net.voxelindustry.voidheart.common.content.armillary;

import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * How many times each player's armillaries were set back to a new chart, for review. Armillaries are found nowhere by owner, so each one compares this
 * count with the one it last answered as it ticks, and those in unloaded chunks catch up when they load.
 */
public final class ArmillaryResets extends SavedData
{
    public static final Codec<ArmillaryResets> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT)
            .xmap(ArmillaryResets::new, resets -> resets.counts)
            .fieldOf("resets").codec();

    public static final SavedDataType<ArmillaryResets> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "armillary_resets"),
            ArmillaryResets::new,
            CODEC,
            null);

    private final Map<UUID, Integer> counts;

    public ArmillaryResets()
    {
        this(Map.of());
    }

    private ArmillaryResets(Map<UUID, Integer> counts)
    {
        this.counts = new HashMap<>(counts);
    }

    public static ArmillaryResets get(MinecraftServer server)
    {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public int of(UUID owner)
    {
        return counts.getOrDefault(owner, 0);
    }

    public int reset(UUID owner)
    {
        int count = of(owner) + 1;
        counts.put(owner, count);
        setDirty();
        return count;
    }
}
