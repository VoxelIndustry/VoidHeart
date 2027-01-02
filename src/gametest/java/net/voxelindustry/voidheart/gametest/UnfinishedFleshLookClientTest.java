package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.ExtendedBody;
import net.voxelindustry.voidheart.common.content.body.unfinished.Growth;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;
import net.voxelindustry.voidheart.common.content.body.unfinished.Unfinished;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;

import java.util.Optional;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/** Pictures of Unfinished Flesh: the nape, each organ from before and behind, one growing in another's place, in armour, at night and in first person. */
public class UnfinishedFleshLookClientTest implements FabricClientGameTest
{
    private static final Vec3 HOME = new Vec3(0.5, FLAT_FEET, 0.5);
    private static final Vec3 FRONT = new Vec3(0.9, 1.6, 2.5), BEHIND = new Vec3(1, 1.7, -2.5), MIDDLE = new Vec3(0, 1.05, 0);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamemode survival @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                aimCamera(server, HOME.x, HOME.y, HOME.z, HOME.x, HOME.y + 1.62, HOME.z + 10);
                context.waitTicks(10);
                hideGui(context, true);

                bear(context, server, null);
                SideView.capture(context, new Vec3(0.6, 2.1, -1.5), new Vec3(0, 1.45, 0), "organ-nape");
                for (var organ : Organ.values())
                    each(context, server, organ);
                replaced(context, server);
                night(context, server);
                armour(context, server);
                eyes(context, server);
                moves(context, server);
            }
            finally
            {
                context.runOnClient(minecraft -> SideView.eye = null);
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void bear(ClientGameTestContext context, TestServerContext server, Organ organ)
    {
        server.runOnServer(minecraft ->
        {
            Unfinished.hurry(player(minecraft));
            Body.set(player(minecraft), ExtendedBody.PLAIN.with(BodyExtension.UNFINISHED_FLESH).growing(Optional.ofNullable(organ)));
        });
        context.waitTicks(4);
    }

    private static void each(ClientGameTestContext context, TestServerContext server, Organ organ)
    {
        bear(context, server, organ);
        var name = "organ-" + organ.getSerializedName();
        boolean tall = organ == Organ.HORNS || organ == Organ.EARS;
        SideView.capture(context, tall ? FRONT.scale(1.35) : FRONT, tall ? MIDDLE.add(0, 0.35, 0) : MIDDLE, name + "-front");
        SideView.capture(context, BEHIND, MIDDLE, name + "-back");
        SideView.capture(context, new Vec3(2.8, 1.4, 0.2), MIDDLE, name + "-side");
        var near = switch (organ)
        {
            case HOOKED_FEET -> new Vec3(0.1, 0.25, 0);
            case FINS, QUILLS -> new Vec3(0, 1.1, 0);
            case GLAND -> new Vec3(0, 1.35, 0);
            default -> new Vec3(0, 1.7, 0);
        };
        var from = organ == Organ.QUILLS || organ == Organ.FINS ? new Vec3(0.9, 1.6, -1.3) : near.add(0.6, 0.35, 1.2);
        SideView.capture(context, from, near, name + "-near");
    }

    private static void replaced(ClientGameTestContext context, TestServerContext server)
    {
        for (var turn : new Organ[][]{{null, Organ.HORNS}, {Organ.HORNS, Organ.HOOKED_FEET}, {Organ.QUILLS, Organ.EYES}})
        {
            bear(context, server, turn[0]);
            server.runCommand("tick freeze");
            context.waitTicks(3);
            for (int age : new int[]{10, 18, 25, 31, 40, 48, 56})
            {
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    Unfinished.hurry(player);
                    Body.set(player, Body.of(player).growing(Optional.ofNullable(turn[0])));
                    Unfinished.grow(player, turn[1]);
                });
                server.runCommand("tick step " + age);
                long until = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) + age;
                context.waitFor(minecraft -> minecraft.level.getGameTime() >= until, 200);
                context.waitTicks(2);
                var name = "organ-grows-%s-%02d".formatted(turn[1].getSerializedName(), age);
                SideView.capture(context, turn[0] == Organ.QUILLS ? new Vec3(0.9, 1.9, 1.9) : FRONT, MIDDLE, name);
                if (turn[0] == Organ.QUILLS)
                    SideView.capture(context, BEHIND, MIDDLE, name + "-back");
            }
            server.runCommand("tick unfreeze");
            context.waitTicks(Growth.TICKS + 5);
        }
    }

    private static void night(ClientGameTestContext context, TestServerContext server)
    {
        freezeTime(server, "midnight");
        for (var organ : new Organ[]{Organ.GLAND, Organ.EYES})
        {
            bear(context, server, organ);
            context.waitTicks(20);
            SideView.capture(context, FRONT, MIDDLE, "organ-night-" + organ.getSerializedName());
        }
        freezeTime(server, "noon");
        context.waitTicks(10);
    }

    private static void armour(ClientGameTestContext context, TestServerContext server)
    {
        for (var piece : new String[][]{{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}})
            server.runCommand("item replace entity @a armor.%s with netherite_%s".formatted(piece[0], piece[1]));
        for (var organ : Organ.values())
        {
            bear(context, server, organ);
            var name = "organ-armoured-" + organ.getSerializedName();
            SideView.capture(context, organ == Organ.QUILLS || organ == Organ.FINS ? BEHIND : FRONT, MIDDLE, name);
        }
        server.runCommand("clear @a");
        bear(context, server, Organ.HORNS);
        server.runOnServer(minecraft ->
        {
            var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
            frame.set(RubrumContent.VOID_CHARGE, ArmorBalance.FRAME_CAPACITY);
            player(minecraft).setAttached(ArmorWear.WORN, new WornArmor(frame, WornArmor.Phase.WORN, minecraft.overworld().getGameTime() - 200));
        });
        context.waitTicks(10);
        SideView.capture(context, new Vec3(1.4, 2.2, 3.6), new Vec3(0, 1.4, 0), "organ-frame");
        server.runOnServer(minecraft -> player(minecraft).removeAttached(ArmorWear.WORN));
        context.waitTicks(6);
    }

    /** Hanging on a wall, charging with the head down, spitting, swimming with the fins spread and struck with the quills up. */
    private static void moves(ClientGameTestContext context, TestServerContext server)
    {
        bear(context, server, Organ.HOOKED_FEET);
        server.runCommand("fill -3 %d 3 3 %d 4 stone_bricks".formatted(FLAT_FEET, FLAT_FEET + 7));
        aimCamera(server, 0.5, FLAT_FEET, 2.5, 0.5, FLAT_FEET + 1.62, 9);
        context.waitTicks(4);
        context.getInput().holdKey(options -> options.keyUp);
        context.getInput().holdKey(options -> options.keyJump);
        context.waitFor(minecraft -> minecraft.player.getY() > FLAT_FEET + 2.5, 60);
        context.getInput().releaseKey(options -> options.keyJump);
        SideView.capture(context, new Vec3(2.6, 1.6, -2.2), MIDDLE, "organ-climbs");
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        context.getInput().releaseKey(options -> options.keyUp);
        context.waitTicks(5);
        SideView.capture(context, new Vec3(2.6, 1.6, -2.2), MIDDLE, "organ-hangs");
        context.getInput().releaseKey(options -> options.keyShift);
        server.runCommand("fill -3 %d 3 3 %d 4 air".formatted(FLAT_FEET, FLAT_FEET + 7));

        bear(context, server, Organ.HORNS);
        aimCamera(server, HOME.x, HOME.y, HOME.z, HOME.x, HOME.y + 1.62, HOME.z + 10);
        context.waitTicks(10);
        context.getInput().pressKey(InputConstants.KEY_Z);
        context.waitTicks(4);
        SideView.capture(context, new Vec3(3.4, 1.5, 1.6), MIDDLE, "organ-charges");
        context.waitTicks(20);

        bear(context, server, Organ.GLAND);
        aimCamera(server, HOME.x, HOME.y, HOME.z, HOME.x, HOME.y + 1.62, HOME.z + 10);
        context.waitTicks(10);
        context.getInput().pressKey(InputConstants.KEY_Z);
        context.waitTicks(1);
        SideView.capture(context, new Vec3(3.2, 1.7, 1.9), new Vec3(0, 1.1, 0.9), "organ-spits");

        bear(context, server, Organ.QUILLS);
        server.runOnServer(minecraft -> player(minecraft).hurtServer(minecraft.overworld(), player(minecraft).damageSources().magic(), 1));
        context.waitTicks(2);
        SideView.capture(context, BEHIND, MIDDLE, "organ-bristles");

        bear(context, server, Organ.FINS);
        server.runCommand("fill -4 %d 10 5 %d 40 water".formatted(FLAT_FEET, FLAT_FEET + 4));
        aimCamera(server, 0.5, FLAT_FEET + 1.5, 12, 0.5, FLAT_FEET + 3.1, 60);
        context.waitTicks(4);
        context.getInput().holdKey(options -> options.keySprint);
        context.getInput().holdKey(options -> options.keyUp);
        context.waitFor(minecraft -> minecraft.player.isSwimming(), 40);
        context.waitTicks(14);
        SideView.capture(context, new Vec3(2, 1.9, -1.9), new Vec3(0, 0.4, 0.2), "organ-swims");
        context.getInput().releaseKey(options -> options.keySprint);
        context.getInput().releaseKey(options -> options.keyUp);
    }

    /** What its bearer sees of it. */
    private static void eyes(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, false);
        for (var organ : new Organ[]{Organ.QUILLS, Organ.FINS, Organ.EYES})
        {
            bear(context, server, organ);
            context.waitTicks(10);
            context.takeScreenshot("organ-own-eyes-" + organ.getSerializedName());
        }
        for (var organ : Organ.values())
        {
            bear(context, server, organ);
            context.runOnClient(minecraft -> minecraft.player.setXRot(70));
            context.waitTicks(3);
            context.runOnClient(minecraft -> minecraft.player.setXRot(0));
        }
        hideGui(context, true);
    }
}
