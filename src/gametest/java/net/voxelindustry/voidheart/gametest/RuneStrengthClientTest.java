package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStar;
import net.voxelindustry.voidheart.common.content.mob.DragoonAdaptation;
import net.voxelindustry.voidheart.common.content.mob.DragoonAdaptation.Kind;
import net.voxelindustry.voidheart.common.content.mob.KernacianDragoon;
import net.voxelindustry.voidheart.common.content.rune.DragoonBeamLitany;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.PeacockFanLitany;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RuneStaffItem;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How hard runes and litanies strike after their rebalance: a staff's Fiery Bolt lands three times its base, a staff holds three thousand, the Dragoon
 * learns a Fiery rune as fire and a Hunger rune as a blade rather than both as magic, the Malignant Boulder still shrugs off every rune, the Klein Star's
 * blast passes through armor, the Dragoon's Beam lands all its hits on one creature, and the Peacock's Fan lands more than one shard on it.
 */
public class RuneStrengthClientTest implements FabricClientGameTest
{
    private static final int    FEET   = FLAT_FEET;
    private static final float  STURDY = 500;
    private static final Rune   FIERY_BOLT  = new Rune(SlateSize.LESSER, List.of(new Placement(Glyph.FIERY, 0, 0, 0), new Placement(Glyph.BOLT, 0, 2, 0)));
    private static final Rune   HUNGER_BOLT = new Rune(SlateSize.SUPREME, List.of(new Placement(Glyph.HUNGER, 0, 0, 0), new Placement(Glyph.BOLT, 3, 0, 0)));

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            freezeTime(server, "midnight");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            server.runCommand("execute as @p run voidheart rune learn all");
            server.runOnServer(minecraft -> knowledge(minecraft).attune(4));
            clearArea(server, 0);
            tp(server, 0.5, FEET, 0.5);
            context.waitTicks(10);

            checkBolt(context, server);
            checkDragoonKinds(context, server);
            checkBoulder(context, server);
            checkKleinStar(server);
            checkDragoonBeam(context, server);
            checkPeacockFan(context, server);
            clearScene(server);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private static void checkBolt(ClientGameTestContext context, TestServerContext server)
    {
        giveStaff(server, FIERY_BOLT);
        server.runOnServer(minecraft ->
        {
            int capacity = RuneHolders.capacity(player(minecraft).getMainHandItem());
            expect(capacity == 3_000, "A staff should hold three thousand of its essence, holds " + capacity);
        });
        var husk = sturdy(server, EntityTypes.HUSK, 8.5);
        aimCamera(server, 0.5, FEET, 0.5, 0.5, FEET + 1.4, 8.5);
        context.waitTicks(5);
        cast(context);
        waitFor(context, server, 40, "The Fiery Bolt should strike the husk", minecraft -> lost(minecraft, husk) > 0);
        server.runOnServer(minecraft ->
        {
            float lost = lost(minecraft, husk);
            float expected = 3 * RuneBalance.CAST_DAMAGE_SCALE;
            expect(Math.abs(lost - expected) < 1.5, "A plain Fiery Bolt should take about " + expected + ", took " + lost);
            minecraft.overworld().getEntity(husk).discard();
        });
    }

