package com.dorosz.dropzone.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Companion Customization - a small adaptation of InventoryScreen's own real, public, static
 * GUI-space entity-rendering helpers. renderEntityInInventoryFollowsAngle/renderEntityInInventory
 * (confirmed via decompiled source) both route through the exact same
 * EntityRenderDispatcher.render(...) call the in-world pipeline uses, just redirected into GUI
 * space with scissor-clipping - real vanilla machinery, not custom rendering code, and the entity
 * passed in doesn't need to be real/world-spawned (confirmed: Mob's own constructor skips
 * registerGoals() entirely for a client-Level instance - see SkinPickerGrid's own doc comment).
 *
 * renderEntityInInventoryFollowsAngle itself is built around vanilla's own "follow the mouse
 * cursor" use case (its angleX/angleY parameters are atan()-derived from a mouse offset, then
 * multiplied by a small fixed 20/40-degree range internally, verified against its real
 * decompiled body) - not suited to the Customize tab's "continuously spinning like NameMC"
 * thumbnails/big-preview. This adapts that same method's own internal body (verified, not
 * guessed) to take a real, externally-driven full 0-360 yaw instead of a mouse-derived one,
 * dropping the mouse-follow math entirely; renderEntityInInventory itself (the lower-level call
 * both this and vanilla's own method ultimately delegate to) is used completely unchanged.
 */
public final class EntityPreviewRenderer {
    private EntityPreviewRenderer() {}

    /**
     * Vanilla's own real player-preview call (InventoryScreen.renderBg's own body) is the only
     * tuned reference point that exists for "how big should the model render inside a box this
     * size" - a 49x70 box paired with scale=30, no formula behind it, just a hand-picked value
     * for that one specific box. First version of this method took `scale` as a caller-supplied
     * raw int (mirroring that call site too literally) - Peter's own report ("can't see the whole
     * model") traced back to callers reusing their own box-size constant AS the scale value
     * directly (e.g. a 150px box passed scale=150, five times vanilla's own real 30-for-70px
     * ratio), massively over-zooming and clipping head/feet outside the scissor box. Fixed by
     * deriving scale internally from the box's own limiting dimension, proportional to vanilla's
     * one real reference pairing - every caller now gets a correctly-fitted render for whatever
     * box size it hands in, with no per-call-site magic number to get wrong.
     */
    private static final float REFERENCE_BOX_SIZE = 70.0F;
    private static final float REFERENCE_SCALE = 30.0F;

    /**
     * @param yOffset      vertical camera offset in blocks, same units/sign as vanilla's own
     *                     renderEntityInInventoryFollowsAngle - 0 centers on the entity's own
     *                     vertical middle.
     * @param bodyYawDegrees the entity's displayed facing, advanced by the caller each render
     *                     call for a continuous spin - NOT mouse-derived.
     */
    public static void renderRotating(
            GuiGraphics guiGraphics, int x1, int y1, int x2, int y2, float yOffset,
            float bodyYawDegrees, LivingEntity entity
    ) {
        float centerX = (float) (x1 + x2) / 2.0F;
        float centerY = (float) (y1 + y2) / 2.0F;
        // The box's own limiting dimension - min(width, height), not just height - so a box
        // that's wider than it is tall (or vice versa) still fits correctly; see this class's
        // own doc comment for why this is derived rather than caller-supplied.
        float scale = REFERENCE_SCALE * Math.min(x2 - x1, y2 - y1) / REFERENCE_BOX_SIZE;
        guiGraphics.enableScissor(x1, y1, x2, y2);

        // Mirrors renderEntityInInventoryFollowsAngle's own real quaternion construction exactly
        // (rotateZ(PI), then a real vertical-tilt component it also passes through as the
        // separate cameraOrientation parameter) - just with the tilt pinned to 0 (identity) for a
        // level spin, rather than derived from a mouse Y offset.
        Quaternionf tilt = new Quaternionf();
        Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).mul(tilt);

        float prevBodyRot = entity.yBodyRot;
        float prevYRot = entity.getYRot();
        float prevXRot = entity.getXRot();
        float prevYHeadRotO = entity.yHeadRotO;
        float prevYHeadRot = entity.yHeadRot;

        entity.yBodyRot = bodyYawDegrees;
        entity.setYRot(bodyYawDegrees);
        entity.setXRot(0.0F);
        entity.yHeadRot = entity.getYRot();
        entity.yHeadRotO = entity.getYRot();

        float entityScale = entity.getScale();
        Vector3f translate = new Vector3f(0.0F, entity.getBbHeight() / 2.0F + yOffset * entityScale, 0.0F);
        float finalScale = scale / entityScale;
        InventoryScreen.renderEntityInInventory(guiGraphics, centerX, centerY, finalScale, translate, pose, tilt, entity);

        entity.yBodyRot = prevBodyRot;
        entity.setYRot(prevYRot);
        entity.setXRot(prevXRot);
        entity.yHeadRotO = prevYHeadRotO;
        entity.yHeadRot = prevYHeadRot;

        guiGraphics.disableScissor();
    }
}
