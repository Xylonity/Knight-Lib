package dev.xylonity.knightlib.client.screen.camera;

import com.mojang.blaze3d.platform.InputConstants;
import dev.xylonity.knightlib.api.util.KnightLibEasings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import static dev.xylonity.knightlib.client.screen.config.KnightLibConfigScreen.*;

/**
 * Camera editor additional params and color specs
 */
final class CameraEditorWidgets {

    static final int ACCENT = 0xF0E545;

    static final Icon ICON_PLAY = new Icon(
            "#....",
            "###..",
            "#####",
            "###..",
            "#...."
    );

    static final Icon ICON_UNDO = new Icon(
            "..#....",
            ".##....",
            "######.",
            ".##...#",
            "..#...#",
            "....##."
    );

    static final Icon ICON_REDO = ICON_UNDO.mirrored();

    static final Icon ICON_EYE = new Icon(
            "..#####..",
            ".#.....#.",
            "#...#...#",
            "#..###..#",
            "#...#...#",
            ".#.....#.",
            "..#####.."
    );

    static final Icon ICON_TRASH = new Icon(
            "..###..",
            "#######",
            ".#...#.",
            ".#.#.#.",
            ".#.#.#.",
            ".#...#.",
            ".#####."
    );

    /**
     * Names every easing by its family first
     */
    static String easingLabel(KnightLibEasings easing) {
        final String name = easing.name();
        if (!name.startsWith("EASE_")) {
            return prettify(name);
        }

        final String mode = easingMode(easing);
        return prettify(name.substring(5 + mode.length() + 1)) + " " + mode.toLowerCase(Locale.ROOT).replace('_', '-');
    }

    static String easingMode(KnightLibEasings easing) {
        final String name = easing.name();
        if (!name.startsWith("EASE_")) {
            return "";
        }

        return name.startsWith("EASE_IN_OUT_") ? "IN_OUT" : (name.startsWith("EASE_IN_") ? "IN" : "OUT");
    }

    static void drawCurve(GuiGraphics graphics, KnightLibEasings easing, int x, int y, int width, int height, int color) {
        final float[] values = new float[width];
        float low = 0f;
        float high = 1f;
        for (int i = 0; i < width; i++) {
            values[i] = easing.apply(i / (float) (width - 1));
            low = Math.min(low, values[i]);
            high = Math.max(high, values[i]);
        }

        int previous = -1;
        for (int i = 0; i < width; i++) {
            final int current = y + Math.round((high - values[i]) / (high - low) * (height - 1));
            final int from = previous < 0 ? current : previous + Integer.signum(current - previous);

            graphics.fill(x + i, Math.min(from, current), x + i + 1, Math.max(from, current) + 1, opaque(color));
            previous = current;
        }

    }

    private static int textY(int y, int height) {
        return y + (height - 9) / 2 + 1;
    }

    static class EditorButton extends AbstractWidget {

        @Nullable
        private final Icon icon;
        private final Runnable onPress;

        private boolean primary = false;
        private BooleanSupplier enabled = () -> true;
        private BooleanSupplier selected = () -> false;

        private float hoverAnim = 0f;
        private float pressAnim = 0f;

        EditorButton(int x, int y, int width, int height, @Nullable Icon icon, String label, Runnable onPress) {
            super(x, y, width, height, Component.literal(label));
            this.icon = icon;
            this.onPress = onPress;
        }

        EditorButton primary() {
            this.primary = true;
            return this;
        }

        EditorButton enabledWhen(BooleanSupplier enabled) {
            this.enabled = enabled;
            this.active = enabled.getAsBoolean();
            return this;
        }

        EditorButton selectedWhen(BooleanSupplier selected) {
            this.selected = selected;
            return this;
        }

