package com.example.styleaura.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class ConfigManager {
	private static final Logger LOGGER = LoggerFactory.getLogger("Style Aura Config");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final long WRITE_DEBOUNCE_MS = 1000;

	private static AuraConfig config = new AuraConfig();
	private static Path configFile;
	private static boolean loaded;
	private static boolean dirty;
	private static boolean loadMessageLogged;
	private static boolean writeErrorLogged;
	private static long writeAfterMillis;

	private ConfigManager() {
	}

	public static void load() {
		if (loaded) {
			return;
		}

		configFile = FabricLoader.getInstance().getConfigDir().resolve("style-aura.json");
		try {
			if (Files.exists(configFile)) {
				try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
					AuraConfig loadedConfig = GSON.fromJson(reader, AuraConfig.class);
					if (loadedConfig == null) {
						config = new AuraConfig();
						logLoadMessage("Config at {} is empty; using defaults.", null);
					} else {
						config = loadedConfig;
					}
				}
			} else {
				config = new AuraConfig();
				logLoadMessage("No config file found at {}; using defaults.", null);
			}
			config.sanitize();
			loaded = true;
		} catch (IOException | JsonParseException | IllegalStateException exception) {
			config = new AuraConfig();
			config.sanitize();
			loaded = true;
			logLoadMessage("Could not read config at {}; using defaults.", exception);
		}
	}

	public static AuraConfig get() {
		load();
		return config;
	}

	public static void markDirty() {
		load();
		config.sanitize();
		dirty = true;
		writeAfterMillis = System.currentTimeMillis() + WRITE_DEBOUNCE_MS;
	}

	public static void tick() {
		if (dirty && System.currentTimeMillis() >= writeAfterMillis) {
			flush();
		}
	}

	public static void flush() {
		load();
		if (!dirty) {
			return;
		}

		config.sanitize();
		Path temporaryFile = null;
		try {
			Path parent = configFile.getParent();
			Files.createDirectories(parent);
			temporaryFile = Files.createTempFile(parent, "style-aura-", ".tmp");
			try (Writer writer = Files.newBufferedWriter(temporaryFile, StandardCharsets.UTF_8)) {
				GSON.toJson(config, writer);
			}

			try {
				Files.move(temporaryFile, configFile, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException exception) {
				Files.move(temporaryFile, configFile, StandardCopyOption.REPLACE_EXISTING);
			}
			dirty = false;
		} catch (IOException exception) {
			writeAfterMillis = System.currentTimeMillis() + WRITE_DEBOUNCE_MS;
			logWriteError("Could not write config at {}.", exception);
		} finally {
			if (temporaryFile != null) {
				try {
					Files.deleteIfExists(temporaryFile);
				} catch (IOException exception) {
					logWriteError("Could not remove temporary config file {}.", exception);
				}
			}
		}
	}

	private static void logLoadMessage(String message, Exception exception) {
		if (loadMessageLogged) {
			return;
		}
		loadMessageLogged = true;
		if (exception == null) {
			LOGGER.info(message, configFile);
		} else {
			LOGGER.warn(message, configFile, exception);
		}
	}

	private static void logWriteError(String message, IOException exception) {
		if (writeErrorLogged) {
			return;
		}
		writeErrorLogged = true;
		LOGGER.error(message, configFile, exception);
	}
}
