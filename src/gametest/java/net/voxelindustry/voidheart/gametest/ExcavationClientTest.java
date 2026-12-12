package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.voxelindustry.voidheart.client.screen.AppetiteScreen;
import net.voxelindustry.voidheart.mixin.client.ContainerScreenHoveredSlotAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.sin.DiggingProficiency;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.sin.RavenousBite;
import net.voxelindustry.voidheart.common.content.sin.SinBalance;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteBalance;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetitePayloads;
import net.voxelindustry.voidheart.common.content.sin.appetite.AppetiteUpgrade;
import net.voxelindustry.voidheart.common.content.sin.appetite.Appetites;
import net.voxelindustry.voidheart.common.energy.gnawer.GnawerBlock;
import net.voxelindustry.voidheart.common.energy.gnawer.GnawerContent;
import net.voxelindustry.voidheart.common.energy.gnawer.GnawerTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_FEET;
import static net.voxelindustry.voidheart.gametest.GameTestKit.FLAT_GROUND;
import static net.voxelindustry.voidheart.gametest.GameTestKit.aimFrom;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearArea;
import static net.voxelindustry.voidheart.gametest.GameTestKit.click;
import static net.voxelindustry.voidheart.gametest.GameTestKit.hover;
import static net.voxelindustry.voidheart.gametest.GameTestKit.clearScene;
import static net.voxelindustry.voidheart.gametest.GameTestKit.expect;
import static net.voxelindustry.voidheart.gametest.GameTestKit.freezeTime;
import static net.voxelindustry.voidheart.gametest.GameTestKit.player;
import static net.voxelindustry.voidheart.gametest.GameTestKit.resize;
import static net.voxelindustry.voidheart.gametest.GameTestKit.spawn;
import static net.voxelindustry.voidheart.gametest.GameTestKit.useOn;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitFor;
import static net.voxelindustry.voidheart.gametest.GameTestKit.waitForClient;

/**
 * A Ravenous pickaxe bites into a mixed stone wall for hunger and half the durability, gathers the drops, and leaves dirt, sneaking and starving alone. A Gnawer
 * placed by hand is given a box with two stakes, eats it into a chest with a lent silk touch pickaxe while skipping a block entity and bedrock, then erases
 * a second box, and drops its pickaxe when broken.
 */
public class ExcavationClientTest implements FabricClientGameTest
{
    // The wall the pickaxe bites, its front face at z = WALL_Z
    private static final int      TX     = 20;
    private static final int      WALL_Z = 3;
    private static final BlockPos WALL_MIN = new BlockPos(TX, FLAT_FEET, WALL_Z);
    private static final BlockPos WALL_MAX = new BlockPos(TX + 6, FLAT_FEET + 4, WALL_Z + 6);
    private static final BlockPos BITTEN   = new BlockPos(TX + 3, FLAT_FEET + 2, WALL_Z);

