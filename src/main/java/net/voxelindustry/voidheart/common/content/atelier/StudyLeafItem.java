package net.voxelindustry.voidheart.common.content.atelier;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.item.LoreItem;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A leaf from the diary in the atelier's study, which its reader keeps, and reads again by using it. */
public class StudyLeafItem extends LoreItem
{
    public static final String LEAF = MODID + ".leaf.study";

    public StudyLeafItem(Properties properties)
    {
        super(properties.stacksTo(1), MODID + ".study_leaf.lore");
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        if (player instanceof ServerPlayer reader)
            ServerPlayNetworking.send(reader, new AtelierPayloads.Read(LEAF));
        return InteractionResult.SUCCESS;
    }
}
