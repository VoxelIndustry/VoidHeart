package net.voxelindustry.voidheart.common.content.conquest.factory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.research.Knowledge;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** Writing a soldier's score at the organ, on a piece of leather out of the writer's pack. */
public final class ScoreWriting
{
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "abomination_factory");

    private ScoreWriting()
    {
    }

    public static boolean writes(ServerPlayer player)
    {
        return Knowledge.hasCompleted(player.level().getServer(), player.getUUID(), RESEARCH);
    }

    public static boolean hasLeather(Player player)
    {
        return player.hasInfiniteMaterials() || !leather(player).isEmpty();
    }

    private static ItemStack leather(Player player)
    {
        return player.getInventory().getNonEquipmentItems().stream().filter(stack -> stack.is(Items.LEATHER)).findFirst().orElse(ItemStack.EMPTY);
    }

    /** Writes a design into the writer's pack as a soldier's, whatever calling it was made with, under a name or none if that is empty. */
    public static boolean write(ServerPlayer player, AbominationDesign design, String name, BlockPos organ)
    {
        if (!writes(player) || !hasLeather(player))
            return false;
        if (!player.hasInfiniteMaterials())
            leather(player).shrink(1);
        var score = SoldierScoreItem.of(design.withCalling(Calling.SOLDIER));
        if (!name.isEmpty())
            score.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        player.getInventory().placeItemBackInInventory(score, Prediction.SERVER_ONLY);
        player.level().playSound(null, organ, SoundEvents.VILLAGER_WORK_CARTOGRAPHER, SoundSource.BLOCKS, 1, 0.8F);
        return true;
    }
}
