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

package autosaveworld.features.worldregen.storage;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map.Entry;

public class AnvilRegion {

	private static final int SECTOR_SIZE = 4096;
	private static final int LENGTH_SIZE = 4;

	private final File regionfolder;
	private final int columnX;
	private final int columnZ;

	private final int[] timestamps = new int[1024];
	private final HashMap<Coord, byte[]> chunks = new HashMap<Coord, byte[]>();

	public AnvilRegion(File regionfolder, String filename) {
		this.regionfolder = regionfolder;
		String[] split = filename.split("[.]");
		if ((split.length != 4) || !split[0].equals("r") || !split[3].equals("mca")) {
			throw new IllegalArgumentException("Not a region file");
		}
		this.columnX = Integer.parseInt(split[1]);
		this.columnZ = Integer.parseInt(split[2]);
	}

	public static boolean isRegionFile(String filename) {
		return filename.matches("r\\.-?\\d+\\.-?\\d+\\.mca");
	}

	public int getX() {
		return columnX;
	}

	public int getZ() {
		return columnZ;
	}

	public List<Coord> getChunks() {
		return new ArrayList<Coord>(chunks.keySet());
	}

	public void removeChunk(Coord chunkcoord) {
		chunks.remove(chunkcoord);
		timestamps[index(chunkcoord)] = 0;
		getExternalFile(chunkcoord).delete();
	}

	private static int index(Coord coord) {
		return coord.getX() + coord.getZ() * 32;
	}

	private File getFile() {
		return new File(regionfolder, "r." + columnX + "." + columnZ + ".mca");
	}

	private File getExternalFile(Coord coord) {
		return new File(regionfolder, "c." + (columnX * 32 + coord.getX()) + "." + (columnZ * 32 + coord.getZ()) + ".mcc");
	}

	public void loadFromDisk() throws IOException {
		File regionfile = getFile();
		if (!regionfile.exists()) {
			return;
		}
		try (RandomAccessFile raf = new RandomAccessFile(regionfile, "r")) {
			if (raf.length() < SECTOR_SIZE * 2) {
				return;
			}
			int[] locations = new int[1024];
			for (int i = 0; i < locations.length; i++) {
				locations[i] = raf.readInt();
			}
			for (int i = 0; i < timestamps.length; i++) {
				timestamps[i] = raf.readInt();
			}
			for (int z = 0; z < 32; z++) {
				for (int x = 0; x < 32; x++) {
					int location = locations[x + z * 32];
					if (location == 0) {
						continue;
					}
					long position = (long) (location >>> 8) * SECTOR_SIZE;
					if (position + LENGTH_SIZE > raf.length()) {
						continue;
					}
					raf.seek(position);
					int length = raf.readInt();
					if ((length <= 0) || (position + LENGTH_SIZE + length > raf.length())) {
						continue;
					}
					byte[] data = new byte[length];
					raf.readFully(data);
					chunks.put(new Coord(x, z), data);
				}
			}
		}
	}

	public void saveToDisk() throws IOException {
		if (chunks.isEmpty()) {
			delete();
			return;
		}
		int[] locations = new int[1024];
		ByteArrayOutputStream body = new ByteArrayOutputStream();
		int offset = 2;
		for (Entry<Coord, byte[]> entry : chunks.entrySet()) {
			byte[] data = entry.getValue();
			int sectors = (data.length + LENGTH_SIZE + SECTOR_SIZE - 1) / SECTOR_SIZE;
			locations[index(entry.getKey())] = (offset << 8) | Math.min(sectors, 255);
			offset += sectors;
			DataOutputStream out = new DataOutputStream(body);
			out.writeInt(data.length);
			out.write(data);
			out.write(new byte[sectors * SECTOR_SIZE - LENGTH_SIZE - data.length]);
		}
		File temp = new File(regionfolder, getFile().getName() + ".tmp");
		try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(temp)))) {
			for (int location : locations) {
				out.writeInt(location);
			}
			for (int timestamp : timestamps) {
				out.writeInt(timestamp);
			}
			body.writeTo(out);
		}
		Files.move(temp.toPath(), getFile().toPath(), StandardCopyOption.REPLACE_EXISTING);
	}

	public void delete() {
		getFile().delete();
		for (int x = 0; x < 32; x++) {
			for (int z = 0; z < 32; z++) {
				getExternalFile(new Coord(x, z)).delete();
			}
		}
	}

}
