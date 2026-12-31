package dev.xylonity.knightlib.client.event;

import dev.xylonity.knightlib.KnightLib;
import dev.xylonity.knightlib.api.bossbar.BossBarContext;
import dev.xylonity.knightlib.api.event.KnightLibEvents;
import dev.xylonity.knightlib.api.event.impl.client.*;
import dev.xylonity.knightlib.api.event.impl.interop.TickPhase;
import dev.xylonity.knightlib.client.animation.KnightLibAnimationAssets;
import dev.xylonity.knightlib.client.armor.KnightLibNeoForgeArmorRenderers;
import dev.xylonity.knightlib.client.event.impl.*;
import dev.xylonity.knightlib.client.screen.bossbar.BossBarApi;
import dev.xylonity.knightlib.client.screen.bossbar.BossBarLinks;
import dev.xylonity.knightlib.client.shader.post.interop.PostShaderManager;
import dev.xylonity.knightlib.client.shader.post.interop.PostShaderRenderStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.Optional;

public class KnightLibNeoForgeClientEvents {

    @EventBusSubscriber(modid = KnightLib.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class KnightLibClientModBus {

        @SubscribeEvent
        public static void clientSetup(FMLClientSetupEvent event) {
            event.enqueueWork(() -> {
                KnightLibEvents.CLIENT.dispatch(new ClientPacketHandlerRegistrationEvent());

                final EntityRendererRegistrationEventNeoForge rendererEvent = new EntityRendererRegistrationEventNeoForge();
                KnightLibEvents.CLIENT.dispatch(rendererEvent);

                final BlockEntityRendererRegistrationEventNeoForge beRendererEvent = new BlockEntityRendererRegistrationEventNeoForge();
                KnightLibEvents.CLIENT.dispatch(beRendererEvent);

                final BossBarRegistrationEvent bossBarEvent = new BossBarRegistrationEvent();
                KnightLibEvents.CLIENT.dispatch(bossBarEvent);

                KnightLibEvents.CLIENT.dispatch(new HumanoidAnimationRegistrationEvent());

                final RenderLayerRegistrationEventNeoForge renderLayerEvent = new RenderLayerRegistrationEventNeoForge();
                KnightLibEvents.CLIENT.dispatch(renderLayerEvent);

                KnightLibNeoForgeArmorRenderers.bootstrap();
            });

        }

        @SubscribeEvent
        public static void registerArmorModels(EntityRenderersEvent.RegisterLayerDefinitions event) {
            KnightLibEvents.CLIENT.dispatch(new ArmorModelRegistrationEventNeoForge(event));
        }

        @SubscribeEvent
        public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
            final MenuScreenRegistrationEventNeoForge menuScreenEvent = new MenuScreenRegistrationEventNeoForge();
            KnightLibEvents.CLIENT.dispatch(menuScreenEvent);

            menuScreenEvent.applyToForgeEvent(event);
        }

        @SubscribeEvent
        public static void registerParticleFactories(final RegisterParticleProvidersEvent event) {
            final ParticleProviderRegistrationEventNeoForge particleEvent = new ParticleProviderRegistrationEventNeoForge();
            KnightLibEvents.CLIENT.dispatch(particleEvent);

            particleEvent.applyToForgeEvent(event);
        }

        @SubscribeEvent
        public static void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
            final AdditionalModelsRegistrationEventNeoForge modelsEvent = new AdditionalModelsRegistrationEventNeoForge();
            KnightLibEvents.CLIENT.dispatch(modelsEvent);

            modelsEvent.applyToForgeEvent(event);
        }

        @SubscribeEvent(priority = EventPriority.HIGH)
        public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
            final KeyMappingRegistrationEventNeoForge keyEvent = new KeyMappingRegistrationEventNeoForge();
            KnightLibEvents.CLIENT.dispatch(keyEvent);

