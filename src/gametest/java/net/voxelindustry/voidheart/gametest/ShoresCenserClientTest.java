package net.voxelindustry.voidheart.gametest;

import eu.pb4.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.CenserRing;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.CenserRings;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRelics;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.ThurifersCenser;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Thurifer's Censer on real blocks, in the overworld: carried in the relic slot it hangs at the front of the hip; its carrier landing from a jump
 * sends a ring out along the ground that strikes, as its carrier's blow, and throws back the husk it passes, leaving a husk beyond its reach, a husk held
 * in the air and a cow be; landing from a fall sends one further and harder; a second landing too soon after the last sends none; and without the
 * censer a landing sends none. Takes pictures of it carried, from the front and the side, and of a jump's ring and a fall's ring running out.
 */
public class ShoresCenserClientTest implements FabricClientGameTest
{
    private static final int    SETTLE_TICKS = 20;
    private static final double X = 0.5, Z = 0.5;
    /** How far from the player the near husks stand, within a jump's ring, and the far one, beyond it but within a fall's. */
    private static final double NEAR = 2;
    private static final double FAR  = 5;
    /** How high over the floor the held husk floats, clear of the ring. */
    private static final double HELD = 1.2;
    /** How high the player falls from. */
    private static final double FALL = 6;
    /** Long enough for a landing's ring to run its course. */
    private static final int    RUNS = (int) Math.ceil(CenserRings.FARTHEST / CenserRings.SPEED) + SETTLE_TICKS;
    /** How far a struck husk must be thrown back to count. */
    private static final double THROWN = 0.3;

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
            server.runCommand("effect give @a minecraft:resistance 1000 4 true");
            server.runCommand("effect give @a minecraft:saturation 1000 0 true");
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                hideGui(context, true);

