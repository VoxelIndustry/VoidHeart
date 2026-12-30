package net.voxelindustry.voidheart.gametest;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.palatine.keeper.FlightWatch;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expectClient;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A use with an empty hand on a covenant mate in the Void Armor climbs onto their shoulder, but not on a stranger, one out of it, with something in hand or
 * in a frame of one's own. The rider goes where the wearer goes, is spared the falls the frame takes, and is set down beside them by sneaking, under a low ceiling, as
 * the frame opens or as the two part. A wearer is told who is on their shoulder, which is pictured from their own eyes and from round them. The other player is a stand-in.
 */
public class VoidArmorShoulderClientTest implements FabricClientGameTest
{
    private static final GameProfile MATE = new GameProfile(UUID.nameUUIDFromBytes("shoulder-mate".getBytes()), "mate");
    /** Ticks before somebody who got down may ride again, and a few more. */
    private static final int REST = 65;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("time set noon");
            server.runCommand("gamerule advance_time false");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            server.runOnServer(VoidArmorShoulderClientTest::addMate);
            stand(context, server);

            climbs(context, server);
            followsAndFalls(context, server);
            getsDown(context, server);
            ownFrameRidesNothing(context, server);
            carriesMate(context, server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private static void climbs(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> frame(mate(minecraft), WornArmor.Phase.WORN));
        context.waitTicks(5);
        use(context);
        expect(!riding(server), "A stranger shouldn't be ridden");
        join(server);
        server.runOnServer(minecraft -> mate(minecraft).removeAttached(ArmorWear.WORN));
        context.waitTicks(5);
        use(context);
        expect(!riding(server), "A player out of any frame shouldn't be ridden");
        server.runOnServer(minecraft -> frame(mate(minecraft), WornArmor.Phase.WORN));
        server.runCommand("give @a stone");
        context.waitTicks(5);
        use(context);
        expect(!riding(server), "A full hand shouldn't climb");
        server.runCommand("clear @a");
        context.waitTicks(5);
        climb(context, server);
        expectClient(context, "The rider's client should have them on the shoulder", minecraft -> minecraft.player.getVehicle() != null);
        expect(!server.computeOnServer(minecraft -> mate(minecraft).hasExactlyOnePlayerPassenger()), "A rider leaving should never take the wearer along");
        context.waitTicks(5);
        context.takeScreenshot("shoulder-rider-view");
        SideView.capture(context, new Vec3(-1, 0.5, 5), new Vec3(-0.4, -0.3, 0), "shoulder-rider-front");
    }

    private static void followsAndFalls(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> mate(minecraft).setPos(4.5, FLAT_FEET, 6.5));
        context.waitTicks(10);
        double server1 = server.computeOnServer(minecraft -> player(minecraft).position().distanceTo(mate(minecraft).position()));
        double client = context.computeOnClient(minecraft -> minecraft.player.position().distanceTo(new Vec3(4.5, FLAT_FEET, 6.5)));
        expect(server1 < 2.5 && client < 2.5, "The rider should go where the wearer goes, " + server1 + " off, " + client + " on their client");

