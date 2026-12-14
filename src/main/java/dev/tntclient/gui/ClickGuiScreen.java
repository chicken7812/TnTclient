package dev.tntclient.gui;

import dev.tntclient.*;
import dev.tntclient.Module;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Dark-glass ClickGUI: category tabs, live search, smooth scrolling, right-click keybinding. */
public class ClickGuiScreen extends Screen {
    private static final int W = 560, H = 360, SIDE = 132, ROW = 32, HEAD = 34;

    private Category cat = Category.IGNITION;
    private final StringBuilder search = new StringBuilder();
    private float anim = 0f, scroll = 0f, targetScroll = 0f;
    private boolean closing;
    private long last = System.nanoTime();
    private Module binding;

    public ClickGuiScreen() { super(Text.literal("TNT Client")); }

    @Override public boolean shouldPause() { return false; }
    @Override public void close() { closing = true; }

    private static float ease(float t) { float f = 1 - t; return 1 - f * f * f; }

    private List<Module> visible() {
        List<Module> out = new ArrayList<>();
        String q = search.toString().toLowerCase(Locale.ROOT).trim();
        for (Module m : ModuleManager.modules) {
            if (q.isEmpty() ? m.category == cat : (m.name.toLowerCase(Locale.ROOT).contains(q) || m.desc.toLowerCase(Locale.ROOT).contains(q)))
                out.add(m);
        }
        return out;
    }

    private int px() { return (width - W) / 2; }
    private int py() { return (height - H) / 2; }
    private int cx() { return px() + SIDE + 8; }
    private int cy() { return py() + HEAD + 8; }
    private int cw() { return W - SIDE - 16; }
    private int ch() { return H - HEAD - 16; }

    @Override
    public void render(DrawContext c, int mx, int my, float partial) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        anim = MathHelper.clamp(anim + (closing ? -1 : 1) * dt * 6f, 0f, 1f);
        if (closing && anim <= 0f) {
            ConfigManager.save();
            client.setScreen(null);
            return;
        }
        float e = ease(anim);
        int acc = Theme.accent;
        c.fill(0, 0, width, height, Theme.a(0xFF000000, 0.45f * e));

        int x = px(), y = py() + (int) ((1 - e) * 24);
        c.fill(x, y, x + W, y + H, Theme.a(0xFF0C0C12, 0.93f * e));
        c.drawStrokedRectangle(x, y, W, H, Theme.a(acc, 0.6f * e));
        c.fill(x, y, x + W, y + 2, Theme.a(acc, e));
        c.fill(x, y + HEAD, x + W, y + HEAD + 1, Theme.a(0xFFFFFFFF, 0.08f * e));
        c.fill(x + SIDE, y + HEAD, x + SIDE + 1, y + H, Theme.a(0xFFFFFFFF, 0.08f * e));

        // header
        Theme.text(c, "TNT", x + 12, y + 13, Theme.a(acc, e));
        Theme.text(c, "CLIENT", x + 12 + Theme.w("TNT ") , y + 13, Theme.a(0xFFFFFFFF, e));
        int sx = x + W - 200, sy = y + 8;
        c.fill(sx, sy, sx + 150, sy + 18, Theme.a(0xFF000000, 0.45f * e));
        c.drawStrokedRectangle(sx, sy, 150, 18, Theme.a(acc, 0.4f * e));
        boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
        String shown = search.length() == 0 ? "Search modules..." : search + (caret ? "|" : "");
        Theme.text(c, shown, sx + 5, sy + 5, Theme.a(search.length() == 0 ? 0xFF808090 : 0xFFFFFFFF, e));
        // accent swatches
        int swx = x + 120;
        for (int i = 0; i < Theme.PRESETS.length; i++) {
            int bx = swx + i * 14;
            c.fill(bx, y + 12, bx + 10, y + 22, Theme.a(Theme.PRESETS[i], e));
            if (Theme.PRESETS[i] == acc) c.drawStrokedRectangle(bx - 1, y + 11, 12, 12, Theme.a(0xFFFFFFFF, e));
        }

        // tabs
        int ty = y + HEAD + 8;
        for (Category k : Category.values()) {
            boolean sel = k == cat && search.length() == 0;
            boolean hov = mx >= x + 6 && mx < x + SIDE - 6 && my >= ty && my < ty + 30;
            if (sel) {
                c.fill(x + 6, ty, x + SIDE - 6, ty + 30, Theme.a(acc, 0.18f * e));
                c.fill(x + 6, ty, x + 9, ty + 30, Theme.a(acc, e));
            } else if (hov) c.fill(x + 6, ty, x + SIDE - 6, ty + 30, Theme.a(0xFFFFFFFF, 0.05f * e));
            int on = 0, tot = 0;
            for (Module m : ModuleManager.in(k)) { tot++; if (m.enabled) on++; }
            Theme.text(c, k.label, x + 16, ty + 6, Theme.a(sel ? 0xFFFFFFFF : 0xFFB0B0C0, e));
            Theme.text(c, on + "/" + tot + " active", x + 16, ty + 18, Theme.a(sel ? acc : 0xFF707080, e));
            ty += 34;
        }
        Theme.text(c, "Right-click = bind key", x + 10, y + H - 24, Theme.a(0xFF707080, e));
        Theme.text(c, "ESC / key = close", x + 10, y + H - 14, Theme.a(0xFF707080, e));

