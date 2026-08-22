package com.mtxCore.mod_menu_filter.client.mixin;

import com.mtxCore.mod_menu_filter.client.TagFilterScreen;
import com.terraformersmc.modmenu.gui.ModsScreen;
import com.terraformersmc.modmenu.gui.widget.ModListWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModsScreen.class)
public abstract class ModsScreenMixin extends Screen {

  @Shadow private boolean filterOptionsShown;
  @Shadow private int paneWidth;
  @Shadow private int filtersX;
  @Shadow private ModListWidget modList;

  @Unique private static final int MOD_LIST_Y_DEFAULT = 67;
  @Unique private static final int TAG_BUTTON_Y = 68;
  @Unique private static final int TAG_BUTTON_HEIGHT = 20;
  @Unique private Button modMenuFilter$tagButton;

  protected ModsScreenMixin(Component title) {
    super(title);
  }

  @Inject(method = "init", at = @At("TAIL"), require = 0)
  private void modMenuFilter$addTagButton(CallbackInfo ci) {
    int width = Math.max(80, paneWidth - filtersX - 2);
    modMenuFilter$tagButton =
        Button.builder(TagFilterScreen.summary(), button ->
            Minecraft.getInstance().setScreenAndShow(TagFilterScreen.create(
                this, () -> {
                  button.setMessage(TagFilterScreen.summary());
                  if (modList != null) {
                    modList.reloadFilters();
                  }
                })))
            .pos(filtersX, TAG_BUTTON_Y)
            .size(width, TAG_BUTTON_HEIGHT)
            .build();
    modMenuFilter$tagButton.visible = filterOptionsShown;
    this.addRenderableWidget(modMenuFilter$tagButton);

    if (filterOptionsShown) {
      modMenuFilter$pushListDown();
    }
  }

  @Inject(method = "setFilterOptionsShown", at = @At("TAIL"), require = 0)
  private void modMenuFilter$onFilterToggle(boolean shown, CallbackInfo ci) {
    if (modMenuFilter$tagButton != null) {
      modMenuFilter$tagButton.visible = shown;
    }
    if (shown) {
      modMenuFilter$pushListDown();
    } else {
      modMenuFilter$restoreList();
    }
  }

  @Unique
  private void modMenuFilter$pushListDown() {
    if (modList == null) {
      return;
    }
    int top = TAG_BUTTON_Y + TAG_BUTTON_HEIGHT + 4;
    modList.setRectangle(paneWidth, this.height - top - 36, 0, top);
  }

  @Unique
  private void modMenuFilter$restoreList() {
    if (modList == null) {
      return;
    }
    modList.setRectangle(paneWidth, this.height - MOD_LIST_Y_DEFAULT - 36,
                         0, MOD_LIST_Y_DEFAULT);
  }
}