        float whole = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        fall(context, server);
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth()) == whole, "The charged frame should take the fall for its rider");
        server.runOnServer(minecraft -> ArmorWear.setCharge(mate(minecraft), 0));
        fall(context, server);
        float left = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        expect(left < whole && left > 0, "An empty frame should leave its rider their share of the fall, left " + left + " of " + whole);
        server.runOnServer(minecraft ->
        {
            ArmorWear.setCharge(mate(minecraft), ArmorBalance.FRAME_CAPACITY);
            mate(minecraft).setHealth(20);
            player(minecraft).setHealth(20);
        });
    }

    private static void fall(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> mate(minecraft).causeFallDamage(12, 1, mate(minecraft).damageSources().fall()));
        context.waitTicks(2);
    }

    private static void getsDown(ClientGameTestContext context, TestServerContext server)
    {
        context.getInput().holdKey(options -> options.keyShift);
        waitFor(context, server, 20, "Sneaking should climb down", minecraft -> !player(minecraft).isPassenger());
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(3);
        beside(server);

        stand(context, server);
        climb(context, server);
        var head = server.computeOnServer(minecraft -> BlockPos.containing(player(minecraft).getEyePosition()));
        server.runCommand("setblock " + head.getX() + " " + head.getY() + " " + head.getZ() + " stone");
        waitFor(context, server, 5, "A ceiling at their head should set the rider down", minecraft -> !player(minecraft).isPassenger());
        context.waitTicks(5);
        beside(server);
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth()) == 20, "A low ceiling shouldn't hurt the rider");
        server.runCommand("setblock " + head.getX() + " " + head.getY() + " " + head.getZ() + " air");

        stand(context, server);
        climb(context, server);
        server.runOnServer(minecraft -> frame(mate(minecraft), WornArmor.Phase.STEPPING_OUT));
        waitFor(context, server, 5, "The opening frame should set its rider down", minecraft -> !player(minecraft).isPassenger());
        server.runOnServer(minecraft -> frame(mate(minecraft), WornArmor.Phase.WORN));

        stand(context, server);
        climb(context, server);
        server.runOnServer(minecraft -> expect(Covenants.get(minecraft).change(book -> book.eject(player(minecraft).getUUID(), MATE.id())).done(),
                "The mate could not be sent away"));
        waitFor(context, server, 5, "Parting from the covenant should set the rider down", minecraft -> !player(minecraft).isPassenger());
        join(server);
    }

    /** Has the player and the stand-in share a covenant. */
    private static void join(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, MATE.id())).done() && covenants.change(book -> book.accept(MATE.id(), self)).done(),
                    "The two should share a covenant");
        });
    }

    private static void beside(TestServerContext server)
    {
        var off = server.computeOnServer(minecraft -> player(minecraft).position().subtract(mate(minecraft).position()));
        expect(Math.abs(off.y) < 0.1 && off.horizontalDistance() > 0.7 && off.horizontalDistance() < 1.5, "Expected to be set down beside the wearer, " + off + " off");
    }

    private static void ownFrameRidesNothing(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> ArmorWear.stepIn(player(minecraft), charged(), player(minecraft).position()));
        context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
        stand(context, server);
        use(context);
        expect(!riding(server), "A wearer should ride nobody");
    }

    /** The player wears the frame and the stand-in, out of theirs, rides them. */
    private static void carriesMate(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            mate(minecraft).removeAttached(ArmorWear.WORN);
            mate(minecraft).getAttribute(Attributes.SCALE).setBaseValue(1);
            // Both looking the same way
            mate(minecraft).setYRot(0);
            mate(minecraft).setYHeadRot(0);
        });
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> mate(minecraft).startRiding(player(minecraft))), "The stand-in should climb on");
        context.waitTicks(10);
        expectClient(context, "The wearer's own client should be told who rides them", minecraft -> minecraft.player.getPassengers().size() == 1);
        context.takeScreenshot("shoulder-carrier-view");
        SideView.capture(context, new Vec3(-1.5, 2.6, 5), new Vec3(0, 1.8, 0), "shoulder-front");
        SideView.capture(context, new Vec3(5, 2.6, 0.5), new Vec3(0, 1.8, 0), "shoulder-left");
        SideView.capture(context, new Vec3(1, 3.2, -5), new Vec3(0, 1.8, 0), "shoulder-back");

        sharesFlightNotBlows(server);

        var before = server.computeOnServer(minecraft -> player(minecraft).position());
        context.getInput().holdKeyFor(options -> options.keyUp, 20);
        context.waitTicks(3);
        double walked = server.computeOnServer(minecraft -> player(minecraft).position().distanceTo(before));
        double off = context.computeOnClient(minecraft -> minecraft.player.getFirstPassenger().position().distanceTo(minecraft.player.position()));
        expect(walked > 2 && off < 2.5, "The wearer should walk with their rider, walked " + walked + ", rider " + off + " off");

        server.runOnServer(minecraft -> minecraft.overworld().removePlayerImmediately(mate(minecraft), Entity.RemovalReason.UNLOADED_WITH_PLAYER));
        context.waitTicks(5);
        expectClient(context, "A rider gone should leave the shoulder free", minecraft -> minecraft.player.getPassengers().isEmpty());
        expect(server.computeOnServer(minecraft -> !player(minecraft).isRemoved() && !player(minecraft).isVehicle()), "The wearer should stay as their rider leaves");
    }

    /** A wearer's own blows spare their rider, and one flying has their rider count as flying too. */
    private static void sharesFlightNotBlows(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var carrier = player(minecraft);
            var rider = mate(minecraft);
            rider.setGameMode(GameType.SURVIVAL);
            var level = minecraft.overworld();
            expect(!rider.hurtServer(level, level.damageSources().playerAttack(carrier), 1), "A wearer's blow shouldn't strike their rider");
            expect(rider.hurtServer(level, level.damageSources().generic(), 1), "Anything else should still strike the rider");
            expect(!FlightWatch.flies(rider), "A rider on a standing wearer shouldn't count as flying");
            boolean grounded = carrier.onGround();
            carrier.getAbilities().flying = true;
            carrier.setOnGround(false);
            boolean flies = FlightWatch.flies(rider);
            carrier.getAbilities().flying = false;
            carrier.setOnGround(grounded);
            expect(flies, "A rider on a flying wearer should count as flying");
        });
    }

    // The stand-in

    private static void addMate(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        // Fabric's fake player won't ride anything, so this is a plain one that only talks as deafly
        var mate = new ServerPlayer(minecraft, level, MATE, ClientInformation.createDefault());
        mate.connection = FakePlayer.get(level, MATE).connection;
        mate.snapTo(0.5, FLAT_FEET, 3.5, 180, 0);
        player(minecraft).connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(mate)));
        level.addNewPlayer(mate);
    }

    private static ServerPlayer mate(MinecraftServer minecraft)
    {
        return (ServerPlayer) minecraft.overworld().getPlayerByUUID(MATE.id());
    }

    /** Puts a frame on the stand-in, whose size the server only sets for players on its list. */
    private static void frame(ServerPlayer mate, WornArmor.Phase phase)
    {
        mate.setAttached(ArmorWear.WORN, new WornArmor(charged(), phase, mate.level().getGameTime()));
        mate.getAttribute(Attributes.SCALE).setBaseValue(ArmorBalance.SCALE);
    }

    private static ItemStack charged()
    {
        var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
        frame.set(RubrumContent.VOID_CHARGE, ArmorBalance.FRAME_CAPACITY);
        return frame;
    }

    // The player

    /** Both on their marks, the player looking at the stand-in, rested enough to climb. */
    private static void stand(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> mate(minecraft).setPos(0.5, FLAT_FEET, 3.5));
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 1.2 0 0");
        context.waitTicks(REST);
    }

    private static void use(ClientGameTestContext context)
    {
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(5);
    }

    private static void climb(ClientGameTestContext context, TestServerContext server)
    {
        use(context);
        expect(riding(server), "A use with an empty hand should climb onto the wearer's shoulder");
    }

    private static boolean riding(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getVehicle() == mate(minecraft));
    }
}
