package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.depths.ColonyBell;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.mycosis.EmberMyceliumBlock;
import net.voxelindustry.voidheart.common.content.mycosis.MycosisContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.List;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The dungeons' flora cut with the sickle give strains of their signature genes: a Snare Root roots and snares, a Spore Puffball spores, ember mycelium
 * spores and feeds on carrion and is left as ash, tube worms stand as stalks on seep, glow algae glow, and the Writhing Growth gives a strain whose shown
 * genes are a weed's. The bubbles' head mobs slain by a planter now and then leave a seed of a strain showing their own rare gene, a colony by its last
 * bell alone.
 */
public class GlebeWildStockClientTest implements FabricClientGameTest
{
    private static final int GROUND = FLAT_GROUND;
    private static final int CELL   = FLAT_FEET;
    /** Where the head mobs are slain. */
    private static final BlockPos HEADS = new BlockPos(0, FLAT_FEET, 52);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            server.runCommand("gamemode creative @a");
            server.runCommand("gamerule spawn_mobs false");
            tp(server, 0.5, CELL + 8, 30.5);
            context.waitTicks(10);
            server.runCommand("fill -8 " + CELL + " 34 8 " + (CELL + 6) + " 46 air");

            var snare = new BlockPos(-6, CELL + 2, 40);
            server.runCommand("setblock " + snare.getX() + " " + (CELL + 3) + " 40 oak_planks");
            cutAndCheck(context, server, snare, "voidheart:snare_root", genome -> genome.expressed(Locus.HABIT) == Allele.ROOT
                    && genome.expressed(Locus.TEMPER) == Allele.SNARING, "snare root");
            cutAndCheck(context, server, new BlockPos(-3, CELL, 40), "voidheart:spore_puffball", genome -> genome.expressed(Locus.YIELD) == Allele.SPORES
                    && genome.expressed(Locus.SPREAD) == Allele.SPORE, "spore puffball");
            cutAndCheck(context, server, new BlockPos(0, CELL, 40), "voidheart:giant_tube_worms", genome -> genome.expressed(Locus.HABIT) == Allele.STALK
                    && genome.expressed(Locus.FEED) == Allele.SEEP, "tube worms");
            cutAndCheck(context, server, new BlockPos(3, CELL, 40), "voidheart:glow_algae", genome -> genome.expressed(Locus.YIELD) == Allele.GLOW
                    && genome.expressed(Locus.FEED) == Allele.WATER, "glow algae");
            cutAndCheck(context, server, new BlockPos(6, CELL, 40), "voidheart:daedalus_growth", genome -> genome.expressed(Locus.HABIT) == Allele.CARPET,
                    "writhing growth");

            var mycelium = new BlockPos(0, GROUND, 44);
            cutAndCheck(context, server, mycelium, "voidheart:ember_mycelium", genome -> genome.expressed(Locus.SPREAD) == Allele.SPORE
                    && genome.expressed(Locus.FEED) == Allele.CARRION, "ember mycelium");
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(mycelium).is(MycosisContent.EMBER_MYCELIUM)
                    && minecraft.overworld().getBlockState(mycelium).getValue(EmberMyceliumBlock.PHASE) == EmberMyceliumBlock.Phase.ASH), "cut ember mycelium isn't ash");
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(snare).isAir()), "a cut snare root stayed");

            server.runCommand("execute as @a run voidheart research grant voidheart:first_furrow");
            context.waitTicks(5);
            seeds(context, server, "cap_mother", Allele.PARASITIC);
            seeds(context, server, "penitent", Allele.HUNGRY);
            seeds(context, server, "aurochs", Allele.NOURISHING);
            colony(context, server);
        }
    }

    /** A head mob slain by a planter leaves a seed showing its gene now and then. */
    private static void seeds(ClientGameTestContext context, TestServerContext server, String head, Allele gene)
    {
        boolean seeded = false;
        for (int kill = 0; kill < 24 && !seeded; kill++)
        {
            server.runCommand("kill @e[type=item]");
            server.runCommand("summon voidheart:" + head + " 0.5 " + CELL + " 52.5 {NoAI:1b}");
            context.waitTicks(2);
            server.runCommand("execute as @p run damage @e[type=voidheart:" + head + ",limit=1] 100000 minecraft:player_attack by @s");
            context.waitTicks(5);
            seeded = server.computeOnServer(minecraft -> !scions(minecraft, HEADS, 4).isEmpty());
        }
        expect(seeded, "no " + head + " left a seed in 24 kills");
        var seeds = server.computeOnServer(minecraft -> scions(minecraft, HEADS, 4));
        expect(seeds.size() == 1 && seeds.getFirst().expressed(gene.locus) == gene, "the " + head + " left " + seeds);
    }

    /** Colonies slain a bell at a time leave a seed by their last one, and never before. */
    private static void colony(ClientGameTestContext context, TestServerContext server)
    {
        boolean seeded = false;
        for (int colony = 0; colony < 24 && !seeded; colony++)
        {
            server.runCommand("kill @e[type=item]");
            context.waitTicks(1);
            seeded = server.computeOnServer(minecraft ->
            {
                var level = minecraft.overworld();
                var head = spawn(minecraft, VoidHeartEntities.COLONY_BELL, 0.5, CELL + 3, 52.5);
                head.grow(level, 4);
                var bells = level.getEntitiesOfClass(ColonyBell.class, new AABB(HEADS).inflate(8), ColonyBell::isAlive);
                expect(bells.size() == 4, "the colony hung " + bells.size() + " bells");
                for (var bell : bells)
                {
                    expect(scions(minecraft, HEADS, 8).isEmpty(), "a bell left a seed with others of its colony hanging");
                    bell.hurtServer(level, level.damageSources().playerAttack(player(minecraft)), 100000);
                    expect(!bell.isAlive(), "a bell outlived the blow");
                }
                return !scions(minecraft, HEADS, 8).isEmpty();
            });
        }
        expect(seeded, "no colony left a seed in 24");
        var seeds = server.computeOnServer(minecraft -> scions(minecraft, HEADS, 8));
        expect(seeds.size() == 1 && seeds.getFirst().expressed(Locus.RIVALRY) == Allele.SYMBIONT, "the colony left " + seeds);
    }

    private static void cutAndCheck(ClientGameTestContext context, TestServerContext server, BlockPos pos, String block, Predicate<Genome> check, String name)
    {
        server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + block);
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(GlebeContent.SICKLE));
            useOn(player, pos);
        });
        context.waitTicks(2);
        var cut = server.computeOnServer(minecraft -> scions(minecraft, pos, 1.5));
        expect(cut.size() == 1, "the sickle gave " + cut.size() + " scions from the " + name);
        expect(check.test(cut.getFirst()), "the " + name + "'s scion lacks its genes: " + cut.getFirst());
        server.runCommand("kill @e[type=item]");
    }

    private static List<Genome> scions(MinecraftServer minecraft, BlockPos pos, double reach)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(reach), item -> item.getItem().is(GlebeContent.SCION))
                .stream().map(item -> ScionItem.genome(item.getItem())).toList();
    }
}
