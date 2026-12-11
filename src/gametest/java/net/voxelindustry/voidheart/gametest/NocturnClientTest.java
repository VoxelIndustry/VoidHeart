package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.curse.NocturnCurse;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.Curses;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Inside a shut stone hall at noon, pale eyes open on the dark walls in view, shut when stared at or lit, all shut at once, then one last pair opens
 * close by and ends the curse on both sides once it is looked at.
 */
public class NocturnClientTest implements FabricClientGameTest
{
    private static final int FLOOR = FLAT_FEET - 1;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            clearArea(server, 0);
            // A shut hall, 15 wide, 5 high and 24 deep inside, lit by nothing
            server.runCommand("fill -8 " + FLOOR + " -21 8 " + (FLAT_FEET + 5) + " 4 stone hollow");
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            hideGui(context, true);
            context.waitTicks(30);

            testPlaysOut(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hudHidden);
            context.waitTicks(2);
        }
    }

    private void testPlaysOut(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("voidheart curse trigger nocturn @a");
        context.waitTicks(3);
        expectRunning(server, CurseKind.NOCTURN, "the dark curse");

        context.waitFor(minecraft -> curse(minecraft) != null && curse(minecraft).open() >= 6, NocturnCurse.OPENING_UNTIL);
        waitAge(context, 200);
        context.takeScreenshot("nocturn-01-opened");

        var near = context.computeOnClient(minecraft -> nearestOpen(minecraft));
        expect(near != null, "Expected a pair open in the dark");
        var normal = near.face.getUnitVec3();
        CurseViews.view(context, server, near.x + normal.x * 1.1, near.y + 0.05, near.z + normal.z * 1.1, near.x, near.y, near.z, "nocturn-02-close");

        // Stared at, a pair shuts and is gone
        server.runCommand("execute anchored eyes run tp @a 0.5 " + FLAT_FEET + " 0.5 facing " + near.x + " " + near.y + " " + near.z);
        context.waitTicks(10);
        String stare = context.computeOnClient(minecraft ->
        {
            var eye = minecraft.player.getEyePosition();
            var to = new Vec3(near.x, near.y, near.z).subtract(eye).normalize();
            return "eye " + eye + " look " + minecraft.player.getLookAngle() + " to " + to + " pair " + near.x + " " + near.y + " " + near.z + " open "
                    + near.isOpen() + " listed " + curse(minecraft).pairs().contains(near) + " age " + curse(minecraft).age();
        });
        expect(!near.isOpen(), "Expected the stared pair shut: " + stare);
        context.waitFor(minecraft -> !curse(minecraft).pairs().contains(near), 30);
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
        context.waitTicks(30);

        // Lit, a pair shuts too, wherever the player looks
        var lit = context.computeOnClient(minecraft -> anyOpen(minecraft));
        expect(lit != null, "Expected pairs open again after the stare");
        var litNormal = lit.face.getUnitVec3();
        var air = BlockPos.containing(lit.x + litNormal.x * 0.5, lit.y, lit.z + litNormal.z * 0.5);
        server.runCommand("setblock " + air.getX() + " " + air.getY() + " " + air.getZ() + " light[level=15]");
        context.waitFor(minecraft -> !curse(minecraft).pairs().contains(lit), 30);
        server.runCommand("setblock " + air.getX() + " " + air.getY() + " " + air.getZ() + " air");

        // Close to the far wall, so the last pair has somewhere near to open
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " -16.5 180 0");
        waitAge(context, NocturnCurse.ALL_SHUT_AT + 2);
        long open = context.computeOnClient(minecraft -> curse(minecraft).open());
        expect(open == 0, "Expected every pair shut at once, " + open + " still open");
        context.takeScreenshot("nocturn-03-all-shut");

        waitAge(context, NocturnCurse.LAST_AT + 2);
        var last = context.computeOnClient(minecraft -> curse(minecraft).last());
        expect(last != null, "Expected a last pair close by");
        double away = context.computeOnClient(minecraft -> minecraft.player.getEyePosition().distanceTo(new Vec3(last.x, last.y, last.z)));
        expect(away >= 3 && away <= 8, "Expected the last pair 3 to 8 blocks away, it is " + away);
        expect(last.isOpen(), "Expected the last pair open until looked at");
        int left = context.computeOnClient(minecraft -> curse(minecraft).pairs().size());
        expect(left == 1, "Expected every earlier pair gone once the last one opens, " + left + " pairs listed");
        context.waitTicks(4);
        context.takeScreenshot("nocturn-04-last");

        server.runCommand("execute anchored eyes run tp @a 0.5 " + FLAT_FEET + " -16.5 facing " + last.x + " " + last.y + " " + last.z);
        context.waitFor(minecraft -> curse(minecraft) == null || curse(minecraft).lastSeen(), 30);
        context.takeScreenshot("nocturn-05-seen");
        context.waitFor(minecraft -> curse(minecraft) == null, 40);
        waitFor(context, server, 20, "Expected the client's word to end the dark curse on the server", minecraft -> Curses.running(player(minecraft)) == null);
    }

    private static NocturnCurse.@Nullable Pair nearestOpen(Minecraft minecraft)
    {
        var eye = minecraft.player.getEyePosition();
        NocturnCurse.Pair best = null;
        for (var pair : curse(minecraft).pairs())
            if (pair.isOpen() && (best == null || eye.distanceToSqr(pair.x, pair.y, pair.z) < eye.distanceToSqr(best.x, best.y, best.z)))
                best = pair;
        return best;
    }

    private static NocturnCurse.@Nullable Pair anyOpen(Minecraft minecraft)
    {
        for (var pair : curse(minecraft).pairs())
            if (pair.isOpen())
                return pair;
        return null;
    }

    private static void waitAge(ClientGameTestContext context, int age)
    {
        context.waitFor(minecraft -> curse(minecraft) != null && curse(minecraft).age() >= age, age + 40);
    }

    private static @Nullable NocturnCurse curse(Minecraft minecraft)
    {
        return CurseViews.curse(minecraft, NocturnCurse.class);
    }
}
