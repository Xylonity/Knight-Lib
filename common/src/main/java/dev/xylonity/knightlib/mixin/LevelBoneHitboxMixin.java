package dev.xylonity.knightlib.mixin;

import dev.xylonity.knightlib.api.entity.hitbox.internal.BoneHitboxLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import java.util.ArrayList;
import java.util.List;

@Mixin(Level.class)
public abstract class LevelBoneHitboxMixin implements BoneHitboxLevel {

    @Unique
    private final List<Entity> knightlib$boneHitboxHolders = new ArrayList<>();

    @Override
    public List<Entity> knightlib$getBoneHitboxHolders() {
        return knightlib$boneHitboxHolders;
    }

}
