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

package autosaveworld.core;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Enumeration;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import autosaveworld.commands.CommandsHandler;
import autosaveworld.commands.NoTabCompleteCommandsHandler;
import autosaveworld.commands.subcommands.StopCommand;
import autosaveworld.config.AutoSaveWorldConfig;
import autosaveworld.config.AutoSaveWorldConfigMSG;
import autosaveworld.config.loader.ConfigLoader;
import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.backup.AutoBackupThread;
import autosaveworld.features.consolecommand.AutoConsoleCommandThread;
import autosaveworld.features.luckperms.LuckPermsRestore;
import autosaveworld.features.networkwatcher.NetworkWatcher;
import autosaveworld.features.purge.AutoPurgeThread;
import autosaveworld.features.restart.AutoRestartThread;
import autosaveworld.features.restart.CrashRestartThread;
import autosaveworld.features.restart.RestartShutdownHook;
import autosaveworld.features.save.AutoSaveThread;
import autosaveworld.utils.ServerVersion;
import autosaveworld.utils.Threads.SIntervalTaskThread;

public class AutoSaveWorld extends JavaPlugin {

	private static AutoSaveWorld instance;

	public static AutoSaveWorld getInstance() {
		if (instance == null) {
			throw new IllegalStateException("Instance access before init");
		}
		return instance;
	}

	public AutoSaveWorld() {
		if (!Bukkit.isPrimaryThread()) {
			throw new IllegalStateException("Init not fom main thread");
		}
		if (instance != null) {
			MessageLogger.warn("Instance wasn't null when enabling, this is not a good sign");
		}
		instance = this;

		config = new AutoSaveWorldConfig();
		configmsg = new AutoSaveWorldConfigMSG();
		saveThread = new AutoSaveThread();
		backupThread = new AutoBackupThread();
		purgeThread = new AutoPurgeThread();
		autorestartThread = new AutoRestartThread();
		crashrestartThread = new CrashRestartThread(Thread.currentThread());
		consolecommandThread = new AutoConsoleCommandThread();
		watcher = new NetworkWatcher();
	}

	private boolean started;

	private final AutoSaveWorldConfig config;
	private final AutoSaveWorldConfigMSG configmsg;

	private final AutoSaveThread saveThread;
	private final AutoBackupThread backupThread;
	private final AutoPurgeThread purgeThread;
	private final AutoRestartThread autorestartThread;
	private final CrashRestartThread crashrestartThread;
	private final AutoConsoleCommandThread consolecommandThread;
	private final NetworkWatcher watcher;

	public AutoSaveWorldConfig getMainConfig() {
		return config;
	}

	public AutoSaveWorldConfigMSG getMessageConfig() {
		return configmsg;
	}

	public AutoSaveThread getSaveThread() {
		return saveThread;
	}

	public AutoBackupThread getBackupThread() {
		return backupThread;
	}

	public AutoPurgeThread getPurgeThread() {
		return purgeThread;
	}

	public AutoRestartThread getRestartThread() {
		return autorestartThread;
	}

	@Override
	public void onEnable() {
		if (!ServerVersion.isSupported()) {
			getLogger().severe("This version needs Minecraft 1.13 or newer, use the original for older servers: https://github.com/Shevchik/AutoSaveWorld");
			getServer().getPluginManager().disablePlugin(this);
			return;
		}
		started = true;
		ConfigLoader.loadAndSave(config);
		ConfigLoader.loadAndSave(configmsg);
		preloadClasses();
		try {
			CommandsHandler commandshandler = new CommandsHandler();
			commandshandler.initSubCommandHandlers();
			for (String commandName : getDescription().getCommands().keySet()) {
				getCommand(commandName).setExecutor(commandshandler);
			}
		} catch (Throwable t) {
			NoTabCompleteCommandsHandler commandshandler = new NoTabCompleteCommandsHandler();
			commandshandler.initSubCommandHandlers();
			for (String commandName : getDescription().getCommands().keySet()) {
				getCommand(commandName).setExecutor(commandshandler);
			}
		}
		saveThread.start();
		backupThread.start();
		purgeThread.start();
		autorestartThread.start();
		crashrestartThread.start();
		consolecommandThread.start();
		watcher.register();
		LuckPermsRestore.runPending();
	}

	private static final String[] PRELOAD = {"autosaveworld/core/", "autosaveworld/utils/", "autosaveworld/features/restart/", "autosaveworld/features/worldregen/"};

	private static void preloadClasses() {
		try (JarFile jar = new JarFile(new File(AutoSaveWorld.class.getProtectionDomain().getCodeSource().getLocation().toURI()))) {
			Enumeration<JarEntry> entries = jar.entries();
			while (entries.hasMoreElements()) {
				String name = entries.nextElement().getName();
				for (String prefix : PRELOAD) {
					if (name.startsWith(prefix) && name.endsWith(".class")) {
						Class.forName(name.substring(0, name.length() - 6).replace('/', '.'), true, AutoSaveWorld.class.getClassLoader());
					}
				}
			}
		} catch (IOException | URISyntaxException | ClassNotFoundException | LinkageError e) {
			MessageLogger.exception("Unable to preload classes", e);
		}
	}

	@Override
	public void onDisable() {
		if (!started) {
			return;
		}
		if (config.restartOnCrashOnNonAswStop && !StopCommand.isStoppedByAsw()) {
			MessageLogger.debug("Restarting due to server stopped not by asw command");
			RestartShutdownHook.register(new File(config.restartOnCrashScriptPath));
		}
		backupThread.resumeWorldSaving();
		if (config.saveOnASWDisable) {
			MessageLogger.debug("Saving");
			saveThread.performSaveNow();
		}
		stopThread(saveThread);
		stopThread(backupThread);
		stopThread(purgeThread);
		stopThread(autorestartThread);
		stopThread(crashrestartThread);
		stopThread(consolecommandThread);
		watcher.unregister();
	}

	private static void stopThread(SIntervalTaskThread tt) {
		tt.stopThread();
		try {
			tt.join(2000);
		} catch (InterruptedException e) {
		}
	}

}
