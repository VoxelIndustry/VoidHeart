package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneBolt;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneStaffItem;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Casting from a Rune Staff: a Fiery Bolt flies as its glyph and sets the creature it strikes alight, Stillness's Touch stills the creature looked at, each
 * cast draws the staff's charge, a rune heavier than its holder bears does not answer, and a bolt into a wall leaves its glyph burning out on the face.
 */
public class RuneStaffClientTest implements FabricClientGameTest
{
    private static final int GROUND_Y = -60;

    private static final Rune FIERY_BOLT = new Rune(SlateSize.LESSER, List.of(new Placement(Glyph.FIERY, 0, 0, 0), new Placement(Glyph.BOLT, 0, 2, 0)));
    private static final Rune STILL_TOUCH = new Rune(SlateSize.LESSER, List.of(new Placement(Glyph.STILLNESS, 0, 0, 0), new Placement(Glyph.TOUCH, 2, 0, 0)));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        // Shot from the player's eyes, and the camera handed back to the tests after this one however it ends
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            freezeTime(server, "midnight");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            server.runOnServer(minecraft -> knowledge(minecraft).attune(1));
            giveStaff(server, FIERY_BOLT);
            tp(server, 0.5, GROUND_Y, 0.5);

            // A rune heavier than its holder bears does not answer: with no heart the player bears nothing
            server.runOnServer(minecraft -> setIntField(knowledge(minecraft), net.voxelindustry.voidheart.common.content.research.PlayerKnowledge.class,
                    "attunement", 0));
            cast(context);
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(RuneBolt.class, player(minecraft).getBoundingBox().inflate(40)).isEmpty()),
                    "A rune too heavy for its holder should not cast");
            server.runOnServer(minecraft -> knowledge(minecraft).attune(1));

            var zombie = server.computeOnServer(minecraft ->
            {
                var mob = spawn(minecraft, EntityTypes.ZOMBIE, 0.5, GROUND_Y, 18.5);
                mob.setNoAi(true);
                return mob.getUUID();
            });
            aimCamera(server, 0.5, GROUND_Y, 0.5, 0.5, GROUND_Y + 1.5, 18.5);
            context.waitTicks(5);

            context.getInput().holdKey(options -> options.keyUse);
            context.waitTicks(2);
            context.takeScreenshot("rune-staff-windup");
            context.waitTicks(RuneBalance.CAST_WINDUP + 1);
            context.getInput().releaseKey(options -> options.keyUse);
            context.takeScreenshot("rune-staff-bolt");
            context.waitTicks(20);
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(zombie) instanceof Zombie mob && mob.isOnFire() && mob.getHealth() < mob.getMaxHealth()),
                    "A Fiery Bolt should hurt and set alight the zombie it strikes");
            int left = server.computeOnServer(minecraft -> RuneStaffItem.charge(player(minecraft).getMainHandItem()));
            expect(left == RuneBalance.STAFF_CHARGE - RuneBalance.castCost(FIERY_BOLT), "The cast should draw its cost from the staff, left " + left);

            // Into a wall: the glyph lies flat on the face and burns out
            server.runOnServer(minecraft -> minecraft.overworld().getEntity(zombie).discard());
            server.runCommand("fill -2 " + GROUND_Y + " 6 2 " + (GROUND_Y + 3) + " 6 minecraft:stone");
            context.waitTicks(RuneBalance.cooldown(FIERY_BOLT) + 2);
            cast(context);
            context.waitTicks(4);
            // Frozen before the first shot, so the mark burning out doesn't race it; then the glyph and its halo hold still while only the camera creeps
            // between frames, so anything popping between them flickers
            server.runCommand("tick freeze");
            boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
            try
            {
                context.takeScreenshot("rune-staff-wall");
                hideGui(context, true);
                for (int step = 0; step < 8; step++)
                {
                    aimCamera(server, 0.0 + step * 0.05, GROUND_Y, 3.0 + step * 0.08, 0.5, GROUND_Y + 1.55, 6);
                    context.waitTicks(2);
                    context.takeScreenshot(TestScreenshotOptions.of("rune-staff-wall-sweep-" + step).withSize(1280, 720));
                }
            }
            finally
            {
                server.runCommand("tick unfreeze");
                hideGui(context, hudWasHidden);
            }

            // Stillness's Touch stills the creature looked at within reach
            server.runCommand("fill -2 " + GROUND_Y + " 6 2 " + (GROUND_Y + 3) + " 6 minecraft:air");
            giveStaff(server, STILL_TOUCH);
            var close = server.computeOnServer(minecraft ->
            {
                var mob = spawn(minecraft, EntityTypes.ZOMBIE, 0.5, GROUND_Y, 3.0);
                mob.setNoAi(true);
                return mob.getUUID();
            });
            aimCamera(server, 0.5, GROUND_Y, 0.5, 0.5, GROUND_Y + 1.2, 3.0);
            // A new staff rests on its own and answers at once; the wait only keeps the two casts apart
            context.waitTicks(RuneBalance.cooldown(FIERY_BOLT) + 2);
            cast(context);
            context.waitTicks(2);
            context.takeScreenshot("rune-staff-touch");
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(close) instanceof Zombie mob && mob.hasEffect(RuneContent.STILLED)),
                    "Stillness's Touch should still the zombie looked at");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private static void giveStaff(TestServerContext server, Rune rune)
    {
        server.runOnServer(minecraft ->
        {
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, rune);
            RuneStaffItem.setCharge(staff, rune.single(net.voxelindustry.voidheart.common.content.rune.GlyphRole.ELEMENT).orElseThrow(), RuneBalance.STAFF_CHARGE);
            player(minecraft).getInventory().setItem(0, staff);
            player(minecraft).getInventory().setSelectedSlot(0);
        });
    }

    private static void cast(ClientGameTestContext context)
    {
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(RuneBalance.CAST_WINDUP + 3);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(3);
    }
}
