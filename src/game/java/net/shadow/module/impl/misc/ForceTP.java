package net.shadow.module.impl.misc;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.shadow.core.ClientCore;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.BooleanSetting;
import net.shadow.module.settings.ModeSetting;
import net.shadow.module.settings.NumberSetting;

/**
 * Client-side force teleport. Works in singleplayer / some weak servers.
 * Modes: Look (forward), Up, Down, Nearest player.
 */
public class ForceTP extends Module {
    private final ModeSetting mode = new ModeSetting("Mode", "Look", "Look", "Up", "Down", "Player");
    private final NumberSetting distance = new NumberSetting("Distance", 5.0, 1.0, 50.0, 0.5);
    private final BooleanSetting once = new BooleanSetting("Once", true);

    public ForceTP() {
        super("ForceTP", "Client-side teleport (SP / weak servers)", Category.MISC);
        addSetting(mode);
        addSetting(distance);
        addSetting(once);
    }

    @Override
    protected void onEnable() {
        doTp();
        if (once.isEnabled()) setEnabled(false);
    }

    @Override
    protected void registerListeners() {
        if (once.isEnabled()) return;
        ClientCore.getInstance().getEventBus().register(TickEvent.class, e -> doTp(), this);
    }

    private void doTp() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null) return;
        double d = distance.getValue();
        double x = mc.player.posX;
        double y = mc.player.posY;
        double z = mc.player.posZ;

        if (mode.is("Up")) {
            y += d;
        } else if (mode.is("Down")) {
            y -= d;
        } else if (mode.is("Player")) {
            EntityPlayer nearest = null;
            double best = Double.MAX_VALUE;
            for (Entity ent : mc.world.loadedEntityList) {
                if (!(ent instanceof EntityPlayer) || ent == mc.player) continue;
                EntityPlayer p = (EntityPlayer) ent;
                if (p.isDead) continue;
                double dist = mc.player.getDistance(p.posX, p.posY, p.posZ);
                if (dist < best) {
                    best = dist;
                    nearest = p;
                }
            }
            if (nearest == null) return;
            x = nearest.posX;
            y = nearest.posY;
            z = nearest.posZ;
        } else {
            // Look direction
            float yaw = mc.player.rotationYaw;
            float pitch = mc.player.rotationPitch;
            double radYaw = Math.toRadians(yaw);
            double radPitch = Math.toRadians(pitch);
            x += -MathHelper.sin((float) radYaw) * MathHelper.cos((float) radPitch) * d;
            y += -MathHelper.sin((float) radPitch) * d;
            z += MathHelper.cos((float) radYaw) * MathHelper.cos((float) radPitch) * d;
        }

        mc.player.setPositionAndUpdate(x, y, z);
        mc.player.motionX = 0;
        mc.player.motionY = 0;
        mc.player.motionZ = 0;
        mc.player.fallDistance = 0;
    }
}
