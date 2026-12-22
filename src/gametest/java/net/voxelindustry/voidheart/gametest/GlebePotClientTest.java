package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebePot;
import net.voxelindustry.voidheart.common.content.glebe.GlebePotItem;
import net.voxelindustry.voidheart.common.content.glebe.GlebePots;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.PottedCutting;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A cutting's life in a pot: taken off a ripe head, set down by hand on bricks no glebe grows on, rooting, striking at its pace and twice as often fed, wilting
 * once spent, taken up by hand and filled again; a fourth wilting the oldest, one felled by what it struck dropping its pot spent, a Carrion one winning
 * strikes back from deaths, creepers on a wall and a ceiling, every habit striking from its pot, and one that lost what it stood on dropping with its strikes.
 */
public class GlebePotClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int FEET   = FLAT_FEET;

    private static final BlockPos GARDEN = new BlockPos(-30, FEET, 0);
    private static final BlockPos STAND  = new BlockPos(0, FEET, 0);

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
                server.runCommand("kill @e[type=!player]");
                server.runCommand("fill -12 " + GROUND + " -20 60 " + GROUND + " 20 stone_bricks");
                tpFlying(server, GARDEN.getX() + 0.5, FEET, 0.5);
                context.waitTicks(10);
                server.runCommand("execute as @a at @s run voidheart glebe armed carpet thorned");
                context.waitTicks(5);

                cutSetSpentAndFilledAgain(context, server);
                pace(context, server);
                oldestWilts(context, server);
                felled(context, server);
                carrion(context, server);
                habits(context, server);
                hung(context, server);
                saved(server);
                evictedUnloaded(context, server);
                unseated(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static Genome strain(Allele habit, Allele feed, Allele temper)
    {
        return Genome.pure(habit, Allele.RUNNER, feed, Allele.ARMED, temper, Allele.YIELDS, Allele.FIXED);
    }

    private static PottedCutting full(Allele habit, Allele feed, Allele temper)
    {
        return new PottedCutting(strain(habit, feed, temper), GlebeBalance.POT_STRIKES, false);
    }

    private static GlebePot set(MinecraftServer minecraft, BlockPos foot, Direction against, PottedCutting cutting)
    {
        return GlebePot.set(minecraft.overworld(), foot, against, cutting, player(minecraft).getUUID());
    }

    private static List<GlebePot> pots(MinecraftServer minecraft)
    {
        return new ArrayList<>(minecraft.overworld().getEntities(VoidHeartEntities.GLEBE_POT, GlebePot::isAlive));
    }

    private static GlebePot pot(MinecraftServer minecraft)
    {
        return first(minecraft, VoidHeartEntities.GLEBE_POT);
    }

    /** A creature that stands still and outlives many strikes, or one free to walk. */
    private static Mob foe(MinecraftServer minecraft, EntityType<? extends Mob> type, double x, double y, double z, boolean still)
    {
        var foe = type.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
        foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        foe.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        foe.setHealth(400);
        foe.setNoAi(still);
        foe.setPersistenceRequired();
        foe.snapTo(x, y, z, 90, 0);
        minecraft.overworld().addFreshEntity(foe);
        return foe;
    }

    private static void clear(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var pots = GlebePots.get(minecraft);
            var owner = player(minecraft).getUUID();
            pots.standing(owner).forEach(pot -> pots.gone(owner, pot));
        });
        server.runCommand("kill @e[type=!player]");
        server.runCommand("kill @e[type=item]");
        context.waitTicks(5);
    }

    private static @Nullable BlockPos ripeHead(MinecraftServer minecraft)
    {
        var glebe = GlebeState.get(minecraft.overworld()).glebe();
        return glebe.plantings().stream().flatMapToLong(planting -> java.util.Arrays.stream(glebe.heads(planting.id()))).mapToObj(BlockPos::of).findFirst().orElse(null);
    }

    private static PottedCutting held(MinecraftServer minecraft)
    {
        var stack = player(minecraft).getMainHandItem();
        expect(stack.is(GlebeContent.GLEBE_POT), "the player holds " + stack + ", no pot");
        return GlebePotItem.cutting(stack);
    }

    private static void cutHead(MinecraftServer minecraft, int expected)
    {
        var head = ripeHead(minecraft);
        expect(head != null, "no head is ripe to cut");
        useOn(player(minecraft), head);
        var cutting = held(minecraft);
        expect(cutting != null && cutting.strikes() == expected, "a pot used on a head holds " + cutting + ", not " + expected + " strikes");
        var cell = GlebeState.get(minecraft.overworld()).glebe().cell(head.asLong());
        expect(cell != null && cell.stage() == Glebe.Stage.GROWN, "the head a cutting was taken from stands " + (cell == null ? "dead" : cell.stage()));
    }

    /** By hand from end to end, clicking as a player does. */
    private static void cutSetSpentAndFilledAgain(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.GLEBE_POT));
            cutHead(minecraft, GlebeBalance.POT_STRIKES_PER_HEAD);
        });
        // Survival, so that setting it down takes it from the hand, and out of anything's sight
        server.runCommand("gamemode survival @a");
        server.runCommand("tp @a " + aimedPose(STAND.getX() - 1.5, FEET, 0.5, STAND.getX() + 0.5, FEET, 0.5));
        waitForClient(context, 40, "the crosshair to find the bricks", minecraft -> minecraft.hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(STAND.below()));
        rightClick(context);
        waitFor(context, server, 40, "the pot to stand where it was set", minecraft -> pots(minecraft).size() == 1);
        long set = server.computeOnServer(minecraft ->
        {
            var pot = pot(minecraft);
            expect(player(minecraft).getMainHandItem().isEmpty(), "the pot set down is still in hand");
            expect(pot.blockPosition().equals(STAND) && pot.against() == Direction.DOWN, "the pot stands at " + pot.blockPosition() + " against " + pot.against());
            expect(player(minecraft).getUUID().equals(pot.ownerId()), "the pot isn't its setter's");
            foe(minecraft, EntityTypes.HUSK, STAND.getX() + 1.6, FEET, 0.5, true);
            return minecraft.overworld().getGameTime() - pot.tickCount;
        });
        waitFor(context, server, 200, "the pot to strike", minecraft -> pot(minecraft).cutting().strikes() < GlebeBalance.POT_STRIKES_PER_HEAD);
        long struck = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime()) - set;
        expect(struck >= GlebeBalance.POT_ROOT_TICKS, "the pot struck " + struck + " ticks after it was set, before it had rooted");
        waitFor(context, server, 40, "its strike to land", minecraft -> first(minecraft, EntityTypes.HUSK).getHealth() < 400);
        context.takeScreenshot("glebe-pot-set");
        waitFor(context, server, 700, () -> "the pot to spend its strikes; " + server.computeOnServer(minecraft -> pot(minecraft).cutting().toString()), minecraft -> pot(minecraft).wilted());
        context.waitTicks(10);
        float health = server.computeOnServer(minecraft ->
        {
            expect(pot(minecraft).cutting().spent(), "a pot wilted with strikes left");
            expect(GlebePots.get(minecraft).standing(player(minecraft).getUUID()).isEmpty(), "a spent pot still counts among those standing");
            return first(minecraft, EntityTypes.HUSK).getHealth();
        });
        float left = 400 - GlebeBalance.POT_STRIKES_PER_HEAD * landed(server);
        expect(Math.abs(health - left) < 0.01, "the husk was left with " + health + " after four strikes, not " + left);
        context.takeScreenshot("glebe-pot-spent");
        context.waitTicks(130);
        expect(server.computeOnServer(minecraft -> first(minecraft, EntityTypes.HUSK).getHealth()) == health, "a spent pot struck");

        // Taken up with an empty hand
        server.runCommand("kill @e[type=husk]");
        context.waitTicks(25);
        server.runCommand("tp @a " + aimedPose(STAND.getX() - 1.5, FEET, 0.5, STAND.getX() + 0.5, FEET + 0.5, 0.5));
        waitForClient(context, 40, "the crosshair to find the pot", minecraft -> minecraft.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof GlebePot);
        rightClick(context);
        waitFor(context, server, 40, "the pot to be taken up", minecraft -> pots(minecraft).isEmpty());
        server.runOnServer(minecraft ->
        {
            expect(held(minecraft) != null && held(minecraft).spent(), "a spent pot was taken up as " + held(minecraft));
            // Spent, it can't be set again
            useOn(player(minecraft), STAND.below());
            expect(pots(minecraft).isEmpty(), "a spent pot was set down");
        });
        server.runCommand("gamemode creative @a");
        server.runCommand("voidheart glebe grow 60");
        tpFlying(server, GARDEN.getX() + 0.5, FEET, 0.5);
        context.waitTicks(5);
        server.runOnServer(minecraft -> cutHead(minecraft, GlebeBalance.POT_STRIKES_PER_HEAD));
        server.runCommand("voidheart glebe grow 60");
        server.runOnServer(minecraft -> cutHead(minecraft, GlebeBalance.POT_STRIKES_PER_HEAD * 2));
        clear(context, server);
    }

    /** What a carpet's thorned strike takes from a husk, whose hide is worth two points of armour. */
    private static float landed(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var husk = first(minecraft, EntityTypes.HUSK);
            return CombatRules.getDamageAfterAbsorb(husk, GlebeBalance.STRIKE_THORNED, minecraft.overworld().damageSources().generic(), husk.getArmorValue(),
                    (float) husk.getAttributeValue(Attributes.ARMOR_TOUGHNESS));
        });
    }

    /** Ticks between a pot's second strike and its third, on a foe that stands beside it. */
    private static long between(ClientGameTestContext context, TestServerContext server, BlockPos foot, Allele feed)
    {
        server.runOnServer(minecraft ->
        {
            set(minecraft, foot, Direction.DOWN, full(Allele.CARPET, feed, Allele.THORNED));
            foe(minecraft, EntityTypes.HUSK, foot.getX() + 1.6, FEET, foot.getZ() + 0.5, true);
        });
        waitFor(context, server, 400, "the " + feed + " pot to strike twice", minecraft -> pot(minecraft).cutting().strikes() == GlebeBalance.POT_STRIKES - 2);
        long second = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        waitFor(context, server, 200, "the " + feed + " pot to strike again", minecraft -> pot(minecraft).cutting().strikes() == GlebeBalance.POT_STRIKES - 3);
        long third = server.computeOnServer(minecraft -> minecraft.overworld().getGameTime());
        clear(context, server);
        return third - second;
    }

    private static void pace(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, STAND.getX() + 10.5, FEET + 4, -6);
        context.waitTicks(5);
        long unfed = between(context, server, STAND.east(8), Allele.WATER);
        long fed = between(context, server, STAND.east(8), Allele.LIGHT);
        System.out.println("glebe-pot strikes every " + unfed + " ticks unfed and " + fed + " fed");
        int slack = 3;
        expect(unfed >= GlebeBalance.POT_STRIKE_TICKS && unfed <= GlebeBalance.POT_STRIKE_TICKS + slack, "an unfed pot struck after " + unfed + " ticks");
        int quick = GlebeBalance.POT_STRIKE_TICKS / GlebeBalance.POT_FED_PACE;
        expect(fed >= quick && fed <= quick + slack, "a fed pot struck after " + fed + " ticks");
    }

    private static void oldestWilts(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var first = set(minecraft, STAND, Direction.DOWN, full(Allele.CARPET, Allele.LIGHT, Allele.THORNED));
            var others = new ArrayList<GlebePot>();
            for (int i = 1; i <= GlebeBalance.POTS_STANDING; i++)
            {
                expect(!first.wilted(), "the oldest pot wilted with only " + i + " standing");
                others.add(set(minecraft, STAND.east(i * 2), Direction.DOWN, full(Allele.CARPET, Allele.LIGHT, Allele.THORNED)));
            }
            expect(first.wilted() && first.displaced() && first.cutting().full(), "the oldest of four pots didn't wilt with its strikes kept");
            expect(others.stream().noneMatch(GlebePot::wilted), "one of the newest three wilted");
            foe(minecraft, EntityTypes.HUSK, STAND.getX() - 0.7, FEET, 0.5, true);
        });
        waitForClient(context, 40, "the player to be told", minecraft -> overlay(minecraft).equals(net.minecraft.network.chat.Component.translatable("voidheart.glebe_pot.oldest_wilts").getString()));
        context.waitTicks(GlebeBalance.POT_ROOT_TICKS + 40);
        expect(server.computeOnServer(minecraft -> first(minecraft, EntityTypes.HUSK).getHealth()) == 400, "a pot set aside struck");
        clear(context, server);
    }

    /** What a pot strikes turns on it with nobody else to fight, and fells it. */
    private static void felled(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var pot = set(minecraft, STAND, Direction.DOWN, full(Allele.CARPET, Allele.LIGHT, Allele.THORNED));
            var player = player(minecraft);
            pot.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player), 5);
            expect(pot.getHealth() == pot.getMaxHealth(), "its owner's blow hurt the pot");
            // Held still until it is struck, or it strolls out of a carpet's reach while the pot takes root
            foe(minecraft, EntityTypes.HUSK, STAND.getX() + 1.6, FEET, 0.5, true);
        });
        waitFor(context, server, 200, () -> "the husk to turn on the pot that struck it; " + server.computeOnServer(minecraft ->
                        first(minecraft, EntityTypes.HUSK).position() + " with " + first(minecraft, EntityTypes.HUSK).getHealth() + " health, " + pot(minecraft).cutting().strikes() + " strikes left"),
                minecraft -> first(minecraft, EntityTypes.HUSK).getTarget() instanceof GlebePot);
        server.runOnServer(minecraft -> ((Mob) first(minecraft, EntityTypes.HUSK)).setNoAi(false));
        waitFor(context, server, 600, () -> "the husk to fell the pot; " + server.computeOnServer(minecraft -> pots(minecraft).isEmpty() ? "gone" : pot(minecraft).getHealth()),
                minecraft -> pots(minecraft).isEmpty());
        waitFor(context, server, 20, "the felled pot to drop", minecraft -> !minecraft.overworld().getEntities(EntityTypes.ITEM, item -> item.getItem().is(GlebeContent.GLEBE_POT)).isEmpty());
        server.runOnServer(minecraft ->
        {
            var dropped = minecraft.overworld().getEntities(EntityTypes.ITEM, item -> item.getItem().is(GlebeContent.GLEBE_POT));
            var cutting = GlebePotItem.cutting(dropped.getFirst().getItem());
            expect(dropped.size() == 1 && cutting != null && cutting.spent(), "a felled pot dropped " + dropped.size() + " pots holding " + cutting);
            expect(GlebePots.get(minecraft).standing(player(minecraft).getUUID()).isEmpty(), "a felled pot still counts");
        });
        clear(context, server);
    }

    private static void carrion(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var pot = set(minecraft, STAND, Direction.DOWN, full(Allele.CARPET, Allele.CARRION, Allele.THORNED).emptied());
            expect(!pot.displaced(), "a pot set alone was set aside");
        });
        context.waitTicks(25);
        for (double x : new double[] { 5.5, GlebeBalance.CARRION_REACH + 4.5 })
        {
            server.runOnServer(minecraft -> foe(minecraft, EntityTypes.CHICKEN, STAND.getX() + x, FEET, 0.5, true));
            context.waitTicks(2);
            server.runCommand("kill @e[type=chicken]");
            context.waitTicks(2);
            int strikes = server.computeOnServer(minecraft -> pot(minecraft).cutting().strikes());
            expect(strikes == 1, "a Carrion pot holds " + strikes + " strikes after a death " + x + " blocks off");
        }
        expect(server.computeOnServer(minecraft -> !pot(minecraft).wilted()), "a Carrion pot with a strike won back is still wilted");
        clear(context, server);
    }

    /** Every habit strikes a foe from its pot; a root's thicket rises between them. */
    private static void habits(ClientGameTestContext context, TestServerContext server)
    {
        for (var habit : List.of(Allele.STALK, Allele.CANOPY, Allele.ROOT))
        {
            var foot = STAND.east(20);
            tpFlying(server, foot.getX() + 0.5, FEET + 4, -6);
            context.waitTicks(3);
            double off = switch (habit.kind())
            {
                case STALK -> 7;
                case ROOT -> 3;
                default -> 1.3;
            };
            server.runOnServer(minecraft ->
            {
                set(minecraft, foot, Direction.DOWN, full(habit, Allele.LIGHT, Allele.THORNED));
                foe(minecraft, EntityTypes.HUSK, foot.getX() + 0.5 + off, FEET, 0.5, true);
            });
            waitFor(context, server, 200, "the potted " + habit + " to strike", minecraft -> pot(minecraft).cutting().strikes() < GlebeBalance.POT_STRIKES);
            if (habit == Allele.ROOT)
            {
                waitFor(context, server, 20, "a thicket to rise beside the potted root", minecraft -> BlockPos.betweenClosedStream(foot.offset(-3, 0, -3), foot.offset(3, 2, 3))
                        .anyMatch(pos -> minecraft.overworld().getBlockState(pos).is(GlebeContent.GLEBE_THICKET)));
                server.runOnServer(minecraft ->
                {
                    expect(!minecraft.overworld().getBlockState(foot).is(GlebeContent.GLEBE_THICKET), "the thicket rose in its own pot");
                    first(minecraft, EntityTypes.HUSK).snapTo(foot.getX() + 1.5, FEET, 0.5);
                });
            }
            waitFor(context, server, 60, "the potted " + habit + "'s strike to land", minecraft -> first(minecraft, EntityTypes.HUSK).getHealth() < 400);
            clear(context, server);
            context.waitTicks(GlebeBalance.THICKET_TICKS / 20);
        }
    }

    /** Creepers against a wall and under a ceiling strike from there, and no other habit's pot can be hung. */
    private static void hung(ClientGameTestContext context, TestServerContext server)
    {
        var wall = STAND.east(30);
        server.runCommand("fill " + wall.getX() + " " + FEET + " 0 " + wall.getX() + " " + (FEET + 3) + " 0 stone_bricks");
        server.runCommand("setblock " + (wall.getX() + 8) + " " + (FEET + 3) + " 0 stone_bricks");
        tpFlying(server, wall.getX() + 3.5, FEET, -4);
        context.waitTicks(3);
        var side = wall.above().east();
        var under = new BlockPos(wall.getX() + 8, FEET + 2, 0);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, GlebePotItem.of(full(Allele.STALK, Allele.LIGHT, Allele.THORNED)));
            click(minecraft, side.west(), Direction.EAST);
            expect(pots(minecraft).isEmpty(), "a potted stalk was hung on a wall");
            player.setItemInHand(InteractionHand.MAIN_HAND, GlebePotItem.of(full(Allele.CREEPER, Allele.LIGHT, Allele.THORNED)));
            click(minecraft, side.west(), Direction.EAST);
            player.setItemInHand(InteractionHand.MAIN_HAND, GlebePotItem.of(full(Allele.CREEPER, Allele.LIGHT, Allele.THORNED)));
            click(minecraft, under.above(), Direction.DOWN);
            var pots = pots(minecraft);
            expect(pots.stream().anyMatch(pot -> pot.against() == Direction.WEST && pot.blockPosition().equals(side)), "no creeper hangs on the wall: " + where(pots));
            expect(pots.stream().anyMatch(pot -> pot.against() == Direction.UP && pot.blockPosition().equals(under)), "no creeper hangs from the ceiling: " + where(pots));
            foe(minecraft, EntityTypes.HUSK, side.getX() + 2.5, FEET, 0.5, true);
            foe(minecraft, EntityTypes.HUSK, under.getX() + 0.5, FEET, 1.5, true);
        });
        waitFor(context, server, 240, "both hung creepers to strike", minecraft -> pots(minecraft).stream().allMatch(pot -> pot.cutting().strikes() < GlebeBalance.POT_STRIKES));
        waitFor(context, server, 40, "both their strikes to land", minecraft -> minecraft.overworld().getEntities(EntityTypes.HUSK, husk -> husk.getHealth() < 400).size() == 2);
        clear(context, server);
    }

    private static String where(List<GlebePot> pots)
    {
        return pots.stream().map(pot -> pot.blockPosition().toShortString() + " against " + pot.against()).toList().toString();
    }

    private static void click(MinecraftServer minecraft, BlockPos pos, Direction face)
    {
        var player = player(minecraft);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false));
    }

    /** Written and read back, a pot keeps its cutting, its owner, the side it stands against and whether it was set aside. */
    private static void saved(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var cutting = new PottedCutting(strain(Allele.CREEPER, Allele.LIGHT, Allele.SNARING), 7, true);
            var pot = set(minecraft, STAND, Direction.WEST, cutting);
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, pot.registryAccess());
            pot.saveWithoutId(output);
            var read = VoidHeartEntities.GLEBE_POT.create(minecraft.overworld(), EntitySpawnReason.LOAD);
            read.load(TagValueInput.create(ProblemReporter.DISCARDING, pot.registryAccess(), output.buildResult()));
            expect(read.cutting().equals(cutting) && read.against() == Direction.WEST && player(minecraft).getUUID().equals(read.ownerId()) && !read.displaced(),
                    "a pot was read back holding " + read.cutting() + " against " + read.against() + " for " + read.ownerId());
            expect(read.plant().equals(pot.plant()) && read.getBoundingBox().equals(pot.getBoundingBox()), "a pot read back is drawn or sized otherwise");
        });
        server.runCommand("kill @e[type=!player]");
    }

    /** Set aside while it was unloaded, a pot saved with its head up wilts as it loads and never strikes the foe beside it. */
    private static void evictedUnloaded(ClientGameTestContext context, TestServerContext server)
    {
        clear(context, server);
        server.runOnServer(minecraft ->
        {
            var pot = set(minecraft, STAND, Direction.DOWN, full(Allele.CARPET, Allele.LIGHT, Allele.THORNED));
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, pot.registryAccess());
            pot.saveWithoutId(output);
            var tag = output.buildResult();
            tag.putInt("rooted", GlebeBalance.POT_ROOT_TICKS);
            tag.putInt("raised", GlebeBalance.POT_STRIKE_TICKS);
            pot.discard();
            GlebePots.get(minecraft).gone(player(minecraft).getUUID(), pot.getUUID());
            foe(minecraft, EntityTypes.HUSK, STAND.getX() + 1.6, FEET, 0.5, true);
            var read = VoidHeartEntities.GLEBE_POT.create(minecraft.overworld(), EntitySpawnReason.LOAD);
            read.load(TagValueInput.create(ProblemReporter.DISCARDING, pot.registryAccess(), tag));
            minecraft.overworld().addFreshEntity(read);
        });
        waitFor(context, server, 5, "the pot set aside to wilt as it loads", minecraft -> !pots(minecraft).isEmpty() && pot(minecraft).displaced());
        context.waitTicks(10);
        server.runOnServer(minecraft -> expect(pot(minecraft).cutting().full() && first(minecraft, EntityTypes.HUSK).getHealth() == 400,
                "a pot set aside while unloaded struck, " + pot(minecraft).cutting()));
        clear(context, server);
    }

    /** What it stood on gone, it drops with the strikes it had. */
    private static void unseated(ClientGameTestContext context, TestServerContext server)
    {
        clear(context, server);
        server.runOnServer(minecraft -> set(minecraft, STAND, Direction.DOWN, full(Allele.CARPET, Allele.LIGHT, Allele.THORNED)));
        server.runCommand("setblock " + STAND.getX() + " " + GROUND + " " + STAND.getZ() + " air");
        waitFor(context, server, 40, "the pot to drop with nothing under it", minecraft -> pots(minecraft).isEmpty());
        waitFor(context, server, 20, "its item to lie there", minecraft -> minecraft.overworld().getEntities(EntityTypes.ITEM, item -> item.getItem().is(GlebeContent.GLEBE_POT)).stream()
                .anyMatch(item -> GlebePotItem.cutting(item.getItem()).full()));
        clear(context, server);
    }
}
