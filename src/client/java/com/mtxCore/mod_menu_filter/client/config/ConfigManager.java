package com.mtxCore.mod_menu_filter.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.*;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

public class ConfigManager {

  private static final int CONFIG_VERSION = 2;
  private static final Path CONFIG_PATH =
      FabricLoader.getInstance().getConfigDir().resolve("mod_menu_filter.json");
  private static final Gson GSON =
      new GsonBuilder().setPrettyPrinting().create();

  public static boolean filterEnabled = true;
  public static boolean syncWithModMenu = true;
  public static boolean showTagBadges = true;
  public static boolean autoHideLibraries = false;
  public static boolean dependencyProtection = true;
  public static boolean compactBadges = false;
  public static boolean matchAllTagFilters = false;

  public static final java.util.Set<String> activeTagFilters =
      new java.util.HashSet<>();

  public static List<String> hiddenMods = new ArrayList<>();
  public static List<String> favoriteMods = new ArrayList<>();
  public static List<String> hiddenTags = new ArrayList<>();
  public static List<String> hidePatterns = new ArrayList<>();

  public static Map<String, List<String>> tagOverrides = new HashMap<>();
  public static Map<String, CustomTagData> customTags = new HashMap<>();
  public static Map<String, Integer> tagColors = new HashMap<>();

  public static String activeProfile = "default";
  public static Map<String, ProfileData> profiles = new HashMap<>();
  // Only remove IDs we wrote last time, so a user's own Mod Menu hidden list
  // stays theirs.
  public static List<String> lastSyncedHiddenMods = new ArrayList<>();
  private static boolean migrateLegacySyncedHiddenMods = false;

  @SuppressWarnings("unused")
  public static void load() {
    File file = CONFIG_PATH.toFile();
    if (!file.exists()) {
      initDefaults();
      save();
      return;
    }

    try (FileReader reader = new FileReader(file)) {
      @SuppressWarnings("null")
      ConfigData data = GSON.fromJson(reader, ConfigData.class);

      if (data == null) {
        initDefaults();
      } else {
        applyFromData(data);
      }
    } catch (Exception e) {
      System.err.println("[ModMenuFilter] Error loading config: " +
                         e.getMessage());
      e.printStackTrace();
      initDefaults();
    }

    TagDatabase.load();
    TagDatabase.applyOverrides(tagOverrides);
    TagDatabase.applyCustomTags(customTags);
    TagDatabase.applyTagColors(tagColors);

    if (migrateLegacySyncedHiddenMods) {
      lastSyncedHiddenMods = computeAllHiddenMods()
                                 .stream()
                                 .sorted()
                                 .collect(Collectors.toCollection(ArrayList::new));
      migrateLegacySyncedHiddenMods = false;
      writeConfigFile();
    }
  }

  public static void save() {
    if (syncWithModMenu) {
      syncToModMenu(false);
    }

    writeConfigFile();

    TagDatabase.reload();
    TagDatabase.applyOverrides(tagOverrides);
    TagDatabase.applyCustomTags(customTags);
    TagDatabase.applyTagColors(tagColors);
  }

  private static void writeConfigFile() {
    ConfigData data = new ConfigData();
    data.configVersion = CONFIG_VERSION;
    data.filterEnabled = filterEnabled;
    data.syncWithModMenu = syncWithModMenu;
    data.showTagBadges = showTagBadges;
    data.autoHideLibraries = autoHideLibraries;
    data.dependencyProtection = dependencyProtection;
    data.compactBadges = compactBadges;
    data.matchAllTagFilters = matchAllTagFilters;
    data.hiddenMods = hiddenMods.toArray(new String[0]);
    data.favoriteMods = favoriteMods.toArray(new String[0]);
    data.hiddenTags = hiddenTags.toArray(new String[0]);
    data.hidePatterns = hidePatterns.toArray(new String[0]);
    data.tagOverrides = tagOverrides;
    data.customTags = customTags;
    data.tagColors = tagColors;
    data.activeProfile = activeProfile;
    data.profiles = profiles;
    data.lastSyncedHiddenMods = lastSyncedHiddenMods.toArray(new String[0]);

    try {
      CONFIG_PATH.getParent().toFile().mkdirs();
      try (FileWriter writer = new FileWriter(CONFIG_PATH.toFile())) {
        GSON.toJson(data, writer);
      }
    } catch (IOException e) {
      System.err.println("[ModMenuFilter] Error saving config: " +
                         e.getMessage());
      e.printStackTrace();
    }
  }

  public static void syncToModMenu() { syncToModMenu(true); }

