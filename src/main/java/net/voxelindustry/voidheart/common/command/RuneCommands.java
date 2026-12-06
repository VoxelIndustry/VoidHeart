package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.content.research.PlayerKnowledge;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Litanies;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Teaches or takes back glyphs and litanies, for review: {@code /voidheart rune learn|forget <glyph>|all}, {@code rune litany learn|forget <litany>} and
 * {@code rune list}.
 */
public class RuneCommands
{
    private static final DynamicCommandExceptionType UNKNOWN_GLYPH = new DynamicCommandExceptionType(name -> Component.literal("Unknown glyph " + name));

    public static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("rune")
                .then(literal("list").executes(RuneCommands::list))
                .then(literal("learn")
                        .then(literal("all").executes(context -> change(context, data -> Arrays.stream(Glyph.values()).map(data::learnGlyph).reduce(false, Boolean::logicalOr))))
                        .then(argument("glyph", StringArgumentType.word()).suggests(RuneCommands::suggestGlyphs)
                                .executes(context -> change(context, data -> data.learnGlyph(glyph(context))))))
                .then(literal("forget")
                        .then(literal("all").executes(context -> change(context, data -> Arrays.stream(Glyph.values()).map(data::forgetGlyph).reduce(false, Boolean::logicalOr))))
                        .then(argument("glyph", StringArgumentType.word()).suggests(RuneCommands::suggestGlyphs)
                                .executes(context -> change(context, data -> data.forgetGlyph(glyph(context))))))
                .then(literal("litany")
                        .then(literal("learn").then(argument("litany", IdentifierArgument.id())
                                .executes(context -> change(context, data -> data.learnLitany(IdentifierArgument.getId(context, "litany"))))))
                        .then(literal("forget").then(argument("litany", IdentifierArgument.id())
                                .executes(context -> change(context, data -> data.forgetLitany(IdentifierArgument.getId(context, "litany"))))))));
    }

    private static CompletableFuture<Suggestions> suggestGlyphs(CommandContext<CommandSourceStack> context, SuggestionsBuilder suggestions)
    {
        return SharedSuggestionProvider.suggest(Arrays.stream(Glyph.values()).map(Glyph::getSerializedName), suggestions);
    }

    private static Glyph glyph(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var name = StringArgumentType.getString(context, "glyph");
        for (var glyph : Glyph.values())
            if (glyph.getSerializedName().equals(name))
                return glyph;
        throw UNKNOWN_GLYPH.create(name);
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var data = Knowledge.of(context.getSource().getServer(), player.getUUID());
        var tree = Knowledge.tree(context.getSource().getServer().registryAccess());
        // Learned glyphs are marked +, those only a finished research teaches *
        var glyphs = Arrays.stream(Glyph.values())
                .map(glyph -> (data.knowsGlyph(glyph) ? "+ " : data.knowsGlyph(glyph, tree) ? "* " : "- ") + glyph.getSerializedName())
                .collect(Collectors.joining(", "));
        var litanies = data.getLitanies().stream().map(Object::toString).sorted().collect(Collectors.joining(", "));
        context.getSource().sendSuccess(() -> Component.literal(glyphs + (litanies.isEmpty() ? "" : "\nlitanies: " + litanies)), false);
        return data.getGlyphs().size();
    }

    private interface Change
    {
        boolean apply(PlayerKnowledge data) throws CommandSyntaxException;
    }

    private static int change(CommandContext<CommandSourceStack> context, Change change) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var server = context.getSource().getServer();
        if (change.apply(Knowledge.of(server, player.getUUID())))
        {
            KnowledgeState.get(server).setDirty();
            Knowledge.sendSnapshot(player);
            Litanies.tell(player);
        }
        context.getSource().sendSuccess(() -> Component.translatable("voidheart.research.command_done", player.getDisplayName()), true);
        return 1;
    }
}
