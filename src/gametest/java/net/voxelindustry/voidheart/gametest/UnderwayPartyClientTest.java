package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.underway.UnderwayParty;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.content.underway.security.MountedUnit;
import net.voxelindustry.voidheart.common.content.underway.security.SecurityMob;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayUnitSpawner;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayBalance;
import net.voxelindustry.voidheart.common.world.underway.UnderwayCanvas;
import net.voxelindustry.voidheart.common.world.underway.UnderwayFort;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayMaterial;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNode;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRuin;
import net.voxelindustry.voidheart.common.world.underway.UnderwaySection;
import net.voxelindustry.voidheart.common.world.underway.UnderwayUnit;
import net.voxelindustry.voidheart.common.world.underway.UnderwayUnitKind;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A section grows with the party walking it: the first in finds it as built, each newcomer calls a wave of its reserve, whose machines stand up at
 * their posts once nobody can see them, asleep in a dark section and woken by its alarm. A post something now fills sends nobody, a Fitter only
 * comes with wrecks to rebuild, the reserve runs out after three waves, and the section is only secured once its waves are wrecks too.
 */
public class UnderwayPartyClientTest implements FabricClientGameTest
{
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int STAND_UP_TICKS = 200;
    private static final int FEET = UnderwayLevels.ENTRY_FLOOR + 1;
    private static final int SEARCH = 12;
    private static final float KILL = 100_000;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            server.runCommand("difficulty normal");
            server.runCommand("gamemode creative @a");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            boolean hudWasHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);

            var fort = server.computeOnServer(minecraft -> findFort(VoidDaedalus.level(minecraft).getSeed()));
            var canvas = server.computeOnServer(minecraft -> paint(VoidDaedalus.level(minecraft).getSeed(), fort));
            var key = new UnderwaySecurity.Key(fort.pos().x(), fort.pos().z(), UnderwaySection.ENTRY);
            var frame = fort.frame();
            int footX = frame.x(fort.footAlong(), fort.footAcross());
            int footZ = frame.z(fort.footAlong(), fort.footAcross());
            int x0 = fort.pos().originX();
            int z0 = fort.pos().originZ();
            // Out of the fort and above it first, so the player only comes into the section once the units stand
            away(context, server, fort);
            server.runCommand("execute in voidheart:daedalus run forceload add " + x0 + " " + z0 + " " + (x0 + DistrictPos.SIZE - 1) + " " + (z0 + DistrictPos.SIZE - 1));
            world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
            server.runCommand("effect give @a minecraft:night_vision infinite 0 true");
            waitFor(context, server, CHUNK_TIMEOUT_TICKS, () -> "The fort's units were not all posted: " + server.computeOnServer(minecraft -> missing(minecraft, fort)),
                    minecraft -> missing(minecraft, fort).isEmpty());
            System.out.println("[UnderwayParty] fort " + fort.pos() + ", entry waves " + fort.wave(UnderwaySection.ENTRY, 0).size() + " " + fort.wave(UnderwaySection.ENTRY, 1).size()
                    + " " + fort.wave(UnderwaySection.ENTRY, 2).size() + " for " + fort.unitCount(UnderwaySection.ENTRY) + " units");

            // The first in finds the section as it was built
            aim(context, server, footX + 0.5, FEET, footZ + 0.5, footX + 4, FEET + 1, footZ + 0.5);
            waitFor(context, server, 60, "The player's coming in was not counted", minecraft -> !party(minecraft, key).arrivals().isEmpty());
            server.runOnServer(minecraft ->
            {
                var party = party(minecraft, key);
                expect(party.waves() == 0 && party.owed().isEmpty(), "The first in brought a wave: " + party);
            });

            // A newcomer, by the review command: a wave is owed, with no Fitter while nothing is wrecked
            server.runCommand("execute as @a run voidheart underway party newcomer");
            server.runOnServer(minecraft ->
            {
                var party = party(minecraft, key);
                var wave = fort.wave(UnderwaySection.ENTRY, 0);
                long machines = wave.stream().filter(index -> fort.unit(index).kind() != UnderwayUnitKind.FITTER).count();
                expect(party.waves() == 1 && party.owed().size() == machines, "A newcomer should owe the first wave's " + machines + " machines, the party is " + party);
                expect(party.owed().stream().noneMatch(index -> fort.unit(index).kind() == UnderwayUnitKind.FITTER), "A Fitter came with nothing to rebuild");
            });
            context.waitTicks(40);
            server.runOnServer(minecraft ->
            {
                var party = party(minecraft, key);
                for (int index : party.stood())
                    expect(!watchedFrom(minecraft, index, fort), "Wave unit " + index + " stood up in sight of the player");
            });

            // Out of sight of every post, they all stand up, asleep in a dark section
            away(context, server, fort);
            waitFor(context, server, STAND_UP_TICKS, () -> "The first wave did not stand up: " + server.computeOnServer(minecraft -> party(minecraft, key)),
                    minecraft -> party(minecraft, key).owed().isEmpty());
            server.runOnServer(minecraft ->
            {
                var party = party(minecraft, key);
                expect(party.stood().size() == fort.wave(UnderwaySection.ENTRY, 0).stream().filter(index -> fort.unit(index).kind() != UnderwayUnitKind.FITTER).count(),
                        "Not every machine of the first wave stood: " + party);
                for (int index : party.stood())
                {
                    var machine = waveMachine(minecraft, fort, index);
                    expect(machine != null, "No machine stands at the post of wave unit " + index);
                    expect(!machine.isAwake() && machine.isNoAi(), "A wave machine stands awake in a dark section");
                }
            });
            lookAtWave(context, server, fort, canvas, key);

            // A post something now fills sends nobody
            var blocked = server.computeOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                int index = fort.wave(UnderwaySection.ENTRY, 1).getFirst();
                var post = post(fort, index);
                level.setBlockAndUpdate(post, Blocks.STONE.defaultBlockState());
                expect(!UnderwaySecurity.of(level).arrive(level, key, UUID.randomUUID()).isEmpty(), "A second newcomer called no wave");
                return index;
            });
            waitFor(context, server, STAND_UP_TICKS, () -> "The second wave did not stand up: " + server.computeOnServer(minecraft -> party(minecraft, key)),
                    minecraft -> party(minecraft, key).owed().isEmpty());
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                expect(!party(minecraft, key).stood().contains(blocked), "A machine stood up in a post filled with stone");
                level.setBlockAndUpdate(post(fort, blocked), Blocks.AIR.defaultBlockState());

                // With a wreck in the section, the third wave brings its Fitter; a fourth newcomer finds the reserve spent
                var security = UnderwaySecurity.of(level);
                var planned = planned(level, fort, false);
                expect(!planned.isEmpty(), "No unit of the fort's own stands on the entry level");
                planned.getFirst().hurtServer(level, level.damageSources().genericKill(), KILL);
                var third = security.arrive(level, key, UUID.randomUUID());
                expect(third.stream().anyMatch(index -> fort.unit(index).kind() == UnderwayUnitKind.FITTER), "The third wave brought no Fitter to a section with a wreck: " + third);
                expect(security.arrive(level, key, UUID.randomUUID()).isEmpty(), "A fourth newcomer called a wave past the reserve");
                expect(party(minecraft, key).waves() == UnderwayBalance.WAVES, "The reserve is not spent: " + party(minecraft, key));
            });
            waitFor(context, server, STAND_UP_TICKS, () -> "The third wave did not stand up: " + server.computeOnServer(minecraft -> party(minecraft, key)),
                    minecraft -> party(minecraft, key).owed().isEmpty());

            // The alarm wakes the waves with the emergency circuit
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                UnderwaySecurity.of(level).raiseAlarm(level, key);
            });
            context.waitTicks(5);
            server.runOnServer(minecraft ->
            {
                for (int index : party(minecraft, key).stood())
                {
                    var machine = waveMachine(minecraft, fort, index);
                    // A Fitter may already have gone to its wreck
                    expect(machine == null || machine.isAwake(), "Wave unit " + index + " slept through the alarm");
                }
            });

            // Wrecking only what the fort was built with does not secure it while its waves stand
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                for (var unit : planned(level, fort, false))
                    unit.hurtServer(level, level.damageSources().genericKill(), KILL);
            });
            context.waitTicks(5);
            server.runOnServer(minecraft -> expect(!UnderwaySecurity.of(VoidDaedalus.level(minecraft)).isSecured(VoidDaedalus.level(minecraft), key),
                    "The section counts as secured with its waves standing"));
            server.runOnServer(minecraft ->
            {
                var level = VoidDaedalus.level(minecraft);
                for (var unit : planned(level, fort, true))
                    unit.hurtServer(level, level.damageSources().genericKill(), KILL);
                for (var unit : planned(level, fort, false))
                    unit.hurtServer(level, level.damageSources().genericKill(), KILL);
            });
            waitFor(context, server, 100, () -> "The section was not secured once its waves fell: " + server.computeOnServer(minecraft -> party(minecraft, key)),
                    minecraft -> UnderwaySecurity.of(VoidDaedalus.level(minecraft)).isSecured(VoidDaedalus.level(minecraft), key));

            server.runCommand("execute in voidheart:daedalus run forceload remove all");
            server.runCommand("effect clear @a");
            server.runCommand("gamemode creative @a");
            if (!hudWasHidden)
                context.getInput().pressKey(InputConstants.KEY_F1);
        }
    }

    /** Stands before a machine of the first wave at its post, for a look at it. */
    private static void lookAtWave(ClientGameTestContext context, TestServerContext server, UnderwayFort fort, UnderwayCanvas canvas, UnderwaySecurity.Key key)
    {
        var stood = server.computeOnServer(minecraft -> List.copyOf(party(minecraft, key).stood()));
        for (int index : stood)
        {
            var post = post(fort, index);
            for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } })
            {
                int x = post.getX() + step[0] * 3;
                int z = post.getZ() + step[1] * 3;
                if (!standable(canvas, x, post.getY(), z) || !standable(canvas, post.getX() + step[0] * 2, post.getY(), post.getZ() + step[1] * 2))
                    continue;
                aim(context, server, x + 0.5, post.getY(), z + 0.5, post.getX() + 0.5, post.getY() + 1, post.getZ() + 0.5);
                context.takeScreenshot(TestScreenshotOptions.of("underway-party-wave-at-post").withSize(1280, 720));
                away(context, server, fort);
                return;
            }
        }
        System.out.println("[UnderwayParty] no wave machine with room to stand before it");
    }

    /** @return the nearest dry station whose entry level holds a full reserve of waves */
    private static UnderwayFort findFort(long seed)
    {
        for (int radius = 0; radius <= SEARCH; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    var fort = UnderwayPlans.fort(seed, new DistrictPos(x, z));
                    if (fort.node() == UnderwayNode.STATION && fort.ruin() == UnderwayRuin.DRY && fort.waveCount(UnderwaySection.ENTRY) == UnderwayBalance.WAVES
                            && fort.wave(UnderwaySection.ENTRY, 1).size() > 1)
                        return fort;
                }
            }
        }
        throw new AssertionError("No dry station with a full reserve on its entry level within " + SEARCH + " districts");
    }

    /** Takes the player into the district above the fort, out of sight and reach of every post below. */
    private static void away(ClientGameTestContext context, TestServerContext server, UnderwayFort fort)
    {
        int x = fort.pos().originX() + DistrictPos.SIZE / 2;
        int z = fort.pos().originZ() + DistrictPos.SIZE / 2;
        server.runCommand("execute in voidheart:daedalus run tp @a " + x + " " + (UnderwayLevels.TOP_Y + 40) + " " + z);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(5);
    }

    private static UnderwayParty party(MinecraftServer minecraft, UnderwaySecurity.Key key)
    {
        return UnderwaySecurity.of(VoidDaedalus.level(minecraft)).party(key);
    }

    private static BlockPos post(UnderwayFort fort, int index)
    {
        var unit = fort.unit(index);
        return new BlockPos(fort.frame().x(unit.along(), unit.across()), unit.y(), fort.frame().z(unit.along(), unit.across()));
    }

    private static boolean watchedFrom(MinecraftServer minecraft, int index, UnderwayFort fort)
    {
        var level = VoidDaedalus.level(minecraft);
        return net.voxelindustry.voidheart.common.world.dungeon.DungeonReinforcements.isWatched(level, level.players(), post(fort, index));
    }

    private static SecurityMob waveMachine(MinecraftServer minecraft, UnderwayFort fort, int index)
    {
        var post = post(fort, index);
        return VoidDaedalus.level(minecraft).getEntitiesOfClass(SecurityMob.class, new AABB(post).inflate(0.5, 1, 0.5),
                mob -> mob.isAlive() && mob.link().isPosted() && mob.link().unit() == index).stream().findFirst().orElse(null);
    }

    /** @return the living units posted on the fort's entry level, of its waves or of the fort's own */
    private static List<net.minecraft.world.entity.Mob> planned(ServerLevel level, UnderwayFort fort, boolean waves)
    {
        int x = fort.pos().originX();
        int z = fort.pos().originZ();
        return level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(x, UnderwayLevels.MIN_Y, z, x + DistrictPos.SIZE, UnderwayLevels.TOP_Y, z + DistrictPos.SIZE), entity ->
        {
            var link = entity instanceof MountedUnit mounted ? mounted.link() : entity instanceof SecurityMob mob ? mob.link() : null;
            return link != null && entity.isAlive() && link.isPosted() && link.key().section() == UnderwaySection.ENTRY && fort.isWaveUnit(link.unit()) == waves;
        });
    }

    /** @return the units of the plan that no entity of the right kind stands for */
    private static List<UnderwayUnit> missing(MinecraftServer minecraft, UnderwayFort fort)
    {
        var level = VoidDaedalus.level(minecraft);
        var frame = fort.frame();
        return fort.units().stream().filter(unit ->
        {
            double x = frame.x(unit.along(), unit.across()) + 0.5;
            double z = frame.z(unit.along(), unit.across()) + 0.5;
            double y = unit.y() + UnderwayUnitSpawner.heightInBlock(unit);
            return level.getEntities(UnderwayUnitSpawner.type(unit.kind()), new AABB(x, y, z, x, y, z).inflate(0.4, 0.3, 0.4), Entity::isAlive).isEmpty();
        }).toList();
    }

    private static UnderwayCanvas paint(long seed, UnderwayFort fort)
    {
        var canvas = new UnderwayCanvas(DistrictPos.PITCH, DistrictPos.PITCH);
        canvas.reset(fort.pos().originX(), fort.pos().originZ());
        UnderwayPlans.paint(seed, canvas);
        return canvas;
    }

    private static boolean standable(UnderwayCanvas canvas, int x, int y, int z)
    {
        return canvas.get(x, y, z) == UnderwayMaterial.AIR && canvas.get(x, y + 1, z) == UnderwayMaterial.AIR && canvas.propAt(x, y, z) == null && canvas.propAt(x, y + 1, z) == null
                && !canvas.get(x, y - 1, z).isOpen();
    }

    private static void aim(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in voidheart:daedalus run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(5);
    }
}
