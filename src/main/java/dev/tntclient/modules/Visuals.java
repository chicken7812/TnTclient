package dev.tntclient.modules;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.tntclient.*;
import dev.tntclient.Module;
import dev.tntclient.gui.ClickGuiScreen;
import dev.tntclient.gui.HudEditorScreen;
import dev.tntclient.mixin.SimpleOptionAccessor;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.InputUtil;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Category 6: Visuals & HUD (modules 51-60). */
public final class Visuals {
    private Visuals() {}

    // 51
    public static class SmoothClickGUI extends Module {
        public SmoothClickGUI() {
            super("Smooth ClickGUI", "Animated, searchable menu (default RSHIFT, right-click a row to rebind)", Category.VISUALS);
            enabled = true; key = GLFW.GLFW_KEY_RIGHT_SHIFT;
        }
        private void open() { if (!(mc.currentScreen instanceof ClickGuiScreen)) mc.setScreen(new ClickGuiScreen()); }
        @Override public void toggle() { }
        @Override public void onKeyPress() { open(); }
        @Override public boolean active() { return false; }
    }

    // 52
    public static class HudLayoutEditor extends Module {
        public HudLayoutEditor() { super("HUD Layout Editor", "Drag-and-drop canvas with grid snapping for every HUD widget", Category.VISUALS); enabled = true; }
        @Override public void toggle() { mc.setScreen(new HudEditorScreen()); }
        @Override public void onKeyPress() { toggle(); }
        @Override public boolean active() { return false; }
    }

    // 53
    public static class LowFireNoSmoke extends Module {
        public LowFireNoSmoke() { super("Low Fire & No-Smoke", "Lowers first-person fire 65% and hides blinding TNT smoke / explosion particles", Category.VISUALS); intrusive(); }
    }

    // 54
    public static class TargetHUD extends Module {
        public static Entity lastTarget; public static int lastTick;
        public TargetHUD() { super("Target HUD", "Glass card: head, health, absorption, armor, Blast Protection", Category.VISUALS); hud(170, 6, 150, 46); }
        @Override public void hud(DrawContext c, float dt) {
            LivingEntity t = mc.targetedEntity instanceof PlayerEntity p ? p
                    : (lastTarget instanceof LivingEntity l && l.isAlive() && mc.player.age - lastTick < 100 ? l : null);
            if (t == null) return;
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            int tx = x + 6;
            if (t instanceof PlayerEntity pe && mc.getNetworkHandler() != null) {
                PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(pe.getUuid());
                if (e != null) { PlayerSkinDrawer.draw(c, e.getSkinTextures(), x + 5, y + 5, 32); tx = x + 42; }
            }
            Theme.text(c, t.getName().getString(), tx, y + 5, 0xFFFFFFFF);
            int bw = x + hudW - 6 - tx;
            float hp = t.getHealth(), max = Math.max(1f, t.getMaxHealth());
            c.fill(tx, y + 17, tx + bw, y + 23, 0xFF22222C);
            c.fill(tx, y + 17, tx + (int) (bw * MathHelper.clamp(hp / max, 0, 1)), y + 23, Theme.mix(0xFFFF3B3B, 0xFF55FF77, MathHelper.clamp(hp / max, 0, 1)));
            float ab = t.getAbsorptionAmount();
            if (ab > 0) c.fill(tx, y + 24, tx + (int) (bw * MathHelper.clamp(ab / 20f, 0, 1)), y + 26, 0xFFFFD040);
            Theme.text(c, String.format("%.1f", hp) + (ab > 0 ? String.format(" +%.1f", ab) : "") + "  Armor " + t.getArmor(), tx, y + 29, 0xFFE0E0EA);
            Theme.text(c, "Blast Prot " + BlastMath.blastPct(t) + "%", tx, y + 38 - 1, 0xFFFFA030);
        }
    }

    // 55
    public static class ArmorBlastProtHUD extends Module {
        private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        public ArmorBlastProtHUD() { super("Armor & BlastProt HUD", "Worn armor with durability numbers and BP level badges", Category.VISUALS); hud(330, 130, 100, 76); }
        @Override public void hud(DrawContext c, float dt) {
            int x = (int) hudX, y = (int) hudY;
            Theme.glass(c, x, y, hudW, hudH);
            for (int i = 0; i < 4; i++) {
                ItemStack s = mc.player.getEquippedStack(SLOTS[i]);
                int ry = y + 3 + i * 18;
                if (s.isEmpty()) { Theme.text(c, "-", x + 8, ry + 5, 0xFF606070); continue; }
                c.drawItem(s, x + 4, ry);
                int left = s.getMaxDamage() - s.getDamage();
                float f = s.getMaxDamage() == 0 ? 1f : (float) left / s.getMaxDamage();
                Theme.text(c, String.valueOf(left), x + 24, ry + 5, Theme.mix(0xFFFF3B3B, 0xFF55FF77, f));
                int bp = U.enchLevel(s, Enchantments.BLAST_PROTECTION);
                String badge = "BP" + bp;
                c.fill(x + hudW - 28, ry + 3, x + hudW - 4, ry + 14, bp > 0 ? Theme.a(Theme.accent, 0.5f) : 0x55000000);
                Theme.text(c, badge, x + hudW - 26, ry + 4, bp > 0 ? 0xFFFFFFFF : 0xFF808090);
            }
        }
    }

