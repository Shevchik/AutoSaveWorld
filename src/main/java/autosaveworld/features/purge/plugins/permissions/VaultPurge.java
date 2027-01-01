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

package autosaveworld.features.purge.plugins.permissions;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.plugin.RegisteredServiceProvider;

import autosaveworld.features.purge.ActivePlayersList;
import autosaveworld.features.purge.DataPurge;
import autosaveworld.features.purge.taskqueue.Task;
import autosaveworld.features.purge.taskqueue.TaskExecutor;
import autosaveworld.utils.Reflect;
import autosaveworld.utils.ReflectionUtils;

public class VaultPurge extends DataPurge {

	public VaultPurge(ActivePlayersList activeplayerslist) {
		super("Permissions(Vault)", activeplayerslist);
	}

	@Override
	public void doPurge() {
		final Object permission = getProvider();
		if (permission == null) {
			return;
		}
		final String[] groups = Reflect.call(permission, "getGroups");
		boolean async = "LuckPerms".equals(Reflect.<String>call(permission, "getName"));
		try (TaskExecutor queue = new TaskExecutor(80)) {
			for (final OfflinePlayer player : activeplayerslist.getAllPlayers()) {
				if (!activeplayerslist.isActiveUUID(player.getUniqueId())) {
					Task task = new Task() {
						@Override
						public boolean doNotQueue() {
							return false;
						}
						@Override
						public void performTask() {
							for (String group : groups) {
								Reflect.call(permission, "playerRemoveGroup", null, player, group);
								for (World world : Bukkit.getWorlds()) {
									Reflect.call(permission, "playerRemoveGroup", world.getName(), player, group);
								}
							}
						}
					};
					if (async) {
						task.performTask();
					} else {
						queue.execute(task);
					}
					incDeleted();
				}
			}
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static Object getProvider() {
		try {
			Class permissionclass = Reflect.pluginClass("Vault", "net.milkbowl.vault.permission.Permission");
			RegisteredServiceProvider registration = Bukkit.getServicesManager().getRegistration(permissionclass);
			return registration != null ? registration.getProvider() : null;
		} catch (ClassNotFoundException e) {
			ReflectionUtils.throwException(e);
			return null;
		}
	}

}
