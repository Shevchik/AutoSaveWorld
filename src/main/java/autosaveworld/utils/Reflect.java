package autosaveworld.utils;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

public class Reflect {

	private static final Map<Class<?>, Class<?>> WRAPPERS = new HashMap<>();

	static {
		WRAPPERS.put(int.class, Integer.class);
		WRAPPERS.put(long.class, Long.class);
		WRAPPERS.put(boolean.class, Boolean.class);
		WRAPPERS.put(double.class, Double.class);
		WRAPPERS.put(float.class, Float.class);
		WRAPPERS.put(short.class, Short.class);
		WRAPPERS.put(byte.class, Byte.class);
		WRAPPERS.put(char.class, Character.class);
	}

	public static Class<?> pluginClass(String pluginName, String className) throws ClassNotFoundException {
		Plugin plugin = Bukkit.getPluginManager().getPlugin(pluginName);
		if (plugin == null) {
			throw new ClassNotFoundException(className);
		}
		return Class.forName(className, true, plugin.getClass().getClassLoader());
	}

	public static boolean hasPluginClass(String pluginName, String className) {
		try {
			pluginClass(pluginName, className);
			return true;
		} catch (ClassNotFoundException | LinkageError e) {
			return false;
		}
	}

	public static boolean hasMethod(Class<?> clazz, String name, Class<?>... types) {
		try {
			clazz.getMethod(name, types);
			return true;
		} catch (NoSuchMethodException | LinkageError e) {
			return false;
		}
	}

	@SuppressWarnings("unchecked")
	public static <T> T call(Object target, String name, Object... args) {
		return (T) invoke(target.getClass(), target, name, args);
	}

	@SuppressWarnings("unchecked")
	public static <T> T callStatic(Class<?> clazz, String name, Object... args) {
		return (T) invoke(clazz, null, name, args);
	}

	public static Object create(Class<?> clazz, Object... args) {
		for (Constructor<?> constructor : clazz.getConstructors()) {
			if (matches(constructor.getParameterTypes(), args)) {
				try {
					return constructor.newInstance(args);
				} catch (InvocationTargetException e) {
					ReflectionUtils.throwException(e.getCause());
				} catch (ReflectiveOperationException e) {
					ReflectionUtils.throwException(e);
				}
			}
		}
		throw new IllegalStateException("No matching constructor in " + clazz.getName());
	}

	private static Object invoke(Class<?> clazz, Object target, String name, Object[] args) {
		Method best = null;
		for (Method method : clazz.getMethods()) {
			if (!method.getName().equals(name) || method.isBridge() || !matches(method.getParameterTypes(), args)) {
				continue;
			}
			if (best == null || isMoreSpecific(method.getParameterTypes(), best.getParameterTypes())) {
				best = method;
			}
		}
		if (best == null) {
			throw new IllegalStateException("No method " + name + " with " + args.length + " arguments in " + clazz.getName());
		}
		try {
			best.setAccessible(true);
		} catch (RuntimeException e) {
		}
		try {
			return best.invoke(target, args);
		} catch (InvocationTargetException e) {
			ReflectionUtils.throwException(e.getCause());
		} catch (ReflectiveOperationException e) {
			ReflectionUtils.throwException(e);
		}
		return null;
	}

	private static boolean matches(Class<?>[] types, Object[] args) {
		if (types.length != args.length) {
			return false;
		}
		for (int i = 0; i < types.length; i++) {
			if (args[i] == null) {
				if (types[i].isPrimitive()) {
					return false;
				}
				continue;
			}
			Class<?> type = types[i].isPrimitive() ? WRAPPERS.get(types[i]) : types[i];
			if (!type.isInstance(args[i])) {
				return false;
			}
		}
		return true;
	}

	private static boolean isMoreSpecific(Class<?>[] types, Class<?>[] than) {
		for (int i = 0; i < types.length; i++) {
			if (!than[i].isAssignableFrom(types[i])) {
				return false;
			}
		}
		return true;
	}

}
