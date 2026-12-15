package net.minecraft.client.gui;

import com.google.common.collect.Lists;
import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import net.lax1dude.eaglercraft.EagRuntime;
import net.lax1dude.eaglercraft.EaglercraftRandom;
import net.lax1dude.eaglercraft.EaglercraftVersion;
import net.lax1dude.eaglercraft.IOUtils;
import net.lax1dude.eaglercraft.internal.PlatformApplication;
import net.lax1dude.eaglercraft.internal.PlatformOpenGL;
import net.lax1dude.eaglercraft.minecraft.MainMenuSkyboxTexture;
import net.lax1dude.eaglercraft.opengl.WorldRenderer;
import net.lax1dude.eaglercraft.sp.SingleplayerServerController;
import net.lax1dude.eaglercraft.sp.gui.GuiScreenIntegratedServerBusy;
import net.lax1dude.eaglercraft.sp.gui.GuiScreenIntegratedServerStartup;
import net.lax1dude.eaglercraft.opengl.EaglercraftGPU;
import net.lax1dude.eaglercraft.opengl.GlStateManager;
import net.lax1dude.eaglercraft.opengl.RealOpenGLEnums;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.IResource;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServerDemo;
import net.minecraft.world.storage.ISaveFormat;
import net.minecraft.world.storage.WorldInfo;
import net.peyton.eagler.gui.GuiCredits;
import net.lax1dude.eaglercraft.profile.*;

public class GuiMainMenu extends GuiScreen {
	private static final EaglercraftRandom RANDOM = new EaglercraftRandom();
	private final float updateCounter;
	private String splashText;
	private GuiButton buttonResetDemo;
	private float panoramaTimer;
	private static MainMenuSkyboxTexture viewportTexture = null;
	private static MainMenuSkyboxTexture viewportTexture2 = null;
	public static final String MORE_INFO_TEXT = "Please click " + TextFormatting.UNDERLINE + "here"
			+ TextFormatting.RESET + " for more information.";
	private static final ResourceLocation SPLASH_TEXTS = new ResourceLocation("texts/splashes.txt");
	private static final ResourceLocation MINECRAFT_TITLE_TEXTURES = new ResourceLocation(
			"textures/gui/title/minecraft.png");
	private static final ResourceLocation field_194400_H = new ResourceLocation("textures/gui/title/edition.png");
	private static final ResourceLocation[] TITLE_PANORAMA_PATHS = new ResourceLocation[] {
			new ResourceLocation("textures/gui/title/background/panorama_0.png"),
			new ResourceLocation("textures/gui/title/background/panorama_1.png"),
			new ResourceLocation("textures/gui/title/background/panorama_2.png"),
			new ResourceLocation("textures/gui/title/background/panorama_3.png"),
			new ResourceLocation("textures/gui/title/background/panorama_4.png"),
			new ResourceLocation("textures/gui/title/background/panorama_5.png") };
	private ResourceLocation backgroundTexture = null;
	private static ResourceLocation backgroundTexture2 = null;
	private int field_193978_M;
	private int field_193979_N;

	public GuiMainMenu() {
		this.splashText = "missingno";
		IResource iresource = null;
		try {
			List<String> list = Lists.<String>newArrayList();
			iresource = Minecraft.getMinecraft().getResourceManager().getResource(SPLASH_TEXTS);
			BufferedReader bufferedreader = new BufferedReader(
					new InputStreamReader(iresource.getInputStream(), StandardCharsets.UTF_8));
			String s;
			while ((s = bufferedreader.readLine()) != null) {
				s = s.trim();
				if (!s.isEmpty()) list.add(s);
			}
			if (!list.isEmpty()) {
				while (true) {
					this.splashText = list.get(RANDOM.nextInt(list.size()));
					if (this.splashText.hashCode() != 125780783) break;
				}
			}
		} catch (IOException var8) {
		} finally {
			IOUtils.closeQuietly((Closeable) iresource);
		}
		this.updateCounter = RANDOM.nextFloat();
	}

