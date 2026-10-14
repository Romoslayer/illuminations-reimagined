/*
 * Illuminations Reimagined - an unofficial continuation of Illuminations
 * Copyright (C) 2026 Romoslayer
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.illuminationsreimagined.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Minecraft 1.21.x settings screens: vanilla's options list there has no section headers (26.x added them), so this
 * adds full-width header rows and the screens look the same on every version.
 */
abstract class ConfigSubScreen extends OptionsSubScreen {
    protected HeaderedList headers;

    ConfigSubScreen(Screen lastScreen, Component title) {
        super(lastScreen, Minecraft.getInstance().options, title);
    }

    @Override
    protected void addContents() {
        this.headers = new HeaderedList(this.minecraft, this.width, this);
        this.list = this.layout.addToContents(this.headers);
        this.addOptions();
    }

    static final class HeaderedList extends OptionsList {
        private final Screen screen;

        HeaderedList(Minecraft minecraft, int width, OptionsSubScreen screen) {
            super(minecraft, width, screen);
            this.screen = screen;
        }

        /** A full-width section title, like 26.x's {@code OptionsList.addHeader}. */
        void addHeader(Component title) {
            StringWidget header = new StringWidget(310, 25, title, this.minecraft.font).alignCenter();
            this.addEntry(Entry.big(List.of(header), this.screen));
        }
    }
}
