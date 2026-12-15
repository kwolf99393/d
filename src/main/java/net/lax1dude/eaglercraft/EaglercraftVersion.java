package net.lax1dude.eaglercraft;

public class EaglercraftVersion {


	//////////////////////////////////////////////////////////////////////

	/// Customize these to fit your fork:

	public static final String projectForkName = "Shadow Client";
	public static final String projectForkVersion = "1.0";
	public static final String projectForkVendor = "Shadow";

	public static final String projectForkURL = "https://github.com/kwolf99393/eaglercraft-base-client";

	//////////////////////////////////////////////////////////////////////

	public static final String projectOriginName = "Shadow Client";
	public static final String projectOriginAuthor = "Shadow";
	public static final String projectOriginVersion = "1.0";

	public static final String projectOriginURL = "https://github.com/kwolf99393/eaglercraft-base-client";

	// EPK Version Identifier

	public static final String EPKVersionIdentifier = null; // Set to null to disable EPK version check

	// Client brand identification system configuration

	public static final EaglercraftUUID clientBrandUUID = EagUtils.makeClientBrandUUID(projectForkName);

	public static final EaglercraftUUID legacyClientUUIDInSharedWorld = EagUtils
			.makeClientBrandUUIDLegacy(projectOriginName);

	// Miscellaneous variables:

	public static final String mainMenuStringA = "Minecraft 1.12.2";
	public static final String mainMenuStringB = "Shadow Client " + projectOriginVersion;
	public static final String mainMenuStringC = "";
	public static final String mainMenuStringD = "Resources Copyright Mojang AB";

	public static final String mainMenuStringE = "Shadow Client " + projectForkVersion;
	public static final String mainMenuStringF = "Made by " + projectForkVendor;

	public static final long demoWorldSeed = (long) "North Carolina".hashCode();

	public static final boolean mainMenuEnableGithubButton = false;

	public static final boolean forceDemoMode = false;

	public static final String localStorageNamespace = "_shadow_client_1.12";

}