                // Carried, it hangs at the front of the hip
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 0 0");
                carry(server, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-censer-carried");
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 60 0");
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-censer-side");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                server.runCommand("tp @a " + X + " " + FLAT_FEET + " " + Z + " 0 30");

                // Landing from a jump, a ring runs out that strikes and throws back the near husk, and leaves the far husk, the held husk and the cow be
                int near = server.computeOnServer(minecraft -> standing(minecraft, EntityTypes.HUSK, X, Z + NEAR).getId());
                int far = server.computeOnServer(minecraft -> standing(minecraft, EntityTypes.HUSK, X, Z + FAR).getId());
                int held = server.computeOnServer(minecraft ->
                {
                    var husk = standing(minecraft, EntityTypes.HUSK, X - NEAR, Z);
                    husk.setNoGravity(true);
                    husk.setPos(husk.getX(), FLAT_FEET + HELD, husk.getZ());
                    return husk.getId();
                });
                int cow = server.computeOnServer(minecraft -> standing(minecraft, EntityTypes.COW, X + NEAR, Z).getId());
                context.waitTicks(SETTLE_TICKS);
                Set<Integer> rings = new HashSet<>();
                jump(context);
                waitFor(context, server, SETTLE_TICKS * 2, "Landing from a jump should send a ring", minecraft -> rings(minecraft, rings) > 0);
                context.waitTicks(3);
                context.takeScreenshot("shores-censer-jump");
                waitFor(context, server, RUNS, "The jump's ring should run its course", minecraft -> live(minecraft).isEmpty());
                server.runOnServer(minecraft ->
                {
                    var husk = (LivingEntity) minecraft.overworld().getEntity(near);
                    expect(husk.getHealth() < husk.getMaxHealth(), "The ring should strike the husk within its reach");
                    expect(husk.getLastHurtByMob() == player(minecraft), "The ring's blow should be its carrier's");
                    expect(Math.hypot(husk.getX() - X, husk.getZ() - Z) > NEAR + THROWN, "The ring should throw the husk back, it stands at "
                                                                                          + Math.hypot(husk.getX() - X, husk.getZ() - Z));
                    for (int spared : new int[] { far, held, cow })
                    {
                        var living = (LivingEntity) minecraft.overworld().getEntity(spared);
                        expect(living.getHealth() >= living.getMaxHealth(), "The jump's ring should leave the " + living.getType() + " at "
                                                                            + Math.hypot(living.getX() - X, living.getZ() - Z) + " be");
                    }
                });
                expect(rings.size() == 1, "One jump should send one ring, not " + rings.size());

                // Landing from a fall, a ring reaches the far husk and strikes harder
                float[] before = new float[1];
                server.runOnServer(minecraft -> before[0] = ((LivingEntity) minecraft.overworld().getEntity(far)).getHealth());
                server.runCommand("tp @a " + X + " " + (FLAT_FEET + FALL) + " " + Z + " 0 50");
                waitFor(context, server, SETTLE_TICKS * 3, "Landing from a fall should send a ring", minecraft -> rings(minecraft, rings) > 1);
                context.waitTicks(6);
                context.takeScreenshot("shores-censer-fall");
                waitFor(context, server, RUNS, "The fall's ring should run its course", minecraft -> live(minecraft).isEmpty());
                server.runOnServer(minecraft ->
                {
                    float lost = before[0] - ((LivingEntity) minecraft.overworld().getEntity(far)).getHealth();
                    expect(lost > CenserRings.FIRST_DAMAGE, "The fall's ring should reach the far husk and strike harder than a jump's, it struck " + lost);
                });

                // Two landings too close together send one ring
                int sent = rings.size();
                jump(context);
                waitFor(context, server, SETTLE_TICKS * 2, "Landing from a jump should send a ring", minecraft -> rings(minecraft, rings) > sent);
                waitFor(context, server, SETTLE_TICKS, "The player should stand again", minecraft -> player(minecraft).onGround());
                jump(context);
                context.waitTicks(SETTLE_TICKS);
                server.runOnServer(minecraft -> rings(minecraft, rings));
                expect(rings.size() == sent + 1, "A landing too soon after the last should send no ring, " + (rings.size() - sent) + " were sent");

                // Without the censer a landing sends none
                context.waitTicks(CenserRings.REST);
                carry(server, false);
                jump(context);
                context.waitTicks(SETTLE_TICKS);
                server.runOnServer(minecraft -> rings(minecraft, rings));
                expect(rings.size() == sent + 1, "A landing without the censer should send no ring");
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** The player jumps where they stand, on their own client, as a key press would. */
    private static void jump(ClientGameTestContext context)
    {
        context.runOnClient(minecraft ->
        {
            expect(minecraft.player.onGround(), "The player should stand to jump");
            minecraft.player.jumpFromGround();
        });
    }

    /** A creature standing where it is put, slowed so it walks nowhere but can be thrown back, and too hardy to die of a ring. */
    private static Mob standing(MinecraftServer minecraft, EntityType<? extends Mob> type, double x, double z)
    {
        var mob = spawn(minecraft, type, x, FLAT_FEET, z);
        mob.setPersistenceRequired();
        mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100000, 255, true, false));
        mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100000, 255, true, false));
        mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        mob.setHealth(100);
        return mob;
    }

    /** Notes every ring sent so far and returns how many there have been. */
    private static int rings(MinecraftServer minecraft, Set<Integer> rings)
    {
        live(minecraft).forEach(ring -> rings.add(ring.getId()));
        return rings.size();
    }

    private static List<CenserRing> live(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(CenserRing.class, new AABB(X - 20, FLAT_FEET - 4, Z - 20, X + 20, FLAT_FEET + 4, Z + 20),
                ring -> !ring.isRemoved());
    }

    /** Puts the censer in the player's relic slot, or takes it out. */
    private static void carry(TestServerContext server, boolean carried)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            expect(TrinketsApi.getAttachment(player).getInventory(PilgrimRelics.SLOT).getOrCreateSlotAccess(0)
                    .set(carried ? new ItemStack(VoidHeartItems.THURIFERS_CENSER) : ItemStack.EMPTY), "The relic slot should take the censer");
            expect(ThurifersCenser.carries(player) == carried, "The censer should be carried only from the relic slot");
        });
    }
}
