package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.marionette.Marionette;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteBalance;
import net.voxelindustry.voidheart.common.content.marionette.MarionetteRig;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonBalance;
import net.voxelindustry.voidheart.common.world.dungeon.EliteAffix;

import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimCamera;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearArea;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearScene;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hideGui;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;

/**
 * Hangs one of each Marionette before a dark wall, cuts every string with a blow aimed at it alone, and sees each puppet collapse with its last.
 * Then sword sweeps at a Soldier's legs, cutting one string plain and every one with Sweeping Edge, and a blow to a Dancer's body, which only does a quarter of its damage.
 */
public class MarionetteClientTest implements FabricClientGameTest
{
    private static final int   X0     = 460;
    private static final float FACING = 180;
    private static final double SPACING = 6;
    // How far from a string the player stands to cut it, and how long a cut may take to register
    private static final double CUT_REACH = 2.5;
    private static final int    CUT_TICKS = 20;
    private static final double EYE       = 1.62;

    private record Cast(String name, EntityType<? extends Marionette> type, double lift)
    {
    }

    private record Aim(Vec3 eye, Vec3 point)
    {
    }

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        boolean hidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("difficulty normal");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            aimFrom(context, server, X0 + 0.5, FLAT_FEET + 1.5, -9.5, X0 + 0.5, FLAT_FEET + 2, 0.5, 20);
            world.getConnection().waitForChunksRender();
            clearScene(server);
            clearArea(server, X0);
            server.runCommand("fill " + (X0 - 14) + " " + FLAT_FEET + " 4 " + (X0 + 14) + " " + (FLAT_FEET + 9) + " 4 black_concrete");
            context.waitTicks(5);
            world.getConnection().waitForChunksRender();
            hideGui(context, true);

            var cast = new Cast[] {
                    new Cast("soldier", VoidHeartEntities.MARIONETTE_SOLDIER, 0),
                    new Cast("dancer", VoidHeartEntities.MARIONETTE_DANCER, 0),
                    new Cast("jester", VoidHeartEntities.MARIONETTE_JESTER, 1)
            };
            int[] ids = new int[cast.length];
            for (int i = 0; i < cast.length; i++)
            {
                var role = cast[i];
                double x = X0 + 0.5 + (i - 1) * SPACING;
                ids[i] = server.computeOnServer(minecraft -> hang(minecraft, role.type(), x, FLAT_FEET + role.lift(), 0.5));
            }
            waitFor(context, server, 40, "Every puppet should hold its strings", minecraft ->
            {
                for (int id : ids)
                {
                    var puppet = puppet(minecraft, id);
                    if (puppet == null || puppet.isDormant())
                        return false;
                }
                return true;
            });
            context.waitTicks(5);
            aimFrom(context, server, X0 + 0.5, FLAT_FEET + 1.5, -9.5, X0 + 0.5, FLAT_FEET + 2.5, 0.5, 10);
            context.takeScreenshot("marionette-lineup");

            for (int i = 0; i < cast.length; i++)
            {
                double x = X0 + 0.5 + (i - 1) * SPACING;
                aimFrom(context, server, x, FLAT_FEET + 1, -3, x, FLAT_FEET + 2.2, 0.5, 10);
                context.takeScreenshot("marionette-" + cast[i].name());
            }

            for (int i = 0; i < cast.length; i++)
                cutEveryString(context, server, cast[i], ids[i]);

