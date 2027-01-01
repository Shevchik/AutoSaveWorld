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

package autosaveworld.features.purge.plugins.lwc;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.block.Block;

import autosaveworld.core.AutoSaveWorld;
import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.purge.ActivePlayersList;
import autosaveworld.features.purge.DataPurge;
import autosaveworld.features.purge.taskqueue.Task;
import autosaveworld.features.purge.taskqueue.TaskExecutor;
import autosaveworld.utils.Reflect;
import autosaveworld.utils.ReflectionUtils;

public class LWCPurge extends DataPurge {

	public LWCPurge(ActivePlayersList activeplayerslist) {
		super("LWC", activeplayerslist);
	}

	@Override
	public void doPurge() {
		final Object database;
		try {
			database = Reflect.call(Reflect.callStatic(Reflect.pluginClass("LWC", "com.griefcraft.lwc.LWC"), "getInstance"), "getPhysicalDatabase");
		} catch (ClassNotFoundException e) {
			ReflectionUtils.throwException(e);
			return;
		}
		final boolean deleteBlocks = AutoSaveWorld.getInstance().getMainConfig().purgeLWCDelProtectedBlocks;
		try (TaskExecutor queue = new TaskExecutor(30)) {
			for (final Object protection : Reflect.<List<Object>>call(database, "loadProtections")) {
				List<Object> permissions = Reflect.call(protection, "getPermissions");
				final List<Object> inactive = new ArrayList<Object>();
				for (Object permission : permissions) {
					if (isPlayer(permission) && isInactive(Reflect.<String>call(permission, "getName"))) {
						inactive.add(permission);
					}
				}
				String owner = Reflect.call(protection, "getOwner");
				if (isInactive(owner) && (inactive.size() == permissions.size())) {
					MessageLogger.debug("Protection owner " + owner + " is inactive");
					queue.execute(new QueuedTask() {
						@Override
						public void performTask() {
							Block block = deleteBlocks ? Reflect.<Block>call(protection, "getBlock") : null;
							if (block != null) {
								block.setType(Material.AIR);
							}
							Reflect.call(database, "removeProtection", Reflect.<Object>call(protection, "getId"));
						}
					});
					incDeleted();
				} else if (!inactive.isEmpty()) {
					queue.execute(new QueuedTask() {
						@Override
						public void performTask() {
							for (Object permission : inactive) {
								Reflect.call(protection, "removePermissions", Reflect.<Object>call(permission, "getName"), Reflect.<Object>call(permission, "getType"));
							}
							Reflect.call(protection, "save");
						}
					});
					incCleaned();
				}
			}
		}
	}

	private boolean isInactive(String player) {
		return !activeplayerslist.isActiveName(player) && !activeplayerslist.isActiveUUID(player);
	}

	private static boolean isPlayer(Object permission) {
		return ((Enum<?>) Reflect.<Object>call(permission, "getType")).name().equals("PLAYER");
	}

	private static abstract class QueuedTask implements Task {
		@Override
		public boolean doNotQueue() {
			return false;
		}
	}

}
