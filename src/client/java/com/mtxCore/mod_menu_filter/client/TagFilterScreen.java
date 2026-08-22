package com.mtxCore.mod_menu_filter.client;

import com.mtxCore.mod_menu_filter.client.config.ConfigManager;
import com.mtxCore.mod_menu_filter.client.config.ModTag;
import com.mtxCore.mod_menu_filter.client.config.TagDatabase;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class TagFilterScreen {

  private TagFilterScreen() {}

  public static Screen create(Screen parent, Runnable onChanged) {
    Set<String> pending = new LinkedHashSet<>(ConfigManager.activeTagFilters);
    boolean[] pendingMatchAll = {ConfigManager.matchAllTagFilters};
    boolean[] clearAll = {false};

    ConfigBuilder builder =
        ConfigBuilder.create()
            .setParentScreen(parent)
            .setTitle(Component.translatable("title.mod_menu_filter.tag_picker"))
            .setDoesConfirmSave(false);
    ConfigEntryBuilder entries = builder.entryBuilder();
    ConfigCategory category = builder.getOrCreateCategory(
        Component.translatable("category.mod_menu_filter.tag_picker"));

    category.addEntry(
        entries.startBooleanToggle(
                   Component.translatable("option.mod_menu_filter.filter_favorites"),
                   pending.contains("favorites"))
            .setDefaultValue(false)
            .setSaveConsumer(selected -> updatePending(pending, "favorites", selected))
            .build());

    category.addEntry(
        entries.startBooleanToggle(
                   Component.translatable(
                       "option.mod_menu_filter.match_all_tag_filters"),
                   pendingMatchAll[0])
            .setDefaultValue(false)
            .setTooltip(Component.translatable(
                "tooltip.mod_menu_filter.match_all_tag_filters"))
            .setSaveConsumer(value -> pendingMatchAll[0] = value)
            .build());

    List<String> tagIds = new ArrayList<>(TagDatabase.getAllTagIds());
    tagIds.sort(Comparator.comparing(TagFilterScreen::displayName,
                                     String.CASE_INSENSITIVE_ORDER));
    for (String tagId : tagIds) {
      category.addEntry(
          entries.startBooleanToggle(Component.literal(displayName(tagId)),
                                     pending.contains(tagId))
              .setDefaultValue(false)
              .setTooltip(Component.translatable(
                  "tooltip.mod_menu_filter.filter_tag",
                  String.valueOf(TagDatabase.getModsForTag(tagId).size())))
              .setSaveConsumer(selected -> updatePending(pending, tagId, selected))
              .build());
    }

    category.addEntry(
        entries.startBooleanToggle(
                   Component.translatable("option.mod_menu_filter.clear_tag_filters"),
                   false)
            .setDefaultValue(false)
            .setTooltip(Component.translatable(
                "tooltip.mod_menu_filter.clear_tag_filters"))
            .setSaveConsumer(value -> clearAll[0] = value)
            .build());

    builder.setSavingRunnable(() -> {
      ConfigManager.activeTagFilters.clear();
      if (!clearAll[0]) {
        ConfigManager.activeTagFilters.addAll(pending);
      }
      ConfigManager.matchAllTagFilters = pendingMatchAll[0];
      onChanged.run();
    });
    return builder.build();
  }

  public static Component summary() {
    Set<String> active = ConfigManager.activeTagFilters;
    if (active.isEmpty()) {
      return Component.translatable("button.mod_menu_filter.tags_all");
    }
    if (active.size() == 1 && active.contains("favorites")) {
      return Component.translatable("button.mod_menu_filter.tags_favorites");
    }
    return Component.translatable("button.mod_menu_filter.tags_selected",
                                  String.valueOf(active.size()));
  }

  private static void updatePending(Set<String> pending, String tagId,
                                    boolean selected) {
    if (selected) {
      pending.add(tagId);
    } else {
      pending.remove(tagId);
    }
  }

  private static String displayName(String tagId) {
    ModTag tag = ModTag.get(tagId);
    return tag != null ? String.valueOf(tag.getDisplayName()) : tagId;
  }
}
