package autosaveworld.features.backup;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.bukkit.Bukkit;
import org.bukkit.World;

import autosaveworld.utils.WorldPaths;

public class BackupSource {

	private final File folder;
	private final String name;
	private final List<String> excludes = new ArrayList<String>();

	public BackupSource(File folder, String name, Collection<String> excludes) {
		this.folder = folder.toPath().toAbsolutePath().normalize().toFile();
		this.name = name;
		this.excludes.addAll(excludes);
	}

	public File getFolder() {
		return folder;
	}

	public String getName() {
		return name;
	}

	public List<String> getExcludes() {
		return excludes;
	}

	public static BackupSource fromFolder(String folder, Collection<String> excludes) {
		File file = new File(folder).toPath().toAbsolutePath().normalize().toFile();
		return new BackupSource(file, file.getName(), excludes);
	}

	public static List<BackupSource> fromWorlds(List<String> selected, Collection<String> excludes) {
		Map<String, File> folders = new LinkedHashMap<String, File>();
		for (World world : Bukkit.getWorlds()) {
			folders.put(world.getName(), WorldPaths.getFolder(world));
		}
		return fromWorldFolders(folders, selected, excludes);
	}

	static List<BackupSource> fromWorldFolders(Map<String, File> folders, List<String> selected, Collection<String> excludes) {
		Map<File, BackupSource> result = new LinkedHashMap<File, BackupSource>();
		Map<File, String> mainWorlds = new LinkedHashMap<File, String>();
		for (Map.Entry<String, File> entry : folders.entrySet()) {
			File root = WorldPaths.getRoot(entry.getValue());
			if (!mainWorlds.containsKey(root)) {
				mainWorlds.put(root, entry.getKey());
			}
		}
		for (Map.Entry<String, File> entry : folders.entrySet()) {
			String name = entry.getKey();
			File folder = entry.getValue();
			if (!isSelected(selected, name, folder)) {
				continue;
			}
			File root = WorldPaths.getRoot(folder);
			if (root.equals(folder)) {
				if (!result.containsKey(folder)) {
					result.put(folder, new BackupSource(folder, folder.getName(), excludes));
				}
			} else if (name.equals(mainWorlds.get(root))) {
				BackupSource source = new BackupSource(root, root.getName(), excludes);
				for (Map.Entry<String, File> other : folders.entrySet()) {
					if (!isSelected(selected, other.getKey(), other.getValue()) && WorldPaths.getRoot(other.getValue()).equals(root)) {
						source.excludes.add(other.getValue().getPath());
					}
				}
				result.put(root, source);
			} else if (!result.containsKey(root)) {
				result.put(folder, new BackupSource(folder, name, excludes));
			}
		}
		return new ArrayList<BackupSource>(result.values());
	}

	private static boolean isSelected(List<String> selected, String name, File folder) {
		return selected.contains("*") || selected.contains(name) || selected.contains(folder.getName());
	}

}
