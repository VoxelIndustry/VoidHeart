package net.voxelindustry.voidheart.gametest;

import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.shores.BlackBloodPoolBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRelics;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.WeepersVeil;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.lang.reflect.Method;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Weeper's Veil on real blocks, in the overworld: carried in the relic slot it shows over the face, bare and under a helmet; a husk's blows spill black
 * blood round its wearer and under the husk, which the blood withers and weakens and slows; its wearer wades through that blood and through a pool of the
 * Weeping unslowed, on the server and on their own client, while a player without the veil is slowed by the Weeping's pool but not by spilled blood; and
 * the spill dries within seconds. Takes pictures of the veil worn bare and helmed, and of the spilled blood round the wearer and the husk.
 */
public class ShoresVeilClientTest implements FabricClientGameTest
{
    private static final int    SETTLE_TICKS = 20;
    private static final int    SPILL_WAIT_TICKS = 400;
    private static final int    SICKEN_WAIT_TICKS = 200;
    private static final int    DRY_WAIT_TICKS = 1200;
    /** How far round the player the test looks for spilled blood. */
    private static final int    LOOK = 4;
    private static final double X = 0.5, Z = 0.5;
    /** Narrowed for the pictures of the veil worn, so the face fills more of them. */
    private static final int    CLOSE_FOV = 30;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("difficulty normal");
            world.getConnection().waitForChunksRender();
            clearScene(server);
            clearArea(server, 0);
            server.runCommand("gamemode survival @a");
            server.runCommand("effect give @a minecraft:regeneration 1000 4 true");
            server.runCommand("effect give @a minecraft:resistance 1000 1 true");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
            try
            {
                hideGui(context, true);

                // Worn, it hangs over the face, before a helmet too
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 0 0");
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    expect(TrinketsApi.getAttachment(player).getInventory(PilgrimRelics.SLOT).getOrCreateSlotAccess(0).set(new ItemStack(VoidHeartItems.WEEPERS_VEIL)),
                            "The veil should go in the relic slot");
                    expect(WeepersVeil.wearing(player), "The veil should be worn once in the relic slot");
                });
                context.runOnClient(minecraft ->
                {
                    minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                    minecraft.options.fov().set(CLOSE_FOV);
                });
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-veil-worn");
                server.runOnServer(minecraft -> player(minecraft).setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-veil-helmed");
                server.runOnServer(minecraft -> player(minecraft).setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY));
                context.runOnClient(minecraft -> minecraft.options.fov().set(fov));

                // The wearer wades through the Weeping's blood unslowed, on the server and on their own client
                var feet = new BlockPos((int) Math.floor(X), FLAT_FEET, (int) Math.floor(Z));
                server.runOnServer(minecraft -> lay(minecraft, feet, false));
                context.waitTicks(SETTLE_TICKS);
                server.runOnServer(minecraft -> expect(speedFactor(player(minecraft)) == 1, "The veil's wearer should wade through a Weeping pool unslowed, not at "
                        + speedFactor(player(minecraft))));
                expectClient(context, "The wearer's own client should not slow them in a Weeping pool either",
                        minecraft -> speedFactor(minecraft.player) == 1);

                // Without it, the Weeping's pool slows them, but blood the veil spilled doesn't
                server.runOnServer(minecraft ->
                {
                    var player = player(minecraft);
                    TrinketsApi.getAttachment(player).getInventory(PilgrimRelics.SLOT).getOrCreateSlotAccess(0).set(ItemStack.EMPTY);
                    expect(speedFactor(player) == ShoresContent.BLACK_BLOOD_SLOWING, "A Weeping pool should slow a player without the veil, not "
                            + speedFactor(player));
                    lay(minecraft, feet, true);
                    expect(speedFactor(player) == 1, "Spilled blood should let any player through unslowed, not " + speedFactor(player));
                    minecraft.overworld().removeBlock(feet, false);
                    expect(TrinketsApi.getAttachment(player).getInventory(PilgrimRelics.SLOT).getOrCreateSlotAccess(0).set(new ItemStack(VoidHeartItems.WEEPERS_VEIL)),
                            "The veil should go back on");
                });

                // Struck by a husk, the wearer spills blood round them and under it, which withers, weakens and slows it
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                server.runCommand("tp @a " + aimedPose(X, FLAT_FEET, Z, X + 2, FLAT_FEET + 1, Z + 2));
                int husk = server.computeOnServer(minecraft -> spawn(minecraft, EntityTypes.HUSK, X + 2, FLAT_FEET, Z + 2).getId());
                waitFor(context, server, SPILL_WAIT_TICKS, "A husk's blow should spill the wearer's blood round them", minecraft -> spilled(minecraft) > 0);
                waitFor(context, server, SICKEN_WAIT_TICKS, "The husk standing in spilled blood should be withered and weakened", minecraft ->
                {
                    var mob = (Husk) minecraft.overworld().getEntity(husk);
                    return mob != null && mob.hasEffect(MobEffects.WITHER) && mob.hasEffect(MobEffects.WEAKNESS);
                });
                server.runOnServer(minecraft ->
                {
                    var mob = minecraft.overworld().getEntity(husk);
                    if (minecraft.overworld().getBlockState(mob.blockPosition()).is(ShoresContent.BLACK_BLOOD_POOL))
                        expect(speedFactor(mob) < 1, "Spilled blood should slow the husk standing in it, not " + speedFactor(mob));
                });
                // Seen from over the wearer's shoulder, looking down on the blood round them and the husk
                server.runCommand("tp @a " + aimedPose(X, FLAT_FEET, Z, X + 1.5, FLAT_FEET - 1.5, Z + 1.5));
                context.waitTicks(4);
                context.takeScreenshot("shores-veil-spill");

                // The spill dries within seconds once nobody strikes the wearer
                server.runOnServer(minecraft -> minecraft.overworld().getEntity(husk).discard());
                waitFor(context, server, DRY_WAIT_TICKS, "Spilled blood should dry within seconds", minecraft -> spilled(minecraft) == 0);

                server.runCommand("gamemode creative @a");
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
                restoreClient(context, server, saved);
            }
        }
    }

    private static void lay(MinecraftServer minecraft, BlockPos at, boolean spilled)
    {
        var pool = (BlackBloodPoolBlock) ShoresContent.BLACK_BLOOD_POOL;
        var state = spilled ? pool.spilled(minecraft.overworld(), at) : pool.placed(minecraft.overworld(), at);
        expect(state != null, "A pool should lie on the grass at " + at);
        minecraft.overworld().setBlock(at, state, Block.UPDATE_ALL);
    }

    /** How many pools of spilled blood lie round the player. */
    private static int spilled(MinecraftServer minecraft)
    {
        var level = minecraft.overworld();
        var centre = player(minecraft).blockPosition();
        int count = 0;
        for (var pos : BlockPos.betweenClosed(centre.offset(-LOOK, -2, -LOOK), centre.offset(LOOK, 2, LOOK)))
        {
            var state = level.getBlockState(pos);
            if (state.is(ShoresContent.BLACK_BLOOD_POOL) && state.getValue(BlackBloodPoolBlock.SPILLED))
                count++;
        }
        return count;
    }

    /** What the blocks an entity stands in do to its speed, read as the game reads it when it moves. */
    private static float speedFactor(Entity entity)
    {
        try
        {
            Method method = findSpeedFactor(entity.getClass());
            method.setAccessible(true);
            return (float) method.invoke(entity);
        }
        catch (ReflectiveOperationException e)
        {
            throw new AssertionError("Could not read the block speed factor", e);
        }
    }

    private static Method findSpeedFactor(Class<?> type) throws NoSuchMethodException
    {
        for (var at = type; at != null; at = at.getSuperclass())
        {
            try
            {
                return at.getDeclaredMethod("getBlockSpeedFactor");
            }
            catch (NoSuchMethodException ignored)
            {
                // Declared further up
            }
        }
        throw new NoSuchMethodException("getBlockSpeedFactor");
    }
}
