package com.mtxCore.mod_menu_filter.client.mixin;

import com.mtxCore.mod_menu_filter.client.config.ConfigManager;
import com.mtxCore.mod_menu_filter.client.config.TagDatabase;
import com.terraformersmc.modmenu.gui.ModsScreen;
import com.terraformersmc.modmenu.util.mod.Mod;
import com.terraformersmc.modmenu.util.mod.ModSearch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Mixin(ModSearch.class)
public class ModListFilterMixin {

    @Inject(method = "search", at = @At("RETURN"), cancellable = true, require = 0)
    private static void modMenuFilter$postSearch(
            ModsScreen screen, String query, List<Mod> candidates,
            CallbackInfoReturnable<List<Mod>> cir) {
        try {
            Set<String> active = ConfigManager.activeTagFilters;
            if (active == null || active.isEmpty()) return;

            List<Mod> filtered = new ArrayList<>();
            for (Mod mod : cir.getReturnValue()) {
                String modId = mod.getId();
                if (ConfigManager.matchAllTagFilters) {
                    boolean matchesAll = true;
                    for (String tagId : active) {
                        if (!modMenuFilter$matchesFilter(modId, tagId)) {
                            matchesAll = false;
                            break;
                        }
                    }
                    if (matchesAll) {
                        filtered.add(mod);
                    }
                } else {
                    for (String tagId : active) {
                        if (modMenuFilter$matchesFilter(modId, tagId)) {
                            filtered.add(mod);
                            break;
                        }
                    }
                }
            }
            cir.setReturnValue(filtered);
        } catch (Exception e) {
            // Leave Mod Menu's own search result alone if our extra filter path breaks.
        }
    }

    @Unique
    private static boolean modMenuFilter$matchesFilter(String modId, String tagId) {
        if ("favorites".equals(tagId)) {
            return ConfigManager.isModFavorite(modId);
        }
        return TagDatabase.hasTag(modId, tagId);
    }
}
