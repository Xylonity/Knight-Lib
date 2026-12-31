package dev.xylonity.knightlib.client.screen.camera;

import dev.xylonity.knightlib.api.camera.path.impl.CameraEffect;
import dev.xylonity.knightlib.api.camera.path.impl.CameraPathSampler;
import dev.xylonity.knightlib.client.camera.editor.CameraEditorSession;
import dev.xylonity.knightlib.client.camera.editor.EditorEffect;
import dev.xylonity.knightlib.client.camera.editor.EditorKeyframe;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

import static dev.xylonity.knightlib.client.screen.camera.CameraEditorWidgets.ACCENT;
import static dev.xylonity.knightlib.client.screen.config.KnightLibConfigScreen.*;

/// Refactor from #CameraEditorScreen
final class CameraTimeline {

    private static final int RULER_HEIGHT = 12;
    private static final int CAMERA_HEIGHT = 18;
    private static final int LANE_HEIGHT = 11;
    private static final int INSET = 8;

    private static final CameraEffect[] LANES = { CameraEffect.FADE, CameraEffect.BLUR, CameraEffect.LETTERBOX };
    private static final String[] LANE_LABELS = { "Fade", "Blur", "Bars" };
    private static final int[] RULER_STEPS = { 5, 10, 20, 40, 100, 200, 400, 1000, 2400, 6000 };

    static final int HEIGHT = RULER_HEIGHT + CAMERA_HEIGHT + LANE_HEIGHT * LANES.length + 2;

    private static final int PLAYHEAD = 0x5FB6F5;
    private static final int DIAMOND = 4;

    private static final float MIN_SPAN = 20f;
    private static final int SNAP_PIXELS = 4;

    private enum Drag { NONE, PAN, PLAYHEAD, END, KEYFRAME, EFFECT, EFFECT_START, EFFECT_END }

    private final CameraEditorSession session;
    private final Runnable onSelectionChanged;
    private final Font font = Minecraft.getInstance().font;

    private int labelX;
    private int left;
    private int right;
    private int top;
    private int cameraY;
    private int lanesY;
    private int bottom;

    private float viewStart = 0f;
    private float viewSpan = 0f;

    private Drag drag = Drag.NONE;
    private int draggedKeyframe;
    @Nullable
    private EditorEffect draggedEffect;
    private float grabOffset = 0f;

    private long lastLaneClick = 0L;
    private int lastLane = -1;

    CameraTimeline(CameraEditorSession session, Runnable onSelectionChanged) {
        this.session = session;
        this.onSelectionChanged = onSelectionChanged;
    }

    void setBounds(int x, int y, int width) {
        labelX = x;
        left = x + 52;
        right = x + width;
        top = y;
        cameraY = top + 1 + RULER_HEIGHT;
        lanesY = cameraY + CAMERA_HEIGHT;
        bottom = top + HEIGHT;
    }

    boolean isDragging() {
        return drag != Drag.NONE;
    }

    private float fitSpan() {
        return Math.max(40f, session.endTicks() * 1.08f);
    }

    private float pixelsPerTick() {
        return (right - left - INSET * 2) / viewSpan;
    }

    private int xOf(float ticks) {
        return left + INSET + Math.round((ticks - viewStart) * pixelsPerTick());
    }

    private float timeAt(double x) {
        return Math.max(0f, viewStart + (float) (x - left - INSET) / pixelsPerTick());
    }

    private float arrivalOf(int index) {
        final CameraPathSampler sampler = session.sampler();
        return index <= 0 || sampler == null ? 0f : sampler.segmentStart(index) + sampler.keyframe(index).durationTicks();
    }

    float seenAt(int index) {
        final CameraPathSampler sampler = session.sampler();
        if (sampler == null || index <= 0 || index >= session.keyframeCount() - 1 || !sampler.chainedIntoPrevious(index + 1)) {
            return arrivalOf(index);
        }

        int first = index;
        while (sampler.chainedIntoPrevious(first)) {
            first--;
        }

        int last = index + 1;
        while (last < session.keyframeCount() - 1 && sampler.chainedIntoPrevious(last + 1)) {
            last++;
        }

        float closest = arrivalOf(index);
        double closestDistance = Double.MAX_VALUE;
        for (float ticks = arrivalOf(first - 1); ticks <= arrivalOf(last); ticks += 0.05f) {
            final double distance = sampler.sample(ticks).position().distanceToSqr(session.keyframes().get(index).position);
            if (distance < closestDistance) {
                closestDistance = distance;
                closest = ticks;
            }

        }

        return closest;
    }

