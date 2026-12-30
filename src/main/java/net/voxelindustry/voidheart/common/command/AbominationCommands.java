package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationLegacy;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.OrganStop;
import net.voxelindustry.voidheart.common.content.abomination.Resurrection;
import net.voxelindustry.voidheart.common.content.abomination.RosterPlace;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganLayout;
import net.voxelindustry.voidheart.common.content.abomination.organ.OrganPipeBlock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.stream.Stream;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart abomination spawn <size> <form> [parts] [stops]|list|recreate <name>|release <size>|organ|finish}, to review the Abominations without making
 * them: {@code spawn} forms a creature for the caller, {@code recreate} stands one they lost up again, {@code organ} stands a console with one rank and its font before them, and {@code finish}
 * closes the hymn of the nearest organ at once.
 */
public final class AbominationCommands
{
    private AbominationCommands()
    {
    }

    public static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("abomination")
                .then(literal("spawn")
                        .then(argument("size", StringArgumentType.word()).suggests((context, suggestions) -> SharedSuggestionProvider.suggest(names(FrameSize.values()), suggestions))
                                .then(argument("form", StringArgumentType.string()).suggests((context, suggestions) -> SharedSuggestionProvider.suggest(Arrays.stream(FrameForm.values()).map(form -> StringArgumentType.escapeIfRequired(form.getSerializedName())), suggestions))
                                        .executes(context -> spawn(context, "", ""))
                                        .then(argument("parts", StringArgumentType.string())
                                                .executes(context -> spawn(context, StringArgumentType.getString(context, "parts"), ""))
                                                .then(argument("stops", StringArgumentType.word())
                                                        .executes(context -> spawn(context, StringArgumentType.getString(context, "parts"),
                                                                StringArgumentType.getString(context, "stops"))))))))
                .then(literal("list").executes(AbominationCommands::list))
                .then(literal("recreate")
                        .then(argument("name", StringArgumentType.greedyString()).suggests((context, suggestions) -> context.getSource().getPlayer() == null ? suggestions.buildFuture()
                                        : SharedSuggestionProvider.suggest(AbominationLegacy.get(context.getSource().getServer()).names(context.getSource().getPlayer().getUUID()), suggestions))
                                .executes(AbominationCommands::recreate)))
                .then(literal("release")
                        .then(argument("place", StringArgumentType.word()).suggests((context, suggestions) -> SharedSuggestionProvider.suggest(names(RosterPlace.values()), suggestions))
                                .executes(AbominationCommands::release)))
                .then(literal("organ").executes(context -> organ(context, 1))
                        .then(argument("ranks", IntegerArgumentType.integer(1, OrganLayout.MAX_RANKS))
                                .executes(context -> organ(context, IntegerArgumentType.getInteger(context, "ranks")))))
                .then(literal("finish").executes(AbominationCommands::finish))
                .then(literal("hymn").then(argument("percent", IntegerArgumentType.integer(0, 99))
                        .executes(context -> hymn(context, IntegerArgumentType.getInteger(context, "percent"))))));
    }

    private static Stream<String> names(Enum<?>[] values)
    {
        return Arrays.stream(values).map(value -> value.name().toLowerCase(Locale.ROOT));
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String name) throws CommandSyntaxException
    {
        try
        {
            return Enum.valueOf(type, name.toUpperCase(Locale.ROOT));
        }
        catch (IllegalArgumentException e)
        {
            throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(Component.literal("Unknown " + type.getSimpleName() + ": " + name)).create();
        }
    }

    /**
     * Forms a creature for the caller, its parts and stops written joined by '+', such as {@code legs+maw}. A calling's name among the stops gives it that
     * calling, a blood's name, {@code quickened} or {@code ichor}, makes it with that blood, and {@code jar} hands it over in a glass jar instead of setting
     * it down; {@code biped} stands it upright. A {@code graft} grows the strain of the scion held in the off hand.
     */
    private static int spawn(CommandContext<CommandSourceStack> context, String parts, String stops) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var size = parse(FrameSize.class, StringArgumentType.getString(context, "size"));
        var formName = StringArgumentType.getString(context, "form");
        var form = FrameForm.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, new com.google.gson.JsonPrimitive(formName.toLowerCase(Locale.ROOT))).result()
                .orElseThrow(() -> new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(Component.literal("Unknown form: " + formName)).create());
        var partList = new ArrayList<AbominationPart>();
        for (var name : parts.split("\\+"))
            if (!name.isBlank() && !name.equals("none"))
            {
                // A bare name is the mod's own, an addon's is named by its whole id
                var part = AbominationPart.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, new com.google.gson.JsonPrimitive(name.toLowerCase(Locale.ROOT)))
                        .result().orElse(null);
                if (part == null)
                    throw new com.mojang.brigadier.exceptions.SimpleCommandExceptionType(Component.literal("Unknown part: " + name)).create();
                partList.add(part);
            }
        var stopSet = EnumSet.noneOf(OrganStop.class);
        var calling = Calling.COMPANION;
        var blood = BloodTier.MAKER;
        boolean jar = false;
        var shape = BodyShape.BEAST;
        for (var name : stops.split("\\+"))
        {
            if (name.isBlank() || name.equals("none"))
                continue;
            if (name.equals("jar"))
                jar = true;
            else if (Arrays.stream(BodyShape.values()).anyMatch(value -> value.getSerializedName().equals(name)))
                shape = parse(BodyShape.class, name);
            else if (Arrays.stream(Calling.values()).anyMatch(value -> value.getSerializedName().equals(name)))
                calling = parse(Calling.class, name);
            else if (Arrays.stream(BloodTier.values()).anyMatch(value -> value.getSerializedName().equals(name)))
                blood = parse(BloodTier.class, name);
            else
                stopSet.add(parse(OrganStop.class, name));
        }

        var level = context.getSource().getLevel();
        // A graft grows the strain of the scion in the off hand, the plain one without
        var offhand = player.getOffhandItem();
        var graft = offhand.is(net.voxelindustry.voidheart.common.content.glebe.GlebeContent.SCION)
                    ? net.voxelindustry.voidheart.common.content.glebe.ScionItem.genome(offhand) : null;
        var design = new AbominationDesign(size, form, blood, partList, stopSet, calling, level.getRandom().nextInt(1 << 30), graft, shape);
        var body = Abomination.typeOf(size).create(level, EntitySpawnReason.COMMAND);
        if (body == null)
            return 0;
        var look = player.getLookAngle().multiply(1, 0, 1).normalize().scale(2);
        body.snapTo(player.getX() + look.x, player.getY(), player.getZ() + look.z, player.getYRot() + 180, 0);
        body.form(design, player);

        var roster = AbominationRoster.get(level.getServer());
        var open = AbominationRoster.openTo(level.getServer(), player.getUUID());
        // With no place free it takes the one its size always has, and the body there goes
        boolean free = roster.placeFor(player.getUUID(), size, calling, open).isPresent();
        roster.keptBy(player.getUUID(), size).filter(old -> !free).ifPresent(old ->
        {
            var previous = level.getEntity(old);
            if (previous != null)
                previous.discard();
        });
        if (jar)
        {
            var filled = net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem.holding(body);
            player.getInventory().placeItemBackInInventory(filled, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        else
        {
            level.addFreshEntity(body);
            body.settle(level);
        }
        if (roster.claim(player.getUUID(), size, calling, open, body.getUUID()).isEmpty())
            roster.keep(player.getUUID(), size, body.getUUID());
        body.sight(jar);
        context.getSource().sendSuccess(() -> Component.literal("Formed a " + size.getSerializedName() + " " + form.getSerializedName() + " creature, seed "
                + design.seed()), false);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var places = AbominationRoster.get(context.getSource().getServer()).placesOf(player.getUUID());
        if (places.isEmpty())
            context.getSource().sendSuccess(() -> Component.literal("No creature kept"), false);
        places.forEach((place, body) -> context.getSource().sendSuccess(() -> Component.literal(place.getSerializedName() + ": " + body), false));
        return places.size();
    }

    /** Stands the last creature the caller lost by this name up again before them. */
    private static int recreate(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var name = StringArgumentType.getString(context, "name");
        var lost = AbominationLegacy.get(context.getSource().getServer()).named(player.getUUID(), name).orElse(null);
        if (lost == null)
        {
            context.getSource().sendFailure(Component.literal("You have lost no creature named " + name));
            return 0;
        }
        var look = player.getLookAngle().multiply(1, 0, 1).normalize().scale(2);
        var result = Resurrection.raise(context.getSource().getLevel(), player.getUUID(), lost, player.position().add(look), player.getYRot() + 180);
        switch (result)
        {
            case DONE -> context.getSource().sendSuccess(() -> Component.literal("Recreated " + name), true);
            case NO_PLACE -> context.getSource().sendFailure(Component.literal("No " + lost.design().size().getSerializedName() + " place is free for " + name));
            case BARRED -> context.getSource().sendFailure(Component.literal(name + " can't stand here"));
        }
        return result == Resurrection.Result.DONE ? 1 : 0;
    }

    private static int release(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var place = parse(RosterPlace.class, StringArgumentType.getString(context, "place"));
        var roster = AbominationRoster.get(context.getSource().getServer());
        var body = roster.keptBy(player.getUUID(), place);
        body.map(uuid -> context.getSource().getLevel().getEntity(uuid)).ifPresent(entity -> entity.discard());
        boolean freed = roster.free(player.getUUID(), place);
        context.getSource().sendSuccess(() -> Component.literal(freed ? "Released the " + place.getSerializedName() + " place" : "No place held"), false);
        return freed ? 1 : 0;
    }

    /** Stands a console facing the caller two blocks ahead, its ranks of pipes behind it, each of its own grade, and the font on the caller's side. */
    private static int organ(CommandContext<CommandSourceStack> context, int ranks) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = context.getSource().getLevel();
        var toward = player.getDirection();
        var facing = toward.getOpposite();
        var console = player.blockPosition().relative(toward, 3);
        level.setBlock(console, AbominationContent.AMALGAMATION_ORGAN.defaultBlockState().setValue(AmalgamationOrganBlock.FACING, facing), Block.UPDATE_ALL);
        for (int rank = 1; rank <= ranks; rank++)
        {
            var block = AbominationContent.organPipe(rank);
            for (var pipe : OrganLayout.rank(console, facing, rank))
                level.setBlock(pipe, block.defaultBlockState().setValue(OrganPipeBlock.AXIS, facing.getClockWise().getAxis())
                        .setValue(OrganPipeBlock.MOUTH, !(level.getBlockState(pipe.below()).getBlock() instanceof OrganPipeBlock)), Block.UPDATE_ALL);
        }
        level.setBlock(OrganLayout.font(console, facing), AbominationContent.ORGAN_FONT.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(console) instanceof AmalgamationOrganTile organ)
            organ.survey();
        context.getSource().sendSuccess(() -> Component.literal("Stood an organ at " + console.toShortString()), false);
        return 1;
    }

    private static int hymn(CommandContext<CommandSourceStack> context, int percent) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = context.getSource().getLevel();
        for (var pos : BlockPos.betweenClosed(player.blockPosition().offset(-8, -4, -8), player.blockPosition().offset(8, 4, 8)))
            if (level.getBlockEntity(pos) instanceof AmalgamationOrganTile organ && organ.skipTo(percent / 100F))
            {
                context.getSource().sendSuccess(() -> Component.literal("Skipped the hymn to " + percent + "%"), false);
                return 1;
            }
        context.getSource().sendFailure(Component.literal("No organ playing nearby"));
        return 0;
    }
    private static int finish(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = context.getSource().getLevel();
        for (var pos : BlockPos.betweenClosed(player.blockPosition().offset(-8, -4, -8), player.blockPosition().offset(8, 4, 8)))
            if (level.getBlockEntity(pos) instanceof AmalgamationOrganTile organ && organ.finishNow())
            {
                context.getSource().sendSuccess(() -> Component.literal("Closed the hymn"), false);
                return 1;
            }
        context.getSource().sendFailure(Component.literal("No organ playing nearby"));
        return 0;
    }
}
