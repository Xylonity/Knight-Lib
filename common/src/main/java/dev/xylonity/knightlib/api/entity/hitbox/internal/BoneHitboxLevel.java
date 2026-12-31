package dev.xylonity.knightlib.api.entity.hitbox.internal;

import dev.xylonity.knightlib.api.entity.hitbox.BoneHitboxHolder;
import net.minecraft.world.entity.Entity;

import java.util.List;

/**
 * Loaded {@link BoneHitboxHolder} entities of a level
 */
public interface BoneHitboxLevel {

    List<Entity> knightlib$getBoneHitboxHolders();

    static void add(Entity entity) {
        if (entity instanceof BoneHitboxHolder && entity.level() instanceof BoneHitboxLevel level) {
            level.knightlib$getBoneHitboxHolders().add(entity);
        }

    }

    static void remove(Entity entity) {
        if (entity instanceof BoneHitboxHolder && entity.level() instanceof BoneHitboxLevel level) {
            level.knightlib$getBoneHitboxHolders().removeIf(holder -> holder == entity);
        }

    }

}
