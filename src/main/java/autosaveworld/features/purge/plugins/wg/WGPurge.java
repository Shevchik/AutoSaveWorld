/**
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 3
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301, USA.
 *
 */

package autosaveworld.features.purge.plugins.wg;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.World;

import autosaveworld.config.AutoSaveWorldConfig;
import autosaveworld.core.AutoSaveWorld;
import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.purge.ActivePlayersList;
import autosaveworld.features.purge.DataPurge;
import autosaveworld.features.purge.taskqueue.Task;
import autosaveworld.features.purge.taskqueue.TaskExecutor;
import autosaveworld.utils.Reflect;
import autosaveworld.utils.ReflectionUtils;

public class WGPurge extends DataPurge {

	public WGPurge(ActivePlayersList activelist) {
		super("WorldGuard", activelist);
	}

	@Override
	public void doPurge() {
		AutoSaveWorldConfig config = AutoSaveWorld.getInstance().getMainConfig();
		try (TaskExecutor queue = new TaskExecutor(30)) {
			for (World world : Bukkit.getWorlds()) {
				MessageLogger.debug("Checking WG protections in world " + world.getName());
				Object manager = WGHook.getRegionManager(world);
				for (Object region : WGHook.getRegions(manager)) {
					MessageLogger.debug("Checking region " + WGHook.getId(region));
					if (!Reflect.<Boolean>call(region, "hasMembersOrOwners")) {
						continue;
					}
					Object owners = Reflect.call(region, "getOwners");
					Object members = Reflect.call(region, "getMembers");
					List<Object> inactive = new ArrayList<Object>();
					for (Object domain : new Object[] {owners, members}) {
						for (String name : Reflect.<Set<String>>call(domain, "getPlayers")) {
							if (!activeplayerslist.isActiveName(name)) {
								MessageLogger.debug(name + " is inactive");
								inactive.add(name);
							}
						}
						for (UUID uuid : Reflect.<Set<UUID>>call(domain, "getUniqueIds")) {
							if (!activeplayerslist.isActiveUUID(uuid)) {
								MessageLogger.debug(uuid + " is inactive");
								inactive.add(uuid);
							}
						}
					}
					int size = Reflect.<Integer>call(owners, "size") + Reflect.<Integer>call(members, "size");
					if (inactive.size() == size) {
						if (config.purgeWGRegenRg) {
							queue.execute(new RegionRegenTask(world, manager, region, config.purgeWGNoregenOverlap));
						}
						queue.execute(new RegionDeleteTask(manager, region));
						incDeleted();
					} else if (!inactive.isEmpty() && config.purgeWGRemoveUsers) {
						queue.execute(new DomainClearTask(region, inactive));
						incCleaned();
					}
				}
			}
		}
	}

	private static class RegionRegenTask implements Task {

		private final World world;
		private final Object manager;
		private final Object region;
		private final boolean noregenoverlap;
		public RegionRegenTask(World world, Object manager, Object region, boolean noregenoverlap) {
			this.world = world;
			this.manager = manager;
			this.region = region;
			this.noregenoverlap = noregenoverlap;
		}

		@Override
		public boolean doNotQueue() {
			return true;
		}

		@Override
		public void performTask() {
			if (noregenoverlap && (Reflect.<Integer>call(Reflect.call(manager, "getApplicableRegions", region), "size") > 1)) {
				return;
			}
			MessageLogger.debug("Regenerating region " + WGHook.getId(region));
			try {
				WEHook.regenerate(world, Reflect.call(region, "getMinimumPoint"), Reflect.call(region, "getMaximumPoint"));
			} catch (ClassNotFoundException e) {
				ReflectionUtils.throwException(e);
			}
		}

	}

	private static class RegionDeleteTask implements Task {

		private final Object manager;
		private final Object region;
		public RegionDeleteTask(Object manager, Object region) {
			this.manager = manager;
			this.region = region;
		}

		@Override
		public boolean doNotQueue() {
			return false;
		}

		@Override
		public void performTask() {
			MessageLogger.debug("Deleting region " + WGHook.getId(region));
			Reflect.call(manager, "removeRegion", WGHook.getId(region));
		}

	}

	private static class DomainClearTask implements Task {

		private final Object region;
		private final List<Object> players;
		public DomainClearTask(Object region, List<Object> players) {
			this.region = region;
			this.players = players;
		}

		@Override
		public boolean doNotQueue() {
			return false;
		}

		@Override
		public void performTask() {
			MessageLogger.debug("Cleaning domain for region " + WGHook.getId(region));
			Object owners = Reflect.call(region, "getOwners");
			Object members = Reflect.call(region, "getMembers");
			for (Object player : players) {
				Reflect.call(owners, "removePlayer", player);
				Reflect.call(members, "removePlayer", player);
			}
			Reflect.call(region, "setOwners", owners);
			Reflect.call(region, "setMembers", members);
		}

	}

}
