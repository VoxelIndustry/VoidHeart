package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.cathedral.BrokenLancetBlock;
import net.voxelindustry.voidheart.common.content.cathedral.CathedralContent;
import net.voxelindustry.voidheart.common.content.cathedral.CathedralSounds;
import net.voxelindustry.voidheart.common.content.cathedral.CenserBlock;
import net.voxelindustry.voidheart.common.content.cathedral.CenserSwing;
import net.voxelindustry.voidheart.common.content.cathedral.CenserTile;
import net.voxelindustry.voidheart.common.content.cathedral.LightShaftTile;
import net.voxelindustry.voidheart.common.content.cathedral.VotiveRackBlock;
import net.voxelindustry.voidheart.common.content.cathedral.VotiveRacks;
import net.voxelindustry.voidheart.common.content.mob.FallenNovice;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBlueprint;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonCell;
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
 * The Cathedral's hazards: a censer swinging under a vault is caught at the bottom and the end of its swing, strikes and throws a player and strikes a husk;
 * a broken lancet's light falls on the floor, and a Fallen standing in it takes half of a blow another takes whole; an Elder by a lit votive rack raises
 * three Novices at once and the rack flares, and a player snuffs it; the plan's hazards stand in generated Cathedrals; and a look at them in a dungeon.
 */
