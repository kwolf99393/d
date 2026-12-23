package net.shadow.module.impl.combat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.MathHelper;
import net.shadow.core.ClientCore;
import net.shadow.event.events.TickEvent;
import net.shadow.module.Category;
import net.shadow.module.Module;
import net.shadow.module.settings.BooleanSetting;
import net.shadow.module.settings.ModeSetting;
import net.shadow.module.settings.NumberSetting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * MaceBot for 1.12 "mace" servers where:
 *   - mace  = axe
 *   - wind charge = snowball
 *
 * Flow: get near target → jump → throw snowball at GROUND under feet
 * so the blast launches YOU up → fall onto target → axe smash.
 */
public class MaceBot extends Module {

    private enum Phase {
        IDLE, APPROACH, LAUNCH, SMASH, RECOVER
    }

    private final NumberSetting range = new NumberSetting("Range", 20.0, 6.0, 40.0, 1.0);
    private final NumberSetting smashRange = new NumberSetting("SmashRange", 4.0, 2.5, 6.0, 0.1);
    private final NumberSetting launchHeight = new NumberSetting("LaunchHeight", 1.4, 0.6, 3.0, 0.1);
    private final NumberSetting fallSpeed = new NumberSetting("FallSpeed", -0.55, -1.5, -0.2, 0.05);
    private final NumberSetting recoverTicks = new NumberSetting("RecoverTicks", 8.0, 2.0, 25.0, 1.0);
    private final ModeSetting priority = new ModeSetting("Priority", "Distance", "Distance", "Health");
    private final BooleanSetting autoSwitch = new BooleanSetting("AutoSwitch", true);
    private final BooleanSetting useSnowball = new BooleanSetting("WindCharge", true);
    private final BooleanSetting chase = new BooleanSetting("Chase", true);
    private final BooleanSetting critOnly = new BooleanSetting("FallHitOnly", true);
    private final BooleanSetting multiHit = new BooleanSetting("GroundCombo", true);
    private final NumberSetting groundAps = new NumberSetting("GroundAPS", 9.0, 4.0, 15.0, 0.5);
    /** Pitch when throwing at ground. 90 = straight down. Lower = slightly forward. */
    private final NumberSetting groundPitch = new NumberSetting("GroundPitch", 88.0, 70.0, 90.0, 1.0);

    private Phase phase = Phase.IDLE;
    private EntityLivingBase target;
    private int phaseTicks;
    private int snowballCooldown;
    private int recoverLeft;
    private long lastGroundHit;
    private boolean holdingForward;
    private double peakY;
    private boolean threwThisLaunch;

    public MaceBot() {
        super("MaceBot", "Axe mace + snowball wind-charge smash bot", Category.COMBAT);
        addSetting(range);
        addSetting(smashRange);
        addSetting(launchHeight);
        addSetting(fallSpeed);
        addSetting(recoverTicks);
        addSetting(priority);
        addSetting(autoSwitch);
        addSetting(useSnowball);
        addSetting(chase);
        addSetting(critOnly);
        addSetting(multiHit);
        addSetting(groundAps);
        addSetting(groundPitch);
    }

    @Override
    protected void registerListeners() {
        ClientCore.getInstance().getEventBus().register(TickEvent.class, this::onTick, this);
    }