    // 56
    public static class KeystrokesCPS extends Module {
        private final ArrayDeque<Long> lmb = new ArrayDeque<>(), rmb = new ArrayDeque<>();
        private boolean pl, pr;
        public KeystrokesCPS() { super("Keystrokes & CPS", "Translucent WASD + mouse + space overlay with live CPS", Category.VISUALS); hud(120, 134, 80, 98); }
        private void key(DrawContext c, int x, int y, int w, int h, String l, boolean down) {
            c.fill(x, y, x + w, y + h, down ? Theme.a(Theme.accent, 0.6f) : 0x70000000);
            c.drawStrokedRectangle(x, y, w, h, Theme.a(Theme.accent, down ? 1f : 0.4f));
            Theme.textC(c, l, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        }
        @Override public void hud(DrawContext c, float dt) {
            long now = System.currentTimeMillis(), win = mc.getWindow().getHandle();
            boolean l = mc.currentScreen == null && GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
            boolean r = mc.currentScreen == null && GLFW.glfwGetMouseButton(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
            if (l && !pl) lmb.addLast(now);
            if (r && !pr) rmb.addLast(now);
            pl = l; pr = r;
            while (!lmb.isEmpty() && now - lmb.peekFirst() > 1000) lmb.pollFirst();
            while (!rmb.isEmpty() && now - rmb.peekFirst() > 1000) rmb.pollFirst();
            int x = (int) hudX, y = (int) hudY;
            var o = mc.options;
            key(c, x + 28, y, 24, 24, "W", o.forwardKey.isPressed());
            key(c, x, y + 26, 24, 24, "A", o.leftKey.isPressed());
            key(c, x + 28, y + 26, 24, 24, "S", o.backKey.isPressed());
            key(c, x + 56, y + 26, 24, 24, "D", o.rightKey.isPressed());
            key(c, x, y + 52, 39, 20, "LMB " + lmb.size(), l);
            key(c, x + 41, y + 52, 39, 20, "RMB " + rmb.size(), r);
            key(c, x, y + 74, 80, 16, "SPACE", o.jumpKey.isPressed());
            Theme.textC(c, "CPS " + lmb.size() + " | " + rmb.size(), x + 40, y + 92 - 1, 0xFFB0B0C0);
        }
    }

    // 57
    public static class Fullbright extends Module {
        private double old = -1;
        public Fullbright() { super("Fullbright", "Gamma override for caves and obsidian boxes", Category.VISUALS); intrusive(); }
        private static void set(double v) { ((SimpleOptionAccessor) (Object) mc.options.getGamma()).tnt$setValue(v); }
        private void restore() {
            if (old >= 0 && mc.options != null) set(Math.min(old, 1.0));
            old = -1;
        }
        @Override public void tick() {
            if (old < 0) old = mc.options.getGamma().getValue();
            if (mc.options.getGamma().getValue() < 15.0) set(16.0);
        }
        @Override public void onDisable() { restore(); }
        @Override public void onShutdown() { restore(); }
    }

    // 58
    public static class Freelook extends Module {
        public static boolean active; public static float yaw, pitch;
        public Freelook() { super("Freelook (360)", "Hold ALT to look around while your movement direction stays locked", Category.VISUALS); intrusive(); }
        public static boolean live() { return active && ModuleManager.on(Freelook.class); }
        @Override public void tick() {
            var w = mc.getWindow();
            boolean alt = mc.currentScreen == null && (InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_LEFT_ALT) || InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_RIGHT_ALT));
            if (alt && !active && mc.options.getPerspective().isFirstPerson()) { active = true; yaw = mc.player.getYaw(); pitch = mc.player.getPitch(); }
            else if (!alt && active) active = false;
        }
        @Override public void onDisable() { active = false; }
        @Override public void onShutdown() { active = false; }
    }

