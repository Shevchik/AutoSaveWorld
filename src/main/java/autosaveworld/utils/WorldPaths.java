package autosaveworld.utils;

import java.io.File;

import org.bukkit.World;

public class WorldPaths {

	public static File getFolder(World world) {
		return world.getWorldFolder().toPath().toAbsolutePath().normalize().toFile();
	}

	public static File getRoot(World world) {
		return getRoot(getFolder(world));
	}

	public static File getRoot(File folder) {
		for (File current = folder; current != null; current = current.getParentFile()) {
			if (current.getName().equals("dimensions") && current.getParentFile() != null && new File(current.getParentFile(), "level.dat").exists()) {
				return current.getParentFile();
			}
		}
		return folder;
	}

	public static File getPlayerDataFolder(File root) {
		return pick(FileUtils.buildFile(root, "players", "data"), new File(root, "playerdata"));
	}

	public static File getPlayerStatsFolder(File root) {
		return pick(FileUtils.buildFile(root, "players", "stats"), new File(root, "stats"));
	}

	private static File pick(File modern, File legacy) {
		return modern.isDirectory() ? modern : legacy;
	}

}