public class CathedralClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 96;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int WAIT_LIMIT = 400;
    private static final int SOUND_DRAWS = 200;
    /** The bench vault's underside, this many blocks over its floor */
    private static final int VAULT = 10;
    /** A blow the light should halve */
    private static final float BLOW = 8;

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
            context.waitTicks(10);
            // All tests share one client, so the camera and HUD go back as they were, whether this passes or not
            var saved = context.computeOnClient(minecraft -> new GameTestKit.ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                GameTestKit.hideGui(context, true);

                context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
                context.runOnClient(CathedralClientTest::checkSoundsResolve);

                long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());

                censerSwings(context, server, waitForChunks);
                censerStrikes(context, server);
                lightWards(context, server, waitForChunks);
                votiveRack(context, server, waitForChunks);
                server.runCommand("gamemode spectator @a");
                expectHeard(List.of(CathedralSounds.CENSER_SWING, CathedralSounds.CENSER_STRIKE, CathedralSounds.VOTIVE_FLARE, CathedralSounds.VOTIVE_SNUFF), "the hazards");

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
        return List.of(CathedralSounds.CENSER_SWING, CathedralSounds.CENSER_CREAK, CathedralSounds.CENSER_STRIKE, CathedralSounds.VOTIVE_SNUFF,
                CathedralSounds.VOTIVE_FLARE);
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

    private static void clear(ServerLevel level, BlockPos o, int fromX, int toX, int fromZ, int toZ, int height, Block floor)
    {
        for (int x = fromX; x <= toX; x++)
        {
            for (int z = fromZ; z <= toZ; z++)
            {
                level.setBlockAndUpdate(o.offset(x, -1, z), floor.defaultBlockState());
                for (int y = 0; y <= height; y++)
                    level.setBlockAndUpdate(o.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
        }
    }

    // The censer -----------------------------------------------------------------------------------------------------------------------

    private static final BlockPos CENSER = new BlockPos(0, 150, 0);

    /** A vault over a floor, a censer swinging east and west under it, seen from the south at the bottom and the end of its swing. */
    private static void censerSwings(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = CENSER;
        var anchor = o.above(VAULT);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            clear(level, o, -10, 10, -3, 3, VAULT + 1, Blocks.POLISHED_ANDESITE);
            for (int x = -10; x <= 10; x++)
                for (int z = -3; z <= 3; z++)
                    level.setBlockAndUpdate(o.offset(x, VAULT, z), Blocks.STONE_BRICKS.defaultBlockState());
            level.setBlockAndUpdate(anchor, CathedralContent.CENSER.defaultBlockState().setValue(CenserBlock.FACING, Direction.EAST));
        });
        context.waitTicks(4);
        double[] swing = server.computeOnServer(minecraft ->
        {
            // Measured by the server's own tick, not by the test, so a censer that never measures fails here
            var tile = (CenserTile) minecraft.overworld().getBlockEntity(anchor);
            return new double[] { tile.length(), tile.amplitude() };
        });
        System.out.println("[Cathedral] the bench censer hangs " + swing[0] + " and swings " + swing[1] + " degrees");
        if (Math.abs(swing[0] - (VAULT - CenserSwing.BOB_HEIGHT)) > 0.01 || swing[1] != CenserSwing.AMPLITUDES[0])
            throw new AssertionError("The bench censer should hang " + (VAULT - CenserSwing.BOB_HEIGHT) + " and swing its widest, hangs " + swing[0] + " swinging " + swing[1]);

        look(server, "minecraft:overworld", o.getX() + 0.5, o.getY() + 5, o.getZ() + 16, o.getX() + 0.5, o.getY() + 4, o.getZ() + 0.5);
        settle(context, waitForChunks);
        long censerSeed = CenserSwing.seed(anchor);
        double length = swing[0], amplitude = swing[1];
        waitForAngle(context, censerSeed, length, amplitude, angle -> Math.abs(angle) < Math.toRadians(3));
        context.takeScreenshot("cathedral-censer-bottom");
        waitForAngle(context, censerSeed, length, amplitude, angle -> Math.abs(angle) > Math.toRadians(amplitude - 2));
        context.takeScreenshot("cathedral-censer-end");
        look(server, "minecraft:overworld", o.getX() + 0.5, o.getY() + 1.6, o.getZ() + 6, o.getX() + 0.5, o.getY() + 6, o.getZ() + 0.5);
        settle(context, waitForChunks);
        waitForAngle(context, censerSeed, length, amplitude, angle -> Math.abs(angle) > Math.toRadians(amplitude / 2) && Math.abs(angle) < Math.toRadians(amplitude / 2 + 3));
        context.takeScreenshot("cathedral-censer-from-below");
    }

    private static void waitForAngle(ClientGameTestContext context, long censerSeed, double length, double amplitude, java.util.function.DoublePredicate wanted)
    {
        for (int tick = 0; tick < CenserSwing.period(length) * 2; tick++)
        {
            long time = context.computeOnClient(minecraft -> minecraft.level.getGameTime());
            if (wanted.test(CenserSwing.angle(censerSeed, time, length, amplitude)))
                return;
            context.waitTick();
        }
        throw new AssertionError("The censer never reached the wanted angle");
    }

    /** A player standing under the anchor is struck as the censer passes and thrown along the swing; then a husk is struck too. */
    private static void censerStrikes(ClientGameTestContext context, TestServerContext server)
    {
        var o = CENSER;
        server.runCommand("gamemode adventure @a");
        server.runCommand("execute in minecraft:overworld run tp @a " + (o.getX() + 0.5) + " " + o.getY() + " " + (o.getZ() + 0.5) + " facing " + o.getX() + " " + (o.getY() + 1) + " " + (o.getZ() + 8));
        context.waitTicks(4);
        float before = server.computeOnServer(minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth());
        waitFor(context, server, "the censer to strike the player", minecraft -> minecraft.getPlayerList().getPlayers().getFirst().getHealth() < before);
        context.takeScreenshot("cathedral-censer-struck");
        context.waitTicks(15);
        double moved = server.computeOnServer(minecraft -> Math.abs(minecraft.getPlayerList().getPlayers().getFirst().getX() - (o.getX() + 0.5)));
        System.out.println("[Cathedral] the censer struck the player and threw them " + moved + " blocks");
        if (moved < 1)
            throw new AssertionError("The censer should throw whoever it strikes along its swing, moved them " + moved);
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect give @a minecraft:instant_health 1 5");

        var husk = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var mob = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
            mob.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
            mob.setNoAi(true);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            return mob.getUUID();
        });
        waitFor(context, server, "the censer to strike the husk", minecraft ->
        {
            var mob = (LivingEntity) minecraft.overworld().getEntity(husk);
            return mob != null && mob.getHealth() < mob.getMaxHealth();
        });
        server.runCommand("kill @e[type=husk]");
    }

    // The light ------------------------------------------------------------------------------------------------------------------------

    private static final BlockPos LIGHT = new BlockPos(40, 150, 0);

    /**
     * A wall with a lancet whose lowest pane is broken, facing south over a floor: its light on the floor, a Fallen in it taking half a blow, and one
     * beside it taking the whole.
     */
    private static void lightWards(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = LIGHT;
        var window = o.above(3);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            clear(level, o, -5, 5, -1, 12, 8, Blocks.POLISHED_ANDESITE);
            for (int x = -5; x <= 5; x++)
                for (int y = 0; y <= 7; y++)
                    level.setBlockAndUpdate(o.offset(x, y, -1), Blocks.STONE_BRICKS.defaultBlockState());
            for (int y = 3; y <= 6; y++)
                level.setBlockAndUpdate(o.offset(0, y, -1), net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("blue_stained_glass_pane")).defaultBlockState());
            level.setBlockAndUpdate(window.relative(Direction.NORTH), CathedralContent.BROKEN_LANCET.defaultBlockState().setValue(BrokenLancetBlock.FACING, Direction.SOUTH));
        });
        var lancet = window.relative(Direction.NORTH);
        context.waitTicks(4);
        look(server, "minecraft:overworld", o.getX() + 6.5, o.getY() + 4, o.getZ() + 9, o.getX() + 0.5, o.getY() + 1, o.getZ() + 2.5);
        settle(context, waitForChunks);
        context.takeScreenshot("cathedral-light-shaft");

        double[] patch = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var tile = (LightShaftTile) level.getBlockEntity(lancet);
            double distance = tile.distance(level, level.getGameTime());
            return new double[] { distance, tile.floor(level, level.getGameTime()) };
        });
        System.out.println("[Cathedral] the light falls " + patch[0] + " from the wall onto a floor at " + patch[1]);
        if (Double.isNaN(patch[0]) || Math.abs(patch[1] - o.getY()) > 0.01)
            throw new AssertionError("The light should fall on the bench's floor at " + o.getY() + ", falls " + patch[0] + " onto " + patch[1]);

        // The wall's inner face is at the lancet's south side
        double litZ = lancet.getZ() + 1 + patch[0];
        var lit = spawnNovice(server, o.getX() + 0.5, o.getY(), litZ);
        var dark = spawnNovice(server, o.getX() + 4.5, o.getY(), litZ);
        context.waitTicks(10);
        context.takeScreenshot("cathedral-light-fallen");
        float[] lost = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var inLight = (LivingEntity) level.getEntity(lit);
            var outOfIt = (LivingEntity) level.getEntity(dark);
            float a = inLight.getHealth(), b = outOfIt.getHealth();
            inLight.hurtServer(level, level.damageSources().generic(), BLOW);
            outOfIt.hurtServer(level, level.damageSources().generic(), BLOW);
            return new float[] { a - inLight.getHealth(), b - outOfIt.getHealth() };
        });
        System.out.println("[Cathedral] a blow of " + BLOW + " took " + lost[0] + " from the Fallen in the light and " + lost[1] + " from the one beside it");
        if (Math.abs(lost[0] - BLOW * LightShaftTile.WARD) > 0.01 || Math.abs(lost[1] - BLOW) > 0.01)
            throw new AssertionError("The light should halve a blow to the Fallen in it, took " + lost[0] + " and " + lost[1]);
        server.runCommand("kill @e[type=!player]");
    }

    private static UUID spawnNovice(TestServerContext server, double x, double y, double z)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var novice = VoidHeartEntities.FALLEN_NOVICE.create(level, EntitySpawnReason.COMMAND);
            novice.snapTo(x, y, z, 180, 0);
            novice.setNoAi(true);
            novice.setPersistenceRequired();
            level.addFreshEntity(novice);
            return novice.getUUID();
        });
    }

    // The votive rack ------------------------------------------------------------------------------------------------------------------

    private static final BlockPos RACK = new BlockPos(80, 150, 0);

    /** An Elder by a lit rack, hunting an armour stand: it raises three Novices at once and the rack flares. Then a player snuffs the rack. */
    private static void votiveRack(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var o = RACK;
        var rack = o.offset(2, 0, 0);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            clear(level, o, -6, 6, -6, 6, 5, Blocks.POLISHED_ANDESITE);
            for (int x = -6; x <= 6; x++)
            {
                for (int z = -6; z <= 6; z++)
                {
                    if (Math.abs(x) == 6 || Math.abs(z) == 6)
                        for (int y = 0; y <= 4; y++)
                            level.setBlockAndUpdate(o.offset(x, y, z), Blocks.GLASS.defaultBlockState());
                }
            }
            level.setBlockAndUpdate(rack, CathedralContent.VOTIVE_RACK.defaultBlockState());
        });
        server.runCommand("execute in minecraft:overworld run tp @a " + (o.getX() + 0.5) + " " + (o.getY() + 6) + " " + (o.getZ() + 9) + " facing " + (o.getX() + 0.5) + " " + o.getY() + " " + (o.getZ() + 0.5));
        settle(context, waitForChunks);

        var elder = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var stand = EntityTypes.ARMOR_STAND.create(level, EntitySpawnReason.COMMAND);
            stand.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 9.5, 0, 0);
            level.addFreshEntity(stand);
            var mob = VoidHeartEntities.FALLEN_ELDER.create(level, EntitySpawnReason.COMMAND);
            mob.snapTo(o.getX() + 0.5, o.getY(), o.getZ() + 0.5, 0, 0);
            mob.setPersistenceRequired();
            level.addFreshEntity(mob);
            ((Mob) mob).setTarget(stand);
            return mob.getUUID();
        });
        waitFor(context, server, "the Elder to raise Novices", minecraft -> novices(minecraft.overworld(), o) > 0);
        context.waitTicks(3);
        context.takeScreenshot("cathedral-votive-raising");
        int raised = server.computeOnServer(minecraft -> novices(minecraft.overworld(), o));
        System.out.println("[Cathedral] the Elder by the lit rack raised " + raised + " Novices at once");
        if (raised != VotiveRacks.RAISED_AT_ONCE)
            throw new AssertionError("An Elder by a lit rack should raise " + VotiveRacks.RAISED_AT_ONCE + " at once, raised " + raised);

        server.runCommand("gamemode adventure @a");
        // Aimed from the eyes at the rack's middle, then snuffed through a real right click, so the targeting and the click's dispatch are tested too
        GameTestKit.aimCamera(server, rack.getX() + 0.5, rack.getY(), rack.getZ() + 2.5, rack.getX() + 0.5, rack.getY() + 0.4, rack.getZ() + 0.5);
        context.waitTicks(4);
        boolean aimed = context.computeOnClient(minecraft -> minecraft.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(rack));
        if (!aimed)
            throw new AssertionError("The player should be looking at the votive rack before right-clicking it");
        GameTestKit.rightClick(context);
        if (server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(rack).getValue(VotiveRackBlock.LIT)))
            throw new AssertionError("A player's empty hand should snuff the rack");
        context.takeScreenshot("cathedral-votive-snuffed");
        server.runCommand("gamemode spectator @a");
        server.runCommand("kill @e[type=!player]");
    }

    private static int novices(ServerLevel level, BlockPos o)
    {
        return level.getEntitiesOfClass(FallenNovice.class, new AABB(o).inflate(8)).size();
    }

    // The dungeon ----------------------------------------------------------------------------------------------------------------------

    private static DungeonAddress find(long seed, DungeonLayout layout)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.CATHEDRAL, 3, index);
            if (DungeonBlueprint.of(seed, address).layout() == layout && !VoidDungeons.plan(seed, address).censers().isEmpty())
                return address;
        }
        throw new AssertionError("No " + layout + " Cathedral with a censer found");
    }

    private static void generate(ServerLevel level, DungeonAddress address)
    {
        var origin = address.origin();
        int edge = address.size().edge();
        for (int z = 0; z < edge; z += 16)
            for (int x = 0; x < edge; x += 16)
                level.getChunk((origin.getX() + x) >> 4, (origin.getZ() + z) >> 4);
    }

    /**
     * Every censer, broken lancet and rack of the plan stands in the world, each censer free to swing and each lancet's light falling on a floor. Returns
     * the first censer's anchor and the first lancet, for a look.
     */
    private static BlockPos[] checkHazardsPlaced(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var plan = VoidDungeons.plan(seed, address);
        var wrong = new ArrayList<String>();
        BlockPos censer = null, lancet = null;
        for (var spot : plan.censers())
        {
            var pos = origin.offset(spot[0], spot[1], spot[2]);
            var state = level.getBlockState(pos);
            if (!state.is(CathedralContent.CENSER) || state.getValue(HorizontalDirectionalBlock.FACING) != Direction.values()[spot[3]])
                wrong.add("censer at " + pos.toShortString() + " is " + state);
            else if (!(level.getBlockEntity(pos) instanceof CenserTile tile))
                wrong.add("no censer machinery at " + pos.toShortString());
            else
            {
                tile.measure(level, level.getGameTime());
                if (tile.length() <= 0)
                    wrong.add("censer at " + pos.toShortString() + " has no room to swing");
                else if (censer == null)
                    censer = pos;
            }
        }
        for (var spot : plan.brokenLancets())
        {
            var pos = origin.offset(spot[0], spot[1], spot[2]);
            var state = level.getBlockState(pos);
            if (!state.is(CathedralContent.BROKEN_LANCET) || state.getValue(HorizontalDirectionalBlock.FACING) != Direction.values()[spot[3]])
                wrong.add("lancet at " + pos.toShortString() + " is " + state);
            else if (!(level.getBlockEntity(pos) instanceof LightShaftTile tile) || Double.isNaN(tile.floor(level, level.getGameTime())))
                wrong.add("lancet at " + pos.toShortString() + " lights no floor");
            else if (lancet == null)
                lancet = pos;
        }
        for (var spot : plan.votiveRacks())
        {
            var pos = origin.offset(spot[0], spot[1], spot[2]);
            if (!level.getBlockState(pos).is(CathedralContent.VOTIVE_RACK))
                wrong.add("rack at " + pos.toShortString() + " is " + level.getBlockState(pos));
        }
        System.out.println("[Cathedral] " + address + ": " + plan.censers().size() + " censers, " + plan.brokenLancets().size() + " broken lancets, "
                + plan.votiveRacks().size() + " votive racks");
        if (!wrong.isEmpty())
            throw new AssertionError("Cathedral hazards out of place: " + wrong.subList(0, Math.min(20, wrong.size())));
        if (censer == null)
            throw new AssertionError("The chosen Cathedral should hold a censer");
        return new BlockPos[] { censer, lancet };
    }

    /** A censer in the dungeon from its nave's floor, and a broken lancet's light if the dungeon has one. */
    private static void inDungeon(ClientGameTestContext context, TestServerContext server, DungeonAddress address, BlockPos[] seen, Runnable waitForChunks)
    {
        var name = "cathedral-" + server.computeOnServer(minecraft -> VoidDungeons.plan(VoidDungeons.level(minecraft).getSeed(), address).blueprint().layout().name().toLowerCase());
        var censer = seen[0];
        double[] eye = server.computeOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var tile = (CenserTile) level.getBlockEntity(censer);
            double floor = censer.getY() - tile.length() - CenserSwing.BOB_HEIGHT;
            // Back off along the nave, across the swing, so the whole arc shows
            var swings = tile.swings();
            var along = swings.getClockWise();
            for (int back = 9; back >= 4; back--)
            {
                var spot = BlockPos.containing(censer.getX() + along.getStepX() * back, floor, censer.getZ() + along.getStepZ() * back);
                if (level.getBlockState(spot).getCollisionShape(level, spot).isEmpty() && level.getBlockState(spot.above()).getCollisionShape(level, spot).isEmpty())
                    return new double[] { spot.getX() + 0.5, floor + EYE_HEIGHT, spot.getZ() + 0.5, floor };
            }
            return new double[] { censer.getX() + along.getStepX() * 5 + 0.5, floor + EYE_HEIGHT, censer.getZ() + along.getStepZ() * 5 + 0.5, floor };
        });
        look(server, eye[0], eye[1], eye[2], censer.getX() + 0.5, eye[3] + 4, censer.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot(name + "-censer");

        var lancet = seen[1];
        if (lancet == null)
            return;
        // Stand somewhere in front of the window with a clear view of both the pane and the patch it lights
        double[] view = server.computeOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var facing = level.getBlockState(lancet).getValue(HorizontalDirectionalBlock.FACING);
            var pane = new net.minecraft.world.phys.Vec3(lancet.getX() + 0.5, lancet.getY() + 0.5, lancet.getZ() + 0.5);
            var tile = (net.voxelindustry.voidheart.common.content.cathedral.LightShaftTile) level.getBlockEntity(lancet);
            double floor = tile.floor(level, level.getGameTime());
            if (Double.isNaN(floor))
                floor = lancet.getY() - 3;
            var patch = new net.minecraft.world.phys.Vec3(pane.x + facing.getStepX() * 2, floor + 0.1, pane.z + facing.getStepZ() * 2);
            for (int out = 7; out >= 3; out--)
            {
                for (int side : new int[] { 3, -3, 2, -2, 0 })
                {
                    var spot = BlockPos.containing(pane.x + facing.getStepX() * out + facing.getClockWise().getStepX() * side, floor,
                            pane.z + facing.getStepZ() * out + facing.getClockWise().getStepZ() * side);
                    if (!level.getBlockState(spot).getCollisionShape(level, spot).isEmpty() || !level.getBlockState(spot.above()).getCollisionShape(level, spot.above()).isEmpty())
                        continue;
                    var from = new net.minecraft.world.phys.Vec3(spot.getX() + 0.5, floor + EYE_HEIGHT, spot.getZ() + 0.5);
                    if (sees(level, from, pane) && sees(level, from, patch))
                        return new double[] { from.x, from.y, from.z, patch.x, (patch.y + pane.y) / 2, patch.z };
                }
            }
            return new double[] { pane.x + facing.getStepX() * 6, pane.y, pane.z + facing.getStepZ() * 6, patch.x, (patch.y + pane.y) / 2, patch.z };
        });
        look(server, view[0], view[1], view[2], view[3], view[4], view[5]);
        settle(context, waitForChunks);
        context.takeScreenshot(name + "-light");
    }

    private static boolean sees(net.minecraft.world.level.Level level, net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 target)
    {
        var hit = level.clip(new net.minecraft.world.level.ClipContext(from, target, net.minecraft.world.level.ClipContext.Block.VISUAL,
                net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getLocation().distanceTo(target) < 0.75;
    }

    private static void waitFor(ClientGameTestContext context, TestServerContext server, String what, Predicate<MinecraftServer> condition)
    {
        for (int tick = 0; tick < WAIT_LIMIT; tick++)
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

    // Puts the eye at x y z: tp places the feet, and the eye stands above them
    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in " + dimension + " run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }
}
