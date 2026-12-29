package dev.xylonity.knightlib.mixin;

import dev.xylonity.knightlib.api.bossbar.BossBarContext;
import dev.xylonity.knightlib.client.screen.bossbar.BossBarApi;
import dev.xylonity.knightlib.client.screen.bossbar.BossBarLinks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossHealthOverlay.class)
public abstract class BossHealthOverlayMixin {

    @Unique
    private LerpingBossEvent knightlib$lastEvent;
    @Unique
    private boolean knightlib$skipNextName;

    @Inject(method = "drawBar(Lnet/minecraft/client/gui/GuiGraphics;IILnet/minecraft/world/BossEvent;)V", at = @At("HEAD"), cancellable = true)
    private void knightlib$drawBar(GuiGraphics gui, int x, int y, BossEvent event, CallbackInfo ci) {
        this.knightlib$lastEvent = null;
        this.knightlib$skipNextName = false;
        if (!(event instanceof LerpingBossEvent boss)) {
            return;
        }

        this.knightlib$lastEvent = boss;

        final BossBarApi.BossBarEntry entry = BossBarApi.match(boss).orElse(null);
        if (entry == null) {
            return;
        }

        if (entry.renderer() != null) {
            final BossBarLinks.Reference reference = BossBarLinks.INSTANCE.get(boss.getId());
            final Entity entity = reference != null ? reference.resolve() : null;
            entry.renderer().render(gui, new BossBarContext(boss, entity, reference != null ? reference.entityType() : null), x, y);
        }
        else if (entry.legacyRenderer() != null) {
            entry.legacyRenderer().render(gui, boss, x, y);
        }
        else {
            return;
        }

        this.knightlib$skipNextName = entry.hideVanillaName();

        ci.cancel();
    }

    @ModifyVariable(method = "render", at = @At("STORE"), ordinal = 0, require = 0)
    private Component knightlib$hideName(Component name) {
        return this.knightlib$skipNextName ? Component.empty() : name;
    }

    @ModifyVariable(method = "render", at = @At(value = "STORE", ordinal = 1), index = 3, require = 0)
    private int knightlib$extraPadding(int j) {
        if (this.knightlib$lastEvent == null) return j;

        return j + BossBarApi.match(this.knightlib$lastEvent).map(BossBarApi.BossBarEntry::extraYPadding).orElse(0);
    }

}