    /**
     * A Fiery rune teaches the Dragoon fire and a Hunger rune a blade, and neither teaches it magic.
     */
    private static void checkDragoonKinds(ClientGameTestContext context, TestServerContext server)
    {
        var dragoon = server.computeOnServer(minecraft ->
        {
            var mob = spawn(minecraft, VoidHeartEntities.KERNACIAN_DRAGOON, 0.5, FEET, 8.5);
            mob.setNoAi(true);
            return mob.getUUID();
        });
        aimCamera(server, 0.5, FEET, 0.5, 0.5, FEET + 1.6, 8.5);
        giveStaff(server, FIERY_BOLT);
        context.waitTicks(5);
        cast(context);
        waitFor(context, server, 40, "The Fiery Bolt should strike the Dragoon", minecraft -> DragoonAdaptation.count(adaptation(minecraft, dragoon), Kind.FIRE) > 0);
        giveStaff(server, HUNGER_BOLT);
        context.waitTicks(25);
        cast(context);
        waitFor(context, server, 40, () -> "The Hunger Bolt should strike the Dragoon, adaptation " + server.computeOnServer(minecraft ->
                java.util.Arrays.stream(Kind.values()).map(kind -> kind + "=" + DragoonAdaptation.count(adaptation(minecraft, dragoon), kind)).toList()
                + " flaws " + net.voxelindustry.voidheart.common.content.rune.RuneGrammar.flaws(HUNGER_BOLT, net.voxelindustry.voidheart.common.content.rune.RuneCarrier.STAFF)
                + " staff " + RuneStaffItem.charge(player(minecraft).getMainHandItem()) + " health " + ((LivingEntity) minecraft.overworld().getEntity(dragoon)).getHealth()),
                minecraft -> DragoonAdaptation.count(adaptation(minecraft, dragoon), Kind.BLADE) > 0);
        server.runOnServer(minecraft ->
        {
            int packed = adaptation(minecraft, dragoon);
            expect(DragoonAdaptation.count(packed, Kind.MAGIC) == 0, "Neither rune should count as magic, magic " + DragoonAdaptation.count(packed, Kind.MAGIC));
            minecraft.overworld().getEntity(dragoon).discard();
        });
    }

