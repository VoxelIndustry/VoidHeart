package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneGates;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.face.FaceInscribing;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Black blood graved over a laid rune: a bottle poured on a spent Tread rune is refused until its pourer has studied Blood Graving, then soaks into its
 * complex, lights it again and gives the bottle back, and a full complex takes no more. The rune then sets a zombie alight from its ink, its charge
 * untouched, and goes dark once the ink runs short. Takes pictures by day and night of the inked rune between a lit one and a spent one.
 */
public class BloodInkClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;
    private static final int G = FLAT_GROUND;
    private static final BlockPos INKED = new BlockPos(10, G, 0);
    private static final BlockPos SPENT = new BlockPos(12, G, 0);
    private static final BlockPos LIT   = new BlockPos(8, G, 0);
    private static final int BOTTLES = 3;
    private static final int FIRING_FADE_TICKS = 100;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runCommand("fill -4 " + G + " -6 30 " + G + " 10 stone");
                server.runOnServer(minecraft ->
                {
                    knowledge(minecraft).attune(3);
                    knowledge(minecraft).grant(RuneGates.GRAVEN_FACES);
                });
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                inking(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void inking(ClientGameTestContext context, TestServerContext server)
    {
        var rune = GearRuneClientTest.rune(RuneCarrier.FACE, Glyph.FIERY, Glyph.TOUCH, Glyph.TREAD);
        int id = grave(server, rune, INKED);
        int spent = grave(server, rune, SPENT);
        grave(server, rune, LIT);
        server.runOnServer(minecraft ->
        {
            for (int complex : new int[]{id, spent})
            {
                laid(minecraft).power(complex).set(Glyph.FIERY, 0);
                laid(minecraft).powerChanged(minecraft.overworld(), complex);
            }
            expect(laid(minecraft).dark().contains(id), "A spent rune should be dark");
        });
        tp(server, 10.5, Y, 3.5);

        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.BLACK_BLOOD, BOTTLES));
            player.getInventory().setSelectedSlot(0);
            useOn(player, INKED);
            expect(laid(minecraft).power(id).ink() == 0, "Blood should not take for someone who hasn't studied Blood Graving");
            expect(player.getMainHandItem().getCount() == BOTTLES, "A refused bottle should be kept");
        });
        context.waitTicks(2);
        expect(overlay(context).contains("will not take"), "It should say the blood won't take, got " + overlay(context));

        server.runCommand("execute as @a at @a run voidheart research grant voidheart:blood_graving");
        server.runCommand("tp @a " + aimedPose(10.5, Y, 3.5, 10.5, G + 0.9, 0.5));
        waitForClient(context, 20, "The player should hold the bottles, aiming at the inked rune's face", minecraft ->
                minecraft.player.getMainHandItem().is(VoidHeartItems.BLACK_BLOOD) && minecraft.hitResult instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(INKED) && hit.getDirection() == Direction.UP);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitFor(context, server, 20, "A bottle poured by hand should soak into the rune", minecraft -> laid(minecraft).power(id).ink() > 0);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(laid(minecraft).power(id).ink() == RuneBalance.BLOOD_INK, "A bottle should pour its ink in, holds " + laid(minecraft).power(id).ink());
            expect(player.getMainHandItem().getCount() == BOTTLES - 1, "The bottle poured should be spent");
            expect(player.getInventory().countItem(Items.GLASS_BOTTLE) == 1, "The empty bottle should come back");
            expect(!laid(minecraft).dark().contains(id), "An inked rune should light again");
            expect(laid(minecraft).inked().contains(id), "It should be told inked");

            useOn(player, INKED);
            expect(laid(minecraft).power(id).ink() == FacePower.inkCapacity(1), "A full complex should take no more");
            expect(player.getMainHandItem().getCount() == BOTTLES - 1, "A bottle a full complex refused should be kept");
        });
        context.waitTicks(2);
        expect(overlay(context).contains("no more"), "It should say the complex is full, got " + overlay(context));

        var zombie = zombie(server, 10.5, 0.5);
        waitFor(context, server, 20, "The inked rune should set the zombie stepping on it alight", minecraft -> living(minecraft, zombie).isOnFire());
        server.runOnServer(minecraft ->
        {
            var power = laid(minecraft).power(id);
            expect(power.ink() == RuneBalance.BLOOD_INK - RuneBalance.castCost(rune), "The answer should be paid from the ink, holds " + power.ink());
            expect(power.charge(Glyph.FIERY) == 0, "The charge should be untouched, holds " + power.charge(Glyph.FIERY));
            living(minecraft, zombie).discard();
        });

        context.waitTicks(FIRING_FADE_TICKS);
        server.runCommand("time set 6000");
        aimFrom(context, server, 10.5, Y + 2.2, 3.4, 10.5, G + 1, 0.5, 10);
        context.takeScreenshot("blood-ink-day");
        freezeTime(server, "midnight");
        aimFrom(context, server, 10.5, Y + 2.2, 3.4, 10.5, G + 1, 0.5, 10);
        context.takeScreenshot("blood-ink-night");

        tp(server, 10.5, Y, 0.5);
        server.runCommand("execute as @a at @a run voidheart rune complex ink " + (RuneBalance.castCost(rune) - 1));
        server.runOnServer(minecraft ->
        {
            expect(laid(minecraft).power(id).ink() == RuneBalance.castCost(rune) - 1, "The review command should set the ink");
            expect(laid(minecraft).dark().contains(id), "A rune whose ink ran short should go dark");
        });
        clearScene(server);
    }

    private static int grave(TestServerContext server, Rune rune, BlockPos block)
    {
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(), "gamemode creative " + player.getScoreboardName());
            var slate = new ItemStack(RuneContent.slate(rune.slate()));
            slate.set(VoidHeartDataComponents.RUNE, rune);
            var result = FaceInscribing.inscribe(player, slate, rune, block, Direction.UP);
            minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(), "gamemode survival " + player.getScoreboardName());
            expect(result == InteractionResult.SUCCESS, "The rune should be graved on " + block + ", got " + result);
            return laid(minecraft).complexes().getLast().id();
        });
    }

    private static UUID zombie(TestServerContext server, double x, double z)
    {
        return server.computeOnServer(minecraft ->
        {
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, x, Y, z);
            zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            zombie.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            zombie.setPersistenceRequired();
            return zombie.getUUID();
        });
    }

    private static LaidComplexes laid(MinecraftServer minecraft)
    {
        return LaidComplexes.get(minecraft.overworld());
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof LivingEntity living))
            throw new AssertionError("Expected a living entity " + id);
        return living;
    }
}