    private int keyframeX(int index) {
        int stacked = 0;
        for (int i = index; i > 0 && session.keyframes().get(i).durationTicks <= 0; i--) {
            stacked++;
        }

        return xOf(arrivalOf(index)) + stacked * (DIAMOND * 2 + 1);
    }

    private int keyframeAt(double mouseX, double mouseY) {
        if (mouseY < cameraY || mouseY >= lanesY) {
            return -1;
        }

        int best = -1;
        double bestDistance = DIAMOND + 2;
        for (int i = 0; i < session.keyframeCount(); i++) {
            final double distance = Math.abs(mouseX - keyframeX(i) - 0.5);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }

        }

        return best;
    }

    private int laneAt(double mouseY) {
        return mouseY < lanesY || mouseY >= lanesY + LANE_HEIGHT * LANES.length ? -1 : (int) (mouseY - lanesY) / LANE_HEIGHT;
    }

    @Nullable
    private EditorEffect effectAt(double mouseX, double mouseY) {
        final int lane = laneAt(mouseY);
        if (lane < 0 || mouseX < left || mouseX >= right) {
            return null;
        }

        for (int i = session.effects().size() - 1; i >= 0; i--) {
            final EditorEffect effect = session.effects().get(i);
            if (effect.effect == LANES[lane] && mouseX >= xOf(effect.start) - 2 && mouseX <= xOf(effect.end) + 2) {
                return effect;
            }

        }

        return null;
    }

    private Drag effectGripAt(EditorEffect effect, double mouseX) {
        final int grip = Math.min(4, (xOf(effect.end) - xOf(effect.start)) / 3);
        if (mouseX <= xOf(effect.start) + grip) {
            return Drag.EFFECT_START;
        }

        return mouseX >= xOf(effect.end) - grip ? Drag.EFFECT_END : Drag.EFFECT;
    }

    private boolean isOverEnd(double mouseX, double mouseY) {
        return !session.isEmpty() && mouseY >= top && mouseY < cameraY && Math.abs(mouseX - xOf(session.endTicks())) <= 5;
    }

    private boolean isOverStrip(double mouseX, double mouseY) {
        return mouseX >= left && mouseX < right && mouseY >= top && mouseY < bottom;
    }

    void mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && isOverStrip(mouseX, mouseY)) {
            drag = Drag.PAN;
            return;
        }

        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || session.isEmpty()) {
            return;
        }

        final int lane = laneAt(mouseY);
        if (mouseX < left) {
            if (lane >= 0) {
                addEffect(lane, session.scrubTicks);
            }

            return;
        }

        if (!isOverStrip(mouseX, mouseY)) {
            return;
        }

        if (isOverEnd(mouseX, mouseY)) {
            begin(Drag.END, mouseX, session.endTicks());
            return;
        }

        final int keyframe = keyframeAt(mouseX, mouseY);
        if (keyframe >= 0) {
            session.select(keyframe);
            onSelectionChanged.run();

            draggedKeyframe = keyframe;
            begin(keyframe > 0 ? Drag.KEYFRAME : Drag.NONE, mouseX, arrivalOf(keyframe));
            return;
        }

        final EditorEffect effect = effectAt(mouseX, mouseY);
        if (effect != null) {
            session.selectEffect(effect);
            onSelectionChanged.run();

            draggedEffect = effect;
            final Drag grip = effectGripAt(effect, mouseX);
            begin(grip, mouseX, grip == Drag.EFFECT_END ? effect.end : effect.start);
            return;
        }

        if (lane >= 0) {
            final long now = Util.getMillis();
            if (lane == lastLane && now - lastLaneClick < 350L) {
                addEffect(lane, timeAt(mouseX));
                return;
            }

            lastLane = lane;
            lastLaneClick = now;
        }

        if (mouseY >= cameraY && (session.selectedKeyframe() != null || session.selectedEffect() != null)) {
            session.deselect();
            onSelectionChanged.run();
        }

        begin(Drag.PLAYHEAD, mouseX, timeAt(mouseX));
        mouseDragged(mouseX, 0.0);
    }

    private void addEffect(int lane, float ticks) {
        session.addEffect(LANES[lane], Math.round(ticks));
        onSelectionChanged.run();
    }

    private void begin(Drag drag, double mouseX, float grabbed) {
        this.drag = drag;
        this.grabOffset = timeAt(mouseX) - grabbed;
    }

    void mouseDragged(double mouseX, double dragX) {
        final float time = timeAt(mouseX) - grabOffset;
        final int end = session.endTicks();

        switch (drag) {
            case PAN -> pan((float) -dragX / pixelsPerTick());
            case PLAYHEAD -> session.scrubTicks = Mth.clamp(snap(time), 0, end);
            case END -> session.setEndTicks(snap(time));
            case KEYFRAME -> retime(draggedKeyframe, snap(time), Screen.hasShiftDown());
            case EFFECT -> {
                final int length = draggedEffect.length();
                final int byStart = snap(time);
                final int start = byStart != Math.round(time) ? byStart : snap(time + length) - length;

                draggedEffect.start = Mth.clamp(start, 0, Math.max(0, end - length));
                draggedEffect.end = draggedEffect.start + length;
            }
            case EFFECT_START -> draggedEffect.start = Mth.clamp(snap(time), 0, draggedEffect.end - 1);
            case EFFECT_END -> draggedEffect.end = Mth.clamp(snap(time), draggedEffect.start + 1, Math.max(draggedEffect.start + 1, end));
            default -> {
                ;;
            }

        }

    }

    void mouseReleased() {
        drag = Drag.NONE;
        draggedEffect = null;
    }

    void mouseScrolled(double mouseX, double delta) {
        if (drag != Drag.NONE) {
            return;
        }

        if (Screen.hasShiftDown()) {
            pan((float) -Math.signum(delta) * viewSpan * 0.1f);
            return;
        }

        final float span = (session.viewSpan > 0f ? session.viewSpan : fitSpan()) * (delta > 0 ? 0.8f : 1.25f);
        if (span >= fitSpan()) {
            session.viewSpan = 0f;
            session.viewStart = 0f;
            return;
        }

        final float anchor = timeAt(Mth.clamp(mouseX, left + INSET, right - INSET));
        session.viewSpan = Math.max(MIN_SPAN, span);
        session.viewStart = Math.max(0f, anchor - (anchor - viewStart) / viewSpan * session.viewSpan);
    }

    private void pan(float ticks) {
        if (session.viewSpan > 0f) {
            session.viewStart = Mth.clamp(session.viewStart + ticks, 0f, Math.max(0f, fitSpan() - session.viewSpan));
        }

    }

    private int snap(float time) {
        final List<Float> marks = new ArrayList<>();
        if (drag != Drag.PLAYHEAD) {
            marks.add(session.scrubTicks);
        }

        if (drag != Drag.KEYFRAME) {
            for (int i = 0; i < session.keyframeCount(); i++) {
                marks.add(arrivalOf(i));
            }

        }

        for (final EditorEffect effect : session.effects()) {
            if (effect != draggedEffect) {
                marks.add((float) effect.start);
                marks.add((float) effect.end);
            }

        }

        float best = time;
        float bestDistance = SNAP_PIXELS / pixelsPerTick();
        for (final float mark : marks) {
            if (Math.abs(mark - time) < bestDistance) {
                bestDistance = Math.abs(mark - time);
                best = mark;
            }

        }

        return Math.round(best);
    }

    private void retime(int index, int time, boolean push) {
        if (index <= 0 || index >= session.keyframeCount()) {
            return;
        }

        final EditorKeyframe keyframe = session.keyframes().get(index);
        final int previous = Math.round(arrivalOf(index - 1));

        if (push || index == session.keyframeCount() - 1) {
            keyframe.durationTicks = Math.max(0, time - previous);
        }
        else {
            final int next = Math.round(arrivalOf(index + 1));
            keyframe.durationTicks = Mth.clamp(time, previous, next) - previous;
            session.keyframes().get(index + 1).durationTicks = next - previous - keyframe.durationTicks;
        }

        session.markDirty();
    }

    private void updateView(int mouseX) {
        if (drag != Drag.NONE && drag != Drag.PAN) {
            final int past = Math.max(0, mouseX - right + INSET) - Math.max(0, left + INSET - mouseX);
            if (past != 0) {
                viewStart = Math.max(0f, viewStart + approach(0f, past, 6f) / pixelsPerTick());
                if (session.viewSpan > 0f) {
                    session.viewStart = viewStart;
                }

                mouseDragged(mouseX, 0.0);
            }

            return;
        }

        final float span = session.viewSpan > 0f ? session.viewSpan : fitSpan();
        final boolean first = viewSpan <= 0f;
        viewSpan = first ? span : approach(viewSpan, span, 18f);
        viewStart = first ? session.viewStart : approach(viewStart, session.viewStart, 18f);
    }

    void render(GuiGraphics graphics, int mouseX, int mouseY) {
        updateView(mouseX);

        final int lane = laneAt(mouseY);
        graphics.drawString(font, "Camera", labelX, cameraY + (CAMERA_HEIGHT - 8) / 2, opaque(TEXT_SOFT), false);
        for (int i = 0; i < LANES.length; i++) {
            final int y = lanesY + i * LANE_HEIGHT;
            final boolean hovered = i == lane && mouseX >= labelX && mouseX < left && !session.isEmpty() && drag == Drag.NONE;
            graphics.drawString(font, LANE_LABELS[i], labelX, y + 2, opaque(hovered ? TEXT : TEXT_DIM), false);
            ICON_PLUS.draw(graphics, left - 12, y + 3, opaque(hovered ? TEXT : TEXT_FAINT));
        }

        frame(graphics, left, top, right, bottom, opaque(INPUT), opaque(INPUT_BORDER), 1);

        if (session.isEmpty()) {
            final String hint = "Fly somewhere and press F to add the first keyframe";
            graphics.drawString(font, hint, (left + right - font.width(hint)) / 2, (top + bottom - 8) / 2, opaque(TEXT_DIM), false);
            return;
        }

        enableScissor(graphics, left + 1, top + 1, right - 1, bottom - 1);

        final int endX = xOf(session.endTicks());
        graphics.fill(xOf(0f), cameraY, endX, bottom - 1, opaque(ROW));

        renderRuler(graphics);
        for (int i = 0; i < LANES.length; i++) {
            graphics.fill(left, lanesY + i * LANE_HEIGHT - 1, right, lanesY + i * LANE_HEIGHT, opaque(SURFACE_BORDER));
        }

        final EditorEffect hoveredEffect = drag == Drag.NONE ? effectAt(mouseX, mouseY) : null;
        for (final EditorEffect effect : session.effects()) {
            renderEffect(graphics, effect, effect == hoveredEffect, mouseX);
        }

        renderKeyframes(graphics, drag == Drag.NONE ? keyframeAt(mouseX, mouseY) : -1);

        // End of the path
        final int endColor = opaque(drag == Drag.END || (drag == Drag.NONE && isOverEnd(mouseX, mouseY)) ? 0xFFFFFF : TEXT_DIM);
        graphics.fill(endX, top + 3, endX + 1, bottom - 1, endColor);
        rounded(graphics, endX - 2, top + 3, endX + 3, cameraY - 1, endColor, 1);

        // Playhead
        final int playheadX = xOf(Math.min(session.scrubTicks, session.endTicks()));
        graphics.fill(playheadX, top + 6, playheadX + 1, bottom - 1, opaque(PLAYHEAD));
        graphics.fill(playheadX - 3, top + 2, playheadX + 4, top + 7, opaque(PLAYHEAD));
        graphics.fill(playheadX - 2, top + 7, playheadX + 3, top + 8, opaque(PLAYHEAD));
        graphics.fill(playheadX - 1, top + 8, playheadX + 2, top + 9, opaque(PLAYHEAD));

        renderDragLabel(graphics);
        graphics.disableScissor();
    }

    private void renderRuler(GuiGraphics graphics) {
        int step = RULER_STEPS[RULER_STEPS.length - 1];
        for (int i = RULER_STEPS.length - 1; i >= 0 && RULER_STEPS[i] * pixelsPerTick() >= 40f; i--) {
            step = RULER_STEPS[i];
        }

        final int minor = Math.max(1, step / 5);
        for (int t = (int) (viewStart / step) * step; xOf(t) < right; t += minor) {
            final int x = xOf(t);
            final boolean major = t % step == 0;

            graphics.fill(x, cameraY - (major ? 4 : 2), x + 1, cameraY, opaque(major ? TEXT_FAINT : FIELD_BORDER));
            if (major) {
                graphics.fill(x, cameraY, x + 1, bottom - 1, opaque(SURFACE_BORDER));

                final String label = String.valueOf(t);
                if (x + 3 + font.width(label) < right) {
                    graphics.drawString(font, label, x + 3, top + 3, opaque(TEXT_MUTED), false);
                }

            }

        }

    }

    private void renderKeyframes(GuiGraphics graphics, int hovered) {
        final int y = cameraY + CAMERA_HEIGHT / 2 - 1;

        for (int i = 1; i < session.keyframeCount(); i++) {
            if (session.keyframes().get(i).durationTicks > 0) {
                graphics.fill(keyframeX(i - 1), y, keyframeX(i), y + 1, opaque(i == session.selectedIndex() ? ACCENT : FIELD_BORDER_HOVER));
            }

        }

        for (int i = 0; i < session.keyframeCount(); i++) {
            final int x = keyframeX(i);
            final int color = i == session.selectedIndex() ? ACCENT : (i == hovered ? 0xFFFFFF : 0xB8B8BF);

            renderDiamondShape(graphics, x, y, DIAMOND + 1, opaque(ROW));
            renderDiamondShape(graphics, x, y, DIAMOND, opaque(color));

            if (i < session.keyframeCount() - 1 && session.isChained(i + 1)) {
                renderDiamondShape(graphics, x, y, DIAMOND - 2, opaque(ROW));
            }

        }

    }

    private static void renderDiamondShape(GuiGraphics graphics, int x, int y, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            final int half = radius - Math.abs(dy);
            graphics.fill(x - half, y + dy, x + half + 1, y + dy + 1, color);
        }

    }

    private void renderEffect(GuiGraphics graphics, EditorEffect effect, boolean hovered, int mouseX) {
        int lane = 0;
        while (lane < LANES.length - 1 && LANES[lane] != effect.effect) {
            lane++;
        }

        final int x0 = xOf(effect.start);
        final int x1 = Math.max(x0 + 3, xOf(effect.end) + 1);
        final int y0 = lanesY + lane * LANE_HEIGHT;
        final int y1 = y0 + LANE_HEIGHT - 1;

        final boolean selected = effect == session.selectedEffect();
        final int border = selected ? ACCENT : (hovered ? 0xFFFFFF : 0x5A5A63);
        graphics.fill(x0, y0, x1, y1, opaque(FIELD));

        final int shape = opaque(selected ? mixRgb(FIELD, ACCENT, 0.45f) : 0x4A4A53);
        for (int x = x0 + 1; x < x1 - 1; x++) {
            final int height = Math.round(effect.mode.intensityAt((x - x0) / (float) (x1 - x0 - 1)) * (y1 - y0 - 2));
            graphics.fill(x, y1 - 1 - height, x + 1, y1 - 1, shape);
        }

        outline(graphics, x0, y0, x1, y1, opaque(border));

        if (hovered) {
            final Drag grip = effectGripAt(effect, mouseX);
            if (grip == Drag.EFFECT_START) {
                graphics.fill(x0, y0, x0 + 2, y1, 0xFFFFFFFF);
            }
            else if (grip == Drag.EFFECT_END) {
                graphics.fill(x1 - 2, y0, x1, y1, 0xFFFFFFFF);
            }

        }

    }

    private void renderDragLabel(GuiGraphics graphics) {
        final int tick = switch (drag) {
            case END -> session.endTicks();
            case KEYFRAME -> Math.round(arrivalOf(draggedKeyframe));
            case EFFECT, EFFECT_START -> draggedEffect.start;
            case EFFECT_END -> draggedEffect.end;
            default -> -1;
        };

        if (tick < 0) {
            return;
        }

        final String text = String.valueOf(tick);
        final int width = font.width(text) + 5;
        final int x = Mth.clamp(xOf(tick) - width / 2, left + 1, right - 1 - width);

        rounded(graphics, x, top + 1, x + width, cameraY - 1, opaque(ACCENT), 1);
        graphics.drawString(font, text, x + 3, top + 3, opaque(BACKGROUND), false);
    }

}