    // 59
    public static class SmoothZoom extends Module {
        private static float cur = 1f, prev = 1f;
        private double baseSens = -1;
        public SmoothZoom() { super("Smooth Zoom", "Hold C for smooth zoom with scaled mouse sensitivity", Category.VISUALS); intrusive(); }
        public static float factor(float t) { return MathHelper.lerp(t, prev, cur); }
        private static void sens(double v) { mc.options.getMouseSensitivity().setValue(v); }
        @Override public void tick() {
            boolean want = mc.currentScreen == null && InputUtil.isKeyPressed(mc.getWindow(), GLFW.GLFW_KEY_C);
            prev = cur;
            cur += ((want ? 0.23f : 1f) - cur) * 0.35f;
            if (want && baseSens < 0) baseSens = mc.options.getMouseSensitivity().getValue();
            if (baseSens >= 0) {
                if (want || cur < 0.995f) sens(baseSens * MathHelper.clamp(cur, 0.1f, 1f));
                else { sens(baseSens); baseSens = -1; cur = prev = 1f; }
            }
        }
        private void reset() { cur = prev = 1f; if (baseSens >= 0 && mc.options != null) sens(baseSens); baseSens = -1; }
        @Override public void onDisable() { reset(); }
        @Override public void onShutdown() { reset(); }
    }

    // 60
    public static class WaypointsDeathBeam extends Module {
        public static class Wp { public String name, dim; public double x, y, z; }
        private boolean wasDead;
        public WaypointsDeathBeam() { super("Waypoints & Death Beam", "Saved coordinates (/tntwp add|remove|list, or the module key) + beam at your death", Category.VISUALS); }

        private static String dim() { return U.mc.world.getRegistryKey().getValue().toString(); }
        private static void add(String name) {
            Wp w = new Wp();
            w.name = name; w.dim = dim(); w.x = U.mc.player.getX(); w.y = U.mc.player.getY(); w.z = U.mc.player.getZ();
            ConfigManager.data.waypoints.removeIf(o -> o.name.equalsIgnoreCase(name));
            ConfigManager.data.waypoints.add(w);
            ConfigManager.dirty();
        }

        public static void registerCommands() {
            ClientCommandRegistrationCallback.EVENT.register((d, access) -> d.register(
                ClientCommandManager.literal("tntwp")
                    .then(ClientCommandManager.literal("add").then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(c -> {
                        if (U.ok()) { add(StringArgumentType.getString(c, "name")); c.getSource().sendFeedback(Text.literal("Waypoint saved: " + StringArgumentType.getString(c, "name"))); }
                        return 1;
                    })))
                    .then(ClientCommandManager.literal("remove").then(ClientCommandManager.argument("name", StringArgumentType.word()).executes(c -> {
                        String n = StringArgumentType.getString(c, "name");
                        boolean r = ConfigManager.data.waypoints.removeIf(o -> o.name.equalsIgnoreCase(n));
                        ConfigManager.dirty();
                        c.getSource().sendFeedback(Text.literal(r ? "Removed " + n : "No waypoint named " + n));
                        return 1;
                    })))
                    .then(ClientCommandManager.literal("list").executes(c -> {
                        for (Wp w : ConfigManager.data.waypoints)
                            c.getSource().sendFeedback(Text.literal(String.format("%s: %.0f %.0f %.0f (%s)", w.name, w.x, w.y, w.z, w.dim)));
                        return 1;
                    }))));
        }

        @Override public void onKeyPress() {
            if (!U.ok()) return;
            add("WP" + (ConfigManager.data.waypoints.size() + 1));
            mc.inGameHud.getChatHud().addMessage(Text.literal("\u00A7c[TNT] \u00A7fWaypoint saved"));
        }

        @Override public void tick() {
            boolean dead = mc.player.getHealth() <= 0;
            if (dead && !wasDead) { add("Death"); mc.inGameHud.getChatHud().addMessage(Text.literal("\u00A7c[TNT] \u00A7fDeath point saved")); }
            wasDead = dead;
        }

        @Override public void render3D(Render3D r) {
            String dim = dim();
            for (Wp w : ConfigManager.data.waypoints) {
                if (!dim.equals(w.dim)) continue;
                boolean death = "Death".equalsIgnoreCase(w.name);
                int col = death ? 0xFFFF3B3B : Theme.accent;
                double hw = death ? 0.3 : 0.12;
                Box beam = new Box(w.x - hw, w.y, w.z - hw, w.x + hw, w.y + 320, w.z + hw);
                r.fill(beam, Theme.a(col, death ? 0.35f : 0.2f));
                r.box(beam, Theme.a(col, 0.8f));
                r.circle(new Vec3d(w.x, w.y + 0.05, w.z), 1.0, col);
            }
        }

        @Override public void hud(DrawContext c, float dt) {
            String dim = dim();
            for (Wp w : ConfigManager.data.waypoints) {
                if (!dim.equals(w.dim)) continue;
                double d = mc.player.getEntityPos().distanceTo(new Vec3d(w.x, w.y, w.z));
                Render3D.label(c, new Vec3d(w.x, w.y + 2.5, w.z), String.format("%s  %.0fm", w.name, d), "Death".equalsIgnoreCase(w.name) ? 0xFFFF3B3B : 0xFFFFFFFF);
            }
        }
    }
}
