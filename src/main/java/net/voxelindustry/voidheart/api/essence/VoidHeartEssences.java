package net.voxelindustry.voidheart.api.essence;

import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.ApiStatus;

/**
 * The ids of VoidHeart's own essences, for {@link EssenceAccess#get}.
 */
@ApiStatus.Experimental
public final class VoidHeartEssences
{
    public static final Identifier STILLNESS  = id("stillness");
    public static final Identifier FIERY      = id("fiery");
    public static final Identifier SUFFERING  = id("suffering");
    public static final Identifier CONTRAVOID = id("contravoid");
    public static final Identifier VOID       = id("void");
    public static final Identifier OFFERING   = id("offering");

    private VoidHeartEssences()
    {
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath("voidheart", path);
    }
}
