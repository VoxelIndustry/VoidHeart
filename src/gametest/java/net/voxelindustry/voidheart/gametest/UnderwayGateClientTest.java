package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.client.screen.LineMapScreen;
import net.voxelindustry.voidheart.common.content.underway.LineMapPayloads;
import net.voxelindustry.voidheart.common.content.underway.UnderwayGateOpening;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayGates;
import net.voxelindustry.voidheart.common.world.underway.UnderwayGates.Gate;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySection;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A station's signal cabin works the blast gates of its line: its levers jam while the rail level's security stands, and once it is secured a pull draws
 * the nearest gate each way up into its lintel a row at a time, for good, which the line map then shows open.
 */
public class UnderwayGateClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runCommand("execute as @a run voidheart underway enter station");
            context.waitTicks(20);
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            server.runCommand("execute as @a run voidheart underway gate cabin");
            context.waitTicks(20);
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            context.waitTicks(10);

            var cabin = server.computeOnServer(minecraft -> player(minecraft).position());
            var district = server.computeOnServer(minecraft -> DistrictPos.at(player(minecraft).getBlockX(), player(minecraft).getBlockZ()));
            var gates = server.computeOnServer(minecraft -> UnderwayGates.ofLevers(VoidDaedalus.level(minecraft).getSeed(), district));
            System.out.println("[UnderwayGate] district " + district + " gates " + gates);
            expect(gates.size() == 2, "A station's levers should reach a gate each way along its line, not " + gates);
            expectClient(context, "The cabin command did not leave the crosshair on a lever frame", minecraft -> minecraft.hitResult instanceof BlockHitResult hit
                    && minecraft.level.getBlockState(hit.getBlockPos()).is(VoidHeartBlocks.underwayProp(UnderwayProp.LEVER_FRAME)));
            context.takeScreenshot(TestScreenshotOptions.of("gate-cabin").withSize(1280, 720));

            pullUnsecured(context, world, district, gates);
            secure(world, district);
            pull(context, "voidheart.underway.levers.thrown");
            expect(server.computeOnServer(minecraft -> gates.stream().allMatch(UnderwayGateOpening.of(VoidDaedalus.level(minecraft))::isOpen)),
                    "Pulling the secured levers did not open the line's gates");
            pull(context, "voidheart.underway.levers.open");

            watchItRise(context, world, gates);
            readLineMap(context, world, cabin);
        } finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    /** With the rail level's security standing, the levers jam and nothing opens. */
    private static void pullUnsecured(ClientGameTestContext context, TestSingleplayerContext world, DistrictPos district, List<Gate> gates)
    {
        var server = world.getServer();
        boolean secured = server.computeOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var key = UnderwaySecurity.Key.at(player(minecraft).blockPosition());
            expect(key != null && key.section() == UnderwaySection.RAIL, "The levers do not stand in the rail level: " + key);
            return UnderwaySecurity.of(level).isSecured(level, key);
        });
        if (secured)
        {
            System.out.println("[UnderwayGate] The station's rail level held no security, so its levers were never locked");
            return;
        }
        pull(context, "voidheart.underway.levers.locked");
        expect(server.computeOnServer(minecraft -> gates.stream().noneMatch(UnderwayGateOpening.of(VoidDaedalus.level(minecraft))::isOpen)),
                "The levers opened a gate while the rail level's security stood");
    }

    /**
     * The rail level as a fort written before some of today's units were planned leaves it once cleared: one unit was never posted, so its count of
     * wrecks falls short of the plan, and every unit standing in the world falls.
     */
    private static void secure(TestSingleplayerContext world, DistrictPos district)
    {
        world.getServer().runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var key = new UnderwaySecurity.Key(district.x(), district.z(), UnderwaySection.RAIL);
            var security = UnderwaySecurity.of(level);
            var units = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new net.minecraft.world.phys.AABB(player(minecraft).blockPosition()).inflate(160, 64, 160),
                    mob -> mob instanceof net.voxelindustry.voidheart.common.content.underway.security.SecurityMob unit && key.equals(unit.link().key())
                           || mob instanceof net.voxelindustry.voidheart.common.content.underway.security.MountedUnit mounted && key.equals(mounted.link().key()));
            expect(units.size() >= 2, "Too few units stand in the rail level to stage an old fort: " + units.size());
            units.getFirst().discard();
            units.stream().skip(1).forEach(unit -> unit.kill(level));
            expect(!security.isSecured(level, key), "The rail level counts as secured though a unit of the plan never fell");
        });
    }

    static void pull(ClientGameTestContext context, String key)
    {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        var line = Component.translatable(key).getString();
        waitForClient(context, 40, "Pulling the levers did not answer \"" + line + "\", the overlay reads \"" + context.computeOnClient(GameTestKit::overlay) + "\"",
                minecraft -> line.equals(overlay(minecraft)));
    }

    /** Goes to the nearer gate and watches it draw up into its lintel, until the tunnel is clear from the ballast to the crown. */
    static void watchItRise(ClientGameTestContext context, TestSingleplayerContext world, List<Gate> gates)
    {
        var server = world.getServer();
        server.runCommand("execute as @a run voidheart underway gate goto");
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        var gate = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            return gates.stream().min(java.util.Comparator.comparingDouble(each -> Math.hypot(each.centreX() - player.getX(), each.centreZ() - player.getZ()))).orElseThrow();
        });
        var crown = new BlockPos(gate.minX(), Gate.maxY(), gate.minZ());
        var foot = new BlockPos(gate.maxX(), Gate.minY(), gate.maxZ());
        context.takeScreenshot(TestScreenshotOptions.of("gate-rising").withSize(1280, 720));
        boolean risen = false;
        for (int waited = 0; !risen && waited < UnderwayGates.ROWS * UnderwayGates.TICKS_PER_ROW + CHUNK_TIMEOUT_TICKS; waited += 10)
        {
            context.waitTicks(10);
            risen = server.computeOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                return level.isLoaded(crown) && level.getBlockState(crown).isAir();
            });
        }
        expect(risen, "The gate never drew up to its crown at " + crown);
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            for (var at : BlockPos.betweenClosed(new BlockPos(gate.minX(), Gate.minY(), gate.minZ()), new BlockPos(gate.maxX(), Gate.maxY(), gate.maxZ())))
                expect(!level.getBlockState(at).is(VoidHeartBlocks.UNDERWAY_BLAST_GATE), "The risen gate still holds a block at " + at);
            expect(!level.getBlockState(foot).is(VoidHeartBlocks.UNDERWAY_BLAST_GATE), "The gate's foot still stands");
        });
        context.waitTicks(10);
        context.takeScreenshot(TestScreenshotOptions.of("gate-risen").withSize(1280, 720));
    }

    /** The station's line map shows the gates it opened. */
    private static void readLineMap(ClientGameTestContext context, TestSingleplayerContext world, net.minecraft.world.phys.Vec3 cabin)
    {
        var server = world.getServer();
        server.runCommand("execute in voidheart:daedalus run tp @a " + cabin.x + " " + cabin.y + " " + cabin.z);
        context.waitTicks(10);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(LineMapPayloads.read(VoidDaedalus.level(minecraft), player.blockPosition(), player), "The station's line map would not open");
        });
        waitForClient(context, 40, "The line map's screen did not open", minecraft -> minecraft.gui.screen() instanceof LineMapScreen);
        expectClient(context, "The line map shows no gate open", minecraft -> ((LineMapScreen) minecraft.gui.screen()).chart().anyOpened());
        context.waitTicks(5);
        context.takeScreenshot(TestScreenshotOptions.of("gate-line-map").withSize(1280, 720));
        context.runOnClient(minecraft -> minecraft.gui.setScreen(null));
    }
}