            keyEvent.applyToForgeEvent(event);
        }

        @SubscribeEvent
        public static void onRegisterShaders(RegisterShadersEvent event) {
            KnightLibEvents.CLIENT.dispatch(new CustomPostShaderRegistrationEvent(PostShaderManager::register));

            final ShaderRegistrationEventNeoForge shaderEvent = new ShaderRegistrationEventNeoForge(event);
            KnightLibEvents.CLIENT.dispatch(shaderEvent);
        }

        @SubscribeEvent
        public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener(new SimplePreparableReloadListener<Void>() {

                @Override
                protected @NotNull Void prepare(@NotNull ResourceManager resourceManager, @NotNull ProfilerFiller profiler) {
                    return null;
                }

                @Override
                protected void apply(@NotNull Void prepared, @NotNull ResourceManager resourceManager, @NotNull ProfilerFiller profiler) {
                    final Minecraft minecraft = Minecraft.getInstance();
                    KnightLibAnimationAssets.reload(resourceManager);
                    KnightLibEvents.CLIENT.dispatch(new ClientResourcesReloadedEvent(minecraft, resourceManager));
                }

            });

        }

    }

    @EventBusSubscriber(modid = KnightLib.MOD_ID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
    public static class KnightLibClientForgeBus {

        private static final Map<ResourceLocation, ClientRenderHudElementEvent.Element> HUD_ELEMENTS = Map.ofEntries(
                Map.entry(VanillaGuiLayers.CROSSHAIR, ClientRenderHudElementEvent.Element.CROSSHAIR),
                Map.entry(VanillaGuiLayers.HOTBAR, ClientRenderHudElementEvent.Element.HOTBAR),
                Map.entry(VanillaGuiLayers.PLAYER_HEALTH, ClientRenderHudElementEvent.Element.STATUS_BARS),
                Map.entry(VanillaGuiLayers.ARMOR_LEVEL, ClientRenderHudElementEvent.Element.STATUS_BARS),
                Map.entry(VanillaGuiLayers.FOOD_LEVEL, ClientRenderHudElementEvent.Element.STATUS_BARS),
                Map.entry(VanillaGuiLayers.AIR_LEVEL, ClientRenderHudElementEvent.Element.STATUS_BARS),
                Map.entry(VanillaGuiLayers.VEHICLE_HEALTH, ClientRenderHudElementEvent.Element.VEHICLE_HEALTH),
                Map.entry(VanillaGuiLayers.EXPERIENCE_BAR, ClientRenderHudElementEvent.Element.EXPERIENCE_BAR),
                Map.entry(VanillaGuiLayers.EXPERIENCE_LEVEL, ClientRenderHudElementEvent.Element.EXPERIENCE_BAR),
                Map.entry(VanillaGuiLayers.JUMP_METER, ClientRenderHudElementEvent.Element.JUMP_METER),
                Map.entry(VanillaGuiLayers.SELECTED_ITEM_NAME, ClientRenderHudElementEvent.Element.SELECTED_ITEM_NAME),
                Map.entry(VanillaGuiLayers.EFFECTS, ClientRenderHudElementEvent.Element.EFFECTS)
        );

        @SubscribeEvent(priority = EventPriority.LOW)
        public static void onClientTickPre(ClientTickEvent.Pre event) {
            KnightLibEvents.CLIENT.dispatch(new dev.xylonity.knightlib.api.event.impl.client.ClientTickEvent(Minecraft.getInstance(), TickPhase.START));
        }

        @SubscribeEvent(priority = EventPriority.LOW)
        public static void onClientTickPost(ClientTickEvent.Post event) {
            KnightLibEvents.CLIENT.dispatch(new dev.xylonity.knightlib.api.event.impl.client.ClientTickEvent(Minecraft.getInstance(), TickPhase.END));
        }

        @SubscribeEvent
        public static void onPlayerTickPre(PlayerTickEvent.Pre event) {
            dispatchPlayerTick(event, TickPhase.START);
        }

        @SubscribeEvent
        public static void onPlayerTickPost(PlayerTickEvent.Post event) {
            dispatchPlayerTick(event, TickPhase.END);
        }

        private static void dispatchPlayerTick(PlayerTickEvent event, TickPhase phase) {
            if (!event.getEntity().level().isClientSide()) {
                return;
            }

            final Minecraft minecraft = Minecraft.getInstance();
            final LocalPlayer localPlayer = minecraft.player;

            if (localPlayer == null || localPlayer != event.getEntity()) {
                return;
            }

            KnightLibEvents.CLIENT.dispatch(new ClientPlayerTickEvent(minecraft, localPlayer, phase));
        }

        @SubscribeEvent
        public static void onKeyInput(InputEvent.Key event) {
            KnightLibEvents.CLIENT.dispatch(new ClientKeyInputEvent(event.getKey(), event.getScanCode(), event.getAction(), event.getModifiers()));
        }

        @SubscribeEvent
        public static void onItemTooltip(ItemTooltipEvent event) {
            KnightLibEvents.CLIENT.dispatch(new ItemStackTooltipEvent(
                    event.getItemStack(), event.getToolTip(), event.getFlags()
            ));

        }

        @SubscribeEvent
        public static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
            final ResourceLocation layer = event.getName();
            final boolean modded = !ResourceLocation.DEFAULT_NAMESPACE.equals(layer.getNamespace());
            final ClientRenderHudElementEvent.Element element = modded ? ClientRenderHudElementEvent.Element.OTHER : HUD_ELEMENTS.get(layer);
            if (element == null) {
                return;
            }

            final ClientRenderHudElementEvent hudEvent = new ClientRenderHudElementEvent(Minecraft.getInstance(), event.getGuiGraphics(), element, modded ? layer : null);
            KnightLibEvents.CLIENT.dispatch(hudEvent);

            if (hudEvent.isCancelled()) {
                event.setCanceled(true);
            }

        }

        @SubscribeEvent
        public static void onRenderGui(RenderGuiEvent.Post event) {
            Minecraft minecraft = Minecraft.getInstance();
            float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);

            KnightLibEvents.CLIENT.dispatch(new ClientRenderGuiEvent(minecraft, event.getGuiGraphics(), partialTick));
        }

        @SubscribeEvent
        public static void onRenderLevel(RenderLevelStageEvent event) {
            PostShaderRenderStage stage;
            if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_SKY) {
                stage = PostShaderRenderStage.FRAME_BEGIN;
            }
            else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) {
                stage = PostShaderRenderStage.DEPTH_READY;
            }
            else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
                stage = PostShaderRenderStage.AFTER_TRANSLUCENT_BLOCKS;
            }
            else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
                stage = PostShaderRenderStage.AFTER_LEVEL;
            }
            else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
                stage = PostShaderRenderStage.AFTER_ENTITIES;
            }
            else {
                return;
            }

            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null) {
                return;
            }

            float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);

            Matrix4f projection = new Matrix4f(event.getProjectionMatrix());
            Matrix4f modelView = new Matrix4f(event.getPoseStack().last().pose());

            Vec3 cameraPosition = event.getCamera().getPosition();

            KnightLibEvents.CLIENT.dispatch(new ClientRenderLevelStageEvent(minecraft, stage, partialTick, projection, modelView, event.getCamera(), cameraPosition));
        }

        @SubscribeEvent
        public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
            final Minecraft minecraft = Minecraft.getInstance();
            KnightLibEvents.CLIENT.dispatch(new ClientLogoutEvent(minecraft));
        }

        @SubscribeEvent
        public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
            final Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.screen != null || minecraft.player == null) {
                return;
            }

            final ClientMouseScrollEvent scrollEvent = new ClientMouseScrollEvent(minecraft, event.getScrollDeltaY());
            KnightLibEvents.CLIENT.dispatch(scrollEvent);

            if (scrollEvent.isCancelled()) {
                event.setCanceled(true);
            }

        }

        @SubscribeEvent
        public static void onEntityJoin(EntityJoinLevelEvent event) {
            if (!event.getLevel().isClientSide()) {
                return;
            }

            Minecraft minecraft = Minecraft.getInstance();
            KnightLibEvents.CLIENT.dispatch(new ClientEntityJoinLevelEvent(minecraft, event.getLevel(), event.getEntity()));
        }

        @SubscribeEvent
        public static void onEntityLeave(EntityLeaveLevelEvent event) {
            if (!event.getLevel().isClientSide()) {
                return;
            }

            Minecraft minecraft = Minecraft.getInstance();
            KnightLibEvents.CLIENT.dispatch(new ClientEntityLeaveLevelEvent(minecraft, event.getLevel(), event.getEntity()));
        }

        @SubscribeEvent
        public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
            Minecraft minecraft = Minecraft.getInstance();
            KnightLibEvents.CLIENT.dispatch(new ClientLoginEvent(minecraft));
        }

        @SubscribeEvent
        public static void onLevelLoad(LevelEvent.Load event) {
            if (!event.getLevel().isClientSide()) {
                return;
            }

            final Level level = (Level) event.getLevel();
            final Minecraft minecraft = Minecraft.getInstance();
            KnightLibEvents.CLIENT.dispatch(new ClientWorldLoadEvent(minecraft, level));
        }

        @SubscribeEvent
        public static void onLevelUnload(LevelEvent.Unload event) {
            if (!event.getLevel().isClientSide()) {
                return;
            }

            final Level level = (Level) event.getLevel();
            final Minecraft minecraft = Minecraft.getInstance();
            KnightLibEvents.CLIENT.dispatch(new ClientWorldUnloadEvent(minecraft, level));
        }

        @SubscribeEvent
        public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
            LerpingBossEvent boss = event.getBossEvent();

            Optional<BossBarApi.BossBarEntry> match = BossBarApi.match(boss);
            if (match.isEmpty()) {
                return;
            }

            GuiGraphics gui = event.getGuiGraphics();
            int x = event.getX();
            int y = event.getY();

            event.setCanceled(true);

            BossBarLinks.Reference reference = BossBarLinks.INSTANCE.get(boss.getId());
            Entity entity = reference != null ? reference.resolve() : null;

            BossBarApi.BossBarEntry entry = match.get();
            BossBarContext context = new BossBarContext(boss, entity, reference != null ? reference.entityType() : null);

            if (entry.renderer() != null) {
                entry.renderer().render(gui, context, x, y);
            }
            else if (entry.legacyRenderer() != null) {
                entry.legacyRenderer().render(gui, boss, x, y);
            }

            if (entry.extraYPadding() != 0) {
                event.setIncrement(event.getIncrement() + entry.extraYPadding());
            }

        }

    }

}