        @Override
        public void onClick(double mx, double my) {
            pressAnim = 1f;
            onPress.run();
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mx, int my, float partialTick) {
            active = enabled.getAsBoolean();

            final boolean hovering = isHovered() && active;
            hoverAnim = approach(hoverAnim, hovering ? 1f : 0f, hovering ? 18f : 8f);
            pressAnim = approach(pressAnim, 0f, 9f);

            int face = mixRgb(FIELD, FIELD_HOVER, hoverAnim);
            int border = mixRgb(FIELD_BORDER, FIELD_BORDER_HOVER, hoverAnim);
            if (active && (primary || selected.getAsBoolean())) {
                face = mixRgb(mixRgb(SURFACE, ACCENT, primary ? 0.5f : 0.25f), ACCENT, 0.2f * hoverAnim);
                border = mixRgb(face, ACCENT, 0.35f);
            }

            face = mixRgb(face, BACKGROUND, 0.25f * pressAnim);
            frame(graphics, getX(), getY(), getX() + width, getY() + height, opaque(face), opaque(border), 1);

            final Font font = Minecraft.getInstance().font;
            final int color = opaque(!active ? TEXT_FAINT : (primary ? 0xFFFFFF : mixRgb(0xBCBCC2, 0xFFFFFF, hoverAnim)));

            final int textWidth = font.width(getMessage());
            final int iconWidth = icon == null ? 0 : icon.width + (textWidth > 0 ? 4 : 0);

            final int left = getX() + (width - iconWidth - textWidth + (textWidth > 0 ? 1 : 0)) / 2;
            if (icon != null) {
                icon.draw(graphics, left, getY() + (height - icon.height) / 2, color);
            }

            graphics.drawString(font, getMessage(), left + iconWidth, textY(getY(), height), color, false);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            ;;
        }

    }

    static class EditorToggle extends ToggleButton {

        private final Consumer<Boolean> onChange;

        EditorToggle(int x, int y, int width, int height, boolean initial, Consumer<Boolean> onChange) {
            super(x, y, width, height, initial, ACCENT);
            this.onChange = onChange;
        }

        @Override
        public void onClick(double mx, double my) {
            super.onClick(mx, my);
            onChange.accept(isToggled());
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mx, int my, float partialTick) {
            final float alpha = active ? 1f : 0.35f;
            beginFade(graphics, alpha);
            super.renderWidget(graphics, mx, my, partialTick);
            endFade(graphics, alpha);
        }

    }

    static class Segments extends AbstractWidget {

        private final String[] labels;
        private final IntSupplier current;
        private final IntConsumer onPick;

        Segments(int x, int y, int width, int height, String[] labels, IntSupplier current, IntConsumer onPick) {
            super(x, y, width, height, Component.empty());
            this.labels = labels;
            this.current = current;
            this.onPick = onPick;
        }

        private int cellLeft(int index) {
            return getX() + 1 + (width - 2) * index / labels.length;
        }

        @Override
        public void onClick(double mx, double my) {
            onPick.accept(Mth.clamp((int) ((mx - getX() - 1) * labels.length / (width - 2)), 0, labels.length - 1));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mx, int my, float partialTick) {
            final Font font = Minecraft.getInstance().font;
            frame(graphics, getX(), getY(), getX() + width, getY() + height, opaque(INPUT), opaque(INPUT_BORDER), 1);

            for (int i = 0; i < labels.length; i++) {
                final int left = cellLeft(i);
                final int right = cellLeft(i + 1);
                final boolean picked = i == current.getAsInt();
                final boolean hovered = isHovered() && mx >= left && mx < right;

                if (picked) {
                    frame(graphics, left, getY() + 1, right, getY() + height - 1, opaque(mixRgb(SURFACE, ACCENT, 0.25f)), opaque(mixRgb(SURFACE, ACCENT, 0.5f)), 1);
                }

                final int color = picked || hovered ? TEXT : TEXT_DIM;
                graphics.drawString(font, labels[i], left + (right - left - font.width(labels[i]) + 1) / 2, textY(getY(), height), opaque(color), false);
            }

        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            ;;
        }

    }

