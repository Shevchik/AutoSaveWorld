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
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;

import autosaveworld.utils.StringUtils;

public class RestartScript {

	public static File createScript(List<String> command) throws IOException {
		if (isUnix()) {
			return createUnixRestartScrpt(command);
		} else if (isWindows()) {
			return createWindowsRestartScript(command);
		} else {
			throw new PlatformNotSupportedException();
		}
	}

	private static File createUnixRestartScrpt(List<String> command) throws IOException {
		File file = new File("aswrestartscript.sh");
		try (PrintStream stream = new PrintStream(new FileOutputStream(file), false, "UTF-8")) {
			stream.print("#!/bin/sh\n");
			stream.print("trap : HUP\n");
			stream.print("while kill -0 " + getPID() + " 2>/dev/null; do\n");
			stream.print("sleep 1\n");
			stream.print("done\n");
			stream.print("rm " + quoteUnix(file.getAbsolutePath()) + "\n");
			List<String> quoted = new ArrayList<String>();
			for (String part : command) {
				quoted.add(quoteUnix(part));
			}
			stream.print("exec " + StringUtils.join(quoted, " ") + "\n");
		}
		file.setExecutable(true);
		return file;
	}

	private static File createWindowsRestartScript(List<String> command) throws IOException {
		File file = new File("aswrestartscript.bat");
		try (PrintStream stream = new PrintStream(new FileOutputStream(file))) {
			stream.print(":loop\r\n");
			stream.print("tasklist | find \" " + getPID() + " \" >nul\r\n");
			stream.print("if not errorlevel 1 (\r\n");
			stream.print("timeout /t 1 >nul\r\n");
			stream.print("goto :loop\r\n");
			stream.print(")\r\n");
			List<String> quoted = new ArrayList<String>();
			for (String part : command) {
				quoted.add(quoteWindows(part));
			}
			stream.print("del " + quoteWindows(file.getAbsolutePath()) + " & " + StringUtils.join(quoted, " ") + "\r\n");
		}
		file.setExecutable(true);
		return file;
	}

	static String quoteUnix(String string) {
		return "'" + string.replace("'", "'\\''") + "'";
	}

	static String quoteWindows(String string) {
		return "\"" + string.replace("%", "%%").replace("\"", "\\\"") + "\"";
	}

	private static boolean isUnix() {
		return File.separatorChar == '/';
	}

	private static boolean isWindows() {
		return File.separatorChar == '\\';
	}

	private static String getPID() {
		return ManagementFactory.getRuntimeMXBean().getName().split("[@]")[0];
	}

	protected static class PlatformNotSupportedException extends RuntimeException {
		private static final long serialVersionUID = 1L;
	}

}
