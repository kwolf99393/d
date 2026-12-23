package net.shadow.module.impl.movement;

import net.minecraft.client.Minecraft;
import net.shadow.core.ClientCore;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.ModeSetting;
import net.shadow.module.settings.NumberSetting;

public class Speed extends Module {
    private final NumberSetting multiplier = new NumberSetting("Multiplier", 1.2, 1.0, 2.0, 0.05);
    private final ModeSetting mode = new ModeSetting("Mode", "Strafe", "Strafe", "Boost");

    public Speed() {
        super("Speed", "Increase movement speed", Category.MOVEMENT);
        addSetting(mode);
        addSetting(multiplier);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(TickEvent.class, event -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || mc.player.isInWater() || mc.player.isElytraFlying()) return;

            boolean forward = mc.gameSettings.keyBindForward.isKeyDown();
            boolean back = mc.gameSettings.keyBindBack.isKeyDown();
            boolean left = mc.gameSettings.keyBindLeft.isKeyDown();
            boolean right = mc.gameSettings.keyBindRight.isKeyDown();
            if (!forward && !back && !left && !right) return;

            float yaw = mc.player.rotationYaw;
            if (forward && back) { /* net zero */ }
            else if (back) yaw += 180.0f;
            if (left && !right) yaw += (forward || back) ? (back ? 45f : -45f) : -90f;
            else if (right && !left) yaw += (forward || back) ? (back ? -45f : 45f) : 90f;

            double rad = Math.toRadians(yaw);
            double m = multiplier.getValue();

            if (mode.is("Boost")) {
                double scale = 0.025 * (m - 1.0);
                mc.player.motionX += -Math.sin(rad) * scale * 10;
                mc.player.motionZ += Math.cos(rad) * scale * 10;
            } else {
                // Strafe mode: set horizontal speed
                double base = mc.player.onGround ? 0.22 * m : 0.18 * m;
                mc.player.motionX = -Math.sin(rad) * base;
                mc.player.motionZ = Math.cos(rad) * base;
            }

            if (mc.player.onGround && forward) {
                mc.player.setSprinting(true);
            }
        }, this);
    }
}
