package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.Leaning;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.TeemingGarden;
import net.voxelindustry.voidheart.common.content.glebe.WildStock;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart invasion overgrowth changeling cow|sheep|pig|villager|zombie [<habit>] [<temper>]}: stands one taken by a strain of
 * a habit and a temper, a Thorned Stalk with none named, where the caller is. {@code changeling bear <yield>} has the nearest's strain bear
 * something else. {@code changeling take|kneel|cut} has a Thorned strain take the nearest creature it can, or brings the nearest Changeling
 * to its knees or cuts it free. {@code garden <lineages>} stands that many ripe strains showing Teeming round the caller, each yielding something
 * else, {@code garden lean <0-4>|free} has the bowing one nearest the caller bow so many steps and stay so, or go on by itself.
 * {@code garden note|voice|roll} has a note turn up in a Herbal of one near, has it speak to the caller, or has a minute pass in which all its odds come up.
 * {@code bud} brings up a bud there, {@code bud at <percent>} holds the nearest so far grown, {@code bud free} lets it grow, {@code bud cut} cuts it and
 * {@code bud forget} takes it away. {@code open} has the nearest bud open at once, or a new one with none near. {@code monstrance take <creature>},
 * {@code monstrance plant <block>} and {@code monstrance stage <stage>} have the nearest take a kind or as many as a stage asks for,
 * {@code monstrance away <minutes>} what it would with nobody near for so long, {@code monstrance at <percent>} holds it so far open and
 * {@code monstrance free} lets it go on, {@code monstrance where} tells what it has and {@code monstrance forget} takes it away,
 * leaving its Verdure to wither. {@code verdure cover <blocks> [<stage>]} has the nearest's Verdure lie on all there is within so many blocks
 * at once, {@code verdure reach <blocks>} lets it creep that far, {@code verdure clear} takes it all away and {@code verdure strain <feed> <yield> <temper>} does so
 * and has another strain be its founder. {@code suitor} and {@code pod} are told of by {@link SuitorCommands}. {@code graft}, {@code autumn} and {@code scar} are told of by {@link GraftCommands}. {@code nuncio} is told of by {@link NuncioCommands}. {@code runner} and {@code daughter} are told of by {@link DaughterCommands}.
 * {@code truce spare|break|forget} has the overgrowth spare the caller, end that as a blow would, or forget them.
 */
public final class OvergrowthCommands
{
    private static final double REACH = 16;
    /** How many strains a garden is stood with at most, how far from the caller and for how many steps they grow. */
    private static final int    GARDEN_MOST = 8, GARDEN_RING = 5, GARDEN_STEPS = 80;
    private static final List<Allele> HABITS = List.of(Allele.CARPET, Allele.CREEPER, Allele.STALK, Allele.ROOT, Allele.CANOPY);
    private static final List<Allele> YIELDS = List.of(Allele.NOTHING, Allele.GLOW, Allele.FRUIT, Allele.SAP, Allele.ESSENCE, Allele.SHADE, Allele.SPORES, Allele.ARMED);
    private static final List<Allele> TEMPERS = List.of(Allele.INERT, Allele.THORNED, Allele.SNARING, Allele.SOPORIFIC, Allele.HUNGRY, Allele.NOURISHING);

    /** How near a garden has to be for a bud to come up in it, and the strains of one with no garden. */
    private static final int          GARDEN_NEAR = 48;
    private static final List<Genome> BUD_STRAINS = List.of(teeming(Allele.CARPET, Allele.FRUIT), teeming(Allele.STALK, Allele.SAP).bent(Allele.BLOOD),
            teeming(Allele.CARPET, Allele.GLOW).bent(Allele.WATER));

    private OvergrowthCommands()
    {
    }

    /** The strain a Changeling carries for review. */
    public static Genome stalk(Allele temper)
    {
        return strain(Allele.STALK, temper);
    }

    public static Genome strain(Allele habit, Allele temper)
    {
        return WildStock.PLAIN.bent(habit).bent(temper);
    }

