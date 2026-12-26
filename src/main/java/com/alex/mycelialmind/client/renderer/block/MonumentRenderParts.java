package com.alex.mycelialmind.client.renderer.block;

import com.alex.mycelialmind.MycelialMind;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * Shared procedural ModelPart meshes and fullbright rendering helpers for 3D BlockEntityRenderers.
 */
public final class MonumentRenderParts {
    public static final ModelLayerLocation CRYSTAL_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "monument_crystal"), "main");
    public static final ModelLayerLocation TURRET_HEAD_LAYER = new ModelLayerLocation(
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "purification_turret_head"), "main");

    public static final ResourceLocation ATLAS_HIVE =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/model_atlas/atlas_blocks_hive.png");
    public static final ResourceLocation ATLAS_PURIFICATION = ResourceLocation.fromNamespaceAndPath(
            MycelialMind.MODID, "textures/model_atlas/atlas_blocks_purification.png");
    public static final ResourceLocation ATLAS_ALTARS =
            ResourceLocation.fromNamespaceAndPath(MycelialMind.MODID, "textures/model_atlas/atlas_blocks_altars.png");

    private MonumentRenderParts() {}

    public static LayerDefinition createCrystalLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild(
                "crystal",
                CubeListBuilder.create()
                        .texOffs(48, 0)
                        .addBox(-2.0F, -3.5F, -2.0F, 4.0F, 7.0F, 4.0F)
                        .texOffs(16, 48)
                        .addBox(-1.2F, -5.0F, -1.2F, 2.4F, 10.0F, 2.4F),
                PartPose.ZERO);
        root.addOrReplaceChild(
                "ring_inner",
                CubeListBuilder.create()
                        .texOffs(32, 32)
                        .addBox(-5.0F, -0.5F, -5.0F, 10.0F, 1.0F, 1.0F)
                        .texOffs(32, 32)
                        .addBox(-5.0F, -0.5F, 4.0F, 10.0F, 1.0F, 1.0F)
                        .texOffs(32, 32)
                        .addBox(-5.0F, -0.5F, -4.0F, 1.0F, 1.0F, 8.0F)
                        .texOffs(32, 32)
                        .addBox(4.0F, -0.5F, -4.0F, 1.0F, 1.0F, 8.0F),
                PartPose.ZERO);
        root.addOrReplaceChild(
                "ring_outer",
                CubeListBuilder.create()
                        .texOffs(0, 48)
                        .addBox(-7.0F, -0.5F, -7.0F, 14.0F, 1.0F, 1.0F)
                        .texOffs(0, 48)
                        .addBox(-7.0F, -0.5F, 6.0F, 14.0F, 1.0F, 1.0F)
                        .texOffs(0, 48)
                        .addBox(-7.0F, -0.5F, -6.0F, 1.0F, 1.0F, 12.0F)
                        .texOffs(0, 48)
                        .addBox(6.0F, -0.5F, -6.0F, 1.0F, 1.0F, 12.0F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }

    public static LayerDefinition createTurretHeadLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild(
                "optic_crest",
                CubeListBuilder.create()
                        .texOffs(32, 0)
                        .addBox(-2.0F, -1.5F, -3.5F, 4.0F, 2.5F, 5.0F)
                        .texOffs(48, 0)
                        .addBox(-1.0F, -2.5F, -4.5F, 2.0F, 2.0F, 2.0F),
                PartPose.ZERO);
        root.addOrReplaceChild(
                "tier_wing_r",
                CubeListBuilder.create().texOffs(48, 32).addBox(-5.5F, -2.0F, -1.5F, 1.5F, 4.0F, 3.0F),
                PartPose.ZERO);
        root.addOrReplaceChild(
                "tier_wing_l",
                CubeListBuilder.create().texOffs(48, 32).mirror().addBox(4.0F, -2.0F, -1.5F, 1.5F, 4.0F, 3.0F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 64, 64);
    }
}
