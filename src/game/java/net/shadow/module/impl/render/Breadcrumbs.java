package net.shadow.module.impl.render;

import net.minecraft.client.Minecraft;
import net.shadow.core.ClientCore;
import net.shadow.event.events.Render2DEvent;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.NumberSetting;
import net.shadow.util.WorldToScreen;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * World-space trail projected to screen as connected line segments.
 */
public class Breadcrumbs extends Module {
    private final NumberSetting length = new NumberSetting("Length", 120.0, 20.0, 300.0, 10.0);
    private final NumberSetting spacing = new NumberSetting("Spacing", 0.4, 0.2, 1.5, 0.1);

    private final Deque<double[]> trail = new ArrayDeque<>();

    public Breadcrumbs() {
        super("Breadcrumbs", "3D trail of where you walked", Category.RENDER);
        addSetting(length);
        addSetting(spacing);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(TickEvent.class, e -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null) return;
            double x = mc.player.posX;
            double y = mc.player.posY + 0.1;
            double z = mc.player.posZ;
            if (trail.isEmpty() || dist2(trail.peekLast(), x, z) >= spacing.getValue()) {
                trail.addLast(new double[] { x, y, z });
                while (trail.size() > length.getInt()) trail.removeFirst();
            }
        }, this);

        ClientCore.getInstance().getEventBus().register(Render2DEvent.class, e -> {
            if (ClientCore.getInstance().isPanic()) return;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || trail.size() < 2) return;

            WorldToScreen.ScreenPos prev = null;
            int i = 0;
            int n = trail.size();
            for (double[] p : trail) {
                WorldToScreen.ScreenPos sp = WorldToScreen.project(p[0], p[1], p[2]);
                if (prev != null && prev.visible && sp.visible) {
                    // Fade older points
                    int alpha = 40 + (180 * i / Math.max(1, n));
                    int color = (alpha << 24) | 0x55FFFF;
                    WorldToScreen.drawLine(prev.x, prev.y, sp.x, sp.y, color, 2);
                }
                prev = sp;
                i++;
            }
        }, this);
    }

    private static double dist2(double[] a, double x, double z) {
        double dx = a[0] - x;
        double dz = a[2] - z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    protected void onDisable() {
        trail.clear();
    }
}
