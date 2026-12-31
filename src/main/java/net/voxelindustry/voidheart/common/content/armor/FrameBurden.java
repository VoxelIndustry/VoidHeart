package net.voxelindustry.voidheart.common.content.armor;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a Void Armor does to whatever its wearer mounts. A Large abomination's saddle bears it. Anything from outside the mod crunches under it, cries out if
 * it has a voice and throws its rider a moment later, unhurt. The mod's other mounts refuse it.
 */
public final class FrameBurden
{
    /** How long a mount holds up under the frame before it throws its rider, in ticks. */
    public static final int HOLDS_TICKS = 10;

    private FrameBurden()
    {
    }

    public static boolean bears(Entity vehicle)
    {
        return vehicle instanceof Abomination body && body.bearsFrame();
    }

    /** Whether a wearer gets on at all, if only to be thrown. */
    public static boolean mayMount(Entity vehicle, boolean force, boolean sendEvents)
    {
        // The game putting a rider back, as a client is told of one or a player logs in. Refused at login, it would delete the mount
        if (force && !sendEvents)
            return true;
        return bears(vehicle) || !force && !BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).getNamespace().equals(MODID);
    }

    /**
     * Works on whatever the wearer sits on, each tick.
     *
     * @param strained how many ticks it has held them
     * @return how many it has now
     */
    static int tick(ServerPlayer wearer, int strained)
    {
        var vehicle = wearer.getVehicle();
        if (vehicle == null)
            return 0;
        if (bears(vehicle))
        {
            // Its wings would go on drawing charge in the saddle
            var abilities = wearer.getAbilities();
            if (abilities.flying && !wearer.hasInfiniteMaterials())
            {
                abilities.flying = false;
                wearer.onUpdateAbilities();
            }
            return 0;
        }
        if (strained == 0)
        {
            wearer.level().playSound(null, vehicle.getX(), vehicle.getY(), vehicle.getZ(), VoidHeartSounds.FRAME_CRUNCH, SoundSource.PLAYERS, 1, 1);
            if (vehicle instanceof Mob mob)
                mob.playAmbientSound();
        }
        if (strained < HOLDS_TICKS)
            return strained + 1;
        wearer.stopRiding();
        return 0;
    }
}
