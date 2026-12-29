package com.vsc.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Mod Menu 集成：在模组菜单里给 Vehicle Speed Control 显示「配置」按钮。
 */
public final class VscModMenu implements ModMenuApi {

    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return VscConfigScreen::new;
    }
}