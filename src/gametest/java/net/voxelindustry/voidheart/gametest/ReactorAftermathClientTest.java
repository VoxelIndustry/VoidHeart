package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.server.level.ServerLevel;
import net.voxelindustry.voidheart.common.content.mausoleum.FuneraryFire;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.energy.reactor.StillAirClient;
import net.voxelindustry.voidheart.common.energy.reactor.ContravoidReactorContent;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorAftermaths;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorBalance;
import net.voxelindustry.voidheart.common.energy.reactor.ReactorScars;
import net.voxelindustry.voidheart.common.energy.reactor.ScarWaves;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The aftermaths of a failed reactor that need no look of their own. Suffering's first wave takes shape around the scar while the player stands too
 * far off to see it. Stillness's still air slows a cow to a quarter and lets only a quarter of random ticks through, and lets the cow go once it ends.
 * Allicium's dark spreads out of the wound until monsters spawn there at noon, and lifts once the scar is gone. Fiery's wildfire is thrown out of the
 * wound and burns green in the rain, never catching past its reach nor once it is over.
 */
public class ReactorAftermathClientTest implements FabricClientGameTest
{
    private static final int F = FLAT_FEET;

    private static final BlockPos SUFFERING_CORE = new BlockPos(0, F + 1, 0);
    private static final BlockPos STILL_CORE     = new BlockPos(0, F + 1, -40);
    private static final BlockPos DARK_CORE      = new BlockPos(60, F + 1, 0);
    private static final BlockPos FIRE_CORE      = new BlockPos(-60, F + 1, 0);
    /** A stack of planks beside the wound for the wildfire to burn, and a lone plank post far off where none should catch once it is over. */
    private static final BlockPos WOODPILE       = FIRE_CORE.offset(5, -1, -4);
    private static final BlockPos POST           = FIRE_CORE.offset(-8, -1, 8);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode creative @a");
            context.waitTicks(10);

