package net.voxelindustry.voidheart.client.render.abysswell;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.VoidHeartRenderTypes;
import net.voxelindustry.voidheart.common.content.abysswell.WellHeartTile;
import net.voxelindustry.voidheart.common.content.abysswell.WellSearch.Phase;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The pictures the wells' mirrors show, one small texture for each well being looked at, painted again each tick it changes and let go once nobody has
 * looked at it for a while. Also draws the surface they are shown on, the abyss behind it, see {@code abyss_well.fsh}.
 */
public final class WellMirrors
{
    private static final int   KEPT_TICKS  = 200;
    /** How dim a starved search burns, and how fast it dims and brightens again. */
    private static final float STARVED     = 0.4F;
    private static final float POWER_STEP  = 0.04F;
    /** A place on the surface goes to the shader in 64ths of a block. */
    private static final int   PLACE_UNITS = 64;

    private static final Map<WellHeartTile, Mirror> MIRRORS = new HashMap<>();
    private static int made;
    /** The half height the shader's shaft suits as it is, in blocks. */
    private static final float MIRROR_SHAFT = 2;

    private static @Nullable RenderType blank;

    /** One well's mirror. */
    private static final class Mirror
    {
        final Identifier     id = Identifier.fromNamespaceAndPath(MODID, "dynamic/abyss_well_" + made++);
        final DynamicTexture texture = new DynamicTexture(() -> "Abyss Well mirror", new NativeImage(WellPicture.SIZE, WellPicture.SIZE, true));
        final RenderType     type;
        @Nullable WellPicture picture;
        long  seed;
        Phase phase = Phase.STILL;
        int   age   = -1;
        float power = 1;
        int   unseen;

        Mirror()
        {
            Minecraft.getInstance().getTextureManager().register(id, texture);
            type = VoidHeartRenderTypes.abyssWell(id);
        }
    }

    private WellMirrors()
    {
    }

    public static void register()
    {
        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> MIRRORS.entrySet().removeIf(entry ->
        {
            var mirror = entry.getValue();
            if (++mirror.unseen < KEPT_TICKS && !entry.getKey().isRemoved() && entry.getKey().getLevel() == minecraft.level)
                return false;
            minecraft.getTextureManager().release(mirror.id);
            return true;
        }));
    }

    /** The render type of a well's mirror, its picture painted up to now. */
    static RenderType of(WellHeartTile well)
    {
        var mirror = MIRRORS.computeIfAbsent(well, tile -> new Mirror());
        mirror.unseen = 0;
        var search = well.search();
        if (mirror.picture == null || mirror.seed != well.seed())
        {
            mirror.seed = well.seed();
            mirror.picture = new WellPicture(mirror.seed);
            mirror.age = -1;
        }
        if (mirror.phase == search.phase() && (mirror.age == search.age() || search.phase() == Phase.STILL && mirror.age >= 0))
            return mirror.type;
        mirror.phase = search.phase();
        mirror.age = search.age();
        float wanted = search.phase() == Phase.SEARCHING && well.lack() != WellHeartTile.Lack.NOTHING ? STARVED : 1;
        mirror.power = Mth.approach(mirror.power, wanted, POWER_STEP);
        var pixels = mirror.picture.paint(search.phase(), search.share(), search.age(), well.getLevel().getGameTime(), mirror.power);
        var image = mirror.texture.getPixels();
        for (int y = 0; y < WellPicture.SIZE; y++)
        {
            for (int x = 0; x < WellPicture.SIZE; x++)
                image.setPixel(x, y, pixels[y * WellPicture.SIZE + x]);
        }
        mirror.texture.upload();
        return mirror.type;
    }

    /** A surface with the abyss behind it and no picture on it. */
    static RenderType blank()
    {
        if (blank == null)
        {
            var id = Identifier.fromNamespaceAndPath(MODID, "dynamic/abyss_well_blank");
            var texture = new DynamicTexture(() -> "Abyss Well blank", new NativeImage(1, 1, true));
            Minecraft.getInstance().getTextureManager().register(id, texture);
            blank = VoidHeartRenderTypes.abyssWell(id);
        }
        return blank;
    }

    /**
     * Draws a surface centred on the pose's origin and facing a way.
     *
     * @param open  how far its portal has opened, 0 to 1
     * @param shown how much of the abyss shows, 0 to 1
     * @param glow  how brightly the portal's rim glows, 0 to 1
     */
    static void submit(PoseStack poseStack, SubmitNodeCollector collector, RenderType type, Direction face, float halfU, float halfV, float open, float shown, float glow)
    {
        // How much taller than a mirror's its shaft must be, told by what the alpha lacks
        int taller = Math.max(0, Mth.ceil(halfV - MIRROR_SHAFT));
        int color = ARGB.color(255 - taller, channel(open), channel(shown), channel(glow));
        var normal = face.getUnitVec3f();
        float rightX = normal.z(), rightZ = -normal.x();
        collector.submitCustomGeometry(poseStack, type, (pose, buffer) ->
        {
            for (int corner = 0; corner < 4; corner++)
            {
                float u = corner == 1 || corner == 2 ? halfU : -halfU;
                float v = corner >= 2 ? halfV : -halfV;
                buffer.addVertex(pose, u * rightX, v, u * rightZ)
                        .setColor(color)
                        .setUv(u > 0 ? 1 : 0, v > 0 ? 0 : 1)
                        .setUv1(Math.round(u * PLACE_UNITS), Math.round(v * PLACE_UNITS))
                        .setLight(LightCoordsUtil.FULL_BRIGHT)
                        .setNormal(pose, normal.x(), normal.y(), normal.z());
            }
        });
    }

    private static int channel(float value)
    {
        return Mth.clamp(Math.round(value * 255), 0, 255);
    }
}
