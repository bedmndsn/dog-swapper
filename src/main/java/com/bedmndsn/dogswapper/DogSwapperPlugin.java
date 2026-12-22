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
 * Dog Swapper — swaps left-click to "Dig" on dog NPCs, and renames
 * dogs in the menu to Ze Frank nicknames, one new name every 10 game ticks (6 seconds), Humphrey Dumphrey-style.
 *
 * Rename behaviour (changed 2026-12-03, user request):
 *   Each dog runs its own 10-tick clock from when it is first seen.
 *   MenuEntryAdded only displays the current alias and never advances it.
 *
 * Plugin Hub review notes: this plugin performs no automation, sends
 * no input, makes no network requests, and has no third-party
 * dependencies. It only reorders / renames menu entries, which is
 * cosmetic.
 *
 * How the swap works (fixed 2026-11-21, after in-game test):
 *   Explicitly set Dig to NOT deprioritized, deprioritize Walk here
 *   when a dog is in the menu, and on MenuOpened move Dig to the
 *   left-click slot (last entry in the menu array).
 *
 * How the rename works:
 *   The rename happens in onPostMenuSort, after the menu is sorted,
 *   and with override off a dog with a custom name in Named Pets shows
 *   that custom name instead of the alias — read straight from Named
 *   Pets' config, because Named Pets only renames in onMenuOpened
 *   (right-click menu), never the hover menu (in test, 2026-12-03).
 *
 * Conflicts with other plugins (addressed 2026-12-01):
 *
 *   1. Menu Entry Swapper (built-in): it also reorders menu entries
 *      on MenuOpened, and its event order relative to ours is not
 *      guaranteed. If it has a custom swap for dogs / Dig, the two
 *      plugins will fight over the left-click slot. We do NOT try to
 *      disable it — Hub reviewers dislike plugins disabling other
 *      plugins, and silently doing so would surprise the user.
 *      Mitigation: Dog Swapper's swap is separately toggleable
 *      (config.swapLeftClick). If you use Menu Entry Swapper for
 *      dogs, turn Dog Swapper's swap off and keep only the rename,
 *      or remove any dog / Dig rule from Menu Entry Swapper.
 *      Documented in README.md, \"Conflicts\".
 *
 *   2. Pet Names / Named Pets (Plugin Hub, renames pets): the check
 *      reads the custom name straight from Named Pets' own config
 *      (group \"namedPets\", key \"name-<npc id>\") — not from the menu text.
 *
 *   3. Any other NPC-renaming plugin: same as (2) — NPC-definition
 *      lookup, not target text, is the source of truth for the breed.
 *
 * Generic dogs: Dog, Stray Dog, Guard Dog, Wild Dog, Puppy do NOT
 * have a Dig option at all (confirmed 2026-11-21, including puppies),
 * so they are deliberately NOT swapped or renamed. Earlier code
 * that swapped them was wrong.
 *
 * Target option is \"Dig\", confirmed 2026-11-20.
 * It is still configurable in the plugin settings if that changes.
 */
@Slf4j
@PluginDescriptor(
	name = "Dog Swapper",
	description = "Swaps left-click to Dig on dogs, with Ze Frank dog nicknames that change every few seconds",
	tags = {"dog", "pet", "menu", "swapper", "border collie", "ze frank"}
)
public class DogSwapperPlugin extends Plugin
{
	@Inject
	private Client client;

	@Inject
	private DogSwapperConfig config;

	@Inject
	private ConfigManager configManager;

	/**
	 * Breed -> display names.
	 * First entry is the real in-game name, used as the fallback.
	 * Keep this as the single source of truth: the swap logic keys off
	 * these names, so adding a breed here adds it everywhere.
	 *
	 * Nicknames are transcribed, verified by Whisper audio
	 * transcription of the reels (2026-11-21/22, not captions).
	 * All singular, no plurals.
	 */
	private static final Map<String, List<String>> ALIASES = new LinkedHashMap<>();

	static
	{
		// OSRS dog breeds — corrected 2026-11-20 from screenshot.
		// Labrador, Chihuahua, Border Collie, Shiba, Samoyed, Spaniel,
		// Bernese Mountain Dog, Corgi, Greyhound, Yorkie, Pug, Husky.
		// Dalmatian and Terrier are NOT in it, and neither is
		// German Shepherd — both are removed from the active map.

		// Border Collie — Ze Frank reel DanSQDQx796.
		// Single-c "Brocolloli" dropped (2026-11-21): same
		// name misspelled, correct spelling is Broccololli.
		ALIASES.put("Border Collie", Arrays.asList(
			"Border Collie",
			"Broccololli",
			"Borgen Cloggie",
			"Broccoli",
			"Brogandors"
		));

		// Corgi — Ze Frank's own reel (@zezeiamze, Oct 22 2025):
		// https://www.instagram.com/reel/DQHS4h0Dv9u/
		// "Stink" dropped altogether (2026-11-21): no
		// Corgindergen Stank / Corgendorgen Stink.
		// Dorgi spelled with no "e", to match Corgi (2026-11-21).
		// Crappidang: Whisper hears "Krapidons" — -dang vs -don is
		// ambiguous in the slurred audio; hearing stands.
		ALIASES.put("Corgi", Arrays.asList(
			"Corgi",
			"Corgendorgen",
			"Crappidang",
			"Dorgi",
			"Corgen"
		));

		// Greyhound — reel DOoz3sDjJdt (2025-09-15).
		// Dorg is a Greyhound name ("you can't run away from your
		// feelings, Dorg", 55.76s) — distinct from Corgi's Dorgi.
		// Grey Grounderdank: transcribed, 2026-11-21.
		ALIASES.put("Greyhound", Arrays.asList(
			"Greyhound",
			"Gaygrondenhonderdonk",
			"Noodlehorse",
			"Grey Grounderdank",
			"Dorg"
		));

		// Husky — reel DPZkyLhjXj2 (2025-10-04).
		// Huskar-dang is the opening name ("horse gangdangs").
		// Huskador is a second, later word in the same reel.
		ALIASES.put("Husky", Arrays.asList(
			"Husky",
			"Huskar-dang",
			"Huskador"
		));

		// Chihuahua — transcribed on TikTok, "Chi Chi Hua".
		ALIASES.put("Chihuahua", Arrays.asList(
			"Chihuahua",
			"Chi Chi Hua"
		));

		// Pug — transcribed on TikTok, "Perg".
		ALIASES.put("Pug", Arrays.asList(
			"Pug",
			"Perg"
		));

		// OSRS breeds with no Ze Frank nickname found yet (swap only).
		ALIASES.put("Labrador", Arrays.asList("Labrador"));
		ALIASES.put("Shiba", Arrays.asList("Shiba"));
		ALIASES.put("Samoyed", Arrays.asList("Samoyed"));
		ALIASES.put("Spaniel", Arrays.asList("Spaniel"));
		ALIASES.put("Bernese Mountain Dog", Arrays.asList("Bernese Mountain Dog"));
		ALIASES.put("Yorkie", Arrays.asList("Yorkie"));

		// German Shepherd — NOT an OSRS breed, kept only as a note.
		// Nicknames transcribed: Germangerdang, Sheparperdog.
		// Sheparperdog is the weakest audio match (Whisper hears
		// "chupapadans" at that spot) — to re-listen by ear.
		// No active key — matchBreed is exact-name only, and no
		// OSRS NPC is named German Shepherd. If one ever is, add:
		// ALIASES.put("German Shepherd", Arrays.asList(
		// 	"German Shepherd", "Germangerdang", "Sheparperdog"));
		// Dachshund — also not an OSRS breed. Nicknames:
		// Darchengedinges, Hundendarken.
	}

	// Per-NPC alias position: NPC index -> index into that breed's list.
	// Keyed by NPC, not by breed, so two Border Collies each run
	// their own 10-tick clock from when first seen.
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
				int next = aliasIndexByNpc.getOrDefault(npcIndex, 0) + 1;
				aliasIndexByNpc.put(npcIndex, next);
				e.setValue(tick + 10);
			}
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		NPC npc = event.getNpc();
		if (npc != null)
		{
			int npcIndex = npc.getIndex();
			aliasIndexByNpc.remove(npcIndex);
			nextAdvanceTickByNpc.remove(npcIndex);
		}
	}

	@Subscribe
	public void onMenuEntryAdded(MenuEntryAdded event)
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return;
		}

		MenuEntry entry = event.getMenuEntry();
		String breed = resolveBreed(entry);
		if (breed == null)
		{
			return;
		}

		// Main feature: make the target option the left-click.
		// Explicitly prioritize every dog entry, not just Dig.
		if (config.swapLeftClick())
		{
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

		// Find the Dig entry for a dog in this menu, if any.
		// Resolve by NPC, not by target text: the target may
		// already be an alias (ours) or a custom pet name.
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
			return; // no dog in this menu, leave it alone
		}

		// Walk here must not win left-click over Dig. Every dog
		// entry in this menu is explicitly prioritized, so its
		// target stays yellow.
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

		// Move the Dig entry to the left-click slot: the last
		// entry in the array is the left-click entry in RuneLite.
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

	/**
	 * Returns the breed key for a menu entry, or null if not a dog.
	 * Source of truth is the NPC definition name, looked up by the
	 * entry's identifier (NPC index). That survives other plugins
	 * renaming the menu target, and survives our own aliasing.
	 * Falls back to matching the (tag-stripped) target text.
	 */
	private String resolveBreed(MenuEntry entry)
	{
		try
		{
			NPC npc = npcForEntry(entry);
			if (npc != null)
			{
				net.runelite.api.NPCComposition comp = npc.getTransformedComposition();
				if (comp == null)
				{
					comp = npc.getComposition();
				}
				if (comp != null)
				{
					String defName = comp.getName();
					if (defName != null && ALIASES.containsKey(defName))
					{
						return defName;
					}
					// Definition name is a real breed we don't know,
					// or a generic dog with no Dig — not a match.
					if (defName != null)
					{
						return null;
					}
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

	/**
	 * Current alias for this dog. The alias advances every 10 game
	 * ticks (6 seconds) on this NPC's own clock in onGameTick;
	 * this method only displays it, never advances it. All entries
	 * for the same NPC in one menu share the current alias.
	 */
	private String currentAliasFor(MenuEntry entry, String breed)
	{
		List<String> aliases = ALIASES.get(breed);
		if (aliases == null || aliases.size() <= 1)
		{
			return null;
		}
		int npcIndex = entry.getIdentifier();
		int tick = client.getTickCount();
		if (!aliasIndexByNpc.containsKey(npcIndex))
		{
			aliasIndexByNpc.put(npcIndex, 1);
			nextAdvanceTickByNpc.put(npcIndex, tick + 10);
		}
		int index = aliasIndexByNpc.getOrDefault(npcIndex, 0);
		return aliases.get(index % aliases.size());
	}
}
