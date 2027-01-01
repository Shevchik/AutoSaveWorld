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

package autosaveworld.features.backup.utils;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import autosaveworld.features.backup.BackupUtils;
import autosaveworld.utils.FileUtils;

public class ZipUtils {

	public static int zipFolder(File srcDir, String name, File destFile, List<String> excludefolders) throws IOException {
		destFile.getParentFile().mkdirs();
		try (OutputStream fos = new FileOutputStream(destFile)) {
			return zipFolder(srcDir, name, fos, excludefolders);
		}
	}

	public static int zipFolder(File srcDir, String name, OutputStream outputStream, List<String> excludefolders) throws IOException {
		try (ZipOutputStream zipOutStream = new ZipOutputStream(new BufferedOutputStream(outputStream))) {
			return zipDir(excludefolders, zipOutStream, srcDir, srcDir, name + "/");
		}
	}

	private static int zipDir(List<String> excludefolders, ZipOutputStream zipOutStream, File srcDir, File currentDir, String prefix) throws IOException {
		int copied = 0;
		for (File child : FileUtils.safeListFiles(currentDir)) {
			if (BackupUtils.isSkipped(child) || BackupUtils.isExcluded(excludefolders, srcDir, child)) {
				continue;
			}
			if (child.isDirectory()) {
				copied += zipDir(excludefolders, zipOutStream, srcDir, child, prefix + child.getName() + "/");
			} else if (zipFile(zipOutStream, child, prefix + child.getName())) {
				copied++;
			}
		}
		return copied;
	}

	public static boolean zipFile(final ZipOutputStream zipOutStream, final File srcFile, final String entry) throws IOException {
		final boolean[] opened = new boolean[1];
		try {
			return FileCopy.copy(srcFile, new FileCopy.Target() {
				@Override
				public OutputStream open() throws IOException {
					ZipEntry zipEntry = new ZipEntry(entry);
					zipEntry.setTime(srcFile.lastModified());
					zipOutStream.putNextEntry(zipEntry);
					opened[0] = true;
					return zipOutStream;
				}
			});
		} finally {
			if (opened[0]) {
				zipOutStream.closeEntry();
			}
		}
	}

}
