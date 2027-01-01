package autosaveworld.features.purge.plugins.wg;

import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ItemSpawnEvent;

import autosaveworld.utils.BukkitUtils;
import autosaveworld.utils.Reflect;

public class WEHook {

	private static final String[] PLUGINS = {"WorldEdit", "FastAsyncWorldEdit"};

	private static Class<?> load(String name) throws ClassNotFoundException {
		for (String plugin : PLUGINS) {
			if (Reflect.hasPluginClass(plugin, name)) {
				return Reflect.pluginClass(plugin, name);
			}
		}
		throw new ClassNotFoundException(name);
	}

	private static boolean has(String name) {
		try {
			load(name);
			return true;
		} catch (ClassNotFoundException e) {
			return false;
		}
	}

	public static Object adapt(World world) throws ClassNotFoundException {
		return Reflect.callStatic(load("com.sk89q.worldedit.bukkit.BukkitAdapter"), "adapt", world);
	}

	public static void regenerate(World world, Object min, Object max) throws ClassNotFoundException {
		Object weworld = adapt(world);
		Object region = Reflect.create(load("com.sk89q.worldedit.regions.CuboidRegion"), weworld, min, max);
		Object worldedit = Reflect.callStatic(load("com.sk89q.worldedit.WorldEdit"), "getInstance");
		Object factory = Reflect.call(worldedit, "getEditSessionFactory");
		Object session = Reflect.call(factory, "getEditSession", weworld, -1);
		ItemSpawnListener listener = new ItemSpawnListener();
		BukkitUtils.registerListener(listener);
		try {
			boolean result;
			if (has("com.sk89q.worldedit.world.RegenOptions")) {
				Object options = Reflect.call(Reflect.callStatic(load("com.sk89q.worldedit.world.RegenOptions"), "builder"), "build");
				result = Reflect.<Boolean>call(weworld, "regenerate", region, session, options);
			} else {
				result = Reflect.<Boolean>call(weworld, "regenerate", region, session);
			}
			if (!result) {
				throw new IllegalStateException("WorldEdit was unable to regenerate the region");
			}
		} finally {
			if (Reflect.hasMethod(session.getClass(), "close")) {
				Reflect.call(session, "close");
			} else {
				Reflect.call(session, "flushSession");
			}
			BukkitUtils.unregisterListener(listener);
		}
	}

	public static int getX(Object vector) {
		return coordinate(vector, "x", "getBlockX");
	}

	public static int getZ(Object vector) {
		return coordinate(vector, "z", "getBlockZ");
	}

	private static int coordinate(Object vector, String modern, String legacy) {
		String name = Reflect.hasMethod(vector.getClass(), modern) ? modern : legacy;
		return Reflect.<Number>call(vector, name).intValue();
	}

	public static class ItemSpawnListener implements Listener {

		@EventHandler
		public void onItemSpawn(ItemSpawnEvent event) {
			event.setCancelled(true);
		}

	}

}
