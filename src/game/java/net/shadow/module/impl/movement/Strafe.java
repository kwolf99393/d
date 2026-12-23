package net.shadow.module.impl.movement;

import net.minecraft.client.Minecraft;
import net.shadow.core.ClientCore;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.NumberSetting;

/** Air/ground strafe — redirects motion to look direction. */
public class Strafe extends Module {
    private final NumberSetting strength = new NumberSetting("Strength", 1.0, 0.5, 1.0, 0.05);

    public Strafe() {
        super("Strafe", "Strafe in look direction", Category.MOVEMENT);
        addSetting(strength);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(TickEvent.class, e -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null) return;
            if (mc.player.isInWater() || mc.player.isElytraFlying()) return;

            boolean forward = mc.gameSettings.keyBindForward.isKeyDown();
            boolean back = mc.gameSettings.keyBindBack.isKeyDown();
            boolean left = mc.gameSettings.keyBindLeft.isKeyDown();
            boolean right = mc.gameSettings.keyBindRight.isKeyDown();
            if (!forward && !back && !left && !right) return;

            float yaw = mc.player.rotationYaw;
            if (forward && !back) {
                // keep yaw
            } else if (back && !forward) {
                yaw += 180.0f;
            }
            if (left && !right) {
                yaw += forward || back ? (back ? 45.0f : -45.0f) : -90.0f;
            } else if (right && !left) {
                yaw += forward || back ? (back ? -45.0f : 45.0f) : 90.0f;
            }

            double speed = Math.sqrt(mc.player.motionX * mc.player.motionX + mc.player.motionZ * mc.player.motionZ);
            if (speed < 0.01) return;
            double s = strength.getValue();
            double rad = Math.toRadians(yaw);
            mc.player.motionX = -Math.sin(rad) * speed * s;
            mc.player.motionZ = Math.cos(rad) * speed * s;
        }, this);
    }
}
