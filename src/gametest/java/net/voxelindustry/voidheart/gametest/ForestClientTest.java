package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.forest.ForestContent;
import net.voxelindustry.voidheart.common.content.forest.ForestSounds;
import net.voxelindustry.voidheart.common.content.forest.SnareRootBlock;
import net.voxelindustry.voidheart.common.content.forest.SnareRootTile;
import net.voxelindustry.voidheart.common.content.forest.TideClock;
import net.voxelindustry.voidheart.common.content.forest.TideSpringTile;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonLayout;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

/**
 * The Corrupted Forest's hazards: a pool stirs, floods out ring by ring over the ground round it, poisoning a player and a cow standing there, and drains
 * back; a snare root twitches over a player walking under it, lashes a tangle that holds them, a sword cuts the tangle at once, it lets go by itself,
 * draws up and rearms, and catches a cow too; the plan's springs and snares stand in generated forests, and a look at them in a dungeon.
 */
public class ForestClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 96;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            Runnable waitForChunks = () ->
            {
                context.waitTicks(CHUNK_ARRIVAL_TICKS);
                world.getConnection().waitForChunksRender(true, CHUNK_TIMEOUT_TICKS);
            };
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode spectator @a");
            server.runCommand("difficulty normal");
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            server.runCommand("gamerule spawn_monsters false");
            server.runCommand("gamerule spawn_mobs false");
            context.waitTicks(10);
            // All tests share one client, so the camera and HUD go back as they were, whether this passes or not
            var saved = context.computeOnClient(minecraft -> new GameTestKit.ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                GameTestKit.hideGui(context, true);

                context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
                context.runOnClient(ForestClientTest::checkSoundsResolve);

                long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());

                tide(context, server, waitForChunks);
                snare(context, server, waitForChunks);
                server.runCommand("gamemode spectator @a");
                expectHeard(sounds(), "the hazards");

                for (var layout : new DungeonLayout[] { DungeonLayout.FLOATING, DungeonLayout.BURIED })
                {
                    var address = find(seed, layout);
                    var seen = server.computeOnServer(minecraft -> checkHazardsPlaced(minecraft, address, seed));
                    inDungeon(context, server, address, seen, waitForChunks);
                }
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
                GameTestKit.restoreClient(context, server, saved);
            }
        }
    }

    private static List<SoundEvent> sounds()
    {
        return List.of(ForestSounds.TIDE_STIR, ForestSounds.TIDE_RISE, ForestSounds.TIDE_DRAIN, ForestSounds.SNARE_RUSTLE, ForestSounds.SNARE_LASH);
    }

    private static void checkSoundsResolve(Minecraft minecraft)
    {
        var random = RandomSource.create(11);
        for (var event : sounds())
        {
            var events = minecraft.getSoundManager().getSoundEvent(event.location());
            if (events == null)
                throw new AssertionError("The client does not know the sound " + event.location());
            var files = new java.util.HashSet<Identifier>();
            for (int draw = 0; draw < SOUND_DRAWS; draw++)
                files.add(events.getSound(random).getPath());
            for (var file : files)
            {
                if (minecraft.getResourceManager().getResource(file).isEmpty())
                    throw new AssertionError(event.location() + " picks the missing file " + file);
            }
        }
    }

    private static void expectHeard(List<SoundEvent> events, String where)
    {
        var missing = events.stream().map(SoundEvent::location).filter(location -> !HEARD.contains(location)).toList();
        if (!missing.isEmpty())
            throw new AssertionError("Never heard " + missing + " during " + where);
    }

    private static void clear(ServerLevel level, BlockPos o, int reach, int height, Block floor)
    {
        for (int x = -reach; x <= reach; x++)
        {
            for (int z = -reach; z <= reach; z++)
            {
                for (int y = -4; y <= -2; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.MUD.defaultBlockState());
                level.setBlockAndUpdate(o.offset(x, -1, z), floor.defaultBlockState());
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    // The tide -------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos POOL = new BlockPos(0, 150, 0);

    /**
     * A 3x3 pool sunk two deep into moss, its spring under the middle. Waits for it to stir, flood and drain, with a player two rings out and a cow one.
     */
    private static void tide(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = POOL;
        var spring = o.offset(0, -3, 0);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            clear(level, o, 9, 4, Blocks.MOSS_BLOCK);
            for (int x = -1; x <= 1; x++)
            {
                for (int z = -1; z <= 1; z++)
                {
                    level.setBlockAndUpdate(o.offset(x, -1, z), Blocks.WATER.defaultBlockState());
                    level.setBlockAndUpdate(o.offset(x, -2, z), Blocks.WATER.defaultBlockState());
                }
            }
            level.setBlockAndUpdate(spring, ForestContent.TIDE_SPRING.defaultBlockState());
        });
        context.waitTicks(4);
        long tideSeed = TideClock.seed(spring);
        int[] rings = server.computeOnServer(minecraft ->
        {
            var tile = (TideSpringTile) minecraft.overworld().getBlockEntity(spring);
            var found = tile.rings(minecraft.overworld());
            return new int[] { tile.surface(minecraft.overworld()).size(), found.get(0).size(), found.get(1).size(), found.get(2).size(), found.get(3).size() };
        });
        System.out.println("[Forest] the bench pool has " + rings[0] + " surface cells, rings of " + rings[1] + ", " + rings[2] + ", " + rings[3] + ", " + rings[4]);
        if (rings[0] != 9 || rings[1] != 9 || rings[2] != 12 || rings[3] != 16 || rings[4] != 20)
            throw new AssertionError("The bench pool should flood 9 cells over it and rings of 12, 16 and 20, found " + java.util.Arrays.toString(rings));

        // Let any flood under way drain first, then wait for the next stir
        waitForStage(context, tideSeed, TideClock.Stage.LOW);
        int untilStir = context.computeOnClient(minecraft -> TideClock.untilStir(tideSeed, minecraft.level.getGameTime()));
        if (untilStir > 60)
            context.waitTicks(untilStir - 60);

        server.runCommand("gamemode adventure @a");
        server.runCommand("effect clear @a");
        look(server, "minecraft:overworld", o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 3.5, o.getX() + 0.5, o.getY() - 0.5, o.getZ() + 0.5);
        var cow = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var animal = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            animal.snapTo(o.getX() + 2.5, o.getY(), o.getZ() + 0.5, 90, 0);
            animal.setNoAi(true);
            animal.setPersistenceRequired();
            level.addFreshEntity(animal);
            return animal.getUUID();
        });
        settle(context, waitForChunks);
        waitForStage(context, tideSeed, TideClock.Stage.STIRRING);
        context.waitTicks(20);
        context.takeScreenshot("forest-tide-stirring");

        waitForStage(context, tideSeed, TideClock.Stage.HIGH);
        context.waitTicks(30);
        context.takeScreenshot("forest-tide-high");
        var flooded = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var animal = (LivingEntity) level.getEntity(cow);
            int wet = 0;
            for (int x = -4; x <= 4; x++)
                for (int z = -4; z <= 4; z++)
                    if (level.getBlockState(o.offset(x, 0, z)).is(ForestContent.TOXIC_FLOOD))
                        wet++;
            return new Object[] { wet, player.hasEffect(MobEffects.POISON), animal.hasEffect(MobEffects.POISON),
                    level.getBlockState(player.blockPosition()).is(ForestContent.TOXIC_FLOOD) };
        });
        System.out.println("[Forest] the high tide covers " + flooded[0] + " cells; the player poisoned " + flooded[1] + ", the cow " + flooded[2]);
        if ((int) flooded[0] != 9 + 12 + 16 + 20)
            throw new AssertionError("The high tide should cover the pool and three rings, 57 cells, covers " + flooded[0]);
        if (!(boolean) flooded[3] || !(boolean) flooded[1] || !(boolean) flooded[2])
            throw new AssertionError("The player and the cow standing in the tide should be in it and poisoned: " + java.util.Arrays.toString(flooded));

        // Turn away from the pool to look over the tide, then wait for it to go
        look(server, "minecraft:overworld", o.getX() + 6.5, o.getY() + 3, o.getZ() + 6.5, o.getX() + 0.5, o.getY(), o.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("forest-tide-over-the-ground");
        waitForStage(context, tideSeed, TideClock.Stage.LOW);
        context.waitTicks(4);
        int left = server.computeOnServer(minecraft ->
        {
            int wet = 0;
            for (int x = -5; x <= 5; x++)
                for (int z = -5; z <= 5; z++)
                    if (minecraft.overworld().getBlockState(o.offset(x, 0, z)).is(ForestContent.TOXIC_FLOOD))
                        wet++;
            return wet;
        });
        if (left != 0)
            throw new AssertionError("The tide should drain away entirely, left " + left + " cells");
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(cow).discard());
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect clear @a");
    }

    private static void waitForStage(ClientGameTestContext context, long seed, TideClock.Stage stage)
    {
        long now = context.computeOnClient(minecraft -> minecraft.level.getGameTime());
        for (int tick = 0; tick < TideClock.period(seed) + 20; tick++)
        {
            if (TideClock.stage(seed, now + tick) == stage)
            {
                if (tick > 0)
                    context.waitTicks(tick);
                return;
            }
        }
        throw new AssertionError("The tide never reached " + stage);
    }

    // The snare ------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos SNARE = new BlockPos(40, 150, 0);

    /**
     * A root hung from a leaf canopy three blocks over moss. A player stepping under it is tangled and held, a sword cuts the tangle at once, the root
     * draws up and rearms, and catches a cow next.
     */
    private static void snare(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = SNARE;
        var root = o.above(SnareRootTile.DROP);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            clear(level, o, 5, 5, Blocks.MOSS_BLOCK);
            for (int x = -2; x <= 2; x++)
                for (int z = -2; z <= 2; z++)
                    level.setBlockAndUpdate(o.offset(x, SnareRootTile.DROP + 1, z), Blocks.DARK_OAK_LEAVES.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
            level.setBlockAndUpdate(root, ForestContent.SNARE_ROOT.defaultBlockState());
        });
        server.runCommand("gamemode adventure @a");
        look(server, "minecraft:overworld", o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 4.5, o.getX() + 0.5, o.getY() + 2.5, o.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("forest-snare-armed");

        // Step under it, facing away so the shot shows the tangle round the player's legs from above
        look(server, "minecraft:overworld", o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 0.5, o.getX() + 0.5, o.getY(), o.getZ() + 2.5);
        waitFor(context, server, "the snare to twitch", minecraft -> stage(minecraft, root) == SnareRootBlock.Stage.TWITCH);
        context.takeScreenshot("forest-snare-twitch");
        waitFor(context, server, "the snare to lash", minecraft -> stage(minecraft, root) == SnareRootBlock.Stage.LASHED);
        boolean tied = server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(o).is(ForestContent.SNARE_TANGLE)
                                                           && minecraft.overworld().getBlockState(o.above()).is(ForestContent.SNARE_TANGLE));
        if (!tied)
            throw new AssertionError("The snare should tangle the player's feet and chest");
        context.waitTicks(4);
        context.takeScreenshot("forest-snare-lashed");

        // Held: walking forward for a second gets nowhere
        var before = context.computeOnClient(minecraft -> minecraft.player.position());
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(20);
        context.getInput().releaseKey(options -> options.keyUp);
        var after = context.computeOnClient(minecraft -> minecraft.player.position());
        double moved = Math.hypot(after.x - before.x, after.z - before.z);
        System.out.println("[Forest] a second's walk in the tangle moved the player " + moved);
        if (moved > 0.25)
            throw new AssertionError("The tangle should hold the player, who walked " + moved);

        // A sword cuts it at once; a bare hand takes a while
        float[] progress = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = minecraft.getPlayerList().getPlayers().getFirst();
            var state = level.getBlockState(o);
            float hand = state.getDestroyProgress(player, level, o);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            float sword = state.getDestroyProgress(player, level, o);
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            return new float[] { hand, sword };
        });
        System.out.println("[Forest] a tangle breaks " + progress[0] + " a tick by hand and " + progress[1] + " with a sword");
        if (progress[1] < 1 || progress[0] >= 0.2F)
            throw new AssertionError("A sword should cut a tangle at once and a hand slowly: " + java.util.Arrays.toString(progress));

        // It lets go by itself, draws up, and rearms
        waitFor(context, server, "the tangle to let go", minecraft -> !minecraft.overworld().getBlockState(o).is(ForestContent.SNARE_TANGLE), SnareRootTile.HOLD_TICKS + 40);
        waitFor(context, server, "the snare to draw up", minecraft -> stage(minecraft, root) == SnareRootBlock.Stage.DRAWN);
        server.runCommand("gamemode spectator @a");
        look(server, "minecraft:overworld", o.getX() + 0.5, o.getY() + EYE_HEIGHT, o.getZ() + 4.5, o.getX() + 0.5, o.getY() + 2.5, o.getZ() + 0.5);
        context.waitTicks(4);
        context.takeScreenshot("forest-snare-drawn");
        waitFor(context, server, "the snare to rearm", minecraft -> stage(minecraft, root) == SnareRootBlock.Stage.ARMED, SnareRootTile.REARM_TICKS + 40);

        // A cow walked under it is caught too
        UUID cow = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var animal = EntityTypes.COW.create(level, EntitySpawnReason.COMMAND);
            animal.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
            animal.setPersistenceRequired();
            level.addFreshEntity(animal);
            return animal.getUUID();
        });
        waitFor(context, server, "the snare to catch the cow", minecraft -> stage(minecraft, root) == SnareRootBlock.Stage.LASHED);
        boolean cowTied = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var feet = level.getEntity(cow).blockPosition();
            return level.getBlockState(feet).is(ForestContent.SNARE_TANGLE);
        });
        if (!cowTied)
            throw new AssertionError("The snare should tangle a cow walked under it");
        context.waitTicks(4);
        context.takeScreenshot("forest-snare-cow");

        // A player with a sword cuts the tangle round the cow's head through a real click, so the targeting and the attack's path are tested too.
        // Aimed over the cow's back, at the top of the block, so the click lands on the tangle and not on the cow.
        server.runCommand("gamemode survival @a");
        server.runCommand("item replace entity @a weapon.mainhand with minecraft:iron_sword");
        var head = o.above();
        GameTestKit.aimCamera(server, o.getX() + 0.5, o.getY(), o.getZ() + 3.5, o.getX() + 0.5, o.getY() + 1.85, o.getZ() + 0.5);
        context.waitTicks(4);
        boolean aimed = context.computeOnClient(minecraft -> minecraft.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit && hit.getBlockPos().equals(head));
        if (!aimed)
            throw new AssertionError("The player should be looking at the tangle round the cow's head before cutting it");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, "the sword to cut the tangle", minecraft -> !minecraft.overworld().getBlockState(head).is(ForestContent.SNARE_TANGLE), 10);
        server.runCommand("clear @a");
        server.runCommand("gamemode spectator @a");
        server.runOnServer(minecraft -> minecraft.overworld().getEntity(cow).discard());
    }

    private static SnareRootBlock.Stage stage(MinecraftServer minecraft, BlockPos root)
    {
        var state = minecraft.overworld().getBlockState(root);
        return state.is(ForestContent.SNARE_ROOT) ? state.getValue(SnareRootBlock.STAGE) : null;
    }

    // Generated forests ----------------------------------------------------------------------------------------------------------------

    private static DungeonAddress find(long seed, DungeonLayout layout)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.FOREST, 3, index);
            var plan = VoidDungeons.plan(seed, address);
            if (DungeonBlueprint.of(seed, address).layout() == layout && !plan.tideSprings().isEmpty() && !plan.snareRoots().isEmpty())
                return address;
        }
        throw new AssertionError("No " + layout + " Forest with a tide spring and a snare root found");
    }

    private static void generate(ServerLevel level, DungeonAddress address)
    {
        var origin = address.origin();
        int edge = address.size().edge();
        for (int z = 0; z < edge; z += 16)
            for (int x = 0; x < edge; x += 16)
                level.getChunk((origin.getX() + x) >> 4, (origin.getZ() + z) >> 4);
    }

    private static BlockPos[] checkHazardsPlaced(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var plan = VoidDungeons.plan(seed, address);
        var wrong = new ArrayList<String>();
        BlockPos spring = null, snare = null;
        int largest = 0;
        for (var spot : plan.tideSprings())
        {
            var pos = origin.offset(spot[0], spot[1], spot[2]);
            if (!(level.getBlockEntity(pos) instanceof TideSpringTile tile))
            {
                wrong.add("spring at " + pos.toShortString() + " is " + level.getBlockState(pos));
                continue;
            }
            var rings = tile.rings(level);
            int open = rings.getFirst().size();
            if (open < 4)
                wrong.add("spring at " + pos.toShortString() + " finds only " + open + " open cells over its pool");
            else if (open > largest)
            {
                largest = open;
                spring = pos;
            }
        }
        for (var spot : plan.snareRoots())
        {
            var pos = origin.offset(spot[0], spot[1], spot[2]);
            var state = level.getBlockState(pos);
            if (!state.is(ForestContent.SNARE_ROOT) || !(level.getBlockEntity(pos) instanceof SnareRootTile))
                wrong.add("snare at " + pos.toShortString() + " is " + state);
            else if (!level.getBlockState(pos.above()).is(net.minecraft.tags.BlockTags.LEAVES))
                wrong.add("snare at " + pos.toShortString() + " hangs from " + level.getBlockState(pos.above()));
            else if (snare == null)
                snare = pos;
        }
        System.out.println("[Forest] " + address + ": " + plan.tideSprings().size() + " tide springs, " + plan.snareRoots().size() + " snare roots");
        if (!wrong.isEmpty())
            throw new AssertionError("Forest hazards out of place: " + wrong.subList(0, Math.min(20, wrong.size())));
        return new BlockPos[] { spring, snare };
    }

    /** The largest flooding pool at its high tide from beside it, and a snare from a few blocks off. */
    private static void inDungeon(ClientGameTestContext context, TestServerContext server, DungeonAddress address, BlockPos[] seen, Runnable waitForChunks)
    {
        var name = "forest-" + server.computeOnServer(minecraft -> VoidDungeons.plan(VoidDungeons.level(minecraft).getSeed(), address).blueprint().layout().name().toLowerCase());
        var spring = seen[0];
        if (spring != null)
        {
            double[] view = server.computeOnServer(minecraft ->
            {
                var level = VoidDungeons.level(minecraft);
                var tile = (TideSpringTile) level.getBlockEntity(spring);
                var rings = tile.rings(level);
                var middle = rings.getFirst().get(rings.getFirst().size() / 2);
                var outer = rings.get(TideClock.REACH).isEmpty() ? middle : rings.get(TideClock.REACH).getFirst();
                double dx = outer[0] - middle[0], dz = outer[2] - middle[2];
                double length = Math.max(1, Math.hypot(dx, dz));
                return new double[] { outer[0] + 0.5 + dx / length * 3, outer[1] + 2.5, outer[2] + 0.5 + dz / length * 3, middle[0] + 0.5, middle[1], middle[2] + 0.5 };
            });
            look(server, view[0], view[1], view[2], view[3], view[4], view[5]);
            settle(context, waitForChunks);
            long tideSeed = TideClock.seed(spring);
            waitForStage(context, tideSeed, TideClock.Stage.LOW);
            context.takeScreenshot(name + "-pool-low");
            waitForStage(context, tideSeed, TideClock.Stage.HIGH);
            context.waitTicks(20);
            context.takeScreenshot(name + "-pool-high");
        }
        var snare = seen[1];
        if (snare != null)
        {
            look(server, snare.getX() + 3.5, snare.getY() - 1.5, snare.getZ() + 3.5, snare.getX() + 0.5, snare.getY() - 0.5, snare.getZ() + 0.5);
            settle(context, waitForChunks);
            context.takeScreenshot(name + "-snare");
        }
    }

    private static void waitFor(ClientGameTestContext context, TestServerContext server, String what, Predicate<MinecraftServer> condition)
    {
        waitFor(context, server, what, condition, WAIT_LIMIT);
    }

    private static void waitFor(ClientGameTestContext context, TestServerContext server, String what, Predicate<MinecraftServer> condition, int limit)
    {
        for (int tick = 0; tick < limit; tick++)
        {
            if (server.computeOnServer(condition::test))
                return;
            context.waitTick();
        }
        throw new AssertionError("Timed out waiting for " + what);
    }

    private static void settle(ClientGameTestContext context, Runnable waitForChunks)
    {
        context.waitTicks(10);
        waitForChunks.run();
        context.waitTicks(SETTLE_TICKS);
    }

    private static void look(TestServerContext server, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        look(server, "voidheart:dungeons", x, y, z, targetX, targetY, targetZ);
    }

    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }
}