    private void onTick(TickEvent e) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null || mc.world == null || mc.currentScreen != null) {
            reset(mc);
            return;
        }

        if (snowballCooldown > 0) snowballCooldown--;

        target = findTarget(mc);
        if (target == null) {
            reset(mc);
            return;
        }

        // Face target except during the ground-throw frame
        if (!(phase == Phase.LAUNCH && phaseTicks >= 2 && phaseTicks <= 4)) {
            face(mc, target);
        }

        switch (phase) {
            case IDLE:
            case APPROACH:
                doApproach(mc);
                break;
            case LAUNCH:
                doLaunch(mc);
                break;
            case SMASH:
                doSmash(mc);
                break;
            case RECOVER:
                doRecover(mc);
                break;
            default:
                phase = Phase.IDLE;
                break;
        }
    }

    private void doApproach(Minecraft mc) {
        phase = Phase.APPROACH;
        double d = dist(mc.player, target);

        // Already falling onto them
        if (!mc.player.onGround && mc.player.motionY < fallSpeed.getValue()
                && d <= smashRange.getValue() + 1.5) {
            switchToMace(mc);
            phase = Phase.SMASH;
            phaseTicks = 0;
            return;
        }

        // Close enough on ground → launch sequence
        if (d <= smashRange.getValue() + 2.5 && mc.player.onGround) {
            phase = Phase.LAUNCH;
            phaseTicks = 0;
            peakY = mc.player.posY;
            threwThisLaunch = false;
            return;
        }

        if (chase.isEnabled()) {
            holdForward(mc, true);
            if (sprintOk(mc)) mc.player.setSprinting(true);
            if (mc.player.onGround && mc.player.isCollidedHorizontally) mc.player.jump();
        }

        if (multiHit.isEnabled() && d <= smashRange.getValue()
                && mc.player.onGround && !critOnly.isEnabled()) {
            tryGroundHit(mc);
        }
    }

    private void doLaunch(Minecraft mc) {
        holdForward(mc, false);
        phaseTicks++;

        // 1) Jump
        if (phaseTicks == 1 && mc.player.onGround) {
            mc.player.jump();
            peakY = mc.player.posY;
        }

        if (mc.player.posY > peakY) peakY = mc.player.posY;

        // 2) Throw snowball at the GROUND under/near feet → blast launches YOU up
        if (useSnowball.isEnabled() && !threwThisLaunch
                && phaseTicks >= 2 && phaseTicks <= 4
                && snowballCooldown <= 0) {
            throwWindChargeAtGround(mc);
            threwThisLaunch = true;
        }

        // 3) Swap back to axe (mace)
        if (phaseTicks >= 4) switchToMace(mc);

        // 4) Once rising/falling from the boost → smash phase
        double gained = peakY - target.posY;
        boolean highEnough = gained >= launchHeight.getValue()
                || mc.player.motionY < -0.05
                || (threwThisLaunch && phaseTicks >= 6);
        if (phaseTicks > 4 && highEnough) {
            phase = Phase.SMASH;
            phaseTicks = 0;
            switchToMace(mc);
            face(mc, target);
        }

        if (phaseTicks > 25) {
            phase = Phase.APPROACH;
            phaseTicks = 0;
            threwThisLaunch = false;
        }
    }

    private void doSmash(Minecraft mc) {
        switchToMace(mc);
        phaseTicks++;

        face(mc, target);
        double d = dist(mc.player, target);

        // Keep drifting onto them while airborne
        if (d > 1.0 && d < range.getValue()) {
            holdForward(mc, true);
        } else {
            holdForward(mc, false);
        }

        boolean falling = mc.player.motionY <= fallSpeed.getValue() || !mc.player.onGround;
        if (d <= smashRange.getValue() && falling) {
            if (!critOnly.isEnabled() || mc.player.motionY < -0.08) {
                if (mc.player.getCooledAttackStrength(0.5f) >= 0.85f) {
                    mc.playerController.attackEntity(mc.player, target);
                    mc.player.swingArm(EnumHand.MAIN_HAND);
                }
            }
        }

        if (mc.player.onGround && phaseTicks > 2) {
            if (d <= smashRange.getValue() && mc.player.getCooledAttackStrength(0.0f) >= 0.9f) {
                mc.playerController.attackEntity(mc.player, target);
                mc.player.swingArm(EnumHand.MAIN_HAND);
            }
            phase = Phase.RECOVER;
            recoverLeft = recoverTicks.getInt();
            phaseTicks = 0;
            holdForward(mc, false);
        }

        if (phaseTicks > 40) {
            phase = Phase.APPROACH;
            phaseTicks = 0;
        }
    }

    private void doRecover(Minecraft mc) {
        holdForward(mc, false);
        recoverLeft--;
        face(mc, target);

        if (recoverLeft <= 0) {
            phase = Phase.APPROACH;
            phaseTicks = 0;
            threwThisLaunch = false;
        }
    }

    /**
     * Look almost straight down at the ground under / slightly in front of feet,
     * then right-click snowball. Blast launches the player upward.
     */
    private void throwWindChargeAtGround(Minecraft mc) {
        if (!switchToSnowball(mc)) return;

        // Face roughly toward target yaw so boost doesn't send you the wrong way,
        // but pitch hard into the ground.
        if (target != null) {
            double dx = target.posX - mc.player.posX;
            double dz = target.posZ - mc.player.posZ;
            mc.player.rotationYaw = (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
        }
        mc.player.rotationPitch = (float) groundPitch.getValue(); // ~88 = nearly straight down

        mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
        mc.player.swingArm(EnumHand.MAIN_HAND);
        snowballCooldown = 10;
    }

    private void tryGroundHit(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (now - lastGroundHit < 1000.0 / groundAps.getValue()) return;
        if (mc.player.getCooledAttackStrength(0.5f) < 0.9f) return;
        switchToMace(mc);
        mc.playerController.attackEntity(mc.player, target);
        mc.player.swingArm(EnumHand.MAIN_HAND);
        lastGroundHit = now;
    }

    private boolean switchToMace(Minecraft mc) {
        if (!autoSwitch.isEnabled()) return isHoldingAxe(mc);
        if (isHoldingAxe(mc)) return true;
        int slot = findAxeSlot(mc);
        if (slot < 0) return false;
        mc.player.inventory.currentItem = slot;
        return true;
    }

    private boolean switchToSnowball(Minecraft mc) {
        if (!autoSwitch.isEnabled()) return isHoldingSnowball(mc);
        if (isHoldingSnowball(mc)) return true;
        int slot = findItemSlot(mc, Items.SNOWBALL);
        if (slot < 0) return false;
        mc.player.inventory.currentItem = slot;
        return true;
    }

    private static boolean isHoldingAxe(Minecraft mc) {
        ItemStack s = mc.player.getHeldItemMainhand();
        return s != null && !s.func_190926_b() && s.getItem() instanceof ItemAxe;
    }

    private static boolean isHoldingSnowball(Minecraft mc) {
        ItemStack s = mc.player.getHeldItemMainhand();
        return s != null && !s.func_190926_b() && s.getItem() == Items.SNOWBALL;
    }

    private static int findAxeSlot(Minecraft mc) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = mc.player.inventory.getStackInSlot(i);
            if (s != null && !s.func_190926_b() && s.getItem() instanceof ItemAxe) return i;
        }
        return -1;
    }

    private static int findItemSlot(Minecraft mc, Item item) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = mc.player.inventory.getStackInSlot(i);
            if (s != null && !s.func_190926_b() && s.getItem() == item) return i;
        }
        return -1;
    }

    private EntityLivingBase findTarget(Minecraft mc) {
        List<EntityLivingBase> list = new ArrayList<>();
        for (Entity ent : mc.world.loadedEntityList) {
            if (!(ent instanceof EntityPlayer)) continue;
            EntityPlayer p = (EntityPlayer) ent;
            if (p == mc.player || p.isDead || p.getHealth() <= 0) continue;
            if (dist(mc.player, p) > range.getValue()) continue;
            if (ClientCore.getInstance().getFriendManager().isFriend(p.getName())) continue;
            Module antiBot = ClientCore.getInstance().getModuleManager().getModule("AntiBot");
            if (antiBot instanceof net.shadow.module.impl.misc.AntiBot && antiBot.isEnabled()
                    && ((net.shadow.module.impl.misc.AntiBot) antiBot).isBot(p)) continue;
            list.add(p);
        }
        if (list.isEmpty()) return null;
        if (priority.is("Health")) {
            list.sort(Comparator.comparingDouble(EntityLivingBase::getHealth));
        } else {
            list.sort(Comparator.comparingDouble(e -> dist(mc.player, e)));
        }
        return list.get(0);
    }

    private static void face(Minecraft mc, EntityLivingBase t) {
        double lx = t.posX + (t.posX - t.lastTickPosX) * 2.0;
        double ly = t.posY + t.getEyeHeight() * 0.7 + (t.posY - t.lastTickPosY) * 2.0;
        double lz = t.posZ + (t.posZ - t.lastTickPosZ) * 2.0;
        double dx = lx - mc.player.posX;
        double dy = ly - (mc.player.posY + mc.player.getEyeHeight());
        double dz = lz - mc.player.posZ;
        double horiz = MathHelper.sqrt(dx * dx + dz * dz);
        mc.player.rotationYaw = (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
        mc.player.rotationPitch = (float) (-(MathHelper.atan2(dy, horiz) * 180.0 / Math.PI));
    }

    private static double dist(Entity a, Entity b) {
        double dx = a.posX - b.posX;
        double dy = a.posY - b.posY;
        double dz = a.posZ - b.posZ;
        return MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static boolean sprintOk(Minecraft mc) {
        return !mc.player.isSneaking() && !mc.player.isElytraFlying()
                && mc.player.getFoodStats().getFoodLevel() > 6;
    }

    private void holdForward(Minecraft mc, boolean on) {
        if (on) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), true);
            holdingForward = true;
        } else if (holdingForward) {
            KeyBinding.setKeyBindState(mc.gameSettings.keyBindForward.getKeyCode(), false);
            holdingForward = false;
        }
    }

    private void reset(Minecraft mc) {
        phase = Phase.IDLE;
        phaseTicks = 0;
        target = null;
        threwThisLaunch = false;
        holdForward(mc, false);
    }

    @Override
    protected void onDisable() {
        reset(Minecraft.getMinecraft());
        recoverLeft = 0;
        snowballCooldown = 0;
    }
}
