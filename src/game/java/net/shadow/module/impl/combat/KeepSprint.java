package net.shadow.module.impl.combat;

import net.minecraft.client.Minecraft;
import net.shadow.core.ClientCore;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;

/** Keeps sprinting after hitting (vanilla slows you). */
public class KeepSprint extends Module {
    public KeepSprint() {
        super("KeepSprint", "Don't lose sprint on hit", Category.COMBAT);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(TickEvent.class, e -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null) return;
            if (mc.player.isSprinting()) return;
            if (mc.player.isSneaking() || mc.player.isElytraFlying()) return;
            if (mc.player.getFoodStats().getFoodLevel() <= 6) return;
            boolean moving = mc.gameSettings.keyBindForward.isKeyDown()
                    || mc.gameSettings.keyBindBack.isKeyDown()
                    || mc.gameSettings.keyBindLeft.isKeyDown()
                    || mc.gameSettings.keyBindRight.isKeyDown();
            if (moving) mc.player.setSprinting(true);
        }, this);
    }
}