        // content with scissor + smooth scroll
        List<Module> list = visible();
        int content = list.size() * ROW;
        float max = Math.max(0, content - ch());
        targetScroll = MathHelper.clamp(targetScroll, 0, max);
        scroll += (targetScroll - scroll) * Math.min(1f, dt * 14f);
        int cx = cx(), cy = cy() + (int) ((1 - e) * 24), cw = cw(), chh = ch();
        c.enableScissor(cx, cy, cx + cw, cy + chh);
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int ry = (int) (cy + i * ROW - scroll);
            if (ry + ROW < cy || ry > cy + chh) continue;
            boolean hov = mx >= cx && mx < cx + cw && my >= Math.max(ry, cy) && my < Math.min(ry + ROW - 2, cy + chh);
            c.fill(cx, ry, cx + cw, ry + ROW - 2, Theme.a(hov ? 0xFF22222C : 0xFF16161E, 0.9f * e));
            if (m.enabled) c.fill(cx, ry, cx + 2, ry + ROW - 2, Theme.a(acc, e));
            Theme.text(c, m.name, cx + 8, ry + 5, Theme.a(m.enabled ? 0xFFFFFFFF : 0xFFC8C8D4, e));
            String d = m.desc.length() > 62 ? m.desc.substring(0, 60) + ".." : m.desc;
            Theme.text(c, d, cx + 8, ry + 17, Theme.a(0xFF7C7C8C, e));
            // toggle pill
            int tx = cx + cw - 38, tyy = ry + 9;
            c.fill(tx, tyy, tx + 28, tyy + 12, Theme.a(m.enabled ? acc : 0xFF33333F, e));
            int kx = m.enabled ? tx + 16 : tx + 2;
            c.fill(kx, tyy + 2, kx + 10, tyy + 10, Theme.a(0xFFFFFFFF, e));
            // key badge
            String kn = binding == m ? "..." : (m.key > 0 ? U.keyName(m.key) : "-");
            if (m instanceof dev.tntclient.modules.Visuals.SmoothClickGUI && m.key <= 0 && binding != m) kn = "RSHIFT";
            int kw = Theme.w(kn) + 8;
            c.fill(tx - kw - 8, tyy, tx - 8, tyy + 12, Theme.a(0xFF000000, 0.5f * e));
            c.drawStrokedRectangle(tx - kw - 8, tyy, kw, 12, Theme.a(binding == m ? acc : 0xFF55556A, e));
            Theme.text(c, kn, tx - kw - 4, tyy + 2, Theme.a(binding == m ? acc : 0xFFA0A0B4, e));
            if (!m.passive) Theme.text(c, "*", cx + cw - 46 - kw - 14, ry + 11, Theme.a(0xFFFFA030, e));
        }
        c.disableScissor();
        if (max > 0) {
            int bh = Math.max(16, (int) (chh * (chh / (float) content)));
            int by = cy + (int) ((chh - bh) * (scroll / max));
            c.fill(cx + cw + 3, by, cx + cw + 5, by + bh, Theme.a(acc, 0.7f * e));
        }
        if (list.isEmpty()) Theme.text(c, "No modules match your search.", cx + 8, cy + 8, Theme.a(0xFF808090, e));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (anim < 0.9f || closing) return true;
        int button = click.button();
        int mx = (int) click.x(), my = (int) click.y(), x = px(), y = py();
        for (int i = 0; i < Theme.PRESETS.length; i++) {
            int bx = x + 120 + i * 14;
            if (mx >= bx && mx < bx + 10 && my >= y + 12 && my < y + 22) {
                Theme.accent = Theme.PRESETS[i]; ConfigManager.dirty(); return true;
            }
        }
        int ty = y + HEAD + 8;
        for (Category k : Category.values()) {
            if (mx >= x + 6 && mx < x + SIDE - 6 && my >= ty && my < ty + 30) {
                cat = k; search.setLength(0); targetScroll = 0; scroll = 0; return true;
            }
            ty += 34;
        }
        if (mx >= cx() && mx < cx() + cw() && my >= cy() && my < cy() + ch()) {
            int idx = (int) ((my - cy() + scroll) / ROW);
            List<Module> list = visible();
            if (idx >= 0 && idx < list.size()) {
                Module m = list.get(idx);
                if (button == 0) m.toggle();
                else if (button == 1) binding = m;
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        targetScroll -= (float) v * ROW;
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.getKeycode();
        if (binding != null) {
            binding.key = key == GLFW.GLFW_KEY_ESCAPE ? -1 : key;
            binding = null;
            ConfigManager.dirty();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_RIGHT_SHIFT) { close(); return true; }
        if (key == GLFW.GLFW_KEY_BACKSPACE && search.length() > 0) {
            search.setLength(search.length() - 1); targetScroll = 0; return true;
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (binding == null && input.isValidChar() && search.length() < 24) {
            search.append(input.asString()); targetScroll = 0; scroll = 0;
        }
        return true;
    }
}