	public void updateScreen() {}
	public boolean doesGuiPauseGame() { return false; }
	protected void keyTyped(char typedChar, int keyCode) throws IOException {}

	public void initGui() {
		if (!this.mc.gameSettings.hasSeenFirstLoad) {
			this.mc.displayGuiScreen(new GuiScreenFirstLoad(this.mc.gameSettings));
			return;
		}
		viewportTexture = new MainMenuSkyboxTexture(256, 256);
		this.backgroundTexture = this.mc.getTextureManager().getDynamicTextureLocation("background", this.viewportTexture);
		viewportTexture2 = new MainMenuSkyboxTexture(256, 256);
		backgroundTexture2 = this.mc.getTextureManager().getDynamicTextureLocation("background", viewportTexture2);
		this.field_193978_M = this.fontRendererObj.getStringWidth("Resources copyright Mojang AB");
		this.field_193979_N = this.width - this.field_193978_M - 2;
		Calendar calendar = Calendar.getInstance();
		calendar.setTime(new Date());
		if (calendar.get(2) + 1 == 12 && calendar.get(5) == 24) this.splashText = I18n.format("eaglercraft.splashes.xmas");
		else if (calendar.get(2) + 1 == 1 && calendar.get(5) == 1) this.splashText = I18n.format("eaglercraft.splashes.newyear");
		else if (calendar.get(2) + 1 == 10 && calendar.get(5) == 31) this.splashText = I18n.format("eaglercraft.splashes.halloween");
		int j = this.height / 4 + 48;
		if (this.mc.isDemo()) this.addDemoButtons(j, 24);
		else this.addSingleplayerMultiplayerButtons(j, 24);
		this.buttonList.add(new GuiButton(0, this.width / 2 - 100, j + 72 + 12, 98, 20, I18n.format("menu.options")));
		this.buttonList.add(new GuiButton(4, this.width / 2 + 2, j + 72 + 12, 98, 20, I18n.format("Edit Profile")));
		this.buttonList.add(new GuiButtonLanguage(5, this.width / 2 - 124, j + 72 + 12));
		this.buttonList.add(new GuiButton(20, 10, this.height - 30, 110, 20, "Mods"));
		for (GuiButton b : this.buttonList) {
			if (b.id == 1 || b.id == 11) { b.xPosition = 10; b.yPosition = this.height - 52; b.width = 110; }
			if (b.id == 2 || b.id == 12) { b.xPosition = 124; b.yPosition = this.height - 52; b.width = 110; }
			if (b.id == 0) { b.xPosition = 124; b.yPosition = this.height - 30; b.width = 110; }
			if (b.id == 5) { b.xPosition = 238; b.yPosition = this.height - 52; }
			if (b.id == 14) { b.xPosition = 238; b.yPosition = this.height - 30; b.width = 60; }
			if (b.id == 4) { b.xPosition = this.width - 135; b.yPosition = 12; b.width = 110; b.displayString = "Profile"; }
		}
	}

	private void addSingleplayerMultiplayerButtons(int p_73969_1_, int p_73969_2_) {
		this.buttonList.add(new GuiButton(1, this.width / 2 - 100, p_73969_1_, I18n.format("menu.singleplayer")));
		this.buttonList.add(new GuiButton(2, this.width / 2 - 100, p_73969_1_ + p_73969_2_ * 1, I18n.format("menu.multiplayer")));
		this.buttonList.add(new GuiButton(14, this.width / 2 - 100, p_73969_1_ + p_73969_2_ * 2, I18n.format("menu.credits")));
	}

