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
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.OptionsSubScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Minecraft 1.20.x settings screens. Vanilla's options list there takes only option rows, so this screen has its own
 * list with full-width section headers and plain buttons, laid out like 26.x's and 1.21.x's screens.
 */
abstract class ConfigSubScreen extends OptionsSubScreen {
    protected ConfigList list;

    ConfigSubScreen(Screen lastScreen, Component title) {
        super(lastScreen, Minecraft.getInstance().options, title);
    }

    @Override
    protected void init() {
        this.list = new ConfigList(this.minecraft, this.width, this.height);
        this.addOptions();
        this.addWidget(this.list);
        this.addFooter();
    }

    protected abstract void addOptions();

    protected void addFooter() {
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
                .bounds(this.width / 2 - 100, this.height - 27, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        this.list.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 20, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    /** Rows of one or two widgets, or a full-width header (the same sizes as vanilla's options list). */
    static final class ConfigList extends ContainerObjectSelectionList<ConfigList.Row> {
        ConfigList(Minecraft minecraft, int width, int height) {
            super(minecraft, width, height, 32, height - 32, 25);
            this.centerListVertically = false;
        }

        void addHeader(Component title) {
            this.addEntry(new Row(List.of(new StringWidget(310, 20, title, this.minecraft.font).alignCenter())));
        }

        void addBig(OptionInstance<?> option) {
            this.addEntry(new Row(List.of(option.createButton(this.minecraft.options, 0, 0, 310))));
        }

        /** Options two to a row, as vanilla's {@code addSmall}. */
        void addSmall(OptionInstance<?>... options) {
            for (int i = 0; i < options.length; i += 2) {
                AbstractWidget left = options[i].createButton(this.minecraft.options, 0, 0, 150);
                AbstractWidget right = i + 1 < options.length ? options[i + 1].createButton(this.minecraft.options, 0, 0, 150) : null;
                this.addSmall(left, right);
            }
        }

        void addSmall(AbstractWidget left, @Nullable AbstractWidget right) {
            List<AbstractWidget> widgets = new ArrayList<>();
            widgets.add(left);
            if (right != null) {
                widgets.add(right);
            }
            this.addEntry(new Row(widgets));
        }

        @Override
        public int getRowWidth() {
            return 400;
        }

        @Override
        protected int getScrollbarPosition() {
            return super.getScrollbarPosition() + 32;
        }

        static final class Row extends ContainerObjectSelectionList.Entry<Row> {
            private final List<AbstractWidget> widgets;

            Row(List<AbstractWidget> widgets) {
                this.widgets = widgets;
            }

            @Override
            public void render(GuiGraphics graphics, int index, int top, int left, int width, int height, int mouseX, int mouseY,
                               boolean hovered, float partialTick) {
                int x = Minecraft.getInstance().screen.width / 2 - 155;
                for (AbstractWidget widget : this.widgets) {
                    widget.setPosition(x, top);
                    widget.render(graphics, mouseX, mouseY, partialTick);
                    x += 160;
                }
            }

            @Override
            public List<? extends GuiEventListener> children() {
                return this.widgets;
            }

            @Override
            public List<? extends NarratableEntry> narratables() {
                return this.widgets;
            }
        }
    }
}
