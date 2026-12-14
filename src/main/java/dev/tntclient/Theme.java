package dev.tntclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

public final class Theme {
    private Theme() {}
    public static int accent = 0xFFFF3B3B;
    public static final int[] PRESETS = {0xFFFF3B3B, 0xFF3BC8FF, 0xFF55FF77, 0xFFB070FF, 0xFFFFA030};

    public static void setAccent(String hex) {
        try { accent = 0xFF000000 | Integer.parseInt(hex.replace("#", ""), 16); } catch (Exception ignored) {}
    }
    public static String hex() { return String.format("#%06X", accent & 0xFFFFFF); }

    public static int a(int c, float alpha) {
        int al = (int) (((c >>> 24) == 0 ? 255 : (c >>> 24)) * MathHelper.clamp(alpha, 0f, 1f));
        return (al << 24) | (c & 0xFFFFFF);
    }

    public static int mix(int a, int b, float t) {
        int r = (int) MathHelper.lerp(t, (a >> 16) & 255, (b >> 16) & 255);
        int g = (int) MathHelper.lerp(t, (a >> 8) & 255, (b >> 8) & 255);
        int bl = (int) MathHelper.lerp(t, a & 255, b & 255);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    public static void glass(DrawContext c, int x, int y, int w, int h) {
        c.fill(x, y, x + w, y + h, 0xB40E0E14);
        c.fill(x, y, x + w, y + 1, accent);
        c.drawStrokedRectangle(x, y, w, h, a(accent, 0.45f));
    }

    public static void text(DrawContext c, String s, int x, int y, int col) {
        c.drawTextWithShadow(MinecraftClient.getInstance().textRenderer, s, x, y, col);
    }

    public static void textC(DrawContext c, String s, int cx, int y, int col) {
        text(c, s, cx - w(s) / 2, y, col);
    }

    public static int w(String s) { return MinecraftClient.getInstance().textRenderer.getWidth(s); }
}
