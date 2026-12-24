package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.voxelindustry.voidheart.api.glebe.TemperContact;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.CellTempers;
import net.voxelindustry.voidheart.common.content.glebe.Alleles;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.Glebe;
import net.voxelindustry.voidheart.common.content.glebe.GlebeBalance;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCellBlock;
import net.voxelindustry.voidheart.common.content.glebe.GlebeMutagens;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeStudies;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.testmod.TestAddon;
import org.jspecify.annotations.Nullable;

import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The test addon's Glebe genes through the API: Brackish, a temper, and Pearl Dew, a yield. They are forced by their tags' items, wait on the addon's
 * research, grow in a strain with the mod's own genes, soak a foe that touches them or that an Armed head strikes or spores reach while serving their planter, are tended
 * and harvested ripe, and come back with the world.
 */
public class AddonGeneClientTest implements FabricClientGameTest
{
    private static final BlockPos DEW   = new BlockPos(0, FLAT_FEET, 6);
    private static final BlockPos ARMED = new BlockPos(20, FLAT_FEET, 6);
    private static final BlockPos SPORES = new BlockPos(-20, FLAT_FEET, 6);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var brackish = Allele.byName(TestAddon.MOD_ID + ":brackish");
        var dew = Allele.byName(TestAddon.MOD_ID + ":pearl_dew");
        expect(brackish != null && brackish.kind() == null && brackish.locus == Locus.TEMPER && brackish.id().equals(TestAddon.brackish),
                "Brackish should be registered as an addon's temper");
        expect(dew != null && dew.kind() == null && dew.locus == Locus.YIELD && dew.id().equals(TestAddon.pearlDew), "Pearl Dew should be registered as an addon's yield");
        expect(Alleles.byRawId(Alleles.rawId(dew)) == dew, "Pearl Dew should come back from its id");
        expect(Component.translatable(brackish.nameKey()).getString().equals("Brackish"), "Brackish should be named in the addon's words");
        expect(Allele.SOPORIFIC.dominantOver(brackish) && !brackish.dominantOver(Allele.SOPORIFIC), "an addon's gene should hide behind the mod's own");
        var strain = strain(dew, brackish);

        var saved = saveClient(context);
        TestWorldSave save;
        try (var world = context.worldBuilder().create())
        {
            save = world.getWorldSave();
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                run(context, server, strain, brackish, dew);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
        try (var world = save.open())
        {
            world.getConnection().waitForChunksRender();
            world.getServer().runOnServer(minecraft ->
            {
                var glebe = GlebeState.get(minecraft.overworld()).glebe();
                var cell = glebe.cell(DEW.asLong());
                expect(cell != null && glebe.planting(cell.planting()).genome().equals(strain), "the addon's strain should come back with the world");
            });
            // Nothing saves what a chunk shows: the glebe has to tell it again
            context.waitFor(minecraft -> shown(minecraft, DEW) == brackish);
            world.getServer().runOnServer(minecraft -> minecraft.overworld().destroyBlock(DEW, false));
            context.waitFor(minecraft -> shown(minecraft, DEW) == null);
        }
    }

    private static void run(ClientGameTestContext context, TestServerContext server, Genome strain, Allele brackish, Allele dew)
    {
        aimFrom(context, server, 1.5, FLAT_FEET + 1, 3.5, 0.5, FLAT_FEET, 6.5, 10);
        server.runOnServer(minecraft ->
        {
            expect(GlebeMutagens.push(new ItemStack(Items.KELP), null) == brackish, "kelp should force Brackish by the addon's tag");
            expect(GlebeMutagens.push(new ItemStack(Items.SEA_PICKLE), null) == dew, "a sea pickle should force Pearl Dew by the addon's tag");
            expect(GlebeMutagens.push(new ItemStack(Items.STICK), null) == null, "a stick should force nothing");
            var tideLore = Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "tide_lore");
            expect(tideLore.equals(GlebeStudies.unstudied(strain, Set.of())), "the strain should wait on Tide Lore, waits on " + GlebeStudies.unstudied(strain, Set.of()));
            expect(GlebeStudies.unstudied(strain, Set.of(tideLore)) == null, "with Tide Lore the strain should take");

            var level = minecraft.overworld();
            var glebe = GlebeState.get(level);
            TestAddon.DEW_TENDED.set(0);
            glebe.plant(level, strain, DEW, player(minecraft).getUUID());
            glebe.grow(level, GlebeBalance.RIPE_STEPS + 2);
            expect(stage(minecraft, DEW) == Glebe.Stage.RIPE, "the cell should have ripened, is " + stage(minecraft, DEW));
            expect(level.getBlockState(DEW).getValue(GlebeCellBlock.YIELD) == GlebeCellBlock.BROUGHT, "a ripe cell should bear an addon's yield");
            expect(TestAddon.DEW_TENDED.get() > 0, "the addon should be called for its ripe cell");
        });
        context.waitTicks(20);
        expect(context.computeOnClient(minecraft -> shown(minecraft, DEW)) == brackish, "a client should be told the cell's temper, to draw its marks");
        context.takeScreenshot("addon-gene-ripe");

