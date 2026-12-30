package net.shadow.module;

import net.shadow.core.ClientCore;
import net.shadow.event.events.KeyEvent;
import net.shadow.module.impl.combat.*;
import net.shadow.module.impl.hud.*;
import net.shadow.module.impl.misc.*;
import net.shadow.module.impl.movement.*;
import net.shadow.module.impl.player.*;
import net.shadow.module.impl.render.*;
import net.shadow.module.impl.world.*;

import java.util.ArrayList;
import java.util.List;

public final class ModuleManager {
    private final List<Module> modules = new ArrayList<>();

    public void init() {
        // Combat
        register(new KillAura());
        register(new AimAssist());
        register(new AutoClicker());
        register(new Criticals());
        register(new Velocity());
        register(new Reach());
        register(new TriggerBot());
        register(new Chase());
        register(new MaceBot());
        register(new KeepSprint());
        register(new WTap());
        register(new TargetStrafe());
        register(new AutoBlock());
        register(new AutoArmor());
        register(new AutoTotem());
        register(new AutoPotion());
        register(new BowAimbot());
        register(new Hitboxes());

        // Movement
        register(new Sprint());
        register(new Speed());
        register(new Strafe());
        register(new Fly());
        register(new BHop());
        register(new Step());
        register(new LongJump());
        register(new Jesus());
        register(new Spider());
        register(new NoSlow());
        register(new NoFall());
        register(new AntiVoid());
        register(new SafeWalk());
        register(new Scaffold());
        register(new ElytraAssist());
        register(new InventoryMove());
        register(new Timer());
        register(new AirJump());

        // Player
        register(new AutoRespawn());
        register(new FastPlace());
        register(new FastBreak());
        register(new AutoTool());
        register(new ChestStealer());
        register(new InventoryCleaner());
        register(new AutoEat());
        register(new Refill());
        register(new Freecam());
        register(new Blink());
        register(new NoRotate());
        register(new AntiHunger());
        register(new FastUse());

        // Render
        register(new ESP());
        register(new Tracers());
        register(new Nametags());
        register(new Fullbright());
        register(new Xray());
        register(new StorageESP());
        register(new BlockESP());
        register(new Trajectories());
        register(new NoHurtCam());
        register(new NoWeather());
        register(new Zoom());
        register(new Breadcrumbs());

        // World
        register(new Nuker());
        register(new OreMiner());
        register(new AutoMine());
        register(new FastLadder());
        register(new BaseFinder());

        // Misc
        register(new AutoReconnect());
        register(new ChatFilter());
        register(new AntiBot());
        register(new Spammer());
        register(new MiddleClickFriend());
        register(new NameProtect());
        register(new FakeLag());
        register(new ServerInfo());
        register(new ForceTP());
        register(new ClickGUIModule());

        // HUD
        register(new ArrayListHUD());
        register(new net.shadow.module.impl.hud.Stopwatch());
        register(new net.shadow.module.impl.hud.SessionTimer());
        register(new net.shadow.module.impl.misc.AutoGG());
        register(new net.shadow.module.impl.render.Waypoints());
        register(new Watermark());
        register(new Coordinates());
        register(new FPS());
        register(new Ping());
        register(new ArmorHUD());
        register(new PotionHUD());
        register(new Keystrokes());
        register(new CPS());
        register(new SpeedHUD());
        register(new NotificationsHUD());
        register(new Radar());
        register(new Minimap());

        ClientCore.getInstance().getEventBus().register(KeyEvent.class, this::onKey, this);
    }

    private void onKey(KeyEvent e) {
        if (!e.isPressed()) return;
        if (ClientCore.getInstance().isPanic()) return;
        for (Module m : modules) {
            if (m.getKey() != 0 && m.getKey() == e.getKey()) m.toggle();
        }
    }

    public void register(Module module) { modules.add(module); }

    public Module getModule(String name) {
        for (Module m : modules) if (m.getName().equalsIgnoreCase(name)) return m;
        return null;
    }

    public List<Module> getModules() { return modules; }

    public List<Module> getModulesByCategory(Category category) {
        List<Module> list = new ArrayList<>();
        for (Module m : modules) if (m.getCategory() == category) list.add(m);
        return list;
    }

    public List<Module> getEnabledModules() {
        List<Module> list = new ArrayList<>();
        for (Module m : modules) if (m.isEnabled()) list.add(m);
        return list;
    }

    public void disableAll() {
        for (Module m : modules) if (m.isEnabled()) m.setEnabled(false);
    }
}
