package com.bedmndsn.dogswapper;

import com.google.inject.Provides;
import java.awt.Color;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.NPCComposition;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.MenuEntryAdded;
import net.runelite.api.events.MenuOpened;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.PostMenuSort;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.Text;

/**
 * Makes Dig the left-click action on pet dogs, and optionally renames
 * pet dogs in the menu to Ze Frank nicknames, one new name every
 * 10 game ticks (6 seconds) on each dog's own clock.
 *
 * Menu entries only: no automation, no input, no network requests.
 *
 * Generic dogs (Dog, Stray Dog, Guard Dog, Wild Dog, Puppy) have
 * no Dig option, so they are not swapped or renamed.
 */
@Slf4j
@PluginDescriptor(
	name = "Dog Swapper",
	description = "Swaps left-click to Dig on pet dogs, with Ze Frank dog nicknames that change every few seconds",
	tags = {"dog", "pet", "menu", "swapper", "border collie", "ze frank"}
)
public class DogSwapperPlugin extends Plugin
{
	private static final int TICKS_PER_ALIAS = 10;

	@Inject
	private Client client;

	@Inject
	private DogSwapperConfig config;

	@Inject
	private ConfigManager configManager;

	// Breed -> display names. The first entry is the real in-game
	// name; breeds with only that entry are swap-only.
	// Nicknames were heard directly from Ze Frank's audio and
	// verified by transcription of the reels, not by captions.
	// All singular.
	private static final Map<String, List<String>> ALIASES = new LinkedHashMap<>();

	static
	{
		ALIASES.put("Border Collie", Arrays.asList(
			"Border Collie", "Broccololli", "Borgen Cloggie", "Broccoli", "Brogandors"));
		ALIASES.put("Corgi", Arrays.asList(
			"Corgi", "Corgendorgen", "Crappidang", "Dorgi", "Corgen"));
		ALIASES.put("Greyhound", Arrays.asList(
			"Greyhound", "Gaygrondenhonderdonk", "Noodlehorse", "Grey Grounderdank", "Dorg"));
		ALIASES.put("Husky", Arrays.asList(
			"Husky", "Huskar-dang", "Huskador"));
		ALIASES.put("Chihuahua", Arrays.asList(
			"Chihuahua", "Chi Chi Hua"));
		ALIASES.put("Pug", Arrays.asList(
			"Pug", "Perg"));

		// Swap-only: no nickname found yet.
		ALIASES.put("Labrador", Arrays.asList("Labrador"));
		ALIASES.put("Shiba", Arrays.asList("Shiba"));
		ALIASES.put("Samoyed", Arrays.asList("Samoyed"));
		ALIASES.put("Spaniel", Arrays.asList("Spaniel"));
		ALIASES.put("Bernese Mountain Dog", Arrays.asList("Bernese Mountain Dog"));
		ALIASES.put("Yorkie", Arrays.asList("Yorkie"));
	}

	// Per-NPC alias state, keyed by NPC index so two dogs of the
	// same breed each run their own clock.
	private final Map<Integer, Integer> aliasIndexByNpc = new HashMap<>();
	private final Map<Integer, Integer> nextAdvanceTickByNpc = new HashMap<>();

