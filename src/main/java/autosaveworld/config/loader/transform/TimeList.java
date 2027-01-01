package autosaveworld.config.loader.transform;

import java.util.ArrayList;
import java.util.List;

public class TimeList implements YamlTransform {

	@Override
	public Object toYaml(Object obj) {
		return obj;
	}

	@Override
	public Object fromYaml(Object obj) {
		ArrayList<Object> result = new ArrayList<>();
		for (Object element : (List<?>) obj) {
			result.add(toTime(String.valueOf(element)));
		}
		return result;
	}

	public static String toTime(String value) {
		try {
			int minutes = Integer.parseInt(value);
			return String.format("%02d:%02d", minutes / 60, minutes % 60);
		} catch (NumberFormatException e) {
			return value;
		}
	}

}
