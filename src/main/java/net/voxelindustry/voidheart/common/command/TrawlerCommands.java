package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerCrownTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerLayout;
import org.jspecify.annotations.Nullable;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** Ways to review the World Trawler: raise its cage over the nearest armillary, take a fresh anchor from it, and charge the anchor in its bay. */
final class TrawlerCommands
{
    private static final int SEARCH_RADIUS = 16;

    private TrawlerCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("trawler")
                .then(literal("build").executes(TrawlerCommands::build))
                .then(literal("anchor").executes(TrawlerCommands::anchor))
                .then(literal("charge")
                        .then(argument("depth", IntegerArgumentType.integer(0, TrawlBalance.MAX_DEPTH)).executes(TrawlerCommands::charge))));
    }

    /** Raises the cage's blocks over the nearest armillary, loose, and lets the crown form them. */
    private static int build(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var armillary = nearestArmillary(context);
        if (armillary == null)
        {
            context.getSource().sendFailure(Component.literal("No armillary within " + SEARCH_RADIUS + " blocks"));
            return 0;
        }
        var crown = TrawlerLayout.crownOver(armillary.getBlockPos());
        for (var part : TrawlerLayout.parts())
        {
            var block = part.kind() == TrawlerLayout.Kind.COLLAR ? TrawlerContent.TRAWL_COLLAR : TrawlerContent.TRAWL_RIB;
            level.setBlock(crown.offset(part.offset()), block.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(crown, TrawlerContent.TRAWLER_CROWN.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(crown) instanceof TrawlerCrownTile tile)
            tile.requestCheck();
        context.getSource().sendSuccess(() -> Component.literal("Raised a trawler at " + crown.toShortString()), false);
        return 1;
    }

    /** Gives the player a fresh anchor from the nearest trawler, leaving its older ones dead. */
    private static int anchor(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var crown = nearestCrown(context);
        if (crown == null)
            return noTrawler(context);
        player.getInventory().placeItemBackInInventory(crown.newAnchor(), net.minecraft.util.Prediction.SERVER_ONLY);
        context.getSource().sendSuccess(() -> Component.literal("Took an anchor from the trawler at " + crown.getBlockPos().toShortString()), false);
        return 1;
    }

    /** Charges the anchor in the nearest trawler's bay to reach this depth. */
    private static int charge(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var crown = nearestCrown(context);
        if (crown == null)
            return noTrawler(context);
        if (crown.getItem(TrawlerCrownTile.ANCHOR).isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No anchor in the bay"));
            return 0;
        }
        int depth = IntegerArgumentType.getInteger(context, "depth");
        crown.chargeAnchor(depth * TrawlBalance.CONTRAVOID_PER_DEPTH);
        context.getSource().sendSuccess(() -> Component.literal("Charged the anchor to depth " + depth), false);
        return 1;
    }

    private static int noTrawler(CommandContext<CommandSourceStack> context)
    {
        context.getSource().sendFailure(Component.literal("No trawler within " + SEARCH_RADIUS + " blocks"));
        return 0;
    }

    private static @Nullable ArmillaryTile nearestArmillary(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        return nearest(context, ArmillaryTile.class);
    }

    private static @Nullable TrawlerCrownTile nearestCrown(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        return nearest(context, TrawlerCrownTile.class);
    }

    private static <T> @Nullable T nearest(CommandContext<CommandSourceStack> context, Class<T> type) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var origin = player.blockPosition();
        T nearest = null;
        double best = Double.MAX_VALUE;
        for (var pos : BlockPos.betweenClosed(origin.offset(-SEARCH_RADIUS, -SEARCH_RADIUS, -SEARCH_RADIUS), origin.offset(SEARCH_RADIUS, SEARCH_RADIUS, SEARCH_RADIUS)))
        {
            var tile = player.level().getBlockEntity(pos);
            if (type.isInstance(tile) && pos.distSqr(origin) < best)
            {
                nearest = type.cast(tile);
                best = pos.distSqr(origin);
            }
        }
        return nearest;
    }
}
