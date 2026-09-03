package com.dorosz.dropzone.ai.pathfinding;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;

public class CompanionMoveControl extends MoveControl {

    public CompanionMoveControl(Mob mob) {
        super(mob);
    }

    @Override
    public void tick() {
        if (this.operation == Operation.MOVE_TO && this.mob.onClimbable()) {
            tickClimbing();
            return;
        }
        super.tick();
    }

    private void tickClimbing() {
        this.operation = Operation.WAIT;
        double xDif = this.wantedX - this.mob.getX();
        double zDif = this.wantedZ - this.mob.getZ();
        double yDif = this.wantedY - this.mob.getY();
        double distSqr = xDif * xDif + yDif * yDif + zDif * zDif;
        if (distSqr < (double) MoveControl.MIN_SPEED_SQR) {
            this.mob.setZza(0.0F);
            return;
        }

        float yaw = (float) (Mth.atan2(zDif, xDif) * 180.0F / (float) Math.PI) - 90.0F;
        this.mob.setYRot(this.rotlerp(this.mob.getYRot(), yaw, 90.0F));
        this.mob.setSpeed((float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED)));
    }
}