	@Provides
	DogSwapperConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(DogSwapperConfig.class);
	}

	@Override
	protected void startUp()
	{
		aliasIndexByNpc.clear();
		nextAdvanceTickByNpc.clear();
	}

	@Override
	protected void shutDown()
	{
		aliasIndexByNpc.clear();
		nextAdvanceTickByNpc.clear();
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		int tick = client.getTickCount();
		for (Map.Entry<Integer, Integer> e : nextAdvanceTickByNpc.entrySet())
		{
			if (tick >= e.getValue())
			{
				int npcIndex = e.getKey();
				aliasIndexByNpc.put(npcIndex, aliasIndexByNpc.getOrDefault(npcIndex, 0) + 1);
				e.setValue(tick + TICKS_PER_ALIAS);
			}
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		NPC npc = event.getNpc();
		if (npc != null)
		{
			aliasIndexByNpc.remove(npc.getIndex());
			nextAdvanceTickByNpc.remove(npc.getIndex());
		}
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		if (!config.swapLeftClick() || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		MenuEntry entry = event.getMenuEntry();
		if (resolveBreed(entry) != null)
		{
			// Prioritize every dog entry so its target stays yellow.
			entry.setDeprioritized(false);
		}
	}

	@Subscribe
	public void onPostMenuSort(PostMenuSort event)
	{
		if (!config.renameDogs() || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		MenuEntry[] entries = client.getMenuEntries();
		if (entries == null)
		{
			return;
		}

		for (MenuEntry entry : entries)
		{
			String breed = resolveBreed(entry);
			if (breed == null)
			{
				continue;
			}

			String target = Text.removeTags(entry.getTarget());
			String customName = namedPetsName(npcForEntry(entry));
			if (!config.overridePetNames() && customName != null)
			{
				if (!customName.equals(target))
				{
					entry.setTarget(ColorUtil.prependColorTag(customName, Color.YELLOW));
				}
				continue;
			}

			String alias = currentAliasFor(entry, breed);
			if (alias != null && !alias.equals(target))
			{
				entry.setTarget(ColorUtil.prependColorTag(alias, Color.YELLOW));
			}
		}
	}

	@Subscribe
	public void onMenuOpened(MenuOpened event)
	{
		if (!config.swapLeftClick() || client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		MenuEntry[] entries = client.getMenuEntries();
		if (entries == null || entries.length == 0)
		{
			return;
		}

		// Resolve by NPC, not target text: the target may already
		// be an alias or a custom pet name.
		int digIndex = -1;
		for (int i = 0; i < entries.length; i++)
		{
			String option = entries[i].getOption();
			if (option != null && option.equalsIgnoreCase(config.targetOption())
				&& resolveBreed(entries[i]) != null)
			{
				digIndex = i;
				break;
			}
		}
		if (digIndex < 0)
		{
			return;
		}

		for (MenuEntry entry : entries)
		{
			if ("Walk here".equalsIgnoreCase(entry.getOption()))
			{
				entry.setDeprioritized(true);
			}
			else if (resolveBreed(entry) != null)
			{
				entry.setDeprioritized(false);
			}
		}

		// The last entry in the array is the left-click entry.
		if (digIndex != entries.length - 1)
		{
			MenuEntry dig = entries[digIndex];
			System.arraycopy(entries, digIndex + 1, entries, digIndex, entries.length - digIndex - 1);
			entries[entries.length - 1] = dig;
			client.setMenuEntries(entries);
		}
	}

	private NPC npcForEntry(MenuEntry entry)
	{
		try
		{
			NPC npc = entry.getNpc();
			if (npc != null)
			{
				return npc;
			}
			int npcIndex = entry.getIdentifier();
			if (npcIndex >= 0 && client.getTopLevelWorldView() != null
				&& client.getTopLevelWorldView().npcs() != null)
			{
				return client.getTopLevelWorldView().npcs().byIndex(npcIndex);
			}
		}
		catch (Exception e)
		{
			log.debug("DogSwapper: NPC lookup failed", e);
		}
		return null;
	}

	// Named Pets only renames in the right-click menu, never the
	// hover menu, so read its custom name from its own config.
	private String namedPetsName(NPC npc)
	{
		if (npc == null)
		{
			return null;
		}
		try
		{
			String name = configManager.getRSProfileConfiguration("namedPets", "name-" + npc.getId());
			return (name == null || name.isEmpty()) ? null : name;
		}
		catch (Exception e)
		{
			log.debug("DogSwapper: Named Pets config read failed", e);
			return null;
		}
	}

	// Breed from the NPC definition, so other plugins renaming the
	// menu target cannot break the match. Falls back to target text.
	private String resolveBreed(MenuEntry entry)
	{
		try
		{
			NPC npc = npcForEntry(entry);
			if (npc != null)
			{
				NPCComposition comp = npc.getTransformedComposition();
				if (comp == null)
				{
					comp = npc.getComposition();
				}
				if (comp != null && comp.getName() != null)
				{
					return ALIASES.containsKey(comp.getName()) ? comp.getName() : null;
				}
			}
		}
		catch (Exception e)
		{
			log.debug("DogSwapper: NPC lookup failed, falling back to target text", e);
		}

		String target = Text.removeTags(entry.getTarget());
		if (target == null)
		{
			return null;
		}
		for (String breed : ALIASES.keySet())
		{
			if (target.equalsIgnoreCase(breed))
			{
				return breed;
			}
		}
		return null;
	}

	// Display only: onGameTick advances the alias.
	private String currentAliasFor(MenuEntry entry, String breed)
	{
		List<String> aliases = ALIASES.get(breed);
		if (aliases == null || aliases.size() <= 1)
		{
			return null;
		}
		int npcIndex = entry.getIdentifier();
		if (!aliasIndexByNpc.containsKey(npcIndex))
		{
			aliasIndexByNpc.put(npcIndex, 1);
			nextAdvanceTickByNpc.put(npcIndex, client.getTickCount() + TICKS_PER_ALIAS);
		}
		int index = aliasIndexByNpc.getOrDefault(npcIndex, 0);
		return aliases.get(index % aliases.size());
	}
}
