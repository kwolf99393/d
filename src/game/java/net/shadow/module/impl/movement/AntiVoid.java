package net.shadow.module.impl.movement;

import net.minecraft.client.Minecraft;
import net.minecraft.util.math.BlockPos;
import net.shadow.core.ClientCore;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.NumberSetting;

/** Pulls you back / stops fall if void is below. */
public class AntiVoid extends Module {
    private final NumberSetting fallDist = new NumberSetting("Fall", 5.0, 2.0, 20.0, 0.5);
    private double lastSafeX, lastSafeY, lastSafeZ;
    private boolean hasSafe;

    public AntiVoid() {
        super("AntiVoid", "Save yourself from void falls", Category.MOVEMENT);
        addSetting(fallDist);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(TickEvent.class, e -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || mc.world == null) return;

            if (mc.player.onGround) {
                lastSafeX = mc.player.posX;
                lastSafeY = mc.player.posY;
                lastSafeZ = mc.player.posZ;
                hasSafe = true;
                return;
            }

            if (mc.player.fallDistance < fallDist.getValue()) return;

            // Check air below
            boolean voidBelow = true;
            BlockPos base = new BlockPos(mc.player.posX, mc.player.posY, mc.player.posZ);
            for (int i = 0; i < 16; i++) {
                if (!mc.world.isAirBlock(base.down(i))) {
                    voidBelow = false;
                    break;
                }
            }
            if (!voidBelow) return;

            if (hasSafe) {
                mc.player.setPosition(lastSafeX, lastSafeY, lastSafeZ);
                mc.player.motionX = 0;
                mc.player.motionY = 0;
                mc.player.motionZ = 0;
                mc.player.fallDistance = 0;
            } else {
                mc.player.motionY = 0.4;
            }
        }, this);
    }
}
