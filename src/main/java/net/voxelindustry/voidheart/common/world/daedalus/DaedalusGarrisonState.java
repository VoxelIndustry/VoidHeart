package net.voxelindustry.voidheart.common.world.daedalus;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * How much of each garrison has fallen, so that its strongbox knows when to open. Each of a garrison's mobs carries a tag naming its district and
 * garrison, and its death counts here wherever it falls. How many stood in the first place is worked out again from the plan
 * ({@link DaedalusMobSpawner#standing}), so nothing about generation needs saving. Only garrisons that lost someone keep anything saved.
 */
public final class DaedalusGarrisonState extends SavedData
{
    private static final String TAG_PREFIX = "voidheart_garrison/";

    public static final Codec<DaedalusGarrisonState> CODEC = Codec.unboundedMap(Codec.STRING, Codec.INT)
            .xmap(DaedalusGarrisonState::new, state -> state.fallen);

    public static final SavedDataType<DaedalusGarrisonState> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(MODID, "daedalus_garrisons"),
            DaedalusGarrisonState::new,
            CODEC,
            null);

    private final Map<String, Integer> fallen;

    public DaedalusGarrisonState()
    {
        this(Map.of());
    }

    private DaedalusGarrisonState(Map<String, Integer> fallen)
    {
        this.fallen = new HashMap<>(fallen);
    }

    public static DaedalusGarrisonState get(MinecraftServer server)
    {
        return VoidDaedalus.level(server).getDataStorage().computeIfAbsent(TYPE);
    }

    /**
     * The tag a garrison's mob carries.
     */
    public static String tag(DistrictPos district, int garrison)
    {
        return TAG_PREFIX + key(district, garrison);
    }

    /**
     * @return the tag naming the garrison a mob stands in, or null for a mob of none
     */
    public static @org.jspecify.annotations.Nullable String garrisonOf(net.minecraft.world.entity.Entity entity)
    {
        for (var tag : entity.entityTags())
        {
            if (tag.startsWith(TAG_PREFIX))
                return tag;
        }
        return null;
    }

    public int fallen(DistrictPos district, int garrison)
    {
        return fallen.getOrDefault(key(district, garrison), 0);
    }

    public void fall(DistrictPos district, int garrison, int mobs)
    {
        fallen.merge(key(district, garrison), mobs, Integer::sum);
        setDirty();
    }

    public static void onDeath(LivingEntity entity, DamageSource source)
    {
        if (!(entity instanceof Mob) || !(entity.level() instanceof ServerLevel level))
            return;
        for (var tag : entity.entityTags())
        {
            if (!tag.startsWith(TAG_PREFIX))
                continue;
            var parts = tag.substring(TAG_PREFIX.length()).split(",");
            if (parts.length != 3)
                return;
            try
            {
                var district = new DistrictPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
                get(level.getServer()).fall(district, Integer.parseInt(parts[2]), 1);
            } catch (NumberFormatException ignored)
            {
                // Not one of ours after all
            }
            return;
        }
    }

    private static String key(DistrictPos district, int garrison)
    {
        return district.x() + "," + district.z() + "," + garrison;
    }
}