            sufferingDisgorges(context, server);
            stillnessThickensTheAir(context, server);
            alliciumDarkens(context, server);
            fieryBurnsGreen(context, server);
        }
    }

    private static void sufferingDisgorges(ClientGameTestContext context, TestServerContext server)
    {
        // Far enough off that nothing near the scar is watched
        tp(server, 0.5, F, 80.5);
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(SUFFERING_CORE, ContravoidReactorContent.CONTRAVOID_REACTOR_CORE.defaultBlockState()));
        context.waitTicks(5);
        server.runCommand("voidheart energy reactor fail " + SUFFERING_CORE.getX() + " " + SUFFERING_CORE.getY() + " " + SUFFERING_CORE.getZ() + " 50 100 suffering");

        var size = server.computeOnServer(minecraft -> ScarWaves.size(List.copyOf(ReactorScars.get(minecraft.overworld()).all()).getFirst()));
        waitFor(context, server, 200, () -> "The first wave of " + size + " should take shape around the scar", minecraft -> nearScar(minecraft.overworld()) >= size);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var scar = List.copyOf(ReactorScars.get(level).all()).getFirst();
            expect(ReactorScars.get(level).wavesSent(scar) == 1, "One wave should be sent so far, sent " + ReactorScars.get(level).wavesSent(scar));
            var mobs = level.getEntitiesOfClass(Mob.class, around(SUFFERING_CORE, ReactorBalance.SCAR_WAVE_FAR + 2), Mob::isAlive);
            for (var mob : mobs)
                expect(Math.sqrt(mob.blockPosition().distSqr(SUFFERING_CORE)) <= ReactorBalance.SCAR_WAVE_FAR + 2,
                        "Every mob should take shape within reach of the scar, " + mob + " stands at " + mob.blockPosition().toShortString());
            expect(mobs.size() == size, "Only the first wave should have come, " + mobs.size() + " mobs stand there");
            mobs.forEach(Mob::discard);
            ReactorScars.get(level).clear(level);
        });
    }

    private static void stillnessThickensTheAir(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, 0.5, F, -10.5);
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(STILL_CORE, ContravoidReactorContent.CONTRAVOID_REACTOR_CORE.defaultBlockState()));
        context.waitTicks(5);
        server.runCommand("voidheart energy reactor fail " + STILL_CORE.getX() + " " + STILL_CORE.getY() + " " + STILL_CORE.getZ() + " 0 100 stillness");
        Mob cow = server.computeOnServer(minecraft -> (Mob) spawn(minecraft, EntityTypes.COW, STILL_CORE.getX() + 5.5, F, STILL_CORE.getZ() + 0.5));
        double base = server.computeOnServer(minecraft -> cow.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue());

        waitFor(context, server, 30, "The cow should be held in still air", minecraft -> ReactorAftermaths.isStill(cow));

        // Dust hangs in it, and smoke rising through it hangs too
        aimFrom(context, server, 0.5, F, -24.5, 0.5, F + 1.5, -32.5, 3);
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runCommand("particle minecraft:campfire_cosy_smoke 0.5 " + (F + 1) + " -30.5 0.1 0.1 0.1 0.01 6 force");
        context.waitTicks(40);
        int motes = context.computeOnClient(minecraft -> StillAirClient.motes());
        expect(motes > 50, "Dust should hang in the still air round the player, " + motes + " motes do");
        context.takeScreenshot("reactor-still-air-noon");
        freezeTime(server, "night");
        context.waitTicks(10);
        context.takeScreenshot("reactor-still-air-night");
        freezeTime(server, "noon");
        context.getInput().pressKey(InputConstants.KEY_F1);
        server.runOnServer(minecraft ->
        {
            var speed = cow.getAttributeValue(Attributes.MOVEMENT_SPEED);
            expect(Math.abs(speed - base * ReactorBalance.STILL_AIR_PACE) < 1e-6, "The cow should move at a quarter, " + speed + " of " + base);

            var level = minecraft.overworld();
            var random = RandomSource.create(7);
            int inside = 0;
            int outside = 0;
            for (int i = 0; i < 4_000; i++)
            {
                if (ReactorAftermaths.allowsRandomTick(level, STILL_CORE.offset(3, -2, 3), random))
                    inside++;
                if (ReactorAftermaths.allowsRandomTick(level, STILL_CORE.offset(60, 0, 0), random))
                    outside++;
            }
            expect(inside > 800 && inside < 1_200, "A quarter of random ticks should go ahead in still air, " + inside + " of 4000 did");
            expect(outside == 4_000, "Every random tick should go ahead outside it, " + outside + " of 4000 did");
            ReactorScars.get(level).clear(level);
        });
        waitFor(context, server, 30, "The cow should be let go once the still air is gone", minecraft -> !ReactorAftermaths.isStill(cow));
        waitForClient(context, 100, "The dust should drift down and fade once the still air is gone", minecraft -> StillAirClient.motes() == 0);
        server.runOnServer(minecraft -> expect(Math.abs(cow.getAttributeValue(Attributes.MOVEMENT_SPEED) - base) < 1e-6, "The cow should move at its own pace again"));
    }

    private static void alliciumDarkens(ClientGameTestContext context, TestServerContext server)
    {
        var spot = DARK_CORE.offset(4, -1, 0);
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(DARK_CORE, ContravoidReactorContent.CONTRAVOID_REACTOR_CORE.defaultBlockState()));
        aimFrom(context, server, DARK_CORE.getX() + 20.5, F, 0.5, DARK_CORE.getX() + 0.5, F, 0.5);
        context.waitTicks(5);
        context.takeScreenshot("reactor-allicium-before");
        server.runOnServer(minecraft -> expect(!Monster.isDarkEnoughToSpawn(minecraft.overworld(), spot, RandomSource.create(1)),
                "Monsters shouldn't spawn in the open at noon before the failure"));
        server.runCommand("voidheart energy reactor fail " + DARK_CORE.getX() + " " + DARK_CORE.getY() + " " + DARK_CORE.getZ() + " 0 100 allicium");

        context.waitTicks(ReactorBalance.ALLICIUM_DARK_SPREAD / 2);
        context.takeScreenshot("reactor-allicium-spreading");
        context.waitTicks(ReactorBalance.ALLICIUM_DARK_SPREAD / 2 + 40);
        context.takeScreenshot("reactor-allicium-dark");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(level.getBrightness(LightLayer.SKY, spot) == 0, "The sky should be dark beside the wound, reads " + level.getBrightness(LightLayer.SKY, spot));
            for (int seed = 0; seed < 20; seed++)
                expect(Monster.isDarkEnoughToSpawn(level, spot, RandomSource.create(seed)), "Monsters should spawn in the dark at noon");
            var far = DARK_CORE.offset(40, -1, 0);
            expect(level.getBrightness(LightLayer.SKY, far) == 15, "The sky should be whole past its reach, reads " + level.getBrightness(LightLayer.SKY, far));
        });
        int clientSky = context.computeOnClient(minecraft -> minecraft.level.getBrightness(LightLayer.SKY, spot));
        expect(clientSky == 0, "The client should see the sky dark beside the wound too, reads " + clientSky);

        server.runOnServer(minecraft -> ReactorScars.get(minecraft.overworld()).clear(minecraft.overworld()));
        waitForClient(context, 40, "The client's sky should come back once the scar is gone", minecraft -> minecraft.level.getBrightness(LightLayer.SKY, spot) == 15);
        server.runOnServer(minecraft -> expect(minecraft.overworld().getBrightness(LightLayer.SKY, spot) == 15, "The sky should come back once the scar is gone"));
        context.waitTicks(5);
        context.takeScreenshot("reactor-allicium-lifted");
    }

    private static void fieryBurnsGreen(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            level.setBlockAndUpdate(FIRE_CORE, ContravoidReactorContent.CONTRAVOID_REACTOR_CORE.defaultBlockState());
            for (int dx = 0; dx < 7; dx++)
                for (int dz = 0; dz < 7; dz++)
                    for (int dy = 0; dy < 2; dy++)
                        level.setBlockAndUpdate(WOODPILE.offset(dx, dy, dz), Blocks.OAK_PLANKS.defaultBlockState());
        });
        aimFrom(context, server, FIRE_CORE.getX() + 8.5, F + 4, FIRE_CORE.getZ() + 12.5, WOODPILE.getX() + 3.5, F, WOODPILE.getZ() + 3.5);
        context.waitTicks(5);
        server.runCommand("voidheart energy reactor fail " + FIRE_CORE.getX() + " " + FIRE_CORE.getY() + " " + FIRE_CORE.getZ() + " 0 100 fiery");
        server.runOnServer(minecraft -> minecraft.overworld().setBlockAndUpdate(WOODPILE.offset(3, 2, 3), ContravoidReactorContent.WOUND_FIRE.defaultBlockState()));

        waitFor(context, server, 200, "The wound should throw out green fire", minecraft -> woundFires(minecraft.overworld(), FIRE_CORE, 34) > 4);
        context.takeScreenshot("reactor-fiery-wildfire");
        server.runCommand("weather rain");
        Mob cow = server.computeOnServer(minecraft -> (Mob) spawn(minecraft, EntityTypes.COW, WOODPILE.getX() + 3.5, WOODPILE.getY() + 2, WOODPILE.getZ() + 3.5));
        waitFor(context, server, 100, "A cow standing in it should burn green", minecraft -> !cow.isAlive() || FuneraryFire.burnsGreen(cow));
        context.waitTicks(100);
        context.takeScreenshot("reactor-fiery-rain");
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            expect(woundFires(level, FIRE_CORE, 34) > 0, "Rain shouldn't put the wildfire out");
            var outside = woundFires(level, FIRE_CORE, 80) - woundFires(level, FIRE_CORE, (int) ReactorBalance.AFTERMATH_RADIUS + 2);
            expect(outside == 0, "No wildfire should catch past the aftermath's reach, " + outside + " did");
            ReactorScars.get(level).clear(level);
            level.setBlockAndUpdate(POST.above(0), Blocks.STONE.defaultBlockState());
            for (int dy = 1; dy <= 3; dy++)
                level.setBlockAndUpdate(POST.above(dy), Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(POST.offset(1, 1, 0), ContravoidReactorContent.WOUND_FIRE.defaultBlockState());
        });
        server.runCommand("weather clear");

        // Over, it catches nothing new and burns out
        for (int i = 0; i < 20; i++)
        {
            context.waitTicks(10);
            server.runOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                for (int dy = 2; dy <= 4; dy++)
                    for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL)
                        expect(!level.getBlockState(POST.above(dy).relative(direction)).is(ContravoidReactorContent.WOUND_FIRE)
                               && !level.getBlockState(POST.above(4)).is(ContravoidReactorContent.WOUND_FIRE),
                                "Once the aftermath is over the wildfire shouldn't catch anything new");
            });
        }
    }

    private static int woundFires(ServerLevel level, BlockPos centre, int reach)
    {
        int count = 0;
        var cursor = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++)
            for (int dz = -reach; dz <= reach; dz++)
                for (int dy = -3; dy <= 6; dy++)
                    if (level.getBlockState(cursor.set(centre.getX() + dx, centre.getY() + dy, centre.getZ() + dz)).is(ContravoidReactorContent.WOUND_FIRE))
                        count++;
        return count;
    }

    private static int nearScar(ServerLevel level)
    {
        return level.getEntitiesOfClass(Mob.class, around(SUFFERING_CORE, ReactorBalance.SCAR_WAVE_FAR + 2), Mob::isAlive).size();
    }

    private static AABB around(BlockPos pos, int reach)
    {
        return new AABB(pos).inflate(reach);
    }
}
