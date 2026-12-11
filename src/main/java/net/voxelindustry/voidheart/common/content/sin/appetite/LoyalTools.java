package net.voxelindustry.voidheart.common.content.sin.appetite;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Loyal Tools, the research that opens the outer rings of a Ravenous tool's appetite, stays hidden until found: by every player in the fight when a hatch
 * opens, and by anyone first standing in the Underway, so latecomers aren't shut out.
 */
public final class LoyalTools
{
    public static final Identifier BLUEPRINT = net.voxelindustry.voidheart.common.content.blight.Blueprints.LOYAL_TOOLS;

    private LoyalTools()
    {
    }

    /** Lets the player find it, telling them once. Read from the saved state first, since it is asked of every player in the Underway each second. */
    public static void find(ServerPlayer player)
    {
        var server = player.level().getServer();
        if (KnowledgeState.get(server).of(player.getUUID()).knowsBlueprint(BLUEPRINT) || !BlessedContraptionItem.learn(player, BLUEPRINT))
            return;
        player.sendOverlayMessage(Component.translatable(MODID + ".loyal_tools.found"));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.6F, 0.5F);
    }

    /** Every living player within range of a hatch that opened. */
    public static void findNear(ServerLevel level, Vec3 where, double range)
    {
        for (var player : level.players())
            if (player.isAlive() && !player.isSpectator() && player.distanceToSqr(where) < range * range)
                find(player);
    }
}
