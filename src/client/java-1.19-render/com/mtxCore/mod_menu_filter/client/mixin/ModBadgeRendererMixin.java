package com.mtxCore.mod_menu_filter.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mtxCore.mod_menu_filter.client.config.ConfigManager;
import com.mtxCore.mod_menu_filter.client.config.ModTag;
import com.mtxCore.mod_menu_filter.client.config.TagDatabase;
import com.terraformersmc.modmenu.util.mod.Mod;
import com.terraformersmc.modmenu.util.mod.ModBadgeRenderer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModBadgeRenderer.class)
public class ModBadgeRendererMixin {

  @Shadow(remap = false) protected int startX;
  @Shadow(remap = false) protected int startY;
  @Shadow(remap = false) protected int badgeMax;
  @Shadow(remap = false) protected Mod mod;

  @Inject(method = "draw", at = @At("HEAD"), cancellable = true, require = 0)
  private void modMenuFilter$replaceBadges(PoseStack poseStack, int mouseX,
                                           int mouseY, CallbackInfo ci) {
    if (!ConfigManager.showTagBadges) {
      return;
    }
    ci.cancel();

    try {
      String modId = mod.getId();
      List<ModTag> tags = TagDatabase.getTagsForMod(modId);
      boolean isFavorite = ConfigManager.isModFavorite(modId);
      if (tags.isEmpty() && !isFavorite) {
        return;
      }

      Font font = Minecraft.getInstance().font;
      int badgeX = startX;
      int badgeY = startY;

      if (isFavorite) {
        String star = "\u2605";
        int starWidth = font.width(star);
        if (badgeX + starWidth < badgeMax) {
          font.drawShadow(poseStack, star, badgeX, badgeY, 0xFFFFD700);
          badgeX += starWidth + 3;
        }
      }

      for (ModTag tag : tags) {
        String fullLabel = String.valueOf(tag.getDisplayName());
        String label = fullLabel;
        int textWidth = font.width(label);
        int totalWidth = textWidth + 6;

        if (ConfigManager.compactBadges || badgeX + totalWidth >= badgeMax) {
          label = fullLabel.substring(0, Math.min(3, fullLabel.length()))
              .toUpperCase();
          textWidth = font.width(label);
          totalWidth = textWidth + 6;
        }
        if (badgeX + totalWidth >= badgeMax) {
          break;
        }

        int outline = 0xFF000000 | modMenuFilter$darken(tag.getColor(), 0.55f);
        int fill = 0xFF000000 | modMenuFilter$darken(tag.getColor(), 0.35f);
        GuiComponent.fill(poseStack, badgeX + 1, badgeY - 1,
                          badgeX + totalWidth, badgeY, outline);
        GuiComponent.fill(poseStack, badgeX, badgeY, badgeX + 1,
                          badgeY + font.lineHeight, outline);
        GuiComponent.fill(poseStack, badgeX + 1, badgeY + font.lineHeight,
                          badgeX + totalWidth, badgeY + font.lineHeight + 1,
                          outline);
        GuiComponent.fill(poseStack, badgeX + totalWidth, badgeY,
                          badgeX + totalWidth + 1, badgeY + font.lineHeight,
                          outline);
        GuiComponent.fill(poseStack, badgeX + 1, badgeY,
                          badgeX + totalWidth, badgeY + font.lineHeight, fill);

        int textX = (int)(badgeX + 1 + (totalWidth - textWidth) / 2.0f);
        font.draw(poseStack, label, textX, badgeY + 1, 0xFFCACACA);
        badgeX += totalWidth + 3;
      }
    } catch (Exception ignored) {
    }
  }

  @Unique
  private static int modMenuFilter$darken(int rgb, float factor) {
    int red = (int)(((rgb >> 16) & 0xFF) * factor);
    int green = (int)(((rgb >> 8) & 0xFF) * factor);
    int blue = (int)((rgb & 0xFF) * factor);
    return (red << 16) | (green << 8) | blue;
  }
}
