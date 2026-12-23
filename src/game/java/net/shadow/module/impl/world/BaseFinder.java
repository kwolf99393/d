package net.shadow.module.impl.world;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextComponentString;
import net.shadow.core.ClientCore;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.BooleanSetting;
import net.shadow.module.settings.NumberSetting;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Scans loaded chunks for base-like blocks (chests, spawners, beacons, etc.).
 */
public class BaseFinder extends Module {
    private final NumberSetting range = new NumberSetting("Range", 64.0, 16.0, 128.0, 8.0);
    private final NumberSetting interval = new NumberSetting("Interval", 40.0, 10.0, 200.0, 5.0);
    private final BooleanSetting chests = new BooleanSetting("Chests", true);
    private final BooleanSetting spawners = new BooleanSetting("Spawners", true);
    private final BooleanSetting beacons = new BooleanSetting("Beacons", true);
    private final BooleanSetting chat = new BooleanSetting("ChatAlert", true);

    private int tick;
    private final Set<String> reported = new HashSet<>();

    public BaseFinder() {
        super("BaseFinder", "Find chests/spawners/beacons in loaded chunks", Category.WORLD);
        addSetting(range);
        addSetting(interval);
        addSetting(chests);
        addSetting(spawners);
        addSetting(beacons);
        addSetting(chat);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(TickEvent.class, e -> {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.player == null || mc.world == null) return;
            if (++tick < interval.getInt()) return;
            tick = 0;

            int r = range.getInt();
            BlockPos center = new BlockPos(mc.player.posX, mc.player.posY, mc.player.posZ);
            List<String> hits = new ArrayList<>();

            // Tile entities first (chests, spawners, ender chests)
            for (TileEntity te : mc.world.loadedTileEntityList) {
                BlockPos pos = te.getPos();
                if (distSq(center, pos) > (double) r * r) continue;
                String key = pos.getX() + "," + pos.getY() + "," + pos.getZ();
                if (reported.contains(key)) continue;

                String type = null;
                if (chests.isEnabled() && te instanceof TileEntityChest) type = "Chest";
                else if (chests.isEnabled() && te instanceof TileEntityEnderChest) type = "EnderChest";
                else if (spawners.isEnabled() && te instanceof TileEntityMobSpawner) type = "Spawner";

                if (type != null) {
                    reported.add(key);
                    hits.add(type + " @ " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                            + " (" + (int) Math.sqrt(distSq(center, pos)) + "m)");
                }
            }

            // Beacons / shulker-like scan in a smaller box (expensive)
            if (beacons.isEnabled()) {
                int br = Math.min(r, 48);
                for (int x = -br; x <= br; x += 1) {
                    for (int y = -br; y <= br; y += 1) {
                        for (int z = -br; z <= br; z += 1) {
                            if (x * x + y * y + z * z > br * br) continue;
                            BlockPos pos = center.add(x, y, z);
                            Block b = mc.world.getBlockState(pos).getBlock();
                            if (b != Blocks.BEACON && b != Blocks.ENCHANTING_TABLE && b != Blocks.ANVIL) continue;
                            String key = pos.getX() + "," + pos.getY() + "," + pos.getZ();
                            if (reported.contains(key)) continue;
                            reported.add(key);
                            String name = b == Blocks.BEACON ? "Beacon"
                                    : b == Blocks.ENCHANTING_TABLE ? "EnchantTable" : "Anvil";
                            hits.add(name + " @ " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                                    + " (" + (int) Math.sqrt(distSq(center, pos)) + "m)");
                        }
                    }
                }
            }

            if (chat.isEnabled() && !hits.isEmpty() && mc.ingameGUI != null) {
                for (String h : hits) {
                    mc.ingameGUI.getChatGUI().printChatMessage(
                            new TextComponentString("\u00a7b[BaseFinder]\u00a7r " + h));
                }
            }
        }, this);
    }

    private static double distSq(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX();
        double dy = a.getY() - b.getY();
        double dz = a.getZ() - b.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    @Override
    protected void onDisable() {
        reported.clear();
        tick = 0;
    }
}
