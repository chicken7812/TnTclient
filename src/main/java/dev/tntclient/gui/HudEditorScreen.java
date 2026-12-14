package dev.tntclient.gui;

import dev.tntclient.*;
import dev.tntclient.Module;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Drag-and-drop HUD canvas with grid snapping. Right-click a widget to toggle it. */
public class HudEditorScreen extends Screen {
    private static final int GRID = 10;
    private Module drag;
    private float ox, oy;

    public HudEditorScreen() { super(Text.literal("HUD Editor")); }

    @Override public boolean shouldPause() { return false; }

    @Override
    public void close() { ConfigManager.save(); super.close(); }

    @Override
    public void render(DrawContext c, int mx, int my, float partial) {
        c.fill(0, 0, width, height, 0x55000000);
        int grid = Theme.a(0xFFFFFFFF, 0.05f);
        for (int x = 0; x < width; x += GRID * 4) c.fill(x, 0, x + 1, height, grid);
        for (int y = 0; y < height; y += GRID * 4) c.fill(0, y, width, y + 1, grid);
        c.fill(width / 2, 0, width / 2 + 1, height, Theme.a(Theme.accent, 0.25f));
        c.fill(0, height / 2, width, height / 2 + 1, Theme.a(Theme.accent, 0.25f));

        for (Module m : ModuleManager.modules) {
            if (!m.hasHud) continue;
            int x = (int) m.hudX, y = (int) m.hudY;
            boolean hov = mx >= x && mx < x + m.hudW && my >= y && my < y + m.hudH;
            int col = m.enabled ? Theme.accent : 0xFF6A6A7A;
            c.fill(x, y, x + m.hudW, y + m.hudH, Theme.a(col, hov || m == drag ? 0.28f : 0.12f));
            c.drawStrokedRectangle(x, y, m.hudW, m.hudH, Theme.a(col, 0.9f));
            Theme.text(c, m.name, x + 2, y - 10, Theme.a(m.enabled ? 0xFFFFFFFF : 0xFF909098, 1f));
        }
        Theme.textC(c, "HUD Editor  -  drag widgets  |  right-click toggles  |  ESC saves", width / 2, 6, 0xFFFFFFFF);
    }

    private Module pick(double mx, double my) {
        List<Module> all = ModuleManager.modules;
        for (int i = all.size() - 1; i >= 0; i--) {
            Module m = all.get(i);
            if (m.hasHud && mx >= m.hudX && mx < m.hudX + m.hudW && my >= m.hudY && my < m.hudY + m.hudH) return m;
        }
        return null;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        Module m = pick(mx, my);
        if (m == null) return false;
        if (click.button() == 1) { m.toggle(); return true; }
        drag = m; ox = (float) (mx - m.hudX); oy = (float) (my - m.hudY);
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        double mx = click.x(), my = click.y();
        if (drag == null) return false;
        float nx = Math.round((float) (mx - ox) / GRID) * GRID, ny = Math.round((float) (my - oy) / GRID) * GRID;
        drag.hudX = MathHelper.clamp(nx, 0, Math.max(0, width - drag.hudW));
        drag.hudY = MathHelper.clamp(ny, 0, Math.max(0, height - drag.hudH));
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (drag != null) { drag = null; ConfigManager.dirty(); return true; }
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.getKeycode() == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
        return super.keyPressed(input);
    }
}
