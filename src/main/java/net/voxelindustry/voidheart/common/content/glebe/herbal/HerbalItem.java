package net.voxelindustry.voidheart.common.content.glebe.herbal;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.item.LoreItem;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The book a gardener reads their {@link Herbal} in. It holds nothing itself: whoever opens one reads what they grew and met. */
public class HerbalItem extends LoreItem
{
    /** Opens the Herbal's screen, set by the client. */
    public static Runnable open = () ->
    {
    };

    public HerbalItem(Properties properties)
    {
        super(properties.stacksTo(1), MODID + ".herbal.lore");
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        if (level.isClientSide())
            open.run();
        return InteractionResult.SUCCESS;
    }
}
