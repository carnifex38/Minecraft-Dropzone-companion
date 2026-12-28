package com.dorosz.dropzone.skin;

import java.util.List;
import java.util.Locale;

public final class BuiltInSkins {
    private BuiltInSkins() {}

    public static final String CLASSIC_VARIANT = "classic";
    public static final String SLIM_VARIANT = "slim";
    public static final String TEXTURE_FOLDER = "textures/companion_skins";

    public record BuiltInSkin(String displayName, boolean slim) {
        public String variant() {
            return this.slim ? SLIM_VARIANT : CLASSIC_VARIANT;
        }

        public String id() {
            return this.variant() + "/" + this.displayName.toLowerCase(Locale.ROOT);
        }

        public String texturePath() {
            return TEXTURE_FOLDER + "/" + this.id() + ".png";
        }
    }

    public static final List<BuiltInSkin> ALL = List.of(
            classic("Dropzone_Blacksmith_Player"),
            classic("Dropzone_Farmer_Player"),
            classic("Dropzone_Guard_Player"),
            classic("Dropzone_JB_Player"),
            classic("Dropzone_LM_Player"),
            classic("Dropzone_Merchant_Player"),
            classic("Dropzone_PB_Player"),
            classic("Dropzone_PD_Player"),
            classic("Dropzone_Traveller_Player"),
            classic("Dropzone_Woodcutter_Player"),
            slim("Dropzone_Farmgirl_Player"),
            slim("Dropzone_Mage_Player"),
            slim("Dropzone_MS_Player"),
            slim("Dropzone_Ranger_Player"),
            slim("Dropzone_Rogue_Player"),
            slim("Dropzone_Smith_Player"),
            slim("Dropzone_Swordswoman_Player"),
            slim("Dropzone_Villager_Player"));

    private static BuiltInSkin classic(String displayName) {
        return new BuiltInSkin(displayName, false);
    }

    private static BuiltInSkin slim(String displayName) {
        return new BuiltInSkin(displayName, true);
    }
}
