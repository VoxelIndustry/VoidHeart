package net.voxelindustry.voidheart.common.energy.reactor;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageBlockItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.List;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Startup registrar for W10 Contravoid reactor, called once by EnergySetup.
 */
public final class ContravoidReactorContent
{
    public static Block CONTRAVOID_REACTOR_CORE;
    public static Block REACTOR_CONTAINMENT;
    public static Block REACTOR_INTAKE;
    /** The green fire a failed Fiery reactor throws out of its wound. */
    public static Block WOUND_FIRE;

    public static BlockEntityType<ContravoidReactorTile> CONTRAVOID_REACTOR_TILE;
    public static BlockEntityType<ReactorIntakeTile>     REACTOR_INTAKE_TILE;
    public static net.fabricmc.fabric.api.menu.v1.ExtendedMenuType<ReactorIntakeMenu, net.minecraft.core.BlockPos> REACTOR_INTAKE_MENU;

    private static final List<String> FUELS = List.of("contravoid", "stillness", "fiery", "suffering", "allicium");

    private ContravoidReactorContent()
    {
    }

    /**
     * As hard and blast proof as obsidian, and never moved by pistons, so only a player's own hand breaches it.
     */
    private static BlockBehaviour.Properties shell(MapColor color)
    {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(5F, 1200F)
                .pushReaction(PushReaction.IMMOVEABLE)
                .sound(SoundType.STONE);
    }

    public static void register()
    {
        CONTRAVOID_REACTOR_CORE = VoidHeartBlocks.registerBlock("contravoid_reactor_core", ContravoidReactorCoreBlock::new,
                shell(MapColor.COLOR_PURPLE).noOcclusion(), true);
        REACTOR_CONTAINMENT = VoidHeartBlocks.registerBlock("reactor_containment", ReactorContainmentBlock::new, shell(MapColor.COLOR_BLACK), true);
        // The storage's item already carries one essence on the stack and lists it in its tooltip
        REACTOR_INTAKE = VoidHeartBlocks.registerBlock("reactor_intake", ReactorIntakeBlock::new, shell(MapColor.COLOR_BLACK), RavenousStorageBlockItem::new);
        WOUND_FIRE = VoidHeartBlocks.registerBlock("wound_fire", WoundFireBlock::new, BlockBehaviour.Properties.of()
                .mapColor(MapColor.EMERALD)
                .replaceable()
                .noCollision()
                .instabreak()
                .lightLevel(state -> 15)
                .sound(SoundType.WOOL)
                .pushReaction(PushReaction.POPPED), false);

        VoidHeartTiles.registerTile(CONTRAVOID_REACTOR_TILE = FabricBlockEntityTypeBuilder.create(ContravoidReactorTile::new, CONTRAVOID_REACTOR_CORE).build(),
                "contravoid_reactor_core");
        VoidHeartTiles.registerTile(REACTOR_INTAKE_TILE = FabricBlockEntityTypeBuilder.create(ReactorIntakeTile::new, REACTOR_INTAKE).build(), "reactor_intake");
        REACTOR_INTAKE_MENU = net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.MENU,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(net.voxelindustry.voidheart.VoidHeart.MODID, "reactor_intake"),
                new net.fabricmc.fabric.api.menu.v1.ExtendedMenuType<>(ReactorIntakeMenu::new, net.minecraft.core.BlockPos.STREAM_CODEC));

