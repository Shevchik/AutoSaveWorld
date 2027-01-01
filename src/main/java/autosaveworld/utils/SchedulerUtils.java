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

package autosaveworld.utils;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.bukkit.Bukkit;

import autosaveworld.core.AutoSaveWorld;
import autosaveworld.core.logging.MessageLogger;

public class SchedulerUtils {

	public static void callSyncTaskAndWait(Runnable run) {
		scheduleSyncTaskAndWaitInternal(run, 0);
	}

	public static void callSyncTaskAndWait(Runnable run, int timeout) {
		scheduleSyncTaskAndWaitInternal(run, timeout);
	}

	private static void scheduleSyncTaskAndWaitInternal(final Runnable run, int timeout) {
		if (Bukkit.isPrimaryThread()) {
			run.run();
			return;
		}
		final CountDownLatch latch = new CountDownLatch(1);
		Bukkit.getScheduler().scheduleSyncDelayedTask(AutoSaveWorld.getInstance(), new Runnable() {
			@Override
			public void run() {
				try {
					run.run();
				} catch (Throwable t) {
					MessageLogger.exception("Exception while performing sync task", t);
				} finally {
					latch.countDown();
				}
			}
		});
		try {
			if (timeout == 0) {
				while (!latch.await(1, TimeUnit.SECONDS)) {
					if (!AutoSaveWorld.getInstance().isEnabled()) {
						throw new IllegalStateException("Plugin was disabled while waiting for a sync task");
					}
				}
			} else {
				latch.await(timeout, TimeUnit.SECONDS);
			}
		} catch (InterruptedException e) {
		}
	}

	public static void scheduleSyncTask(Runnable run) {
		Bukkit.getScheduler().scheduleSyncDelayedTask(AutoSaveWorld.getInstance(), run);
	}

	public static int scheduleSyncTask(Runnable run, long delay) {
		return Bukkit.getScheduler().scheduleSyncDelayedTask(AutoSaveWorld.getInstance(), run, delay);
	}

	public static void scheduleSyncRepeatingTask(Runnable run, int delay, int interval) {
		Bukkit.getScheduler().scheduleSyncRepeatingTask(AutoSaveWorld.getInstance(), run, delay, interval);
	}

}
