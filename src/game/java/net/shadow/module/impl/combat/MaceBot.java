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
 * MaceBot: jump → snowball into GROUND (self launch) → axe smash while falling.
 * Aggressive hit logic — does not wait forever on attack cooldown.
 */
public class MaceBot extends Module {

    private enum Phase { IDLE, APPROACH, LAUNCH, SMASH, RECOVER }

    private final NumberSetting range = new NumberSetting("Range", 24.0, 6.0, 48.0, 1.0);
    private final NumberSetting smashRange = new NumberSetting("SmashRange", 4.5, 2.5, 7.0, 0.1);
    private final NumberSetting recoverTicks = new NumberSetting("RecoverTicks", 4.0, 1.0, 20.0, 1.0);
    private final ModeSetting priority = new ModeSetting("Priority", "Distance", "Distance", "Health");
    private final BooleanSetting autoSwitch = new BooleanSetting("AutoSwitch", true);
    private final BooleanSetting useSnowball = new BooleanSetting("WindCharge", true);
    private final BooleanSetting chase = new BooleanSetting("Chase", true);
    private final BooleanSetting alwaysHit = new BooleanSetting("AlwaysHit", true);
    private final NumberSetting groundPitch = new NumberSetting("GroundPitch", 90.0, 70.0, 90.0, 1.0);
    private final NumberSetting hitRange = new NumberSetting("HitRange", 4.5, 3.0, 6.0, 0.1);

    private Phase phase = Phase.IDLE;
    private EntityLivingBase target;
    private int phaseTicks;
    private int snowballCooldown;
    private int recoverLeft;
    private int attackCooldown;
    private boolean holdingForward;
    private boolean threwThisLaunch;
    private double peakY;

    public MaceBot() {
        super("MaceBot", "Ground wind-charge launch + axe smash", Category.COMBAT);
        addSetting(range);
        addSetting(smashRange);
        addSetting(recoverTicks);
        addSetting(priority);
        addSetting(autoSwitch);
        addSetting(useSnowball);
        addSetting(chase);
        addSetting(alwaysHit);
        addSetting(groundPitch);
        addSetting(hitRange);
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
        if (attackCooldown > 0) attackCooldown--;

        target = findTarget(mc);
        if (target == null) {
            reset(mc);
            return;
        }

        // Keep looking at target except the exact throw frame
        if (!(phase == Phase.LAUNCH && phaseTicks >= 1 && phaseTicks <= 3)) {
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
        }
    }

    private void doApproach(Minecraft mc) {
        phase = Phase.APPROACH;
        double d = dist(mc.player, target);

        // Already in the air near them → smash
        if (!mc.player.onGround && d <= smashRange.getValue() + 2.0) {
            phase = Phase.SMASH;
            phaseTicks = 0;
            switchToMace(mc);
            tryHit(mc);
            return;
        }

        // Close on ground → launch
        if (d <= smashRange.getValue() + 3.0 && mc.player.onGround) {
            phase = Phase.LAUNCH;
            phaseTicks = 0;
            peakY = mc.player.posY;
            threwThisLaunch = false;
            return;
        }

        // Chase
        if (chase.isEnabled()) {
            holdForward(mc, true);
            if (sprintOk(mc)) mc.player.setSprinting(true);
            if (mc.player.onGround && (mc.player.isCollidedHorizontally || d < 8.0)) {
                // small hop while closing sometimes
            }
        }

        // Hit on ground while closing if in range
        if (d <= hitRange.getValue()) {
            tryHit(mc);
        }
    }

