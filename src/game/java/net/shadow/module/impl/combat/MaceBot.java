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
 * State machine: FIND → APPROACH → LAUNCH → SMASH → RECOVER
 * Throws snowball AT the target, then falls/smashes with axe.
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
    private final NumberSetting throwLead = new NumberSetting("ThrowLead", 1.6, 0.0, 4.0, 0.1);

    private Phase phase = Phase.IDLE;
    private EntityLivingBase target;
    private int phaseTicks;
    private int snowballCooldown;
    private int recoverLeft;
    private long lastGroundHit;
    private boolean holdingForward;
    private double peakY;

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
        addSetting(throwLead);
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

        // Don't override aim while throwing — throwWindCharge sets its own aim
        if (phase != Phase.LAUNCH || phaseTicks < 2 || phaseTicks > 5) {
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

        if (!mc.player.onGround && mc.player.motionY < fallSpeed.getValue()
                && d <= smashRange.getValue() + 1.5) {
            switchToMace(mc);
            phase = Phase.SMASH;
            phaseTicks = 0;
            return;
        }

        if (d <= smashRange.getValue() + 2.0 && mc.player.onGround) {
            phase = Phase.LAUNCH;
            phaseTicks = 0;
            peakY = mc.player.posY;
            return;
        }

        // Mid-range: throw wind charge AT them while closing
        if (useSnowball.isEnabled() && d > smashRange.getValue() + 1.0
                && d < range.getValue() * 0.85 && snowballCooldown <= 0
                && mc.player.onGround) {
            throwWindChargeAtTarget(mc);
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

        if (phaseTicks == 1 && mc.player.onGround) {
            mc.player.jump();
            peakY = mc.player.posY;
        }

        if (mc.player.posY > peakY) peakY = mc.player.posY;

        // Fire wind charge AT the target (not straight up)
        if (useSnowball.isEnabled() && phaseTicks >= 2 && phaseTicks <= 5 && snowballCooldown <= 0) {
            throwWindChargeAtTarget(mc);
        }

        if (phaseTicks >= 5) switchToMace(mc);

        double gained = peakY - target.posY;
        boolean highEnough = gained >= launchHeight.getValue() || mc.player.motionY < -0.1;
        if (phaseTicks > 4 && highEnough && mc.player.motionY < 0.05) {
            phase = Phase.SMASH;
            phaseTicks = 0;
            switchToMace(mc);
        }

        if (phaseTicks > 25) {
            phase = Phase.APPROACH;
            phaseTicks = 0;
        }
    }

    private void doSmash(Minecraft mc) {
        switchToMace(mc);
        phaseTicks++;

        face(mc, target);
        double d = dist(mc.player, target);

        if (d > 1.2 && d < range.getValue()) {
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

        // Peel / poke with snowball aimed at them
        if (useSnowball.isEnabled() && recoverLeft == recoverTicks.getInt() - 1 && snowballCooldown <= 0) {
            double d = dist(mc.player, target);
            if (d < 6.0) {
                throwWindChargeAtTarget(mc);
                switchToMace(mc);
            }
        }

        if (recoverLeft <= 0) {
            phase = Phase.APPROACH;
            phaseTicks = 0;
        }
    }

    /** Aim snowball at target body with motion lead, then throw. */
    private void throwWindChargeAtTarget(Minecraft mc) {
        if (!switchToSnowball(mc)) return;
        if (target == null) return;

        aimSnowball(mc, target);

        mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
        mc.player.swingArm(EnumHand.MAIN_HAND);
        snowballCooldown = 8;
    }

    /**
 * Predict where the target will be and set yaw/pitch for snowball trajectory.
 * Snowballs in 1.12 are ~1.5 speed with gravity; simple lead works well at PvP ranges.
 */
    private void aimSnowball(Minecraft mc, EntityLivingBase t) {
        double lead = throwLead.getValue();
        double vx = t.posX - t.lastTickPosX;
        double vy = t.posY - t.lastTickPosY;
        double vz = t.posZ - t.lastTickPosZ;

        // Aim at mid-body, not feet
        double tx = t.posX + vx * lead;
        double ty = t.posY + t.getEyeHeight() * 0.45 + vy * lead;
        double tz = t.posZ + vz * lead;

        double dx = tx - mc.player.posX;
        double dy = ty - (mc.player.posY + mc.player.getEyeHeight());
        double dz = tz - mc.player.posZ;

        double horiz = MathHelper.sqrt(dx * dx + dz * dz);

        // Slight gravity compensation so throws land on body at mid range
        double dist3 = MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
        double gravityBias = Math.min(8.0, dist3 * 0.12);
        dy += gravityBias;

        mc.player.rotationYaw = (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
        mc.player.rotationPitch = (float) (-(MathHelper.atan2(dy, horiz) * 180.0 / Math.PI));

        // Clamp pitch so we never throw into the floor or straight up by accident
        if (mc.player.rotationPitch > 80.0f) mc.player.rotationPitch = 80.0f;
        if (mc.player.rotationPitch < -80.0f) mc.player.rotationPitch = -80.0f;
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
        holdForward(mc, false);
    }

    @Override
    protected void onDisable() {
        reset(Minecraft.getMinecraft());
        recoverLeft = 0;
        snowballCooldown = 0;
    }
}
