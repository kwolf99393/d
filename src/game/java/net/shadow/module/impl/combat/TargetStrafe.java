package net.shadow.module.impl.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.shadow.core.ClientCore;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.BooleanSetting;
import net.shadow.module.settings.NumberSetting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Circles around the nearest target while KillAura/Chase is fighting. */
public class TargetStrafe extends Module {
    private final NumberSetting range = new NumberSetting("Range", 3.0, 1.5, 6.0, 0.1);
    private final NumberSetting speed = new NumberSetting("Speed", 0.22, 0.1, 0.45, 0.01);
    private final BooleanSetting onlySpace = new BooleanSetting("OnJump", false);
    private int dir = 1;

    public TargetStrafe() {
        super("TargetStrafe", "Strafe circles around target", Category.COMBAT);
        addSetting(range);
        addSetting(speed);
        addSetting(onlySpace);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(TickEvent.class, e -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || mc.world == null || mc.currentScreen != null) return;
            if (onlySpace.isEnabled() && !mc.gameSettings.keyBindJump.isKeyDown()) return;

            EntityLivingBase target = nearest(mc);
            if (target == null) return;

            if (mc.player.isCollidedHorizontally) dir = -dir;

            double dx = target.posX - mc.player.posX;
            double dz = target.posZ - mc.player.posZ;
            double dist = MathHelper.sqrt(dx * dx + dz * dz);
            if (dist < 0.01) return;

            // yaw toward target, then strafe perpendicular
            float yaw = (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
            mc.player.rotationYaw = yaw;

            double rad = Math.toRadians(yaw + 90.0 * dir);
            double sp = speed.getValue();
            // keep roughly at range
            if (dist > range.getValue()) {
                mc.player.motionX += -Math.sin(Math.toRadians(yaw)) * sp * 0.5;
                mc.player.motionZ += Math.cos(Math.toRadians(yaw)) * sp * 0.5;
            }
            mc.player.motionX = -Math.sin(rad) * sp;
            mc.player.motionZ = Math.cos(rad) * sp;
            if (mc.player.onGround) mc.player.setSprinting(true);
        }, this);
    }

    private EntityLivingBase nearest(Minecraft mc) {
        List<EntityLivingBase> list = new ArrayList<>();
        for (Entity ent : mc.world.loadedEntityList) {
            if (!(ent instanceof EntityPlayer)) continue;
            EntityPlayer p = (EntityPlayer) ent;
            if (p == mc.player || p.isDead || p.getHealth() <= 0) continue;
            if (dist(mc.player, p) > range.getValue() + 2.0) continue;
            if (ClientCore.getInstance().getFriendManager().isFriend(p.getName())) continue;
            list.add(p);
        }
        if (list.isEmpty()) return null;
        list.sort(Comparator.comparingDouble(e -> dist(mc.player, e)));
        return list.get(0);
    }

    private static double dist(Entity a, Entity b) {
        double dx = a.posX - b.posX, dy = a.posY - b.posY, dz = a.posZ - b.posZ;
        return MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
