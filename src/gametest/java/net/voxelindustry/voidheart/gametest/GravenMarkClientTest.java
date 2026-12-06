package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.PlayerKnowledge;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.content.rune.mark.MarkRules;
import net.voxelindustry.voidheart.common.content.secondheart.HeartRules;
import net.voxelindustry.voidheart.common.content.secondheart.SecondHeart;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;

import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Graven Marks in play, for a survival player: the altar makes a mark only from a slate the body can read, keeping its rune; eating one takes it as a mark,
 * one per graft, and a body with no graft left refuses another and keeps it. A Wound mark answers a creature's hit paid in hunger, rests, and a starved
 * body gets no answer. What marks weigh is held back from every other rune. A Heartbreak mark answers as a broken second heart bursts back. Sneaking with
 * salt at a Void Altar scours the newest mark away, and burns.
 */
public class GravenMarkClientTest implements FabricClientGameTest
{
    private static final int      Y     = FLAT_FEET;
    private static final BlockPos ALTAR = new BlockPos(4, FLAT_FEET, 0);
    /** Long enough to eat a mark, as any food takes, with a little over. */
    private static final int      EAT_TICKS = 40;

    private static final Rune WOUND      = GearRuneClientTest.rune(RuneCarrier.BODY, Glyph.STILLNESS, Glyph.TOUCH, Glyph.WOUND);
    private static final Rune HEARTBREAK = GearRuneClientTest.rune(RuneCarrier.BODY, Glyph.FIERY, Glyph.BOLT, Glyph.HEARTBREAK);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                altarMakesMarks(server);
                taking(context, server);
                wound(context, server);
                starved(context, server);
                heartbreak(context, server);
                scouring(context, server);
            }
            finally
            {
                server.runOnServer(minecraft -> GravenMarks.clear(player(minecraft)));
                restoreClient(context, server, saved);
            }
        }
    }

    private static void altarMakesMarks(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var recipe = VoidHeartRecipes.ALTAR_CATEGORY.getRecipe(GravenMarks.RECIPE).orElseThrow(() -> new AssertionError("No Graven Mark rite"));
            var blank = new ItemStack(RuneContent.LESSER_SLATE);
            expect(!recipe.changes(blank), "The altar should refuse a blank slate for a mark");
            var strike = new ItemStack(RuneContent.LESSER_SLATE);
            strike.set(VoidHeartDataComponents.RUNE, GearRuneClientTest.rune(RuneCarrier.WEAPON, Glyph.FIERY, Glyph.TOUCH, Glyph.STRIKE));
            expect(!recipe.changes(strike), "The altar should refuse a slate whose trigger the body doesn't offer");

            var inscribed = new ItemStack(RuneContent.LESSER_SLATE);
            inscribed.set(VoidHeartDataComponents.RUNE, WOUND);
            expect(recipe.changes(inscribed), "The altar should make a mark from a Wound slate");
            var mark = recipe.resultFor(inscribed);
            expect(mark.is(RuneContent.GRAVEN_MARK), "The rite should give a Graven Mark, gave " + mark);
            expect(WOUND.equals(mark.get(VoidHeartDataComponents.RUNE)), "The mark should keep the slate's rune");
        });
    }

    private static void taking(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> setIntField(knowledge(minecraft), PlayerKnowledge.class, "attunement", 1));
        expect(!eat(context, server, WOUND), "A body with no graft should refuse a mark");
        expect(marks(server) == 0, "Nothing should be carried yet");

        server.runOnServer(minecraft -> knowledge(minecraft).attune(2));
        expect(eat(context, server, WOUND), "A body with the Vein should take a mark and eat it");
        expect(marks(server) == 1, "One mark should be carried");
        expect(!eat(context, server, WOUND), "With its only graft marked, the body should refuse a second mark and keep it");
        expect(marks(server) == 1, "Still one mark carried");

        server.runOnServer(minecraft ->
        {
            int bears = knowledge(minecraft).bearableStrain(Knowledge.rules());
            int left = GravenMarks.bearable(player(minecraft));
            expect(left == bears - WOUND.weight(), "The mark's weight should be held back from other runes: bears " + bears + ", left " + left);
        });
        context.waitTicks(5);
    }

    private static void wound(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = target(server, 0.5, 2.0);
        fed(server, 20);
        hurtBy(server, zombie);
        context.waitTicks(2);
        expect(stilled(server, zombie), "A creature's hit should answer the Wound mark and still it");
        float spent = server.computeOnServer(minecraft -> exhaustion(player(minecraft).getFoodData()));
        expect(spent >= MarkRules.exhaustion(WOUND) - 0.01F, "The answer should be paid in hunger, exhaustion " + spent);

        // Struck again right away, the mark rests
        server.runOnServer(minecraft -> living(minecraft, zombie).removeAllEffects());
        hurtBy(server, zombie);
        context.waitTicks(2);
        expect(!stilled(server, zombie), "The mark should rest between answers");
        context.waitTicks(40);
        reset(context, server);
    }

    private static void starved(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = target(server, 0.5, 2.0);
        fed(server, 0);
        hurtBy(server, zombie);
        context.waitTicks(2);
        expect(!stilled(server, zombie), "A starved body should get no answer from its mark");
        fed(server, 20);
        reset(context, server);
    }

    private static void heartbreak(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            GravenMarks.clear(player(minecraft));
            knowledge(minecraft).attune(4);
            SecondHeart.grant(player(minecraft), true);
        });
        expect(eat(context, server, HEARTBREAK), "A body with a second heart should take a Heartbreak mark");
        var zombie = target(server, 0.5, 4.0);
        server.runOnServer(minecraft -> living(minecraft, zombie).getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1));
        fed(server, 20);
        tp(server, 0.5, Y, 0.5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.damageCooldownTime = 0;
            player.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 1000);
        });
        expect(!burning(server, zombie), "Nothing should answer while the body comes apart");
        waitFor(context, server, HeartRules.BURST_TICK + 40, "The Heartbreak mark should answer as the body bursts back and set the zombie alight",
                minecraft -> living(minecraft, zombie).isOnFire());
        context.takeScreenshot("graven-mark-heartbreak");
        waitFor(context, server, HeartRules.SEQUENCE_TICKS, "The second heart's sequence should end", minecraft -> SecondHeart.sequence(player(minecraft)) == null);
        server.runOnServer(minecraft -> SecondHeart.revoke(player(minecraft)));
        reset(context, server);
    }

    private static void scouring(ClientGameTestContext context, TestServerContext server)
    {
        expect(marks(server) == 1, "The Heartbreak mark should still be carried");
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(ALTAR, VoidHeartBlocks.VOID_ALTAR.defaultBlockState());
            heal(minecraft);
            var player = player(minecraft);
            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.SALT, MarkRules.SCOUR_SALT - 1));
            player.getInventory().setSelectedSlot(0);
            player.setShiftKeyDown(true);
            useOn(player, ALTAR);
        });
        expect(marks(server) == 1, "Too little salt should scour nothing");

        // Scoured as a player does, sneaking and using the salt on the altar, so a refusal on the client would show here too
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setShiftKeyDown(false);
            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.SALT, MarkRules.SCOUR_SALT + 1));
            player.damageCooldownTime = 0;
        });
        aimCamera(server, 1.5, Y, 0.5, ALTAR.getX() + 0.5, Y + 0.6, ALTAR.getZ() + 0.5);
        context.waitTicks(3);
        float before = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(2);
        expect(marks(server) == 0, "Salt rubbed in at the altar should scour the mark away");
        expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount()) == 1, "Scouring should take " + MarkRules.SCOUR_SALT + " salt");
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth()) < before, "The salt should burn");
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setShiftKeyDown(false);
            player.getInventory().clearContent();
            minecraft.overworld().removeBlock(ALTAR, false);
            heal(minecraft);
        });
        context.waitTicks(5);
    }

    /**
     * Has the player eat a mark holding this rune from their hand, holding use until it is eaten. A refused mark must stay in hand as it was.
     *
     * @return whether it was taken and eaten
     */
    private static boolean eat(ClientGameTestContext context, TestServerContext server, Rune rune)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var stack = new ItemStack(RuneContent.GRAVEN_MARK);
            stack.set(VoidHeartDataComponents.RUNE, rune);
            player.getInventory().setItem(0, stack);
            player.getInventory().setSelectedSlot(0);
        });
        context.waitTicks(3);
        context.getInput().holdKeyFor(options -> options.keyUse, EAT_TICKS);
        context.waitTicks(3);
        return server.computeOnServer(minecraft ->
        {
            var held = player(minecraft).getInventory().getItem(0);
            if (held.isEmpty())
                return true;
            expect(held.is(RuneContent.GRAVEN_MARK) && held.getCount() == 1 && rune.equals(held.get(VoidHeartDataComponents.RUNE)),
                    "A refused mark should be kept as it was, held " + held);
            return false;
        });
    }

    private static int marks(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> GravenMarks.marks(player(minecraft)).size());
    }

    private static void fed(TestServerContext server, int food)
    {
        server.runOnServer(minecraft ->
        {
            var data = player(minecraft).getFoodData();
            data.setFoodLevel(food);
            data.setSaturation(0);
            setExhaustion(data, 0);
        });
    }

    private static UUID target(TestServerContext server, double x, double z)
    {
        return server.computeOnServer(minecraft ->
        {
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, x, Y, z);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            zombie.setHealth(200);
            zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            zombie.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            zombie.setPersistenceRequired();
            return zombie.getUUID();
        });
    }

    private static void hurtBy(TestServerContext server, UUID attacker)
    {
        tp(server, 0.5, Y, 0.5);
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var player = player(minecraft);
            player.damageCooldownTime = 0;
            player.hurtServer(level, level.damageSources().mobAttack(living(minecraft, attacker)), 2);
        });
    }

    private static net.minecraft.world.entity.LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        return (net.minecraft.world.entity.LivingEntity) minecraft.overworld().getEntity(id);
    }

    private static boolean stilled(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).hasEffect(RuneContent.STILLED));
    }

    private static boolean burning(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).isOnFire());
    }

    private static void reset(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(10);
    }

    private static float exhaustion(FoodData food)
    {
        try
        {
            var field = FoodData.class.getDeclaredField("exhaustionLevel");
            field.setAccessible(true);
            return field.getFloat(food);
        }
        catch (ReflectiveOperationException e)
        {
            throw new AssertionError("No exhaustion level on FoodData", e);
        }
    }

    private static void setExhaustion(FoodData food, float value)
    {
        try
        {
            var field = FoodData.class.getDeclaredField("exhaustionLevel");
            field.setAccessible(true);
            field.setFloat(food, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new AssertionError("No exhaustion level on FoodData", e);
        }
    }
}
