/**
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU General Public License
 * as published by the Free Software Foundation; either version 3
 * of the License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 *
 */

package autosaveworld.features.pluginmanager;

import java.io.Closeable;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.command.Command;
import org.bukkit.command.CommandMap;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.permissions.Permission;
import org.bukkit.plugin.InvalidPluginException;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

import autosaveworld.utils.Reflect;
import autosaveworld.utils.ReflectionUtils;
import autosaveworld.utils.Threads;

public class InternalUtils {

	protected static boolean isPaperManager() {
		return getPaperInstanceManager() != null;
	}

	private static Object getPaperInstanceManager() {
		try {
			PluginManager pluginmanager = Bukkit.getPluginManager();
			Object papermanager = ReflectionUtils.getField(pluginmanager.getClass(), "paperPluginManager").get(pluginmanager);
			return ReflectionUtils.getField(papermanager.getClass(), "instanceManager").get(papermanager);
		} catch (RuntimeException | IllegalAccessException e) {
			return null;
		}
	}

	protected static CommandMap getCommandMap() throws IllegalAccessException {
		Server server = Bukkit.getServer();
		return (CommandMap) ReflectionUtils.getField(server.getClass(), "commandMap").get(server);
	}

	@SuppressWarnings("unchecked")
	protected static Map<String, Command> getKnownCommands() throws IllegalAccessException {
		CommandMap commandMap = getCommandMap();
		return (Map<String, Command>) ReflectionUtils.getField(commandMap.getClass(), "knownCommands").get(commandMap);
	}

	protected void unloadPlugin(Plugin plugin) throws Exception {
		PluginManager pluginmanager = Bukkit.getPluginManager();
		ClassLoader pluginClassLoader = plugin.getClass().getClassLoader();

		removeCommands(plugin, pluginClassLoader);
		pluginmanager.disablePlugin(plugin);

		for (Thread thread : Thread.getAllStackTraces().keySet()) {
			if (thread.getClass().getClassLoader() == pluginClassLoader) {
				thread.interrupt();
				thread.join(2000);
				Threads.tryStop(thread);
			}
		}

		removeFromManager(pluginmanager, plugin);
		Object instancemanager = getPaperInstanceManager();
		if (instancemanager != null) {
			removeFromManager(instancemanager, plugin);
			removeFromPaperStorage(instancemanager, plugin);
		}

		for (Permission permission : plugin.getDescription().getPermissions()) {
			pluginmanager.removePermission(permission);
		}

		if (pluginClassLoader instanceof Closeable) {
			((Closeable) pluginClassLoader).close();
		}
		syncCommands();
	}

	@SuppressWarnings("unchecked")
	private static void removeFromManager(Object manager, Plugin plugin) throws IllegalAccessException {
		((List<Plugin>) ReflectionUtils.getField(manager.getClass(), "plugins").get(manager)).remove(plugin);
		Iterator<Plugin> iterator = ((Map<String, Plugin>) ReflectionUtils.getField(manager.getClass(), "lookupNames").get(manager)).values().iterator();
		while (iterator.hasNext()) {
			if (iterator.next() == plugin) {
				iterator.remove();
			}
		}
	}

	private static void removeFromPaperStorage(Object instancemanager, Plugin plugin) {
		try {
			Object tree = ReflectionUtils.getField(instancemanager.getClass(), "dependencyTree").get(instancemanager);
			Reflect.call(tree, "remove", plugin.getDescription());
		} catch (Throwable t) {
		}
		try {
			ClassLoader loader = instancemanager.getClass().getClassLoader();
			Class<?> handlerclass = Class.forName("io.papermc.paper.plugin.entrypoint.LaunchEntryPointHandler", true, loader);
			Map<?, ?> storages = Reflect.call(handlerclass.getField("INSTANCE").get(null), "getStorage");
			for (Object storage : storages.values()) {
				Collection<?> providers = (Collection<?>) ReflectionUtils.getField(storage.getClass(), "providers").get(storage);
				Iterator<?> iterator = providers.iterator();
				while (iterator.hasNext()) {
					if (plugin.getName().equals(Reflect.<String>call(Reflect.call(iterator.next(), "getMeta"), "getName"))) {
						iterator.remove();
					}
				}
			}
		} catch (Throwable t) {
		}
	}

	private static void removeCommands(Plugin plugin, ClassLoader pluginClassLoader) throws IllegalAccessException {
		CommandMap commandMap = getCommandMap();
		Map<String, Command> known = getKnownCommands();
		for (Entry<String, Command> entry : new ArrayList<Entry<String, Command>>(known.entrySet())) {
			Command command = entry.getValue();
			String name = entry.getKey();
			if (getOwner(command) == plugin || command.getClass().getClassLoader() == pluginClassLoader) {
				known.remove(name);
				command.unregister(commandMap);
			}
		}
	}

	protected static Plugin getOwner(Command command) {
		return command instanceof PluginIdentifiableCommand ? ((PluginIdentifiableCommand) command).getPlugin() : null;
	}

	private static void syncCommands() {
		try {
			Server server = Bukkit.getServer();
			ReflectionUtils.getMethod(server.getClass(), "syncCommands", 0).invoke(server);
		} catch (RuntimeException | ReflectiveOperationException e) {
		}
	}

	protected void loadPlugin(File pluginfile) throws Exception {
		PluginManager pluginmanager = Bukkit.getPluginManager();
		Plugin plugin = pluginmanager.loadPlugin(pluginfile);
		if (plugin == null) {
			throw new InvalidPluginException("File is not a valid plugin");
		}
		if (!isPaperManager()) {
			plugin.onLoad();
		}
		pluginmanager.enablePlugin(plugin);
		syncCommands();
	}

}
