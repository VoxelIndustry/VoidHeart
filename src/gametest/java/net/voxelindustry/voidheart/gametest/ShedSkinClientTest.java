package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.BodyRingScreen;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyAct;
import net.voxelindustry.voidheart.common.content.body.BodyContent;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.Hunts;
import net.voxelindustry.voidheart.common.content.body.shedskin.Shed;
import net.voxelindustry.voidheart.common.content.body.shedskin.ShedSkin;
import net.voxelindustry.voidheart.common.content.body.shedskin.Shedding;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Shed Skin, in survival and by the player's own key: eaten once and refused after, then stepped out of with a zombie, a skeleton and a piglin brute hunting
 * the player, who all go for it and wear it down while the player goes unharmed, but for the one they strike. The key again puts them back where it stands, and
 * not out of the next one yet. One torn apart, one left standing and one left far behind all leave them in another. Captures show the seam, the raw body, the
 * skin from before and behind as it goes to tatters, and it folding up.
 */
public class ShedSkinClientTest implements FabricClientGameTest
{
    private static final Vec3 HOME = new Vec3(0.5, FLAT_FEET, 0.5);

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
                server.runCommand("difficulty normal");
                server.runCommand("gamemode survival @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                stand(context, server, HOME, HOME.add(0, 1.6, 10));

                eaten(context, server);
                worn(context, server);
                hunted(context, server);
                looks(context, server);
                torn(context, server);
                outlasted(context, server);
                leftBehind(context, server);
            }
            finally
            {
                context.getInput().releaseKey(InputConstants.KEY_Z);
                hideGui(context, false);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void stand(ClientGameTestContext context, TestServerContext server, Vec3 feet, Vec3 toward)
    {
        aimCamera(server, feet.x, feet.y, feet.z, toward.x, toward.y, toward.z);
        context.waitTicks(4);
        waitForClient(context, 40, "The player should stand on the ground", minecraft -> minecraft.player.onGround());
    }

    /** A picture from one place of the land toward another. */
    private static void side(ClientGameTestContext context, Vec3 from, Vec3 to, String name)
    {
        var feet = context.computeOnClient(minecraft -> minecraft.player.position());
        SideView.capture(context, from.subtract(feet), to.subtract(feet), name);
    }

    private static void quiet(ClientGameTestContext context)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.gui.hud.setOverlayMessage(Component.empty(), false);
            minecraft.gui.hud.getChat().clearMessages(false);
        });
    }

    private static ShedSkin skin(MinecraftServer server)
    {
        return Shedding.standing(player(server));
    }

    private static void settled(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a run voidheart conquest body settle");
        context.waitTicks(2);
    }

    private static void key(ClientGameTestContext context)
    {
        context.getInput().pressKey(InputConstants.KEY_Z);
        context.waitTicks(3);
    }

    private static void stepOut(ClientGameTestContext context, TestServerContext server)
    {
        settled(context, server);
        key(context);
        waitFor(context, server, 20, "The key should have the player step out of their skin", minecraft -> skin(minecraft) != null);
    }

    private static void eaten(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var stack = new ItemStack(BodyContent.SHED_SKIN);
            expect(stack.getItem().finishUsingItem(stack, player.level(), player).isEmpty(), "A Shed Skin should be eaten");
            expect(Body.bears(player, BodyExtension.SHED_SKIN), "Eating it should have it borne");
            var second = new ItemStack(BodyContent.SHED_SKIN);
            expect(!second.getItem().finishUsingItem(second, player.level(), player).isEmpty(), "A second one should be refused and kept");
            player.removeAllEffects();
        });
        context.waitTicks(5);
    }

    private static void worn(ClientGameTestContext context, TestServerContext server)
    {
        hideGui(context, true);
        side(context, HOME.add(0.9, 1.5, -2.2), HOME.add(0, 1, 0), "shed-seam");
        side(context, HOME.add(0.5, 1.9, -1), HOME.add(0, 1.4, 0), "shed-seam-near");
        server.runCommand("item replace entity @a armor.chest with netherite_chestplate");
        context.waitTicks(5);
        side(context, HOME.add(0.9, 1.5, -2.2), HOME.add(0, 1, 0), "shed-seam-chestplate");
        server.runCommand("item replace entity @a armor.chest with air");
        hideGui(context, false);
    }

    private static Mob foe(MinecraftServer server, int id)
    {
        return (Mob) server.overworld().getEntity(id);
    }

    private static void hunted(ClientGameTestContext context, TestServerContext server)
    {
        int[] foes = server.computeOnServer(minecraft ->
        {
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, 0.5, FLAT_FEET, 7.5);
            var skeleton = spawn(minecraft, EntityTypes.SKELETON, -4.5, FLAT_FEET, 8.5);
            var brute = spawn(minecraft, EntityTypes.PIGLIN_BRUTE, 4.5, FLAT_FEET, 7.5);
            ((PiglinBrute) brute).setImmuneToZombification(true);
            // Or they burn, pictured at noon
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            skeleton.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            return new int[]{zombie.getId(), skeleton.getId(), brute.getId()};
        });
        waitFor(context, server, 100, "All three should hunt the player", minecraft ->
        {
            for (int id : foes)
                if (!Hunts.isAfter(foe(minecraft, id), player(minecraft)))
                    return false;
            return true;
        });
        key(context);
        expectClient(context, "The player should see themselves raw", minecraft -> Shedding.isOut(minecraft.player) && minecraft.player.getSkin().body().texturePath().getPath().contains("raw"));
        server.runOnServer(minecraft ->
        {
            player(minecraft).setHealth(player(minecraft).getMaxHealth());
            var skin = skin(minecraft);
            expect(skin != null && skin.position().distanceTo(player(minecraft).position()) < 1.5, "It should stand where they did");
            expect(skin.getMaxHealth() == player(minecraft).getMaxHealth(), "It should take as much as they would");
        });
        stand(context, server, HOME.add(-3.5, 0, -3.5), HOME.add(0, 0.5, 0));
        waitFor(context, server, 10, "Everything hunting the player should turn on the skin", minecraft ->
        {
            for (int id : foes)
                if (!Hunts.isAfter(foe(minecraft, id), skin(minecraft)) || Hunts.isAfter(foe(minecraft, id), player(minecraft)))
                    return false;
            return true;
        });
        expectClient(context, "Its owner should look past it", minecraft -> minecraft.hitResult.getType() != HitResult.Type.ENTITY);
        waitFor(context, server, 200, "They should strike it", minecraft -> skin(minecraft) != null && skin(minecraft).getHealth() < skin(minecraft).getMaxHealth() - 3);
        // Past the red of the last blow
        context.waitTicks(11);
        quiet(context);
        hideGui(context, true);
        side(context, HOME.add(4.5, 2.6, -4), HOME.add(-1, 0.8, -0.4), "shed-hunted");
        hideGui(context, false);
        context.takeScreenshot("shed-hunted-eyes");

        server.runOnServer(minecraft ->
        {
            var zombie = foe(minecraft, foes[0]);
            expect(player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "None of them should have touched the player");
            zombie.hurtServer(minecraft.overworld(), player(minecraft).damageSources().playerAttack(player(minecraft)), 1);
        });
        context.waitTicks(12);
        server.runOnServer(minecraft ->
        {
            expect(Hunts.isAfter(foe(minecraft, foes[0]), player(minecraft)), "The one they struck should know them again");
            expect(Hunts.isAfter(foe(minecraft, foes[1]), skin(minecraft)), "The skeleton should stay on the skin");
            foe(minecraft, foes[0]).discard();
            skin(minecraft).setHealth(skin(minecraft).getMaxHealth());
        });
        var stood = server.computeOnServer(minecraft -> skin(minecraft).position());
        stand(context, server, HOME.add(-7.5, 0, -6.5), HOME.add(0, 1.6, 0));
        key(context);
        server.runOnServer(minecraft ->
        {
            expect(!Shedding.isOut(player(minecraft)), "The key again should have them back in it");
            expect(player(minecraft).position().distanceTo(stood) < 1.5, "They should be where it stood, not at " + player(minecraft).position());
            expect(minecraft.overworld().getEntitiesOfClass(ShedSkin.class, player(minecraft).getBoundingBox().inflate(16)).isEmpty(), "Nothing of it should be left standing");
            expect(Hunts.isAfter(foe(minecraft, foes[1]), player(minecraft)), "What was on it should be on them");
        });
        key(context);
        server.runOnServer(minecraft -> expect(!Shedding.isOut(player(minecraft)) && Shedding.settles(player(minecraft)), "A new skin shouldn't come off at once"));
        context.takeScreenshot("shed-settles-eyes");
        context.getInput().holdKey(InputConstants.KEY_Z);
        waitForClient(context, 20, "Holding the key should open the ring", minecraft -> minecraft.gui.screen() instanceof BodyRingScreen);
        hover(context, context.computeOnClient(minecraft -> ((BodyRingScreen) minecraft.gui.screen()).plateCenter(BodyAct.SHED_SKIN)));
        context.waitTicks(3);
        context.takeScreenshot("shed-ring-settles");
        context.getInput().releaseKey(InputConstants.KEY_Z);
        context.waitTicks(3);
        server.runOnServer(minecraft ->
        {
            for (int id : foes)
                if (minecraft.overworld().getEntity(id) instanceof LivingEntity left)
                    left.discard();
            player(minecraft).setHealth(player(minecraft).getMaxHealth());
        });
    }

    private static void wear(TestServerContext server, String material)
    {
        for (var piece : new String[][]{{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}})
            server.runCommand("item replace entity @a armor.%s with %s".formatted(piece[0], material == null ? "air" : material + "_" + piece[1]));
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, HOME, HOME.add(0, 1.6, 10));
        stepOut(context, server);
        hideGui(context, true);
        side(context, HOME.add(2.8, 1.7, -1.4), HOME.add(0, 1, -0.4), "shed-splits");
        hideGui(context, false);
        context.waitTicks(10);
        quiet(context);
        context.takeScreenshot("shed-eyes-out");
        server.runOnServer(minecraft ->
        {
            double behind = skin(minecraft).getZ() - player(minecraft).getZ();
            expect(Math.abs(Mth.wrapDegrees(skin(minecraft).yBodyRot - player(minecraft).getYRot())) < 5, "It should stand facing as they did");
            expect(behind > 0.7 && behind < 1.3, "They should have slipped out of its back, not " + behind + " behind it");
        });
        hideGui(context, true);
        // A few paces off to its side, looking the same way
        stand(context, server, HOME.add(-1.6, 0, 0), HOME.add(-1.6, 1.6, 10));
        context.waitTicks(8);
        side(context, HOME.add(-0.8, 1.6, -3.4), HOME.add(-0.8, 1, 0), "shed-back");
        side(context, HOME.add(-0.8, 1.5, 3.4), HOME.add(-0.8, 1, 0), "shed-front");
        side(context, HOME.add(0.5, 1.7, -1.3), HOME.add(0, 1.3, 0), "shed-back-near");
        side(context, HOME.add(-0.4, 1.6, 1.3), HOME.add(0, 1.4, 0), "shed-front-near");
        side(context, HOME.add(-2, 1.7, 1.2), HOME.add(-1.6, 1.5, 0), "shed-raw-face");
        side(context, HOME.add(2.6, 1.4, 0.2), HOME.add(0, 1, 0), "shed-side");
        server.runCommand("tick freeze");
        for (int tenth : new int[]{7, 4, 1})
        {
            server.runOnServer(minecraft -> skin(minecraft).setHealth(skin(minecraft).getMaxHealth() * tenth / 10F));
            server.runCommand("tick step 30");
            context.waitTicks(40);
            side(context, HOME.add(1.3, 1.5, -2), HOME.add(0, 0.9, 0), "shed-torn-back-" + tenth);
            side(context, HOME.add(-1, 1.5, 2.2), HOME.add(0, 0.9, 0), "shed-torn-front-" + tenth);
        }
        server.runCommand("tick unfreeze");
        server.runOnServer(minecraft -> skin(minecraft).setHealth(skin(minecraft).getMaxHealth()));
        hideGui(context, false);
        context.takeScreenshot("shed-eyes-raw-arm");
        hideGui(context, true);
        wear(server, "netherite");
        context.waitTicks(6);
        side(context, HOME.add(-3, 1.6, 2), HOME.add(-1.6, 1, 0), "shed-raw-armoured");
        wear(server, null);
        freezeTime(server, "midnight");
        context.waitTicks(20);
        side(context, HOME.add(-0.8, 1.6, -3.4), HOME.add(-0.8, 1, 0), "shed-back-night");
        freezeTime(server, "noon");
        hideGui(context, false);
    }

    private static void torn(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var skin = skin(minecraft);
            skin.hurtServer(minecraft.overworld(), player(minecraft).damageSources().playerAttack(player(minecraft)), 100);
            expect(skin.getHealth() == skin.getMaxHealth(), "Its owner's own blows should leave it be");
            skin.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().magic(), 100);
            expect(!Shedding.isOut(player(minecraft)) && Shedding.settles(player(minecraft)), "Torn apart, it should leave them in another");
        });
        hideGui(context, true);
        for (int tick = 0; tick < 5; tick++)
        {
            context.waitTicks(1);
            side(context, HOME.add(1.6, 1.3, 2.2), HOME.add(0, 0.7, 0), "shed-falls-" + tick);
        }
        hideGui(context, false);
        context.takeScreenshot("shed-torn-eyes");
        waitFor(context, server, 30, "Nothing of it should be left", minecraft -> minecraft.overworld().getEntitiesOfClass(ShedSkin.class, player(minecraft).getBoundingBox().inflate(16)).isEmpty());
    }

    private static void outlasted(ClientGameTestContext context, TestServerContext server)
    {
        stepOut(context, server);
        context.waitTicks(Shed.LASTS - 40);
        server.runOnServer(minecraft -> expect(Shedding.isOut(player(minecraft)), "It should stand nearly 20 seconds"));
        hideGui(context, true);
        stand(context, server, HOME.add(-3.2, 0, 0), HOME.add(-3.2, 1.6, 10));
        side(context, HOME.add(-2.6, 1.6, 2.4), HOME.add(-1.6, 1, 0), "shed-cold");
        hideGui(context, false);
        context.waitTicks(45);
        server.runOnServer(minecraft -> expect(!Shedding.isOut(player(minecraft)) && Shedding.settles(player(minecraft)), "Then another should have grown over them"));
        expectClient(context, "They should look themselves again", minecraft -> !minecraft.player.getSkin().body().texturePath().getPath().contains("raw"));
        context.takeScreenshot("shed-grown-eyes");
    }

    private static void leftBehind(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, HOME, HOME.add(0, 1.6, 10));
        server.runCommand("fill -1 %d -3 1 %d -1 air".formatted(FLAT_FEET - 3, FLAT_FEET - 1));
        stepOut(context, server);
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(Math.abs(player(minecraft).getZ() - HOME.z) < 0.1, "With a drop behind them they should stay where they are"));
        server.runCommand("tp @a 600 %d 600".formatted(FLAT_FEET));
        waitFor(context, server, Shed.LASTS / 2, "One left far behind should have another grow", minecraft -> !Shedding.isOut(player(minecraft)));
    }
}
