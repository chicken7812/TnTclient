package dev.tntclient;

import dev.tntclient.mixin.HandledScreenAccessor;
import dev.tntclient.modules.*;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;

import java.util.*;

public final class ModuleManager {
    private ModuleManager() {}
    private static final MinecraftClient mc = MinecraftClient.getInstance();
    public static final List<Module> modules = new ArrayList<>();
    private static final Map<Class<?>, Module> byClass = new HashMap<>();

    private static void reg(Module m) { modules.add(m); byClass.put(m.getClass(), m); }

    public static void init() {
        // Category 1: Ignition & Place
        reg(new Ignition.AutoIgnite()); reg(new Ignition.FireChargeQuickLight()); reg(new Ignition.RapidTntChain());
        reg(new Ignition.SilentSwapHelper()); reg(new Ignition.AutoLightUnprimed()); reg(new Ignition.FlintDurabilityGuard());
        reg(new Ignition.WaterAntiExtinguish()); reg(new Ignition.AutoTrapBlueprint()); reg(new Ignition.TowerDropAssist());
        reg(new Ignition.RedstoneBackup());
        // Category 2: Blast Physics
        reg(new Blast.TNTFuseTimer()); reg(new Blast.BlastRadiusRings()); reg(new Blast.LiveDamageCalc());
        reg(new Blast.SelfLethalWarning()); reg(new Blast.EnemyLethalIndicator()); reg(new Blast.KnockbackVector());
        reg(new Blast.ChainReactionSim()); reg(new Blast.BlastProtScanner()); reg(new Blast.OcclusionRaycaster());
        reg(new Blast.MultiTNTStacker());
        // Category 3: Defense & Tank
        reg(new Defense.FeetBlockHighlight()); reg(new Defense.SmartShieldAngle()); reg(new Defense.ShieldDisableTimer());
        reg(new Defense.TotemPopCounter()); reg(new Defense.QuickTotemHighlight()); reg(new Defense.WaterClutchAssist());
        reg(new Defense.AutoExtinguishCue()); reg(new Defense.CobwebEscapeHelper()); reg(new Defense.BlastBoxExitFinder());
        reg(new Defense.SafeZonePathfinder());
        // Category 4: Movement
        reg(new Movement.PearlTrajectory()); reg(new Movement.TntJumpSync()); reg(new Movement.SprintResetIndicator());
        reg(new Movement.BridgeSpeedMeter()); reg(new Movement.HoleCraterESP()); reg(new Movement.EdgeGuardWarning());
        reg(new Movement.ElytraSwapHelper()); reg(new Movement.WindChargeArc()); reg(new Movement.CombatTagTimer());
        reg(new Movement.StrafeOrbitGuide());
        // Category 5: SMP Utility
        reg(new Smp.HotbarTntRefill()); reg(new Smp.KitRestockChecker()); reg(new Smp.AntiTrapRedstoneESP());
        reg(new Smp.DispenserTrapAlert()); reg(new Smp.PotionTimerCue()); reg(new Smp.GappleCounter());
        reg(new Smp.LootVacuumFilter()); reg(new Smp.SessionKillTracker()); reg(new Smp.ConfigProfileSwitcher());
        reg(new Smp.AntiCheatSafeMode());
        // Category 6: Visuals & HUD
        reg(new Visuals.SmoothClickGUI()); reg(new Visuals.HudLayoutEditor()); reg(new Visuals.LowFireNoSmoke());
        reg(new Visuals.TargetHUD()); reg(new Visuals.ArmorBlastProtHUD()); reg(new Visuals.KeystrokesCPS());
        reg(new Visuals.Fullbright()); reg(new Visuals.Freelook()); reg(new Visuals.SmoothZoom());
        reg(new Visuals.WaypointsDeathBeam());
        if (modules.size() != 60) TNTClient.LOG.warn("Expected 60 modules, registered {}", modules.size());
    }

    @SuppressWarnings("unchecked")
    public static <T extends Module> T get(Class<T> c) { return (T) byClass.get(c); }

    public static boolean on(Class<? extends Module> c) {
        Module m = byClass.get(c);
        return m != null && m.active();
    }

    public static boolean safeMode() {
        Module m = byClass.get(Smp.AntiCheatSafeMode.class);
        return m != null && m.enabled;
    }

    public static List<Module> in(Category c) {
        List<Module> l = new ArrayList<>();
        for (Module m : modules) if (m.category == c) l.add(m);
        return l;
    }

    private static void fail(Module m, Throwable t) {
        TNTClient.LOG.error("Module '" + m.name + "' crashed and was disabled", t);
        m.enabled = false;
    }

    public static void tick() {
        ConfigManager.tick();
        if (!U.ok()) return;
        try { BlastMath.update(); } catch (Throwable t) { TNTClient.LOG.error("BlastMath", t); }
        var win = mc.getWindow();
        for (Module m : modules) {
            int k = m.key;
            if (m instanceof Visuals.SmoothClickGUI && k <= 0) k = org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT;
            if (k > 0 && mc.currentScreen == null) {
                boolean down = InputUtil.isKeyPressed(win, k);
                if (down && !m.keyDown) m.onKeyPress();
                m.keyDown = down;
            } else m.keyDown = false;
            if (m.active()) try { m.tick(); } catch (Throwable t) { fail(m, t); }
        }
    }

    public static void renderWorld(WorldRenderContext ctx) {
        if (!U.ok()) return;
        Render3D r = Render3D.begin();
        for (Module m : modules) if (m.active()) try { m.render3D(r); } catch (Throwable t) { fail(m, t); }
        r.flush(ctx.worldRenderer());
    }

    private static float pulse() { return 0.55f + 0.35f * (float) Math.sin(System.currentTimeMillis() / 140.0); }

    public static void renderHud(DrawContext c, float dt) {
        if (!U.ok() || mc.options.hudHidden) return;
        int sw = c.getScaledWindowWidth(), sh = c.getScaledWindowHeight();
        var inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getStack(i);
            int col = 0;
            for (Module m : modules) if (m.active()) { col = m.hotbarColor(i, s); if (col != 0) break; }
            if (col != 0) {
                int x = sw / 2 - 91 + i * 20, y = sh - 22;
                c.fill(x + 1, y + 1, x + 21, y + 21, Theme.a(col, 0.18f));
                c.drawStrokedRectangle(x, y, 22, 22, Theme.a(col, pulse()));
            }
        }
        for (Module m : modules) if (m.active()) try { m.hud(c, dt); } catch (Throwable t) { fail(m, t); }
    }

    public static void renderSlots(HandledScreen<?> s, DrawContext c) {
        if (!U.ok()) return;
        HandledScreenAccessor acc = (HandledScreenAccessor) s;
        for (Slot slot : s.getScreenHandler().slots) {
            ItemStack st = slot.getStack();
            if (st.isEmpty()) continue;
            int col = 0;
            for (Module m : modules) if (m.active()) { col = m.slotColor(slot, st); if (col != 0) break; }
            if (col != 0) {
                int x = acc.tnt$getX() + slot.x - 1, y = acc.tnt$getY() + slot.y - 1;
                c.fill(x, y, x + 18, y + 18, Theme.a(col, 0.2f));
                c.drawStrokedRectangle(x, y, 18, 18, Theme.a(col, pulse()));
            }
        }
    }

    public static void shutdown() {
        for (Module m : modules) try { m.onShutdown(); } catch (Throwable ignored) {}
        ConfigManager.save();
    }
}
