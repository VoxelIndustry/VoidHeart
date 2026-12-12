package net.voxelindustry.voidheart.common.content.shores.banner;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.context.UseOnContext;
import net.voxelindustry.voidheart.common.item.LoreItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Planted on top of a block with room over it, facing whoever plants it; planting it furls any other banner its planter has standing. */
public class CovenantBannerItem extends LoreItem
{
    public CovenantBannerItem(Properties properties)
    {
        super(properties, MODID + ".covenant_banner.lore", MODID + ".covenant_banner.use");
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var player = context.getPlayer();
        if (player == null || context.getClickedFace() != Direction.UP)
            return InteractionResult.PASS;
        var foot = context.getClickedPos().above();
        double x = foot.getX() + 0.5, y = foot.getY(), z = foot.getZ() + 0.5;
        var level = context.getLevel();
        if (!level.noCollision(VoidHeartEntities.COVENANT_BANNER.getSpawnAABB(x, y, z)))
            return InteractionResult.FAIL;
        if (!(level instanceof ServerLevel server))
            return InteractionResult.SUCCESS;

        var banner = VoidHeartEntities.COVENANT_BANNER.create(server, EntitySpawnReason.SPAWN_ITEM_USE);
        if (banner == null)
            return InteractionResult.FAIL;
        float facing = player.getYRot() + 180;
        banner.snapTo(x, y, z, facing, 0);
        banner.setYBodyRot(facing);
        banner.setYHeadRot(facing);
        banner.setOwner(player.getUUID());
        var replaced = CovenantBanners.get(server.getServer()).plant(player.getUUID(), banner.getUUID());
        server.addFreshEntity(banner);
        if (replaced != null)
        {
            for (var other : server.getServer().getAllLevels())
            {
                if (other.getEntity(replaced) instanceof CovenantBanner old)
                {
                    old.furl(other);
                    player.sendOverlayMessage(Component.translatable(MODID + ".covenant_banner.furled"));
                }
            }
        }
        server.playSound(null, x, y, z, VoidHeartSounds.STANDARD_PLANT, SoundSource.PLAYERS, 1, 1.1F);
        context.getItemInHand().consume(1, player);
        return InteractionResult.SUCCESS_SERVER;
    }
}
