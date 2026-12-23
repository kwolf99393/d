package net.shadow.module.impl.player;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.init.Items;
import net.minecraft.inventory.ClickType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.shadow.core.ClientCore;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.BooleanSetting;
import net.shadow.module.settings.NumberSetting;

/** Moves soup/potions/blocks from inventory into empty hotbar slots. */
public class Refill extends Module {
    private final NumberSetting delay = new NumberSetting("Delay", 2.0, 0.0, 10.0, 1.0);
    private final BooleanSetting soups = new BooleanSetting("Soups", true);
    private final BooleanSetting pots = new BooleanSetting("Potions", true);
    private final BooleanSetting openInv = new BooleanSetting("OnlyInInv", false);
    private int cool;

    public Refill() {
        super("Refill", "Refill hotbar from inventory", Category.PLAYER);
        addSetting(delay);
        addSetting(soups);
        addSetting(pots);
        addSetting(openInv);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(TickEvent.class, e -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || mc.playerController == null) return;
            if (openInv.isEnabled() && !(mc.currentScreen instanceof GuiInventory)) return;
            if (mc.currentScreen != null && !(mc.currentScreen instanceof GuiInventory)) return;
            if (cool > 0) { cool--; return; }

            int emptyHotbar = -1;
            for (int i = 0; i < 9; i++) {
                ItemStack s = mc.player.inventory.getStackInSlot(i);
                if (s == null || s.func_190926_b()) {
                    emptyHotbar = i;
                    break;
                }
            }
            if (emptyHotbar < 0) return;

            int from = findRefillItem(mc);
            if (from < 0) return;

            // window click: inventory slot -> hotbar
            int windowId = mc.player.inventoryContainer.windowId;
            mc.playerController.windowClick(windowId, from, emptyHotbar, ClickType.SWAP, mc.player);
            cool = delay.getInt();
        }, this);
    }

    private int findRefillItem(Minecraft mc) {
        // main inv slots 9-35 in container
        for (int i = 9; i <= 35; i++) {
            ItemStack s = mc.player.inventoryContainer.getSlot(i).getStack();
            if (s == null || s.func_190926_b()) continue;
            Item item = s.getItem();
            if (soups.isEnabled() && (item == Items.MUSHROOM_STEW || item == Items.BEETROOT_SOUP)) return i;
            if (pots.isEnabled() && item == Items.POTIONITEM) return i;
            if (item == Items.GOLDEN_APPLE) return i;
        }
        return -1;
    }
}
