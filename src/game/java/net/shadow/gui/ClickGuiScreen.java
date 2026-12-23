package net.shadow.gui;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.shadow.core.ClientCore;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.BooleanSetting;
import net.shadow.module.settings.ModeSetting;
import net.shadow.module.settings.NumberSetting;
import net.shadow.module.settings.Setting;

import java.io.IOException;
import java.util.List;

public class ClickGuiScreen extends GuiScreen {
    private final boolean[] expanded = new boolean[Category.values().length];
    private Module expandedModule;

    public ClickGuiScreen() {
        java.util.Arrays.fill(expanded, false);
    }

    @Override
    public void initGui() {
        buttonList.clear();
        buttonList.add(new GuiButton(1, width / 2 - 105, height - 24, 100, 20, "Edit HUD"));
        buttonList.add(new GuiButton(2, width / 2 + 5, height - 24, 100, 20, "Waypoints"));
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 1) mc.displayGuiScreen(new HudEditorScreen());
        if (button.id == 2) mc.displayGuiScreen(new WaypointListScreen());
    }

    private int panelWidth() {
        return Math.max(48, Math.min(100, (this.width - 20 - (Category.values().length - 1) * 8)
                / Category.values().length));
    }

    private int panelX(Category category) {
        int gap = this.width >= 790 ? 10 : 8;
        int totalWidth = Category.values().length * panelWidth() + (Category.values().length - 1) * gap;
        int startX = Math.max(4, (this.width - totalWidth) / 2);
        return startX + category.ordinal() * (panelWidth() + gap);
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        int y0 = 20;
        for (Category cat : Category.values()) {
            int px = panelX(cat);
            int panelWidth = panelWidth();
            drawRect(px, y0, px + panelWidth, y0 + 14, 0xDD111111);
            this.fontRendererObj.drawStringWithShadow(
                    this.fontRendererObj.trimStringToWidth(cat.displayName, panelWidth - 8), px + 4, y0 + 3, 0x55FFFF);
            if (!expanded[cat.ordinal()]) continue;
            List<Module> mods = ClientCore.getInstance().getModuleManager().getModulesByCategory(cat);
            int my = y0 + 14;
            for (Module m : mods) {
                int bg = m.isEnabled() ? 0xAA115511 : 0xAA222222;
                drawRect(px, my, px + panelWidth, my + 12, bg);
                this.fontRendererObj.drawStringWithShadow(
                        this.fontRendererObj.trimStringToWidth(m.getName(), panelWidth - 6), px + 3, my + 2, 0xFFFFFF);
                if (expandedModule == m) {
                    int sy = my + 12;
                    for (Setting<?> s : m.getSettings()) {
                        drawRect(px, sy, px + panelWidth, sy + 11, 0xAA000000);
                        String settingText = s.getName() + ": " + s.serialize();
                        this.fontRendererObj.drawStringWithShadow(
                                this.fontRendererObj.trimStringToWidth(settingText, panelWidth - 6), px + 3, sy + 1,
                                0xAAAAAA);
                        sy += 11;
                    }
                    my = sy - 12;
                }
                my += 12;
            }
        }
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        int y0 = 20;
        for (Category cat : Category.values()) {
            int px = panelX(cat);
            int panelWidth = panelWidth();
            if (mouseX >= px && mouseX <= px + panelWidth && mouseY >= y0 && mouseY <= y0 + 14) {
                boolean open = !expanded[cat.ordinal()];
                java.util.Arrays.fill(expanded, false);
                expanded[cat.ordinal()] = open;
                return;
            }
            if (!expanded[cat.ordinal()]) continue;
            List<Module> mods = ClientCore.getInstance().getModuleManager().getModulesByCategory(cat);
            int my = y0 + 14;
            for (Module m : mods) {
                if (mouseX >= px && mouseX <= px + panelWidth && mouseY >= my && mouseY <= my + 12) {
                    if (mouseButton == 0) m.toggle();
                    else if (mouseButton == 1) expandedModule = (expandedModule == m) ? null : m;
                    return;
                }
                if (expandedModule == m) {
                    int sy = my + 12;
                    for (Setting<?> s : m.getSettings()) {
                        if (mouseX >= px && mouseX <= px + panelWidth && mouseY >= sy && mouseY <= sy + 11) {
                            if (s instanceof BooleanSetting) ((BooleanSetting) s).toggle();
                            else if (s instanceof ModeSetting) ((ModeSetting) s).cycle();
                            else if (s instanceof NumberSetting) {
                                NumberSetting ns = (NumberSetting) s;
                                ns.setValue(ns.getValue() + (mouseButton == 0 ? ns.getStep() : -ns.getStep()));
                            }
                            return;
                        }
                        sy += 11;
                    }
                    my = sy - 12;
                }
                my += 12;
            }
        }
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}
