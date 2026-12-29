package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Prediction;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;

import java.util.function.BiConsumer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart invasion overgrowth graft scion} gives the caller the Barren scion the nearest Monstrance takes, {@code set} cuts one into it from where
 * they stand, {@code at} has it as far on as so many percent of its time and keeps it there until {@code free}, {@code wave} rouses more creatures for it
 * and {@code lose} takes it off as if it were beaten. {@code pay <amount>} pours that much into the wound, {@code sutured <percent>} has it so far paid and
 * keeps it there, {@code shut} pays all of it. {@code autumn} closes the nearest at once, {@code autumn at <blocks>} keeps its turn that far out until
 * {@code autumn free}, {@code scar where} tells where the nearest was closed and {@code scar forget} has it never have been.
 */
final class GraftCommands
{
    private GraftCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> graft()
    {
        return literal("graft")
                .then(literal("scion").executes(context -> OvergrowthCommands.monstrance(context, (level, overgrowth) ->
                {
                    var player = context.getSource().getPlayer();
                    if (player != null)
                        player.getInventory().placeItemBackInInventory(ScionItem.of(overgrowth.strains.getFirst().bent(Allele.BARREN)), Prediction.SERVER_ONLY);
                })))
                .then(literal("set").executes(context -> OvergrowthCommands.monstrance(context, (level, overgrowth) ->
                {
                    var player = context.getSource().getPlayer();
                    if (player != null && overgrowth.graft == null && overgrowth.standing != null)
                        Grafts.set(level, overgrowth, player);
                })))
                .then(literal("at").then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(context -> on(context, (level, overgrowth) ->
                {
                    overgrowth.graft.held = GraftRules.TAKES * IntegerArgumentType.getInteger(context, "percent") / 100;
                    overgrowth.graft.kept = true;
                }))))
                .then(literal("free").executes(context -> on(context, (level, overgrowth) -> overgrowth.graft.kept = false)))
                .then(literal("wave").executes(context -> on(context, Grafts::rouse)))
                .then(literal("pay").then(argument("amount", IntegerArgumentType.integer(1)).executes(context -> on(context, (level, overgrowth) ->
                {
                    overgrowth.graft.held = Math.max(overgrowth.graft.held, GraftRules.TAKES);
                    int lacks = Math.max(0, SutureRules.cost(overgrowth.tally.stage()) - overgrowth.graft.paid);
                    Grafts.pay(level, overgrowth, Math.min(lacks, IntegerArgumentType.getInteger(context, "amount")));
                }))))
                .then(literal("sutured").then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(context -> on(context, (level, overgrowth) ->
                {
                    overgrowth.graft.held = GraftRules.TAKES;
                    overgrowth.graft.paid = SutureRules.cost(overgrowth.tally.stage()) * IntegerArgumentType.getInteger(context, "percent") / 100;
                    overgrowth.graft.kept = true;
                }))))
                .then(literal("shut").executes(context -> on(context, (level, overgrowth) ->
                {
                    overgrowth.graft.held = GraftRules.TAKES;
                    overgrowth.graft.paid = SutureRules.cost(overgrowth.tally.stage());
                    overgrowth.graft.kept = false;
                })))
                .then(literal("lose").executes(context -> on(context, Grafts::lose)));
    }

    static LiteralArgumentBuilder<CommandSourceStack> autumn()
    {
        return literal("autumn").executes(context -> OvergrowthCommands.monstrance(context, Autumns::begin))
                .then(literal("at").then(argument("blocks", IntegerArgumentType.integer(0, 512)).executes(context -> scar(context, (level, scar) ->
                        Autumns.hold(scar, IntegerArgumentType.getInteger(context, "blocks"))))))
                .then(literal("free").executes(context -> scar(context, Autumns::free)));
    }

    static LiteralArgumentBuilder<CommandSourceStack> scar()
    {
        return literal("scar")
                .then(literal("where").executes(context -> scar(context, (level, scar) -> context.getSource().sendSuccess(() -> Component.literal(
                        "Closed at " + scar.spot.toShortString() + ", " + scar.elapsed(level.getGameTime()) / 20 + " s ago" + (scar.running(level.getGameTime()) ? ", still turning" : "")), false))))
                .then(literal("forget").executes(context -> scar(context, Autumns::forget)));
    }

    private static int scar(CommandContext<CommandSourceStack> context, BiConsumer<ServerLevel, OvergrowthState.Scar> does)
    {
        var level = context.getSource().getLevel();
        var scar = Autumns.nearest(level, BlockPos.containing(context.getSource().getPosition()));
        if (scar == null)
        {
            context.getSource().sendFailure(Component.literal("None was closed here"));
            return 0;
        }
        does.accept(level, scar);
        return 1;
    }

    private static int on(CommandContext<CommandSourceStack> context, BiConsumer<ServerLevel, OvergrowthState.Overgrowth> does)
    {
        return OvergrowthCommands.monstrance(context, (level, overgrowth) ->
        {
            if (overgrowth.graft == null)
                context.getSource().sendFailure(Component.literal("It bears no graft"));
            else
                does.accept(level, overgrowth);
        });
    }
}
