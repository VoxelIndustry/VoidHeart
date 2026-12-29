package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.util.VoidVoice;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Whom the overgrowth spares for having planted it, until they strike one of its creatures or cut any of it. Whoever broke it once is never spared again.
 */
public class OvergrowthTruce extends SavedData
{
    private static final String BROKEN_KEY = "voidheart.overgrowth.truce.broken";

    public static final Codec<OvergrowthTruce> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.listOf().fieldOf("spared").forGetter(truce -> List.copyOf(truce.spared)),
            UUIDUtil.CODEC.listOf().fieldOf("broken").forGetter(truce -> List.copyOf(truce.broken))
    ).apply(instance, OvergrowthTruce::new));

    public static final SavedDataType<OvergrowthTruce> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "overgrowth_truce"),
            OvergrowthTruce::new, CODEC, null);

    private final Set<UUID> spared = new HashSet<>();
    private final Set<UUID> broken = new HashSet<>();

    public OvergrowthTruce()
    {
    }

    private OvergrowthTruce(List<UUID> spared, List<UUID> broken)
    {
        this.spared.addAll(spared);
        this.broken.addAll(broken);
    }

    public static OvergrowthTruce get(ServerLevel level)
    {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean spares(UUID player)
    {
        return spared.contains(player);
    }

    /** Spares a planter, unless they turned on it before. */
    public boolean spare(UUID planter)
    {
        if (broken.contains(planter) || !spared.add(planter))
            return false;
        setDirty();
        return true;
    }

    /** Ends the truce with a player who struck or cut it, telling them; nothing for one it never spared. */
    public void breaks(ServerPlayer player)
    {
        if (!spared.remove(player.getUUID()))
            return;
        broken.add(player.getUUID());
        setDirty();
        VoidVoice.whisper(player, BROKEN_KEY);
    }

    /** Forgets a player altogether, for review. */
    public void forget(UUID player)
    {
        if (spared.remove(player) | broken.remove(player))
            setDirty();
    }
}