    static class NumberField extends AbstractWidget {

        private final DoubleSupplier getter;
        private final DoubleConsumer setter;
        private final double step;

        private String prefix = "";
        private int prefixColor = TEXT_MUTED;
        private String suffix = "";
        private double min = -3.0E7;
        private double max = 3.0E7;

        private boolean pressed = false;
        private boolean dragging = false;
        private double dragged = 0.0;
        private double dragStart = 0.0;
        private double cursorX;
        private double cursorY;

        private boolean editing = false;
        private boolean replacing = false;
        private String buffer = "";

        private float hoverAnim = 0f;

        NumberField(int x, int y, int width, int height, double step, DoubleSupplier getter, DoubleConsumer setter) {
            super(x, y, width, height, Component.empty());
            this.step = step;
            this.getter = getter;
            this.setter = setter;
        }

        NumberField prefix(String prefix, int color) {
            this.prefix = prefix;
            this.prefixColor = color;
            return this;
        }

        NumberField suffix(String suffix) {
            this.suffix = suffix;
            return this;
        }

        NumberField range(double min, double max) {
            this.min = min;
            this.max = max;
            return this;
        }

        boolean isEditing() {
            return editing;
        }

        private void set(double value) {
            final double stepped = step >= 1.0 ? Math.round(value) : value;
            setter.accept(Mth.clamp(stepped, min, max));
        }

        private String format(int decimals) {
            final double value = getter.getAsDouble();
            return step >= 1.0 ? String.valueOf(Math.round(value)) : String.format(Locale.ROOT, "%." + decimals + "f", value);
        }

        void beginEdit() {
            editing = true;
            replacing = true;
            buffer = format(2);
        }

        private void commitEdit() {
            editing = false;
            if (replacing) {
                return;
            }

            try {
                set(Double.parseDouble(buffer));
            }
            catch (NumberFormatException ignored) {
                ;;
            }

        }

        @Override
        public void onClick(double mx, double my) {
            pressed = !editing;
        }

        @Override
        protected void onDrag(double mx, double my, double dx, double dy) {
            if (!pressed) {
                return;
            }

            dragged += dx;
            if (!dragging && Math.abs(dragged) >= 2.0) {
                dragging = true;
                dragged = 0.0;
                dragStart = getter.getAsDouble();

                final MouseHandler mouse = Minecraft.getInstance().mouseHandler;
                cursorX = mouse.xpos();
                cursorY = mouse.ypos();
                InputConstants.grabOrReleaseMouse(Minecraft.getInstance().getWindow().getWindow(), GLFW.GLFW_CURSOR_DISABLED, cursorX, cursorY);
            }

            if (dragging) {
                set(dragStart + Math.round(dragged) * step);
            }

        }

        void release() {
            if (dragging) {
                InputConstants.grabOrReleaseMouse(Minecraft.getInstance().getWindow().getWindow(), GLFW.GLFW_CURSOR_NORMAL, cursorX, cursorY);
            }
            else if (pressed) {
                beginEdit();
            }

            pressed = false;
            dragging = false;
            dragged = 0.0;
        }

        @Override
        public boolean mouseScrolled(double mx, double my, double horizontalDelta, double delta) {
            if (!active || editing || !isMouseOver(mx, my)) {
                return false;
            }

            set(getter.getAsDouble() + Math.signum(delta) * step * 5);
            return true;
        }

        @Override
        public void setFocused(boolean focused) {
            super.setFocused(focused);

            if (!focused && editing) {
                commitEdit();
            }

        }

        @Override
        public boolean keyPressed(int key, int scancode, int modifiers) {
            if (!editing) {
                return false;
            }

            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                commitEdit();
            }
            else if (key == GLFW.GLFW_KEY_ESCAPE) {
                editing = false;
            }
            else if (key == GLFW.GLFW_KEY_BACKSPACE && !buffer.isEmpty()) {
                buffer = replacing ? "" : buffer.substring(0, buffer.length() - 1);
                replacing = false;
            }

