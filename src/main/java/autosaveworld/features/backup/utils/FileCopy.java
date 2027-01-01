package autosaveworld.features.backup.utils;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import autosaveworld.core.logging.MessageLogger;
import autosaveworld.features.backup.InputStreamFactory;

public class FileCopy {

	public static interface Target {
		public OutputStream open() throws IOException;
	}

	public static boolean copy(File file, Target target) throws IOException {
		InputStream in;
		byte[] buffer = new byte[65536];
		int read;
		try {
			in = InputStreamFactory.getFileInputStream(file);
		} catch (IOException e) {
			warn(file, e);
			return false;
		}
		try {
			try {
				read = in.read(buffer);
			} catch (IOException e) {
				warn(file, e);
				return false;
			}
			OutputStream out = target.open();
			while (read != -1) {
				out.write(buffer, 0, read);
				try {
					read = in.read(buffer);
				} catch (IOException e) {
					warn(file, e);
					return false;
				}
			}
			return true;
		} finally {
			try {
				in.close();
			} catch (IOException e) {
			}
		}
	}

	private static void warn(File file, IOException e) {
		MessageLogger.warn("Failed to backup file: " + file + ", reason: " + e.getMessage());
	}

}
