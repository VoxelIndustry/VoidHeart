package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

/**
 * The Lamplighter's Snuffer, carried in the relic slot ({@link PilgrimRelics}): in the dark its carrier is shaded ({@link SnufferShade}), and creatures see
 * them only from a few blocks away. A creature looking for a target judges how far it sees one by the target's visibility, which the shade lowers
 * ({@code MixinLivingEntitySnufferShade}); one already hunting a shaded carrier from further off loses them here, its bell snuffing as it does. In light
 * they are seen as usual. Pilgrims, which know their halls, and a throne's sight, which is no creature's, see them all the same.
 */
public final class LamplightersSnuffer
{
    /** Smoke from the bell as a hunter loses the carrier. */
    private static final int SMOKE = 4;

    private LamplightersSnuffer()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(LamplightersSnuffer::tickServer);
    }

    public static boolean carries(Player player)
    {
        return PilgrimRelics.carries(player, VoidHeartItems.LAMPLIGHTERS_SNUFFER);
    }

    /** Whether a creature is a carrier shaded by the dark round them now. */
    public static boolean shaded(LivingEntity entity)
    {
        if (!(entity instanceof Player player) || player.isSpectator() || !carries(player))
            return false;
        var level = player.level();
        BlockPos feet = player.blockPosition();
        BlockPos head = BlockPos.containing(player.getEyePosition());
        return SnufferShade.shades(level.getMaxLocalRawBrightness(feet), level.getMaxLocalRawBrightness(head));
    }

    /** Whether a creature's sight of a shaded carrier is cut short: any mob but a pilgrim. */
    public static boolean dimmedFor(@Nullable Entity looker)
    {
        return looker instanceof Mob && !(looker instanceof Pilgrim);
    }

    /** How visible a target is to a looker, past what the game worked out: the shade's share of the looker's range if the target is shaded from it. */
    public static double visibility(LivingEntity target, @Nullable Entity looker)
    {
        if (!dimmedFor(looker) || !shaded(target))
            return 1;
        return SnufferShade.visibility(((Mob) looker).getAttributeValue(Attributes.FOLLOW_RANGE));
    }

    private static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % SnufferShade.LOOK_EVERY != 0)
            return;
        for (ServerPlayer player : server.getPlayerList().getPlayers())
        {
            if (shaded(player))
                loseHunters(player.level(), player);
        }
    }

    /** Every creature hunting a shaded carrier from further than the shade lets it see loses them. */
    private static void loseHunters(ServerLevel level, ServerPlayer carrier)
    {
        var around = carrier.getBoundingBox().inflate(SnufferShade.HUNTED_FROM);
        boolean lost = false;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, around, mob -> dimmedFor(mob) && hunts(mob, carrier)))
        {
            if (!SnufferShade.loses(mob.distanceToSqr(carrier)))
                continue;
            if (mob.getTarget() == carrier)
                mob.setTarget(null);
            if (mob.getBrain().isMemoryValue(MemoryModuleType.ATTACK_TARGET, carrier))
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            lost = true;
        }
        if (lost)
        {
            level.playSound(null, carrier.getX(), carrier.getY(), carrier.getZ(), VoidHeartSounds.LAMPLIGHTERS_SNUFFER_SHADE, SoundSource.PLAYERS, 0.6F,
                    0.9F + level.getRandom().nextFloat() * 0.2F);
            level.sendParticles(ParticleTypes.SMOKE, carrier.getX(), carrier.getY() + 0.9, carrier.getZ(), SMOKE, 0.15, 0.1, 0.15, 0.005);
        }
    }

    private static boolean hunts(Mob mob, Player carrier)
    {
        return mob.getTarget() == carrier || mob.getBrain().isMemoryValue(MemoryModuleType.ATTACK_TARGET, carrier);
    }
}