    private void doLaunch(Minecraft mc) {
        holdForward(mc, false);
        phaseTicks++;

        // Tick 1: jump
        if (phaseTicks == 1) {
            if (mc.player.onGround) mc.player.jump();
            peakY = mc.player.posY;
        }
        if (mc.player.posY > peakY) peakY = mc.player.posY;

        // Tick 2-3: throw snowball straight into the ground under feet
        if (useSnowball.isEnabled() && !threwThisLaunch && phaseTicks >= 2 && phaseTicks <= 3) {
            throwAtGround(mc);
            threwThisLaunch = true;
        }

        // Tick 3+: switch to axe and start smashing
        if (phaseTicks >= 3) {
            switchToMace(mc);
            face(mc, target);
            tryHit(mc);
        }

        // Enter smash once airborne a moment or already falling
        if (phaseTicks >= 4 && (!mc.player.onGround || threwThisLaunch)) {
            phase = Phase.SMASH;
            phaseTicks = 0;
            switchToMace(mc);
        }

        if (phaseTicks > 15) {
            phase = Phase.SMASH;
            phaseTicks = 0;
        }
    }

    private void doSmash(Minecraft mc) {
        switchToMace(mc);
        phaseTicks++;
        face(mc, target);

        double d = dist(mc.player, target);

        // Stay on top of them
        if (d > 1.5 && d < range.getValue()) holdForward(mc, true);
        else holdForward(mc, false);

        // HIT — every chance we get while near them
        if (d <= hitRange.getValue()) {
            tryHit(mc);
        }

        // Landed → short recover then go again
        if (mc.player.onGround && phaseTicks > 3) {
            tryHit(mc);
            phase = Phase.RECOVER;
            recoverLeft = recoverTicks.getInt();
            phaseTicks = 0;
            holdForward(mc, false);
        }

        if (phaseTicks > 35) {
            phase = Phase.APPROACH;
            phaseTicks = 0;
        }
    }

    private void doRecover(Minecraft mc) {
        holdForward(mc, false);
        recoverLeft--;
        face(mc, target);

        double d = dist(mc.player, target);
        if (d <= hitRange.getValue()) tryHit(mc);

        if (recoverLeft <= 0) {
            phase = Phase.APPROACH;
            phaseTicks = 0;
            threwThisLaunch = false;
        }
    }

    /** Attack as soon as cooldown allows. alwaysHit lowers the bar. */
    private void tryHit(Minecraft mc) {
        if (target == null || attackCooldown > 0) return;
        if (!switchToMace(mc)) return;

        face(mc, target);

        float str = mc.player.getCooledAttackStrength(0.0f);
        float need = alwaysHit.isEnabled() ? 0.15f : 0.85f;
        if (str < need) return;

        mc.playerController.attackEntity(mc.player, target);
        mc.player.swingArm(EnumHand.MAIN_HAND);
        attackCooldown = alwaysHit.isEnabled() ? 2 : 5;
    }

    /** Look almost straight down and throw snowball so blast launches YOU. */
    private void throwAtGround(Minecraft mc) {
        if (!switchToSnowball(mc)) return;

        // Yaw toward target so boost doesn't send you away; pitch into floor
        if (target != null) {
            double dx = target.posX - mc.player.posX;
            double dz = target.posZ - mc.player.posZ;
            mc.player.rotationYaw = (float) (MathHelper.atan2(dz, dx) * 180.0 / Math.PI) - 90.0f;
        }
        mc.player.rotationPitch = groundPitch.getFloat(); // 90 = straight down

        mc.playerController.processRightClick(mc.player, mc.world, EnumHand.MAIN_HAND);
        mc.player.swingArm(EnumHand.MAIN_HAND);
        snowballCooldown = 8;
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
            list.add(p);
        }
        if (list.isEmpty()) return null;
        if (priority.is("Health")) list.sort(Comparator.comparingDouble(EntityLivingBase::getHealth));
        else list.sort(Comparator.comparingDouble(e -> dist(mc.player, e)));
        return list.get(0);
    }

    private static void face(Minecraft mc, EntityLivingBase t) {
        double lx = t.posX + (t.posX - t.lastTickPosX);
        double ly = t.posY + t.getEyeHeight() * 0.5 + (t.posY - t.lastTickPosY);
        double lz = t.posZ + (t.posZ - t.lastTickPosZ);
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
        return !mc.player.isSneaking() && mc.player.getFoodStats().getFoodLevel() > 6;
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
        attackCooldown = 0;
    }
}
