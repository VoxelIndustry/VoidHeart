package net.voxelindustry.voidheart.common.content.shores.dredge;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

/** A grapnel on a line: used, it is cast out, and used again it is reeled back in with whatever caught on it. */
public class GrapnelItem extends Item
{
    /** How hard it is thrown. */
    private static final float THROW = 1.0F;

    public GrapnelItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer)
        {
            var out = Dredging.out(player);
            if (out != null)
            {
                if (out.reel(serverPlayer))
                    stack.hurtAndBreak(1, player, hand);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 1.0F, 0.6F);
                player.gameEvent(GameEvent.ITEM_INTERACT_FINISH);
            }
            else
            {
                var grapnel = new Grapnel(server, player);
                grapnel.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, THROW, 1.0F);
                server.addFreshEntity(grapnel);
                Dredging.cast(player, grapnel);
                level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.6F, 0.5F);
                player.awardStat(Stats.ITEM_USED.get(this));
                player.gameEvent(GameEvent.ITEM_INTERACT_START);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
