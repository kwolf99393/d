package net.shadow.module.impl.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.shadow.core.ClientCore;
import net.shadow.event.events.Render2DEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.BooleanSetting;
import net.shadow.module.settings.NumberSetting;

/**
 * Top-down minimap with players, north indicator, and border.
 */
public class Minimap extends Module {
    private final NumberSetting range = new NumberSetting("Range", 64.0, 16.0, 160.0, 4.0);
    private final NumberSetting size = new NumberSetting("Size", 110.0, 60.0, 180.0, 5.0);
    private final NumberSetting xPos = new NumberSetting("X", 8.0, 0.0, 400.0, 1.0);
    private final NumberSetting yPos = new NumberSetting("Y", 8.0, 0.0, 300.0, 1.0);
    private final BooleanSetting rotate = new BooleanSetting("Rotate", true);
    private final BooleanSetting names = new BooleanSetting("Names", false);

    public Minimap() {
        super("Minimap", "Top-down player minimap", Category.HUD);
        addSetting(range);
        addSetting(size);
        addSetting(xPos);
        addSetting(yPos);
        addSetting(rotate);
        addSetting(names);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(Render2DEvent.class, e -> {
            if (ClientCore.getInstance().isPanic()) return;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || mc.world == null) return;

            int left = xPos.getInt();
            int top = yPos.getInt();
            int diameter = size.getInt();
            int radius = diameter / 2;
            int cx = left + radius;
            int cy = top + radius;

            // Background + border
            Gui.drawRect(left - 1, top - 1, left + diameter + 1, top + diameter + 1, 0xFF55FFFF);
            Gui.drawRect(left, top, left + diameter, top + diameter, 0xC0000000);

            // Crosshair axes
            Gui.drawRect(cx, top + 2, cx + 1, top + diameter - 2, 0x40FFFFFF);
            Gui.drawRect(left + 2, cy, left + diameter - 2, cy + 1, 0x40FFFFFF);

            // You
            Gui.drawRect(cx - 2, cy - 2, cx + 3, cy + 3, 0xFFFFFFFF);

            double yawRad = rotate.isEnabled() ? Math.toRadians(mc.player.rotationYaw) : 0.0;
            double max = range.getValue();

            // North marker
            if (mc.fontRendererObj != null) {
                mc.fontRendererObj.drawStringWithShadow("N", cx - 3, top + 2, 0xFFFF5555);
            }

            for (Entity entity : mc.world.loadedEntityList) {
                if (!(entity instanceof EntityPlayer) || entity == mc.player || entity.isDead) continue;
                EntityPlayer p = (EntityPlayer) entity;
                boolean friend = ClientCore.getInstance().getFriendManager().isFriend(p.getName());

                double dx = p.posX - mc.player.posX;
                double dz = p.posZ - mc.player.posZ;
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist > max) continue;

                double rx, rz;
                if (rotate.isEnabled()) {
                    // Rotate so up on map = look direction
                    rx = dx * Math.cos(yawRad) + dz * Math.sin(yawRad);
                    rz = -dx * Math.sin(yawRad) + dz * Math.cos(yawRad);
                } else {
                    rx = dx;
                    rz = dz;
                }

                int dotX = cx + (int) (rx / max * (radius - 4));
                int dotY = cy + (int) (rz / max * (radius - 4));
                if (dotX < left + 2 || dotX > left + diameter - 3 || dotY < top + 2 || dotY > top + diameter - 3)
                    continue;

                int color = friend ? 0xFF55FF55 : 0xFFFF5555;
                Gui.drawRect(dotX - 1, dotY - 1, dotX + 2, dotY + 2, color);

                if (names.isEnabled() && mc.fontRendererObj != null) {
                    mc.fontRendererObj.drawStringWithShadow(p.getName(), dotX + 3, dotY - 3, color);
                }
            }
        }, this);
    }
}
