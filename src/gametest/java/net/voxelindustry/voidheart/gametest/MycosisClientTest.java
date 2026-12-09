package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.voxelindustry.voidheart.common.content.mycosis.EmberCreep;
import net.voxelindustry.voidheart.common.content.mycosis.EmberMyceliumBlock;
import net.voxelindustry.voidheart.common.content.mycosis.MycosisContent;
import net.voxelindustry.voidheart.common.content.mycosis.MycosisSounds;
import net.voxelindustry.voidheart.common.content.mycosis.PuffballCycle;
import net.voxelindustry.voidheart.common.content.mycosis.SporePuffballBlock;
import net.voxelindustry.voidheart.common.content.mycosis.SporePuffballTile;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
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
 * The Mycosis Hell's hazards: a puffball swells as a player comes near and bursts into a cloud that blinds and sickens the player and a mob beside it; a
 * puffball's cloud spreads to a campfire and flashes, hurting and setting alight a mob in it and waking the ember mycelium under it; an arrow through a
 * puffball sets it off; a player stepping on ember mycelium wakes it, it catches and sets them alight, creeps along the patch slower than walking and
 * burns out to ash, all without a fire block; and in a real Mycosis every puffball and ember cell stands where the plan put it.
 */
public class MycosisClientTest implements FabricClientGameTest
{
    private static final int MAX_SEARCH = 96;
    private static final int CHUNK_ARRIVAL_TICKS = 30;
    private static final int CHUNK_TIMEOUT_TICKS = 600;
    private static final int SETTLE_TICKS = 30;
    private static final double EYE_HEIGHT = 1.62;
    private static final int SOUND_DRAWS = 200;
    private static final int SWELL_LIMIT = 40;
    private static final int FLASH_LIMIT = PuffballCycle.CLOUD_TICKS;
    private static final int CREEP_LIMIT = 400;

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();

    // The bench: a netherrack floor whose top layer is at FLOOR's height ----------------------------------------------------------------
    private static final BlockPos FLOOR = new BlockPos(0, 149, 0);
    /** A puffball a player walks up to, with a husk standing beside it. */
    private static final BlockPos NEAR_PUFFBALL = FLOOR.offset(0, 1, 0);
    private static final BlockPos NEAR_HUSK = NEAR_PUFFBALL.offset(-1, 0, 0);
    /** A puffball standing on ember mycelium, two blocks off a campfire, with a husk beside it on the side away from the fire. */
    private static final BlockPos FLAME_PUFFBALL = FLOOR.offset(12, 1, 0);
    private static final BlockPos CAMPFIRE = FLAME_PUFFBALL.offset(2, 0, 0);
    private static final BlockPos FLAME_HUSK = FLAME_PUFFBALL.offset(-1, 0, 0);
    /** A puffball an arrow is shot through. */
    private static final BlockPos SHOT_PUFFBALL = FLOOR.offset(12, 1, 10);
    /** A row of ember mycelium set in the floor, from here east. */
    private static final BlockPos EMBERS = FLOOR.offset(24, 0, 0);
    private static final int EMBER_ROW = 6;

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
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule advance_weather false");
            server.runCommand("difficulty normal");
            server.runCommand("effect give @a minecraft:resistance infinite 4 true");
            server.runCommand("effect give @a minecraft:regeneration infinite 4 true");
            context.waitTicks(10);
            // All tests share one client, so the camera and HUD go back as they were, whether this passes or not
            var saved = context.computeOnClient(minecraft -> new GameTestKit.ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                GameTestKit.hideGui(context, true);

                context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
                context.runOnClient(MycosisClientTest::checkSoundsResolve);

                server.runOnServer(minecraft -> bench(minecraft.overworld()));
                gallery(context, server, waitForChunks);
                puffballNear(context, server, waitForChunks);
                puffballFlash(context, server, waitForChunks);
                puffballShot(context, server);
                emberCarpet(context, server, waitForChunks);
                server.runOnServer(minecraft -> checkNoFire(minecraft.overworld()));
                expectHeard(sounds(), "the bench");

                server.runCommand("gamemode spectator @a");
                long seed = server.computeOnServer(minecraft -> VoidDungeons.level(minecraft).getSeed());
                var address = find(seed);
                server.runOnServer(minecraft -> checkHazardsPlaced(minecraft, address, seed));
                dungeonViews(context, server, address, seed, waitForChunks);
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
        return List.of(MycosisSounds.PUFFBALL_SWELL, MycosisSounds.PUFFBALL_BURST, MycosisSounds.PUFFBALL_FLASH, MycosisSounds.EMBER_SMOULDER,
                MycosisSounds.EMBER_CATCH);
    }

