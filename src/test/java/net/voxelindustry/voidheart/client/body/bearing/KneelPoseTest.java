package net.voxelindustry.voidheart.client.body.bearing;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.SharedConstants;
import net.minecraft.client.model.geom.LayerDefinitions;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Every kind of monster the game has comes down onto the ground it stood on, neither through it nor over it, and lower than it stood. */
class KneelPoseTest
{
    private static final float ROBE = 14;

    private static Map<ModelLayerLocation, LayerDefinition> roots;

    @BeforeAll
    static void models()
    {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        roots = LayerDefinitions.createRoots();
    }

    private record Extent(float top, float bottom)
    {
    }

    /** Without its robe, which sinks into the ground round what kneels in one. */
    private static Extent limbs(ModelPart root)
    {
        if (!root.hasChild("body") || !root.hasChild("right_leg"))
            return extent(root);
        var body = root.getChild("body");
        var hung = extent(body);
        if (hung.bottom() - hung.top() > ROBE)
            body.xScale = body.yScale = body.zScale = 0;
        return extent(root);
    }

    private static ModelPart bake(String name)
    {
        return bake(name, "main");
    }

    private static ModelPart bake(String name, String layer)
    {
        for (var entry : roots.entrySet())
            if (entry.getKey().model().getPath().equals(name) && entry.getKey().layer().equals(layer))
                return entry.getValue().bakeRoot();
        throw new AssertionError("No model " + name + " for its " + layer);
    }

    /** How far a part has been moved and turned from where its model first has it. */
    private static float[] moved(ModelPart part)
    {
        var first = part.getInitialPose();
        return new float[]{part.x - first.x(), part.y - first.y(), part.z - first.z(), part.xRot - first.xRot(), part.yRot - first.yRot(), part.zRot - first.zRot()};
    }

    private static Extent extent(ModelPart root)
    {
        float[] range = {Float.MAX_VALUE, -Float.MAX_VALUE};
        root.getExtentsForGui(new PoseStack(), point ->
        {
            range[0] = Math.min(range[0], point.y() * 16);
            range[1] = Math.max(range[1], point.y() * 16);
        });
        return new Extent(range[0], range[1]);
    }

    private static Extent laid(String name, float knees, float bows)
    {
        var root = bake(name);
        KneelPose.lay(root, new KneelPose.Look(knees, bows, false, KneelPose.Build.of(root)));
        return limbs(root);
    }

    @ParameterizedTest
    @CsvSource({
            "zombie, UPRIGHT", "husk, UPRIGHT", "drowned, UPRIGHT", "zombie_villager, UPRIGHT", "zombie_baby, UPRIGHT", "skeleton, UPRIGHT", "bogged, UPRIGHT",
            "wither_skeleton, UPRIGHT", "enderman, UPRIGHT", "piglin, UPRIGHT", "piglin_brute, UPRIGHT", "pillager, UPRIGHT", "evoker, UPRIGHT", "witch, UPRIGHT",
            "villager, UPRIGHT", "creaking, UPRIGHT", "creeper, BEAST", "hoglin, BEAST", "zoglin, BEAST", "ravager, BEAST", "spider, SPIDER", "cave_spider, SPIDER",
            "slime, LUMP", "magma_cube, LUMP", "silverfish, CRAWLER", "endermite, CRAWLER"})
    void eachComesDownOntoItsOwnGround(String name, KneelPose.Shape shape)
    {
        assertThat(KneelPose.Shape.of(bake(name))).isEqualTo(shape);
        var standing = limbs(bake(name));
        var kneeling = laid(name, 1, 1);
        assertThat(kneeling.bottom()).as("ground under a kneeling %s", name).isBetween(standing.bottom() - 1.2F, standing.bottom() + 0.6F);
        assertThat(kneeling.top()).as("top of a kneeling %s", name).isGreaterThan(standing.top() - (shape == KneelPose.Shape.CRAWLER ? 1 : shape == KneelPose.Shape.SPIDER ? 3 : 0));
        var halfway = laid(name, 0.5F, 0);
        assertThat(halfway.bottom()).as("ground under a %s halfway", name).isBetween(standing.bottom() - 2, standing.bottom() + 1);
    }

    @ParameterizedTest
    @CsvSource({"blaze", "ghast", "phantom", "vex", "breeze", "guardian"})
    void whatFloatsBowsWhereItIs(String name)
    {
        assertThat(KneelPose.Shape.of(bake(name))).isEqualTo(KneelPose.Shape.FLOATING);
        var upright = extent(bake(name));
        var bowed = laid(name, 1, 1);
        assertThat((bowed.top() + bowed.bottom()) / 2).isBetween((upright.top() + upright.bottom()) / 2 - 7, (upright.top() + upright.bottom()) / 2 + 7);
    }

    @ParameterizedTest
    @CsvSource({"zombie", "ravager", "spider", "slime", "blaze"})
    void standingItIsLeftAsItWas(String name)
    {
        assertThat(laid(name, 0, 0)).isEqualTo(limbs(bake(name)));
    }

    @ParameterizedTest
    @CsvSource({"zombie", "zombie_baby", "zombie_villager", "skeleton", "piglin", "piglin_brute"})
    void itsArmourGoesDownWithIt(String name)
    {
        var body = bake(name);
        var look = new KneelPose.Look(1, 1, false, KneelPose.Build.of(body));
        KneelPose.lay(body, look);
        for (var layer : List.of("helmet", "chestplate", "leggings", "boots"))
        {
            var worn = bake(name, layer);
            KneelPose.lay(worn, look);
            assertThat(moved(worn)).as("%s of a %s", layer, name).containsExactly(moved(body), within(1e-4F));
            for (var part : List.of("head", "body", "right_arm", "left_arm", "right_leg", "left_leg"))
                if (worn.hasChild(part))
                    assertThat(moved(worn.getChild(part))).as("%s in the %s of a %s", part, layer, name).containsExactly(moved(body.getChild(part)), within(1e-4F));
        }
    }
}
