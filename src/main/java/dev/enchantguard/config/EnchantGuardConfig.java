package dev.enchantguard.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.stream.JsonReader;
import dev.enchantguard.EnchantGuard;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Settings of the mod. Field names are the keys of config/enchantguard.json.
 * The file may contain // comments. It is re-read automatically when it changes.
 */
public final class EnchantGuardConfig {

	// ===================== Settings (keys of the JSON file) =====================

	public boolean enabled = true;

	public boolean removeUnsupportedEnchantments = true;
	public boolean removeConflictingEnchantments = true;
	public boolean clampLevelsToMax = false;
	public boolean checkEnchantedBooks = false;

	public boolean checkAnvil = true;
	public boolean scanInventories = true;
	public int scanIntervalTicks = 20;

	public boolean applyToCreativeMode = true;
	public List<String> exemptPlayers = new ArrayList<>();

	public List<String> ignoredEnchantments = new ArrayList<>();
	public List<String> bannedEnchantments = new ArrayList<>();
	public List<String> ignoredItems = new ArrayList<>();

	public boolean notifyPlayers = true;
	public boolean logToConsole = true;
	public String language = "ru";
	public boolean autoReloadConfig = true;

	// ===================== Runtime data (not saved) =====================

	private transient Set<String> exemptPlayerSet = new HashSet<>();
	private transient Set<String> ignoredEnchantmentSet = new HashSet<>();
	private transient Set<String> bannedEnchantmentSet = new HashSet<>();
	private transient Set<String> ignoredItemSet = new HashSet<>();

	public boolean isPlayerExempt(String playerName) {
		return exemptPlayerSet.contains(playerName.toLowerCase(Locale.ROOT));
	}

	public boolean isEnchantmentIgnored(String id) {
		return ignoredEnchantmentSet.contains(id);
	}

	public boolean isEnchantmentBanned(String id) {
		return bannedEnchantmentSet.contains(id);
	}

	public boolean isItemIgnored(String id) {
		return ignoredItemSet.contains(id);
	}

	public boolean isRussian() {
		return "ru".equals(language);
	}

	/** Fixes wrong values and builds the lookup sets. */
	private void normalize() {
		if (scanIntervalTicks < 1) {
			scanIntervalTicks = 1;
		}
		if (scanIntervalTicks > 6000) {
			scanIntervalTicks = 6000;
		}
		language = (language != null && language.trim().equalsIgnoreCase("en")) ? "en" : "ru";

		exemptPlayerSet = toLowerSet(exemptPlayers);
		ignoredEnchantmentSet = toIdSet(ignoredEnchantments);
		bannedEnchantmentSet = toIdSet(bannedEnchantments);
		ignoredItemSet = toIdSet(ignoredItems);
	}

	private static Set<String> toLowerSet(List<String> list) {
		Set<String> result = new HashSet<>();
		if (list != null) {
			for (String s : list) {
				if (s != null && !s.isBlank()) {
					result.add(s.trim().toLowerCase(Locale.ROOT));
				}
			}
		}
		return result;
	}

	/** "sharpness" and "minecraft:sharpness" both become "minecraft:sharpness". */
	private static Set<String> toIdSet(List<String> list) {
		Set<String> result = new HashSet<>();
		if (list != null) {
			for (String s : list) {
				if (s == null || s.isBlank()) {
					continue;
				}
				String id = s.trim().toLowerCase(Locale.ROOT);
				if (!id.contains(":")) {
					id = "minecraft:" + id;
				}
				result.add(id);
			}
		}
		return result;
	}

	// ===================== Loading =====================

	private static final Gson GSON = new GsonBuilder().create();

	private static volatile EnchantGuardConfig current = defaults();
	private static Path file;
	private static FileTime lastSeen;

	public static EnchantGuardConfig get() {
		return current;
	}

	private static EnchantGuardConfig defaults() {
		EnchantGuardConfig config = new EnchantGuardConfig();
		config.normalize();
		return config;
	}

	/** Called once on startup. Creates the file with default values if it does not exist. */
	public static synchronized void load() {
		file = FabricLoader.getInstance().getConfigDir().resolve("enchantguard.json");
		writeDefaultFileIfMissing();
		readFromDisk();
	}

	/** Called regularly from the server tick: re-reads the file if it was modified. */
	public static synchronized void reloadIfChanged() {
		if (file == null) {
			return;
		}
		try {
			writeDefaultFileIfMissing();
			FileTime time = Files.getLastModifiedTime(file);
			if (!time.equals(lastSeen)) {
				readFromDisk();
				EnchantGuard.LOGGER.info("Config enchantguard.json reloaded.");
			}
		} catch (IOException e) {
			EnchantGuard.LOGGER.warn("Cannot check config file: {}", e.toString());
		}
	}

