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
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.bukkit.Bukkit;

import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.restart.RestartScript.PlatformNotSupportedException;

public class RestartShutdownHook extends Thread {

	public static void register(File restartscript) {
		RestartShutdownHook hook = new RestartShutdownHook(restartscript);
		try {
			Runtime.getRuntime().addShutdownHook(hook);
		} catch (IllegalStateException e) {
			hook.start();
			try {
				hook.join(5000);
			} catch (InterruptedException ex) {
			}
		}
	}

	private final File restartscript;
	public RestartShutdownHook(File restartscript) {
		super("AutoSaveWorld RestartShutdownHook");
		this.restartscript = restartscript;
	}

	public void restart() {
		RestartWaiter.await();
		try {
			new ProcessBuilder()
			.command(getRestartCommand())
			.inheritIO()
			.start();
		} catch (Throwable e) {
			MessageLogger.printOut("Restart failed");
			MessageLogger.printOutException(e);
		}
	}

	private List<String> getRestartCommand() throws IOException {
		try {
			return Collections.singletonList(RestartScript.createScript(
				restartScriptExists() ? Collections.singletonList(restartscript.getAbsolutePath()) : getJavaLaunchCommand()
			).getAbsolutePath());
		} catch (IOException | PlatformNotSupportedException e) {
			if (restartScriptExists()) {
				return Collections.singletonList(restartscript.getAbsolutePath());
			} else {
				throw new RuntimeException("Unable to create temporal restart script and server start script doesn't exist", e);
			}
		}
	}

	private List<String> getJavaLaunchCommand() {
		List<String> command = new ArrayList<String>();
		command.add(getJavaExecutable());
		command.addAll(ManagementFactory.getRuntimeMXBean().getInputArguments());
		String launched = System.getProperty("sun.java.command");
		if ((launched == null) || launched.trim().isEmpty()) {
			command.add("-jar");
			command.add(getBukkitJarName());
		} else {
			command.addAll(parseLaunched(launched.trim(), System.getProperty("java.class.path", "")));
		}
		return command;
	}

	static List<String> parseLaunched(String launched, String classpath) {
		List<String> command = new ArrayList<String>();
		String program = launched.split(" ")[0];
		int jarend = launched.toLowerCase().indexOf(".jar");
		if ((jarend != -1) && ((jarend + 4 == launched.length()) || (launched.charAt(jarend + 4) == ' '))) {
			program = launched.substring(0, jarend + 4);
			command.add("-jar");
		} else {
			command.add("-cp");
			command.add(classpath);
		}
		command.add(program);
		String args = launched.substring(program.length()).trim();
		if (!args.isEmpty()) {
			command.addAll(Arrays.asList(args.split(" +")));
		}
		return command;
	}

	private static String getJavaExecutable() {
		File bin = new File(System.getProperty("java.home"), "bin");
		for (String name : new String[] {"java", "java.exe"}) {
			File file = new File(bin, name);
			if (file.isFile()) {
				return file.getAbsolutePath();
			}
		}
		return "java";
	}

	private static String getBukkitJarName() {
		String jarfilename = Bukkit.class.getResource("").getFile();
		jarfilename = jarfilename.substring(0, jarfilename.indexOf(".jar"));
		return new File(jarfilename).getName() + ".jar";
	}

	private boolean restartScriptExists() {
		return restartscript != null && restartscript.exists() && restartscript.isFile();
	}

	@Override
	public void run() {
		restart();
	}

}
