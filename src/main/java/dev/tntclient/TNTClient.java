package dev.tntclient;

import dev.tntclient.modules.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerEntity;
import dev.tntclient.mixin.CameraAccessor;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TNTClient implements ClientModInitializer {
    public static final String ID = "tntclient";
    public static final Logger LOG = LoggerFactory.getLogger("TNT Client");

    @Override
    public void onInitializeClient() {
        ModuleManager.init();
        ConfigManager.load();

        ClientTickEvents.END_CLIENT_TICK.register(c -> ModuleManager.tick());
        HudElementRegistry.addLast(Identifier.of(ID, "overlay"), (ctx, tc) -> ModuleManager.renderHud(ctx, tc.getTickProgress(false)));
        // View/projection + camera position for HUD label projection (captured once per frame)
        WorldRenderEvents.END_EXTRACTION.register(ctx ->
                Render3D.capture(ctx.viewMatrix(), ctx.cullProjectionMatrix(), ((CameraAccessor) ctx.camera()).tnt$getPos()));
        // Queue see-through ESP primitives right before vanilla emits its own debug gizmos
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(ModuleManager::renderWorld);

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof HandledScreen<?> hs)
                ScreenEvents.afterRender(screen).register((s, ctx, mx, my, td) -> ModuleManager.renderSlots(hs, ctx));
        });

        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClient) return ActionResult.PASS;
            ActionResult r = Ignition.FireChargeQuickLight.guardBlock(player, world, hand, hit);
            if (r == ActionResult.FAIL) return r;
            Movement.BridgeSpeedMeter.record(player.getStackInHand(hand));
            return ActionResult.PASS;
        });
        UseItemCallback.EVENT.register((player, world, hand) ->
                world.isClient ? Ignition.FireChargeQuickLight.guardItem(player, hand) : ActionResult.PASS);
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient && entity instanceof PlayerEntity) {
                Visuals.TargetHUD.lastTarget = entity;
                Visuals.TargetHUD.lastTick = player.age;
                Movement.CombatTagTimer.trigger();
            }
            if (world.isClient) Movement.SprintResetIndicator.onAttack(player);
            return ActionResult.PASS;
        });
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            if (!overlay) Smp.SessionKillTracker.onMessage(msg.getString());
        });
        Visuals.WaypointsDeathBeam.registerCommands();
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> ModuleManager.shutdown());
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> ModuleManager.shutdown());
        LOG.info("TNT Client loaded with {} modules", ModuleManager.modules.size());
    }
}
