package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.FrameBurden;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expectClient;
import static net.voxelindustry.voidheart.gametest.GameTestKit.first;
import static net.voxelindustry.voidheart.gametest.GameTestKit.overlay;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.rightClick;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * In a Void Armor a click on a horse seats its wearer a moment, with a crunch and a neigh, then throws them, both unhurt. A pig does the same, and a boat
 * crunches without a voice. A Medium abomination refuses the frame and says why, and a Large one carries it, walks under it and still does after a relog.
 */
public class VoidArmorMountClientTest implements FabricClientGameTest
{
    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();
    /** Ticks before somebody thrown or set down may ride again, and a few more. */
    private static final int REST = 65;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        SoundEventListener listener = (sound, events, range) -> HEARD.add(sound.getIdentifier());
        context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
        try
        {
            TestWorldSave save;
            try (var world = context.worldBuilder().create())
            {
                save = world.getWorldSave();
                var server = world.getServer();
                world.getConnection().waitForChunksRender();
                server.runCommand("time set noon");
                server.runCommand("gamerule advance_time false");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
                server.runOnServer(minecraft ->
                {
                    var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
                    frame.set(RubrumContent.VOID_CHARGE, ArmorBalance.FRAME_CAPACITY);
                    ArmorWear.stepIn(player(minecraft), frame, player(minecraft).position());
                });
                context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);

                throwsItsRider(context, server, EntityTypes.HORSE, "horse", "{Tame:1b,NoAI:1b,Variant:0,equipment:{saddle:{id:\"minecraft:saddle\"}}}",
                        SoundEvents.HORSE_AMBIENT.location());
                throwsItsRider(context, server, EntityTypes.PIG, "pig", "{NoAI:1b,equipment:{saddle:{id:\"minecraft:saddle\"}}}", null);
                throwsItsRider(context, server, EntityTypes.OAK_BOAT, "oak_boat", "{}", null);
                mediumRefuses(context, server);
                largeCarries(context, server);
            }
            try (var world = save.open())
            {
                world.getConnection().waitForChunksRender();
                var server = world.getServer();
                context.waitTicks(FrameBurden.HOLDS_TICKS * 3);
                expect(server.computeOnServer(minecraft -> player(minecraft).getVehicle() instanceof Abomination), "The wearer should still be in the saddle after a relog");
                expectClient(context, "Their client should have them there too", minecraft -> minecraft.player.getVehicle() instanceof Abomination);
            }
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
        }
    }

    private static void throwsItsRider(ClientGameTestContext context, TestServerContext server, EntityType<? extends Entity> type, String name, String data,
                                       Identifier voice)
    {
        stand(context, server);
        server.runCommand("summon minecraft:" + name + " 0.5 " + FLAT_FEET + " 3.5 " + data);
        context.waitTicks(5);
        // Put back in the saddle as at a login, it must not be refused, or the game deletes the mount
        expect(server.computeOnServer(minecraft -> FrameBurden.mayMount(first(minecraft, type), true, false)), "A login should put the wearer back on the " + name);
        HEARD.clear();
        float whole = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        aim(context, server, minecraft -> first(minecraft, type));
        context.getInput().pressKey(options -> options.keyUse);
        waitFor(context, server, 5, "A click should seat the wearer on the " + name + " for a moment", minecraft -> player(minecraft).getVehicle() == first(minecraft, type));
        waitForClient(context, 5, "Their client should see them on the " + name, minecraft -> minecraft.player.isPassenger());
        SideView.capture(context, new Vec3(-4, 1.5, 3), new Vec3(0, 0.5, 0), "void-armor-on-" + name);
        waitFor(context, server, FrameBurden.HOLDS_TICKS + 5, "The " + name + " should throw them", minecraft -> !player(minecraft).isPassenger());
        waitForClient(context, 5, "Their client should see them off the " + name, minecraft -> !minecraft.player.isPassenger());
        context.waitTicks(10);
        expect(HEARD.contains(VoidHeartSounds.FRAME_CRUNCH.location()), "The " + name + " should crunch, heard " + HEARD);
        if (voice != null)
            expect(HEARD.contains(voice), "The " + name + " should cry out, heard " + HEARD);
        else if (type == EntityTypes.PIG)
            expect(HEARD.stream().anyMatch(sound -> sound.getPath().startsWith("entity.pig") && sound.getPath().contains("ambient")), "The pig should squeal, heard " + HEARD);
        expect(server.computeOnServer(minecraft -> first(minecraft, type).isAlive() && player(minecraft).getHealth() == whole), "Neither should be hurt");
        server.runCommand("kill @e[type=minecraft:" + name + "]");
        server.runCommand("kill @e[type=minecraft:item]");
    }

    private static void mediumRefuses(ClientGameTestContext context, TestServerContext server)
    {
        place(context, server, FrameSize.MEDIUM);
        HEARD.clear();
        aim(context, server, minecraft -> body(minecraft, FrameSize.MEDIUM));
        rightClick(context);
        expect(!server.computeOnServer(minecraft -> player(minecraft).isPassenger()), "A Medium mount should refuse the frame");
        expect(overlay(context).equals("Only a Large mount bears a Void Armor"), "It should say why, said " + overlay(context));
        expect(!HEARD.contains(VoidHeartSounds.FRAME_CRUNCH.location()), "It shouldn't crunch");
        server.runOnServer(minecraft ->
        {
            expect(!player(minecraft).startRiding(body(minecraft, FrameSize.MEDIUM)), "It should refuse however it is asked");
            body(minecraft, FrameSize.MEDIUM).discard();
        });
    }

    private static void largeCarries(ClientGameTestContext context, TestServerContext server)
    {
        place(context, server, FrameSize.LARGE);
        HEARD.clear();
        aim(context, server, minecraft -> body(minecraft, FrameSize.LARGE));
        rightClick(context);
        expect(server.computeOnServer(minecraft -> player(minecraft).getVehicle() == body(minecraft, FrameSize.LARGE)), "A click should seat the wearer on a Large mount");
        context.waitTicks(FrameBurden.HOLDS_TICKS * 3);
        expect(server.computeOnServer(minecraft -> player(minecraft).isPassenger()), "A Large mount should keep the wearer in the saddle");
        expect(!HEARD.contains(VoidHeartSounds.FRAME_CRUNCH.location()), "A Large mount shouldn't crunch");
        context.takeScreenshot("void-armor-on-large-own-eyes");
        SideView.capture(context, new Vec3(-5, 1.5, 4), new Vec3(0, 0.2, 0), "void-armor-on-large-front");
        SideView.capture(context, new Vec3(6, 1, 0), new Vec3(0, 0.2, 0), "void-armor-on-large-side");

        var before = server.computeOnServer(minecraft -> player(minecraft).position());
        context.getInput().holdKeyFor(options -> options.keyUp, 30);
        context.waitTicks(3);
        double walked = server.computeOnServer(minecraft -> player(minecraft).position().distanceTo(before));
        expect(walked > 2, "It should walk where the wearer steers it, went " + walked);

        // Wings beating as they mount would go on drawing charge
        server.runOnServer(minecraft ->
        {
            player(minecraft).getAbilities().flying = true;
            player(minecraft).onUpdateAbilities();
        });
        context.waitTicks(3);
        expect(!server.computeOnServer(minecraft -> player(minecraft).getAbilities().flying), "The frame's wings should fold in the saddle");

        context.getInput().holdKeyFor(options -> options.keyShift, 3);
        waitFor(context, server, 20, "Sneaking should get them down", minecraft -> !player(minecraft).isPassenger());
        expect(server.computeOnServer(minecraft -> ArmorWear.wearing(player(minecraft))), "Getting down shouldn't open the frame");
        context.waitTicks(REST);
        expect(server.computeOnServer(minecraft -> player(minecraft).startRiding(body(minecraft, FrameSize.LARGE))), "They should get back on");
        context.waitTicks(5);
    }

    private static void stand(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        context.waitTicks(REST);
    }

    private static void place(ClientGameTestContext context, TestServerContext server, FrameSize size)
    {
        stand(context, server);
        server.runCommand("execute as @a at @a run voidheart abomination spawn " + size.getSerializedName() + " flesh saddle_back mount");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft, size);
            body.setStaying(true);
            body.teleportTo(0.5, FLAT_FEET, 3.8);
        });
        context.waitTicks(5);
    }

    private static Abomination body(MinecraftServer minecraft, FrameSize size)
    {
        return first(minecraft, Abomination.typeOf(size));
    }

    /** Has the wearer, whose eyes are higher than a player's, look at the middle of it. */
    private static void aim(ClientGameTestContext context, TestServerContext server, java.util.function.Function<MinecraftServer, Entity> at)
    {
        int id = server.computeOnServer(minecraft ->
        {
            var target = at.apply(minecraft);
            var player = player(minecraft);
            player.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
            return target.getId();
        });
        waitForClient(context, 20, "The wearer should aim at it", minecraft -> minecraft.hitResult instanceof EntityHitResult hit && hit.getEntity().getId() == id);
    }
}
