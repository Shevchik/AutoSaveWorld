package autosaveworld.utils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.bukkit.Bukkit;

public class ServerVersion {

	private static final Pattern PATTERN = Pattern.compile("(\\d+)\\.(\\d+)");

	public static boolean isSupported() {
		return isSupported(Bukkit.getBukkitVersion());
	}

	static boolean isSupported(String version) {
		Matcher matcher = PATTERN.matcher(version);
		return !matcher.find() || Integer.parseInt(matcher.group(1)) > 1 || Integer.parseInt(matcher.group(2)) >= 13;
	}

}