            return true;
        }

        @Override
        public boolean charTyped(char c, int modifiers) {
            if (!editing) {
                return false;
            }

            if (Character.isDigit(c) || c == '-' || c == '.' || c == ',') {
                buffer = (replacing ? "" : buffer) + (c == ',' ? '.' : c);
                replacing = false;
            }

            return true;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mx, int my, float partialTick) {
            final Font font = Minecraft.getInstance().font;
            final int x0 = getX();
            final int y0 = getY();
            final int x1 = x0 + width;
            final int y1 = y0 + height;

            final boolean hovering = active && (isHovered() || dragging);
            hoverAnim = approach(hoverAnim, hovering ? 1f : 0f, hovering ? 16f : 8f);

            final int border = editing || dragging ? ACCENT : mixRgb(INPUT_BORDER, FIELD_BORDER_HOVER, hoverAnim);
            frame(graphics, x0, y0, x1, y1, opaque(mixRgb(INPUT, INPUT_HOVER, hoverAnim)), opaque(border), 1);

            final int y = textY(y0, height);
            final int left = x0 + 4 + (prefix.isEmpty() ? 0 : font.width(prefix) + 2);
            graphics.drawString(font, prefix, x0 + 4, y, opaque(active ? prefixColor : TEXT_FAINT), false);

            enableScissor(graphics, left - 1, y0 + 1, x1 - 1, y1 - 1);
            if (editing) {
                final int right = x1 - 5;
                final int start = right - font.width(buffer);
                if (replacing) {
                    graphics.fill(start - 1, y - 1, right, y + 8, opaque(mixRgb(INPUT, ACCENT, 0.35f)));
                }

                graphics.drawString(font, buffer, start, y, 0xFFFFFFFF, false);
                graphics.fill(right, y - 1, right + 1, y + 8, opaque(ACCENT));
            }
            else {
                final int suffixWidth = font.width(suffix);
                final String text = format(1);
                graphics.drawString(font, text, x1 - 3 - suffixWidth - font.width(text), y, opaque(active ? mixRgb(TEXT_LABEL, 0xFFFFFF, hoverAnim) : TEXT_FAINT), false);
                graphics.drawString(font, suffix, x1 - 3 - suffixWidth, y, opaque(active ? TEXT_MUTED : TEXT_FAINT), false);
            }

            graphics.disableScissor();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
            ;;
        }

    }

    static class EasingButton extends EditorButton {

        private final Supplier<KnightLibEasings> current;

        EasingButton(int x, int y, int width, int height, Supplier<KnightLibEasings> current, Runnable onPress) {
            super(x, y, width, height, null, "", onPress);
            this.current = current;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mx, int my, float partialTick) {
            super.renderWidget(graphics, mx, my, partialTick);

            final KnightLibEasings easing = current.get();
            drawCurve(graphics, easing, getX() + 5, getY() + 3, 22, height - 6, ACCENT);
            graphics.drawString(Minecraft.getInstance().font, easingLabel(easing), getX() + 33, textY(getY(), height), opaque(isHovered() ? 0xFFFFFF : 0xBCBCC2), false);
            ICON_CHEVRON_DOWN.draw(graphics, getX() + width - 10, getY() + (height - 3) / 2, opaque(TEXT_MUTED));
        }

    }

    static final class EasingPicker {

        private static final int CELL_WIDTH = 25;
        private static final int CELL_HEIGHT = 18;
        private static final int LABEL_WIDTH = 38;
        private static final int TITLE_HEIGHT = 15;
        private static final int INSET = 6;
        private static final String[] MODES = { "", "IN", "OUT", "IN_OUT" };
        private static final String[] MODE_LABELS = { "", "In", "Out", "In-out" };

        private record Cell(
                KnightLibEasings easing,
                int column,
                int row
        ) {
            ;;
        }

        private final List<Cell> cells = new ArrayList<>();
        private final Supplier<KnightLibEasings> current;
        private final Consumer<KnightLibEasings> onPick;

        private final int left;
        private final int top;
        private final int width;
        private final int height;

        EasingPicker(int right, int top, Supplier<KnightLibEasings> current, Consumer<KnightLibEasings> onPick) {
            this.current = current;
            this.onPick = onPick;

            final List<String> families = new ArrayList<>();
            int plain = 0;
            for (final KnightLibEasings easing : KnightLibEasings.values()) {
                final String mode = easingMode(easing);
                if (mode.isEmpty()) {
                    cells.add(new Cell(easing, plain++, 0));
                    continue;
                }

                final String family = easing.name().substring(5 + mode.length() + 1);
                if (!families.contains(family)) {
                    families.add(family);
                }

                cells.add(new Cell(easing, families.indexOf(family), List.of(MODES).indexOf(mode)));
            }

            this.width = INSET * 2 + LABEL_WIDTH + Math.max(plain, families.size()) * CELL_WIDTH;
            this.height = INSET + TITLE_HEIGHT + MODES.length * CELL_HEIGHT + INSET - 2;
            this.left = Math.max(4, right - width);
            this.top = top;
        }

        private int cellX(Cell cell) {
            return left + INSET + LABEL_WIDTH + cell.column() * CELL_WIDTH;
        }

        private int cellY(Cell cell) {
            return top + INSET + TITLE_HEIGHT + cell.row() * CELL_HEIGHT;
        }

        @Nullable
        private Cell cellAt(double mx, double my) {
            for (final Cell cell : cells) {
                if (mx >= cellX(cell) && mx < cellX(cell) + CELL_WIDTH && my >= cellY(cell) && my < cellY(cell) + CELL_HEIGHT) {
                    return cell;
                }

            }

            return null;
        }

        boolean mouseClicked(double mx, double my) {
            final Cell cell = cellAt(mx, my);
            if (cell != null) {
                onPick.accept(cell.easing());
                return false;
            }

            return mx >= left && mx < left + width && my >= top && my < top + height;
        }

        void render(GuiGraphics graphics, Font font, int mx, int my) {
            graphics.pose().pushPose();
            graphics.pose().translate(0f, 0f, 300f);
            frame(graphics, left, top, left + width, top + height, opaque(SURFACE), opaque(FIELD_BORDER_HOVER), 2);

            final Cell hovered = cellAt(mx, my);
            graphics.drawString(font, easingLabel(hovered != null ? hovered.easing() : current.get()), left + INSET + 2, top + INSET, opaque(TEXT), false);

            for (int i = 1; i < MODES.length; i++) {
                graphics.drawString(font, MODE_LABELS[i], left + INSET + 2, top + INSET + TITLE_HEIGHT + i * CELL_HEIGHT + 5, opaque(TEXT_MUTED), false);
            }

            for (final Cell cell : cells) {
                final int x = cellX(cell);
                final int y = cellY(cell);
                final boolean picked = cell.easing() == current.get();
                final boolean over = cell == hovered;

                final int fill = picked ? mixRgb(SURFACE, ACCENT, 0.2f) : (over ? FIELD_HOVER : ROW);
                final int border = picked ? mixRgb(SURFACE, ACCENT, 0.5f) : (over ? FIELD_BORDER_HOVER : SURFACE_BORDER);
                frame(graphics, x + 1, y + 1, x + CELL_WIDTH - 1, y + CELL_HEIGHT - 1, opaque(fill), opaque(border), 1);
                drawCurve(graphics, cell.easing(), x + 4, y + 4, CELL_WIDTH - 8, CELL_HEIGHT - 8, picked ? ACCENT : (over ? TEXT : TEXT_DIM));
            }

            graphics.pose().popPose();
        }

    }

}