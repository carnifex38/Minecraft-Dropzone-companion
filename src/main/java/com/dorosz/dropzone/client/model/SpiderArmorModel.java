package com.dorosz.dropzone.client.model;

import java.util.List;
import java.util.Map;

import com.dorosz.dropzone.Dropzone;
import com.dorosz.dropzone.entity.SpiderCompanionEntity;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.SpiderModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;

public final class SpiderArmorModel extends HierarchicalModel<SpiderCompanionEntity> {
    public static final ModelLayerLocation INNER_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "spider_armor"), "inner"
    );
    public static final ModelLayerLocation OUTER_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(Dropzone.MODID, "spider_armor"), "outer"
    );

    private static final String HEAD = "head";
    private static final String THORAX = "body0";
    private static final String ABDOMEN = "body1";
    private static final String BOOT = "boot";
    private static final float QUARTER_TURN = (float) (Math.PI / 2.0);
    private static final float THORAX_X_SCALE = 0.8F;
    private static final float THORAX_Y_SCALE = 0.57F;
    private static final float THORAX_Z_SCALE = 1.33F;
    private static final float ABDOMEN_X_SCALE = 1.22F;
    private static final float ABDOMEN_Y_SCALE = 1.0F;
    private static final float ABDOMEN_Z_SCALE = 1.8F;
    private static final float BOOT_THICKNESS_SCALE = 0.67F;
    private static final float BOOT_LENGTH_SCALE = 0.43F;
    private static final List<String> LEG_PART_NAMES = List.of(
            "right_hind_leg",
            "left_hind_leg",
            "right_middle_hind_leg",
            "left_middle_hind_leg",
            "right_middle_front_leg",
            "left_middle_front_leg",
            "right_front_leg",
            "left_front_leg"
    );

    private final ModelPart root;
    private final Map<String, ModelPart> armorParts;
    private final Map<String, ModelPart> bootParts;

    public SpiderArmorModel(ModelPart root) {
        this.root = root;
        this.armorParts = Map.ofEntries(
                Map.entry(HEAD, root.getChild(HEAD)),
                Map.entry(THORAX, root.getChild(THORAX)),
                Map.entry(ABDOMEN, root.getChild(ABDOMEN)),
                Map.entry("right_hind_leg", root.getChild("right_hind_leg")),
                Map.entry("left_hind_leg", root.getChild("left_hind_leg")),
                Map.entry("right_middle_hind_leg", root.getChild("right_middle_hind_leg")),
                Map.entry("left_middle_hind_leg", root.getChild("left_middle_hind_leg")),
                Map.entry("right_middle_front_leg", root.getChild("right_middle_front_leg")),
                Map.entry("left_middle_front_leg", root.getChild("left_middle_front_leg")),
                Map.entry("right_front_leg", root.getChild("right_front_leg")),
                Map.entry("left_front_leg", root.getChild("left_front_leg"))
        );
        this.bootParts = Map.ofEntries(
                Map.entry("right_hind_leg", root.getChild("right_hind_leg").getChild(BOOT)),
                Map.entry("left_hind_leg", root.getChild("left_hind_leg").getChild(BOOT)),
                Map.entry("right_middle_hind_leg", root.getChild("right_middle_hind_leg").getChild(BOOT)),
                Map.entry("left_middle_hind_leg", root.getChild("left_middle_hind_leg").getChild(BOOT)),
                Map.entry("right_middle_front_leg", root.getChild("right_middle_front_leg").getChild(BOOT)),
                Map.entry("left_middle_front_leg", root.getChild("left_middle_front_leg").getChild(BOOT)),
                Map.entry("right_front_leg", root.getChild("right_front_leg").getChild(BOOT)),
                Map.entry("left_front_leg", root.getChild("left_front_leg").getChild(BOOT))
        );
    }

    public static LayerDefinition createLayer(CubeDeformation deformation) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild(
                HEAD,
                CubeListBuilder.create().texOffs(0, 0).addBox(-4.0F, -4.0F, -8.0F, 8.0F, 8.0F, 8.0F, deformation),
                PartPose.offset(0.0F, 15.0F, -3.0F)
        );
        root.addOrReplaceChild(
                THORAX,
                CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, -6.0F, -2.0F, 8.0F, 12.0F, 4.0F, deformation),
                PartPose.offset(0.0F, 15.0F, 0.0F)
        );
        root.addOrReplaceChild(
                ABDOMEN,
                CubeListBuilder.create().texOffs(16, 16).addBox(-4.0F, -6.0F, -2.0F, 8.0F, 12.0F, 4.0F, deformation),
                PartPose.offset(0.0F, 15.0F, 9.0F)
        );
        addBoot(root, "right_hind_leg", -4.0F, 2.0F, false, deformation);
        addBoot(root, "left_hind_leg", 4.0F, 2.0F, true, deformation);
        addBoot(root, "right_middle_hind_leg", -4.0F, 1.0F, false, deformation);
        addBoot(root, "left_middle_hind_leg", 4.0F, 1.0F, true, deformation);
        addBoot(root, "right_middle_front_leg", -4.0F, 0.0F, false, deformation);
        addBoot(root, "left_middle_front_leg", 4.0F, 0.0F, true, deformation);
        addBoot(root, "right_front_leg", -4.0F, -1.0F, false, deformation);
        addBoot(root, "left_front_leg", 4.0F, -1.0F, true, deformation);
        return LayerDefinition.create(mesh, 64, 32);
    }

    private static void addBoot(
            PartDefinition root,
            String name,
            float x,
            float z,
            boolean mirrored,
            CubeDeformation deformation
    ) {
        PartDefinition leg = root.addOrReplaceChild(
                name,
                CubeListBuilder.create(),
                PartPose.offset(x, 15.0F, z)
        );
        leg.addOrReplaceChild(
                BOOT,
                CubeListBuilder.create()
                        .texOffs(0, 16)
                        .mirror(mirrored)
                        .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, deformation.extend(-0.1F)),
                PartPose.offsetAndRotation(
                        mirrored ? 10.0F : -10.0F,
                        0.0F,
                        0.0F,
                        0.0F,
                        0.0F,
                        mirrored ? -QUARTER_TURN : QUARTER_TURN
                )
        );
    }

    public void copyTransforms(SpiderModel<SpiderCompanionEntity> spiderModel) {
        ModelPart spiderRoot = spiderModel.root();
        this.armorParts.forEach((name, part) -> part.copyFrom(spiderRoot.getChild(name)));
        ModelPart thorax = this.armorParts.get(THORAX);
        thorax.xRot -= QUARTER_TURN;
        thorax.xScale = THORAX_X_SCALE;
        thorax.yScale = THORAX_Y_SCALE;
        thorax.zScale = THORAX_Z_SCALE;
        ModelPart abdomen = this.armorParts.get(ABDOMEN);
        abdomen.xRot -= QUARTER_TURN;
        abdomen.xScale = ABDOMEN_X_SCALE;
        abdomen.yScale = ABDOMEN_Y_SCALE;
        abdomen.zScale = ABDOMEN_Z_SCALE;
        this.bootParts.values().forEach(boot -> {
            boot.resetPose();
            boot.xScale = BOOT_THICKNESS_SCALE;
            boot.yScale = BOOT_LENGTH_SCALE;
            boot.zScale = BOOT_THICKNESS_SCALE;
        });
    }

    public void showArmorSlot(EquipmentSlot slot) {
        this.armorParts.values().forEach(part -> part.visible = false);
        switch (slot) {
            case HEAD -> this.armorParts.get(HEAD).visible = true;
            case CHEST -> this.armorParts.get(THORAX).visible = true;
            case LEGS -> this.armorParts.get(ABDOMEN).visible = true;
            case FEET -> LEG_PART_NAMES.forEach(name -> this.armorParts.get(name).visible = true);
            default -> {
            }
        }
    }

    @Override
    public ModelPart root() {
        return this.root;
    }

    @Override
    public void setupAnim(
            SpiderCompanionEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
    }
}
