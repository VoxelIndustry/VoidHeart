package net.voxelindustry.voidheart.common.world.atelier;

import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AteliersTest
{
    private static final AtelierSite SITE = new AtelierSite(new DistrictPos(6, 6), new DistrictPos(7, 7), 0);

    /** Any region file the hub, the atelier's district or the chasms between them reach into keeps the old fort; one beside them does not. */
    @Test
    void anOldRegionUnderTheSiteKeepsTheFort()
    {
        assertThat(Ateliers.isBuilt(SITE, Set.of())).isTrue();
        int hubRegion = SITE.hub().originX() / 512;
        assertThat(Ateliers.isBuilt(SITE, Set.of(Ateliers.key(hubRegion, hubRegion)))).isFalse();
        int corner = (SITE.district().originX() + DistrictPos.SIZE - 1) / 512;
        assertThat(Ateliers.isBuilt(SITE, Set.of(Ateliers.key(corner, corner)))).isFalse();
        assertThat(Ateliers.isBuilt(SITE, Set.of(Ateliers.key(corner + 1, corner + 1), Ateliers.key(hubRegion - 1, hubRegion)))).isTrue();
    }

    @Test
    void listsTheRegionFilesThatHoldChunks(@TempDir Path folder) throws IOException
    {
        Files.write(folder.resolve("r.2.-3.mca"), new byte[8192]);
        Files.write(folder.resolve("r.0.0.mca"), new byte[0]);
        Files.write(folder.resolve("notes.txt"), new byte[3]);
        assertThat(Ateliers.list(folder)).containsExactly(Ateliers.key(2, -3));
        assertThat(Ateliers.list(folder.resolve("missing"))).isEmpty();
    }
}
