package com.bedmndsn.dogswapper;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup("dogswapper")
public interface DogSwapperConfig extends Config
{
	@ConfigItem(
		keyName = "swapLeftClick",
		name = "Swap left-click on dogs",
		description = "Makes the target option (below) the left-click action on pet dogs. Turn this off if you use Menu Entry Swapper for dogs instead — see README, Conflicts.",
		position = 0
	)
	default boolean swapLeftClick()
	{
		return true;
	}

	@ConfigItem(
		keyName = "targetOption",
		name = "Target option",
		description = "The exact in-game menu option to make left-click on pet dogs.",
		position = 1
	)
	default String targetOption()
	{
		return "Dig";
	}

	@ConfigItem(
		keyName = "renameDogs",
		name = "Ze Frank nicknames",
		description = "Renames pet dogs in the menu to Ze Frank nicknames, one new name every 6 seconds, Humphrey Dumphrey-style. Off by default — the left-click swap is the main feature, this is an easter egg.",
		position = 2
	)
	default boolean renameDogs()
	{
		return false;
	}

	@ConfigItem(
		keyName = "overridePetNames",
		name = "Override custom pet names",
		description = "When on, Dog Swapper's nickname replaces a custom pet name from Pet Names / Named Pets in the menu. When off, dogs with a custom pet name keep that name and are not renamed.",
		position = 3
	)
	default boolean overridePetNames()
	{
		return true;
	}
}