  private static void syncToModMenu(boolean persistConfig) {
    Set<String> computedHidden = computeAllHiddenMods();
    ModMenuConfigWriter.writeOwnedHiddenMods(computedHidden,
                                             lastSyncedHiddenMods);
    lastSyncedHiddenMods = computedHidden.stream().sorted().collect(
        Collectors.toCollection(ArrayList::new));
    if (persistConfig) {
      writeConfigFile();
    }
  }

  public static Set<String> computeAllHiddenMods() {
    if (!filterEnabled)
      return Collections.emptySet();

    Set<String> hidden = new LinkedHashSet<>(hiddenMods);

    for (String tagId : hiddenTags) {
      hidden.addAll(TagDatabase.getModsForTag(tagId));
    }

    if (autoHideLibraries) {
      hidden.addAll(TagDatabase.getModsForTag("library"));
    }

    if (!hidePatterns.isEmpty()) {
      for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
        String modId = mod.getMetadata().getId();
        String modName = mod.getMetadata().getName();
        for (String pattern : hidePatterns) {
          try {
            if (modId.matches(pattern) ||
                modName.toLowerCase(Locale.ROOT)
                    .matches(pattern.toLowerCase(Locale.ROOT))) {
              hidden.add(modId);
            }
          } catch (Exception ignored) {
          }
        }
      }
    }

    hidden.removeAll(favoriteMods);

    if (dependencyProtection) {
      hidden.removeAll(getRequiredDependencies(hidden));
    }

    hidden.remove("mod_menu_filter");
    hidden.remove("minecraft");
    hidden.remove("java");
    hidden.remove("fabricloader");

