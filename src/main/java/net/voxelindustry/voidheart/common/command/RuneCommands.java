package net.voxelindustry.voidheart.common.command;

import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.RuneText;
import net.voxelindustry.voidheart.common.content.rune.RuneSlateItem;
import net.voxelindustry.voidheart.common.content.rune.RunePacking;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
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
 * {@code rune list}. {@code rune inscribe <glyphs>} graves a rune of those glyphs, in any order, on the slate or carrier in hand, and {@code rune charge} fills
 * what is in hand.
 */
public class RuneCommands
{
    private static final DynamicCommandExceptionType UNKNOWN_GLYPH = new DynamicCommandExceptionType(name -> Component.literal("Unknown glyph " + name));
    private static final SimpleCommandExceptionType NOTHING_HELD = new SimpleCommandExceptionType(Component.literal("Hold a slate, a Rune Staff, a weapon, armor or a Rune Mount"));
    private static final SimpleCommandExceptionType UNREAD = new SimpleCommandExceptionType(Component.literal("Those glyphs don't read as a rune on what is held"));
    private static final SimpleCommandExceptionType UNFOUND = new SimpleCommandExceptionType(Component.literal("No way to lay those glyphs was found in time; they may still read as a rune graved by hand"));
    private static final SimpleCommandExceptionType NO_CHARGE = new SimpleCommandExceptionType(Component.literal("What is held has no rune with a charge to fill"));

    public static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("rune")
                .then(literal("list").executes(RuneCommands::list))
                .then(literal("inscribe").then(argument("glyphs", StringArgumentType.greedyString()).suggests(RuneCommands::suggestGlyphList)
                        .executes(RuneCommands::inscribe)))
                .then(literal("charge").executes(RuneCommands::charge))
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
        return glyph(StringArgumentType.getString(context, "glyph"));
    }

    private static Glyph glyph(String name) throws CommandSyntaxException
    {
        for (var glyph : Glyph.values())
            if (glyph.getSerializedName().equals(name))
                return glyph;
        throw UNKNOWN_GLYPH.create(name);
    }

    /** Suggests the next glyph after those already typed. */
    private static CompletableFuture<Suggestions> suggestGlyphList(CommandContext<CommandSourceStack> context, SuggestionsBuilder suggestions)
    {
        var typed = suggestions.getRemaining();
        int cut = typed.lastIndexOf(' ') + 1;
        var after = suggestions.createOffset(suggestions.getStart() + cut);
        return SharedSuggestionProvider.suggest(Arrays.stream(Glyph.values()).map(Glyph::getSerializedName), after);
    }

    private static int inscribe(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var held = player.getMainHandItem();
        var glyphs = new java.util.ArrayList<Glyph>();
        for (var name : StringArgumentType.getString(context, "glyphs").trim().split("[\\s,]+"))
            glyphs.add(glyph(name));
        Rune rune = null;
        boolean exhausted = false;
        if (held.getItem() instanceof RuneSlateItem slate)
        {
            // A slate is graved for whatever its trigger is meant for, or a staff when it names none
            for (var carrier : RuneCarrier.values())
            {
                var packed = RunePacking.packing(glyphs, carrier, slate.size(), slate.size());
                rune = packed.rune();
                exhausted |= packed.exhausted();
                if (rune != null)
                    break;
            }
        }
        else
        {
            var carrier = RuneHolders.carrierOf(held);
            if (carrier == null)
                throw NOTHING_HELD.create();
            var packed = RunePacking.packing(glyphs, carrier, SlateSize.LESSER, carrier.largest());
            rune = packed.rune();
            exhausted = packed.exhausted();
        }
        if (rune == null)
            throw exhausted ? UNFOUND.create() : UNREAD.create();
        // A stack of blank slates gives up one slate to grave, not the whole stack
        if (held.getCount() > 1)
        {
            var one = held.split(1);
            one.set(VoidHeartDataComponents.RUNE, rune);
            player.getInventory().placeItemBackInInventory(one, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        else
            held.set(VoidHeartDataComponents.RUNE, rune);
        var graved = rune;
        context.getSource().sendSuccess(() -> Component.literal("Graved: ").append(RuneText.describe(graved)), true);
        return 1;
    }

    private static int charge(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var held = player.getMainHandItem();
        var element = RuneHolders.element(held);
        if (element == null || !RuneHolders.holdsCharge(element) || RuneHolders.capacity(held) <= 0)
            throw NO_CHARGE.create();
        RuneHolders.setCharge(held, element, RuneHolders.capacity(held));
        context.getSource().sendSuccess(() -> Component.literal("Filled"), true);
        return 1;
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
