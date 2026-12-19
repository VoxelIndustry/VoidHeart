package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorItem;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;
import net.voxelindustry.voidheart.common.curse.CorruptionBalance;
import net.voxelindustry.voidheart.common.curse.VoidExposure;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;

import static net.voxelindustry.voidheart.common.content.armor.ArmorGridKind.CORE;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearArea;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearScene;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * A frame with three void intakes, worn standing still: in the overworld they slow its drain without stopping it, and on the Shores, the deepest void,
 * they breathe in more than standing costs, so its charge climbs. Run dry, it banks what it breathes until it can stir, then stands again.
 */
public class VoidIntakeClientTest implements FabricClientGameTest
{
    private static final Vec3 STAND   = new Vec3(0.5, FLAT_FEET, 0.5);
    private static final int  MEASURE = 200;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            clearArea(server, 0);
            clearScene(server);
            server.runCommand("tp @a " + STAND.x + " " + STAND.y + " " + STAND.z + " 0 0");
            context.waitTicks(10);

            stepIn(context, server);
            long half = server.computeOnServer(minecraft -> VoidArmorItem.stats(ArmorWear.worn(player(minecraft)).frame()).capacity() / 2);

            // In the overworld, out of the void's reach: slower than a bare frame standing, but still falling
            long lost = measure(context, server, half);
            long bare = MEASURE * ArmorBalance.STANDING_DRAIN;
            expect(lost > 0 && lost < bare, "Out of the void, three intakes should slow the drain without stopping it, lost " + lost + " of a bare " + bare);

            // On the Shores, the deepest void: the charge climbs while standing
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores tide low");
            server.runCommand("execute as @a run voidheart shores enter 2");
            waitFor(context, server, 200, "The wearer should reach the Shores",
                    minecraft -> VoidExposure.depthAt(player(minecraft)) == CorruptionBalance.SHORES);
            context.waitTicks(40);
            long gained = -measure(context, server, half);
            expect(gained > 0, "On the Shores, three intakes should outbreathe a standing frame, gained " + gained);

            // Run dry, the frame banks until it can stir, then stands again
            server.runOnServer(minecraft -> ArmorWear.setCharge(player(minecraft), 0));
            context.waitTicks(5);
            expect(server.computeOnServer(minecraft -> ArmorWear.limp(player(minecraft))), "An empty frame should go limp");
            waitFor(context, server, (int) (ArmorBalance.INTAKE_RESTART / 12) + 200, "A limp frame on the Shores should stir again",
                    minecraft -> !ArmorWear.limp(player(minecraft)));
            long stirred = server.computeOnServer(minecraft -> ArmorWear.charge(player(minecraft)));
            expect(stirred >= ArmorBalance.INTAKE_RESTART - MEASURE * ArmorBalance.STANDING_DRAIN,
                    "A frame should stir with what it banked, holds " + stirred);
        }
    }

    private static long measure(ClientGameTestContext context, TestServerContext server, long start)
    {
        server.runOnServer(minecraft -> ArmorWear.setCharge(player(minecraft), start));
        context.waitTicks(MEASURE);
        return start - server.computeOnServer(minecraft -> ArmorWear.charge(player(minecraft)));
    }

    private static ItemStack frame()
    {
        var grids = ArmorGrids.EMPTY;
        for (int x = 0; x < ArmorBalance.INTAKE_LIMIT; x++)
            grids = grids.with(CORE, new Placement(ArmorModule.VOID_INTAKE, x, 0, 0));
        var stats = grids.stats();
        expect(stats.intakes() == ArmorBalance.INTAKE_LIMIT, "The test frame should hold three intakes, holds " + stats);
        var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
        frame.set(VoidArmorContent.ARMOR_GRIDS, grids);
        frame.set(RubrumContent.VOID_CHARGE, stats.capacity());
        return frame;
    }

    private static void stepIn(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20 * 60 * 10, 4));
            ArmorWear.stepIn(player, frame(), STAND);
        });
        context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
        var phase = server.computeOnServer(minecraft -> ArmorWear.worn(player(minecraft)) == null ? null : ArmorWear.worn(player(minecraft)).phase());
        expect(phase == WornArmor.Phase.WORN, "Expected the frame worn, got " + phase);
    }
}
