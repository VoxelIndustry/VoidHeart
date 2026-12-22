package net.voxelindustry.voidheart.gametest;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStrikes;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStudies;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * An Armed strain's heads in the world: one is refused before Thorns and Thistles, each temper's strike lands once on a husk beside its carpet and spends
 * its head, a villager is left be, a kill leaves no experience, a Hungry head devours a weak husk with its drops and stays ripe, a Nourishing one mends its
 * planter, a stalk shoots a far husk but not one behind a wall, a great plant hits harder, and players are foes only outside the planter's side with PvP on.
 */
public class GlebeArmedClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;

    private static final BlockPos THORNED    = new BlockPos(-60, CELL, 0);
    private static final BlockPos INERT      = new BlockPos(-52, CELL, 0);
    private static final BlockPos SNARING    = new BlockPos(-44, CELL, 0);
    private static final BlockPos SOPORIFIC  = new BlockPos(-36, CELL, 0);
    private static final BlockPos HUNGRY     = new BlockPos(-28, CELL, 0);
    private static final BlockPos NOURISHING = new BlockPos(-20, CELL, 0);
    private static final BlockPos KILLING    = new BlockPos(-12, CELL, 0);
    private static final BlockPos GREAT      = new BlockPos(-4, CELL, 0);
    private static final BlockPos STALK      = new BlockPos(-30, CELL, 32);
    private static final BlockPos STRANGERS  = new BlockPos(-32, CELL, 42);
    private static final BlockPos RAISED     = new BlockPos(-60, CELL, 40);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                server.runCommand("gamerule spawn_mobs false");
                tpFlying(server, -32, CELL + 12, 16);
                context.waitTicks(10);
                // One block of soil each among bricks, which hold no glebe, so every plant but the great one is a single head
                server.runCommand("fill -64 " + GROUND + " -4 0 " + GROUND + " 4 stone_bricks");
                server.runCommand("fill -46 " + GROUND + " 18 -14 " + GROUND + " 46 stone_bricks");
                for (var pos : List.of(THORNED, INERT, SNARING, SOPORIFIC, HUNGRY, NOURISHING, KILLING, STALK))
                    server.runCommand("setblock " + pos.getX() + " " + GROUND + " " + pos.getZ() + " grass_block");
                server.runCommand("fill -5 " + GROUND + " -1 -3 " + GROUND + " 1 grass_block");
                context.waitTicks(5);

                for (var research : List.of(GlebeStudies.ROGATION, GlebeStudies.HUNGRY_GROUND, GlebeStudies.LAMMAS, GlebeStudies.CLIMBING_THINGS))
                    server.runCommand("execute as @a run voidheart research grant " + research);
                context.waitTicks(5);
                plant(server, Allele.CARPET, Allele.THORNED, THORNED);
                expect(plantings(server) == 0, "an Armed strain took before Thorns and Thistles");
                server.runCommand("execute as @a run voidheart research grant " + GlebeStudies.THORNS_AND_THISTLES);
                context.waitTicks(5);

                plant(server, Allele.CARPET, Allele.THORNED, THORNED);
                plant(server, Allele.CARPET, Allele.INERT, INERT);
                plant(server, Allele.CARPET, Allele.SNARING, SNARING);
                plant(server, Allele.CARPET, Allele.SOPORIFIC, SOPORIFIC);
                plant(server, Allele.CARPET, Allele.HUNGRY, HUNGRY);
                plant(server, Allele.CARPET, Allele.NOURISHING, NOURISHING);
                plant(server, Allele.CARPET, Allele.THORNED, KILLING);
                plant(server, Allele.CARPET, Allele.THORNED, GREAT);
                plant(server, Allele.STALK, Allele.THORNED, STALK);
                expect(plantings(server) == 9, "only " + plantings(server) + " of nine strains took");
                server.runCommand("voidheart glebe grow 160");
                context.waitTicks(5);
                for (var pos : List.of(THORNED, INERT, SNARING, SOPORIFIC, HUNGRY, NOURISHING, KILLING))
                    expect(ripe(server, pos), "no head ripened at " + pos);
                expect(heads(server, GREAT) == 1 && heads(server, STALK) > 0, "the clump has " + heads(server, GREAT) + " heads and the stalk " + ages(server, STALK));

                // Nobody's foe stands beside a head unharmed, then a husk is struck once and the head is spent
                server.runCommand(summon("villager", THORNED.east(), "NoAI:1b"));
                context.waitTicks(25);
                expect(health(server, THORNED.east()) == 20 && ripe(server, THORNED), "the Thorned head struck a villager");
                server.runCommand("kill @e[type=villager]");
                server.runCommand(summon("husk", THORNED.east(), "NoAI:1b"));
                server.runCommand(summon("husk", INERT.east(), ""));
                server.runCommand("execute as @e[type=husk] run attribute @s minecraft:movement_speed base set 0");
                server.runCommand(summon("husk", SNARING.east(), "NoAI:1b"));
                server.runCommand(summon("husk", SOPORIFIC.east(), "NoAI:1b"));
                context.waitTicks(25);
                float left = health(server, THORNED.east());
                expect(left > 13 && left < 16, "the Thorned strike left the husk with " + left);
                expect(!ripe(server, THORNED), "the Thorned head is still ripe after striking");
                expect(server.computeOnServer(minecraft ->
                {
                    var husks = minecraft.overworld().getEntities(EntityTypes.HUSK, husk -> Math.abs(husk.getZ() - 0.5) < 3 && husk.getX() > INERT.getX() + 2 && husk.getX() < INERT.getX() + 7);
                    return husks.size() == 1 && husks.getFirst().getHealth() == 20;
                }), "the Inert strike didn't throw its husk back unharmed");
                expect(server.computeOnServer(minecraft -> at(minecraft, SNARING.east()).hasEffect(VoidHeartEffects.ROOTED)), "the Snaring strike didn't root");
                expect(server.computeOnServer(minecraft -> at(minecraft, SOPORIFIC.east()).hasEffect(MobEffects.WEAKNESS)
                        && at(minecraft, SOPORIFIC.east()).hasEffect(MobEffects.SLOWNESS)), "the Soporific strike didn't lull");

                // A kill gives its planter nothing, and a Hungry one eats the drops too and stays ripe
                String diamond = "equipment:{mainhand:{id:\"minecraft:diamond\",count:1}},drop_chances:{mainhand:2.0f}";
                server.runCommand(summon("husk", KILLING.east(), "NoAI:1b,Health:3f," + diamond));
                server.runCommand(summon("husk", HUNGRY.east(), "NoAI:1b,Health:4f," + diamond));
                context.waitTicks(40);
                expect(count(server, "husk", KILLING) == 0 && count(server, "husk", HUNGRY) == 0, "a weak husk outlived a strike");
                expect(count(server, "item", KILLING) > 0, "the Thorned kill left no drops");
                expect(count(server, "experience_orb", KILLING) == 0, "the Thorned kill left experience");
                expect(count(server, "item", HUNGRY) == 0, "the Hungry head left its foe's drops");
                expect(ripe(server, HUNGRY) && !ripe(server, KILLING), "the Hungry head was spent, or the Thorned one wasn't");

                // A great plant strikes harder, its head wherever in the clump it grew
                var before = server.computeOnServer(minecraft ->
                {
                    var glebe = GlebeState.get(minecraft.overworld()).glebe();
                    return BlockPos.of(glebe.heads(glebe.cell(GREAT.asLong()).planting())[0]).east(2);
                });
                server.runCommand(summon("husk", before, "NoAI:1b"));
                context.waitTicks(25);
                float great = health(server, before);
                expect(great > 3 && great < 9, "the great plant's strike left the husk with " + great);

                // A stalk shoots a husk ten blocks off, and never one behind a wall
                server.runCommand("fill -34 " + CELL + " 28 -34 " + (CELL + 9) + " 36 stone_bricks");
                server.runCommand(summon("husk", STALK.west(6), "NoAI:1b"));
                context.waitTicks(25);
                expect(health(server, STALK.west(6)) == 20 && heads(server, STALK) > 0, "the stalk struck through a wall");
                server.runCommand(summon("husk", STALK.east(10), "NoAI:1b"));
                context.waitTicks(25);
                expect(health(server, STALK.east(10)) < 16 && heads(server, STALK) == 0, "the stalk didn't shoot the husk in the open");

                // A Nourishing head mends its planter
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft -> player(minecraft).setHealth(8));
                tp(server, NOURISHING.getX() + 1.5, CELL, 0.5);
                context.waitTicks(15);
                expect(server.computeOnServer(minecraft -> player(minecraft).getHealth()) >= 12 && !ripe(server, NOURISHING), "the Nourishing head didn't mend its planter");

                // Players are foes outside the planter's side, unless the world forbids it
                expect(foe(server, true), "a stranger isn't a foe with PvP on");
                expect(server.computeOnServer(minecraft -> !GlebeStrikes.foe(minecraft.overworld(), player(minecraft).getUUID(), player(minecraft))), "the planter is their own foe");
                strangersStalk(context, server);
                server.runCommand("gamerule pvp false");
                expect(foe(server, false), "a stranger is a foe with PvP off");

                server.runCommand("gamemode creative @a");
                tp(server, RAISED.getX() + 0.5, CELL, RAISED.getZ() + 0.5);
                context.waitTicks(5);
                server.runCommand("execute as @a at @s run voidheart glebe armed carpet thorned");
                context.waitTicks(5);
                // Now and then its patch grows round a single head
                expect(heads(server, RAISED) > 0, "the review command raised no heads");
                hideGui(context, true);
                aimFrom(context, server, RAISED.getX() - 5.5, CELL + 5, RAISED.getZ() - 5.5, RAISED.getX() + 0.5, CELL, RAISED.getZ() + 0.5);
                server.runCommand(summon("husk", RAISED.east(2), "NoAI:1b"));
                context.waitTicks(11);
                context.takeScreenshot("glebe-armed-heads");
                hideGui(context, false);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** A stranger's lulling stalk shoots the player, who turns creative with one thorn on its way, then stays in survival for the next. */
    private static void strangersStalk(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, STRANGERS.getX() + 10.5, CELL, STRANGERS.getZ() + 0.5);
        server.runCommand("setblock " + STRANGERS.getX() + " " + GROUND + " " + STRANGERS.getZ() + " grass_block");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            GlebeState.get(level).plant(level, Genome.pure(Allele.STALK, Allele.SESSILE, Allele.LIGHT, Allele.ARMED, Allele.SOPORIFIC, Allele.YIELDS, Allele.FIXED),
                    STRANGERS, UUID.nameUUIDFromBytes("glebe-stranger".getBytes()));
        });
        shotAt(context, server, GameType.CREATIVE);
        context.waitTicks(10);
        expect(!lulled(server), "a thorn on its way landed on a player who had turned creative");
        server.runCommand("gamemode survival @a");
        shotAt(context, server, GameType.SURVIVAL);
        context.waitTicks(10);
        expect(lulled(server), "the stranger's stalk didn't lull the player in survival");
        server.runCommand("effect clear @a");
    }

    /** Ripens the stranger's stalk, waits for it to shoot and puts the player in a game mode before the thorn lands. */
    private static void shotAt(ClientGameTestContext context, TestServerContext server, GameType then)
    {
        server.runOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld());
            for (int step = 0; step < 200 && loaded(glebe) == 0; step++)
                glebe.grow(minecraft.overworld(), 1);
            if (loaded(glebe) == 0)
                throw new AssertionError("the stranger's stalk never ripened");
        });
        for (int tick = 0; tick < 60; tick++)
        {
            context.waitTicks(1);
            boolean shot = server.computeOnServer(minecraft ->
            {
                if (loaded(GlebeState.get(minecraft.overworld())) > 0)
                    return false;
                if (player(minecraft).hasEffect(MobEffects.WEAKNESS))
                    throw new AssertionError("the thorn landed before the game mode could change");
                player(minecraft).setGameMode(then);
                return true;
            });
            if (shot)
                return;
        }
        throw new AssertionError("the stranger's stalk never shot the player");
    }

    private static int loaded(GlebeState state)
    {
        return state.glebe().heads(state.glebe().cell(STRANGERS.asLong()).planting()).length;
    }

    private static boolean lulled(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).hasEffect(MobEffects.WEAKNESS));
    }

    private static void plant(TestServerContext server, Allele habit, Allele temper, BlockPos cell)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND,
                    ScionItem.of(Genome.pure(habit, Allele.SESSILE, Allele.LIGHT, Allele.ARMED, temper, Allele.YIELDS, Allele.FIXED)));
            useOn(player, cell.below());
        });
    }

    private static String summon(String type, BlockPos pos, String tag)
    {
        return "summon " + type + " " + (pos.getX() + 0.5) + " " + pos.getY() + " " + (pos.getZ() + 0.5) + " {" + tag + "}";
    }

    /** Whether a stranger in survival being the planter's foe is as expected. */
    private static boolean foe(TestServerContext server, boolean expected)
    {
        return server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var other = FakePlayer.get(level, new GameProfile(UUID.nameUUIDFromBytes("glebe-stranger".getBytes()), "stranger"));
            other.setGameMode(GameType.SURVIVAL);
            return GlebeStrikes.foe(level, player(minecraft).getUUID(), other) == expected;
        });
    }

    private static LivingEntity at(MinecraftServer minecraft, BlockPos pos)
    {
        var found = minecraft.overworld().getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(0.4), living -> !living.isSpectator());
        if (found.isEmpty())
            throw new AssertionError("nothing stands at " + pos);
        return found.getFirst();
    }

    private static float health(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> at(minecraft, pos).getHealth());
    }

    private static int count(TestServerContext server, String type, BlockPos pos)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntities((net.minecraft.world.entity.Entity) null, new AABB(pos).inflate(3),
                entity -> net.minecraft.world.entity.EntityType.getKey(entity.getType()).getPath().equals(type)).size());
    }

    private static boolean ripe(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft ->
        {
            var cell = GlebeState.get(minecraft.overworld()).glebe().cell(pos.asLong());
            return cell != null && cell.stage() == Glebe.Stage.RIPE;
        });
    }

    private static int heads(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            var cell = glebe.cell(pos.asLong());
            return cell == null ? 0 : glebe.heads(cell.planting()).length;
        });
    }

    /** The ages of a planting's cells, lowest first, for a failure to tell. */
    private static String ages(TestServerContext server, BlockPos pos)
    {
        return server.computeOnServer(minecraft ->
        {
            var glebe = GlebeState.get(minecraft.overworld()).glebe();
            var cell = glebe.cell(pos.asLong());
            return cell == null ? "gone" : java.util.Arrays.stream(glebe.planting(cell.planting()).cells())
                    .mapToObj(at -> BlockPos.of(at).toShortString() + ": " + glebe.cell(at).age()).toList().toString();
        });
    }

    private static int plantings(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> GlebeState.get(minecraft.overworld()).glebe().plantings().size());
    }
}
