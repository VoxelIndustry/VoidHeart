package net.voxelindustry.voidheart.common.content.palatine.wreck;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The disruption fields standing in each level, on the server and on each client, filed by whatever holds one up, a pylon the machines left or a planted
 * spike, for as long as it does. Inside one the halls' servants won't set foot nor strike, nothing of the halls kindles and the void's corruption holds.
 */
public final class DisruptionFields
{
    public record Field(Vec3 middle, double radius)
    {
        public boolean holds(Vec3 at)
        {
            return middle.distanceToSqr(at) <= radius * radius;
        }
    }

    private static final Map<Level, Map<Object, Field>> LEVELS = Collections.synchronizedMap(new WeakHashMap<>());

    private DisruptionFields()
    {
    }

    static void register()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LEVELS.clear());
    }

    static void file(Level level, Object holder, Vec3 middle, double radius)
    {
        var fields = LEVELS.computeIfAbsent(level, key -> new HashMap<>());
        var field = fields.get(holder);
        if (field == null || field.radius() != radius || !field.middle().equals(middle))
            fields.put(holder, new Field(middle, radius));
    }

    static void drop(Level level, Object holder)
    {
        var fields = LEVELS.get(level);
        if (fields != null)
            fields.remove(holder);
    }

    /** The field a place lies in, or null. */
    public static @Nullable Field at(Level level, Vec3 at)
    {
        var fields = LEVELS.get(level);
        if (fields == null || fields.isEmpty())
            return null;
        for (var field : fields.values())
        {
            if (field.holds(at))
                return field;
        }
        return null;
    }

    public static boolean holds(Level level, Vec3 at)
    {
        return at(level, at) != null;
    }

    /** Whether a creature stands inside one, where none of the halls' servants reaches it. */
    public static boolean shelters(@Nullable Entity entity)
    {
        return entity != null && holds(entity.level(), entity.position());
    }

    public static List<Field> in(Level level)
    {
        var fields = LEVELS.get(level);
        return fields == null ? List.of() : List.copyOf(fields.values());
    }
}
