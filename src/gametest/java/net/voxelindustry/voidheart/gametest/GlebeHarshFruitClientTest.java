package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.locale.Language;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.Bellows;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.FruitTaste;
import net.voxelindustry.voidheart.common.content.glebe.GapingBait;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeFruitItem;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeYields;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Harsh strains' fruit thrown by hand: it stacks to sixteen and isn't eaten, a Thorned one strikes foes round it but neither its thrower nor whoever stands
 * behind a wall, its kill counting as theirs, a Snaring one slows and a Soporific one dulls whoever is in what it lets out until that is gone, and a Hungry
 * one draws a husk off its thrower until it is eaten, though never a boss.
 */
public class GlebeHarshFruitClientTest implements FabricClientGameTest
{
    private static final int FEET = FLAT_FEET;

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
                freezeTime(server, "midnight");
                server.runCommand("difficulty normal");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule natural_health_regeneration false");
                picked(context, server);
                server.runCommand("gamemode survival @a");
                // Unshielded, or its own thorns striking the thrower wouldn't show
                thorns(context, server);
                server.runCommand("effect give @a minecraft:resistance infinite 4 true");
                stays(context, server, FruitTaste.CLINGING);
                stays(context, server, FruitTaste.DROWSY);
                bait(context, server);
            }
            finally
            {
                server.runCommand("gamemode creative @a");
                restoreClient(context, server, saved);
            }
        }
    }

    private static void scene(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("kill @e[type=!player]");
        server.runCommand("fill -16 " + FEET + " -16 16 " + (FEET + 5) + " 16 air");
        server.runCommand("fill -16 " + FLAT_GROUND + " -16 16 " + FLAT_GROUND + " 16 stone_bricks");
        context.waitTicks(5);
    }

    /** Fruit picked from ripe cells of a Thorned strain stacks with what is made of its taste, also once saved and read back. */
    private static void picked(ClientGameTestContext context, TestServerContext server)
    {
        scene(context, server);
        var cell = new BlockPos(0, FEET, 0);
        server.runCommand("setblock 0 " + FLAT_GROUND + " 0 grass_block");
        server.runOnServer(minecraft -> GlebeState.get(minecraft.overworld()).plant(minecraft.overworld(),
                Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, Allele.FRUIT, Allele.THORNED, Allele.YIELDS, Allele.FIXED), cell, player(minecraft).getUUID()));
        server.runCommand("voidheart glebe grow 30");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var fruit = GlebeYields.reapFruit(minecraft.overworld(), cell);
            expect(fruit.size() == 1, "a ripe Thorned cell gave " + fruit);
            for (var taste : FruitTaste.values())
            {
                var stack = GlebeFruitItem.tasting(taste);
                var ops = minecraft.registryAccess().createSerializationContext(NbtOps.INSTANCE);
                var read = ItemStack.CODEC.parse(ops, ItemStack.CODEC.encodeStart(ops, stack).getOrThrow()).getOrThrow();
                expect(ItemStack.isSameItemSameComponents(stack, read), taste + " fruit no longer stacks once saved: " + read.getComponentsPatch());
                expect(stack.has(DataComponents.FOOD) != taste.thrown() && stack.has(DataComponents.CONSUMABLE) != taste.thrown(), taste + " fruit may be eaten: " + !taste.thrown());
                expect(stack.getMaxStackSize() == (taste.thrown() ? 16 : 64), taste + " fruit stacks to " + stack.getMaxStackSize());
            }
            expect(ItemStack.isSameItemSameComponents(fruit.getFirst(), GlebeFruitItem.tasting(FruitTaste.BARBED)), "picked fruit isn't barbed: " + fruit.getFirst().getComponentsPatch());
        });
        expect(context.computeOnClient(minecraft -> List.of(FruitTaste.values()).stream().filter(FruitTaste::thrown).allMatch(taste ->
                Language.getInstance().has("item.voidheart.glebe_fruit." + taste.getSerializedName())
                && Language.getInstance().has("voidheart.glebe_fruit." + taste.getSerializedName() + ".lore"))), "a harsh fruit has no name or lore line");
    }

    /** Puts three fruit in the player's hand, looks at a point and throws one by hand. */
    private static void toss(ClientGameTestContext context, TestServerContext server, FruitTaste taste, double feetX, double feetZ, double x, double y, double z)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).getFoodData().setFoodLevel(10);
            player(minecraft).getFoodData().setSaturation(0);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, GlebeFruitItem.tasting(taste).copyWithCount(3));
        });
        aimFrom(context, server, feetX, FEET, feetZ, x, y, z);
        context.waitFor(minecraft -> minecraft.player.getMainHandItem().getCount() == 3);
        rightClick(context);
        waitFor(context, server, 20, "the " + taste + " fruit to be thrown", minecraft -> held(minecraft) == 2);
    }

    private static int held(MinecraftServer minecraft)
    {
        return player(minecraft).getMainHandItem().getCount();
    }

    /** A husk with a health of its own that never moves. */
    private static Husk husk(MinecraftServer minecraft, double x, double z, float health, boolean walks)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, x, FEET, z);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        husk.setHealth(health);
        husk.setNoAi(!walks);
        return husk;
    }

    private static void thorns(ClientGameTestContext context, TestServerContext server)
    {
        scene(context, server);
        // One it strikes, one behind a wall from it, one out of reach, and one a burst kills
        server.runCommand("fill -2 " + FEET + " 4 2 " + (FEET + 2) + " 4 stone_bricks");
        var husks = server.computeOnServer(minecraft -> List.of(husk(minecraft, 0.5, 2.6, 400, false), husk(minecraft, 0.5, 5.5, 400, false),
                husk(minecraft, 5.5, 2.6, 400, false), husk(minecraft, 1.3, 2.6, 2, false)));
        int kills = server.computeOnServer(minecraft -> player(minecraft).getStats().getValue(Stats.ENTITY_KILLED.get(EntityTypes.HUSK)));
        float whole = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        // Close enough that the thrower stands in their own burst
        toss(context, server, FruitTaste.BARBED, 0.5, 0.9, 0.5, FEET + 0.8, 2.6);
        waitFor(context, server, 40, "the thorns to strike", minecraft -> husks.get(0).getHealth() < 400);
        server.runOnServer(minecraft ->
        {
            float taken = 400 - husks.get(0).getHealth();
            expect(taken > GlebeBalance.FRUIT_THORNS * 0.8 && taken <= GlebeBalance.FRUIT_THORNS, "the thorns took " + taken);
            expect(husks.get(1).getHealth() == 400, "thorns went through a wall");
            expect(husks.get(2).getHealth() == 400, "thorns struck five blocks off");
            expect(!husks.get(3).isAlive(), "a husk with 2 health outlived the thorns");
            expect(player(minecraft).getStats().getValue(Stats.ENTITY_KILLED.get(EntityTypes.HUSK)) == kills + 1, "the kill didn't count as the thrower's");
            expect(player(minecraft).getHealth() == whole, "the thrower was struck by their own thorns");
            expect(player(minecraft).getFoodData().getFoodLevel() <= 10, "the thrower ate it");
            expect(player(minecraft).getCooldowns().isOnCooldown(GlebeFruitItem.tasting(FruitTaste.CLINGING)), "another burst doesn't rest with it");
            expect(!player(minecraft).getCooldowns().isOnCooldown(GlebeFruitItem.tasting(FruitTaste.GAPING)), "bait rests with a burst");
            expect(!player(minecraft).getCooldowns().isOnCooldown(GlebeFruitItem.tasting(null)), "plain fruit rests with a burst");
        });
        rightClick(context);
        context.waitTicks(3);
        expect(server.computeOnServer(GlebeHarshFruitClientTest::held) == 2, "a second was thrown while the first rested");
        context.waitTicks(GlebeBalance.FRUIT_REST_TICKS);
        rightClick(context);
        waitFor(context, server, 20, "a second to be thrown once rested", minecraft -> held(minecraft) == 1);
        context.waitTicks(20);
    }

    private static void stays(ClientGameTestContext context, TestServerContext server, FruitTaste taste)
    {
        scene(context, server);
        boolean snares = taste == FruitTaste.CLINGING;
        var husks = server.computeOnServer(minecraft -> List.of(husk(minecraft, 0.5, 5.5, 400, false), husk(minecraft, 0.5, 10.5, 400, false)));
        context.waitTicks(GlebeBalance.FRUIT_REST_TICKS);
        toss(context, server, taste, 0.5, 0.5, 0.5, FEET, 4.6);
        waitFor(context, server, 40, "the " + taste + " fruit to take hold", minecraft -> husks.get(0).hasEffect(MobEffects.SLOWNESS));
        server.runOnServer(minecraft ->
        {
            var husk = husks.get(0);
            expect(husk.getEffect(MobEffects.SLOWNESS).getAmplifier() == (snares ? 2 : 0), taste + " fruit slowed at level " + husk.getEffect(MobEffects.SLOWNESS).getAmplifier());
            expect(husk.hasEffect(MobEffects.WEAKNESS) != snares && husk.hasEffect(VoidHeartEffects.DROWSY) != snares, taste + " fruit laid " + husk.getActiveEffects());
            expect(husks.get(1).getActiveEffects().isEmpty(), taste + " fruit reached five blocks past");
        });
        // The thrower may walk through it
        tp(server, 0.5, FEET, 4.6);
        context.waitTicks(60);
        server.runOnServer(minecraft ->
        {
            expect(husks.get(0).hasEffect(MobEffects.SLOWNESS), taste + " fruit was gone in three seconds");
            expect(!player(minecraft).hasEffect(MobEffects.SLOWNESS), "its thrower was slowed");
        });
        context.waitTicks(GlebeBalance.FRUIT_STAYS_TICKS - 60 + GlebeBalance.TEMPER_TICKS + 10);
        server.runOnServer(minecraft -> expect(husks.get(0).getActiveEffects().isEmpty(), taste + " fruit still holds: " + husks.get(0).getActiveEffects()));
    }

    private static void bait(ClientGameTestContext context, TestServerContext server)
    {
        scene(context, server);
        toss(context, server, FruitTaste.GAPING, 0.5, 0.5, 0.5, FEET, 5.5);
        waitFor(context, server, 40, "the bait to lie open", minecraft -> !baits(minecraft).isEmpty());
        // One set hunting the thrower from past the bait
        var husk = server.computeOnServer(minecraft ->
        {
            var hunter = husk(minecraft, 0.5, 10.5, 400, true);
            hunter.setTarget(player(minecraft));
            var boss = spawn(minecraft, VoidHeartEntities.KERNACIAN_DRAGOON, 6.5, FEET, 6.5);
            boss.setTarget(player(minecraft));
            var bait = baits(minecraft).getFirst();
            expect(!Bellows.drawn(bait, minecraft.overworld(), boss, player(minecraft).getUUID(), GlebeBalance.BAIT_REACH), "bait would draw a boss");
            boss.discard();
            return hunter;
        });
        waitFor(context, server, 30, "the husk to turn on the bait", minecraft -> husk.getTarget() instanceof GapingBait);
        expect(server.computeOnServer(minecraft -> player(minecraft).getCooldowns().isOnCooldown(player(minecraft).getMainHandItem())), "a second bait may be thrown while one lies out");
        waitFor(context, server, 120, () -> "the husk to bite the bait; it is at " + server.computeOnServer(minecraft -> husk.position()),
                minecraft -> baits(minecraft).isEmpty() || baits(minecraft).getFirst().getHealth() < GlebeBalance.BAIT_HEALTH);
        waitFor(context, server, GlebeBalance.BAIT_TICKS, "the bait to be gone", minecraft -> baits(minecraft).isEmpty());
        waitFor(context, server, 100, "the husk to turn back on the thrower", minecraft -> husk.getTarget() == player(minecraft));
        server.runOnServer(minecraft -> expect(minecraft.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                player(minecraft).getBoundingBox().inflate(16), item -> item.getItem().is(GlebeContent.GLEBE_FRUIT)).isEmpty(), "the bait dropped something"));
    }

    private static List<GapingBait> baits(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(GapingBait.class, player(minecraft).getBoundingBox().inflate(24), GapingBait::isAlive);
    }
}
