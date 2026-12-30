package net.shadow.module.impl.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.shadow.core.ClientCore;
import net.shadow.event.events.Render2DEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.BooleanSetting;
import net.shadow.module.settings.NumberSetting;
import net.shadow.util.WorldToScreen;

/**
 * Real tracers: lines from crosshair center to each player in world space projected to screen.
 */
public class Tracers extends Module {
    private final NumberSetting range = new NumberSetting("Range", 128.0, 16.0, 256.0, 8.0);
    private final NumberSetting thickness = new NumberSetting("Thickness", 2.0, 1.0, 4.0, 1.0);
    private final BooleanSetting showName = new BooleanSetting("Names", true);

    public Tracers() {
        super("Tracers", "Lines from crosshair to players", Category.RENDER);
        addSetting(range);
        addSetting(thickness);
        addSetting(showName);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(Render2DEvent.class, e -> {
            if (ClientCore.getInstance().isPanic()) return;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || mc.world == null) return;

            ScaledResolution sr = new ScaledResolution(mc);
            int cx = sr.getScaledWidth() / 2;
            int cy = sr.getScaledHeight() / 2;
            int thick = thickness.getInt();
            double max = range.getValue();

            for (Entity entity : mc.world.loadedEntityList) {
                if (!(entity instanceof EntityPlayer) || entity == mc.player || entity.isDead) continue;
                EntityPlayer p = (EntityPlayer) entity;
                if (ClientCore.getInstance().getFriendManager().isFriend(p.getName())) continue;

                double dist = mc.player.getDistance(p.posX, p.posY, p.posZ);
                if (dist > max) continue;

                double tx = p.lastTickPosX + (p.posX - p.lastTickPosX) * mc.getRenderPartialTicks();
                double ty = p.lastTickPosY + (p.posY - p.lastTickPosY) * mc.getRenderPartialTicks() + p.height * 0.5;
                double tz = p.lastTickPosZ + (p.posZ - p.lastTickPosZ) * mc.getRenderPartialTicks();

                WorldToScreen.ScreenPos sp = WorldToScreen.project(tx, ty, tz);
                if (!sp.visible) continue;

                // Color by distance: close = red, far = yellow
                int color = dist < 16 ? 0xFFFF3333 : dist < 48 ? 0xFFFFAA00 : 0xFFFFFF55;
                WorldToScreen.drawLine(cx, cy, sp.x, sp.y, color, thick);

                if (showName.isEnabled() && mc.fontRendererObj != null) {
                    String label = p.getName() + " " + (int) dist + "m";
                    mc.fontRendererObj.drawStringWithShadow(label,
                            sp.x - mc.fontRendererObj.getStringWidth(label) / 2,
                            sp.y - 10, color);
                }
            }
        }, this);
    }
}