    private static void checkBoulder(ClientGameTestContext context, TestServerContext server)
    {
        var boulder = server.computeOnServer(minecraft ->
        {
            var mob = spawn(minecraft, VoidHeartEntities.MALIGNANT_BOULDER, 0.5, FEET, 8.5);
            mob.setNoAi(true);
            return mob.getUUID();
        });
        aimCamera(server, 0.5, FEET, 0.5, 0.5, FEET + 1.2, 8.5);
        giveStaff(server, FIERY_BOLT);
        context.waitTicks(5);
        cast(context);
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            float lost = lost(minecraft, boulder);
            expect(lost == 0, "The Malignant Boulder should shrug off a rune, lost " + lost);
            minecraft.overworld().getEntity(boulder).discard();
        });
    }

    /**
     * The blast's own damage, through a Centurion's armor, and its new strength in the config.
     */
    private static void checkKleinStar(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            float fresh = new VoidHeartConfig().kleinStarDamage;
            expect(fresh == 60, "A Klein Star should strike 60 at its middle by default, a fresh config says " + fresh);
            expect(migratedKleinStar(40) == 60, "A file saved before the change should move its old default 40 to 60");
            expect(migratedKleinStar(45) == 45, "A strength someone set themselves should stay as it is");
            var centurion = spawn(minecraft, VoidHeartEntities.CENTURION, 0.5, FEET, 6.5);
            centurion.setNoAi(true);
            var player = player(minecraft);
            float before = centurion.getHealth();
            centurion.hurtServer(minecraft.overworld(), player.damageSources().source(KleinStar.DAMAGE, player), 40);
            float lost = before - centurion.getHealth();
            expect(Math.abs(lost - 40) < 0.5, "A Klein Star's blast should pass through a Centurion's armor whole, 40 took " + lost);
            centurion.discard();
        });
    }

    /**
     * Saves a file as the version before the Klein Star's change would have, with the given strength, and loads it back through the migration.
     */
    private static float migratedKleinStar(float saved)
    {
        var config = VoidHeartConfig.get();
        int version = config.configVersion;
        float strength = config.kleinStarDamage;
        try
        {
            config.configVersion = 2;
            config.kleinStarDamage = saved;
            VoidHeartConfig.HANDLER.save();
            VoidHeartConfig.load();
            return VoidHeartConfig.get().kleinStarDamage;
        }
        finally
        {
            // Hands back the file and strength the run had, whatever it was
            VoidHeartConfig.get().configVersion = version;
            VoidHeartConfig.get().kleinStarDamage = strength;
            VoidHeartConfig.HANDLER.save();
        }
    }

    private static void checkDragoonBeam(ClientGameTestContext context, TestServerContext server)
    {
        var target = sturdy(server, EntityTypes.RAVAGER, 5.5);
        aimCamera(server, 0.5, FEET, 0.5, 0.5, FEET + 1.2, 5.5);
        context.waitTicks(5);
        server.runOnServer(minecraft -> DragoonBeamLitany.INSTANCE.cast(minecraft.overworld(), player(minecraft), InteractionHand.MAIN_HAND));
        context.waitTicks(DragoonBeamLitany.CHARGE_TICKS + DragoonBeamLitany.FIRE_TICKS + 5);
        server.runOnServer(minecraft ->
        {
            int hits = DragoonBeamLitany.FIRE_TICKS / DragoonBeamLitany.HIT_INTERVAL;
            float lost = lost(minecraft, target);
            // Every hit landed, less a little for misses at the edges of the fire: the old beam lost every other hit to the hurt cooldown
            float least = (hits - 1) * DragoonBeamLitany.HIT_DAMAGE;
            expect(lost >= least, "The Dragoon's Beam should land its " + hits + " hits of " + DragoonBeamLitany.HIT_DAMAGE + ", took " + lost);
            minecraft.overworld().getEntity(target).discard();
        });
    }

    private static void checkPeacockFan(ClientGameTestContext context, TestServerContext server)
    {
        var target = sturdy(server, EntityTypes.RAVAGER, 2.2);
        aimCamera(server, 0.5, FEET, 0.5, 0.5, FEET + 1.2, 2.2);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, PeacockFanLitany.ARRANGEMENT);
            player.getInventory().setItem(0, staff);
            player.getInventory().setSelectedSlot(0);
            player.getInventory().setItem(1, new ItemStack(VoidHeartItems.AZURIUM_SHARD, PeacockFanLitany.SHARDS));
        });
        context.waitTicks(5);
        server.runOnServer(minecraft -> PeacockFanLitany.INSTANCE.cast(minecraft.overworld(), player(minecraft), InteractionHand.MAIN_HAND));
        context.waitTicks(30);
        server.runOnServer(minecraft ->
        {
            float lost = lost(minecraft, target);
            float shard = PeacockFanLitany.DAMAGE * RuneBalance.SEARING_STRENGTH * RuneBalance.CAST_DAMAGE_SCALE;
            expect(lost > shard * 2, "Several shards should land on one creature, each about " + shard + ", took " + lost);
            minecraft.overworld().getEntity(target).discard();
        });
    }

    private static <T extends Mob> UUID sturdy(TestServerContext server, EntityType<T> type, double z)
    {
        return server.computeOnServer(minecraft ->
        {
            var mob = spawn(minecraft, type, 0.5, FEET, z);
            mob.setNoAi(true);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(STURDY);
            mob.setHealth(STURDY);
            return mob.getUUID();
        });
    }

    private static float lost(MinecraftServer minecraft, UUID id)
    {
        var entity = (LivingEntity) minecraft.overworld().getEntity(id);
        return entity == null ? Float.MAX_VALUE : entity.getMaxHealth() - entity.getHealth();
    }

    private static int adaptation(MinecraftServer minecraft, UUID id)
    {
        return ((KernacianDragoon) minecraft.overworld().getEntity(id)).adaptation();
    }

    private static void giveStaff(TestServerContext server, Rune rune)
    {
        server.runOnServer(minecraft ->
        {
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, rune);
            RuneStaffItem.setCharge(staff, rune.single(GlyphRole.ELEMENT).orElseThrow(), RuneBalance.STAFF_CHARGE);
            player(minecraft).getInventory().setItem(0, staff);
            player(minecraft).getInventory().setSelectedSlot(0);
        });
    }

    private static void cast(ClientGameTestContext context)
    {
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(RuneBalance.CAST_WINDUP + 3);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(3);
    }
}
