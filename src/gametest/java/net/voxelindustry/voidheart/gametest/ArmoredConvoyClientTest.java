package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.blight.Blueprints;
import net.voxelindustry.voidheart.common.content.underway.convoy.ArmoredConvoy;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance;
import net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyHauntings;
import net.voxelindustry.voidheart.common.content.underway.convoy.HauntClock.Phase;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.ContravoidFields;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.ContravoidPylonTile;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonBalance;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonContent;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.PylonRise;
import net.voxelindustry.voidheart.common.energy.creative.CreativeEnergyContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.ConvoyHaunt;
import net.voxelindustry.voidheart.common.world.underway.ConvoyHaunts;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNetwork;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRuin;

import java.util.Locale;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Armored Convoy in a dry trunk tunnel: a survival player in it hears the close whistle, then darkness falls on them at the minute and the convoy
 * assembles down the tunnel, then hunts them at nine tenths of a sprint. Its bite takes 50 and no blow harms it. Once the player steps into the next hall
 * it keeps to its tunnel and comes apart; back in at once, the clock starts at half a minute. Meeting it taught the player the Contravoid Pylon: one
 * deployed on the grid sickens a zombie and walls the convoy out, its darkness held off, and a second rising round it breaks it apart. Folded, both
 * come back as items.
 */
public class ArmoredConvoyClientTest implements FabricClientGameTest
{
    private static final int SEARCH = 20;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SECOND = 20;
    private static final int HEALTH = 200;
    private static final double SPEED_SLACK = 0.1;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        var subtitles = context.computeOnClient(minecraft -> minecraft.options.showSubtitles().get());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                server.runCommand("difficulty normal");
                server.runCommand("gamerule advance_time false");
                context.runOnClient(minecraft ->
                {
                    minecraft.options.setCameraType(CameraType.FIRST_PERSON);
                    minecraft.options.showSubtitles().set(true);
                });
                hideGui(context, false);

                var haunt = server.computeOnServer(minecraft -> findHaunt(VoidDaedalus.level(minecraft).getSeed()));
                System.out.println("[ArmoredConvoy] haunt " + haunt.id() + ", " + haunt.length() + " blocks long");
                load(context, server, haunt);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                waitWritten(context, server, haunt);