    // The Gnawer, a chest on its west side, and the box east of it from the dirt under the grass to above the stone
    private static final int      GX      = 60;
    private static final BlockPos GNAWER  = new BlockPos(GX, FLAT_FEET, 0);
    private static final BlockPos CHEST   = GNAWER.west();
    private static final BlockPos WELL    = new BlockPos(GX - 3, FLAT_FEET, -4);
    private static final BlockPos BOX_TOP = new BlockPos(GX + 2, FLAT_FEET + 3, -2);
    private static final BlockPos BOX_LOW = new BlockPos(GX + 7, FLAT_GROUND - 2, 3);
    private static final BlockPos INSIDE_CHEST = new BlockPos(GX + 4, FLAT_FEET, 0);
    private static final BlockPos INSIDE_BEDROCK = new BlockPos(GX + 5, FLAT_FEET + 1, 1);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        var hudHidden = context.computeOnClient(minecraft -> minecraft.gui.hud.isHidden());
        try
        {
            runScenes(context);
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
            setHudHidden(context, hudHidden);
        }
    }

    private static void setHudHidden(ClientGameTestContext context, boolean hidden)
    {
        context.runOnClient(minecraft ->
        {
            if (minecraft.gui.hud.isHidden() != hidden)
                minecraft.gui.hud.toggle();
        });
    }

    private static void runScenes(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            // Peaceful never spends exhaustion, so the bite's hunger wouldn't show
        server.runCommand("difficulty easy");
        server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("execute as @a run voidheart research grant all");
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            clearArea(server, TX);
            clearArea(server, GX);

            ravenousBite(context, server);
            biteSparesWhatItShould(context, server);
            hardestBlockSetsTheSwing(context, server);
            toolTooltipAndInlay(context, server);
            appetiteGrows(context, server);
            appetiteScreen(context, server);
            appetiteOuterRing(context, server);
            appetiteLastRing(context, server);
            appetiteScenes(context, server);

            gnawerKeeps(context, server);
            gnawerErases(context, server);
            gnawerChokes(context, server);
            gnawerDropsItsPickaxe(context, server);
            clearScene(server);
        }
    }

    // The Ravenous pickaxe

    private static ItemStack gluttonous(Item item)
    {
        var stack = new ItemStack(item);
        stack.set(VoidHeartDataComponents.SIN, Sin.GLUTTONY);
        return stack;
    }

    private static void buildWall(TestServerContext server)
    {
        server.runCommand("fill " + WALL_MIN.getX() + " " + WALL_MIN.getY() + " " + WALL_MIN.getZ() + " "
                + WALL_MAX.getX() + " " + WALL_MAX.getY() + " " + WALL_MAX.getZ() + " stone");
        // A deepslate column and a tuff band cross the bitten block, so the bite has to take them as one kind
        server.runCommand("fill " + (TX + 4) + " " + WALL_MIN.getY() + " " + WALL_Z + " " + (TX + 4) + " " + WALL_MAX.getY() + " " + (WALL_Z + 6) + " deepslate");
        server.runCommand("fill " + TX + " " + (FLAT_FEET + 1) + " " + WALL_Z + " " + (TX + 6) + " " + (FLAT_FEET + 1) + " " + (WALL_Z + 6) + " tuff");
        // Stone under the wall too, so a swing at foot level would bite into the floor if it could
        server.runCommand("fill " + TX + " " + FLAT_GROUND + " " + (WALL_Z - 2) + " " + (TX + 6) + " " + FLAT_GROUND + " " + (WALL_Z + 6) + " stone");
    }

    private static boolean isAir(MinecraftServer minecraft, BlockPos pos)
    {
        return minecraft.overworld().getBlockState(pos).isAir();
    }

    private static int airIn(MinecraftServer minecraft, BlockPos min, BlockPos max)
    {
        var level = minecraft.overworld();
        var count = 0;
        for (var pos : BlockPos.betweenClosed(min, max))
        {
            if (level.getBlockState(pos).isAir())
                count++;
        }
        return count;
    }

    /**
     * The additive outline from a frozen game and a camera stepping past it, so flicker shows between frames. Each name holds {@code sweep}.
     */
    private static void previewSweep(ClientGameTestContext context, TestServerContext server, String name, double feetX, BlockPos target)
    {
        aimFrom(context, server, feetX, FLAT_FEET, 0.5, target.getX() + 0.5, target.getY() + 0.5, target.getZ());
        context.waitTicks(5);
        context.takeScreenshot(name);
        server.runCommand("tick freeze");
        for (int step = 0; step < 6; step++)
        {
            aimFrom(context, server, feetX - 0.6 + step * 0.24, FLAT_FEET, 0.5 + step * 0.12, target.getX() + 0.5, target.getY() + 0.5, target.getZ(), 2);
            context.takeScreenshot(name + "-sweep-" + step);
        }
        server.runCommand("tick unfreeze");
    }

    private static void holdAndFeed(MinecraftServer minecraft, ItemStack tool, int food, float saturation)
    {
        var player = player(minecraft);
        player.getInventory().clearContent();
        player.getInventory().setItem(0, tool);
        player.getInventory().setSelectedSlot(0);
        player.getFoodData().setFoodLevel(food);
        player.getFoodData().setSaturation(saturation);
        player.setShiftKeyDown(false);
    }

    private static void ravenousBite(ClientGameTestContext context, TestServerContext server)
    {
        buildWall(server);
        server.runCommand("tp @a " + (TX + 3.5) + " " + FLAT_FEET + " 0.5 0 20");
        context.waitTicks(5);

        var stage = 3;
        server.runOnServer(minecraft ->
        {
            DiggingProficiency.set(player(minecraft), SinBalance.STAGE_STARTS[stage - 1] * SinBalance.DIGGING_DEVOTED_POINTS);
            holdAndFeed(minecraft, gluttonous(Items.IRON_PICKAXE), 20, 5);
        });
        var before = server.computeOnServer(minecraft -> DiggingProficiency.points(player(minecraft)));

        previewSweep(context, server, "ravenous-preview-square", TX + 3.5, BITTEN);
        aimFrom(context, server, TX + 3.5, FLAT_FEET, 0.5, BITTEN.getX() + 0.5, BITTEN.getY() + 0.5, BITTEN.getZ());
        setHudHidden(context, true);
        // Mined with a held click, so the face reaches the server the way it does in play. The deepslate in the bite sets the swing's pace
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, 200, "The held click never broke the aimed block", minecraft -> isAir(minecraft, BITTEN));
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.takeScreenshot("ravenous-bite-crumbling");
        context.waitTicks(10);

        var side = 2 * DiggingProficiency.squareRadius(stage) + 1;
        var expected = side * side * DiggingProficiency.squareDepth(stage);
        var eaten = server.computeOnServer(minecraft -> airIn(minecraft, WALL_MIN, WALL_MAX));
        expect(eaten == expected, "Expected the square to eat " + expected + " blocks with the broken one, got " + eaten);

        // A square on the face hit, going straight in and no further
        expect(server.computeOnServer(minecraft -> isAir(minecraft, BITTEN.south(DiggingProficiency.squareDepth(stage) - 1))), "Expected the square's last layer eaten");
        expect(server.computeOnServer(minecraft -> !isAir(minecraft, BITTEN.south(DiggingProficiency.squareDepth(stage)))), "Expected the square to stop at its depth");
        expect(server.computeOnServer(minecraft -> !isAir(minecraft, BITTEN.above(2))), "Expected the square to stop at its radius");

        // The tuff under it and the deepslate beside it go in the same bite
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(BITTEN.below()).isAir()), "Expected the tuff under the broken stone bitten");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(BITTEN.east()).isAir()), "Expected the deepslate beside the broken stone bitten");

        // The struck block wears it fully, the bitten ones half as much, rounded down
        var damage = server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getDamageValue());
        var wear = 1 + (expected - 1) / SinBalance.DIGGING_BLOCKS_PER_WEAR;
        expect(damage == wear, "Expected the bite to wear the pickaxe by " + wear + ", got damage " + damage);

        var saturation = server.computeOnServer(minecraft -> player(minecraft).getFoodData().getSaturationLevel());
        expect(saturation < 5, "Expected the bite to eat into saturation, still at " + saturation);

        var after = server.computeOnServer(minecraft -> DiggingProficiency.points(player(minecraft)));
        expect(after > before, "Expected digging proficiency to grow, stayed at " + after);

        // Every drop gathered where the first block broke
        var drops = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var around = new AABB(BITTEN).inflate(1, 4, 1);
            var near = 0;
            var all = 0;
            for (var item : level.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(WALL_MIN, WALL_MAX).inflate(4)))
            {
                all += item.getItem().getCount();
                if (around.contains(item.position()))
                    near += item.getItem().getCount();
            }
            return new int[]{near, all};
        });
        expect(drops[1] == expected && drops[0] == expected, "Expected all " + expected + " drops gathered at the broken block, got " + drops[0] + " of " + drops[1]);

        // A swing at foot level never bites into the floor
        var foot = new BlockPos(TX + 1, FLAT_FEET, WALL_Z);
        aimFrom(context, server, TX + 1.5, FLAT_FEET, 0.5, foot.getX() + 0.5, foot.getY() + 0.5, foot.getZ());
        server.runOnServer(minecraft ->
        {
            player(minecraft).getFoodData().setFoodLevel(20);
            player(minecraft).gameMode.destroyBlock(foot);
        });
        context.waitTicks(8);
        expect(server.computeOnServer(minecraft -> isAir(minecraft, foot.above()) && isAir(minecraft, foot.west().south())), "Expected the foot-level square eaten");
        expect(server.computeOnServer(minecraft -> !isAir(minecraft, foot.below()) && !isAir(minecraft, foot.below().south())), "Expected the floor under the feet left whole");

        context.waitTicks(10);
        context.takeScreenshot("ravenous-bite-hole");
        setHudHidden(context, false);
        clearScene(server);
    }

    private static void biteSparesWhatItShould(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, TX);
        buildWall(server);
        context.waitTicks(2);

        // Sneaking breaks a single block
        server.runOnServer(minecraft ->
        {
            holdAndFeed(minecraft, gluttonous(Items.IRON_PICKAXE), 20, 5);
            player(minecraft).setShiftKeyDown(true);
            player(minecraft).gameMode.destroyBlock(BITTEN);
        });
        context.waitTicks(8);
        var sneaking = server.computeOnServer(minecraft -> airIn(minecraft, WALL_MIN, WALL_MAX));
        expect(sneaking == 1, "Expected a sneaking player to break one block, got " + sneaking);

        // An ore takes its vein, through an edge, and none of the stone around it
        var ore = new BlockPos(TX + 5, FLAT_FEET + 3, WALL_Z);
        var veinNext = ore.south();
        var veinEdge = veinNext.above().east();
        for (var pos : List.of(ore, veinNext, veinEdge))
            server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " iron_ore");
        server.runOnServer(minecraft -> holdAndFeed(minecraft, gluttonous(Items.IRON_PICKAXE), 20, 5));
        aimFrom(context, server, TX + 5.5, FLAT_FEET, 0.5, ore.getX() + 0.5, ore.getY() + 0.5, ore.getZ());
        previewSweep(context, server, "ravenous-preview-vein", TX + 5.5, ore);
        server.runOnServer(minecraft -> player(minecraft).gameMode.destroyBlock(ore));
        context.waitTicks(8);
        expect(server.computeOnServer(minecraft -> isAir(minecraft, veinNext) && isAir(minecraft, veinEdge)), "Expected the ore's vein eaten");
        var vein = server.computeOnServer(minecraft -> airIn(minecraft, WALL_MIN, WALL_MAX));
        expect(vein == 4, "Expected the vein to take only its three ores, got " + (vein - 1) + " blocks");

        // A starved player gets no bite
        server.runOnServer(minecraft ->
        {
            holdAndFeed(minecraft, gluttonous(Items.IRON_PICKAXE), 0, 0);
            player(minecraft).gameMode.destroyBlock(BITTEN.east(2));
        });
        context.waitTicks(8);
        var starved = server.computeOnServer(minecraft -> airIn(minecraft, WALL_MIN, WALL_MAX));
        expect(starved == 5, "Expected a starved player to break one more block, got " + (starved - 4));

        // A plain pickaxe never bites
        server.runOnServer(minecraft ->
        {
            holdAndFeed(minecraft, new ItemStack(Items.IRON_PICKAXE), 20, 5);
            player(minecraft).gameMode.destroyBlock(BITTEN.west(2));
        });
        context.waitTicks(8);
        var plain = server.computeOnServer(minecraft -> airIn(minecraft, WALL_MIN, WALL_MAX));
        expect(plain == 6, "Expected a plain pickaxe to break one more block, got " + (plain - 5));

        // A pickaxe doesn't bite dirt, which it isn't made for
        var dirtMin = new BlockPos(TX - 8, FLAT_FEET, WALL_Z);
        var dirtMax = dirtMin.offset(4, 3, 4);
        server.runCommand("fill " + dirtMin.getX() + " " + dirtMin.getY() + " " + dirtMin.getZ() + " " + dirtMax.getX() + " " + dirtMax.getY() + " " + dirtMax.getZ() + " dirt");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            holdAndFeed(minecraft, gluttonous(Items.IRON_PICKAXE), 20, 5);
            player(minecraft).gameMode.destroyBlock(dirtMin.offset(2, 1, 0));
        });
        context.waitTicks(8);
        var dirt = server.computeOnServer(minecraft -> airIn(minecraft, dirtMin, dirtMax));
        expect(dirt == 1, "Expected a pickaxe to break a single dirt block, got " + dirt);

        // A shovel bites it
        aimFrom(context, server, dirtMin.getX() + 2.5, FLAT_FEET, 0.5, dirtMin.getX() + 2.5, FLAT_FEET + 2.5, dirtMin.getZ());
        server.runOnServer(minecraft ->
        {
            holdAndFeed(minecraft, gluttonous(Items.IRON_SHOVEL), 20, 5);
            player(minecraft).gameMode.destroyBlock(dirtMin.offset(2, 2, 0));
        });
        context.waitTicks(8);
        var shovelled = server.computeOnServer(minecraft -> airIn(minecraft, dirtMin, dirtMax));
        expect(shovelled > 2, "Expected a Ravenous shovel to bite into dirt, got " + (shovelled - 1) + " blocks");

        server.runOnServer(minecraft -> player(minecraft).setShiftKeyDown(false));
        clearScene(server);
    }

    /**
     * Stone struck beside obsidian breaks no faster than the obsidian would, on the client that mines and on the server that checks the break, and the bite
     * then eats the obsidian with it. A plain pickaxe still breaks the stone at the stone's pace.
     */
    private static void hardestBlockSetsTheSwing(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, TX);
        buildWall(server);
        var obsidian = BITTEN.east();
        server.runCommand("setblock " + obsidian.getX() + " " + obsidian.getY() + " " + obsidian.getZ() + " obsidian");
        server.runOnServer(minecraft -> holdAndFeed(minecraft, new ItemStack(Items.DIAMOND_PICKAXE), 20, 5));
        aimFrom(context, server, TX + 3.5, FLAT_FEET, 0.5, BITTEN.getX() + 0.5, BITTEN.getY() + 0.5, BITTEN.getZ());

        // Per tick of mining: the stone, then the obsidian
        var plain = context.computeOnClient(minecraft -> progress(minecraft.player, minecraft.level, obsidian));
        expect(plain[0] > plain[1] * 5, "Expected a plain pickaxe to break stone far faster than obsidian, got " + plain[0] + " and " + plain[1]);

        server.runOnServer(minecraft -> holdAndFeed(minecraft, gluttonous(Items.DIAMOND_PICKAXE), 20, 5));
        context.waitTicks(3);
        var client = context.computeOnClient(minecraft -> progress(minecraft.player, minecraft.level, obsidian));
        var checked = server.computeOnServer(minecraft -> progress(player(minecraft), minecraft.overworld(), obsidian));
        expect(Math.abs(client[0] - client[1]) < 1e-6, "Expected the client to mine the stone at the obsidian's pace, got " + client[0] + " and " + client[1]);
        expect(Math.abs(checked[0] - checked[1]) < 1e-6, "Expected the server to check the stone at the obsidian's pace, got " + checked[0] + " and " + checked[1]);

        var ticks = (int) Math.ceil(1 / client[1]);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(ticks / 2);
        expect(server.computeOnServer(minecraft -> !isAir(minecraft, BITTEN)), "Expected the stone to hold out half the obsidian's time, " + ticks + " ticks");
        waitFor(context, server, ticks + 60, "The held click never broke the stone beside the obsidian", minecraft -> isAir(minecraft, BITTEN));
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(10);
        expect(server.computeOnServer(minecraft -> isAir(minecraft, obsidian)), "Expected the bite to eat the obsidian it waited on");
        clearScene(server);
    }

    // The appetite

    /** Full food and saturation and no exhaustion, so what a bite spends can be read back whole. */
    private static void resetFood(MinecraftServer minecraft)
    {
        var food = new CompoundTag();
        food.putInt("foodLevel", 20);
        food.putFloat("foodSaturationLevel", 20);
        food.putFloat("foodExhaustionLevel", 0);
        player(minecraft).getFoodData().readAdditionalSaveData(TagValueInput.create(ProblemReporter.DISCARDING, minecraft.registryAccess(), food));
    }

    /** The exhaustion spent since {@link #resetFood}, saturation included. */
    private static float spent(MinecraftServer minecraft)
    {
        var output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        var food = player(minecraft).getFoodData();
        food.addAdditionalSaveData(output);
        return (20 - food.getSaturationLevel()) * 4 + output.buildResult().getFloatOr("foodExhaustionLevel", 0);
    }

    /** Bites the wall, rebuilt, from where the first scene stood, and gives what it spent. */
    private static float biteWall(ClientGameTestContext context, TestServerContext server)
    {
        buildWall(server);
        aimFrom(context, server, TX + 3.5, FLAT_FEET, 0.5, BITTEN.getX() + 0.5, BITTEN.getY() + 0.5, BITTEN.getZ());
        server.runOnServer(minecraft ->
        {
            resetFood(minecraft);
            player(minecraft).gameMode.destroyBlock(BITTEN);
        });
        waitFor(context, server, 100, "The bite never finished", minecraft -> isAir(minecraft, BITTEN.south(DiggingProficiency.squareDepth(3) - 1)));
        context.waitTicks(4);
        return server.computeOnServer(ExcavationClientTest::spent);
    }

    private static void appetite(TestServerContext server, String command)
    {
        server.runCommand("execute as @a run voidheart sin appetite " + command);
    }

    private static boolean held(MinecraftServer minecraft, AppetiteUpgrade upgrade)
    {
        return Appetites.has(player(minecraft).getMainHandItem(), upgrade);
    }

    private static List<String> tooltip(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> minecraft.player.getMainHandItem()
                .getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL).stream().map(Component::getString).toList());
    }

    private static Mob boxedZombie(TestServerContext server, int x, int z)
    {
        server.runCommand("fill " + (x - 1) + " " + FLAT_FEET + " " + (z - 1) + " " + (x + 1) + " " + (FLAT_FEET + 3) + " " + (z + 1) + " stone hollow");
        return server.computeOnServer(minecraft ->
        {
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, x + 0.5, FLAT_FEET + 1, z + 0.5);
            zombie.setPersistenceRequired();
            return zombie;
        });
    }

    /**
     * Blocks eaten feed the tool until it can take an upgrade, which then changes the bite: Lean appetite spends less hunger, Gold hunger mends on gold
     * ore, Tempered spares durability like a level of Unbreaking, and Chewing carries, paid with the first, calls hostile mobs within reach.
     */
    private static void appetiteGrows(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a " + (TX + 3.5) + " " + FLAT_FEET + " 0.5 0 20");
        server.runOnServer(minecraft -> holdAndFeed(minecraft, gluttonous(Items.NETHERITE_PICKAXE), 20, 20));
        context.waitTicks(5);

        // Just short of the first upgrade, then a real bite crosses it
        appetite(server, "feed " + (AppetiteBalance.UPGRADE_HARDNESS[0] - 1));
        expect(server.computeOnServer(minecraft -> !Appetites.of(player(minecraft).getMainHandItem()).hungry()), "Expected no upgrade earned before the bite");
        biteWall(context, server);
        var fed = server.computeOnServer(minecraft -> Appetites.of(player(minecraft).getMainHandItem()));
        expect(fed.eaten() > AppetiteBalance.UPGRADE_HARDNESS[0] && fed.earned() == 1, "Expected the bite to earn the first upgrade, got " + fed);
        // The swing feeds once, by the deepslate that paced it, mined by a netherite pickaxe in 10 ticks and the wait of 5 against an iron one's 15 and the
        // wait: 3 * 15 / 20, however many blocks the bite took
        float grown = fed.eaten() - (AppetiteBalance.UPGRADE_HARDNESS[0] - 1);
        expect(Math.abs(grown - 2.25F) < 0.01F, "Expected the bite to feed one swing paced by deepslate, 2.25, fed " + grown);
        var plain = biteWall(context, server);
        expect(tooltip(context).contains("It hungers for more. Right-click it in your inventory."), "Expected the hungry line, got " + tooltip(context));

        // Lean appetite: the same bite spends a quarter less
        appetite(server, "take lean_appetite");
        expect(server.computeOnServer(minecraft -> held(minecraft, AppetiteUpgrade.LEAN_APPETITE)), "Expected Lean appetite taken");
        var lean = biteWall(context, server);
        var ratio = lean / plain;
        expect(Math.abs(ratio - AppetiteBalance.LEAN_EXHAUSTION) < 0.03, "Expected the lean bite to spend " + AppetiteBalance.LEAN_EXHAUSTION + " of the plain one, spent " + lean + " against " + plain);

        // Nothing more to take until it eats more
        appetite(server, "take gold_hunger");
        expect(server.computeOnServer(minecraft -> !held(minecraft, AppetiteUpgrade.GOLD_HUNGER)), "Expected Gold hunger refused before it is earned");
        var lines = tooltip(context);
        expect(lines.contains("It eats on less of your hunger."), "Expected Lean appetite's lore, got " + lines);
        expect(lines.contains("Its chewing carries, and what hears it comes."), "Expected the first price's lore, got " + lines);
        expect(!lines.contains("It hungers for more. Right-click it in your inventory."), "Expected no hungry line with nothing to take, got " + lines);

        // Hungry again: sparks in the slots and from the hand
        appetite(server, "feed " + (AppetiteBalance.UPGRADE_HARDNESS[1] - AppetiteBalance.UPGRADE_HARDNESS[0]));
        context.waitTicks(2);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        // A burst every 1.5 s, so shots a fifth of a second apart cover one whole
        for (int shot = 0; shot < 8; shot++)
        {
            context.waitTicks(4);
            context.takeScreenshot("ravenous-appetite-sparks-inventory-" + shot);
        }
        context.setScreen(() -> null);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        aimFrom(context, server, TX + 3.5, FLAT_FEET, 0.5, TX + 3.5, FLAT_FEET + 1, -6);
        for (int shot = 0; shot < 4; shot++)
        {
            context.waitTicks(8);
            context.takeScreenshot("ravenous-appetite-sparks-hand-" + shot);
        }
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

        // Ring 2 is not open, nor built
        appetite(server, "take sealing_maw");
        expect(server.computeOnServer(minecraft -> !held(minecraft, AppetiteUpgrade.SEALING_MAW)), "Expected a ring 2 upgrade refused");

        // Gold hunger mends on gold ore, more than the break wears
        appetite(server, "take gold_hunger");
        expect(server.computeOnServer(minecraft -> held(minecraft, AppetiteUpgrade.GOLD_HUNGER)), "Expected Gold hunger taken");
        var gold = new BlockPos(TX - 4, FLAT_FEET, 6);
        server.runCommand("setblock " + gold.getX() + " " + gold.getY() + " " + gold.getZ() + " gold_ore");
        server.runOnServer(minecraft ->
        {
            player(minecraft).getMainHandItem().setDamageValue(100);
            player(minecraft).gameMode.destroyBlock(gold);
        });
        context.waitTicks(4);
        var mended = server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getDamageValue());
        expect(mended == 100 + 1 - AppetiteBalance.GOLD_MEND, "Expected gold ore to mend the pickaxe to " + (100 + 1 - AppetiteBalance.GOLD_MEND) + ", got " + mended);

        // Chewing carries: a zombie boxed in within reach comes for the wielder, one past it doesn't
        var near = boxedZombie(server, TX + 3, -10);
        var far = boxedZombie(server, TX + 3, -18);
        context.waitTicks(20);
        expect(server.computeOnServer(minecraft -> near.getTarget() == null && far.getTarget() == null), "Expected the boxed zombies blind to the player before the bite");
        biteWall(context, server);
        expect(server.computeOnServer(minecraft -> near.getTarget() == player(minecraft)), "Expected the bite to call the zombie within reach");
        expect(server.computeOnServer(minecraft -> far.getTarget() == null), "Expected the zombie out of reach left alone");
        clearScene(server);

        // Tempered spares as one level of Unbreaking: half the points with none
        appetite(server, "feed " + AppetiteBalance.UPGRADE_HARDNESS[2]);
        appetite(server, "take tempered");
        expect(server.computeOnServer(minecraft -> held(minecraft, AppetiteUpgrade.TEMPERED)), "Expected Tempered taken");
        var hits = 400;
        var worn = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            var tool = player.getMainHandItem();
            tool.setDamageValue(0);
            for (int hit = 0; hit < hits; hit++)
                tool.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
            return tool.getDamageValue();
        });
        // About 200 kept, 10 either way, so this bound is eight of those from a correct roll
        expect(worn > hits * 0.3 && worn < hits * 0.7, "Expected Tempered to let about half of " + hits + " points through, let " + worn);
        appetite(server, "clear");
    }

    private static AppetiteScreen appetiteScreen(Minecraft minecraft)
    {
        return (AppetiteScreen) minecraft.gui.screen();
    }

    /** The middle of the appetite's slot for a hotbar slot of the player's inventory, under its rings. */
    private static int[] hotbarSlot(ClientGameTestContext context, int hotbar)
    {
        return context.computeOnClient(minecraft ->
        {
            var screen = appetiteScreen(minecraft);
            var accessor = (ContainerScreenHoveredSlotAccessor) screen;
            var slot = screen.getMenu().getSlot(27 + hotbar);
            return new int[]{accessor.voidheart$leftPos() + slot.x + 8, accessor.voidheart$topPos() + slot.y + 8};
        });
    }

    /** Opens the appetite of the tool in a slot as a right click on it would, waiting for the server to open its menu. */
    private static void openAppetite(ClientGameTestContext context, int slot)
    {
        context.runOnClient(minecraft -> ClientPlayNetworking.send(new AppetitePayloads.Open(slot)));
        waitForClient(context, 40, "Expected the appetite of slot " + slot + " to open", minecraft -> minecraft.gui.screen() instanceof AppetiteScreen screen && screen.slot() == slot);
        context.waitTicks(2);
    }

    /** Clicks the plate taking the held upgrade, as a player would. */
    private static void clickTake(ClientGameTestContext context)
    {
        var plate = context.computeOnClient(minecraft -> appetiteScreen(minecraft).takePlate());
        expect(plate != null, "Expected the take plate shown under the held upgrade");
        click(context, plate);
    }

    private static int[] nodeAt(ClientGameTestContext context, AppetiteUpgrade upgrade)
    {
        return context.computeOnClient(minecraft -> new int[]{appetiteScreen(minecraft).nodeX(upgrade), appetiteScreen(minecraft).nodeY(upgrade)});
    }

    /**
     * Right-clicking a Ravenous tool in the inventory opens its appetite above the inventory, leaving the tool in its slot. A node clicked holds it on the
     * tablet, whose plate takes it: twice when it adds a price, once otherwise. A right click on another Ravenous tool there turns the appetite to it, and
     * escape closes it.
     */
    private static void appetiteScreen(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            holdAndFeed(minecraft, gluttonous(Items.NETHERITE_PICKAXE), 20, 20);
            // Another Ravenous tool to look over under it
            player(minecraft).getInventory().setItem(1, gluttonous(Items.DIAMOND_SHOVEL));
        });
        appetite(server, "feed " + AppetiteBalance.UPGRADE_HARDNESS[0]);
        context.waitTicks(3);

        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(3);
        var slot = context.computeOnClient(minecraft ->
        {
            var screen = (InventoryScreen) minecraft.gui.screen();
            var accessor = (ContainerScreenHoveredSlotAccessor) screen;
            var hotbar = screen.getMenu().getSlot(36);
            return new int[]{accessor.voidheart$leftPos() + hotbar.x + 8, accessor.voidheart$topPos() + hotbar.y + 8};
        });
        hover(context, slot);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitForClient(context, 40, "Expected a right click on the tool to open its appetite", minecraft -> minecraft.gui.screen() instanceof AppetiteScreen);
        context.waitTicks(2);
        expect(context.computeOnClient(minecraft -> minecraft.player.containerMenu.getCarried().isEmpty()), "Expected the tool left in its slot, not on the cursor");
        expect(server.computeOnServer(minecraft -> RavenousBite.bites(player(minecraft).getInventory().getItem(0))), "Expected the server to leave the tool in its slot");
        hover(context, new int[]{2, 2});
        context.takeScreenshot("appetite-screen-first");
        expect(context.computeOnClient(minecraft ->
        {
            var screen = appetiteScreen(minecraft);
            var accessor = (ContainerScreenHoveredSlotAccessor) screen;
            return accessor.voidheart$leftPos() >= 0 && accessor.voidheart$topPos() >= 0 && accessor.voidheart$leftPos() + accessor.voidheart$imageWidth() <= screen.width
                   && accessor.voidheart$topPos() + 228 <= screen.height;
        }), "Expected the appetite and the inventory under it to fit the window");

        // The first of a ring names its price on the first press and takes on the second
        click(context, nodeAt(context, AppetiteUpgrade.LEAN_APPETITE));
        expect(context.computeOnClient(minecraft -> appetiteScreen(minecraft).pinned() == AppetiteUpgrade.LEAN_APPETITE), "Expected a click to hold Lean appetite's tablet");
        hover(context, new int[]{2, 2});
        context.takeScreenshot("appetite-screen-pinned");
        clickTake(context);
        context.waitTicks(4);
        expect(context.computeOnClient(minecraft -> appetiteScreen(minecraft).armed()), "Expected the first press to name the price");
        expect(server.computeOnServer(minecraft -> !held(minecraft, AppetiteUpgrade.LEAN_APPETITE)), "Expected nothing taken on the first press");
        context.takeScreenshot("appetite-screen-price-named");
        clickTake(context);
        waitFor(context, server, 20, "Expected the second press to take Lean appetite", minecraft -> held(minecraft, AppetiteUpgrade.LEAN_APPETITE));
        context.waitTicks(4);
        context.takeScreenshot("appetite-screen-taken");

        // Fed again, Gold hunger adds no price, so one press takes it
        appetite(server, "feed " + (AppetiteBalance.UPGRADE_HARDNESS[1] - AppetiteBalance.UPGRADE_HARDNESS[0]));
        context.waitTicks(4);
        click(context, nodeAt(context, AppetiteUpgrade.GOLD_HUNGER));
        clickTake(context);
        waitFor(context, server, 20, "Expected one press to take Gold hunger", minecraft -> held(minecraft, AppetiteUpgrade.GOLD_HUNGER));
        context.waitTicks(4);
        hover(context, nodeAt(context, AppetiteUpgrade.TEMPERED));
        context.takeScreenshot("appetite-screen-lacking");
        hover(context, nodeAt(context, AppetiteUpgrade.SECOND_MOUTH));
        context.takeScreenshot("appetite-screen-shadow");
        var scale = context.computeOnClient(minecraft -> minecraft.options.guiScale().get());
        var width = context.computeOnClient(minecraft -> minecraft.getWindow().getScreenWidth());
        var height = context.computeOnClient(minecraft -> minecraft.getWindow().getScreenHeight());
        try
        {
            resize(context, 1920, 1080, 3);
            hover(context, nodeAt(context, AppetiteUpgrade.TEMPERED));
            context.takeScreenshot("appetite-screen-large");
            resize(context, 640, 360, 2);
            hover(context, nodeAt(context, AppetiteUpgrade.TEMPERED));
            context.takeScreenshot("appetite-screen-small");
        }
        finally
        {
            resize(context, width, height, scale);
        }

        // The inventory under it stays in use: hovering the other tool shows it, and a right click on it turns the appetite to it
        hover(context, hotbarSlot(context, 1));
        context.takeScreenshot("appetite-screen-compare");
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitForClient(context, 40, "Expected a right click on the other tool to turn the appetite to it",
                minecraft -> minecraft.gui.screen() instanceof AppetiteScreen screen && screen.slot() == 1);
        context.waitTicks(2);
        expect(context.computeOnClient(minecraft -> minecraft.player.containerMenu.getCarried().isEmpty()), "Expected the other tool left in its slot");
        hover(context, new int[]{2, 2});
        context.takeScreenshot("appetite-screen-turned");
        hover(context, hotbarSlot(context, 0));
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        waitForClient(context, 40, "Expected a right click on the first tool to turn the appetite back",
                minecraft -> minecraft.gui.screen() instanceof AppetiteScreen screen && screen.slot() == 0);

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        expect(context.computeOnClient(minecraft -> minecraft.gui.screen() == null), "Expected escape to close the appetite");
        expect(server.computeOnServer(minecraft -> RavenousBite.bites(player(minecraft).getInventory().getItem(0))
                                                   && RavenousBite.bites(player(minecraft).getInventory().getItem(1))), "Expected both tools still in their slots");
        context.setScreen(() -> null);
        appetite(server, "clear");
    }

    /** A wall of one block around the bitten one, wider and deeper than a stage 3 square, so what lies behind its walls is buried. */
    private static void solidWall(TestServerContext server, String block)
    {
        server.runCommand("fill " + (TX - 3) + " " + FLAT_FEET + " " + WALL_Z + " " + (TX + 9) + " " + (FLAT_FEET + 6) + " " + (WALL_Z + 8) + " " + block);
    }

    private static void setBlock(TestServerContext server, BlockPos pos, String block)
    {
        server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " " + block);
    }

    private static String blockAt(MinecraftServer minecraft, BlockPos pos)
    {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(minecraft.overworld().getBlockState(pos).getBlock()).getPath();
    }

    /** Bites the solid wall at stage 3, as the first scene does, and waits for the bite to finish. */
    private static void biteSolid(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, TX + 3.5, FLAT_FEET, 0.5, BITTEN.getX() + 0.5, BITTEN.getY() + 0.5, BITTEN.getZ());
        server.runOnServer(minecraft ->
        {
            DiggingProficiency.set(player(minecraft), SinBalance.STAGE_STARTS[2] * SinBalance.DIGGING_DEVOTED_POINTS);
            resetFood(minecraft);
            player(minecraft).gameMode.destroyBlock(BITTEN);
        });
        waitFor(context, server, 100, "The bite never finished", minecraft -> isAir(minecraft, BITTEN.south(DiggingProficiency.squareDepth(3) - 1)));
        context.waitTicks(4);
    }

    private static int eat(TestServerContext server, net.minecraft.world.item.Item food)
    {
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getFoodData().setFoodLevel(4);
            player.getFoodData().setSaturation(0);
            new ItemStack(food).finishUsingItem(player.level(), player);
            return player.getFoodData().getFoodLevel() - 4;
        });
    }

    /**
     * Ring 2, opened by two of ring 1 with Loyal Tools known: Sealing maw stops water and lava around a bite with cobblestone, or cobbled deepslate where
     * it took deepslate; Ore scent shows the buried ores behind a square bite's walls; and Picky eater, its price, halves plain food.
     */
    private static void appetiteOuterRing(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a " + (TX + 3.5) + " " + FLAT_FEET + " 0.5 0 20");
        server.runOnServer(minecraft -> holdAndFeed(minecraft, gluttonous(Items.NETHERITE_PICKAXE), 20, 20));
        appetite(server, "feed " + AppetiteBalance.UPGRADE_HARDNESS[3]);
        appetite(server, "take sealing_maw");
        expect(server.computeOnServer(minecraft -> !held(minecraft, AppetiteUpgrade.SEALING_MAW)), "Expected ring 2 shut before two of ring 1");
        appetite(server, "take lean_appetite");
        appetite(server, "take tempered");
        appetite(server, "take sealing_maw");
        expect(server.computeOnServer(minecraft -> held(minecraft, AppetiteUpgrade.SEALING_MAW)), "Expected Sealing maw taken once ring 2 opened");

        // Water behind the back face and lava beside a wall, in plain stone, then in deepslate
        int depth = DiggingProficiency.squareDepth(3);
        var behind = BITTEN.south(depth);
        var beside = BITTEN.east(DiggingProficiency.squareRadius(3) + 1).south(1);
        for (var kind : new String[]{"stone", "deepslate"})
        {
            solidWall(server, kind);
            setBlock(server, behind, "water");
            setBlock(server, beside, "lava");
            biteSolid(context, server);
            var expected = kind.equals("stone") ? "cobblestone" : "cobbled_deepslate";
            var sealed = server.computeOnServer(minecraft -> new String[]{blockAt(minecraft, behind), blockAt(minecraft, beside)});
            expect(sealed[0].equals(expected) && sealed[1].equals(expected), "Expected the water and lava around a bite in " + kind + " sealed with " + expected
                    + ", got " + sealed[0] + " and " + sealed[1]);
        }

        // Without it, the same water pours in
        appetite(server, "clear");
        appetite(server, "feed " + AppetiteBalance.UPGRADE_HARDNESS[3]);
        appetite(server, "take lean_appetite");
        appetite(server, "take tempered");
        solidWall(server, "stone");
        setBlock(server, behind, "water");
        biteSolid(context, server);
        expect(server.computeOnServer(minecraft -> blockAt(minecraft, behind).equals("water")), "Expected the water left alone without Sealing maw");

        // Ore scent: the buried ore behind and beside the bite, not the one the bite lays bare nor one past reach
        appetite(server, "take ore_scent");
        expect(server.computeOnServer(minecraft -> held(minecraft, AppetiteUpgrade.ORE_SCENT)), "Expected Ore scent taken");
        solidWall(server, "stone");
        setBlock(server, BITTEN.south(depth + 1), "diamond_ore");
        setBlock(server, BITTEN.east(3).below().south(1), "gold_ore");
        setBlock(server, BITTEN.west(2), "iron_ore");
        setBlock(server, BITTEN.south(depth + AppetiteBalance.SCENT_REACH + 1), "emerald_ore");
        context.runOnClient(minecraft -> net.voxelindustry.voidheart.client.render.sin.OreScentRender.clear());
        biteSolid(context, server);
        waitForClient(context, 20, "Expected the scent to reach the client", minecraft -> net.voxelindustry.voidheart.client.render.sin.OreScentRender.shown() > 0);
        var shown = context.computeOnClient(minecraft -> net.voxelindustry.voidheart.client.render.sin.OreScentRender.shown());
        var shownAt = context.computeOnClient(minecraft -> net.voxelindustry.voidheart.client.render.sin.OreScentRender.shownAt());
        expect(shownAt.contains(BITTEN.south(depth + 1)) && shownAt.contains(BITTEN.east(3).below().south(1)) && shown == 2,
                "Expected the two buried ores in reach scented, " + BITTEN.south(depth + 1) + " and " + BITTEN.east(3).below().south(1) + ", got " + shownAt);
        context.waitTicks(10);
        context.takeScreenshot("appetite-ore-scent");
        aimFrom(context, server, TX + 3.5, FLAT_FEET, WALL_Z + 1.5, TX + 6.5, FLAT_FEET + 1.5, WALL_Z + 4);
        context.takeScreenshot("appetite-ore-scent-inside");
        context.waitTicks(AppetiteBalance.SCENT_TICKS);
        expect(context.computeOnClient(minecraft -> net.voxelindustry.voidheart.client.render.sin.OreScentRender.shown() == 0), "Expected the scent to fade");

        // Picky eater, paid with ring 2: bread feeds half from the hotbar, a golden carrot in full, and bread in full once the tool leaves the hotbar
        int bread = eat(server, Items.BREAD);
        int carrot = eat(server, Items.GOLDEN_CARROT);
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.setItem(9, inventory.getItem(0));
            inventory.setItem(0, ItemStack.EMPTY);
        });
        int unhindered = eat(server, Items.BREAD);
        expect(bread == 2 && carrot == 6 && unhindered == 5, "Expected bread to feed 2, a golden carrot 6 and bread away from the tool 5, got " + bread + ", "
                + carrot + " and " + unhindered);
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        clearScene(server);
    }

    /** A long stone wall for the second mouth to tunnel into, deeper than it reaches. */
    private static void tunnelWall(TestServerContext server)
    {
        server.runCommand("fill " + TX + " " + FLAT_FEET + " " + WALL_Z + " " + (TX + 6) + " " + (FLAT_FEET + 5) + " " + (WALL_Z + AppetiteBalance.MOUTH_REACH + 6)
                + " stone");
    }

    /**
     * The outer upgrades' tablets hold a plate that plays their scene over the rings, on its own tab of Loyal Tools' scenes; escape closes the scene
     * before the screen.
     */
    private static void appetiteScenes(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> holdAndFeed(minecraft, gluttonous(Items.NETHERITE_PICKAXE), 20, 20));
        context.waitTicks(3);
        openAppetite(context, 0);

        context.runOnClient(minecraft -> appetiteScreen(minecraft).pin(AppetiteUpgrade.TEMPERED));
        context.waitTicks(2);
        expect(context.computeOnClient(minecraft -> appetiteScreen(minecraft).watchPlate() == null), "Expected no scene plate for an inner upgrade");

        String[] names = {"sealing", "scent", "mouth"};
        AppetiteUpgrade[] upgrades = {AppetiteUpgrade.SEALING_MAW, AppetiteUpgrade.ORE_SCENT, AppetiteUpgrade.SECOND_MOUTH};
        int[][] moments = {{1, 24}, {1, 50}, {1, 40}};
        for (int index = 0; index < upgrades.length; index++)
        {
            var upgrade = upgrades[index];
            context.runOnClient(minecraft -> appetiteScreen(minecraft).pin(upgrade));
            context.waitTicks(2);
            var plate = context.computeOnClient(minecraft -> appetiteScreen(minecraft).watchPlate());
            expect(plate != null, "Expected a scene plate on " + upgrade + "'s tablet");
            if (index == 0)
            {
                hover(context, plate);
                context.takeScreenshot("appetite-scene-plate");
            }
            click(context, plate);
            context.waitTicks(3);
            int shown = index;
            expect(context.computeOnClient(minecraft -> appetiteScreen(minecraft).watchedScene() == shown), "Expected " + upgrade + "'s plate to open its own scene");
            hover(context, new int[]{2, 2});
            int steps = context.computeOnClient(minecraft -> appetiteScreen(minecraft).sceneSteps());
            for (int step = 0; step < steps; step++)
            {
                int held = step;
                context.runOnClient(minecraft -> appetiteScreen(minecraft).holdScene(held));
                context.waitTicks(2);
                context.takeScreenshot("appetite-scene-" + names[index] + "-step" + step);
            }
            int[] moment = moments[index];
            context.runOnClient(minecraft -> appetiteScreen(minecraft).holdScene(moment[0], moment[1]));
            context.waitTicks(2);
            context.takeScreenshot("appetite-scene-" + names[index] + "-moment");

            context.getInput().pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(3);
            expect(context.computeOnClient(minecraft -> minecraft.gui.screen() instanceof AppetiteScreen screen && !screen.watching()),
                    "Expected escape to close the scene and leave the appetite open");
        }

        context.getInput().pressKey(InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        expect(context.computeOnClient(minecraft -> minecraft.gui.screen() == null), "Expected a second escape to close the appetite");
    }

    /**
     * Ring 3: with the attack held into the hole, the second mouth bites layer after layer on its own as far as it reaches from the face first struck,
     * and stops when the attack is let go. Its price, It eats you, lets a starved wielder bite on, paying with their health.
     */
    private static void appetiteLastRing(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a " + (TX + 3.5) + " " + FLAT_FEET + " 0.5 0 20");
        server.runOnServer(minecraft ->
        {
            holdAndFeed(minecraft, gluttonous(Items.NETHERITE_PICKAXE), 20, 20);
            DiggingProficiency.set(player(minecraft), SinBalance.STAGE_STARTS[2] * SinBalance.DIGGING_DEVOTED_POINTS);
        });
        appetite(server, "feed " + AppetiteBalance.UPGRADE_HARDNESS[5]);
        for (var upgrade : new String[]{"lean_appetite", "tempered", "sealing_maw", "second_mouth", "ore_scent", "second_mouth"})
            appetite(server, "take " + upgrade);
        expect(server.computeOnServer(minecraft -> held(minecraft, AppetiteUpgrade.SECOND_MOUTH)), "Expected Second mouth taken once ring 2 was whole");

        int depth = DiggingProficiency.squareDepth(3);
        int reach = AppetiteBalance.MOUTH_REACH;
        // The last layer the mouth strikes starts short of its reach, and eats its whole depth
        int lastStart = (reach - 1) / depth * depth;
        var deepest = BITTEN.south(lastStart + depth - 1);
        tunnelWall(server);
        aimFrom(context, server, TX + 3.5, FLAT_FEET, 0.5, BITTEN.getX() + 0.5, BITTEN.getY() + 0.5, BITTEN.getZ());
        setHudHidden(context, true);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, 1200, "Expected the second mouth to tunnel to " + deepest, minecraft -> isAir(minecraft, deepest));
        context.waitTicks(10);
        context.takeScreenshot("appetite-second-mouth-tunnel");
        context.waitTicks(80);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        expect(server.computeOnServer(minecraft -> !isAir(minecraft, deepest.south())), "Expected the second mouth to stop at its reach");

        // Let go after the second layer: the mouth stops within a layer
        tunnelWall(server);
        server.runOnServer(minecraft -> resetFood(minecraft));
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        waitFor(context, server, 600, "Expected the second mouth to strike its second layer", minecraft -> isAir(minecraft, BITTEN.south(depth)));
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(120);
        expect(server.computeOnServer(minecraft -> !isAir(minecraft, BITTEN.south(2 * depth))), "Expected letting go to stop the second mouth");
        setHudHidden(context, false);

        // It eats you: starved, the bite goes on and takes its hunger from health instead
        solidWall(server, "stone");
        var health = server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setHealth(player.getMaxHealth());
            player.getFoodData().setFoodLevel(0);
            player.getFoodData().setSaturation(0);
            player.gameMode.destroyBlock(BITTEN);
            return player.getHealth();
        });
        waitFor(context, server, 100, "Expected a starved bite to go on with It eats you", minecraft -> isAir(minecraft, BITTEN.south(depth - 1)));
        context.waitTicks(4);
        var after = server.computeOnServer(minecraft -> player(minecraft).getHealth());
        expect(after < health - 1 && after > health - 6, "Expected the starved bite to take a few hearts' worth, health went from " + health + " to " + after);
        server.runOnServer(minecraft ->
        {
            holdAndFeed(minecraft, ItemStack.EMPTY, 20, 5);
            player(minecraft).setHealth(player(minecraft).getMaxHealth());
        });
        clearScene(server);
    }

    private static float[] progress(net.minecraft.world.entity.player.Player player, net.minecraft.world.level.Level level, BlockPos obsidian)
    {
        return new float[] { level.getBlockState(BITTEN).getDestroyProgress(player, level, BITTEN), level.getBlockState(obsidian).getDestroyProgress(player, level, obsidian) };
    }

    private static void toolTooltipAndInlay(ClientGameTestContext context, TestServerContext server)
    {
        var lines = context.computeOnClient(minecraft ->
                gluttonous(Items.DIAMOND_PICKAXE).getTooltipLines(Item.TooltipContext.of(minecraft.level), minecraft.player, TooltipFlag.NORMAL)
                        .stream().map(Component::getString).toList());
        expect(lines.contains("Gluttony"), "Expected the sin named on the tool, got " + lines);
        expect(lines.contains("It gorges on the hillside."), "Expected the third digging stage's lore, got " + lines);
        expect(lines.stream().noneMatch(line -> line.contains("It tastes you.")), "Expected no combat lore on a tool, got " + lines);

        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.clearContent();
            inventory.setItem(0, gluttonous(Items.DIAMOND_PICKAXE));
            inventory.setItem(1, gluttonous(Items.IRON_SHOVEL));
            inventory.setItem(2, gluttonous(Items.NETHERITE_PICKAXE));
            inventory.setItem(3, gluttonous(Items.WOODEN_SHOVEL));
            inventory.setItem(4, new ItemStack(Items.DIAMOND_PICKAXE));
            inventory.setItem(5, new ItemStack(Items.IRON_SHOVEL));
            inventory.setItem(6, new ItemStack(GnawerContent.GNAWER));
            inventory.setItem(7, new ItemStack(GnawerContent.GNAWING_STAKE));
            inventory.setSelectedSlot(0);
        });
        context.waitTicks(5);
        context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
        context.waitTicks(5);
        context.takeScreenshot("ravenous-tools-inventory");
        context.setScreen(() -> null);

        // The HUD stays, since hiding it hides the hand too
        aimFrom(context, server, TX + 3.5, FLAT_FEET, 0.5, TX + 3.5, FLAT_FEET + 1, 6);
        context.waitTicks(10);
        context.takeScreenshot("ravenous-pickaxe-first-person");
    }

    // The Gnawer

    private static GnawerTile gnawer(MinecraftServer minecraft)
    {
        return (GnawerTile) minecraft.overworld().getBlockEntity(GNAWER);
    }

    private static int count(Container container, Item item)
    {
        var total = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++)
        {
            if (container.getItem(slot).is(item))
                total += container.getItem(slot).getCount();
        }
        return total;
    }

    private static Container chest(MinecraftServer minecraft)
    {
        return (Container) minecraft.overworld().getBlockEntity(CHEST);
    }

    private static void hold(MinecraftServer minecraft, ItemStack stack)
    {
        var player = player(minecraft);
        player.getInventory().setItem(0, stack);
        player.getInventory().setSelectedSlot(0);
    }

    /**
     * Places a stake by hand at each corner, the first within reach of the Gnawer, each on whatever stands under it.
     */
    private static void placeStakesAndLink(ClientGameTestContext context, TestServerContext server, BlockPos first, BlockPos second)
    {
        placeStake(context, server, first);
        expect(server.computeOnServer(minecraft -> first.equals(gnawer(minecraft).pending())), "Expected the first stake to become the Gnawer's pending corner");
        placeStake(context, server, second);
        expect(server.computeOnServer(minecraft -> gnawer(minecraft).box() != null && gnawer(minecraft).pending() == null),
                "Expected the Gnawer to have its box after the second stake");
    }

    private static void placeStake(ClientGameTestContext context, TestServerContext server, BlockPos pos)
    {
        server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " air");
        server.runOnServer(minecraft ->
        {
            hold(minecraft, new ItemStack(GnawerContent.GNAWING_STAKE, 8));
            useOn(player(minecraft), pos.below());
        });
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(pos).is(GnawerContent.GNAWING_STAKE)), "Expected a stake placed at " + pos);
    }

    private static void gnawerKeeps(ClientGameTestContext context, TestServerContext server)
    {
        // Creative keeps the camera where it's put for the captures, the Gnawer breaks as its own fake player anyway
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        server.runCommand("setblock " + WELL.getX() + " " + WELL.getY() + " " + WELL.getZ() + " voidheart:creative_void_well");
        server.runCommand("setblock " + CHEST.getX() + " " + CHEST.getY() + " " + CHEST.getZ() + " chest");
        server.runCommand("fill " + BOX_TOP.getX() + " " + FLAT_FEET + " " + BOX_TOP.getZ() + " " + BOX_LOW.getX() + " " + (BOX_TOP.getY() - 1) + " " + BOX_LOW.getZ() + " stone");
        server.runCommand("setblock " + INSIDE_CHEST.getX() + " " + INSIDE_CHEST.getY() + " " + INSIDE_CHEST.getZ() + " chest");
        server.runCommand("setblock " + INSIDE_BEDROCK.getX() + " " + INSIDE_BEDROCK.getY() + " " + INSIDE_BEDROCK.getZ() + " bedrock");
        server.runCommand("tp @a " + (GX - 2.5) + " " + FLAT_FEET + " -6.5 -30 20");
        context.waitTicks(5);

        // Placed by hand, so its owner is the player
        server.runOnServer(minecraft ->
        {
            hold(minecraft, new ItemStack(GnawerContent.GNAWER));
            useOn(player(minecraft), GNAWER.below());
        });
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(GNAWER).is(GnawerContent.GNAWER)), "Expected the Gnawer placed");

        // A lent silk touch pickaxe keeps the stone whole, and isn't worn
        server.runOnServer(minecraft ->
        {
            var pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
            var silk = minecraft.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
            pickaxe.enchant(silk, 1);
            hold(minecraft, pickaxe);
            useOn(player(minecraft), GNAWER);
        });
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> !gnawer(minecraft).pickaxe().isEmpty()), "Expected the Gnawer to hold the lent pickaxe");

        placeStakesAndLink(context, server, BOX_TOP, BOX_LOW);

        // A stake placed beside a busy Gnawer, here on top of it, joins nothing
        server.runOnServer(minecraft ->
        {
            hold(minecraft, new ItemStack(GnawerContent.GNAWING_STAKE));
            useOn(player(minecraft), GNAWER);
        });
        context.waitTicks(1);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(GNAWER.above()).is(GnawerContent.GNAWING_STAKE)
                        && gnawer(minecraft).pending() == null && gnawer(minecraft).box() != null && !gnawer(minecraft).owns(GNAWER.above())),
                "Expected a stake beside a busy Gnawer placed but not taken");
        server.runCommand("setblock " + GNAWER.getX() + " " + (GNAWER.getY() + 1) + " " + GNAWER.getZ() + " air");
        expect(server.computeOnServer(minecraft -> gnawer(minecraft).box() != null), "Expected pulling a stranger stake to leave the box alone");

        context.waitTicks(40);
        setHudHidden(context, true);
        aimFrom(context, server, GX - 3.5, FLAT_FEET + 3, -7.5, GX + 4, FLAT_FEET, 0.5, 3);
        context.takeScreenshot("gnawer-eating-holding-stake");
        server.runOnServer(minecraft -> hold(minecraft, ItemStack.EMPTY));
        context.waitTicks(10);
        aimFrom(context, server, GX - 1.5, FLAT_FEET + 1.5, -2.5, GX + 0.5, FLAT_FEET + 0.7, 0.5, 3);
        server.runCommand("tick freeze");
        context.waitTicks(2);
        context.takeScreenshot("gnawer-jaw-close");
        server.runCommand("tick unfreeze");
        setHudHidden(context, false);

        waitFor(context, server, 2400, () -> "Expected the Gnawer to finish its box", minecraft -> gnawer(minecraft).isFinished());

        var left = server.computeOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var standing = 0;
            for (var pos : BlockPos.betweenClosed(BOX_LOW, BOX_TOP))
            {
                if (!level.getBlockState(pos).isAir())
                    standing++;
            }
            return standing;
        });
        // The chest and the bedrock stay, the rest is gone
        expect(left == 2, "Expected only the chest and bedrock left in the box, got " + left);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(INSIDE_CHEST).is(Blocks.CHEST)), "Expected the chest in the box kept");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(INSIDE_BEDROCK).is(Blocks.BEDROCK)), "Expected the bedrock kept");

        var stone = server.computeOnServer(minecraft -> count(chest(minecraft), Items.STONE));
        var cobble = server.computeOnServer(minecraft -> count(chest(minecraft), Items.COBBLESTONE));
        var stakes = server.computeOnServer(minecraft -> count(chest(minecraft), GnawerContent.GNAWING_STAKE.asItem()));
        expect(stone > 100 && cobble == 0, "Expected silk touched stone in the chest, got " + stone + " stone and " + cobble + " cobblestone");
        expect(stakes == 2, "Expected both stakes back in the chest, got " + stakes);
        var worn = server.computeOnServer(minecraft -> gnawer(minecraft).pickaxe().getDamageValue());
        expect(worn == 0, "Expected the lent pickaxe unworn, got damage " + worn);

        setHudHidden(context, true);
        aimFrom(context, server, GX - 3.5, FLAT_FEET + 5, -7.5, GX + 4.5, FLAT_GROUND - 1, 0.5, 5);
        context.takeScreenshot("gnawer-finished-pit");
        setHudHidden(context, false);
    }

    private static void gnawerErases(ClientGameTestContext context, TestServerContext server)
    {
        var top = new BlockPos(GX + 2, FLAT_FEET + 2, -10);
        var low = new BlockPos(GX + 4, FLAT_FEET, -8);
        server.runCommand("fill " + top.getX() + " " + FLAT_FEET + " " + top.getZ() + " " + low.getX() + " " + (top.getY() - 1) + " " + low.getZ() + " stone");

        var chestStone = server.computeOnServer(minecraft -> count(chest(minecraft), Items.STONE));
        server.runOnServer(minecraft ->
        {
            hold(minecraft, ItemStack.EMPTY);
            useOn(player(minecraft), GNAWER);
        });
        context.waitTicks(2);
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(GNAWER).getValue(GnawerBlock.ERASE)), "Expected an empty hand to switch the Gnawer to erasing");

        // A stake out of every idle Gnawer's reach joins none, and pulling a pending one forgets it
        var stray = new BlockPos(GX + 20, FLAT_FEET, -20);
        server.runOnServer(minecraft ->
        {
            hold(minecraft, new ItemStack(GnawerContent.GNAWING_STAKE));
            useOn(player(minecraft), stray.below());
        });
        context.waitTicks(1);
        expect(server.computeOnServer(minecraft -> gnawer(minecraft).pending() == null), "Expected a stake out of reach to join no Gnawer");
        server.runCommand("setblock " + stray.getX() + " " + stray.getY() + " " + stray.getZ() + " air");

        // The low corner first, since the top one stands farther than reach; pulling a stake drops the box before a bite and gives the other back
        server.runCommand("tick freeze");
        placeStake(context, server, low);
        // Holding a stake over the opposite corner shows the box it would close
        setHudHidden(context, true);
        aimFrom(context, server, top.getX() + 0.5, top.getY() + 1, top.getZ() + 3.5, top.getX() + 0.5, top.getY(), top.getZ() + 0.5, 3);
        context.takeScreenshot("gnawer-stake-preview");
        setHudHidden(context, false);
        server.runCommand("setblock " + low.getX() + " " + low.getY() + " " + low.getZ() + " air");
        expect(server.computeOnServer(minecraft -> gnawer(minecraft).pending() == null), "Expected pulling the pending stake to forget it");
        placeStakesAndLink(context, server, low, top);
        server.runCommand("setblock " + top.getX() + " " + top.getY() + " " + top.getZ() + " air");
        context.waitTicks(1);
        expect(server.computeOnServer(minecraft -> gnawer(minecraft).box() == null), "Expected pulling a stake to drop the Gnawer's box");
        expect(server.computeOnServer(minecraft -> !minecraft.overworld().getBlockState(low).is(GnawerContent.GNAWING_STAKE)), "Expected the other stake taken up");
        server.runCommand("tick unfreeze");

        placeStakesAndLink(context, server, low, top);
        waitFor(context, server, 1200, () -> "Expected the Gnawer to finish erasing", minecraft -> gnawer(minecraft).isFinished());

        var erased = server.computeOnServer(minecraft -> airIn(minecraft, new BlockPos(low.getX(), FLAT_FEET, low.getZ()), new BlockPos(top.getX(), top.getY() - 1, top.getZ())));
        expect(erased == 3 * 3 * 2, "Expected the second box erased, got " + erased + " air");
        var after = server.computeOnServer(minecraft -> count(chest(minecraft), Items.STONE));
        expect(after == chestStone, "Expected nothing kept while erasing, the chest went from " + chestStone + " to " + after + " stone");
    }

    /**
     * Reaching what a breach grew, it chokes: the flesh stays, the box is dropped and its stakes taken up, and only a box staked anew sets it eating again.
     */
    private static void gnawerChokes(ClientGameTestContext context, TestServerContext server)
    {
        var top = new BlockPos(GX + 2, FLAT_FEET + 2, -10);
        var low = new BlockPos(GX + 4, FLAT_FEET, -8);
        server.runCommand("fill " + top.getX() + " " + FLAT_FEET + " " + top.getZ() + " " + low.getX() + " " + (top.getY() - 1) + " " + low.getZ() + " stone");
        var flesh = new BlockPos(GX + 3, FLAT_FEET, -9);
        setBlock(server, flesh, "voidheart:breach_flesh");

        placeStakesAndLink(context, server, low, top);
        waitFor(context, server, 1200, () -> "Expected the Gnawer to choke on the breach's flesh", minecraft -> gnawer(minecraft).isChoked());
        expect(server.computeOnServer(minecraft -> gnawer(minecraft).box() == null), "Expected the Gnawer to give up its box on choking");
        expect(server.computeOnServer(minecraft -> minecraft.overworld().getBlockState(flesh).is(net.voxelindustry.voidheart.common.invasion.InvasionContent.BREACH_FLESH)),
                "Expected the flesh it choked on left standing");
        expect(server.computeOnServer(minecraft -> !minecraft.overworld().getBlockState(low).is(GnawerContent.GNAWING_STAKE)
                && !minecraft.overworld().getBlockState(top).is(GnawerContent.GNAWING_STAKE)), "Expected both stakes taken up on choking");
        // The layer over the flesh went first, the top one down
        var eaten = server.computeOnServer(minecraft -> airIn(minecraft, new BlockPos(low.getX(), FLAT_FEET + 1, low.getZ()), new BlockPos(top.getX(), top.getY() - 1, top.getZ())));
        expect(eaten == 3 * 3, "Expected the layer over the flesh eaten before it choked, got " + eaten + " air");

        // Staked anew over clean ground, it eats again
        server.runCommand("fill " + top.getX() + " " + FLAT_FEET + " " + top.getZ() + " " + low.getX() + " " + (top.getY() - 1) + " " + low.getZ() + " stone");
        placeStakesAndLink(context, server, low, top);
        expect(!server.computeOnServer(minecraft -> gnawer(minecraft).isChoked()), "Expected a new box to clear its choking");
        waitFor(context, server, 1200, () -> "Expected the Gnawer to finish the clean box", minecraft -> gnawer(minecraft).isFinished());
    }

    private static void gnawerDropsItsPickaxe(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        // A creative player's breaks drop nothing
        server.runCommand("gamemode survival @a");
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            hold(minecraft, new ItemStack(Items.IRON_PICKAXE));
            player(minecraft).gameMode.destroyBlock(GNAWER);
        });
        context.waitTicks(3);
        var dropped = server.computeOnServer(minecraft ->
        {
            ServerLevel level = minecraft.overworld();
            return level.getEntitiesOfClass(ItemEntity.class, new AABB(GNAWER).inflate(2)).stream().map(entity -> entity.getItem().getItem()).toList();
        });
        expect(dropped.contains(GnawerContent.GNAWER.asItem()), "Expected the Gnawer to drop itself, got " + dropped);
        expect(dropped.contains(Items.DIAMOND_PICKAXE), "Expected the Gnawer to drop its lent pickaxe, got " + dropped);
    }
}
