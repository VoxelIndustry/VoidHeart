package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.voidheart.client.glebe.ClientHerbal;
import net.voxelindustry.voidheart.common.content.athanor.AthanorTile;
import net.voxelindustry.voidheart.common.content.athanor.CrucibleTile;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Bower;
import net.voxelindustry.voidheart.common.content.glebe.BowerBloom;
import net.voxelindustry.voidheart.common.content.glebe.BowerGarden;
import net.voxelindustry.voidheart.common.content.glebe.BowerRests;
import net.voxelindustry.voidheart.common.content.glebe.Bowers;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.TrellisBlock;
import net.voxelindustry.voidheart.common.content.oil.Brew;
import net.voxelindustry.voidheart.common.content.oil.Brews;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.curse.Curses;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.energy.grid.VoidGrid;
import net.voxelindustry.voidheart.common.energy.grid.VoidGridContent;
import net.voxelindustry.voidheart.common.energy.storage.LargeRubrumCellTile;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What a bower does. A garden grown before its setter studied The Bower blooms by itself once they have, is written in their Herbal, holds through a reaping
 * and falls with its stalks. Resting in Lent, corruption fades four times as fast for food, until a blow; in Poppied Rest nothing strikes, and its creepers
 * add Lent; a mate's Harvest Home gives hearts to its owner's covenant alone, kept until struck off and never added to an apple's. Dew gathers on the
 * clock and betters what an athanor beside it brews, by hand or as an Officiant lays it, never spent where a shard did as much. A Void-fed one draws only
 * while it works and sleeps once nothing pays. All of it stays through a reload.
 */
public class GlebeBowerClientTest implements FabricClientGameTest
{
    private static final int  GROUND   = FLAT_GROUND;
    private static final int  CELL     = FLAT_FEET;
    private static final UUID MATE     = new UUID(21, 22);
    private static final UUID STRANGER = new UUID(23, 24);

    // Near enough together to tick from any of them, too far apart to share ground
    private static final BlockPos LENT    = new BlockPos(0, CELL, 0);
    private static final BlockPos POPPIED = new BlockPos(28, CELL, 0);
    private static final BlockPos DEW     = new BlockPos(0, CELL, 28);
    private static final BlockPos HARVEST = new BlockPos(28, CELL, 28);

    private static final BlockPos WELL  = new BlockPos(184, CELL, 0);
    private static final BlockPos PYLON = new BlockPos(196, CELL, 0);
    private static final BlockPos VOID  = new BlockPos(210, CELL, 0);