    public static LiteralArgumentBuilder<CommandSourceStack> overgrowth()
    {
        var bear = literal("bear");
        for (var yield : YIELDS)
            bear.then(literal(yield.name().toLowerCase(Locale.ROOT)).executes(context -> nearest(context, true, host -> host.modifyAttached(ChangelingGraft.GRAFT,
                    graft -> new ChangelingGraft(graft.strain().bent(yield), graft.seed(), graft.from(), graft.mood(), graft.since(), graft.rooted())))));
        return literal("overgrowth")
                .then(literal("changeling")
                        .then(stood("cow", EntityTypes.COW))
                        .then(stood("sheep", EntityTypes.SHEEP))
                        .then(stood("pig", EntityTypes.PIG))
                        .then(stood("villager", EntityTypes.VILLAGER))
                        .then(stood("zombie", EntityTypes.ZOMBIE))
                        .then(bear)
                        .then(literal("take").executes(context -> nearest(context, false, host -> Changelings.graft(context.getSource().getLevel(), host, stalk(Allele.THORNED)))))
                        .then(literal("kneel").executes(context -> nearest(context, true, host ->
                        {
                            host.setHealth(host.getMaxHealth() * ChangelingRules.SPARED_AT);
                            Changelings.kneel(host);
                        })))
                        .then(literal("cut").executes(context -> nearest(context, true, Changelings::cut))))
                .then(literal("garden")
                        .then(literal("lean")
                                .then(argument("steps", IntegerArgumentType.integer(0, Leaning.STEPS))
                                        .executes(context -> lean(context, (state, at) -> state.holdBowed(at, IntegerArgumentType.getInteger(context, "steps")))))
                                .then(literal("free").executes(context -> lean(context, (state, at) -> state.freeBowed(context.getSource().getLevel(), at, 0)))))
                        .then(literal("note").executes(context -> sign(context, GardenSigns.WRITES, garden -> GardenSigns.note(context.getSource().getLevel(), garden))))
                        .then(literal("voice").executes(context ->
                        {
                            var player = context.getSource().getPlayerOrException();
                            return sign(context, GardenSigns.SPEAKS, garden -> GardenSigns.speak(player));
                        }))
                        .then(literal("roll").executes(context -> roll(context)))
                        .then(argument("lineages", IntegerArgumentType.integer(1, GARDEN_MOST))
                        .executes(context -> garden(context, IntegerArgumentType.getInteger(context, "lineages")))))
                .then(literal("bud").executes(context -> bud(context, false))
                        .then(literal("mixed").executes(context -> bud(context, true)))
                        .then(literal("at").then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(context -> bud(context, (level, bud) ->
                        {
                            bud.grown = BudPosture.GROWS * IntegerArgumentType.getInteger(context, "percent") / 100;
                            bud.held = true;
                        }))))
                        .then(literal("free").executes(context -> bud(context, (level, bud) -> bud.held = false)))
                        .then(literal("cut").executes(context -> bud(context, (level, bud) ->
                        {
                            if (bud.fallen < 0)
                                GardenBuds.fell(level, bud, true);
                        })))
                        .then(literal("forget").executes(context -> bud(context, GardenBuds::forget))))
                .then(literal("open").executes(OvergrowthCommands::open))
                .then(monstrance())
                .then(verdure())
                .then(SuitorCommands.suitor())
                .then(SuitorCommands.pod())
                .then(EspalierCommands.espalier())
                .then(NuncioCommands.nuncio())
                .then(DaughterCommands.runner())
                .then(DaughterCommands.daughter())
                .then(GraftCommands.graft())
                .then(GraftCommands.autumn())
                .then(GraftCommands.scar())
                .then(literal("truce")
                        .then(literal("spare").executes(OvergrowthCommands::spare))
                        .then(literal("break").executes(context -> truce(context, "It no longer spares you", (truce, source) -> truce.breaks(source.getPlayerOrException()))))
                        .then(literal("forget").executes(context -> truce(context, "It never knew you", (truce, source) -> truce.forget(source.getPlayerOrException().getUUID())))));
    }

    /** The kinds a stage is come to with for review, a petal each. */
    private static final List<KindTally.Kind> KINDS = List.of(Monstrances.creature("minecraft:cow"), Monstrances.creature("minecraft:pig"), Monstrances.creature("minecraft:zombie"),
            Monstrances.creature("minecraft:sheep"), Monstrances.creature("minecraft:bee"), Monstrances.creature("minecraft:villager"), Monstrances.creature("minecraft:fox"),
            Monstrances.plant("minecraft:poppy"), Monstrances.plant("minecraft:fern"), Monstrances.plant("minecraft:oak_leaves"), Monstrances.creature("minecraft:wolf"),
            Monstrances.creature("minecraft:horse"), Monstrances.creature("minecraft:squid"), Monstrances.creature("voidheart:gorger"));

    private static LiteralArgumentBuilder<CommandSourceStack> monstrance()
    {
        var stage = literal("stage");
        for (var one : OvergrowthStage.values())
            stage.then(literal(one.key()).executes(context -> monstrance(context, (level, overgrowth) ->
            {
                for (var kind : KINDS)
                    if (overgrowth.tally.kinds() < one.kinds)
                        Monstrances.take(level, overgrowth, kind);
            })));
        return literal("monstrance")
                .then(literal("take").then(argument("creature", IdentifierArgument.id()).suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(BuiltInRegistries.ENTITY_TYPE.keySet(), builder)).executes(context -> monstrance(context, (level, overgrowth) ->
                        Monstrances.take(level, overgrowth, Monstrances.creature(IdentifierArgument.getId(context, "creature").toString()))))))
                .then(literal("plant").then(argument("block", IdentifierArgument.id()).suggests((context, builder) ->
                        SharedSuggestionProvider.suggestResource(BuiltInRegistries.BLOCK.keySet(), builder)).executes(context -> monstrance(context, (level, overgrowth) ->
                        Monstrances.take(level, overgrowth, Monstrances.plant(IdentifierArgument.getId(context, "block").toString()))))))
                .then(stage)
                .then(literal("away").then(argument("minutes", IntegerArgumentType.integer(1)).executes(context -> monstrance(context, (level, overgrowth) ->
                        overgrowth.seen -= IntegerArgumentType.getInteger(context, "minutes") * 1200L))))
                .then(literal("at").then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(context -> monstrance(context, (level, overgrowth) ->
                {
                    overgrowth.age = MonstranceOpening.ENDS * IntegerArgumentType.getInteger(context, "percent") / 100;
                    overgrowth.held = true;
                }))))
                .then(literal("free").executes(context -> monstrance(context, (level, overgrowth) -> overgrowth.held = false)))
                .then(literal("where").executes(context -> monstrance(context, (level, overgrowth) ->
                {
                })))
                .then(literal("forget").executes(context -> monstrance(context, Monstrances::forget)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> verdure()
    {
        var strain = literal("strain");
        for (var feed : Allele.of(Locus.FEED))
        {
            var feeds = literal(name(feed));
            for (var yield : YIELDS)
            {
                var yields = literal(name(yield));
                for (var temper : TEMPERS)
                    yields.then(literal(name(temper)).executes(context -> monstrance(context, (level, overgrowth) ->
                    {
                        Verdures.clear(level, overgrowth);
                        var overgrowths = OvergrowthState.get(level).overgrowths;
                        overgrowths.set(overgrowths.indexOf(overgrowth), overgrowth.foundedBy(WildStock.PLAIN.bent(feed).bent(yield).bent(temper)));
                    })));
                feeds.then(yields);
            }
            strain.then(feeds);
        }
        return literal("verdure")
                .then(literal("cover").then(argument("blocks", IntegerArgumentType.integer(1, 160)).executes(context -> cover(context, VerdureBlock.RIPE))
                        .then(argument("stage", IntegerArgumentType.integer(0, VerdureBlock.RIPE)).executes(context -> cover(context, IntegerArgumentType.getInteger(context, "stage"))))))
                .then(literal("reach").then(argument("blocks", IntegerArgumentType.integer(0, 160)).executes(context -> monstrance(context, (level, overgrowth) ->
                        overgrowth.spread = IntegerArgumentType.getInteger(context, "blocks")))))
                .then(literal("clear").executes(context -> monstrance(context, Verdures::clear)))
                .then(strain);
    }

    private static String name(Allele gene)
    {
        return gene.name().toLowerCase(Locale.ROOT);
    }

    private static int cover(CommandContext<CommandSourceStack> context, int stage)
    {
        return monstrance(context, (level, overgrowth) ->
        {
            Verdures.clear(level, overgrowth);
            int patches = Verdures.cover(level, overgrowth, IntegerArgumentType.getInteger(context, "blocks"), stage);
            context.getSource().sendSuccess(() -> Component.literal(patches + " patches of its Verdure lie round it"), false);
        });
    }

    static int monstrance(CommandContext<CommandSourceStack> context, BiConsumer<net.minecraft.server.level.ServerLevel, OvergrowthState.Overgrowth> does)
    {
        var source = context.getSource();
        var state = OvergrowthState.get(source.getLevel());
        var overgrowth = state.nearestOpen(BlockPos.containing(source.getPosition()));
        if (overgrowth == null)
        {
            source.sendFailure(Component.literal("No Monstrance in this level"));
            return 0;
        }
        does.accept(source.getLevel(), overgrowth);
        state.setDirty();
        source.sendSuccess(() -> Component.literal("The Monstrance at " + overgrowth.spot.toShortString() + " is at its " + overgrowth.tally.stage().key() + ", "
                + overgrowth.tally.taken().stream().map(KindTally.Kind::id).collect(java.util.stream.Collectors.joining(", ", "having taken: ", ""))), false);
        return 1;
    }

    /** Has the nearest bud open, or brings one up to with none in the level. */
    private static int open(CommandContext<CommandSourceStack> context)
    {
        var source = context.getSource();
        var level = source.getLevel();
        var at = BlockPos.containing(source.getPosition());
        if (OvergrowthState.get(level).nearest(at) == null && bud(context, true) == 0)
            return 0;
        var opened = Monstrances.open(level, OvergrowthState.get(level).nearest(at));
        source.sendSuccess(() -> Component.literal("It opens at " + opened.spot.toShortString()), false);
        return 1;
    }

    /** A strain showing Teeming for review, one small clump of a habit, yielding what is asked. */
    public static Genome teeming(Allele habit, Allele yield)
    {
        return WildStock.PLAIN.bent(habit).bent(Allele.SESSILE).bent(yield).bent(Allele.TEEMING);
    }

    private static int garden(CommandContext<CommandSourceStack> context, int lineages) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = context.getSource().getLevel();
        var state = GlebeState.get(level);
        int stood = 0;
        for (int i = 0; i < lineages * 3 && stood < lineages; i++)
        {
            double around = Math.PI * 2 * i / lineages + (i >= lineages ? 0.4 : 0);
            var ring = player.blockPosition().offset((int) Math.round(Math.cos(around) * GARDEN_RING), 0, (int) Math.round(Math.sin(around) * GARDEN_RING));
            var genome = teeming(Allele.CARPET, YIELDS.get((stood + 2) % YIELDS.size()));
            for (var at : BlockPos.withinBoxByManhattanDistance(ring, 1, 4, 1))
            {
                if (state.glebe().cell(at.asLong()) != null || !state.mayHold(level, at, genome, player.getUUID()))
                    continue;
                int id = state.plant(level, genome, at.immutable(), player.getUUID()).id();
                state.grow(level, GARDEN_STEPS, planting -> planting == id);
                Herbals.planted(player, genome, null);
                stood++;
                break;
            }
        }
        int planted = stood;
        if (planted == 0)
        {
            context.getSource().sendFailure(Component.literal("Nothing near holds them: they want lit soil no glebe grows on"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(planted + " strains showing Teeming stand ripe round you"), false);
        return planted;
    }

    /** Has the garden the caller stands by show a sign it is far enough along for. */
    private static int sign(CommandContext<CommandSourceStack> context, int lineages, Predicate<TeemingGarden> does)
    {
        var source = context.getSource();
        for (var garden : GlebeState.get(source.getLevel()).teemingGardens())
            if (garden.lineages().size() >= lineages && garden.near(source.getPosition(), GARDEN_NEAR))
            {
                if (does.test(garden))
                    source.sendSuccess(() -> Component.literal("Done"), false);
                else
                    source.sendFailure(Component.literal("It has nothing left to say"));
                return 1;
            }
        source.sendFailure(Component.literal("No garden of " + lineages + " lineages showing Teeming near"));
        return 0;
    }

    /** As if a minute passed for every garden and all its odds came up. */
    private static int roll(CommandContext<CommandSourceStack> context)
    {
        var level = context.getSource().getLevel();
        GardenSigns.everyMinute(level, () -> 0);
        int came = GardenBuds.roll(level, () -> 0);
        context.getSource().sendSuccess(() -> Component.literal(came > 0 ? "Its signs showed and a bud came up"
                : "Its signs showed. No bud: a garden of three lineages must have bowed all the way, with over " + TeemingRoll.FROM + " ripe cells"), false);
        return 1;
    }

    private static int lean(CommandContext<CommandSourceStack> context, BiConsumer<GlebeState, BlockPos> does)
    {
        var source = context.getSource();
        var state = GlebeState.get(source.getLevel());
        var at = BlockPos.containing(source.getPosition());
        var spot = state.bowsTo(at);
        if (spot == null)
        {
            source.sendFailure(Component.literal("No garden of three lineages showing Teeming here"));
            return 0;
        }
        does.accept(state, at);
        source.sendSuccess(() -> Component.literal("It bows to " + spot.toShortString()), false);
        return 1;
    }

    /** Brings a bud up where the nearest garden of three lineages bows, or before the caller with none near, of its strains or of three with a feed each. */
    private static int bud(CommandContext<CommandSourceStack> context, boolean mixed)
    {
        var source = context.getSource();
        var level = source.getLevel();
        var at = BlockPos.containing(source.getPosition());
        var garden = GlebeState.get(level).bowsTo(at);
        boolean near = garden != null && garden.closerThan(at, GARDEN_NEAR);
        var spot = near ? garden : at.relative(source.getEntity() == null ? net.minecraft.core.Direction.SOUTH : source.getEntity().getDirection(), 4);
        var strains = near && !mixed ? GlebeState.get(level).strainsAt(spot) : List.<Genome>of();
        if (!GardenBuds.plant(level, spot, strains.isEmpty() ? BUD_STRAINS : strains))
        {
            source.sendFailure(Component.literal("Another bud, or what one opened on, stands within " + TeemingRoll.APART + " blocks"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("A bud comes up at " + spot.toShortString()), false);
        return 1;
    }

    private static int bud(CommandContext<CommandSourceStack> context, BiConsumer<net.minecraft.server.level.ServerLevel, OvergrowthState.Bud> does)
    {
        var source = context.getSource();
        var state = OvergrowthState.get(source.getLevel());
        var bud = state.nearest(BlockPos.containing(source.getPosition()));
        if (bud == null)
        {
            source.sendFailure(Component.literal("No bud in this level"));
            return 0;
        }
        does.accept(source.getLevel(), bud);
        state.setDirty();
        source.sendSuccess(() -> Component.literal("The bud at " + bud.spot.toShortString() + " is " + bud.grown * 100 / BudPosture.GROWS + " percent grown"), false);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> stood(String name, EntityType<? extends Mob> type)
    {
        var command = tempered(name, type, Allele.STALK);
        for (var habit : HABITS)
            command.then(tempered(habit.name().toLowerCase(Locale.ROOT), type, habit));
        return command;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> tempered(String name, EntityType<? extends Mob> type, Allele habit)
    {
        var command = literal(name).executes(context -> stand(context, type, habit, Allele.THORNED));
        for (var temper : TEMPERS)
            command.then(literal(temper.name().toLowerCase(Locale.ROOT)).executes(context -> stand(context, type, habit, temper)));
        return command;
    }

    private static int stand(CommandContext<CommandSourceStack> context, EntityType<? extends Mob> type, Allele habit, Allele temper)
    {
        var source = context.getSource();
        var level = source.getLevel();
        var host = type.create(level, EntitySpawnReason.COMMAND);
        if (host == null)
            return 0;
        var at = source.getPosition();
        host.snapTo(at.x, at.y, at.z, source.getRotation().y, 0);
        level.addFreshEntity(host);
        if (!Changelings.graft(level, host, strain(habit, temper)))
            return 0;
        source.sendSuccess(() -> Component.literal("A strain walks it"), false);
        return 1;
    }

    private static int nearest(CommandContext<CommandSourceStack> context, boolean taken, Consumer<Mob> does)
    {
        var source = context.getSource();
        var at = source.getPosition();
        var host = source.getLevel().getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(REACH), mob -> taken ? Changelings.holds(mob) : Changelings.takes(mob)).stream()
                .min(Comparator.comparingDouble(mob -> mob.distanceToSqr(at)));
        if (host.isEmpty())
        {
            source.sendFailure(Component.literal(taken ? "No Changeling near" : "Nothing near that a strain takes"));
            return 0;
        }
        does.accept(host.get());
        source.sendSuccess(() -> Component.literal("Done"), false);
        return 1;
    }

    private interface Turn
    {
        void on(OvergrowthTruce truce, CommandSourceStack source) throws CommandSyntaxException;
    }

    /** Refused to whoever broke it once, as in play. */
    private static int spare(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var truce = OvergrowthTruce.get(context.getSource().getLevel());
        var player = context.getSource().getPlayerOrException().getUUID();
        truce.spare(player);
        if (!truce.spares(player))
        {
            context.getSource().sendFailure(Component.literal("You broke its truce once: have it forget you first"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("It spares you"), false);
        return 1;
    }

    private static int truce(CommandContext<CommandSourceStack> context, String told, Turn turn) throws CommandSyntaxException
    {
        turn.on(OvergrowthTruce.get(context.getSource().getLevel()), context.getSource());
        context.getSource().sendSuccess(() -> Component.literal(told), false);
        return 1;
    }
}
