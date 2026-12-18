package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Teaches or takes back the designs of blessed contraptions, for review: {@code /voidheart blueprint learn|forget <blueprint>|all} and {@code list}, and
 * hands what forging them asks that is hard to come by: {@code /voidheart blight shard [count]}.
 */
public class BlueprintCommands
{
    public static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("blueprint")
                .then(literal("list").executes(BlueprintCommands::list))
                .then(literal("learn")
                        .then(literal("all").executes(context -> learnAll(context, true)))
                        .then(argument("blueprint", IdentifierArgument.id()).suggests(BlueprintCommands::suggest).executes(context -> learn(context, true))))
                .then(literal("forget")
                        .then(literal("all").executes(context -> learnAll(context, false)))
                        .then(argument("blueprint", IdentifierArgument.id()).suggests(BlueprintCommands::suggest).executes(context -> learn(context, false)))));
        builder.then(literal("blight")
                .then(literal("shard")
                        .executes(context -> shard(context, 1))
                        .then(argument("count", IntegerArgumentType.integer(1, 64)).executes(context -> shard(context, IntegerArgumentType.getInteger(context, "count"))))));
    }

    /** Hands Shards of Night, which only a World Trawler's harvest gives once its owner has read the folio that tells of them. */
    private static int shard(CommandContext<CommandSourceStack> context, int count) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        player.getInventory().placeItemBackInInventory(new ItemStack(VoidHeartItems.WARP_SHARD, count), Prediction.SERVER_ONLY);
        context.getSource().sendSuccess(() -> Component.literal("Gave " + count + " Shard" + (count == 1 ? "" : "s") + " of Night"), false);
        return count;
    }

    private static CompletableFuture<Suggestions> suggest(CommandContext<CommandSourceStack> context,
                                         SuggestionsBuilder suggestions)
    {
        return SharedSuggestionProvider.suggestResource(Blueprints.all(Knowledge.tree(context.getSource().registryAccess())), suggestions);
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var server = context.getSource().getServer();
        var pool = Blueprints.all(Knowledge.tree(server.registryAccess()));
        var known = Knowledge.of(server, player.getUUID()).getBlueprints();
        var shown = pool.stream().map(blueprint -> (known.contains(blueprint) ? "+ " : "- ") + blueprint).collect(Collectors.joining(", "));
        context.getSource().sendSuccess(() -> Component.literal(shown.isEmpty() ? "no blueprints" : shown), false);
        return pool.size();
    }

    private static int learn(CommandContext<CommandSourceStack> context, boolean learn) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var blueprint = IdentifierArgument.getId(context, "blueprint");
        if (learn)
            BlessedContraptionItem.learn(player, blueprint);
        else
            forget(context, blueprint);
        context.getSource().sendSuccess(() -> Component.translatable("voidheart.research.command_done", player.getDisplayName()), true);
        return 1;
    }

    private static int learnAll(CommandContext<CommandSourceStack> context, boolean learn) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        for (var blueprint : Blueprints.all(Knowledge.tree(context.getSource().registryAccess())))
        {
            if (learn)
                BlessedContraptionItem.learn(player, blueprint);
            else
                forget(context, blueprint);
        }
        context.getSource().sendSuccess(() -> Component.translatable("voidheart.research.command_done", player.getDisplayName()), true);
        return 1;
    }

    private static void forget(CommandContext<CommandSourceStack> context, Identifier blueprint) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var server = context.getSource().getServer();
        if (Knowledge.of(server, player.getUUID()).forgetBlueprint(blueprint))
        {
            KnowledgeState.get(server).setDirty();
            Knowledge.sendSnapshot(player);
        }
    }
}
