package net.shadow.command;

import net.minecraft.client.Minecraft;
import net.lax1dude.eaglercraft.KeyboardConstants;
import net.minecraft.util.text.TextComponentString;
import net.shadow.core.ClientCore;
import net.shadow.module.Module;
import net.shadow.module.impl.render.Waypoints;
import net.shadow.module.settings.BooleanSetting;
import net.shadow.module.settings.ColorSetting;
import net.shadow.module.settings.KeybindSetting;
import net.shadow.module.settings.ModeSetting;
import net.shadow.module.settings.NumberSetting;
import net.shadow.module.settings.Setting;

import java.util.Locale;

public final class CommandManager {
    public void init() {}

    public boolean handle(String message) {
        if (message == null || !message.startsWith(".")) return false;
        String body = message.substring(1).trim();
        if (body.isEmpty()) return true;
        String[] parts = body.split("\\s+");
        String cmd = parts[0].toLowerCase(Locale.ROOT);
        String[] args = new String[parts.length - 1];
        System.arraycopy(parts, 1, args, 0, args.length);
        try {
            switch (cmd) {
                case "help":
                    chat(".help .toggle .bind .unbind .binds .set .modules");
                    chat(".panic .unpanic .friend .config .waypoint .vclip .hclip .tp");
                    break;
                case "toggle":
                case "t":
                    if (args.length < 1) { chat("Usage: .toggle <module>"); break; }
                    ModuleMatch toggleMatch = findModule(args, 0, args.length);
                    Module m = toggleMatch.module;
                    if (m == null || toggleMatch.consumed != args.length) {
                        chat("Unknown module: " + join(args, 0, args.length));
                        break;
                    }
                    m.toggle();
                    chat(m.getName() + " " + (m.isEnabled() ? "enabled" : "disabled"));
                    break;
                case "bind":
                    bind(args);
                    break;
                case "unbind":
                    unbind(args);
                    break;
                case "binds":
                    listBinds();
                    break;
                case "set":
                    set(args);
                    break;
                case "modules":
                case "mods":
                    for (Module mod : ClientCore.getInstance().getModuleManager().getModules()) {
                        chat((mod.isEnabled() ? "[ON] " : "[OFF] ") + mod.getName());
                    }
                    break;
                case "panic":
                    ClientCore.getInstance().setPanic(true);
                    chat("Panic enabled");
                    break;
                case "unpanic":
                    ClientCore.getInstance().setPanic(false);
                    chat("Panic disabled");
                    break;
                case "friend":
                    if (args.length < 1) { chat("Usage: .friend add|remove|list <name>"); break; }
                    String sub = args[0].toLowerCase(Locale.ROOT);
                    if (sub.equals("list")) {
                        for (String n : ClientCore.getInstance().getFriendManager().getFriends()) chat(n);
                    } else if (args.length >= 2) {
                        if (sub.equals("add")) {
                            ClientCore.getInstance().getFriendManager().add(args[1]);
                            chat("Added " + args[1]);
                        } else if (sub.equals("remove")) {
                            ClientCore.getInstance().getFriendManager().remove(args[1]);
                            chat("Removed " + args[1]);
                        }
                    }
                    break;
                case "config":
                    if (args.length < 1) { chat("Usage: .config save|load|list [name]"); break; }
                    if (args[0].equalsIgnoreCase("save"))
                        ClientCore.getInstance().getConfigManager().save(args.length > 1 ? args[1] : "default");
                    else if (args[0].equalsIgnoreCase("load"))
                        ClientCore.getInstance().getConfigManager().load(args.length > 1 ? args[1] : "default");
                    else if (args[0].equalsIgnoreCase("list"))
                        for (String c : ClientCore.getInstance().getConfigManager().list()) chat(c);
                    break;
                case "waypoint":
                case "wp":
                    waypoint(args);
                    break;
                case "vclip":
                    vclip(args);
                    break;
                case "hclip":
                    hclip(args);
                    break;
                case "tp":
                    tp(args);
                    break;
                default:
                    Module directModule = findModule(parts, 0, 1).module;
                    if (directModule == null) {
                        chat("Unknown command or module: " + cmd + ". Use .help");
                    } else {
                        toggleModule(directModule, args);
                    }
                    break;
            }
        } catch (Exception e) {
            chat("Error: " + e.getMessage());
        }
        return true;
    }

    private void unbind(String[] args) {
        if (args.length < 1) {
            chat("Usage: .unbind <module|all>");
            return;
        }
        if (args[0].equalsIgnoreCase("all")) {
            int n = 0;
            for (Module mod : ClientCore.getInstance().getModuleManager().getModules()) {
                if (mod.getKey() != 0) {
                    mod.getKeybind().setKey(0);
                    n++;
                }
            }
            chat("Unbound " + n + " modules");
            return;
        }
        ModuleMatch match = findModule(args, 0, args.length);
        if (match.module == null) {
            chat("Unknown module: " + join(args, 0, args.length));
            return;
        }
        match.module.getKeybind().setKey(0);
        chat(match.module.getName() + " unbound");
    }

