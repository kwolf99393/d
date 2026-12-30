package net.shadow.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.math.MathHelper;

/**
 * Project world coords to screen and draw simple 2D lines (no GL line state needed).
 */
public final class WorldToScreen {
    private WorldToScreen() {}

    public static final class ScreenPos {
        public final int x, y;
        public final boolean visible;
        public ScreenPos(int x, int y, boolean visible) {
            this.x = x; this.y = y; this.visible = visible;
        }
    }

    public static ScreenPos project(double worldX, double worldY, double worldZ) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) return new ScreenPos(0, 0, false);

        ScaledResolution sr = new ScaledResolution(mc);
        int w = sr.getScaledWidth();
        int h = sr.getScaledHeight();

        double camX = mc.player.lastTickPosX + (mc.player.posX - mc.player.lastTickPosX) * mc.getRenderPartialTicks();
        double camY = mc.player.lastTickPosY + (mc.player.posY - mc.player.lastTickPosY) * mc.getRenderPartialTicks()
                + mc.player.getEyeHeight();
        double camZ = mc.player.lastTickPosZ + (mc.player.posZ - mc.player.lastTickPosZ) * mc.getRenderPartialTicks();

        double dx = worldX - camX;
        double dy = worldY - camY;
        double dz = worldZ - camZ;

        float yaw = (float) Math.toRadians(mc.player.rotationYaw);
        float pitch = (float) Math.toRadians(mc.player.rotationPitch);

        double sy = MathHelper.sin(yaw);
        double cy = MathHelper.cos(yaw);
        double sp = MathHelper.sin(pitch);
        double cp = MathHelper.cos(pitch);

        // Camera space: x right, y up, z forward
        double x = dx * cy - dz * sy;
        double z = dx * sy * cp + dy * sp + dz * cy * cp;
        double y = -dx * sy * sp + dy * cp - dz * cy * sp;

        if (z < 0.15) return new ScreenPos(0, 0, false);

        double fov = mc.gameSettings.fovSetting;
        double focal = (h / 2.0) / Math.tan(Math.toRadians(fov) / 2.0);
        int sx = (int) (w / 2.0 + x / z * focal);
        int sy2 = (int) (h / 2.0 - y / z * focal);
        boolean onScreen = sx >= -50 && sx <= w + 50 && sy2 >= -50 && sy2 <= h + 50;
        return new ScreenPos(sx, sy2, onScreen);
    }

    /** Draw a line from (x0,y0) to (x1,y1) using small rects. */
    public static void drawLine(int x0, int y0, int x1, int y1, int argb, int thickness) {
        int dx = x1 - x0;
        int dy = y1 - y0;
        int steps = Math.max(Math.abs(dx), Math.abs(dy));
        if (steps == 0) {
            Gui.drawRect(x0, y0, x0 + thickness, y0 + thickness, argb);
            return;
        }
        if (steps > 400) steps = 400;
        for (int i = 0; i <= steps; i++) {
            int x = x0 + dx * i / steps;
            int y = y0 + dy * i / steps;
            Gui.drawRect(x, y, x + thickness, y + thickness, argb);
        }
    }

    public static void drawBox2D(int x1, int y1, int x2, int y2, int argb, int thickness) {
        drawLine(x1, y1, x2, y1, argb, thickness);
        drawLine(x2, y1, x2, y2, argb, thickness);
        drawLine(x2, y2, x1, y2, argb, thickness);
        drawLine(x1, y2, x1, y1, argb, thickness);
    }
}
