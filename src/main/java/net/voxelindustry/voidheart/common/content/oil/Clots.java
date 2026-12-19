package net.voxelindustry.voidheart.common.content.oil;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Runs the Clotting Draught on the server: clots each blow a drinker takes, flows the clots back as health and draws the clotting blood back into them.
 * The flow is never saved; a clot still flowing when its drinker leaves is lost.
 */
public final class Clots
{
    private static final AttachmentType<ClotFlow> FLOW = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "clot_flow"));

    private static final int   CLOT_RED       = 0x5C1621;
    private static final int   DROPS_EVERY    = 3;
    private static final int   DROPS          = 2;
    private static final float DROP_REACH     = 1.1F;
    private static final float DROP_NEAREST   = 0.25F;

    private Clots()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(Clots::tick);
    }

    /** Whether food heals nothing for this player now: the black blood has taken their healing over. */
    public static boolean withholdsHealing(Player player)
    {
        return player.hasEffect(VoidHeartEffects.CLOTTING);
    }

    /** A blow has cost a player this much health; under Clotting a share of it clots, at a little corruption. */
    public static void struck(ServerPlayer player, float lost)
    {
        var effect = player.getEffect(VoidHeartEffects.CLOTTING);
        if (effect == null || lost <= 0 || !player.isAlive())
            return;
        var flow = player.getAttachedOrElse(FLOW, ClotFlow.EMPTY);
        player.setAttached(FLOW, flow.with(lost * Clotting.share(effect.getAmplifier()), Clotting.FLOW_TICKS));
        Corruption.raise(player, Clotting.CORRUPTION_PER_CLOT);
    }

    private static void tick(MinecraftServer server)
    {
        for (var player : server.getPlayerList().getPlayers())
        {
            var flow = player.getAttached(FLOW);
            if (flow == null)
                continue;
            if (!player.isAlive())
            {
                player.removeAttached(FLOW);
                continue;
            }
            var step = flow.step();
            player.heal(step.heal());
            if (player.tickCount % DROPS_EVERY == 0)
                drawBack(player, flow);
            if (step.rest().isEmpty())
                player.removeAttached(FLOW);
            else
                player.setAttached(FLOW, step.rest());
        }
    }

    /** Dark drops round the drinker, nearer as the newest clot flows in. */
    private static void drawBack(ServerPlayer player, ClotFlow flow)
    {
        float reach = Mth.lerp(flow.newestLeft(Clotting.FLOW_TICKS), DROP_NEAREST, DROP_REACH);
        var dust = new DustParticleOptions(CLOT_RED, 0.8F);
        var random = player.getRandom();
        double y = player.getY() + player.getBbHeight() * 0.55;
        for (int drop = 0; drop < DROPS; drop++)
        {
            double angle = random.nextDouble() * Math.PI * 2;
            player.level().sendParticles(dust, player.getX() + Math.cos(angle) * reach, y + (random.nextDouble() - 0.5) * reach,
                    player.getZ() + Math.sin(angle) * reach, 1, 0, 0, 0, 0);
        }
    }
}
