package net.shadow.module.impl.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.EntityLivingBase;
import net.shadow.core.ClientCore;
import net.shadow.event.events.AttackEvent;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.NumberSetting;

/** Releases forward briefly after a hit for better KB (W-tap). */
public class WTap extends Module {
    private final NumberSetting delay = new NumberSetting("Ticks", 2.0, 1.0, 6.0, 1.0);
    private int releaseLeft;

    public WTap() {
        super("WTap", "W-tap after hits for knockback", Category.COMBAT);
        addSetting(delay);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(AttackEvent.class, e -> {
            if (!(e.getTarget() instanceof EntityLivingBase)) return;
            releaseLeft = delay.getInt();
        }, this);

        ClientCore.getInstance().getEventBus().register(TickEvent.class, e -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || mc.gameSettings == null) return;
            if (releaseLeft > 0) {
                KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), false);
                mc.player.setSprinting(false);
                releaseLeft--;
                if (releaseLeft == 0 && mc.gameSettings.keyBindForward.isKeyDown()) {
                    KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), true);
                }
            }
        }, this);
    }

    @Override
    protected void onDisable() {
        releaseLeft = 0;
    }
}
