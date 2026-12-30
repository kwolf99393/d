package net.shadow.module.impl.render;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.shadow.core.ClientCore;
import net.shadow.event.events.Render2DEvent;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.BooleanSetting;
import net.shadow.module.settings.NumberSetting;
import net.shadow.util.WorldToScreen;

import java.util.ArrayList;
import java.util.List;

/**
 * Ore ESP: scans nearby blocks and draws markers + lines to valuable ores.
 * (Full cave-xray opacity needs renderer hooks; this is the working client-side version.)
 */
public class Xray extends Module {
    private final NumberSetting range = new NumberSetting("Range", 24.0, 8.0, 48.0, 2.0);
    private final BooleanSetting diamond = new BooleanSetting("Diamond", true);
    private final BooleanSetting emerald = new BooleanSetting("Emerald", true);
    private final BooleanSetting gold = new BooleanSetting("Gold", true);
    private final BooleanSetting iron = new BooleanSetting("Iron", true);
    private final BooleanSetting coal = new BooleanSetting("Coal", false);
    private final BooleanSetting redstone = new BooleanSetting("Redstone", true);
    private final BooleanSetting lapis = new BooleanSetting("Lapis", true);

    private final List<OreHit> hits = new ArrayList<>();
    private int scanTick;

    private static final class OreHit {
        final int x, y, z, color;
        final String name;
        OreHit(int x, int y, int z, int color, String name) {
            this.x = x; this.y = y; this.z = z; this.color = color; this.name = name;
        }
    }

    public Xray() {
        super("Xray", "Highlight nearby ores", Category.RENDER);
        addSetting(range);
        addSetting(diamond);
        addSetting(emerald);
        addSetting(gold);
        addSetting(iron);
        addSetting(coal);
        addSetting(redstone);
        addSetting(lapis);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(TickEvent.class, e -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || mc.world == null) return;
            if (++scanTick % 8 != 0) return;

            hits.clear();
            int r = range.getInt();
            BlockPos center = new BlockPos(mc.player);
            // Scan in shells — prioritize lower y for diamonds
            for (int x = -r; x <= r; x++) {
                for (int y = -r; y <= r; y++) {
                    for (int z = -r; z <= r; z++) {
                        if (x * x + y * y + z * z > r * r) continue;
                        BlockPos pos = center.add(x, y, z);
                        Block b = mc.world.getBlockState(pos).getBlock();
                        int color = colorFor(b);
                        if (color == 0) continue;
                        hits.add(new OreHit(pos.getX(), pos.getY(), pos.getZ(), color, b.getLocalizedName()));
                        if (hits.size() >= 80) return;
                    }
                }
            }
        }, this);

        ClientCore.getInstance().getEventBus().register(Render2DEvent.class, e -> {
            if (ClientCore.getInstance().isPanic()) return;
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null) return;

            ScaledHelper:
            for (OreHit hit : hits) {
                WorldToScreen.ScreenPos sp = WorldToScreen.project(hit.x + 0.5, hit.y + 0.5, hit.z + 0.5);
                if (!sp.visible) continue;
                int size = 4;
                Gui.drawRect(sp.x - size, sp.y - size, sp.x + size, sp.y + size, 0xFF000000 | hit.color);
                Gui.drawRect(sp.x - size + 1, sp.y - size + 1, sp.x + size - 1, sp.y + size - 1, 0xAA000000 | hit.color);
                if (mc.fontRendererObj != null) {
                    int dist = (int) mc.player.getDistance(hit.x + 0.5, hit.y + 0.5, hit.z + 0.5);
                    String label = hit.name + " " + dist + "m";
                    mc.fontRendererObj.drawStringWithShadow(label, sp.x + 6, sp.y - 4, 0xFF000000 | hit.color);
                }
            }
        }, this);
    }

    private int colorFor(Block b) {
        if (diamond.isEnabled() && b == Blocks.DIAMOND_ORE) return 0x33FFFF;
        if (emerald.isEnabled() && b == Blocks.EMERALD_ORE) return 0x33FF33;
        if (gold.isEnabled() && b == Blocks.GOLD_ORE) return 0xFFD700;
        if (iron.isEnabled() && b == Blocks.IRON_ORE) return 0xD8D8D8;
        if (coal.isEnabled() && b == Blocks.COAL_ORE) return 0x333333;
        if (redstone.isEnabled() && (b == Blocks.REDSTONE_ORE || b == Blocks.LIT_REDSTONE_ORE)) return 0xFF3333;
        if (lapis.isEnabled() && b == Blocks.LAPIS_ORE) return 0x3355FF;
        return 0;
    }

    @Override
    protected void onDisable() {
        hits.clear();
        scanTick = 0;
    }
}
