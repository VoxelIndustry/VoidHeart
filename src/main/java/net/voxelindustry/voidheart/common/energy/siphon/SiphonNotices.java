package net.voxelindustry.voidheart.common.energy.siphon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusBridge;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The notice of every bridge of the Daedalus drawn on so far. It belongs to the bridge rather than to a siphon, so every siphon on a bridge shares it and
 * taking one down and setting it back clears nothing.
 */
public final class SiphonNotices extends SavedData
{
    private record Saved(long banked, List<UUID> climbed)
    {
        private static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("banked").forGetter(Saved::banked),
                UUIDUtil.CODEC.listOf().optionalFieldOf("climbed", List.of()).forGetter(Saved::climbed)
        ).apply(instance, Saved::new));

        private static Saved of(SiphonNotice notice)
        {
            return new Saved(notice.banked(), List.copyOf(notice.standing()));
        }

        private SiphonNotice restore()
        {
            var notice = new SiphonNotice();
            notice.setBanked(banked);
            climbed.forEach(notice::climbed);
            return notice;
        }
    }

    static final Codec<SiphonNotices> CODEC = Codec.unboundedMap(Codec.STRING, Saved.CODEC).xmap(SiphonNotices::new, SiphonNotices::save);

    public static final SavedDataType<SiphonNotices> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "siphon_notices"),
            SiphonNotices::new,
            CODEC,
            null);

    private final Map<String, SiphonNotice> bridges = new HashMap<>();

    public SiphonNotices()
    {
    }

    private SiphonNotices(Map<String, Saved> saved)
    {
        saved.forEach((bridge, notice) -> bridges.put(bridge, notice.restore()));
    }

    private Map<String, Saved> save()
    {
        var saved = new HashMap<String, Saved>();
        bridges.forEach((bridge, notice) ->
        {
            if (notice.banked() > 0 || !notice.standing().isEmpty())
                saved.put(bridge, Saved.of(notice));
        });
        return saved;
    }

    public static SiphonNotices get(MinecraftServer server)
    {
        return VoidDaedalus.level(server).getDataStorage().computeIfAbsent(TYPE);
    }

    /**
     * The notice of a bridge. Call {@link #setDirty()} after changing it.
     */
    public SiphonNotice of(DaedalusBridge bridge)
    {
        return bridges.computeIfAbsent(bridge.from().x() + "," + bridge.from().z() + "," + bridge.direction() + "," + bridge.cell(), _ -> new SiphonNotice());
    }

    /**
     * A wave's mob lowers the notice of the bridge it climbed onto wherever and however it dies.
     */
    static void onDeath(LivingEntity entity, DamageSource source)
    {
        if (!(entity.level() instanceof ServerLevel level) || !entity.entityTags().contains(DeepSiphonTile.WAVE_TAG))
            return;
        var notices = get(level.getServer());
        for (var notice : notices.bridges.values())
        {
            if (notice.slain(entity.getUUID()))
            {
                notices.setDirty();
                return;
            }
        }
    }
}
