package net.dehasher.hlib.file;

import com.google.common.collect.Lists;
import net.dehasher.hlib.file.Annotations.Key;
import net.dehasher.hlib.file.util.Validate;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;

@SuppressWarnings({"rawtypes", "unchecked"})
public class ConfigurationUtils {
	public static final Logger LOGGER = Logger.getLogger("hlib");

	public static void save(Configuration configuration, ConfigurationProvider provider) {
		Validate.notNull(configuration, "configuration");
		Validate.notNull(provider, "provider");
		Validate.notNull(provider.getConfigFile(), "provider.getConfigFile()");

		List<String> outList = Lists.newArrayList();
		dump(configuration, provider.getConfigurationSettingsSerializer(), outList, 0);
		try {
			File out = provider.getConfigFile();
			net.dehasher.hlib.file.util.Files.createParentDirs(out);
			Path target = out.toPath().toAbsolutePath();
			Path directory = target.getParent();
			if (directory == null) throw new IOException("Missing parent directory for " + target);
			Path temporary = Files.createTempFile(directory, ".hlib-", ".tmp");
			try {
				Files.write(temporary, outList, StandardCharsets.UTF_8);
				try {
					Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
				} catch (AtomicMoveNotSupportedException exception) {
					Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
				}
			} finally {
				Files.deleteIfExists(temporary);
			}
		} catch (IOException e) {
			LOGGER.log(Level.SEVERE, "Cannot save file ", e);
		}
	}

	private static void dump(ConfigurationSection configuration, ConfigurationSettingsSerializer serializer, List<String> out, int currIndent) {
		try {
			String indent = repeat(" ", currIndent);

			Annotations.Comment comments = configuration.getClass().getAnnotation(Annotations.Comment.class);
			if (comments != null) processComment(comments, indent, out);

			for (Field field : configuration.getClass().getDeclaredFields()) {
				if (field.getAnnotation(Annotations.Ignore.class) != null) continue;
				field.setAccessible(true);

				Key configKey = field.getAnnotation(Key.class);
				String key = configKey == null ? field.getName() : configKey.value();

				comments = field.getAnnotation(Annotations.Comment.class);
				if (comments != null) processComment(comments, indent, out);

				Object value = field.get(configuration);
				if (value instanceof ConfigurationSection) {
					out.add(indent + key + ":");
					dump((ConfigurationSection) value, serializer, out, currIndent + serializer.getIndent());
				} else {
					out.addAll(List.of(upgradeIndent(serializer.serialize(key, value), serializer.getLineBreak(), indent)));
				}
			}
		} catch (Exception e) {
			throw new RuntimeException("Could not dump config", e);
		}
	}

	private static void processComment(Annotations.Comment comment, String indent, List<String> out) throws NoSuchMethodException, InvocationTargetException, IllegalAccessException {
		String[] comments = comment.value();
		if (comment.enumClass() != Object.class) {
			Enum en = Enum.valueOf((Class<Enum>) comment.enumClass(), comment.value()[0]);
			comments = (String[]) en.getClass().getMethod("getComment").invoke(en);
		}
		for (String cmnt : comments) {
			out.add(indent + (cmnt.isEmpty() ? cmnt : "# " + cmnt));
		}
	}

	public static void load(Configuration configuration, ConfigurationProvider provider) {
		Validate.notNull(configuration, "configuration");
		Validate.notNull(provider, "provider");
		loadRecursive(configuration, provider, "");
	}

	private static void loadRecursive(ConfigurationSection configuration, ConfigurationProvider provider, String currPath) {
		ConfigurationSettingsSerializer serializer = provider.getConfigurationSettingsSerializer();
		for (Field field : configuration.getClass().getDeclaredFields()) {
			try {
				if (field.getAnnotation(Annotations.Ignore.class) != null || field.getAnnotation(Annotations.Final.class) != null) continue;
				field.setAccessible(true);
				Class<?> clazz = field.getType();
				Key key = field.getAnnotation(Key.class);
				String path = (currPath.isEmpty() ? "" : currPath + ".") + (key == null ? field.getName() : key.value());
				Object value = provider.get(path);
				if (serializer.isConfigurationSection(path) && ConfigurationSection.class.isAssignableFrom(clazz)) {
					loadRecursive((ConfigurationSection) field.get(configuration), provider, path);
					continue;
				}
				if (serializer.isConfigurationSection(path) && Map.class.isAssignableFrom(clazz)) {
					value = transformMemorySectionToMap(serializer.getValues(value, false), serializer);
				} else if (clazz.isEnum() && value instanceof String) {
					value = tryGetEnum(clazz, (String) value, false);
				} else if (clazz.isArray() && value instanceof List<?> list) {
					value = Array.newInstance(clazz.getComponentType(), list.size());
					for (int i = 0; i < list.size(); i++) Array.set(value, i, list.get(i));
				}

				if (value == null) {
					LOGGER.log(Level.WARNING, "Can't set value to '" + field + " (" + clazz.getSimpleName() + ")', because '" + path + "' is not set or null");
					continue;
				}

				if (clazz.isInstance(value)) {
					field.set(configuration, value);
				} else {
					try {
						field.set(configuration, value);
					} catch (Exception e) {
						LOGGER.log(Level.WARNING, "Can't set '" + value + " (" + value.getClass().getSimpleName() + ")' to '" + field + " (" + clazz.getSimpleName() + ")' for path '" + path + "': " + e.getMessage());
					}
				}
			} catch (Exception e) {
				LOGGER.log(Level.WARNING,
						"Can't set value to '" + field + " (" + field.getType().getSimpleName() + ")': " + e.getMessage());
			}
		}
	}

	private static Map<String, Object> transformMemorySectionToMap(Map<String, Object> map, ConfigurationSettingsSerializer serializer) {
		map.entrySet().forEach(entry -> {
			if (serializer.isConfigurationSection(entry.getValue())) {
				entry.setValue(transformMemorySectionToMap(serializer.getValues(entry.getValue(), false), serializer));
			}
		});
		return map;
	}


	private static Object tryGetEnum(Class clazz, String enumField, boolean fail) {
		try {
			return Enum.valueOf((Class<Enum>) clazz, enumField);
		} catch (Exception e) {
			if (fail) throw e;
			return tryGetEnum(clazz, enumField.toUpperCase(), true);
		}
	}

	@SuppressWarnings("SameParameterValue")
	private static String repeat(final String s, final int n) {
		return String.valueOf(s).repeat(Math.max(0, n));
	}

	private static String[] upgradeIndent(String original, String lineBreak, String indent) {
		String[] lines = original.split(lineBreak);
		for (int i = 0; i < lines.length; i++) lines[i] = indent + lines[i];
		return lines;
	}
}