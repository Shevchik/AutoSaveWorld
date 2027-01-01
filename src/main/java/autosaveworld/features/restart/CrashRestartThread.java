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

package autosaveworld.features.restart;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.lang.management.MonitorInfo;
import java.lang.management.ThreadInfo;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import autosaveworld.commands.subcommands.StopCommand;
import autosaveworld.core.AutoSaveWorld;
import autosaveworld.core.logging.MessageLogger;
import autosaveworld.utils.SchedulerUtils;
import autosaveworld.utils.Threads;
import autosaveworld.utils.Threads.SIntervalTaskThread;

public class CrashRestartThread extends SIntervalTaskThread {

	private static final long RECOVER_MILLIS = 10000;
	private static final long CLEAN_STOP_MILLIS = 60000;
	private static final long HALT_MILLIS = 120000;

	private final Thread bukkitMainThread;
	public CrashRestartThread(Thread mainthread) {
		super("CrashRestartThread");
		this.bukkitMainThread = mainthread;
	}

	protected volatile long syncticktime = 0;

	@Override
	protected void onStart() {
		int delay = AutoSaveWorld.getInstance().getMainConfig().restartOnCrashCheckerStartDelay;
		MessageLogger.debug("Delaying crashrestart checker start for " + delay + " seconds");
		for (int i = 0; (i < delay) && run; i++) {
			try {
				Thread.sleep(1000L);
			} catch (InterruptedException e) {
			}
		}
		if (!run) {
			return;
		}
		SchedulerUtils.scheduleSyncRepeatingTask(new Runnable() {
			@Override
			public void run() {
				syncticktime = System.currentTimeMillis();
			}
		}, 0, 20);
	}

	@Override
	public boolean isEnabled() {
		long diff = System.currentTimeMillis() - syncticktime;
		return
		(AutoSaveWorld.getInstance().getMainConfig().restartOncrashEnabled) &&
		(syncticktime != 0) &&
		(diff >= AutoSaveWorld.getInstance().getMainConfig().restartOnCrashTimeout * 1000L);
	}

	@Override
	public void doTask() {
		stopThread();

		Logger log = Bukkit.getLogger();
		log.log(Level.SEVERE, "Server has stopped responding");
		log.log(Level.SEVERE, "Dumping threads info");
		log.log(Level.SEVERE, "Main thread");
		ArrayList<ThreadInfo> threads = new ArrayList<ThreadInfo>(Arrays.asList(ManagementFactory.getThreadMXBean().dumpAllThreads(true, true)));
		ThreadInfo mainthread = extractMainThread(threads);
		if (mainthread != null) {
			dumpThread(mainthread, log);
		}
		log.log(Level.SEVERE, "Other threads");
		for (ThreadInfo thread : threads) {
			dumpThread(thread, log);
		}

		if (!AutoSaveWorld.getInstance().getMainConfig().restartJustStop) {
			RestartShutdownHook.register(new File(AutoSaveWorld.getInstance().getMainConfig().restartOnCrashScriptPath));
		}

		AutoSaveWorld.getInstance().getBackupThread().resumeWorldSaving();

		long lasttick = syncticktime;
		StopCommand.stop();

		if (Threads.canStopThreads()) {
			stopLegacy(log);
		} else {
			stopModern(log, lasttick);
		}
	}

	private void stopModern(Logger log, long lasttick) {
		log.log(Level.SEVERE, "Interrupting main thread");
		bukkitMainThread.interrupt();
		long start = System.currentTimeMillis();
		while (bukkitMainThread.isAlive() && (System.currentTimeMillis() - start < RECOVER_MILLIS)) {
			sleep();
		}
		boolean recovered = !bukkitMainThread.isAlive() || (syncticktime != lasttick) || Threads.isInStopCode(bukkitMainThread);
		if (recovered) {
			log.log(Level.SEVERE, "Main thread recovered, waiting for normal shutdown");
			while (bukkitMainThread.isAlive() && (System.currentTimeMillis() - start < CLEAN_STOP_MILLIS)) {
				sleep();
			}
		}
		log.log(Level.SEVERE, "Restarting server");
		startHaltTimer();
		System.exit(0);
	}

	private static void startHaltTimer() {
		Thread timer = new Thread("AutoSaveWorld HaltTimer") {
			@Override
			public void run() {
				long end = System.currentTimeMillis() + HALT_MILLIS;
				while (System.currentTimeMillis() < end) {
					CrashRestartThread.sleep();
				}
				Runtime.getRuntime().halt(1);
			}
		};
		timer.setDaemon(true);
		timer.start();
	}

	private static void sleep() {
		try {
			Thread.sleep(200);
		} catch (InterruptedException e) {
		}
	}

	private void stopLegacy(Logger log) {
		Threads.kill(bukkitMainThread);
		try {
			Class.forName("org.spigotmc.AsyncCatcher").getField("enabled").set(null, false);
		} catch (Throwable t) {
		}
		try {
			Class.forName("co.aikar.timings.MinecraftTimings").getMethod("stopServer").invoke(null);
		} catch (Throwable t) {
		}
		log.log(Level.SEVERE, "Disabling plugins");
		Plugin[] plugins = Bukkit.getPluginManager().getPlugins();
		for (int i = plugins.length - 1; i >= 0; i--) {
			try {
				log.log(Level.SEVERE, "Disabling plugin "+plugins[i].getName());
				Bukkit.getPluginManager().disablePlugin(plugins[i]);
			} catch (Throwable e) {
				log.log(Level.SEVERE, "Error while disabling plugin", e);
			}
		}
		log.log(Level.SEVERE, "Saving players");
		try {
			Bukkit.savePlayers();
		} catch (Throwable e) {
			log.log(Level.SEVERE, "Error while saving players", e);
		}
		log.log(Level.SEVERE, "Saving worlds");
		for (World w : Bukkit.getWorlds()) {
			if (w.isAutoSave()) {
				try {
					log.log(Level.SEVERE, "Saving world " + w.getName());
					w.save();
				} catch (Throwable e) {
					log.log(Level.SEVERE, "Error while saving world", e);
				}
			}
		}
		log.log(Level.SEVERE, "Restarting server");
		startHaltTimer();
		System.exit(0);
	}

	private ThreadInfo extractMainThread(List<ThreadInfo> data) {
		Iterator<ThreadInfo> it = data.iterator();
		while (it.hasNext()) {
			ThreadInfo info = it.next();
			if (info.getThreadId() == bukkitMainThread.getId()) {
				it.remove();
				return info;
			}
		}
		return null;
	}

	private void dumpThread(ThreadInfo thread, Logger log) {
		log.log(Level.SEVERE, "------------------------------");
		log.log(Level.SEVERE, "Current Thread: " + thread.getThreadName());
		log.log(Level.SEVERE, "\tPID: " + thread.getThreadId() + " | Suspended: " + thread.isSuspended() + " | Native: " + thread.isInNative() + " | State: " + thread.getThreadState());
		if (thread.getLockedMonitors().length != 0) {
			log.log(Level.SEVERE, "\tThread is waiting on monitor(s):");
			for (MonitorInfo monitor : thread.getLockedMonitors()) {
				log.log(Level.SEVERE, "\t\tLocked on:" + monitor.getLockedStackFrame());
			}
		}
		log.log(Level.SEVERE, "\tStack:");
		for (StackTraceElement stack : thread.getStackTrace()) {
			log.log(Level.SEVERE, "\t\t" + stack);
		}
		log.log(Level.SEVERE, "------------------------------");
	}

}
