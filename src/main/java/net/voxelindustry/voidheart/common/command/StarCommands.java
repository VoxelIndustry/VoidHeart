package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarBalance;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.content.star.nursery.KindlingLanceTile;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryContent;
import net.voxelindustry.voidheart.common.content.star.nursery.NurseryLayout;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.LitanyCast;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.star.StarLink;
import net.voxelindustry.voidheart.common.content.star.litany.StarDraw;
import net.voxelindustry.voidheart.common.content.star.litany.FuriousSunMouthLitany;
import net.voxelindustry.voidheart.common.content.star.litany.StellarFangsLitany;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Ways to review Astra Husbandry: raise a nursery round the player, and set how the player's own star stands.
 */
final class StarCommands
{
    private static final int SEARCH_RADIUS = 16;
    /** How far before the player a nursery is raised, from them to its middle. */
    private static final int AHEAD = 6;

    private StarCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        var traits = literal("trait");
        for (var trait : StarTrait.values())
        {
            traits.then(literal(trait.getSerializedName()).then(argument("percent", IntegerArgumentType.integer(-100, 100)).executes(context ->
                    change(context, (star, now) -> star.setTrait(trait, IntegerArgumentType.getInteger(context, "percent") / 100D)))));
        }
        var sins = literal("sin");
        for (var sin : Sin.values())
        {
            sins.then(literal(sin.getSerializedName()).then(argument("metal", IntegerArgumentType.integer(1, 64)).executes(context ->
                    change(context, (star, now) -> star.feedSin(sin, IntegerArgumentType.getInteger(context, "metal"))))));
        }
        builder.then(literal("star")
                .then(literal("build").executes(StarCommands::build))
                .then(literal("seed").executes(StarCommands::seed))
                .then(literal("forget").executes(StarCommands::forget))
                .then(literal("kindle").then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(context ->
                        change(context, (star, now) -> star.kindleTo(IntegerArgumentType.getInteger(context, "percent") / 100D, now)))))
                .then(traits)
                .then(literal("size").then(argument("size", IntegerArgumentType.integer(0, StarBalance.GROWTH.length - 1)).executes(context ->
                        change(context, (star, now) -> star.setSize(IntegerArgumentType.getInteger(context, "size"))))))
                .then(sins)
                .then(literal("salt").then(argument("salt", IntegerArgumentType.integer(1, 64)).executes(context ->
                        change(context, (star, now) -> star.wash(IntegerArgumentType.getInteger(context, "salt"))))))
                .then(literal("brilliance").then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(context ->
                        change(context, (star, now) -> star.restore(star.fullBrilliance() * IntegerArgumentType.getInteger(context, "percent") / 100D - star.brilliance(now), now)))))
                .then(literal("link").executes(StarCommands::link))
                .then(literal("fangs").executes(context -> staff(context, StellarFangsLitany.ID, StellarFangsLitany.INSTANCE)))
                .then(literal("mouth").executes(context -> staff(context, FuriousSunMouthLitany.ID, FuriousSunMouthLitany.INSTANCE)))
                .then(literal("free").executes(context -> work(context, "Its beam costs nothing now", lance -> lance.setFree(true))))
                .then(literal("flare").executes(context -> work(context, "The star flares", lance -> lance.flare(context.getSource().getLevel())))));
    }

    /** A whole nursery before the player, its mouth level with the ground they stand on, for their own star. */
    private static int build(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var origin = player.blockPosition().relative(player.getDirection(), AHEAD).above(NurseryLayout.HEIGHT - 1);
        for (int spot = 1; spot <= NurseryLayout.MOUTHS; spot++)
            level.removeBlock(origin.offset(NurseryLayout.mouth(spot)), false);
        for (var placed : NurseryLayout.parts())
            level.setBlockAndUpdate(origin.offset(placed.offset()), NurseryContent.block(placed.part().kind()).defaultBlockState());
        level.setBlockAndUpdate(origin, NurseryContent.KINDLING_LANCE.defaultBlockState());
        if (level.getBlockEntity(origin) instanceof KindlingLanceTile lance)
            lance.setStarOwner(player.getUUID());
        context.getSource().sendSuccess(() -> Component.literal("Raised a nursery at " + origin.toShortString()), false);
        return 1;
    }

    /** Links the staff held to the player's own star. */
    private static int link(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var staff = player.getMainHandItem();
        boolean links = StarDraw.links(staff);
        if (links)
            staff.set(VoidHeartDataComponents.STAR_LINK, new StarLink(player.getUUID(), player.getGameProfile().name()));
        return answer(context, links, "What you hold answers to your star", "Hold a Rune Staff or an Assault Staff");
    }

    /** A charged staff graved with one of the star's litanies, linked to the player's own star, and the litany learned. */
    private static int staff(CommandContext<CommandSourceStack> context, Identifier id, LitanyCast litany) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var staff = new ItemStack(RuneContent.RUNE_STAFF);
        staff.set(VoidHeartDataComponents.RUNE, litany.example());
        staff.set(VoidHeartDataComponents.STAR_LINK, new StarLink(player.getUUID(), player.getGameProfile().name()));
        RuneHolders.setCharge(staff, RuneHolders.element(staff), RuneHolders.capacity(staff));
        if (Knowledge.of(player.level().getServer(), player.getUUID()).learnLitany(id))
        {
            KnowledgeState.get(player.level().getServer()).setDirty();
            Knowledge.sendSnapshot(player);
            Litanies.tell(player);
        }
        player.getInventory().placeItemBackInInventory(staff, Prediction.SERVER_ONLY);
        return answer(context, true, "The staff is graved, charged and linked", "");
    }

    private static int seed(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        return answer(context, Stars.get(context.getSource().getServer()).seed(player.getUUID()), "Hung a cold seed", "You have a star already");
    }

    private static int forget(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        return answer(context, Stars.get(context.getSource().getServer()).forget(player.getUUID()), "Your star is gone", "You have no star");
    }

    private static int change(CommandContext<CommandSourceStack> context, BiConsumer<Star, Long> change) throws CommandSyntaxException
    {
        var server = context.getSource().getServer();
        var stars = Stars.get(server);
        var star = stars.of(context.getSource().getPlayerOrException().getUUID());
        if (star != null)
        {
            change.accept(star, Stars.now(server));
            stars.setDirty();
        }
        return answer(context, star != null, "Your star is changed", "You have no star: hang a seed first");
    }

    private static int answer(CommandContext<CommandSourceStack> context, boolean done, String success, String failure)
    {
        if (done)
            context.getSource().sendSuccess(() -> Component.literal(success), false);
        else
            context.getSource().sendFailure(Component.literal(failure));
        return done ? 1 : 0;
    }

    private static int work(CommandContext<CommandSourceStack> context, String done, Consumer<KindlingLanceTile> work)
    {
        var lance = nearest(context);
        if (lance != null)
            work.accept(lance);
        return answer(context, lance != null, done, "No formed nursery within " + SEARCH_RADIUS + " blocks");
    }

    private static @Nullable KindlingLanceTile nearest(CommandContext<CommandSourceStack> context)
    {
        var level = context.getSource().getLevel();
        var at = BlockPos.containing(context.getSource().getPosition());
        return BlockPos.betweenClosedStream(at.offset(-SEARCH_RADIUS, -SEARCH_RADIUS, -SEARCH_RADIUS), at.offset(SEARCH_RADIUS, SEARCH_RADIUS, SEARCH_RADIUS))
                .filter(pos -> level.getBlockState(pos).is(NurseryContent.KINDLING_LANCE))
                .map(BlockPos::immutable)
                .sorted(Comparator.comparingDouble(pos -> pos.distSqr(at)))
                .map(pos -> level.getBlockEntity(pos) instanceof KindlingLanceTile lance && lance.isFormed() ? lance : null)
                .filter(Objects::nonNull)
                .findFirst().orElse(null);
    }
}
