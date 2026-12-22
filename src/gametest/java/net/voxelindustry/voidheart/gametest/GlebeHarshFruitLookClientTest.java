package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.glebe.FruitBurstRender;
import net.voxelindustry.voidheart.common.content.glebe.FruitTaste;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFruitItem;
import net.voxelindustry.voidheart.common.content.glebe.ThrownGlebeFruit;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Captures harsh strains' fruit in the hand, what each lets out as it starts, stays and goes, and bait open, shut and half eaten. */
public class GlebeHarshFruitLookClientTest implements FabricClientGameTest
{
    private static final int FEET = FLAT_FEET;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("kill @e[type=!player]");
                server.runCommand("fill -12 " + FLAT_GROUND + " -12 12 " + FLAT_GROUND + " 12 grass_block");
                server.runCommand("fill -4 " + FEET + " 3 -3 " + FEET + " 6 stone_bricks");
                hands(context, server);
                hideGui(context, true);
                burst(context, server, "", FruitTaste.BARBED, 0, 1, 4);
                burst(context, server, "", FruitTaste.CLINGING, 3, 30, 86, 95);
                burst(context, server, "", FruitTaste.DROWSY, 3, 30, 85);
                bait(context, server);
                freezeTime(server, "midnight");
                burst(context, server, "-night", FruitTaste.DROWSY, 40);
                burst(context, server, "-night", FruitTaste.CLINGING, 40);
            }
            finally
            {
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    /** All of them in the hotbar, each held in turn. */
    private static void hands(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            for (var taste : FruitTaste.values())
                inventory.setItem(taste.ordinal(), GlebeFruitItem.tasting(taste).copyWithCount(3));
        });
        aimFrom(context, server, 0.5, FEET, -6.5, 0.5, FEET + 1, 4, 10);
        for (var taste : FruitTaste.values())
        {
            if (!taste.thrown())
                continue;
            context.runOnClient(minecraft -> minecraft.player.getInventory().setSelectedSlot(taste.ordinal()));
            context.waitTicks(45);
            context.takeScreenshot("harsh-fruit-hand-" + taste.getSerializedName());
        }
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY));
    }

    /** Takes everything away without the smoke and drops of a death. */
    private static void clear(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, player(minecraft).getBoundingBox().inflate(32),
                entity -> !(entity instanceof net.minecraft.world.entity.player.Player)).forEach(net.minecraft.world.entity.Entity::discard));
        context.waitTicks(30);
    }

    private static void drop(TestServerContext server, FruitTaste taste)
    {
        server.runOnServer(minecraft ->
        {
            var fruit = new ThrownGlebeFruit(minecraft.overworld(), player(minecraft), GlebeFruitItem.tasting(taste));
            fruit.setPos(0.5, FEET + 1.2, 4.5);
            fruit.setDeltaMovement(new Vec3(0, -0.5, 0));
            minecraft.overworld().addFreshEntity(fruit);
        });
    }

    private static void burst(ClientGameTestContext context, TestServerContext server, String when, FruitTaste taste, int... moments)
    {
        String name = "harsh-fruit-" + taste.getSerializedName() + when;
        clear(context, server);
        // A foe in it and one past it, to be seen through a cloud
        server.runOnServer(minecraft ->
        {
            for (double[] at : new double[][] { { 1.3, 5.1 }, { -0.6, 7.6 } })
            {
                var husk = spawn(minecraft, EntityTypes.HUSK, at[0], FEET, at[1]);
                husk.setNoAi(true);
                husk.setYRot(180);
                husk.setYHeadRot(180);
                husk.setYBodyRot(180);
            }
        });
        aimFrom(context, server, 0.5, FEET + 0.6, 0.2, 0.5, FEET + 0.3, 4.5, 10);
        drop(server, taste);
        context.waitFor(minecraft -> FruitBurstRender.age(minecraft.level) >= 0);
        for (int moment : moments)
        {
            context.waitFor(minecraft -> FruitBurstRender.age(minecraft.level) >= moment || FruitBurstRender.age(minecraft.level) < 0);
            expectClient(context, name + " was gone at tick " + moment, minecraft -> FruitBurstRender.age(minecraft.level) >= moment);
            context.takeScreenshot(name + "-" + moment);
        }
        context.waitFor(minecraft -> FruitBurstRender.age(minecraft.level) < 0);
    }

    private static void bait(ClientGameTestContext context, TestServerContext server)
    {
        clear(context, server);
        aimFrom(context, server, 0.5, FEET - 0.4, 2.6, 0.5, FEET + 0.2, 4.5, 10);
        drop(server, FruitTaste.GAPING);
        waitFor(context, server, 40, "the bait to lie open", minecraft -> !minecraft.overworld().getEntities(VoidHeartEntities.GAPING_BAIT, bait -> true).isEmpty());
        server.runOnServer(minecraft ->
        {
            var bait = first(minecraft, VoidHeartEntities.GAPING_BAIT);
            bait.snapTo(bait.getX(), bait.getY(), bait.getZ(), 150, 0);
            bait.setYBodyRot(150);
            bait.setYHeadRot(150);
        });
        context.waitTicks(12);
        for (int i = 0; i < 4; i++)
        {
            context.takeScreenshot("harsh-fruit-gaping-" + i);
            context.waitTicks(9);
        }
        server.runOnServer(minecraft -> first(minecraft, VoidHeartEntities.GAPING_BAIT).setHealth((float) GlebeBalance.BAIT_HEALTH / 2));
        context.waitTicks(3);
        context.takeScreenshot("harsh-fruit-gaping-half");
        server.runOnServer(minecraft -> first(minecraft, VoidHeartEntities.GAPING_BAIT).setHealth(1));
        context.waitTicks(3);
        context.takeScreenshot("harsh-fruit-gaping-last");
    }
}
