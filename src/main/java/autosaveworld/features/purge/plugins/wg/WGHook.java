package autosaveworld.features.purge.plugins.wg;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.bukkit.World;

import autosaveworld.utils.Reflect;
import autosaveworld.utils.ReflectionUtils;

public class WGHook {

	public static Object getRegionManager(World world) {
		try {
			Object worldguard = Reflect.callStatic(Reflect.pluginClass("WorldGuard", "com.sk89q.worldguard.WorldGuard"), "getInstance");
			Object container = Reflect.call(Reflect.call(worldguard, "getPlatform"), "getRegionContainer");
			return Reflect.call(container, "get", WEHook.adapt(world));
		} catch (ClassNotFoundException e) {
			ReflectionUtils.throwException(e);
			return null;
		}
	}

	public static List<Object> getRegions(Object manager) {
		if (manager == null) {
			return Collections.emptyList();
		}
		Map<String, Object> regions = Reflect.call(manager, "getRegions");
		return new ArrayList<Object>(regions.values());
	}

	public static String getId(Object region) {
		return Reflect.call(region, "getId");
	}

}