    private void listBinds() {
        boolean any = false;
        for (Module mod : ClientCore.getInstance().getModuleManager().getModules()) {
            if (mod.getKey() == 0) continue;
            any = true;
            String keyName;
            try {
                keyName = KeyboardConstants.getKeyName(mod.getKey());
            } catch (Throwable t) {
                keyName = String.valueOf(mod.getKey());
            }
            chat(mod.getName() + " -> " + keyName);
        }
        if (!any) chat("No binds set");
    }

    private void waypoint(String[] args) {
        Minecraft mc = Minecraft.getMinecraft();
        if (args.length < 1) {
            chat("Usage: .waypoint add [name] | list | del <name> | clear");
            return;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("list")) {
            if (Waypoints.all().isEmpty()) { chat("No waypoints"); return; }
            for (Waypoints.Point p : Waypoints.all()) {
                chat((p.on ? "[ON] " : "[OFF] ") + p.name + " " + p.x + " " + p.y + " " + p.z);
            }
        } else if (sub.equals("clear")) {
            Waypoints.all().clear();
            Waypoints.save();
            chat("Cleared waypoints");
        } else if (sub.equals("del") || sub.equals("remove")) {
            if (args.length < 2) { chat("Usage: .waypoint del <name>"); return; }
            String name = join(args, 1, args.length);
            Waypoints.Point found = null;
            for (Waypoints.Point p : Waypoints.all()) {
                if (p.name.equalsIgnoreCase(name)) { found = p; break; }
            }
            if (found == null) { chat("Not found: " + name); return; }
            Waypoints.all().remove(found);
            Waypoints.save();
            chat("Deleted " + found.name);
        } else if (sub.equals("add")) {
            if (mc.player == null) return;
            Waypoints.Point p = new Waypoints.Point();
            p.x = (int) Math.floor(mc.player.posX);
            p.y = (int) Math.floor(mc.player.posY);
            p.z = (int) Math.floor(mc.player.posZ);
            p.dim = mc.player.dimension;
            p.color = 0;
            p.icon = 0;
            p.on = true;
            p.name = args.length > 1 ? join(args, 1, args.length) : ("WP" + Waypoints.all().size());
            Waypoints.all().add(p);
            Waypoints.save();
            chat("Added " + p.name + " at " + p.x + " " + p.y + " " + p.z);
        } else {
            chat("Usage: .waypoint add [name] | list | del <name> | clear");
        }
    }

