package net.shadow.module.impl.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemShield;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.MathHelper;
import net.shadow.core.ClientCore;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.NumberSetting;

/** Auto-block with sword/shield when an enemy is close. */
public class AutoBlock extends Module {
    private final NumberSetting range = new NumberSetting("Range", 3.5, 2.0, 6.0, 0.1);
    private boolean blocking;

    public AutoBlock() {
        super("AutoBlock", "Auto sword/shield block near enemies", Category.COMBAT);
        addSetting(range);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(TickEvent.class, e -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || mc.world == null || mc.currentScreen != null) {
                stopBlock(mc);
                return;
            }
            ItemStack main = mc.player.getHeldItemMainhand();
            ItemStack off = mc.player.getHeldItemOffhand();
            boolean canBlock = (main != null && !main.func_190926_b() && main.getItem() instanceof ItemSword)
                    || (off != null && !off.func_190926_b() && off.getItem() instanceof ItemShield)
                    || (main != null && !main.func_190926_b() && main.getItem() instanceof ItemShield);
            if (!canBlock) {
                stopBlock(mc);
                return;
            }

            boolean near = false;
            for (Entity ent : mc.world.loadedEntityList) {
                if (!(ent instanceof EntityLivingBase) || ent == mc.player) continue;
                EntityLivingBase living = (EntityLivingBase) ent;
                if (living.isDead || living.getHealth() <= 0) continue;
                double dx = living.posX - mc.player.posX;
                double dy = living.posY - mc.player.posY;
                double dz = living.posZ - mc.player.posZ;
                if (MathHelper.sqrt(dx * dx + dy * dy + dz * dz) <= range.getValue()) {
                    near = true;
                    break;
                }
            }

            if (near) {
                // Prefer offhand shield; otherwise right-click sword block
                if (off != null && !off.func_190926_b() && off.getItem() instanceof ItemShield) {
                    mc.playerController.processRightClick(mc.player, mc.world, EnumHand.OFF_HAND);
                } else {
                    mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
                }
                blocking = true;
            } else {
                stopBlock(mc);
            }
        }, this);
    }

    private void stopBlock(Minecraft mc) {
        if (!blocking) return;
        blocking = false;
        if (mc != null && mc.player != null) {
            mc.playerController.onStoppedUsingItem(mc.player);
        }
    }

    @Override
    protected void onDisable() {
        stopBlock(Minecraft.getMinecraft());
    }
}