	private static void writeDefaultFileIfMissing() {
		if (Files.exists(file)) {
			return;
		}
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, DEFAULT_FILE, StandardCharsets.UTF_8);
		} catch (IOException e) {
			EnchantGuard.LOGGER.error("Cannot create config file {}: {}", file, e.toString());
		}
	}

	@SuppressWarnings("deprecation") // JsonReader.setLenient works in every Gson version
	private static void readFromDisk() {
		try {
			lastSeen = Files.getLastModifiedTime(file);
			EnchantGuardConfig parsed;
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				JsonReader json = new JsonReader(reader);
				json.setLenient(true); // allows // comments
				parsed = GSON.fromJson(json, EnchantGuardConfig.class);
			}
			if (parsed == null) {
				parsed = new EnchantGuardConfig(); // empty file = defaults
			}
			parsed.normalize();
			current = parsed;
		} catch (Exception e) {
			EnchantGuard.LOGGER.error("Cannot read config {} - previous settings stay active. Error: {}", file, e.toString());
		}
	}

	// ===================== Default file (with comments) =====================

	private static final String DEFAULT_FILE = """
			// =====================================================================
			//  EnchantGuard - настройки мода
			//
			//  Файл можно менять, пока игра или сервер запущены: изменения подхватятся
			//  сами примерно за 5 секунд (если autoReloadConfig = true).
			//  Строки, начинающиеся с //, - комментарии.
			//  Между пунктами нужны запятые, после последнего пункта запятой быть не должно.
			//  Если в файле ошибка, мод оставит прежние настройки и напишет ошибку в лог.
			//  Чтобы вернуть настройки по умолчанию - удалите файл.
			// =====================================================================
			{
			  // Главный выключатель. false - мод ничего не проверяет.
			  "enabled": true,

			  // ---------------------------- ЧТО ИСПРАВЛЯТЬ ----------------------------

			  // Убирать зачарования, которые не подходят предмету
			  // (например, Острота на кирке или Защита на мече).
			  "removeUnsupportedEnchantments": true,

			  // Убирать несовместимые зачарования на одном предмете
			  // (Острота + Небесная кара, Шелковое касание + Удача, разные виды Защиты и т.д.).
			  // Остаётся зачарование с более высоким уровнем; при равных уровнях - первое по алфавиту id.
			  "removeConflictingEnchantments": true,

			  // Снижать уровень выше максимального до максимального (Острота 10 -> Острота 5).
			  "clampLevelsToMax": false,

			  // Проверять также зачарованные книги (конфликты и уровни).
			  // Подходит ли книга предмету, не проверяется - книги могут хранить любые зачарования.
			  "checkEnchantedBooks": false,

			  // ----------------------------- ГДЕ ПРОВЕРЯТЬ -----------------------------

			  // Проверять результат в наковальне. Именно тут в творческом режиме
			  // можно повесить ЛЮБОЕ зачарование на ЛЮБОЙ предмет.
			  "checkAnvil": true,

			  // Периодически проверять инвентарь игроков: предметы из творческого меню,
			  // выданные командой /give, найденные в луте и т.д.
			  "scanInventories": true,

			  // Как часто проверять инвентарь, в тиках (20 тиков = 1 секунда).
			  "scanIntervalTicks": 20,

			  // ------------------------------ КОГО ПРОВЕРЯТЬ ------------------------------

			  // Действует ли мод на игроков в творческом режиме.
			  // false - в творческом режиме можно всё, как в ванили.
			  "applyToCreativeMode": true,

			  // Ники игроков, которых мод не трогает вообще. Пример: ["Steve", "Alex"]
			  "exemptPlayers": [],

			  // ------------------------------- ИСКЛЮЧЕНИЯ -------------------------------

			  // Зачарования, которые мод никогда не убирает и не считает конфликтующими
			  // (удобно для зачарований из датапаков и модов).
			  // Пример: ["minecraft:mending", "mymod:fireball"]
			  "ignoredEnchantments": [],

			  // Зачарования, которые мод убирает ВСЕГДА со всех предметов (приоритетнее ignoredEnchantments).
			  // Пример: ["minecraft:mending"]
			  "bannedEnchantments": [],

			  // Предметы, которые мод не проверяет. Пример: ["minecraft:bow", "minecraft:trident"]
			  "ignoredItems": [],

			  // -------------------------------- СООБЩЕНИЯ --------------------------------

			  // Показывать игроку сообщение, когда мод что-то исправил.
			  "notifyPlayers": true,

			  // Записывать исправления в консоль и лог сервера.
			  "logToConsole": true,

			  // Язык сообщений: "ru" или "en".
			  "language": "ru",

			  // Автоматически перечитывать этот файл после изменения.
			  "autoReloadConfig": true
			}
			""";
}