    return hidden;
  }

  private static Set<String> getRequiredDependencies(Set<String> candidates) {
    // Hiding dependencies makes Mod Menu noisy, even though Fabric itself still
    // loads.
    Set<String> keepVisible = new HashSet<>();
    for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
      if (candidates.contains(mod.getMetadata().getId()))
        continue;
      mod.getMetadata().getDependencies().forEach(dep -> {
        if (candidates.contains(dep.getModId())) {
          keepVisible.add(dep.getModId());
        }
      });
    }
    return keepVisible;
  }

  public static void saveCurrentAsProfile(String name) {
    if (name == null || name.isBlank())
      return;
    ProfileData p = new ProfileData();
    p.hiddenMods = new ArrayList<>(hiddenMods);
    p.hiddenTags = new ArrayList<>(hiddenTags);
    p.favoriteMods = new ArrayList<>(favoriteMods);
    p.autoHideLibraries = autoHideLibraries;
    p.matchAllTagFilters = matchAllTagFilters;
    profiles.put(name, p);
    save();
  }

  public static void createProfileFromCurrent(String name) {
    String normalized = normalizeProfileName(name);
    if (normalized == null)
      return;
    activeProfile = normalized;
    saveCurrentAsProfile(normalized);
  }

  public static void loadProfile(String name) {
    String normalized = normalizeProfileName(name);
    if (normalized == null)
      return;
    ProfileData p = profiles.get(normalized);
    if (p == null) {
      if ("default".equals(normalized)) {
        loadDefaultProfileSettings();
        activeProfile = "default";
        save();
      }
      return;
    }
    hiddenMods = new ArrayList<>(
        p.hiddenMods != null ? p.hiddenMods : Collections.emptyList());
    hiddenTags = new ArrayList<>(
        p.hiddenTags != null ? p.hiddenTags : Collections.emptyList());
    favoriteMods = new ArrayList<>(
        p.favoriteMods != null ? p.favoriteMods : Collections.emptyList());
    autoHideLibraries = p.autoHideLibraries;
    matchAllTagFilters = p.matchAllTagFilters;
    activeProfile = normalized;
    save();
  }

  public static void deleteProfile(String name) {
    if ("default".equals(name))
      return;
    profiles.remove(name);
    if (activeProfile.equals(name)) {
      loadProfile("default");
      return;
    }
    save();
  }

  private static void loadDefaultProfileSettings() {
    ProfileData p = profiles.get("default");
    hiddenMods = new ArrayList<>(
        p != null && p.hiddenMods != null ? p.hiddenMods
                                          : Collections.emptyList());
    hiddenTags = new ArrayList<>(
        p != null && p.hiddenTags != null ? p.hiddenTags
                                          : Collections.emptyList());
    favoriteMods = new ArrayList<>(
        p != null && p.favoriteMods != null ? p.favoriteMods
                                            : Collections.emptyList());
    autoHideLibraries = p != null && p.autoHideLibraries;
    matchAllTagFilters = p != null && p.matchAllTagFilters;
  }

  private static @org.jetbrains.annotations.
  Nullable String normalizeProfileName(String name) {
    if (name == null)
      return null;
    String normalized = name.trim();
    return normalized.isEmpty() ? null : normalized;
  }

  public static boolean isFilterEnabled() { return filterEnabled; }

  public static boolean isModHidden(String modId) {
    return computeAllHiddenMods().contains(modId);
  }

  public static boolean isModFavorite(String modId) {
    return favoriteMods.contains(modId);
  }

  public static void toggleFavorite(String modId) {
    if (!favoriteMods.remove(modId))
      favoriteMods.add(modId);
  }

  public static void toggleHidden(String modId) {
    if (!hiddenMods.remove(modId))
      hiddenMods.add(modId);
  }

  public static List<String> getInstalledModIds() {
    return FabricLoader.getInstance()
        .getAllMods()
        .stream()
        .map(m -> m.getMetadata().getId())
        .sorted()
        .collect(Collectors.toList());
  }

  private static void initDefaults() {
    filterEnabled = true;
    syncWithModMenu = true;
    showTagBadges = true;
    autoHideLibraries = false;
    dependencyProtection = true;
    compactBadges = false;
    matchAllTagFilters = false;
    hiddenMods = new ArrayList<>();
    favoriteMods = new ArrayList<>();
    hiddenTags = new ArrayList<>();
    hidePatterns = new ArrayList<>();
    tagOverrides = new HashMap<>();
    customTags = new HashMap<>();
    tagColors = new HashMap<>();
    activeProfile = "default";
    profiles = new HashMap<>();
    lastSyncedHiddenMods = new ArrayList<>();
    migrateLegacySyncedHiddenMods = false;
  }

  private static void applyFromData(ConfigData d) {
    migrateLegacySyncedHiddenMods =
        (d.configVersion == null || d.configVersion < CONFIG_VERSION) &&
        d.lastSyncedHiddenMods == null && d.syncWithModMenu;
    filterEnabled = d.filterEnabled;
    syncWithModMenu = d.syncWithModMenu;
    showTagBadges = d.showTagBadges;
    autoHideLibraries = d.autoHideLibraries;
    dependencyProtection = d.dependencyProtection;
    compactBadges = d.compactBadges;
    matchAllTagFilters = d.matchAllTagFilters;
    hiddenMods = d.hiddenMods != null
                     ? new ArrayList<>(Arrays.asList(d.hiddenMods))
                     : new ArrayList<>();
    favoriteMods = d.favoriteMods != null
                       ? new ArrayList<>(Arrays.asList(d.favoriteMods))
                       : new ArrayList<>();
    hiddenTags = d.hiddenTags != null
                     ? new ArrayList<>(Arrays.asList(d.hiddenTags))
                     : new ArrayList<>();
    hidePatterns = d.hidePatterns != null
                       ? new ArrayList<>(Arrays.asList(d.hidePatterns))
                       : new ArrayList<>();
    tagOverrides = d.tagOverrides != null ? new HashMap<>(d.tagOverrides)
                                          : new HashMap<>();
    customTags =
        d.customTags != null ? new HashMap<>(d.customTags) : new HashMap<>();
    tagColors =
        d.tagColors != null ? new HashMap<>(d.tagColors) : new HashMap<>();
    activeProfile = d.activeProfile != null ? d.activeProfile : "default";
    profiles = d.profiles != null ? new HashMap<>(d.profiles) : new HashMap<>();
    lastSyncedHiddenMods =
        d.lastSyncedHiddenMods != null
            ? new ArrayList<>(Arrays.asList(d.lastSyncedHiddenMods))
            : new ArrayList<>();
  }

  static class ConfigData {
    Integer configVersion;
    boolean filterEnabled = true;
    boolean syncWithModMenu = true;
    boolean showTagBadges = true;
    boolean autoHideLibraries = false;
    boolean dependencyProtection = true;
    boolean compactBadges = false;
    boolean matchAllTagFilters = false;

    String[] hiddenMods;
    String[] favoriteMods;
    String[] hiddenTags;
    String[] hidePatterns;

    Map<String, List<String>> tagOverrides;
    Map<String, CustomTagData> customTags;
    Map<String, Integer> tagColors;

    String activeProfile = "default";
    Map<String, ProfileData> profiles;
    String[] lastSyncedHiddenMods;
  }

  public static class CustomTagData {
    public String displayName = null;
    public int color = 0xFFFFFF;
    public List<String> mods = new ArrayList<>();

    public CustomTagData() {}
    public CustomTagData(int color, List<String> mods) {
      this.color = color;
      this.mods = mods;
    }
    public CustomTagData(String displayName, int color, List<String> mods) {
      this.displayName = displayName;
      this.color = color;
      this.mods = mods;
    }
  }

  public static class ProfileData {
    public List<String> hiddenMods = new ArrayList<>();
    public List<String> hiddenTags = new ArrayList<>();
    public List<String> favoriteMods = new ArrayList<>();
    public boolean autoHideLibraries = false;
    public boolean matchAllTagFilters = false;
  }
}
