package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;
import net.voxelindustry.voidheart.common.content.rune.face.RuneKeys;
import net.voxelindustry.voidheart.common.content.rune.face.RuneWaits;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What a laid rune tells whoever looks at it: starved, nothing in reach, a full or empty container, a key nothing answers, or the trigger it waits for,
 * following the world as it is mended, and nothing at all to a stranger.
 */
public class RuneWaitClientTest implements FabricClientGameTest
{
    private static final int G = FLAT_GROUND;
    private static final int Y = FLAT_FEET;
    private static final String KEY = "voidheart.rune_wait.";

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = saveClient(context);
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, false);
                context.waitTicks(20);

                stores(context, server);
                triggers(context, server);
                reach(context, server);
                payment(context, server);
                covered(context, server);
                following(context, server);
                strangers(context, server);
            }
            finally
            {
                server.runCommand("gamemode creative @a");
                restoreClient(context, server, saved);
            }
        }
    }

    /** A rune carrying from one barrel to another, through every way the two can leave it with nothing to do. */
    private static void stores(ClientGameTestContext context, TestServerContext server)
    {
        var from = new BlockPos(2, G, 0);
        var into = new BlockPos(4, G, 0);
        barrel(server, from);
        barrel(server, into);
        var mover = rune(Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.TIDE);
        var store = rune(Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        int id = server.computeOnServer(minecraft -> LaidComplexes.get(minecraft.overworld()).lay(minecraft.overworld(), complex -> new LaidComplex(complex,
                        List.of(new LaidComplex.Node(mover, List.of(new RuneFace(from, Direction.UP))),
                                new LaidComplex.Node(store, List.of(new RuneFace(into, Direction.UP)))),
                        List.of(new LaidComplex.Line(0, 1, List.of(new RuneFace(new BlockPos(3, G, 0), Direction.UP))))),
                new FacePower(-1, player(minecraft).getUUID(), Map.of())).id());

        says(context, server, from, "starved", "voidheart.glyph.suffering");
        context.takeScreenshot("rune-wait-starved");
        says(context, server, into, "end", null);

        server.runOnServer(minecraft -> LaidComplexes.get(minecraft.overworld()).power(id).set(Glyph.SUFFERING, FacePower.capacity(2)));
        says(context, server, from, "empty_container", null);

        fill(server, into, Items.DIRT);
        fill(server, from, Items.COBBLESTONE);
        says(context, server, from, "full", null);
        context.takeScreenshot("rune-wait-full");
        says(context, server, into, "full_here", null);
        expect(server.computeOnServer(minecraft -> ((Container) minecraft.overworld().getBlockEntity(from)).getItem(0).getCount()) == 64,
                "Asking why a rune waits should move nothing");

        server.runOnServer(minecraft -> LaidComplexes.get(minecraft.overworld()).rekey(minecraft.overworld(), id, 1, RuneKeys.of(Items.DIAMOND)));
        says(context, server, from, "refused", null);

        // Mended while it is looked at, the line follows
        server.runOnServer(minecraft ->
        {
            LaidComplexes.get(minecraft.overworld()).rekey(minecraft.overworld(), id, 1, null);
            ((Container) minecraft.overworld().getBlockEntity(into)).clearContent();
        });
        waits(context, "resting", null);
        waitFor(context, server, 200, "With room again the rune should carry on", minecraft ->
                ((Container) minecraft.overworld().getBlockEntity(into)).getItem(0).is(Items.COBBLESTONE));
    }

    /** Runes with nothing in their way say what wakes them. */
    private static void triggers(ClientGameTestContext context, TestServerContext server)
    {
        says(context, server, lay(server, 10, null, charged(Glyph.FIERY), rune(Glyph.FIERY, Glyph.TOUCH, Glyph.TREAD), null), "trigger.tread.foe", null);
        says(context, server, lay(server, 12, null, charged(Glyph.OFFERING), rune(Glyph.OFFERING, Glyph.TOUCH, Glyph.APPROACH), null), "resting", null);
        says(context, server, lay(server, 8, null, charged(Glyph.FIERY), rune(Glyph.FIERY, Glyph.TOUCH, Glyph.APPROACH), null), "trigger.approach.foe", null);

        var signal = lay(server, 14, null, charged(Glyph.FIERY), rune(Glyph.FIERY, Glyph.BURST, Glyph.SIGNAL), null);
        says(context, server, signal, "trigger.signal", null);
        // It acts as the signal rises, and with the signal still on waits for the next
        server.runCommand("setblock 14 " + (G - 1) + " 0 redstone_block");
        says(context, server, signal, "signal_held", null);
    }

    /** Runes that woke and found nothing say so, and name what they are keyed to. */
    private static void reach(ClientGameTestContext context, TestServerContext server)
    {
        says(context, server, lay(server, 18, null, charged(Glyph.FIERY), rune(Glyph.FIERY, Glyph.TOUCH, Glyph.BLOCK, Glyph.TIDE), null), "nothing", null);
        says(context, server, lay(server, 20, null, charged(Glyph.FIERY), rune(Glyph.FIERY, Glyph.TOUCH, Glyph.BLOCK, Glyph.TIDE), Items.SAND), "nothing_keyed",
                Items.SAND.getDescriptionId());
        context.takeScreenshot("rune-wait-nothing-keyed");
        says(context, server, lay(server, 22, null, charged(Glyph.FIERY), rune(Glyph.FIERY, Glyph.TOUCH, Glyph.TIDE), null), "nobody", null);
    }

    private static void payment(ClientGameTestContext context, TestServerContext server)
    {
        var planter = rune(Glyph.OFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.TIDE);
        var bare = lay(server, 26, null, Map.of(), planter, null);
        says(context, server, bare, "no_container", null);
        var on = new BlockPos(28, G, 0);
        barrel(server, on);
        lay(server, 28, null, Map.of(), planter, null);
        says(context, server, on, "empty_container", null);
        says(context, server, lay(server, 30, null, charged(Glyph.VOID), rune(Glyph.VOID, Glyph.TOUCH, Glyph.TREAD), null), "void_far", null);
    }

    /** Runes whose face can't be looked at from here, or that wait on another, asked of the server. */
    private static void covered(ClientGameTestContext context, TestServerContext server)
    {
        var into = new BlockPos(42, G, 0);
        barrel(server, into);
        fill(server, into, Items.DIRT);
        server.runCommand("setblock 40 " + Y + " 0 cobblestone");
        int breaker = join(server, new RuneFace(new BlockPos(40, G, 0), Direction.UP), rune(Glyph.SUFFERING, Glyph.TOUCH, Glyph.BLOCK, Glyph.TIDE),
                new RuneFace(into, Direction.UP), rune(Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER), Map.of(Glyph.SUFFERING, FacePower.capacity(2)));
        context.waitTicks(60);
        tells(server, breaker, 0, "full");
        tells(server, breaker, 1, "full_here");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(new BlockPos(40, Y, 0)).is(Blocks.COBBLESTONE)),
                "A breaker with nowhere to store should leave the block, asked or not");

        int chain = join(server, new RuneFace(new BlockPos(46, G, 0), Direction.UP), rune(Glyph.FIERY, Glyph.BURST, Glyph.SIGNAL),
                new RuneFace(new BlockPos(48, G, 0), Direction.UP), rune(Glyph.FIERY, Glyph.TOUCH, Glyph.BLOCK, Glyph.ANSWER), Map.of(Glyph.FIERY, FacePower.capacity(2)));
        context.waitTicks(10);
        tells(server, chain, 1, "trigger.answer");
        server.runCommand("setblock 46 " + (G - 1) + " 0 redstone_block");
        context.waitTicks(60);
        tells(server, chain, 1, "nothing");

        server.runCommand("setblock 52 " + Y + " 0 stone");
        int wall = server.computeOnServer(minecraft -> LaidComplexes.get(minecraft.overworld()).lay(minecraft.overworld(), id -> new LaidComplex(id,
                List.of(new LaidComplex.Node(rune(Glyph.FIERY, Glyph.TOUCH, Glyph.TREAD), List.of(new RuneFace(new BlockPos(52, Y, 0), Direction.SOUTH)))), List.of()),
                new FacePower(-1, player(minecraft).getUUID(), charged(Glyph.FIERY))).id());
        tells(server, wall, 0, "upright");
    }

    /** Runes whose way was cleared or that are fed what they can't use say so, never what stood in their way before. */
    private static void following(ClientGameTestContext context, TestServerContext server)
    {
        // A signal found nobody, then someone came while it held
        var on = lay(server, 60, null, charged(Glyph.FIERY), rune(Glyph.FIERY, Glyph.TOUCH, Glyph.SIGNAL), null);
        int signal = server.computeOnServer(minecraft -> LaidComplexes.get(minecraft.overworld()).gravedOn(new RuneFace(on, Direction.UP)).complex().id());
        context.waitTicks(20);
        server.runCommand("setblock 60 " + (G - 1) + " 0 redstone_block");
        context.waitTicks(40);
        tells(server, signal, 0, "nobody");
        server.runCommand("summon husk 60.5 " + Y + " 0.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
        context.waitTicks(20);
        tells(server, signal, 0, "signal_held");
        server.runCommand("kill @e[type=husk]");

        // A stick carried to a rune that smelts is nothing to it
        var sticks = new BlockPos(64, G, 0);
        barrel(server, sticks);
        server.runOnServer(minecraft -> ((Container) minecraft.overworld().getBlockEntity(sticks)).setItem(0, new ItemStack(Items.STICK)));
        int smelter = join(server, new RuneFace(sticks, Direction.UP), rune(Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.TIDE),
                new RuneFace(new BlockPos(66, G, 0), Direction.UP), rune(Glyph.FIERY, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER),
                Map.of(Glyph.SUFFERING, FacePower.capacity(1), Glyph.FIERY, FacePower.capacity(1)));
        waitFor(context, server, 200, "The stick should be carried off", minecraft -> ((Container) minecraft.overworld().getBlockEntity(sticks)).isEmpty());
        context.waitTicks(60);
        tells(server, smelter, 1, "nothing");

        // Of two barrels fed wheat, only the one that takes it is full
        var wheat = new BlockPos(72, G, 0);
        var full = new BlockPos(74, G, 0);
        var keyed = new BlockPos(70, G, 0);
        for (var barrel : List.of(wheat, full, keyed))
            barrel(server, barrel);
        fill(server, wheat, Items.WHEAT);
        fill(server, full, Items.WHEAT);
        var store = rune(Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.ANSWER);
        int split = server.computeOnServer(minecraft -> LaidComplexes.get(minecraft.overworld()).lay(minecraft.overworld(), id -> new LaidComplex(id,
                        List.of(new LaidComplex.Node(rune(Glyph.SUFFERING, Glyph.TOUCH, Glyph.ITEM, Glyph.TIDE), List.of(new RuneFace(wheat, Direction.UP))),
                                new LaidComplex.Node(store, List.of(new RuneFace(full, Direction.UP))),
                                new LaidComplex.Node(store, List.of(new RuneFace(keyed, Direction.UP))).keyed(RuneKeys.of(Items.WHEAT_SEEDS))),
                        List.of(new LaidComplex.Line(0, 1, List.of(new RuneFace(wheat.east(), Direction.UP))),
                                new LaidComplex.Line(0, 2, List.of(new RuneFace(wheat.west(), Direction.UP))))),
                new FacePower(-1, player(minecraft).getUUID(), Map.of(Glyph.SUFFERING, FacePower.capacity(3)))).id());
        tells(server, split, 0, "full");
        tells(server, split, 1, "full_here");
        tells(server, split, 2, "end");
    }

    /** Two runes two blocks apart on the ground, the first leading to the second, charged for both. */
    private static int join(TestServerContext server, RuneFace first, Rune leads, RuneFace second, Rune follows, Map<Glyph, Integer> charge)
    {
        return server.computeOnServer(minecraft -> LaidComplexes.get(minecraft.overworld()).lay(minecraft.overworld(), id -> new LaidComplex(id,
                        List.of(new LaidComplex.Node(leads, List.of(first)), new LaidComplex.Node(follows, List.of(second))),
                        List.of(new LaidComplex.Line(0, 1, List.of(new RuneFace(first.block().east(), Direction.UP))))),
                new FacePower(-1, player(minecraft).getUUID(), charge)).id());
    }

    private static void tells(TestServerContext server, int id, int node, String reason)
    {
        var told = server.computeOnServer(minecraft ->
        {
            var laid = LaidComplexes.get(minecraft.overworld());
            var complex = laid.complexes().stream().filter(one -> one.id() == id).findFirst().orElseThrow();
            return String.valueOf(RuneWaits.line(minecraft.overworld(), complex, node, laid.power(id)));
        });
        expect(told.contains("'" + KEY + reason + "'"), "Rune " + node + " should wait for " + reason + ", tells " + told);
    }

    /** Someone who neither laid the rune nor shares its owner's covenant is told nothing. */
    private static void strangers(ClientGameTestContext context, TestServerContext server)
    {
        var foreign = lay(server, 34, UUID.randomUUID(), Map.of(), rune(Glyph.FIERY, Glyph.TOUCH, Glyph.TREAD), null);
        server.runCommand("gamemode survival @a");
        says(context, server, foreign, null, null);
        says(context, server, lay(server, 36, null, Map.of(), rune(Glyph.FIERY, Glyph.TOUCH, Glyph.TREAD), null), "starved", "voidheart.glyph.fiery");
    }

    /**
     * Looks at the top of a block until a line shows, and checks it.
     *
     * @param reason the end of the line's key, or null when nothing should be said
     * @param named  the key of what the line names, or null
     */
    private static void says(ClientGameTestContext context, TestServerContext server, BlockPos block, @Nullable String reason, @Nullable String named)
    {
        aimFrom(context, server, block.getX() + 0.5, Y, 2.5, block.getX() + 0.5, G + 1, 0.5, 5);
        context.runOnClient(minecraft -> minecraft.gui.hud.setOverlayMessage(Component.empty(), false));
        if (reason != null)
        {
            waits(context, reason, named);
            return;
        }
        context.waitTicks(80);
        expect(overlay(context).isEmpty(), "Nothing should be said here, got \"" + overlay(context) + "\"");
    }

    private static void waits(ClientGameTestContext context, String reason, @Nullable String named)
    {
        waitForClient(context, 200, "Looking at the rune should say " + reason, minecraft ->
        {
            var line = named == null ? Component.translatable(KEY + reason) : Component.translatable(KEY + reason, Component.translatable(named));
            return overlay(minecraft).equals(line.getString());
        });
    }

    private static Rune rune(Glyph... glyphs)
    {
        return GearRuneClientTest.rune(RuneCarrier.COMPLEX_NODE, glyphs);
    }

    private static Map<Glyph, Integer> charged(Glyph element)
    {
        return Map.of(element, FacePower.capacity(1));
    }

    /** Lays one rune on the ground at this x, its owner the player when none is given. */
    private static BlockPos lay(TestServerContext server, int x, @Nullable UUID owner, Map<Glyph, Integer> charge, Rune rune, @Nullable Item key)
    {
        var on = new BlockPos(x, G, 0);
        server.runOnServer(minecraft -> LaidComplexes.get(minecraft.overworld()).lay(minecraft.overworld(), id ->
        {
            var node = new LaidComplex.Node(rune, List.of(new RuneFace(on, Direction.UP)));
            return new LaidComplex(id, List.of(key == null ? node : node.keyed(RuneKeys.of(key))), List.of());
        }, new FacePower(-1, owner == null ? player(minecraft).getUUID() : owner, charge)));
        return on;
    }

    private static void barrel(TestServerContext server, BlockPos pos)
    {
        server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " barrel[facing=up]");
    }

    private static void fill(TestServerContext server, BlockPos pos, Item item)
    {
        server.runOnServer(minecraft ->
        {
            var barrel = (Container) minecraft.overworld().getBlockEntity(pos);
            for (int slot = 0; slot < barrel.getContainerSize(); slot++)
                barrel.setItem(slot, new ItemStack(item, 64));
        });
    }
}
