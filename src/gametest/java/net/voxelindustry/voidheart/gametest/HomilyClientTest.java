package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignTextSlot;
import net.voxelindustry.voidheart.client.curse.CurseHooks;
import net.voxelindustry.voidheart.client.curse.HomilyCurse;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.CurseTimings;
import net.voxelindustry.voidheart.mixin.client.ChatComponentAccessor;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The game's own text lying about the player: chat lines that take themselves back when the chat opens, a subtitle, the held item's name, a sign until
 * stared at, and a death that never happened.
 */
public class HomilyClientTest implements FabricClientGameTest
{
    private static final BlockPos SIGN = new BlockPos(-3, FLAT_FEET, -6);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        boolean subtitles = context.computeOnClient(minecraft -> minecraft.options.showSubtitles().get());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("weather clear");
            server.runCommand("gamemode survival @a");
            clearArea(server, 0);
            server.runCommand("setblock " + SIGN.getX() + " " + SIGN.getY() + " " + SIGN.getZ() + " oak_sign[rotation=0]{front_text:{messages:['\"Keep out\"','\"\"','\"\"','\"\"']}}");
            server.runCommand("item replace entity @a weapon.mainhand with iron_sword");
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                minecraft.options.showSubtitles().set(true);
            });
            hideGui(context, false);
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 8");
            context.waitTicks(20);

            testPlaysOut(context, server);
        }
        finally
        {
            context.runOnClient(minecraft ->
            {
                minecraft.options.setCameraType(camera);
                minecraft.options.showSubtitles().set(subtitles);
            });
            hideGui(context, hudHidden);
            context.waitTicks(2);
        }
    }

    private void testPlaysOut(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("voidheart curse trigger homily @a");
        context.waitTicks(3);
        expectRunning(server, CurseKind.HOMILY, "the text curse");

        waitAge(context, HomilyCurse.LEFT_AT + 3);
        expect(chatHas(context, "left the game"), "Expected the chat to say the player left");
        context.takeScreenshot("homily-01-left");

        context.getInput().pressKey(options -> options.keyChat);
        context.waitTicks(3);
        expect(!chatHas(context, "left the game"), "Expected the lie gone from the chat once it is opened");
        context.takeScreenshot("homily-02-chat-opened");
        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);

        waitAge(context, HomilyCurse.SUBTITLE_AT + 12);
        context.takeScreenshot("homily-03-subtitle");

        waitAge(context, HomilyCurse.NAME_FROM + 6);
        expectClient(context, "Expected the held item's name shown", minecraft -> curse(minecraft).nameShown());
        var shownName = context.computeOnClient(minecraft -> CurseHooks.selectedItemName() == null ? null : CurseHooks.selectedItemName().getString());
        var ownName = context.computeOnClient(minecraft -> minecraft.player.getName().getString());
        expect(ownName.equals(shownName), "Expected the held item named after the player, " + ownName + ", it shows " + shownName);
        context.takeScreenshot("homily-04-name");

        waitAge(context, HomilyCurse.SIGN_FROM + 12);
        expectClient(context, "Expected the sign in view to be taken, got " + context.computeOnClient(minecraft -> curse(minecraft).sign()),
                minecraft -> SIGN.equals(curse(minecraft).sign()));
        var original = context.computeOnClient(minecraft -> signLine(minecraft, false));
        var written = context.computeOnClient(minecraft -> signLine(minecraft, true));
        expect(ownName.equals(written), "Expected the sign to read the player's name, " + ownName + ", it reads " + written);
        context.takeScreenshot("homily-05-sign");
        server.runCommand("tp @a " + aimedPose(0.5, FLAT_FEET, 0.5, SIGN.getX() + 0.5, SIGN.getY() + 0.6, SIGN.getZ() + 0.5));
        context.waitFor(minecraft -> curse(minecraft).signSeen(), 20);
        context.waitTicks(2);
        context.takeScreenshot("homily-06-sign-stared");
        var after = context.computeOnClient(minecraft -> signLine(minecraft, true));
        expect(original.equals(after), "Expected the sign to read as it was once stared at, " + original + ", it reads " + after);
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 8");

        waitAge(context, HomilyCurse.DEATH_AT + 3);
        expect(chatHas(context, "fell out of the world"), "Expected the chat to say the player fell out of the world");
        context.takeScreenshot("homily-07-death");

        context.waitFor(minecraft -> curse(minecraft) == null, CurseTimings.HOMILY_TICKS);
        expect(!chatHas(context, "fell out of the world"), "Expected every lie taken back once it ends");
        waitFor(context, server, 40, "Expected the server to let go of the text curse", minecraft -> net.voxelindustry.voidheart.common.curse.Curses.running(player(minecraft)) == null);
    }

    /**
     * The sign's second line, the one its name is written on, as the curse shows it or as it really is.
     */
    private static String signLine(Minecraft minecraft, boolean shown)
    {
        if (!(minecraft.level.getBlockEntity(SIGN) instanceof SignBlockEntity sign))
            throw new AssertionError("Expected a sign at " + SIGN);
        var text = sign.getText(SignTextSlot.FRONT);
        if (shown)
            text = CurseHooks.signText(SIGN, text);
        return text.getMessages(false).get(1).getString();
    }

    private static boolean chatHas(ClientGameTestContext context, String text)
    {
        return context.computeOnClient(minecraft -> ((ChatComponentAccessor) minecraft.gui.hud.getChat()).voidheart$allMessages().stream()
                .anyMatch(message -> message.content().getString().contains(text)));
    }

    private static void waitAge(ClientGameTestContext context, int age)
    {
        context.waitFor(minecraft -> curse(minecraft) != null && curse(minecraft).age() >= age, age + 40);
    }

    private static @Nullable HomilyCurse curse(Minecraft minecraft)
    {
        return CurseViews.curse(minecraft, HomilyCurse.class);
    }
}