	private void addDemoButtons(int p_73972_1_, int p_73972_2_) {
		this.buttonList.add(new GuiButton(11, this.width / 2 - 100, p_73972_1_, I18n.format("menu.playdemo")));
		this.buttonResetDemo = this.addButton(new GuiButton(12, this.width / 2 - 100, p_73972_1_ + p_73972_2_ * 1, I18n.format("menu.resetdemo")));
		ISaveFormat isaveformat = this.mc.getSaveLoader();
		WorldInfo worldinfo = isaveformat.getWorldInfo("Demo_World");
		if (worldinfo == null) this.buttonResetDemo.enabled = false;
	}

	protected void actionPerformed(GuiButton button) throws IOException {
		if (button.id == 20) this.mc.displayGuiScreen(new net.shadow.gui.ShadowModsScreen(this));
		if (button.id == 0) this.mc.displayGuiScreen(new GuiOptions(this, this.mc.gameSettings));
		if (button.id == 5) this.mc.displayGuiScreen(new GuiLanguage(this, this.mc.gameSettings, this.mc.getLanguageManager()));
		if (button.id == 1) this.mc.displayGuiScreen(new GuiScreenIntegratedServerStartup(this));
		if (button.id == 2) this.mc.displayGuiScreen(new GuiMultiplayer(this));
		if (button.id == 4) this.mc.displayGuiScreen(new GuiScreenEditProfile(this));
		if (button.id == 11) this.mc.launchIntegratedServer("Demo_World", "Demo_World", WorldServerDemo.DEMO_WORLD_SETTINGS);
		if (button.id == 12) {
			ISaveFormat isaveformat = this.mc.getSaveLoader();
			WorldInfo worldinfo = isaveformat.getWorldInfo("Demo_World");
			if (worldinfo != null) {
				this.mc.displayGuiScreen(new GuiYesNo(this, I18n.format("selectWorld.deleteQuestion"),
						"'" + worldinfo.getWorldName() + "' " + I18n.format("selectWorld.deleteWarning"),
						I18n.format("selectWorld.deleteButton"), I18n.format("gui.cancel"), 12));
			}
		}
		if (button.id == 14) this.mc.displayGuiScreen(new GuiCredits(this, "/assets/eagler/credits.txt"));
	}

	public void confirmClicked(boolean result, int id) {
		if (result && id == 12) {
			ISaveFormat isaveformat = this.mc.getSaveLoader();
			isaveformat.flushCache();
			isaveformat.deleteWorldDirectory("Demo_World");
			this.mc.displayGuiScreen(new GuiScreenIntegratedServerBusy(this, "singleplayer.busy.deleting",
					"singleplayer.failed.deleting", SingleplayerServerController::isReady));
		} else if (id == 12) {
			this.mc.displayGuiScreen(this);
		}
	}

	public void drawScreen(int mouseX, int mouseY, float partialTicks) {
		this.drawGradientRect(0, 0, this.width, this.height, 0xFF0A0A1E, 0xFF1A1A3A);
		GlStateManager.pushMatrix();
		GlStateManager.translate(10.0F, (float) (this.height - 106), 0.0F);
		GlStateManager.scale(2.5F, 2.5F, 1.0F);
		this.fontRendererObj.drawStringWithShadow("Shadow", 0, 0, 0xFF2277FF);
		this.fontRendererObj.drawStringWithShadow("Client", 0, 10, 0xFF55AAFF);
		GlStateManager.popMatrix();
		this.drawCenteredString(this.fontRendererObj, this.splashText, this.width / 2, this.height / 2 - 20, 0xFFFFCC44);
		this.drawString(this.fontRendererObj, "Minecraft 1.12.2", 2, 2, -1);
		this.drawString(this.fontRendererObj, "Shadow Client (" + EaglercraftVersion.projectOriginVersion + ")", 2, 12, -1);
		this.drawString(this.fontRendererObj, "Resources copyright Mojang AB", this.field_193979_N, this.height - 10, -1);
		super.drawScreen(mouseX, mouseY, partialTicks);
	}

	public void onGuiClosed() {}
}