            checkSweep(context, server);
            checkBodyBlow(server);
            checkEliteStrings(server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            hideGui(context, hidden);
        }
    }

    private static int hang(MinecraftServer minecraft, EntityType<? extends Marionette> type, double x, double y, double z)
    {
        var level = minecraft.overworld();
        var puppet = type.create(level, EntitySpawnReason.COMMAND);
        puppet.snapTo(x, y, z, FACING, 0);
        puppet.setYHeadRot(FACING);
        puppet.setYBodyRot(FACING);
        puppet.setNoAi(true);
        puppet.setPersistenceRequired();
        level.addFreshEntity(puppet);
        return puppet.getId();
    }

    private static Marionette puppet(MinecraftServer minecraft, int id)
    {
        return minecraft.overworld().getEntity(id) instanceof Marionette puppet ? puppet : null;
    }

    /**
     * Cuts each string in turn from the side it hangs on, aiming above the body so the blow can only find that one string.
     */
    private static void cutEveryString(ClientGameTestContext context, TestServerContext server, Cast role, int id)
    {
        int strings = server.computeOnServer(minecraft -> puppet(minecraft, id).kind().strings());
        for (int index = 0; index < strings; index++)
        {
            int string = index;
            var aim = server.computeOnServer(minecraft -> aimAt(puppet(minecraft, id), string));
            aimFrom(context, server, aim.eye().x, aim.eye().y - EYE, aim.eye().z, aim.point().x, aim.point().y, aim.point().z, 6);
            int expected = (1 << string + 1) - 1;
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            waitFor(context, server, CUT_TICKS, () -> String.format(Locale.ROOT, "A blow at the %s's string %d should cut it alone, cut mask %s",
                    role.name(), string, server.computeOnServer(minecraft ->
                    {
                        var puppet = puppet(minecraft, id);
                        return puppet == null ? "gone" : Integer.toBinaryString(puppet.cutMask());
                    })), minecraft ->
            {
                var puppet = puppet(minecraft, id);
                return puppet != null && puppet.cutMask() == expected;
            });

            if (string == 0)
            {
                // Seen from the front at once, while the cut end still whips up and the stub falls
                double x = server.computeOnServer(minecraft -> puppet(minecraft, id).getX());
                aimFrom(context, server, x, FLAT_FEET + 1, -3, x, FLAT_FEET + 2.2, 0.5, 1);
                context.takeScreenshot("marionette-" + role.name() + "-snap");
            }
            if (string < strings - 1)
            {
                boolean standing = server.computeOnServer(minecraft -> !puppet(minecraft, id).isDeadOrDying());
                expect(standing, "The " + role.name() + " should hang on while any string holds");
            }
            if (string == strings - 2)
            {
                double x = server.computeOnServer(minecraft -> puppet(minecraft, id).getX());
                aimFrom(context, server, x, FLAT_FEET + 1, -3, x, FLAT_FEET + 2, 0.5, 10);
                context.takeScreenshot("marionette-" + role.name() + "-sag");
            }
        }

        waitFor(context, server, 5, "The " + role.name() + " should collapse with its last string", minecraft ->
        {
            var puppet = puppet(minecraft, id);
            return puppet == null || puppet.isDeadOrDying();
        });
        // A frozen puppet never moves, so let it fall the way a live one would, and see that nothing holds it up
        server.runOnServer(minecraft ->
        {
            var puppet = puppet(minecraft, id);
            if (puppet != null)
                puppet.setNoAi(false);
        });
        waitFor(context, server, 15, "The " + role.name() + " should fall to the floor once collapsed", minecraft ->
        {
            var puppet = puppet(minecraft, id);
            return puppet == null || puppet.onGround();
        });
        double x = X0 + 0.5 + switch (role.name())
        {
            case "soldier" -> -SPACING;
            case "jester" -> SPACING;
            default -> 0;
        };
        aimFrom(context, server, x, FLAT_FEET + 1, -3, x, FLAT_FEET + 1, 0.5, 6);
        context.takeScreenshot("marionette-" + role.name() + "-collapse");
    }

    private static Aim aimAt(Marionette puppet, int index)
    {
        var line = puppet.stringLine(index);
        double rise = line.top().y - line.bottom().y;
        double above = puppet.getBoundingBox().maxY + 0.4 - line.bottom().y;
        double along = Math.clamp(rise > 0 ? above / rise : 0.5, 0.5, 0.85);
        var point = line.bottom().lerp(line.top(), along);

        var anchor = puppet.kind().anchors().get(index);
        var out = MarionetteRig.toWorld(anchor.right(), 0, anchor.forward(), puppet.getYRot(), MarionetteRig.Sag.NONE);
        out = new Vec3(out.x, 0, out.z);
        if (out.length() < 0.05)
            out = MarionetteRig.toWorld(0, 0, 1, puppet.getYRot(), MarionetteRig.Sag.NONE);
        out = new Vec3(out.x, 0, out.z).normalize();
        return new Aim(point.add(out.scale(CUT_REACH)), point);
    }

    /**
     * A full sword swing at a Soldier's legs, standing on the ground: a plain sword's sweep cuts one string and leaves it standing, and a sword whose
     * Sweeping Edge is past any chance of sparing a string cuts every string it crosses and fells it.
     */
    private static void checkSweep(ClientGameTestContext context, TestServerContext server)
    {
        int plain = sweepSoldier(context, server, 0);
        server.runOnServer(minecraft ->
        {
            var puppet = puppet(minecraft, plain);
            expect(puppet != null && !puppet.isDeadOrDying(), "A plain sweep should leave the Soldier standing on its other strings");
            expect(Integer.bitCount(puppet.cutMask()) == 1, "A plain sweep should cut one string, cut mask " + Integer.toBinaryString(puppet.cutMask()));
            puppet.discard();
        });

        // Past the last real level, so every other string's chance is certain
        int certain = (int) Math.ceil(1 / MarionetteBalance.SWEEP_EXTRA_CHANCE_PER_LEVEL);
        int edged = sweepSoldier(context, server, certain);
        waitFor(context, server, CUT_TICKS, () -> "A sweep with Sweeping Edge " + certain + " should cut every string it crosses, cut mask " + server.computeOnServer(minecraft ->
        {
            var puppet = puppet(minecraft, edged);
            return puppet == null ? "gone" : Integer.toBinaryString(puppet.cutMask());
        }), minecraft ->
        {
            var puppet = puppet(minecraft, edged);
            return puppet == null || puppet.isDeadOrDying();
        });
        server.runOnServer(minecraft -> player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
    }

    /** Hangs a Soldier, swings an iron sword with the given Sweeping Edge at its legs, waits for the first cut and returns its id. */
    private static int sweepSoldier(ClientGameTestContext context, TestServerContext server, int sweepingEdge)
    {
        double x = X0 + 0.5;
        int id = server.computeOnServer(minecraft -> hang(minecraft, VoidHeartEntities.MARIONETTE_SOLDIER, x, FLAT_FEET, 0.5));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            var sword = new ItemStack(Items.IRON_SWORD);
            if (sweepingEdge > 0)
                sword.enchant(minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SWEEPING_EDGE), sweepingEdge);
            player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        });
        aimCamera(server, x, FLAT_FEET, -1.5, x, FLAT_FEET + 0.4, 0.5);
        waitFor(context, server, 40, "The player should stand on the ground to sweep", minecraft -> player(minecraft).onGround());
        context.waitTicks(25);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, CUT_TICKS, "A sweep at a Soldier's legs should cut a string", minecraft ->
        {
            var puppet = puppet(minecraft, id);
            return puppet == null || puppet.cutMask() != 0;
        });
        context.waitTicks(2);
        return id;
    }

    /**
     * An elite's string frays at the first blow and is cut at the second, and a warded elite's ward turns its first blows aside from its strings.
     */
    private static void checkEliteStrings(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var hastened = puppet(minecraft, hang(minecraft, VoidHeartEntities.MARIONETTE_DANCER, X0 + 0.5, FLAT_FEET, 0.5));
            EliteMobs.make(hastened, EliteAffix.HASTENED);
            hastened.cutString(0, player);
            expect(!hastened.isCut(0), "An elite's string should only fray at the first blow");
            hastened.cutString(0, player);
            expect(hastened.isCut(0), "An elite's frayed string should be cut at the second blow");
            hastened.discard();

            var warded = puppet(minecraft, hang(minecraft, VoidHeartEntities.MARIONETTE_DANCER, X0 + 0.5, FLAT_FEET, 0.5));
            EliteMobs.make(warded, EliteAffix.WARDED);
            for (int blow = 0; blow < DungeonBalance.WARD_CHARGES + 1; blow++)
                warded.cutString(0, player);
            expect(!warded.isCut(0), "A ward should turn aside the first blows on a string, then let it fray");
            warded.cutString(0, player);
            expect(warded.isCut(0), "A spent ward should let a frayed string be cut");
            warded.discard();
        });
    }

    private static void checkBodyBlow(TestServerContext server)
    {
        float[] health = server.computeOnServer(minecraft ->
        {
            int id = hang(minecraft, VoidHeartEntities.MARIONETTE_DANCER, X0 + 0.5, FLAT_FEET, 0.5);
            var dancer = puppet(minecraft, id);
            float before = dancer.getHealth();
            dancer.hurtServer(minecraft.overworld(), dancer.damageSources().playerAttack(player(minecraft)), 8);
            return new float[] {before, dancer.getHealth()};
        });
        float expected = 8 * (float) MarionetteBalance.BODY_DAMAGE_SHARE;
        expect(Math.abs(health[0] - health[1] - expected) < 1e-3,
                "A blow to the body should do a quarter of its damage, " + health[0] + " fell to " + health[1]);
    }
}