        // The planter's side is served and a foe soaked by the same touch
        server.runOnServer(minecraft ->
        {
            TestAddon.BRACKISH_FROM.clear();
            player(minecraft).setGameMode(GameType.SURVIVAL);
        });
        tp(server, 0.5, FLAT_FEET, 6.5);
        waitFor(context, server, 60, "the planter to breathe under water", minecraft -> player(minecraft).hasEffect(MobEffects.WATER_BREATHING));
        server.runOnServer(minecraft ->
        {
            expect(!player(minecraft).hasEffect(MobEffects.SLOWNESS), "the planter should not be slowed");
            player(minecraft).setGameMode(GameType.CREATIVE);
        });
        tp(server, 1.5, FLAT_FEET, 3.5);
        server.runOnServer(minecraft -> still(minecraft, 0.5, 6.5));
        waitFor(context, server, 60, "a foe in the cell to be soaked and slowed", minecraft ->
        {
            var husk = first(minecraft, EntityTypes.HUSK);
            return husk.entityTags().contains(TestAddon.SOAKED) && husk.hasEffect(MobEffects.SLOWNESS);
        });
        server.runOnServer(minecraft ->
        {
            expect(TestAddon.BRACKISH_FROM.equals(Set.of(TemperContact.Source.CELL)), "only the cell should have touched, " + TestAddon.BRACKISH_FROM);
            first(minecraft, EntityTypes.HUSK).discard();

            // Harvested through both of a block's uses, and left alone by what gives nothing
            harvest(minecraft, new ItemStack(Items.STICK), 0);
            harvest(minecraft, ItemStack.EMPTY, 1);
            GlebeState.get(minecraft.overworld()).grow(minecraft.overworld(), GlebeBalance.RIPE_STEPS + 2);
            harvest(minecraft, new ItemStack(Items.SHEARS), 2);

            var level = minecraft.overworld();
            GlebeState.get(level).plant(level, strain(Allele.ARMED, brackish), ARMED, player(minecraft).getUUID());
            GlebeState.get(level).grow(level, GlebeBalance.RIPE_STEPS + 2);
            still(minecraft, ARMED.getX() + 1.5, ARMED.getZ() + 0.5);
        });
        waitFor(context, server, 200, () -> "an Armed head to bring the temper, came from " + TestAddon.BRACKISH_FROM,
                minecraft -> TestAddon.BRACKISH_FROM.contains(TemperContact.Source.STRIKE));

        // A ripe Spores cell puffs it over a foe that never touches the cell
        server.runOnServer(minecraft ->
        {
            first(minecraft, EntityTypes.HUSK).discard();
            var level = minecraft.overworld();
            GlebeState.get(level).plant(level, strain(Allele.SPORES, brackish), SPORES, player(minecraft).getUUID());
            GlebeState.get(level).grow(level, GlebeBalance.RIPE_STEPS + 2);
            level.setBlockAndUpdate(SPORES.east().below(), net.minecraft.world.level.block.Blocks.OAK_PLANKS.defaultBlockState());
            still(minecraft, SPORES.getX() + 2.5, SPORES.getZ() + 0.5);
        });
        waitFor(context, server, 20000, () -> "spores to bring the temper, came from " + TestAddon.BRACKISH_FROM,
                minecraft -> TestAddon.BRACKISH_FROM.contains(TemperContact.Source.SPORES) && first(minecraft, EntityTypes.HUSK).entityTags().contains(TestAddon.SOAKED));
    }

    /** The temper a client knows a cell by. */
    private static @Nullable Allele shown(Minecraft minecraft, BlockPos pos)
    {
        var tempers = minecraft.level.getChunkAt(pos).getAttached(CellTempers.Attached.SHOWN);
        return tempers == null ? null : tempers.temper(pos.getX(), pos.getY(), pos.getZ());
    }

    private static void harvest(MinecraftServer minecraft, ItemStack held, int shards)
    {
        var level = minecraft.overworld();
        expect(stage(minecraft, DEW) == Glebe.Stage.RIPE, "the cell should be ripe before " + held);
        player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, held);
        useOn(player(minecraft), DEW);
        player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        int found = 0;
        for (var item : level.getEntities(EntityTypes.ITEM, entity -> entity.getItem().is(Items.PRISMARINE_SHARD)))
        {
            found += item.getItem().getCount();
            item.discard();
        }
        expect(found == shards, held + " should give " + shards + " shards, gave " + found);
        expect(stage(minecraft, DEW) == (shards == 0 ? Glebe.Stage.RIPE : Glebe.Stage.GROWN), "after " + held + " the cell is " + stage(minecraft, DEW));
    }

    private static Glebe.Stage stage(MinecraftServer minecraft, BlockPos pos)
    {
        var cell = GlebeState.get(minecraft.overworld()).glebe().cell(pos.asLong());
        return cell == null ? null : cell.stage();
    }

    private static Genome strain(Allele yield, Allele temper)
    {
        return Genome.pure(Allele.CARPET, Allele.SESSILE, Allele.LIGHT, yield, temper, Allele.YIELDS, Allele.FIXED);
    }

    private static void still(MinecraftServer minecraft, double x, double z)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, x, FLAT_FEET, z);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        husk.setHealth(400);
    }
}
