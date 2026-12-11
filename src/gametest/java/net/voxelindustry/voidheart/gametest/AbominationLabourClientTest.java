package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.chime.WindChimeBlock;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A labourer with a pouch and grasping arms, let out by a wind chime with a chest against its post, works the chime's ring: it tops up a blast furnace's
 * input and lays coal in its fuel from the chest and carries its output back once it is done, reaps ripe wheat and plants it back, fells a grown oak whole and sets a sapling
 * from the chest on its stump, and carries a loose stack lying in the ring to the chest. A monster in the ring is left alone until it strikes the labourer,
 * which then kills it and goes back to work. What it carries survives a jar and falls with it; a labourer let out with no chime in reach waits where it is.
 * The new reagents drop for a player who knows their research.
 */
public class AbominationLabourClientTest implements FabricClientGameTest
{
    private static final BlockPos CHIME   = new BlockPos(0, FLAT_FEET, 6);
    private static final BlockPos CHEST   = CHIME.east();
    private static final BlockPos FURNACE = new BlockPos(-3, FLAT_FEET, 2);
    private static final BlockPos OAK     = new BlockPos(-5, FLAT_FEET, 10);
    private static final BlockPos LOOSE   = new BlockPos(4, FLAT_FEET, 3);
    private static final List<BlockPos> WHEAT = List.of(new BlockPos(3, FLAT_FEET, 9), new BlockPos(4, FLAT_FEET, 9), new BlockPos(5, FLAT_FEET, 9),
            new BlockPos(3, FLAT_FEET, 10), new BlockPos(4, FLAT_FEET, 10));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                run(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "noon");
        server.runCommand("gamerule spawn_mobs false");
        // Nothing grows or decays on its own, so what changes is the labourer's work
        server.runCommand("gamerule random_tick_speed 0");
        server.runCommand("gamemode survival @a");
        server.runCommand("tp @a -6.5 " + FLAT_FEET + " -2.5 180 0");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, true);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var knowledge = knowledge(minecraft);
            for (var research : List.of("maker_of_life", "sinew_and_joint", "burden_and_hand"))
                knowledge.grant(id(research));
        });

        setUp(context, server);
        var id = letOut(context, server);
        working(context, server, id);
        fightingBack(context, server);
        jarAndDeath(context, server);
        reagents(context, server);
    }

    /** The chime and its chest, a furnace with raw iron and no fuel, ripe wheat, a grown oak and a stack lying in the ring. */
    private static void setUp(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var lower = AbominationContent.WIND_CHIME.defaultBlockState().setValue(WindChimeBlock.FACING, Direction.SOUTH);
            level.setBlockAndUpdate(CHIME, lower.setValue(WindChimeBlock.HALF, DoubleBlockHalf.LOWER));
            level.setBlockAndUpdate(CHIME.above(), lower.setValue(WindChimeBlock.HALF, DoubleBlockHalf.UPPER));
            level.setBlockAndUpdate(CHEST, Blocks.CHEST.defaultBlockState());
            var chest = (Container) level.getBlockEntity(CHEST);
            chest.setItem(0, new ItemStack(Items.COAL, 16));
            chest.setItem(1, new ItemStack(Items.RAW_IRON, 4));
            chest.setItem(2, new ItemStack(Items.OAK_SAPLING, 2));

            // A blast furnace, quick enough to finish while the labourer works the rest of its ring
            level.setBlockAndUpdate(FURNACE, Blocks.BLAST_FURNACE.defaultBlockState());
            ((Container) level.getBlockEntity(FURNACE)).setItem(0, new ItemStack(Items.RAW_IRON, 4));

            for (var pos : WHEAT)
            {
                level.setBlockAndUpdate(pos.below(), Blocks.FARMLAND.defaultBlockState());
                level.setBlockAndUpdate(pos, ((CropBlock) Blocks.WHEAT).getStateForAge(7));
            }

            var stack = new ItemEntity(level, LOOSE.getX() + 0.5, LOOSE.getY() + 0.1, LOOSE.getZ() + 0.5, new ItemStack(Items.COBBLESTONE, 20));
            stack.setDeltaMovement(0, 0, 0);
            level.addFreshEntity(stack);
        });
        server.runCommand("place feature minecraft:oak " + OAK.getX() + " " + OAK.getY() + " " + OAK.getZ());
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getBlockState(OAK).is(BlockTags.LOGS), "Expected the placed oak's trunk at " + OAK);
            expect(logs(minecraft) >= 4, "Expected a grown oak of several logs, found " + logs(minecraft));
        });
        aimFrom(context, server, 2.5, FLAT_FEET + 2, -2.5, 0, FLAT_FEET, 7, 10);
        context.takeScreenshot("abomination-labour-ring");
    }

    /** Made into a jar by command and let out by the chime, the labourer waits unbound until the Tending Bell binds it to the chime. */
    private static java.util.UUID letOut(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @a run voidheart abomination spawn small flesh arms+pouch labourer+jar");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var inventory = player.getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++)
                if (GlassJarItem.jarred(inventory.getItem(slot)) != null)
                {
                    player.setItemInHand(InteractionHand.MAIN_HAND, inventory.removeItemNoUpdate(slot));
                    break;
                }
            useOn(player, new BlockPos(-1, FLAT_GROUND, 4));
        });
        context.waitTicks(2);
        return server.computeOnServer(minecraft ->
        {
            var bodies = bodies(minecraft, FrameSize.SMALL);
            expect(bodies.size() == 1, "Expected the jar to let the labourer out, found " + bodies.size());
            var labourer = bodies.getFirst();
            expect(labourer.isLabourer(), "Expected a labourer");
            expect(labourer.chime() == null, "Expected a labourer let out by a chime to wait unbound, keeps to " + labourer.chime());
            var player = player(minecraft);
            player.getInventory().add(player.getMainHandItem().copyAndClear());
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.TENDING_BELL));
            player.setShiftKeyDown(true);
            player.interactOn(labourer, InteractionHand.MAIN_HAND, labourer.position());
            player.setShiftKeyDown(false);
            useOn(player, CHIME);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            expect(CHIME.equals(labourer.chime()), "Expected the labourer to keep to the chime, keeps to " + labourer.chime());
            expect(labourer.labour().load().getContainerSize() == AbominationBalance.pouchSlots(FrameSize.SMALL),
                    "Expected a pouch's worth of room, has " + labourer.labour().load().getContainerSize());
            return labourer.getUUID();
        });
    }

    private static void working(ClientGameTestContext context, TestServerContext server, java.util.UUID id)
    {
        // Close by while it works, to see its arms and sacs
        aimFrom(context, server, -0.5, FLAT_FEET + 0.6, 0.6, -2.5, FLAT_FEET + 0.4, 3.5, 2);
        context.takeScreenshot("abomination-labourer-close");

        waitFor(context, server, 1200, () -> "Expected the labourer to lay coal in the furnace and top its raw iron up from the chest, furnace "
                + describe(server, FURNACE), minecraft ->
        {
            var furnace = (AbstractFurnaceBlockEntity) minecraft.overworld().getBlockEntity(FURNACE);
            var input = ((Container) furnace).getItem(0);
            var fuel = ((Container) furnace).getItem(1);
            return fuel.is(Items.COAL) && input.getCount() > 4;
        });
        waitFor(context, server, 2400, () -> "Expected the ripe wheat reaped and planted back, wheat " + wheat(server), minecraft ->
                WHEAT.stream().allMatch(pos -> minecraft.overworld().getBlockState(pos).getBlock() instanceof CropBlock crop
                                               && crop.getAge(minecraft.overworld().getBlockState(pos)) == 0));
        aimFrom(context, server, -8.5, FLAT_FEET + 1.6, 6.5, -5, FLAT_FEET + 1, 10, 2);
        context.takeScreenshot("abomination-labourer-felling");
        waitFor(context, server, 2400, () -> "Expected the oak felled whole, " + logs(server) + " logs left", minecraft -> logs(minecraft) == 0);
        waitFor(context, server, 1200, "Expected a sapling from the chest set on the oak's stump",
                minecraft -> minecraft.overworld().getBlockState(OAK).is(Blocks.OAK_SAPLING));
        waitFor(context, server, 1200, "Expected the loose cobblestone carried off", minecraft -> minecraft.overworld().getEntitiesOfClass(ItemEntity.class,
                new AABB(LOOSE).inflate(1.5), item -> item.getItem().is(Items.COBBLESTONE)).isEmpty());
        waitFor(context, server, 2400, () -> "Expected the furnace's iron, the wheat, the oak's logs and the cobblestone in the chest, holds "
                + describe(server, CHEST), minecraft ->
        {
            var chest = (Container) minecraft.overworld().getBlockEntity(CHEST);
            return count(chest, Items.IRON_INGOT) == 8 && count(chest, Items.WHEAT) >= WHEAT.size() && count(chest, Items.OAK_LOG) >= 4
                   && count(chest, Items.COBBLESTONE) == 20;
        });
        server.runOnServer(minecraft ->
        {
            var chest = (Container) minecraft.overworld().getBlockEntity(CHEST);
            expect(count(chest, Items.OAK_SAPLING) == 1, "Expected one of the chest's two saplings planted, it holds " + count(chest, Items.OAK_SAPLING));
            var labourer = (Abomination) minecraft.overworld().getEntity(id);
            expect(labourer != null && labourer.isAlive(), "Expected the same labourer still at work");
        });

        // Its arms and sacs up close, at rest and reaching
        var at = server.computeOnServer(minecraft ->
        {
            var labourer = (Abomination) minecraft.overworld().getEntity(id);
            labourer.setNoAi(true);
            return labourer.position();
        });
        aimFrom(context, server, at.x + 1.3, at.y - 0.9, at.z - 1.1, at.x, at.y + 0.35, at.z, 5);
        context.takeScreenshot("abomination-labourer-arms");
        server.runOnServer(minecraft -> ((Abomination) minecraft.overworld().getEntity(id)).swing(InteractionHand.MAIN_HAND,
                net.minecraft.world.item.component.SwingAnimation.DEFAULT));
        context.waitTicks(2);
        context.takeScreenshot("abomination-labourer-reaching");
        aimFrom(context, server, at.x - 1.4, at.y - 0.6, at.z + 1.2, at.x, at.y + 0.35, at.z, 5);
        context.takeScreenshot("abomination-labourer-sacs");
        server.runOnServer(minecraft -> ((Abomination) minecraft.overworld().getEntity(id)).setNoAi(false));

        hideGui(context, false);
        aimFrom(context, server, 0.5, FLAT_FEET, 9.5, 0.5, FLAT_FEET + 0.5, 6.8, 10);
        context.waitTicks(20);
        context.takeScreenshot("abomination-labour-jade");
        hideGui(context, true);
    }

    /** A monster standing in the ring is left alone; once it strikes the labourer, the labourer kills it and goes back to work. */
    private static void fightingBack(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var husk = spawn(minecraft, EntityTypes.HUSK, 3.5, FLAT_FEET, 6.5);
            husk.setNoAi(true);
            husk.setPersistenceRequired();
            husk.addTag("near");
        });
        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            var target = bodies(minecraft, FrameSize.SMALL).getFirst().getTarget();
            expect(target == null, "Expected the labourer to leave a monster in its ring alone, targets " + target);
            var level = minecraft.overworld();
            var husk = level.getEntities(EntityTypes.HUSK, Husk::isAlive).getFirst();
            var labourer = bodies(minecraft, FrameSize.SMALL).getFirst();
            labourer.hurtServer(level, level.damageSources().mobAttack(husk), 1);
        });
        waitFor(context, server, 40, "Expected the labourer to turn on the monster that struck it",
                minecraft -> bodies(minecraft, FrameSize.SMALL).getFirst().getTarget() instanceof Husk);
        waitFor(context, server, 900, "Expected the labourer to kill the monster that struck it",
                minecraft -> minecraft.overworld().getEntities(EntityTypes.HUSK, Husk::isAlive).isEmpty());
        server.runCommand("kill @e[type=item]");
        waitFor(context, server, 200, "Expected the labourer to let the fight go", minecraft -> bodies(minecraft, FrameSize.SMALL).getFirst().getTarget() == null);
    }

    /** What it carries goes into a jar with it and out again, and falls with it when it dies. */
    private static void jarAndDeath(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var labourer = bodies(minecraft, FrameSize.SMALL).getFirst();
            labourer.labour().load().clearContent();
            labourer.labour().load().setItem(0, new ItemStack(Items.PUMPKIN, 3));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.GLASS_JAR));
            player.interactOn(labourer, InteractionHand.MAIN_HAND, labourer.position());
            expect(bodies(minecraft, FrameSize.SMALL).isEmpty(), "Expected the jar to take the labourer in");
            // Let out far from the chime, so it carries the pumpkins and has nowhere to bring them
            player.teleportTo(30.5, FLAT_FEET, 30.5);
            useOn(player, new BlockPos(30, FLAT_GROUND, 28));
            var again = bodies(minecraft, FrameSize.SMALL);
            expect(again.size() == 1, "Expected the jar to let the labourer out again");
            expect(count(again.getFirst().labour().load(), Items.PUMPKIN) == 3,
                    "Expected what it carried to come out of the jar with it, carries " + again.getFirst().labour().load());
            expect(again.getFirst().chime() == null, "Expected no chime in reach out there, keeps to " + again.getFirst().chime());
        });
        context.waitTicks(100);
        server.runOnServer(minecraft ->
        {
            var labourer = bodies(minecraft, FrameSize.SMALL).getFirst();
            double strayed = Math.hypot(labourer.getX() - 30.5, labourer.getZ() - 28.5);
            expect(strayed <= AbominationBalance.GUARD_HOME + 1, "Expected a labourer with no chime to wait where it was let out, strayed " + strayed);
            player(minecraft).teleportTo(40.5, FLAT_FEET, 40.5);
            labourer.kill(minecraft.overworld());
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var pumpkins = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(30, FLAT_FEET, 28)).inflate(6),
                    item -> item.getItem().is(Items.PUMPKIN)).stream().mapToInt(item -> item.getItem().getCount()).sum();
            expect(pumpkins == 3, "Expected what it carried to fall with it, dropped " + pumpkins);
        });
    }

    /** Killed by a player who knows Burden and Hand, a Treant always gives up a Clutching Hand and a Fallen Novice now and then an Alms Sac. */
    private static void reagents(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=item]");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            player.teleportTo(60.5, FLAT_FEET, 60.5);
            var treant = spawn(minecraft, net.voxelindustry.voidheart.common.setup.VoidHeartEntities.TREANT, 70.5, FLAT_FEET, 70.5);
            treant.hurtServer(level, level.damageSources().playerAttack(player), 10000);
            expect(!treant.isAlive(), "Expected a Treant struck by a player to die");
            expect(dropped(minecraft, new BlockPos(70, FLAT_FEET, 70), AbominationContent.CLUTCHING_HAND) == 1,
                    "Expected a Treant to give up one Clutching Hand, gave " + dropped(minecraft, new BlockPos(70, FLAT_FEET, 70), AbominationContent.CLUTCHING_HAND));
            int sacs = 0;
            for (int kill = 0; kill < 40; kill++)
            {
                var novice = spawn(minecraft, net.voxelindustry.voidheart.common.setup.VoidHeartEntities.FALLEN_NOVICE, 80.5, FLAT_FEET, 60.5);
                novice.hurtServer(level, level.damageSources().playerAttack(player), 10000);
                sacs += dropped(minecraft, new BlockPos(80, FLAT_FEET, 60), AbominationContent.ALMS_SAC);
                for (var item : level.getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(80, FLAT_FEET, 60)).inflate(4)))
                    item.discard();
            }
            expect(sacs > 0 && sacs < 40, "Expected Fallen Novices to give up an Alms Sac now and then, gave " + sacs + " from 40");
        });
    }

    private static int dropped(MinecraftServer minecraft, BlockPos at, Item item)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4), entity -> entity.getItem().is(item)).stream()
                .mapToInt(entity -> entity.getItem().getCount()).sum();
    }

    private static int logs(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        int logs = 0;
        for (var pos : BlockPos.betweenClosed(OAK.offset(-3, 0, -3), OAK.offset(3, 10, 3)))
            if (level.getBlockState(pos).is(BlockTags.LOGS))
                logs++;
        return logs;
    }

    private static int logs(TestServerContext server)
    {
        return server.computeOnServer(AbominationLabourClientTest::logs);
    }

    private static String wheat(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> WHEAT.stream().map(pos -> minecraft.overworld().getBlockState(pos).toString()).toList().toString());
    }

    private static String describe(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft ->
        {
            var container = (Container) minecraft.overworld().getBlockEntity(pos);
            var items = new ArrayList<String>();
            for (int slot = 0; slot < container.getContainerSize(); slot++)
                if (!container.getItem(slot).isEmpty())
                    items.add(slot + ":" + container.getItem(slot));
            var labourer = bodies(minecraft, FrameSize.SMALL);
            return items + (labourer.isEmpty() ? "" : " labourer at " + labourer.getFirst().blockPosition() + " carrying " + labourer.getFirst().labour().load());
        });
    }

    private static int count(Container container, Item item)
    {
        int count = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++)
            if (container.getItem(slot).is(item))
                count += container.getItem(slot).getCount();
        return count;
    }

    private static List<Abomination> bodies(MinecraftServer minecraft, FrameSize size)
    {
        return List.copyOf(minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive));
    }
}
