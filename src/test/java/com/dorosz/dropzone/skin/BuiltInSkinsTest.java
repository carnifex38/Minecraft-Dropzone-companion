package com.dorosz.dropzone.skin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dorosz.dropzone.skin.BuiltInSkins.BuiltInSkin;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class BuiltInSkinsTest {
    private static final String ASSET_ROOT = "assets/dropzone/";
    private static final int MAX_SKIN_ID_LENGTH = 64;

    @Test
    void everyListedSkinShipsAsASixtyFourPixelSquarePng() throws IOException {
        for (BuiltInSkin skin : BuiltInSkins.ALL) {
            try (InputStream in = BuiltInSkinsTest.class.getClassLoader().getResourceAsStream(ASSET_ROOT + skin.texturePath())) {
                assertNotNull(in, "no bundled file for " + skin.id());
                BufferedImage image = ImageIO.read(in);
                assertNotNull(image, skin.id() + " is not a readable image");
                assertEquals(64, image.getWidth(), skin.id() + " width");
                assertEquals(64, image.getHeight(), skin.id() + " height");
            }
        }
    }

    @Test
    void everyBundledFileIsListed() throws IOException, URISyntaxException {
        Set<String> listed = new TreeSet<>();
        for (BuiltInSkin skin : BuiltInSkins.ALL) {
            listed.add(skin.texturePath());
        }
        Set<String> bundled = new TreeSet<>();
        for (String variant : new String[] {BuiltInSkins.CLASSIC_VARIANT, BuiltInSkins.SLIM_VARIANT}) {
            String folder = BuiltInSkins.TEXTURE_FOLDER + "/" + variant;
            URL url = BuiltInSkinsTest.class.getClassLoader().getResource(ASSET_ROOT + folder);
            assertNotNull(url, "no bundled folder " + folder);
            try (Stream<Path> files = Files.list(Path.of(url.toURI()))) {
                files.forEach(file -> bundled.add(folder + "/" + file.getFileName()));
            }
        }
        assertEquals(listed, bundled);
    }

    @Test
    void idsAreUniqueLowercaseAndShortEnoughToBeStoredOnACompanion() {
        Set<String> ids = new HashSet<>();
        for (BuiltInSkin skin : BuiltInSkins.ALL) {
            String id = skin.id();
            assertTrue(ids.add(id), "duplicate id " + id);
            assertTrue(id.matches("(classic|slim)/[a-z0-9_.-]+"), "id " + id + " is not a valid lowercase resource path");
            assertTrue(id.length() <= MAX_SKIN_ID_LENGTH, "id " + id + " is longer than a companion can store");
        }
    }

    @Test
    void aSkinsIdIsItsVariantFolderAndItsLowercasedFileName() {
        BuiltInSkin slim = new BuiltInSkin("Dropzone_Ranger_Player", true);
        assertEquals("slim/dropzone_ranger_player", slim.id());
        assertEquals("textures/companion_skins/slim/dropzone_ranger_player.png", slim.texturePath());
        assertEquals("classic/dropzone_guard_player", new BuiltInSkin("Dropzone_Guard_Player", false).id());
    }
}