    private static void checkSoundsResolve(net.minecraft.client.Minecraft minecraft)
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

    private static void bench(ServerLevel level)
    {
        var rack = Blocks.NETHERRACK.defaultBlockState();
        for (int x = -6; x <= 36; x++)
        {
            for (int z = -8; z <= 16; z++)
            {
                for (int y = -2; y <= 0; y++)
                    level.setBlockAndUpdate(FLOOR.offset(x, y, z), rack);
            }
        }
        var puffball = MycosisContent.SPORE_PUFFBALL.defaultBlockState();
        level.setBlockAndUpdate(NEAR_PUFFBALL, puffball);
        level.setBlockAndUpdate(FLAME_PUFFBALL.below(), MycosisContent.EMBER_MYCELIUM.defaultBlockState());
        level.setBlockAndUpdate(FLAME_PUFFBALL, puffball);
        level.setBlockAndUpdate(CAMPFIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        level.setBlockAndUpdate(SHOT_PUFFBALL, puffball);
        for (int x = 0; x < EMBER_ROW; x++)
            level.setBlockAndUpdate(EMBERS.offset(x, 0, 0), MycosisContent.EMBER_MYCELIUM.defaultBlockState());
    }

    /** The puffball and the ember row by day, before anything is woken. */
    private static void gallery(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        look(server, "minecraft:overworld", NEAR_PUFFBALL.getX() + 0.5, NEAR_PUFFBALL.getY() + 1.2, NEAR_PUFFBALL.getZ() + 2.2, NEAR_PUFFBALL.getX() + 0.5,
                NEAR_PUFFBALL.getY() + 0.3, NEAR_PUFFBALL.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("mycosis-gallery-puffball");
        look(server, "minecraft:overworld", EMBERS.getX() + 2.5, EMBERS.getY() + 3.5, EMBERS.getZ() + 3.5, EMBERS.getX() + 2.5, EMBERS.getY() + 1,
                EMBERS.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot("mycosis-gallery-embers");
    }

    // Puffballs ----------------------------------------------------------------------------------------------------------------------

    private static UUID husk(TestServerContext server, BlockPos at)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var mob = EntityTypes.HUSK.create(level, EntitySpawnReason.COMMAND);
            mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
            mob.setPersistenceRequired();
            mob.setNoAi(true);
            level.addFreshEntity(mob);
            return mob.getUUID();
        });
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof LivingEntity living))
            throw new AssertionError("The husk is gone");
        return living;
    }

    /** A player walking up to a puffball makes it swell and burst; the cloud blinds and sickens them and the husk beside it. */
    private static void puffballNear(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var husk = husk(server, NEAR_HUSK);
        context.waitTicks(5);
        // Three blocks off it, out of reach, then a step in
        server.runCommand("execute in minecraft:overworld anchored eyes run tp @a " + (NEAR_PUFFBALL.getX() + 3.5) + " " + NEAR_PUFFBALL.getY() + " "
                + (NEAR_PUFFBALL.getZ() + 0.5) + " facing " + (NEAR_PUFFBALL.getX() + 0.5) + " " + (NEAR_PUFFBALL.getY() + 0.3) + " "
                + (NEAR_PUFFBALL.getZ() + 0.5));
        server.runCommand("gamemode adventure @a");
        context.waitTicks(20);
        if (server.computeOnServer(minecraft -> puffball(minecraft, NEAR_PUFFBALL).getValue(SporePuffballBlock.SWELLING)))
            throw new AssertionError("The puffball swelled with no one within reach");
        server.runCommand("execute in minecraft:overworld anchored eyes run tp @a " + (NEAR_PUFFBALL.getX() + 2.0) + " " + NEAR_PUFFBALL.getY() + " "
                + (NEAR_PUFFBALL.getZ() + 0.5) + " facing " + (NEAR_PUFFBALL.getX() + 0.5) + " " + (NEAR_PUFFBALL.getY() + 0.3) + " "
                + (NEAR_PUFFBALL.getZ() + 0.5));
        waitFor(context, server, "the puffball to swell", minecraft -> puffball(minecraft, NEAR_PUFFBALL).getValue(SporePuffballBlock.SWELLING), SWELL_LIMIT);
        context.waitTicks(3);
        context.takeScreenshot("mycosis-puffball-swelling");
        waitFor(context, server, "the puffball to burst", minecraft -> puffball(minecraft, NEAR_PUFFBALL).getValue(SporePuffballBlock.CLOUD), SWELL_LIMIT);
        context.waitTicks(PuffballCycle.PULSE_TICKS + 2);
        var player = server.computeOnServer(minecraft ->
        {
            var p = minecraft.getPlayerList().getPlayers().getFirst();
            return new boolean[] { p.hasEffect(MobEffects.BLINDNESS), p.hasEffect(MobEffects.NAUSEA) };
        });
        var mob = server.computeOnServer(minecraft ->
        {
            var h = living(minecraft, husk);
            return new boolean[] { h.hasEffect(MobEffects.BLINDNESS), h.hasEffect(MobEffects.NAUSEA) };
        });
        System.out.println("[Mycosis] the cloud left the player blind " + player[0] + " and sick " + player[1] + ", the husk blind " + mob[0] + " and sick "
                + mob[1]);
        if (!player[0] || !player[1] || !mob[0] || !mob[1])
            throw new AssertionError("The cloud should blind and sicken both the player and the husk");
        context.takeScreenshot("mycosis-puffball-blinded");
        int growth = server.computeOnServer(minecraft -> puffball(minecraft, NEAR_PUFFBALL).getValue(SporePuffballBlock.GROWTH));
        if (growth != PuffballCycle.SPENT)
            throw new AssertionError("A burst puffball should be spent, is at growth " + growth);

        // Seen from outside the cloud, clear of its spores
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect clear @a minecraft:blindness");
        server.runCommand("effect clear @a minecraft:nausea");
        look(server, "minecraft:overworld", NEAR_PUFFBALL.getX() + 0.5, NEAR_PUFFBALL.getY() + 2.5, NEAR_PUFFBALL.getZ() + 6.5, NEAR_PUFFBALL.getX() + 0.5,
                NEAR_PUFFBALL.getY() + 0.5, NEAR_PUFFBALL.getZ() + 0.5);
        context.waitTicks(10);
        context.takeScreenshot("mycosis-puffball-cloud");
        server.runCommand("kill @e[type=minecraft:husk]");
    }

    /** Swelled by a blow, a puffball two blocks off a campfire bursts, its cloud spreads to the fire and flashes, burning the husk in it and waking the
     * ember mycelium under it. */
    private static void puffballFlash(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var husk = husk(server, FLAME_HUSK);
        look(server, "minecraft:overworld", FLAME_PUFFBALL.getX() + 0.5, FLAME_PUFFBALL.getY() + 3, FLAME_PUFFBALL.getZ() + 6.5, FLAME_PUFFBALL.getX() + 1,
                FLAME_PUFFBALL.getY() + 0.5, FLAME_PUFFBALL.getZ() + 0.5);
        settle(context, waitForChunks);
        float before = server.computeOnServer(minecraft -> living(minecraft, husk).getHealth());
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            ((SporePuffballTile) level.getBlockEntity(FLAME_PUFFBALL)).swell(level, level.getBlockState(FLAME_PUFFBALL));
        });
        waitFor(context, server, "the flame puffball to burst", minecraft -> puffball(minecraft, FLAME_PUFFBALL).getValue(SporePuffballBlock.CLOUD),
                SWELL_LIMIT);
        long burst = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        context.waitTicks(4);
        context.takeScreenshot("mycosis-flash-cloud");
        waitFor(context, server, "the cloud to reach the campfire and flash", minecraft ->
                !puffball(minecraft, FLAME_PUFFBALL).getValue(SporePuffballBlock.CLOUD), FLASH_LIMIT);
        long flashed = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - burst;
        context.waitTicks(2);
        context.takeScreenshot("mycosis-flash");
        var hurt = server.computeOnServer(minecraft ->
        {
            var h = living(minecraft, husk);
            return new float[] { before - h.getHealth(), h.getRemainingFireTicks() };
        });
        var ember = server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(FLAME_PUFFBALL.below()).getValue(EmberMyceliumBlock.PHASE));
        System.out.println("[Mycosis] the cloud flashed " + flashed + " ticks after the burst, took " + hurt[0] + " from the husk, left it burning "
                + hurt[1] + " ticks, and the mycelium under it " + ember);
        if (flashed < 10)
            throw new AssertionError("The cloud should only reach a campfire two blocks off once it has spread, flashed after " + flashed + " ticks");
        if (hurt[0] <= 0 || hurt[1] <= 0)
            throw new AssertionError("The flash should hurt and set alight the husk in it, took " + hurt[0] + " and left " + hurt[1] + " fire ticks");
        if (ember == EmberMyceliumBlock.Phase.DORMANT)
            throw new AssertionError("The flash should wake the ember mycelium under the cloud");
        server.runCommand("kill @e[type=minecraft:husk]");
    }

    /** An arrow passing through a puffball sets it off. */
    private static void puffballShot(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var arrow = new Arrow(level, SHOT_PUFFBALL.getX() - 3.5, SHOT_PUFFBALL.getY() + 0.3, SHOT_PUFFBALL.getZ() + 0.5, new ItemStack(Items.ARROW), null);
            arrow.setDeltaMovement(1.2, 0.05, 0);
            level.addFreshEntity(arrow);
        });
        waitFor(context, server, "the arrow to set the puffball off", minecraft ->
        {
            var state = puffball(minecraft, SHOT_PUFFBALL);
            return state.getValue(SporePuffballBlock.SWELLING) || state.getValue(SporePuffballBlock.CLOUD);
        }, SWELL_LIMIT);
        System.out.println("[Mycosis] an arrow through the puffball set it off");
        server.runCommand("kill @e[type=minecraft:arrow]");
    }

    private static net.minecraft.world.level.block.state.BlockState puffball(MinecraftServer minecraft, BlockPos pos)
    {
        var state = minecraft.overworld().getBlockState(pos);
        if (!state.is(MycosisContent.SPORE_PUFFBALL))
            throw new AssertionError("No puffball at " + pos.toShortString() + ": " + state);
        return state;
    }

    // Ember mycelium -----------------------------------------------------------------------------------------------------------------

    /** Stepped on, the first cell smoulders and catches, setting the player alight; the fire creeps to the row's far end, then it all lies as ash. */
    private static void emberCarpet(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks)
    {
        var last = EMBERS.offset(EMBER_ROW - 1, 0, 0);
        server.runCommand("execute in minecraft:overworld anchored eyes run tp @a " + (EMBERS.getX() + 0.5) + " " + (EMBERS.getY() + 1) + " " + (EMBERS.getZ() + 0.5)
                + " facing " + (last.getX() + 0.5) + " " + (EMBERS.getY() + 1) + " " + (EMBERS.getZ() + 0.5));
        server.runCommand("gamemode adventure @a");
        // A small step, so the server sees the player move onto it
        context.getInput().holdKeyFor(InputConstants.KEY_W, 2);
        waitFor(context, server, "the mycelium to wake under the player", minecraft -> phase(minecraft, EMBERS) != EmberMyceliumBlock.Phase.DORMANT, 60);
        context.takeScreenshot("mycosis-ember-smouldering");
        waitFor(context, server, "the first cell to catch", minecraft -> phase(minecraft, EMBERS) == EmberMyceliumBlock.Phase.BURNING,
                EmberCreep.SMOULDER_TICKS + 10);
        long caught = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        // Stand on the burning cell a moment
        server.runCommand("execute in minecraft:overworld anchored eyes run tp @a " + (EMBERS.getX() + 0.5) + " " + (EMBERS.getY() + 1) + " " + (EMBERS.getZ() + 0.5));
        waitFor(context, server, "the burning mycelium to set the player alight", minecraft ->
                minecraft.getPlayerList().getPlayers().getFirst().getRemainingFireTicks() > 0, 40);
        server.runCommand("gamemode spectator @a");
        look(server, "minecraft:overworld", EMBERS.getX() + 2.5, EMBERS.getY() + 3.5, EMBERS.getZ() + 3.5, EMBERS.getX() + 2.5, EMBERS.getY() + 1,
                EMBERS.getZ() + 0.5);
        context.waitTicks(EmberCreep.SMOULDER_TICKS);
        context.takeScreenshot("mycosis-ember-creeping");
        waitFor(context, server, "the fire to creep to the row's end", minecraft -> phase(minecraft, last) == EmberMyceliumBlock.Phase.BURNING, CREEP_LIMIT);
        long reached = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - caught;
        double speed = (EMBER_ROW - 1) / (reached / 20.0);
        System.out.println("[Mycosis] the fire crept " + (EMBER_ROW - 1) + " cells in " + reached + " ticks, " + speed + " blocks a second");
        if (speed >= EmberCreep.WALKING_SPEED)
            throw new AssertionError("The fire should creep slower than walking, went " + speed + " blocks a second");
        context.takeScreenshot("mycosis-ember-burning");
        waitFor(context, server, "the row to burn out", minecraft ->
        {
            for (int x = 0; x < EMBER_ROW; x++)
            {
                if (phase(minecraft, EMBERS.offset(x, 0, 0)) != EmberMyceliumBlock.Phase.ASH)
                    return false;
            }
            return true;
        }, CREEP_LIMIT);
        settle(context, waitForChunks);
        context.takeScreenshot("mycosis-ember-ash");
        server.runCommand("effect give @a minecraft:fire_resistance 1 0 true");
    }

    private static EmberMyceliumBlock.Phase phase(MinecraftServer minecraft, BlockPos pos)
    {
        var state = minecraft.overworld().getBlockState(pos);
        if (!state.is(MycosisContent.EMBER_MYCELIUM))
            throw new AssertionError("No ember mycelium at " + pos.toShortString() + ": " + state);
        return state.getValue(EmberMyceliumBlock.PHASE);
    }

    /** Neither the flash nor the burning left a fire block on the bench. */
    private static void checkNoFire(ServerLevel level)
    {
        for (int x = -6; x <= 36; x++)
        {
            for (int z = -8; z <= 16; z++)
            {
                for (int y = 0; y <= 4; y++)
                {
                    var pos = FLOOR.offset(x, y, z);
                    if (level.getBlockState(pos).is(BlockTags.FIRE))
                        throw new AssertionError("A fire block was left at " + pos.toShortString());
                }
            }
        }
    }

    // The dungeon ------------------------------------------------------------------------------------------------------------------

    private static DungeonAddress find(long seed)
    {
        for (int index = 0; index < MAX_SEARCH; index++)
        {
            var address = new DungeonAddress(DungeonSize.MEDIUM, DungeonTheme.MYCOSIS, 3, index);
            var laid = VoidDungeons.plan(seed, address).mycosisHazards();
            if (!laid.puffballs().isEmpty() && laid.patches() > 0)
                return address;
        }
        throw new AssertionError("No Mycosis holding both hazards found");
    }

    private static void generate(ServerLevel level, DungeonAddress address)
    {
        var origin = address.origin();
        int edge = address.size().edge();
        for (int z = 0; z < edge; z += 16)
        {
            for (int x = 0; x < edge; x += 16)
                level.getChunk((origin.getX() + x) >> 4, (origin.getZ() + z) >> 4);
        }
    }

    /** Every puffball stands ripe where it was laid, with its tile, and every ember cell lies dormant where it was laid. */
    private static void checkHazardsPlaced(MinecraftServer minecraft, DungeonAddress address, long seed)
    {
        var level = VoidDungeons.level(minecraft);
        generate(level, address);
        var origin = address.origin();
        var laid = VoidDungeons.plan(seed, address).mycosisHazards();
        var wrong = new ArrayList<String>();
        for (var puffball : laid.puffballs())
        {
            var pos = origin.offset(puffball[0], puffball[1], puffball[2]);
            var state = level.getBlockState(pos);
            if (!SporePuffballBlock.isRipe(state))
                wrong.add("puffball at " + pos.toShortString() + " is " + state);
            else if (!(level.getBlockEntity(pos) instanceof SporePuffballTile))
                wrong.add("puffball at " + pos.toShortString() + " has no block entity");
        }
        for (var ember : laid.embers())
        {
            var pos = origin.offset(ember[0], ember[1], ember[2]);
            var state = level.getBlockState(pos);
            if (!state.is(MycosisContent.EMBER_MYCELIUM) || state.getValue(EmberMyceliumBlock.PHASE) != EmberMyceliumBlock.Phase.DORMANT)
                wrong.add("ember cell at " + pos.toShortString() + " is " + state);
        }
        System.out.println("[Mycosis] " + address + ": " + laid.puffballs().size() + " puffballs, " + laid.embers().size() + " ember cells in "
                + laid.patches() + " patches");
        if (!wrong.isEmpty())
            throw new AssertionError("Mycosis hazards out of place: " + wrong.subList(0, Math.min(20, wrong.size())));
    }

    /** A puffball and an ember patch in the generated Mycosis, as a player coming upon each would see them. */
    private static void dungeonViews(ClientGameTestContext context, TestServerContext server, DungeonAddress address, long seed, Runnable waitForChunks)
    {
        var laid = VoidDungeons.plan(seed, address).mycosisHazards();
        var origin = address.origin();
        var puffball = origin.offset(laid.puffballs().getFirst()[0], laid.puffballs().getFirst()[1], laid.puffballs().getFirst()[2]);
        view(context, server, waitForChunks, puffball, 0.3, "mycosis-dungeon-puffball");
        // The heart of a patch: the cell with the most ember mycelium round it
        int[] heart = laid.embers().getFirst();
        int most = -1;
        for (var cell : laid.embers())
        {
            int round = 0;
            for (var other : laid.embers())
            {
                if (other[1] == cell[1] && Math.abs(other[0] - cell[0]) <= 1 && Math.abs(other[2] - cell[2]) <= 1)
                    round++;
            }
            if (round > most)
            {
                most = round;
                heart = cell;
            }
        }
        view(context, server, waitForChunks, origin.offset(heart[0], heart[1], heart[2]), 1, "mycosis-dungeon-embers");
    }

    /** From a few blocks off at head height, wherever the floor is open and the view clear. */
    private static void view(ClientGameTestContext context, TestServerContext server, Runnable waitForChunks, BlockPos target, double up, String name)
    {
        // The dungeon's own mobs would stand in the way
        server.runCommand("execute in voidheart:dungeons positioned " + target.getX() + " " + target.getY() + " " + target.getZ()
                + " run kill @e[type=!minecraft:player,distance=..10]");
        double[] eye = server.computeOnServer(minecraft ->
        {
            var level = VoidDungeons.level(minecraft);
            var aim = new net.minecraft.world.phys.Vec3(target.getX() + 0.5, target.getY() + up, target.getZ() + 0.5);
            int floor = target.getY() + (up < 1 ? 0 : 1);
            for (int back = 4; back >= 2; back--)
            {
                for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL)
                {
                    var spot = new BlockPos(target.getX() + direction.getStepX() * back, floor, target.getZ() + direction.getStepZ() * back);
                    if (!level.getBlockState(spot).getCollisionShape(level, spot).isEmpty()
                        || !level.getBlockState(spot.above()).getCollisionShape(level, spot.above()).isEmpty())
                        continue;
                    var from = new net.minecraft.world.phys.Vec3(spot.getX() + 0.5, floor + EYE_HEIGHT, spot.getZ() + 0.5);
                    var hit = level.clip(new net.minecraft.world.level.ClipContext(from, aim, net.minecraft.world.level.ClipContext.Block.VISUAL,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getLocation().distanceTo(aim) < 0.75)
                        return new double[] { from.x, from.y, from.z };
                }
            }
            return new double[] { target.getX() + 3.5, floor + EYE_HEIGHT, target.getZ() + 0.5 };
        });
        look(server, "voidheart:dungeons", eye[0], eye[1], eye[2], target.getX() + 0.5, target.getY() + up, target.getZ() + 0.5);
        settle(context, waitForChunks);
        context.takeScreenshot(name);
    }

    // Helpers ----------------------------------------------------------------------------------------------------------------------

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

    // Puts the eye at x y z: tp places the feet, and the eye stands above them
    private static void look(TestServerContext server, String dimension, double x, double y, double z, double targetX, double targetY, double targetZ)
    {
        server.runCommand("execute in " + dimension + " anchored eyes run tp @a " + x + " " + (y - EYE_HEIGHT) + " " + z + " facing " + targetX + " " + targetY + " " + targetZ);
    }
}
