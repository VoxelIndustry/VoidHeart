package net.voxelindustry.voidheart.common.content.trawler.visitation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a visitation leaves to settle once the far side of it loads again: the anchors whose head was slain while they lay unloaded, and the maws of a
 * fallen Gyre's brood that lay unloaded as it fell. Kept in the dungeons level, each by the bubble it was left in, and gone once settled or once its bubble
 * closes.
 */
public final class VisitationLedger extends SavedData
{
    private static final Codec<Map<UUID, DungeonAddress>> BY_ID = Codec.unboundedMap(UUIDUtil.STRING_CODEC, DungeonAddress.CODEC);

    public static final Codec<VisitationLedger> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BY_ID.optionalFieldOf("slain", Map.of()).forGetter(ledger -> ledger.slain),
            BY_ID.optionalFieldOf("withering", Map.of()).forGetter(ledger -> ledger.withering)
    ).apply(instance, VisitationLedger::new));

    public static final SavedDataType<VisitationLedger> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "visitation_ledger"),
            VisitationLedger::new, CODEC, null);

    /** Anchors whose visitation's head was slain while they lay unloaded. */
    private final Map<UUID, DungeonAddress> slain     = new HashMap<>();
    /** Maws of a fallen Gyre's brood that lay unloaded as it fell. */
    private final Map<UUID, DungeonAddress> withering = new HashMap<>();

    public VisitationLedger()
    {
    }

    private VisitationLedger(Map<UUID, DungeonAddress> slain, Map<UUID, DungeonAddress> withering)
    {
        this.slain.putAll(slain);
        this.withering.putAll(withering);
    }

    /** @param level the dungeons level, where every visitation comes */
    public static VisitationLedger get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean isEmpty()
    {
        return slain.isEmpty() && withering.isEmpty();
    }

    /** That anchor's head was slain while the anchor lay unloaded: it learns so once it loads. */
    public void slainAway(UUID anchor, DungeonAddress address)
    {
        if (slain.put(anchor, address) == null)
            setDirty();
    }

    /** @return whether that anchor's head was slain while it lay unloaded, which it is now told and the ledger forgets */
    public boolean takeSlain(UUID anchor)
    {
        if (slain.isEmpty() || slain.remove(anchor) == null)
            return false;
        setDirty();
        return true;
    }

    /** That maw of a brood lay unloaded as its Gyre fell: it withers once it loads. */
    public void wither(UUID maw, DungeonAddress address)
    {
        if (withering.put(maw, address) == null)
            setDirty();
    }

    /** @return whether that maw is of a brood whose Gyre fell, so it withers now, and the ledger forgets it */
    public boolean takeWithering(UUID maw)
    {
        if (withering.isEmpty() || withering.remove(maw) == null)
            return false;
        setDirty();
        return true;
    }

    /** Forgets whatever was left in a bubble that has closed since, which nothing will load again. */
    public void forgetClosed(Predicate<DungeonAddress> open)
    {
        if (slain.values().removeIf(open.negate()) | withering.values().removeIf(open.negate()))
            setDirty();
    }
}