    private static final int CLEAR = 10;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        TestWorldSave save;
        int drops;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                resize(context, 1280, 720, 2);
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule random_tick_speed 0");
                context.waitTicks(5);
                forms(context, server);
                long gathering = dewStands(context, server);
                lent(context, server);
                poppiedRest(context, server);
                harvestHome(context, server);
                drops = steeps(context, server, gathering);
                falls(context, server);
                onVoid(context, server);
            }
            finally
            {
                server.runCommand("gamemode creative @a");
                restoreClient(context, server, saved);
            }
        }

        try (var world = save.open())
        {
            var server = world.getServer();
            tpFlying(server, DEW.getX() + 0.5, CELL + 8, DEW.getZ() - 12.5);
            world.getConnection().waitForChunksRender();
            expect(bloom(server, DEW) == BowerBloom.NOURISHING, "after reopening the Trellis shows " + bloom(server, DEW));
            waitFor(context, server, 3 * GlebeBalance.STEP_TICKS, () -> "after reopening the bower tells " + told(server, DEW),
                    minecraft -> told(minecraft, DEW).does().equals(List.of(Bower.LONG_STEEPING, Bower.SHARP_STEEPING)));
            expect(told(server, DEW).drops() == drops, drops + " drops hung before reopening and " + told(server, DEW).drops() + " after");
        }
    }

    /** Clears and grasses the ground of a garden, once the player is near enough for it to tick. */
    private static void ground(ClientGameTestContext context, TestServerContext server, BlockPos trellis)
    {
        tpFlying(server, trellis.getX() + 0.5, CELL + 8, trellis.getZ() - 12.5);
        waitFor(context, server, 200, "the ground at " + trellis + " never loaded", minecraft ->
                BlockPos.betweenClosedStream(trellis.offset(-CLEAR, 0, -CLEAR), trellis.offset(CLEAR, 0, CLEAR)).allMatch(pos -> minecraft.overworld().isLoaded(pos)
                        && minecraft.overworld().shouldTickBlocksAt(ChunkPos.pack(pos))));
        server.runCommand("fill " + (trellis.getX() - CLEAR) + " " + GROUND + " " + (trellis.getZ() - CLEAR) + " " + (trellis.getX() + CLEAR) + " " + GROUND + " "
                + (trellis.getZ() + CLEAR) + " grass_block");
        context.waitTicks(3);
    }

    private static void raise(ClientGameTestContext context, TestServerContext server, @Nullable UUID owner, BlockPos trellis, Bower first, @Nullable Bower second,
                              Allele feed)
    {
        ground(context, server, trellis);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(BowerGarden.raise(level, owner == null ? player(minecraft).getUUID() : owner, trellis, first, second, feed),
                    first + " never stood round " + trellis + ", which tells " + told(minecraft, trellis));
        });
        context.waitTicks(3);
        expect(bloom(server, trellis) == BowerBloom.of(first), first + " stands and its Trellis shows " + bloom(server, trellis));
    }

    private static void forms(ClientGameTestContext context, TestServerContext server)
    {
        ground(context, server, LENT);
        server.runOnServer(minecraft ->
        {
            expect(!BowerGarden.raise(minecraft.overworld(), player(minecraft).getUUID(), LENT, Bower.LENT, null, Allele.DARK), "a bower stood before its setter studied it");
            expect(told(minecraft, LENT).lacks().isEmpty(), "a Trellis told what a bower lacks to who never studied one");
        });
        expect(bloom(server, LENT) == BowerBloom.NONE, "the Trellis of one who never studied bowers shows " + bloom(server, LENT));

        server.runOnServer(minecraft ->
        {
            for (var research : List.of("the_bower", "sulfur_rite", "quicksilver_rite", "refinement"))
            {
                knowledge(minecraft).grant(id(research));
                Knowledge.of(minecraft, STRANGER).grant(id(research));
            }
            Knowledge.of(minecraft, MATE).grant(id("the_bower"));
            Knowledge.sendSnapshot(player(minecraft));
        });
        waitFor(context, server, 2 * GlebeBalance.STEP_TICKS + 5, () -> "the garden never became a bower once its setter studied, it tells " + told(server, LENT),
                minecraft -> bloom(minecraft, LENT) == BowerBloom.HUNGRY);
        waitForClient(context, 40, "the first bower raised wasn't written", minecraft -> ClientHerbal.get().bowers().contains(Bower.LENT));
        expect(overlay(context).contains("Lent"), "nothing over the hotbar told of the bower: " + overlay(context));
        expect(told(server, LENT).awake(), "a bower on a Dark carpet under its own leaves is asleep");

        // Every fruit taken, what is left holds it up
        int taken = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            int ripe = 0;
            for (var planting : List.copyOf(GlebeState.get(level).glebe().plantings()))
                for (long at : GlebeState.get(level).glebe().ripe(planting.id()))
                {
                    var pos = BlockPos.of(at);
                    if (!level.getBlockState(pos).is(GlebeContent.GLEBE_STALK))
                        continue;
                    player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() - 1);
                    useOn(player, pos);
                    if (level.getBlockState(pos).getValue(GlebeCellBlock.STAGE) != Glebe.Stage.RIPE.ordinal())
                        ripe++;
                }
            return ripe;
        });
        server.runCommand("kill @e[type=item]");
        expect(taken >= GlebeBalance.BOWER_STALKS, "only " + taken + " stalks gave their fruit");
        context.waitTicks(GlebeBalance.STEP_TICKS + 5);
        expect(told(server, LENT).does().equals(List.of(Bower.LENT)), "reaped of " + taken + " fruits the bower tells " + told(server, LENT));
        System.out.println("[Glebe bower] held with " + taken + " fruits reaped");
    }

    /** The bower whose dew is watched while the rest goes on, and when it was raised. */
    private static long dewStands(ClientGameTestContext context, TestServerContext server)
    {
        raise(context, server, null, DEW, Bower.LONG_STEEPING, Bower.SHARP_STEEPING, Allele.DARK);
        expect(told(server, DEW).drops() == 0, "a bower just raised holds " + told(server, DEW).drops() + " drops");
        return server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
    }

    /** Stands the player on the floor there, in survival, where most of it is round them. */
    private static void lieDown(ClientGameTestContext context, TestServerContext server, BlockPos trellis)
    {
        var at = server.computeOnServer(minecraft ->
        {
            var floor = GlebeState.get(minecraft.overworld()).bowers().floorOf(trellis);
            expect(!floor.isEmpty(), "the bower at " + trellis + " has no floor");
            return floor.stream().map(BlockPos::of).max(java.util.Comparator.comparingLong(pos -> floor.stream().map(BlockPos::of)
                    .filter(other -> other.distChessboard(pos) <= 1).count())).orElseThrow();
        });
        server.runCommand("gamemode survival @a");
        tp(server, at.getX() + 0.5, CELL, at.getZ() + 0.5);
        context.waitTicks(3);
    }

    private static void leave(ClientGameTestContext context, TestServerContext server, BlockPos trellis)
    {
        tp(server, trellis.getX() + 0.5, CELL, trellis.getZ() - CLEAR - 4.5);
        context.waitTicks(25);
    }

    private static void lent(ClientGameTestContext context, TestServerContext server)
    {
        leave(context, server, LENT);
        server.runCommand("gamemode survival @a");
        expect(fading(server) == 1, "corruption fades " + fading(server) + " times as fast off the floor");
        server.runOnServer(minecraft -> fed(player(minecraft), 20));
        lieDown(context, server, LENT);
        waitFor(context, server, 40, () -> "resting never began: " + told(server, LENT) + " at " + where(server), minecraft -> BowerRests.fading(player(minecraft)) > 1);
        expect(fading(server) == GlebeBalance.LENT_FADE, "Lent on a Dark carpet has corruption fade " + fading(server) + " times as fast");
        // What another garden just ripened may be told of over the same line
        for (int tries = 0; tries < 4 && !overlay(context).contains("loosens its hold"); tries++)
        {
            leave(context, server, LENT);
            lieDown(context, server, LENT);
            waitFor(context, server, 40, "resting never began again", minecraft -> BowerRests.fading(player(minecraft)) > 1);
        }
        expect(overlay(context).contains("loosens its hold"), "nothing told that resting began: " + overlay(context));
        context.takeScreenshot("glebe-bower-lent-inside");

        server.runOnServer(minecraft -> Corruption.set(player(minecraft), 60));
        context.waitTicks(1200);
        int gone = 60 - server.computeOnServer(minecraft -> Corruption.get(player(minecraft)));
        int food = server.computeOnServer(minecraft -> player(minecraft).getFoodData().getFoodLevel());
        expect(gone >= 3 && gone <= 5, "a minute in Lent took " + gone + " corruption");
        expect(food >= 17 && food < 20, "a minute in Lent left " + food + " food");
        System.out.println("[Glebe bower] a minute in Lent took " + gone + " corruption and " + (20 - food) + " food");

        // It never starves anyone, and takes nothing more once it stops
        server.runOnServer(minecraft -> fed(player(minecraft), GlebeBalance.LENT_LEAVES_FOOD));
        expect(fading(server) == 1, "Lent goes on at " + GlebeBalance.LENT_LEAVES_FOOD + " food");
        server.runOnServer(minecraft -> fed(player(minecraft), 20));
        expect(fading(server) > 1, "Lent didn't go on once its guest ate");

        // A blow taken, then one given
        server.runCommand("damage @p 1");
        context.waitTicks(25);
        expect(fading(server) == 1, "a blow taken didn't end the rest");
        waitFor(context, server, GlebeBalance.REST_AFTER_BLOW + 40, "rest never came back after a blow", minecraft -> BowerRests.fading(player(minecraft)) > 1);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var pig = spawn(minecraft, EntityTypes.PIG, player.getX() + 1, player.getY(), player.getZ());
            pig.setNoAi(true);
            player.attack(pig);
        });
        context.waitTicks(25);
        expect(fading(server) == 1, "a blow given didn't end the rest");
        // One that kills is a blow as well
        waitFor(context, server, GlebeBalance.REST_AFTER_BLOW + 40, "rest never came back after a blow given", minecraft -> BowerRests.fading(player(minecraft)) > 1);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var pig = minecraft.overworld().getEntitiesOfClass(Pig.class, player.getBoundingBox().inflate(4)).getFirst();
            pig.setHealth(0.5F);
            player.attack(pig);
            expect(!pig.isAlive(), "the pig outlived the blow with " + pig.getHealth() + " health");
        });
        context.waitTicks(25);
        expect(fading(server) == 1, "a killing blow didn't end the rest");
        server.runCommand("kill @e[type=pig]");
        server.runCommand("kill @e[type=item]");
    }

    /** Nothing strikes in one however often it is rolled, while off its floor the same rolls do. */
    private static void poppiedRest(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        raise(context, server, null, POPPIED, Bower.POPPIED_REST, Bower.LENT, Allele.DARK);
        lieDown(context, server, POPPIED);
        waitFor(context, server, GlebeBalance.REST_AFTER_BLOW + 40, () -> "nothing sheltered whoever rests: " + told(server, POPPIED) + " at " + where(server),
                minecraft -> BowerRests.sheltered(player(minecraft)));
        expect(fading(server) == GlebeBalance.LENT_FADE, "the creepers' Lent has corruption fade " + fading(server) + " times as fast");
        server.runOnServer(minecraft ->
        {
            Corruption.set(player(minecraft), Corruption.MAX);
            expect(Curses.strikeChance(player(minecraft)) > 0, "nothing would strike a player that corrupted");
        });
        expect(!struck(server), "something struck whoever rests in Poppied Rest");
        leave(context, server, POPPIED);
        expect(server.computeOnServer(minecraft -> !BowerRests.sheltered(player(minecraft))), "Poppied Rest still shelters whoever left it");
        expect(struck(server), "nothing struck outside either, so the rolls prove nothing");
        server.runCommand("execute as @a run voidheart curse stop");
        server.runOnServer(minecraft -> Corruption.set(player(minecraft), 0));
        context.waitTicks(5);
    }

    /** Rolls for a strike as the game does, as often as it would in an hour and a half, with nothing that struck before holding the next one back. */
    private static boolean struck(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            Curses.end(player(minecraft));
            Curses.clear();
            try
            {
                var roll = Curses.class.getDeclaredMethod("roll", ServerPlayer.class, long.class);
                roll.setAccessible(true);
                for (int i = 0; i < 180 && Curses.running(player(minecraft)) == null; i++)
                    roll.invoke(null, player(minecraft), minecraft.overworld().getGameTime());
            }
            catch (ReflectiveOperationException failure)
            {
                throw new AssertionError(failure);
            }
            return Curses.running(player(minecraft)) != null;
        });
    }

    private static void harvestHome(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamemode creative @a");
        raise(context, server, MATE, HARVEST, Bower.HARVEST_HOME, null, Allele.DARK);
        lieDown(context, server, HARVEST);
        context.waitTicks(GlebeBalance.HARVEST_HOME_TICKS + 40);
        expect(hearts(server) == 0, "a stranger's bower gave " + hearts(server) + " extra health");

        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, MATE)).done() && covenants.change(book -> book.accept(MATE, self)).done(), "no covenant was founded");
        });
        waitForClient(context, 40, "a mate's bower isn't read in the Herbal", minecraft -> ClientHerbal.get().bowers().contains(Bower.HARVEST_HOME));
        context.waitTicks(GlebeBalance.HARVEST_HOME_TICKS / 2);
        expect(hearts(server) == 0, "half the time a heart takes gave " + hearts(server));
        context.waitTicks(GlebeBalance.HARVEST_HOME_TICKS / 2 + 60);
        expect(hearts(server) == 2, "a mate's bower gave " + hearts(server) + " extra health in the time of one heart");
        context.waitTicks(GlebeBalance.HARVEST_HOME_TICKS);
        expect(hearts(server) == 4, "a mate's bower gave " + hearts(server) + " extra health in the time of two hearts");

        // An apple's hearts take the place of these while they last, and leave them behind
        server.runOnServer(minecraft -> player(minecraft).addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 60, 1)));
        context.waitTicks(3);
        expect(hearts(server) == 8, "with 4 from the bower, a drink giving 8 extra health left " + hearts(server));
        context.waitTicks(70);
        expect(hearts(server) == 4, "a drink wearing off left " + hearts(server) + " of the 4 the bower gave");

        // Struck off they are gone, room for them too
        server.runCommand("damage @p 3");
        context.waitTicks(3);
        expect(hearts(server) == 1 && most(server) == 1, "a blow of 3 left " + hearts(server) + " extra health, with room for " + most(server));
        context.waitTicks(15);
        server.runCommand("damage @p 3");
        context.waitTicks(3);
        expect(hearts(server) == 0 && most(server) == 0, "struck off, " + hearts(server) + " extra health is left, with room for " + most(server));
        server.runOnServer(minecraft ->
        {
            player(minecraft).setHealth(player(minecraft).getMaxHealth());
            expect(Covenants.get(minecraft).change(book -> book.eject(player(minecraft).getUUID(), MATE)).done(), "the mate could not be sent away");
        });
        server.runCommand("gamemode creative @a");
    }

    /** Waits for the first drop on the clock, then brews beside the bower. Returns the drops left. */
    private static int steeps(ClientGameTestContext context, TestServerContext server, long since)
    {
        tpFlying(server, DEW.getX() + 0.5, CELL + 8, DEW.getZ() - 12.5);
        waitFor(context, server, GlebeBalance.DEW_TICKS + 2 * GlebeBalance.STEP_TICKS, () -> "no dew ever gathered: " + told(server, DEW), minecraft -> told(minecraft, DEW).drops() > 0);
        long after = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - since;
        expect(after >= GlebeBalance.DEW_TICKS - GlebeBalance.STEP_TICKS, "a drop gathered in " + after + " ticks");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(DEW).getValue(TrellisBlock.DEW)) == 1, "the first drop doesn't hang on the Trellis");
        System.out.println("[Glebe bower] the first drop hung after " + after + " ticks at most");
        server.runCommand("execute as @a at @s run voidheart glebe bower dew " + GlebeBalance.DEW_HOLDS);
        expect(told(server, DEW).drops() == GlebeBalance.DEW_HOLDS, "filled, it holds " + told(server, DEW).drops());

        var edge = server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).bowers().floorOf(DEW).stream().map(BlockPos::of)
                .max(java.util.Comparator.comparingInt(BlockPos::getZ)).orElseThrow());
        var far = edge.offset(0, 1, GlebeBalance.DEW_REACH + 1);
        athanor(context, server, far);
        expect(brew(context, server, far, null).equals(Brew.PLAIN), "a brew out of the dew's reach came out better");
        server.runCommand("fill " + (far.getX() - 1) + " " + (far.getY() - 1) + " " + (far.getZ() - 1) + " " + (far.getX() + 1) + " " + (far.getY() + 1) + " " + (far.getZ() + 1) + " air");
        expect(told(server, DEW).drops() == GlebeBalance.DEW_HOLDS, "a brew out of reach spent dew");

        var core = far.north();
        athanor(context, server, core);
        var both = new Brew(true, true, false, java.util.Optional.empty());
        int left = GlebeBalance.DEW_HOLDS;
        steeped(context, server, core, null, both, --left);
        steeped(context, server, core, null, both, left, VoidHeartItems.AZURIUM_SHARD, VoidHeartItems.RUBRUM_SHARD);
        steeped(context, server, core, null, both, --left, VoidHeartItems.AZURIUM_SHARD);
        // As an Officiant sets the base for whoever it works for, then for somebody else
        steeped(context, server, core, server.computeOnServer(minecraft -> player(minecraft).getUUID()), both, --left);
        steeped(context, server, core, STRANGER, Brew.PLAIN, left);
        context.takeScreenshot("glebe-bower-athanor");
        steeped(context, server, core, null, both, --left);
        steeped(context, server, core, null, Brew.PLAIN, left);
        server.runCommand("execute as @a at @s run voidheart glebe bower dew 3");
        context.waitTicks(2);
        return told(server, DEW).drops();
    }

    private static void athanor(ClientGameTestContext context, TestServerContext server, BlockPos core)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(core.below(), VoidHeartBlocks.ASPECT_INTAKE.defaultBlockState());
            level.setBlockAndUpdate(core, VoidHeartBlocks.ATHANOR.defaultBlockState());
            level.setBlockAndUpdate(core.above(), VoidHeartBlocks.ALEMBIC.defaultBlockState());
            level.setBlockAndUpdate(core.below(3), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            for (var side : Direction.Plane.HORIZONTAL)
            {
                level.setBlockAndUpdate(core.relative(side).below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(core.relative(side), VoidHeartBlocks.CRUCIBLE.defaultBlockState());
            }
        });
        context.waitTicks(10);
    }

    private static void steeped(ClientGameTestContext context, TestServerContext server, BlockPos core, @Nullable UUID layer, Brew expected, int left, ItemLike... shards)
    {
        var made = brew(context, server, core, layer, shards);
        expect(made.equals(expected), "with " + List.of(shards) + " laid by " + layer + " the brew came out " + made);
        expect(told(server, DEW).drops() == left, "with " + List.of(shards) + " laid by " + layer + " " + told(server, DEW).drops() + " drops are left, not " + left);
    }

    /** Brews searing oil, its base set by the player's hand or as an Officiant lays it for someone, and tells what the brew came out as. */
    private static Brew brew(ClientGameTestContext context, TestServerContext server, BlockPos core, @Nullable UUID layer, ItemLike... shards)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var athanor = (AthanorTile) level.getBlockEntity(core);
            athanor.takeBase();
            int laid = 0;
            for (var side : Direction.Plane.HORIZONTAL)
            {
                var reagent = laid == 0 ? new ItemStack(Items.SULFUR) : laid == 1 ? new ItemStack(VoidHeartItems.QUICKSILVER)
                        : laid - 2 < shards.length ? new ItemStack(shards[laid - 2]) : ItemStack.EMPTY;
                ((CrucibleTile) level.getBlockEntity(core.relative(side))).setStack(reagent);
                laid++;
            }
            if (layer == null)
                athanor.setStack(player(minecraft), new ItemStack(Items.GLASS_BOTTLE));
            else
                expect(athanor.lay(layer, new ItemStack(Items.GLASS_BOTTLE), UUID.randomUUID()), "the base could not be laid");
            athanor.receiveAspect(EssenceRegistry.FIERY, 10_000);
        });
        waitFor(context, server, 600, "no searing oil was brewed", minecraft ->
        {
            var athanor = (AthanorTile) minecraft.overworld().getBlockEntity(core);
            athanor.receiveAspect(EssenceRegistry.FIERY, 10_000);
            return athanor.getStack().is(VoidHeartItems.SEARING_OIL);
        });
        return server.computeOnServer(minecraft -> Brews.brewOf(((AthanorTile) minecraft.overworld().getBlockEntity(core)).getStack()));
    }

    /** Its stalks cut, a bower is only a garden again, and its Trellis goes bare. */
    private static void falls(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, LENT.getX() + 0.5, CELL + 8, LENT.getZ() - 12.5);
        context.waitTicks(10);
        server.runCommand("fill " + (LENT.getX() - CLEAR) + " " + CELL + " " + (LENT.getZ() - CLEAR) + " " + (LENT.getX() + CLEAR) + " " + (CELL + 5) + " " + (LENT.getZ() + CLEAR)
                + " air replace voidheart:glebe_stalk");
        waitFor(context, server, 2 * GlebeBalance.STEP_TICKS + 5, () -> "with its stalks cut the bower still tells " + told(server, LENT), minecraft -> told(minecraft, LENT).does().isEmpty());
        expect(bloom(server, LENT) == BowerBloom.NONE, "with its stalks cut the Trellis still shows " + bloom(server, LENT));
        expect(told(server, LENT).lacks().contains(net.voxelindustry.voidheart.common.content.glebe.BowerSite.Lack.STALKS), "with its stalks cut it lacks " + told(server, LENT).lacks());
        context.waitTicks(3);
        lieDown(context, server, LENT);
        context.waitTicks(25);
        expect(fading(server) == 1, "Lent goes on with its stalks cut");
        server.runCommand("gamemode creative @a");
    }

    /** A Void-fed bower in a pylon's field: paid by a cell while somebody rests in it, and asleep once nothing pays. */
    private static void onVoid(ClientGameTestContext context, TestServerContext server)
    {
        ground(context, server, VOID);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(WELL, CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(PYLON, VoidGridContent.AZURIUM_PYLON.defaultBlockState());
            level.setBlockAndUpdate(PYLON.above(), VoidHeartBlocks.LARGE_AZURIUM_BUNDLE.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
        });
        waitFor(context, server, 200, "the pylon's field never rose over the garden's ground", minecraft -> !VoidGrid.pylonsCovering(minecraft.overworld(), VOID).isEmpty());
        expect(server.computeOnServer(minecraft -> VoidGrid.creativeWellsCovering(minecraft.overworld(), VOID.west(8)).isEmpty()), "the well covers the garden itself");
        raise(context, server, null, VOID, Bower.LENT, null, Allele.VOID);
        // Grown out, so nothing but the bower draws
        for (int more = 0; more < 6; more++)
        {
            server.runOnServer(minecraft -> GlebeState.get(minecraft.overworld()).grow(minecraft.overworld(), 200));
            context.waitTicks(2);
        }
        lieDown(context, server, VOID);
        server.runOnServer(minecraft -> fed(player(minecraft), 20));
        waitFor(context, server, 2 * GlebeBalance.STEP_TICKS, () -> "the Void-fed bower never woke: " + told(server, VOID), minecraft -> BowerRests.fading(player(minecraft)) > 1);
        expect(fading(server) == (float) (GlebeBalance.LENT_FADE * (1 + GlebeBalance.VOID_QUICKENING)), "Lent on Void has corruption fade " + fading(server) + " times as fast");

        // The well taken for a cell, whose charge tells what is drawn
        var cell = PYLON.offset(0, 0, -6);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(WELL, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(cell, RubrumContent.LARGE_RUBRUM_CELL.defaultBlockState());
            RubrumContent.LARGE_RUBRUM_CELL.setPlacedBy(level, cell, level.getBlockState(cell), null, ItemStack.EMPTY);
            charge(level, cell, 100_000);
        });
        context.waitTicks(2 * GlebeBalance.STEP_TICKS + 20);
        long resting = spent(context, server, cell);
        expect(told(server, VOID).awake(), "with a charged cell to pay the bower sleeps");
        leave(context, server, VOID);
        context.waitTicks(GlebeBalance.STEP_TICKS);
        long empty = spent(context, server, cell);
        System.out.println("[Glebe bower] a Void-fed Lent drew " + resting + " in 200 ticks with someone resting and " + empty + " with nobody");
        expect(Math.abs(resting - empty - 200 * GlebeBalance.BOWER_VOID_DRAW) <= 40, "200 ticks took " + resting + " with someone resting and " + empty + " with nobody");

        lieDown(context, server, VOID);
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(cell, Blocks.AIR.defaultBlockState()));
        waitFor(context, server, 4 * GlebeBalance.STEP_TICKS, () -> "with nothing to pay the bower tells " + told(server, VOID), minecraft -> !told(minecraft, VOID).awake());
        context.waitTicks(25);
        expect(fading(server) == 1, "asleep, Lent still has corruption fade " + fading(server) + " times as fast");
        expect(told(server, VOID).does().equals(List.of(Bower.LENT)) && bloom(server, VOID) == BowerBloom.HUNGRY, "asleep, the bower no longer stands");
        server.runCommand("gamemode creative @a");
    }

    private static void charge(ServerLevel level, BlockPos cell, long charge)
    {
        try
        {
            var field = LargeRubrumCellTile.class.getDeclaredField("charge");
            field.setAccessible(true);
            field.setLong(level.getBlockEntity(cell), charge);
        }
        catch (ReflectiveOperationException failure)
        {
            throw new AssertionError(failure);
        }
    }

    private static long spent(ClientGameTestContext context, TestServerContext server, BlockPos cell)
    {
        long before = server.computeOnServer(minecraft -> ((LargeRubrumCellTile) minecraft.overworld().getBlockEntity(cell)).charge());
        context.waitTicks(200);
        return before - server.computeOnServer(minecraft -> ((LargeRubrumCellTile) minecraft.overworld().getBlockEntity(cell)).charge());
    }

    private static void fed(ServerPlayer player, int food)
    {
        player.getFoodData().setFoodLevel(food);
        player.getFoodData().setSaturation(0);
    }

    private static float fading(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> BowerRests.fading(player(minecraft)));
    }

    private static float hearts(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getAbsorptionAmount());
    }

    private static double most(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getAttributeValue(Attributes.MAX_ABSORPTION));
    }

    private static String where(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).position().toString());
    }

    private static BowerBloom bloom(TestServerContext server, BlockPos trellis)
    {
        return server.computeOnServer(minecraft -> bloom(minecraft, trellis));
    }

    private static BowerBloom bloom(MinecraftServer minecraft, BlockPos trellis)
    {
        return minecraft.overworld().getBlockState(trellis).getValue(TrellisBlock.BLOOM);
    }

    private static Bowers.Told told(TestServerContext server, BlockPos trellis)
    {
        return server.computeOnServer(minecraft -> told(minecraft, trellis));
    }

    private static Bowers.Told told(MinecraftServer minecraft, BlockPos trellis)
    {
        return GlebeState.get(minecraft.overworld()).bowers().told(trellis);
    }
}
