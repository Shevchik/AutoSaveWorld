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

package autosaveworld.features.save;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;

import autosaveworld.core.AutoSaveWorld;
import autosaveworld.core.logging.MessageLogger;
import autosaveworld.utils.BukkitUtils;
import autosaveworld.utils.CollectionsUtils;
import autosaveworld.utils.Reflect;
import autosaveworld.utils.ReflectionUtils;
import autosaveworld.utils.SchedulerUtils;
import autosaveworld.utils.Threads.IntervalTaskThread;

public class AutoSaveThread extends IntervalTaskThread {

	private static final List<String> PROGRESS_TYPES = Arrays.asList("IProgressUpdate", "ProgressListener");

	public AutoSaveThread() {
		super("AutoSaveThread");
	}

	@Override
	public void onStart() {
		if (!isEnabled()) {
			return;
		}
		try {
			Server server = Bukkit.getServer();
			Object minecraftserver = ReflectionUtils.getField(server.getClass(), "console").get(server);
			ReflectionUtils.getField(minecraftserver.getClass(), "autosavePeriod").set(minecraftserver, 0);
		} catch (Throwable t) {
		}
	}

	@Override
	public boolean isEnabled() {
		return AutoSaveWorld.getInstance().getMainConfig().saveEnabled;
	}

	@Override
	public int getInterval() {
		return AutoSaveWorld.getInstance().getMainConfig().saveInterval;
	}

	@Override
	public void doTask() {
		if (AutoSaveWorld.getInstance().getBackupThread().isBackupInProcess()) {
			MessageLogger.debug("Backup is running, skipping autosave");
			return;
		}

		performSave();
	}

	public void performSaveNow() {
		broadcastPre();

		MessageLogger.debug("Saving players");
		Bukkit.savePlayers();
		MessageLogger.debug("Saved Players");
		MessageLogger.debug("Saving worlds");
		for (World w : Bukkit.getWorlds()) {
			saveWorld(w, false);
		}
		MessageLogger.debug("Saved Worlds");

		broadcastPost();
	}

	public void performSave() {
		performSave(false);
	}

	public void performSave(final boolean flush) {
		broadcastPre();

		MessageLogger.debug("Saving players");
		for (final Collection<Player> playersPart : CollectionsUtils.split(BukkitUtils.getOnlinePlayers(), 6)) {
			SchedulerUtils.callSyncTaskAndWait(new Runnable() {
				@Override
				public void run() {
					for (Player player : playersPart) {
						player.saveData();
					}
				}
			});
		}
		MessageLogger.debug("Saved Players");

		MessageLogger.debug("Saving worlds");
		for (final World world : Bukkit.getWorlds()) {
			SchedulerUtils.callSyncTaskAndWait(new Runnable() {
				@Override
				public void run() {
					saveWorld(world, flush);
				}
			});
		}
		MessageLogger.debug("Saved Worlds");

		broadcastPost();
	}

	private void broadcastPre() {
		MessageLogger.broadcast(AutoSaveWorld.getInstance().getMessageConfig().messageSaveBroadcastPre, AutoSaveWorld.getInstance().getMainConfig().saveBroadcast);
	}

	private void broadcastPost() {
		MessageLogger.broadcast(AutoSaveWorld.getInstance().getMessageConfig().messageSaveBroadcastPost, AutoSaveWorld.getInstance().getMainConfig().saveBroadcast);
	}

	private void saveWorld(World world, boolean flush) {
		if (!world.isAutoSave()) {
			return;
		}

		if (!flush || !saveWorldFlush(world)) {
			world.save();
		}
	}

	private boolean saveWorldFlush(World world) {
		try {
			if (Reflect.hasMethod(World.class, "save", boolean.class)) {
				Reflect.call(world, "save", true);
				return true;
			}
			Object worldserver = getNMSWorld(world);
			for (Method method : worldserver.getClass().getMethods()) {
				Class<?>[] types = method.getParameterTypes();
				if (
					(types.length == 3) && (method.getReturnType() == void.class) &&
					PROGRESS_TYPES.contains(types[0].getSimpleName()) &&
					(types[1] == boolean.class) && (types[2] == boolean.class)
				) {
					method.invoke(worldserver, null, true, false);
					return true;
				}
			}
		} catch (Throwable t) {
			MessageLogger.exception("Could not flush world " + world.getName() + ", saving world using normal methods", t);
		}
		return false;
	}

	private Object getNMSWorld(World world) throws IllegalAccessException, IllegalArgumentException, InvocationTargetException {
		return ReflectionUtils.getMethod(world.getClass(), "getHandle", 0).invoke(world);
	}

}
