package net.voxelindustry.voidheart.common.content.underway;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The chaff hanging in each level, which the Underway's eyes can't see through and its Marshal can't mark through. Not saved: chaff only hangs a few
 * seconds.
 */
public final class JamFields
{
    private static final Map<ResourceKey<Level>, List<JamField>> FIELDS = new HashMap<>();
    /** How often the chaff glints. */
    private static final int GLINT_EVERY = 2;

    private JamFields()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(JamFields::tick);
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPED.register(server -> FIELDS.clear());
    }

    /** Lets chaff out round a place. */
    public static void deploy(ServerLevel level, Vec3 at)
    {
        FIELDS.computeIfAbsent(level.dimension(), any -> new ArrayList<>())
                .add(new JamField(at.x, at.y, at.z, SecurityBalance.JAM_RADIUS, level.getGameTime() + SecurityBalance.JAM_TICKS));
    }

    /** @return whether chaff hangs round that entity */
    public static boolean hides(ServerLevel level, Entity entity)
    {
        var fields = FIELDS.get(level.dimension());
        if (fields == null)
            return false;
        var at = entity.getBoundingBox().getCenter();
        long time = level.getGameTime();
        for (var field : fields)
        {
            if (field.covers(at.x, at.y, at.z, time))
                return true;
        }
        return false;
    }

    /** @return whether chaff hangs anywhere along a line of sight, either end inside */
    public static boolean blinds(ServerLevel level, Vec3 from, Vec3 to)
    {
        var fields = FIELDS.get(level.dimension());
        if (fields == null)
            return false;
        long time = level.getGameTime();
        for (var field : fields)
        {
            if (field.blinds(from.x, from.y, from.z, to.x, to.y, to.z, time))
                return true;
        }
        return false;
    }

    private static void tick(ServerLevel level)
    {
        var fields = FIELDS.get(level.dimension());
        if (fields == null)
            return;
        long time = level.getGameTime();
        fields.removeIf(field -> !field.hangs(time));
        if (fields.isEmpty())
        {
            FIELDS.remove(level.dimension());
            return;
        }
        if (time % GLINT_EVERY != 0)
            return;
        var random = level.getRandom();
        var foil = new ItemParticleOption(ParticleTypes.ITEM, UnderwayTools.JAMMING_SPOOL);
        for (var field : fields)
        {
            // Foil scraps drifting down through the ball, sparks where they brush
            for (int i = 0; i < 16; i++)
            {
                double r = field.radius() * Math.cbrt(random.nextDouble());
                double theta = random.nextDouble() * Math.PI * 2;
                double phi = Math.acos(2 * random.nextDouble() - 1);
                double x = field.x() + r * Math.sin(phi) * Math.cos(theta);
                double y = field.y() + r * Math.cos(phi) * 0.6;
                double z = field.z() + r * Math.sin(phi) * Math.sin(theta);
                level.sendParticles(foil, x, y, z, 1, 0.05, 0.02, 0.05, 0.01);
                if (random.nextInt(3) == 0)
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, 1, 0.1, 0.1, 0.1, 0.02);
            }
        }
    }
}