    private void vclip(String[] args) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) return;
        if (args.length < 1) { chat("Usage: .vclip <blocks>"); return; }
        try {
            double d = Double.parseDouble(args[0]);
            mc.player.setPositionAndUpdate(mc.player.posX, mc.player.posY + d, mc.player.posZ);
            mc.player.motionY = 0;
            mc.player.fallDistance = 0;
            chat("VClipped " + d);
        } catch (NumberFormatException e) {
            chat("Invalid number");
        }
    }

    private void hclip(String[] args) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) return;
        if (args.length < 1) { chat("Usage: .hclip <blocks>"); return; }
        try {
            double d = Double.parseDouble(args[0]);
            float yaw = mc.player.rotationYaw;
            double rad = Math.toRadians(yaw);
            double x = mc.player.posX - Math.sin(rad) * d;
            double z = mc.player.posZ + Math.cos(rad) * d;
            mc.player.setPositionAndUpdate(x, mc.player.posY, z);
            mc.player.motionX = 0;
            mc.player.motionZ = 0;
            chat("HClipped " + d);
        } catch (NumberFormatException e) {
            chat("Invalid number");
        }
    }

    private void tp(String[] args) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) return;
        if (args.length == 1) {
            // .tp <waypointName>
            for (Waypoints.Point p : Waypoints.all()) {
                if (p.name.equalsIgnoreCase(args[0])) {
                    mc.player.setPositionAndUpdate(p.x + 0.5, p.y, p.z + 0.5);
                    mc.player.motionX = mc.player.motionY = mc.player.motionZ = 0;
                    chat("TP to " + p.name);
                    return;
                }
            }
            chat("Waypoint not found: " + args[0]);
            return;
        }
        if (args.length >= 3) {
            try {
                double x = Double.parseDouble(args[0]);
                double y = Double.parseDouble(args[1]);
                double z = Double.parseDouble(args[2]);
                mc.player.setPositionAndUpdate(x, y, z);
                mc.player.motionX = mc.player.motionY = mc.player.motionZ = 0;
                chat("TP to " + x + " " + y + " " + z);
            } catch (NumberFormatException e) {
                chat("Usage: .tp <x> <y> <z> | .tp <waypoint>");
            }
            return;
        }
        chat("Usage: .tp <x> <y> <z> | .tp <waypoint>");
    }

    private void bind(String[] args) {
        ModuleMatch match = findModule(args, 0, args.length);
        if (match.module == null || match.consumed >= args.length) {
            chat("Usage: .bind <module> <key|none>");
            return;
        }

        String key = args[match.consumed];
        int keyCode;
        if (key.equalsIgnoreCase("none") || key.equalsIgnoreCase("off")) {
            keyCode = 0;
        } else {
            keyCode = parseKey(key);
            if (keyCode < 0) {
                chat("Unknown key: " + key);
                return;
            }
        }
        match.module.getKeybind().setKey(keyCode);
        chat(match.module.getName() + " bound to "
                + (keyCode == 0 ? "none" : KeyboardConstants.getKeyName(keyCode)));
    }

    private void set(String[] args) {
        ModuleMatch match = findModule(args, 0, args.length);
        if (match.module == null || args.length < match.consumed + 2) {
            chat("Usage: .set <module> <setting> <value>");
            return;
        }

        String settingName = args[match.consumed];
        Setting<?> setting = match.module.getSetting(settingName);
        if (setting == null) {
            chat("Unknown setting: " + settingName);
            return;
        }
        String value = join(args, match.consumed + 1, args.length);
        if (!setSetting(setting, value)) {
            chat("Invalid value for " + settingName + ": " + value);
            return;
        }
        chat(match.module.getName() + " " + setting.getName() + " = " + setting.serialize());
    }

    private boolean setSetting(Setting<?> setting, String value) {
        if (setting instanceof BooleanSetting) {
            if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) return false;
        } else if (setting instanceof ModeSetting) {
            boolean valid = false;
            for (String mode : ((ModeSetting) setting).getModes()) {
                if (mode.equalsIgnoreCase(value)) {
                    valid = true;
                    break;
                }
            }
            if (!valid) return false;
        } else if (setting instanceof NumberSetting) {
            try {
                double number = Double.parseDouble(value);
                if (Double.isNaN(number) || Double.isInfinite(number)) return false;
            } catch (NumberFormatException e) {
                return false;
            }
        } else if (setting instanceof KeybindSetting) {
            int keyCode = parseKey(value);
            if (keyCode < 0) return false;
            ((KeybindSetting) setting).setKey(keyCode);
            return true;
        } else if (setting instanceof ColorSetting) {
            String color = value.startsWith("0x") || value.startsWith("0X") ? value.substring(2) : value;
            try {
                Long.parseLong(color, 16);
            } catch (NumberFormatException e) {
                return false;
            }
        }
        setting.deserialize(value);
        return true;
    }

    private void toggleModule(Module module, String[] args) {
        if (args.length > 1 || (args.length == 1 && !isToggleAction(args[0]))) {
            chat("Usage: ." + module.getName().toLowerCase(Locale.ROOT) + " [on|off|toggle]");
            return;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("toggle")) {
            module.toggle();
        } else {
            module.setEnabled(args[0].equalsIgnoreCase("on"));
        }
        chat(module.getName() + " " + (module.isEnabled() ? "enabled" : "disabled"));
    }

    private boolean isToggleAction(String action) {
        return action.equalsIgnoreCase("on") || action.equalsIgnoreCase("off")
                || action.equalsIgnoreCase("toggle");
    }

    private int parseKey(String key) {
        try {
            int keyCode = Integer.parseInt(key);
            return keyCode > 0 && keyCode < 256 ? keyCode : -1;
        } catch (NumberFormatException e) {
            for (int keyCode = 1; keyCode < 256; keyCode++) {
                if (KeyboardConstants.getKeyName(keyCode).equalsIgnoreCase(key)) return keyCode;
            }
            return -1;
        }
    }

    private ModuleMatch findModule(String[] words, int start, int end) {
        Module result = null;
        int consumed = 0;
        StringBuilder candidate = new StringBuilder();
        for (int i = start; i < end; i++) {
            if (candidate.length() > 0) candidate.append(' ');
            candidate.append(words[i]);
            String normalizedCandidate = normalize(candidate.toString());
            for (Module module : ClientCore.getInstance().getModuleManager().getModules()) {
                if (normalize(module.getName()).equals(normalizedCandidate)) {
                    result = module;
                    consumed = i - start + 1;
                    break;
                }
            }
        }
        return new ModuleMatch(result, consumed);
    }

    private String normalize(String value) {
        return value.replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
    }

    private String join(String[] words, int start, int end) {
        StringBuilder result = new StringBuilder();
        for (int i = start; i < end; i++) {
            if (result.length() > 0) result.append(' ');
            result.append(words[i]);
        }
        return result.toString();
    }

    private static final class ModuleMatch {
        final Module module;
        final int consumed;

        ModuleMatch(Module module, int consumed) {
            this.module = module;
            this.consumed = consumed;
        }
    }

    private void chat(String msg) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.ingameGUI != null) {
            mc.ingameGUI.getChatGUI().printChatMessage(new TextComponentString("\u00a7b[Shadow]\u00a7r " + msg));
        }
    }
}