                double[] start = haunt.point(4);
                double[] far = haunt.point(haunt.length() - 1);
                server.runCommand("gamemode survival @a");
                server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(start[0], haunt.feetY(), start[1], far[0], haunt.feetY() + 1.6, far[1]));
                server.runOnServer(minecraft ->
                {
                    player(minecraft).getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH);
                    heal(minecraft);
                });
                context.waitTicks(5);
                waitFor(context, server, 40, "The player never counted as inside the haunt", minecraft -> haunting(minecraft, haunt) != null);

                whistles(context, server, haunt);
                forms(context, server, haunt);
                hunts(context, server, haunt);
                unharmed(server, haunt);
                portrait(context, server, haunt);
                keepsToItsHaunt(context, server, haunt);
                leaves(context, server, haunt);
                pylonsHoldItOff(context, server, haunt);

                server.runCommand("effect clear @a");
                server.runOnServer(minecraft -> player(minecraft).getAttribute(Attributes.MAX_HEALTH).setBaseValue(20));
                server.runCommand("gamemode creative @a");
                server.runCommand("execute in voidheart:daedalus run forceload remove all");
            }
            finally
            {
                restoreClient(context, server, saved);
                context.runOnClient(minecraft -> minecraft.options.showSubtitles().set(subtitles));
            }
        }
    }

    /** At 54 seconds counted, the next second brings the close whistle, which the subtitles show. */
    private static void whistles(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        var heard = new java.util.concurrent.atomic.AtomicBoolean();
        net.minecraft.client.sounds.SoundEventListener listener = (sound, events, range) ->
        {
            if (sound.getIdentifier().equals(net.voxelindustry.voidheart.common.setup.VoidHeartSounds.ARMORED_CONVOY_WHISTLE.location()))
                heard.set(true);
        };
        context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
        server.runCommand("execute as @a run voidheart underway convoy clock 54");
        waitForClient(context, 2 * SECOND, "No whistle was heard", minecraft -> heard.get());
        context.waitTicks(5);
        context.takeScreenshot("armored-convoy-whistle");
        context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
    }

    /** At the minute darkness falls on the player, then the convoy assembles out of their reach down the tunnel. */
    private static void forms(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        waitFor(context, server, 8 * SECOND, "Darkness never fell on the player", minecraft -> player(minecraft).hasEffect(MobEffects.DARKNESS));
        waitFor(context, server, 4 * SECOND, "The convoy never began to assemble", minecraft -> convoy(minecraft) != null);
        server.runOnServer(minecraft ->
        {
            var convoy = convoy(minecraft);
            var player = player(minecraft);
            double apart = Math.abs(haunt.along(convoy.getX(), convoy.getZ()) - haunt.along(player.getX(), player.getZ()));
            expect(convoy.stage() == ArmoredConvoy.Stage.ASSEMBLING, "The convoy came in " + convoy.stage() + ", not assembling");
            expect(apart >= ConvoyBalance.FORM_LEAST, "The convoy formed only " + apart + " blocks from the player");
            expect(haunt.holds(convoy.getX(), convoy.getY(), convoy.getZ()), "The convoy formed outside its haunt");
            System.out.println("[ArmoredConvoy] forming " + String.format(Locale.ROOT, "%.1f", apart) + " blocks down the tunnel");
        });
        context.waitTicks(ConvoyBalance.ASSEMBLING / 2);
        context.takeScreenshot("armored-convoy-assembling");
    }

    /** It hunts at nine tenths of a sprint and its bite takes 50 from an unarmoured player. */
    private static void hunts(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        waitFor(context, server, ConvoyBalance.ASSEMBLING + SECOND, "The convoy never began to hunt", minecraft -> convoy(minecraft).stage() == ArmoredConvoy.Stage.HUNTING);
        context.waitTicks(5);
        double[] from = server.computeOnServer(minecraft -> new double[] { convoy(minecraft).getX(), convoy(minecraft).getZ() });
        int ticks = 10;
        context.waitTicks(ticks);
        double[] to = server.computeOnServer(minecraft -> new double[] { convoy(minecraft).getX(), convoy(minecraft).getZ() });
        double speed = Math.hypot(to[0] - from[0], to[1] - from[1]) / ticks;
        System.out.println("[ArmoredConvoy] runs " + String.format(Locale.ROOT, "%.3f", speed) + " blocks a tick, a sprint being " + ConvoyBalance.SPRINT_PER_TICK);
        expect(Math.abs(speed - ConvoyBalance.SPEED) <= ConvoyBalance.SPEED * SPEED_SLACK, "The convoy ran " + speed + " blocks a tick, not " + ConvoyBalance.SPEED);

        context.takeScreenshot("armored-convoy-coming");
        float before = server.computeOnServer(minecraft ->
        {
            heal(minecraft);
            System.out.println("[ArmoredConvoy] the player stands at " + player(minecraft).getHealth() + " of " + player(minecraft).getMaxHealth());
            return player(minecraft).getHealth();
        });
        waitFor(context, server, 10 * SECOND, "The convoy never bit the player", minecraft -> player(minecraft).getHealth() < before);
        server.runOnServer(minecraft ->
        {
            float taken = before - player(minecraft).getHealth();
            expect(Math.abs(taken - ConvoyBalance.BITE_DAMAGE) < 0.5 || Math.abs(taken - ConvoyBalance.BITE_DAMAGE - ConvoyBalance.CAR_DAMAGE) < 0.5,
                    "The bite took " + taken + ", not " + ConvoyBalance.BITE_DAMAGE);
            System.out.println("[ArmoredConvoy] the first blow took " + taken);
        });
        context.takeScreenshot("armored-convoy-bite");
    }

    /** The convoy held still and seen without its darkness, from above its flank, to show its body along the tunnel. */
    private static void portrait(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        server.runCommand("tick freeze");
        double[] look = server.computeOnServer(minecraft ->
        {
            var segment = convoy(minecraft).segments()[1];
            return new double[] { segment[0], segment[1] };
        });
        double along = haunt.along(look[0], look[1]);
        double[] eye = haunt.point(Math.max(0, along - 12));
        server.runCommand("gamemode spectator @a");
        server.runCommand("effect clear @a");
        server.runCommand("effect give @a minecraft:night_vision 30 0 true");
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(eye[0] + 3.5, haunt.feetY() + 4.5, eye[1] + 3.5, look[0], haunt.feetY() + 2, look[1]));
        context.waitTicks(10);
        hideGui(context, true);
        context.takeScreenshot("armored-convoy-portrait");
        hideGui(context, false);
        server.runCommand("effect clear @a");
        server.runCommand("gamemode survival @a");
        double[] back = haunt.point(4);
        server.runCommand("execute in voidheart:daedalus run tp @a " + String.format(Locale.ROOT, "%.3f %d %.3f", back[0], haunt.feetY(), back[1]));
        server.runCommand("tick unfreeze");
    }

    /** Nothing a player deals harms it. */
    private static void unharmed(TestServerContext server, ConvoyHaunt haunt)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var convoy = convoy(minecraft);
            var sources = level.damageSources();
            expect(!convoy.hurtServer(level, sources.playerAttack(player(minecraft)), 100), "A player's blow harmed the convoy");
            expect(!convoy.hurtServer(level, sources.magic(), 100), "Magic harmed the convoy");
            expect(!convoy.hurtServer(level, sources.onFire(), 100), "Fire harmed the convoy");
            expect(!convoy.hurtServer(level, sources.explosion(null, null), 100), "A blast harmed the convoy");
            expect(convoy.getHealth() == convoy.getMaxHealth() && convoy.getMaxHealth() == (float) ConvoyBalance.HEALTH,
                    "The convoy stands at " + convoy.getHealth() + " of " + convoy.getMaxHealth());
        });
    }

    /** A player stepping into the hall past the tunnel's end draws it toward the end, but never out of the tunnel. */
    private static void keepsToItsHaunt(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        server.runOnServer(GameTestKit::heal);
        double[] hall = haunt.point(-6);
        int[] step = haunt.heading(0);
        server.runCommand("execute in voidheart:daedalus run tp @a " + String.format(Locale.ROOT, "%.3f %d %.3f", hall[0] - step[0] * 6.0, haunt.feetY(), hall[1] - step[1] * 6.0));
        context.waitTicks(ConvoyBalance.LEAVE_GRACE - 10);
        server.runOnServer(minecraft ->
        {
            var convoy = convoy(minecraft);
            expect(convoy != null && convoy.stage() == ArmoredConvoy.Stage.HUNTING, "The convoy left before its grace was up");
            for (var segment : convoy.segments())
            {
                expect(haunt.holds(segment[0], haunt.feetY(), segment[1]), "A segment of the convoy stood at " + segment[0] + " " + segment[1] + ", outside its haunt");
            }
        });
    }

    /** The player is in the hall, not the tunnel: it comes apart and is gone; back in at once, the clock starts at half a minute. */
    private static void leaves(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        waitFor(context, server, ConvoyBalance.LEAVE_GRACE + ConvoyBalance.COMING_APART + SECOND, "The convoy never left its empty haunt",
                minecraft -> convoy(minecraft) == null);
        double[] start = haunt.point(4);
        server.runCommand("execute in voidheart:daedalus run tp @a " + String.format(Locale.ROOT, "%.3f %d %.3f", start[0], haunt.feetY(), start[1]));
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var haunting = haunting(minecraft, haunt);
            expect(haunting.clock().phase() == Phase.QUIET, "The haunt's clock stands " + haunting.clock().phase() + " after its convoy left");
            expect(haunting.clock().elapsed() >= ConvoyBalance.REENTRY_START, "Back in at once, the clock started at " + haunting.clock().elapsed() + " ticks");
        });
        server.runCommand("gamemode creative @a");
    }

    private static void pylonsHoldItOff(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        server.runOnServer(minecraft -> expect(knowledge(minecraft).knowsBlueprint(Blueprints.CONTRAVOID_PYLON), "Meeting the convoy never taught the Contravoid Pylon"));
        var guard = floorAt(haunt, 10);
        placePylon(server, guard, haunt);
        double[] start = haunt.point(4);
        double[] far = haunt.point(haunt.length() - 1);
        server.runCommand("gamemode survival @a");
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(start[0], haunt.feetY(), start[1], far[0], haunt.feetY() + 1.6, far[1]));
        waitFor(context, server, PylonBalance.DEPLOY + SECOND, "The pylon never deployed", minecraft -> pylon(minecraft, guard).rise().stage() == PylonRise.Stage.UP);
        server.runOnServer(minecraft -> expect(ContravoidFields.in(VoidDaedalus.level(minecraft)).stream().anyMatch(field -> field.radius() == PylonBalance.RADIUS),
                "The deployed pylon filed no full field"));

        var sick = guard.relative(sideOf(haunt), 2).above();
        server.runCommand(String.format(Locale.ROOT, "execute in voidheart:daedalus run summon minecraft:zombie %d %d %d {NoAI:1b,PersistenceRequired:1b}", sick.getX(), sick.getY(), sick.getZ()));
        context.waitTicks(PylonBalance.SICKNESS_EVERY + 5);
        server.runOnServer(minecraft ->
        {
            var zombies = VoidDaedalus.level(minecraft).getEntities(EntityTypes.ZOMBIE, new AABB(sick).inflate(3), zombie -> true);
            expect(!zombies.isEmpty() && zombies.getFirst().hasEffect(VoidHeartEffects.VOID_SICKNESS), "A zombie in the field never fell sick");
            zombies.forEach(zombie -> zombie.discard());
        });

        server.runCommand("execute as @a run voidheart underway convoy clock 59");
        waitFor(context, server, ConvoyBalance.DARKENING + ConvoyBalance.ASSEMBLING + 3 * SECOND, "The convoy never formed beside a field",
                minecraft -> convoy(minecraft) != null && convoy(minecraft).stage() == ArmoredConvoy.Stage.HUNTING);
        float before = server.computeOnServer(minecraft ->
        {
            heal(minecraft);
            return player(minecraft).getHealth();
        });
        context.waitTicks(8 * SECOND);
        server.runOnServer(minecraft ->
        {
            var convoy = convoy(minecraft);
            var player = player(minecraft);
            double gap = Math.hypot(convoy.getX() - (guard.getX() + 0.5), convoy.getZ() - (guard.getZ() + 0.5)) - PylonBalance.RADIUS;
            System.out.println("[ArmoredConvoy] walled " + String.format(Locale.ROOT, "%.2f", gap) + " blocks from the field's edge");
            expect(convoy.stage() == ArmoredConvoy.Stage.HUNTING, "The convoy stands " + convoy.stage() + " at a field's edge, not hunting");
            expect(gap >= ConvoyBalance.WALL_MARGIN - 1, "The convoy came " + gap + " blocks from the field's edge");
            expect(player.getHealth() >= before, "The convoy reached the player inside the field");
            expect(!player.hasEffect(MobEffects.DARKNESS), "Its darkness lay on the player inside the field");
        });
        context.takeScreenshot("armored-convoy-walled");

        var rising = server.computeOnServer(minecraft ->
        {
            var convoy = convoy(minecraft);
            return floorAt(haunt, haunt.along(convoy.getX(), convoy.getZ()) + 2);
        });
        placePylon(server, rising, haunt);
        waitFor(context, server, PylonBalance.DEPLOY, "The convoy never broke apart as a field rose round it",
                minecraft -> convoy(minecraft) == null || convoy(minecraft).stage() == ArmoredConvoy.Stage.COMING_APART);
        waitFor(context, server, ConvoyBalance.COMING_APART + SECOND, "The banished convoy never left", minecraft -> convoy(minecraft) == null);
        server.runOnServer(minecraft ->
        {
            var clock = haunting(minecraft, haunt).clock();
            expect(clock.phase() == Phase.QUIET && clock.elapsed() < SECOND, "Banished, the haunt's clock stood " + clock.phase() + " at " + clock.elapsed());
        });

        server.runOnServer(minecraft ->
        {
            foldByHand(minecraft, guard);
            foldByHand(minecraft, rising);
        });
        waitFor(context, server, PylonBalance.FOLD + SECOND, "The pylons never folded away", minecraft ->
                VoidDaedalus.level(minecraft).getBlockState(guard).isAir() && VoidDaedalus.level(minecraft).getBlockState(rising).isAir());
        server.runOnServer(minecraft ->
        {
            var items = VoidDaedalus.level(minecraft).getEntities(EntityTypes.ITEM, new AABB(guard).minmax(new AABB(rising)).inflate(2),
                    item -> item.getItem().is(PylonContent.CONTRAVOID_PYLON.asItem()));
            expect(items.size() == 2, "Folded, the pylons gave back " + items.size() + " items, not 2");
            items.forEach(item -> item.discard());
        });
        server.runCommand("gamemode creative @a");
    }

    /** A pylon on the tunnel's floor, a creative well beside it against the wall. */
    static void placePylon(TestServerContext server, BlockPos pos, ConvoyHaunt haunt)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            level.setBlockAndUpdate(pos.relative(sideOf(haunt), 4), CreativeEnergyContent.CREATIVE_VOID_WELL.defaultBlockState());
            level.setBlockAndUpdate(pos, PylonContent.CONTRAVOID_PYLON.defaultBlockState());
        });
    }

    /** Folds a pylon the way a player does, sneaking with an empty hand, through the server's handling of a click on it. */
    static void foldByHand(MinecraftServer minecraft, BlockPos pos)
    {
        var player = player(minecraft);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        useOn(player, pos);
        player.setShiftKeyDown(false);
    }

    static BlockPos floorAt(ConvoyHaunt haunt, double along)
    {
        double[] at = haunt.point(along);
        return BlockPos.containing(at[0], haunt.feetY(), at[1]);
    }

    static Direction sideOf(ConvoyHaunt haunt)
    {
        int[] step = haunt.heading(0);
        return step[0] != 0 ? Direction.SOUTH : Direction.EAST;
    }

    static ContravoidPylonTile pylon(MinecraftServer minecraft, BlockPos pos)
    {
        return (ContravoidPylonTile) VoidDaedalus.level(minecraft).getBlockEntity(pos);
    }

    static ConvoyHauntings.Haunting haunting(MinecraftServer minecraft, ConvoyHaunt haunt)
    {
        return ConvoyHauntings.running(VoidDaedalus.level(minecraft)).get(haunt.id());
    }

    static ArmoredConvoy convoy(MinecraftServer minecraft)
    {
        var level = VoidDaedalus.level(minecraft);
        var player = player(minecraft);
        var found = level.getEntities(VoidHeartEntities.ARMORED_CONVOY, new AABB(player.blockPosition()).inflate(256, 32, 256), convoy -> convoy.isAlive());
        return found.isEmpty() ? null : found.getFirst();
    }

    /** A dry trunk tunnel from hall to hall with neither gate nor cave-in, near the middle of the world. */
    static ConvoyHaunt findHaunt(long seed)
    {
        for (int radius = 0; radius < SEARCH; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    var pos = new DistrictPos(x, z);
                    var next = new DistrictPos(x + 1, z);
                    if (!UnderwayNetwork.isLineRow(seed, z) || UnderwayNetwork.regionRuin(seed, pos) != UnderwayRuin.DRY || UnderwayNetwork.regionRuin(seed, next) != UnderwayRuin.DRY)
                        continue;
                    var haunts = ConvoyHaunts.trunkAfter(seed, pos, true);
                    if (haunts.size() == 1)
                        return haunts.getFirst();
                }
            }
        }
        throw new AssertionError("No dry trunk tunnel within " + SEARCH + " districts");
    }

    static void load(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        double[] a = haunt.point(-20), b = haunt.point(haunt.length() + 20);
        int x0 = (int) Math.floor(Math.min(a[0], b[0])), x1 = (int) Math.ceil(Math.max(a[0], b[0]));
        int z0 = (int) Math.floor(Math.min(a[1], b[1])) - 8, z1 = (int) Math.ceil(Math.max(a[1], b[1])) + 8;
        server.runCommand("execute in voidheart:daedalus run forceload add " + x0 + " " + z0 + " " + x1 + " " + z1);
        double[] middle = haunt.point(haunt.length() / 2);
        server.runCommand("execute in voidheart:daedalus run tp @a " + String.format(Locale.ROOT, "%.3f %d %.3f", middle[0], haunt.feetY(), middle[1]));
    }

    static void waitWritten(ClientGameTestContext context, TestServerContext server, ConvoyHaunt haunt)
    {
        double[] middle = haunt.point(haunt.length() / 2);
        waitFor(context, server, CHUNK_TIMEOUT_TICKS, "The tunnel was never written", minecraft ->
        {
            var level = VoidDaedalus.level(minecraft);
            var pos = net.minecraft.core.BlockPos.containing(middle[0], haunt.feetY() + 2, middle[1]);
            return level.isLoaded(pos) && level.getBlockState(pos).isAir() && !level.getBlockState(pos.below(3)).isAir();
        });
    }
}
