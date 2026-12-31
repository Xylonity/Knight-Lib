package dev.xylonity.knightlib.api.entity.hitbox;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public class BoneHitResult extends EntityHitResult {

    private final BoneHitbox hitbox;

    public BoneHitResult(Entity entity, Vec3 location, BoneHitbox hitbox) {
        super(entity, location);
        this.hitbox = hitbox;
    }

    public BoneHitbox getHitbox() {
        return hitbox;
    }

}