        ReactorScars.registerPayloads();
        ReactorPulsePayload.register();
        ReactorScars.register();
        ReactorAftermaths.register();
        ReactorPulse.register();
    }

    /**
     * /voidheart energy reactor fill &lt;pos&gt; &lt;contravoid|stillness|fiery|suffering|allicium&gt; &lt;amount&gt; puts fuel straight into the intakes of
     * the reactor at pos (its core, or any block of its shell), for review; allicium is counted in shards. fail and scars review failures.
     */
    public static void registerCommands(LiteralArgumentBuilder<CommandSourceStack> energy)
    {
        energy.then(literal("reactor")
                .then(literal("fill")
                        .then(argument("pos", BlockPosArgument.blockPos())
                                .then(argument("fuel", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(FUELS, builder))
                                        .then(argument("amount", IntegerArgumentType.integer(1))
                                                .executes(ContravoidReactorContent::fill)))))
                .then(literal("seed")
                        .then(argument("pos", BlockPosArgument.blockPos())
                                .executes(ContravoidReactorContent::seed)))
                .then(literal("fail")
                        .then(argument("pos", BlockPosArgument.blockPos())
                                .executes(context -> failNow(context, false))
                                .then(argument("contravoid", IntegerArgumentType.integer(0, 100))
                                        .then(argument("essence", IntegerArgumentType.integer(0, 100))
                                                .then(argument("fuel", StringArgumentType.word())
                                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(AFTERMATHS, builder))
                                                        .executes(context -> failNow(context, true)))))))
                .then(literal("scars")
                        .executes(ContravoidReactorContent::listScars)
                        .then(literal("clear")
                                .executes(ContravoidReactorContent::clearScars))));
    }

    private static final List<String> AFTERMATHS = List.of("stillness", "fiery", "suffering", "allicium");

    /**
     * /voidheart energy reactor fail &lt;pos&gt; [&lt;contravoid%&gt; &lt;essence%&gt; &lt;fuel&gt;] fails the reactor at pos at once, for review, its scar
     * sized by what its intakes hold or by the fills and fuel given.
     */
    private static int failNow(CommandContext<CommandSourceStack> context, boolean given) throws CommandSyntaxException
    {
        var source = context.getSource();
        var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        var level = source.getLevel();
        var core = level.getBlockEntity(pos) instanceof ContravoidReactorTile tile ? tile : ContravoidReactorTile.coreAround(level, pos);
        if (core == null)
        {
            source.sendFailure(Component.literal("No Contravoid Reactor at " + pos.toShortString()));
            return 0;
        }
        Float contravoid = null;
        Float essence = null;
        ReactorEssence aftermath = null;
        if (given)
        {
            var name = StringArgumentType.getString(context, "fuel");
            if (!AFTERMATHS.contains(name))
            {
                source.sendFailure(Component.literal("A reactor burns stillness, fiery, suffering or allicium"));
                return 0;
            }
            aftermath = ReactorEssence.valueOf(name.toUpperCase(java.util.Locale.ROOT));
            contravoid = IntegerArgumentType.getInteger(context, "contravoid") / 100F;
            essence = IntegerArgumentType.getInteger(context, "essence") / 100F;
        }
        var scar = core.failNow(level, contravoid, essence, aftermath);
        source.sendSuccess(() -> Component.literal("The reactor failed: " + describe(scar, level.getGameTime())), true);
        return 1;
    }

    /**
     * /voidheart energy reactor scars lists the scars in the caller's level.
     */
    private static int listScars(CommandContext<CommandSourceStack> context)
    {
        var source = context.getSource();
        var level = source.getLevel();
        var scars = ReactorScars.get(level).all();
        if (scars.isEmpty())
        {
            source.sendSuccess(() -> Component.literal("No reactor scars in this level"), false);
            return 0;
        }
        for (var scar : scars)
            source.sendSuccess(() -> Component.literal("#" + scar.id() + " " + describe(scar, level.getGameTime())), false);
        return scars.size();
    }

    private static int clearScars(CommandContext<CommandSourceStack> context)
    {
        var source = context.getSource();
        var count = ReactorScars.get(source.getLevel()).clear(source.getLevel());
        source.sendSuccess(() -> Component.literal("Cleared " + count + " reactor scars"), true);
        return count;
    }

    private static String describe(ReactorScar scar, long tick)
    {
        var elapsed = tick - scar.start();
        return (scar.exit() ? "exit scar" : "scar") + " at " + scar.x() + " " + scar.y() + " " + scar.z()
               + ", dead zone " + Math.round(scar.radiusAt(tick)) + "/" + Math.round(scar.radius()) + " blocks for "
               + Math.max(0, (scar.deadTicks() - elapsed) / 20) + " s"
               + (scar.aftermath() == null ? ", no aftermath"
                                           : ", " + scar.aftermath().name().toLowerCase(java.util.Locale.ROOT) + " aftermath for "
                                             + Math.max(0, (scar.aftermathTicks() - elapsed) / 20) + " s");
    }

    /**
     * /voidheart energy reactor seed &lt;pos&gt; brings the reactor to the edge of its next fractal seed, which it throws off within a few ticks of
     * burning, for review.
     */
    private static int seed(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var source = context.getSource();
        var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        var level = source.getLevel();
        var core = level.getBlockEntity(pos) instanceof ContravoidReactorTile tile ? tile : ContravoidReactorTile.coreAround(level, pos);
        if (core == null)
        {
            source.sendFailure(Component.literal("No Contravoid Reactor at " + pos.toShortString()));
            return 0;
        }
        core.primeSeed();
        source.sendSuccess(() -> Component.literal("The reactor throws off a seed within a few ticks of burning"), false);
        return 1;
    }

    private static int fill(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var source = context.getSource();
        var pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        var name = StringArgumentType.getString(context, "fuel");
        var type = typeNamed(name);
        if (type == null && !name.equals("allicium"))
        {
            source.sendFailure(Component.literal("Reactors take contravoid, stillness, fiery, suffering or allicium"));
            return 0;
        }

        var level = source.getLevel();
        var core = level.getBlockEntity(pos) instanceof ContravoidReactorTile tile ? tile : ContravoidReactorTile.coreAround(level, pos);
        if (core == null)
        {
            source.sendFailure(Component.literal("No Contravoid Reactor at " + pos.toShortString()));
            return 0;
        }
        if (type == null)
        {
            var shards = core.fillAllicium(IntegerArgumentType.getInteger(context, "amount"));
            if (shards == 0)
            {
                source.sendFailure(Component.literal("Neither intake takes allicium now: it goes across from the Contravoid, in place of an essence"));
                return 0;
            }
            source.sendSuccess(() -> Component.literal("Filled " + shards + " allicium shards"), false);
            return shards;
        }

        var filled = core.fill(type, IntegerArgumentType.getInteger(context, "amount"));
        if (filled == 0)
        {
            source.sendFailure(Component.literal("Neither intake takes " + name + " now: one must hold Contravoid and the other one essence"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Filled " + filled + " " + name), false);
        return filled;
    }

    private static EssenceType typeNamed(String name)
    {
        return switch (name)
        {
            case "contravoid" -> EssenceRegistry.CONTRAVOID;
            case "stillness" -> EssenceRegistry.STILLNESS;
            case "fiery" -> EssenceRegistry.FIERY;
            case "suffering" -> EssenceRegistry.SUFFERING;
            default -> null;
        };
    }
}
