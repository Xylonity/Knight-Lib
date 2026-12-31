package dev.xylonity.knightlib.client.screen.camera;

import com.mojang.blaze3d.platform.InputConstants;
import dev.xylonity.knightlib.api.camera.path.impl.CameraPathSampler;
import dev.xylonity.knightlib.api.camera.path.impl.EffectMode;
import dev.xylonity.knightlib.api.util.KnightLibMath;
import dev.xylonity.knightlib.client.camera.editor.CameraEditorSession;
import dev.xylonity.knightlib.client.camera.editor.CameraPathEditor;
import dev.xylonity.knightlib.client.camera.editor.EditorEffect;
import dev.xylonity.knightlib.client.camera.editor.EditorFreeCamera;
import dev.xylonity.knightlib.client.camera.editor.EditorKeyframe;
import dev.xylonity.knightlib.client.camera.editor.EditorPathRenderer;
import dev.xylonity.knightlib.client.event.KnightLibClientEvents;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import static dev.xylonity.knightlib.client.screen.camera.CameraEditorWidgets.*;
import static dev.xylonity.knightlib.client.screen.config.KnightLibConfigScreen.*;

/**
 * The campath editor screen
 */
public class CameraEditorScreen extends Screen {

    private static final int MARGIN = 6;
    private static final int TOOLBAR_HEIGHT = 16;
    private static final int TOGGLE_WIDTH = 28;

    private static final String HELP = String.join("\n",
            "Right click\tlook around",
            "WASD, Space, Shift\tfly (faster with Ctrl)",
            "Scroll\tfly speed, zoom over the timeline",
            "F\tadd a keyframe where you are",
            "Left, Right\tselect another keyframe",
            "Ctrl+Left, Right\tmove it along the path",
            "C\tchain with the previous keyframe",
            "V\tlook through the path",
            "Del\tdelete the selection",
            "Ctrl+Z, Ctrl+Y\tundo and redo",
            "Shift+drag a keyframe\tpush the ones after it",
            "Alt+drag a handle\tunlink both handles"
    );

    private final CameraEditorSession session = CameraPathEditor.session();
    private final CameraTimeline timeline = new CameraTimeline(session, this::selectionChanged);

    private int dockTop;
    private int timeX;
    private int panelLeft;
    private int panelRight;
    private int panelBottom;
    private int rowHeight;
    private int nextRowY;

    private String panelTitle = "";
    private final List<Label> labels = new ArrayList<>();
    private final List<Tip> tips = new ArrayList<>();

    @Nullable
    private EasingPicker picker;

    @Nullable
    private Tip hoveredTip;
    private long tipHoveredAt = 0L;
    private long copiedAt = 0L;
    private long speedChangedAt = 0L;

    // Viewport drag state
    @Nullable
    private EditorPathRenderer.PickKind dragKind;
    private int dragIndex;
    private Vec3 dragPlanePoint = Vec3.ZERO;
    private Vec3 dragPlaneNormal = Vec3.ZERO;
    private Vec3 dragOffset = Vec3.ZERO;

    // Gizmo drag state
    private Vec3 dragAxis = Vec3.ZERO;
    private Vec3 dragStartPosition = Vec3.ZERO;
    private double dragGrabScalar = 0.0;
    private float dragStartAngle = 0f;
    private float dragStartYaw = 0f;
    private float dragStartPitch = 0f;

    // RMB
    private boolean looking = false;
    private double lookStartX;
    private double lookStartY;

    private boolean keyForward;
    private boolean keyBack;
    private boolean keyLeft;
    private boolean keyRight;
    private boolean keyUp;
    private boolean keyDown;

    public CameraEditorScreen() {
        super(Component.literal("Camera Path Editor"));
        resetFrameClock();
    }

    @Override
    protected void init() {
        labels.clear();
        tips.clear();
        picker = null;

        dockTop = height - (TOOLBAR_HEIGHT + CameraTimeline.HEIGHT + 13);
        panelRight = width - MARGIN;
        panelLeft = panelRight - 164;
        rowHeight = Mth.clamp((dockTop - MARGIN * 2 - 5) / 8, 13, 17);

        timeline.setBounds(MARGIN, dockTop + TOOLBAR_HEIGHT + 8, width - MARGIN * 2);

        initToolbar();
        initPanel();
    }

    private void initToolbar() {
        final int y = dockTop + 4;

        int x = MARGIN;
        add(new EditorButton(x, y, 46, TOOLBAR_HEIGHT, ICON_PLAY, "Play", CameraPathEditor::preview).primary().enabledWhen(() -> !session.isEmpty()), "Play the path" + shortcut(KnightLibClientEvents.campathPreviewKey()));
        x += 50;
        add(new EditorButton(x, y, 68, TOOLBAR_HEIGHT, ICON_PLUS, "Keyframe", this::addKeyframeAtView), "Add a keyframe where you are (F)");
        x += 78;
        add(new EditorButton(x, y, 18, TOOLBAR_HEIGHT, ICON_UNDO, "", this::undo).enabledWhen(session::canUndo), "Undo (Ctrl+Z)");
        x += 20;
        add(new EditorButton(x, y, 18, TOOLBAR_HEIGHT, ICON_REDO, "", this::redo).enabledWhen(session::canRedo), "Redo (Ctrl+Y)");
        timeX = x + 28;

        x = width - MARGIN - 16;
        add(new EditorButton(x, y, 16, TOOLBAR_HEIGHT, null, "?", () -> { ;; }), HELP);
        x -= 66;
        add(new EditorButton(x, y, 62, TOOLBAR_HEIGHT, null, "Copy code", this::copyCode).enabledWhen(() -> !session.isEmpty()), "Copy the code that builds this path");
        x -= 24;
        add(new EditorButton(x, y, 20, TOOLBAR_HEIGHT, ICON_EYE, "", this::toggleLookThrough).enabledWhen(() -> !session.isEmpty()).selectedWhen(CameraPathEditor::isLookingThrough), "Look through the path at the playhead (V)");
    }

    private void initPanel() {
        nextRowY = MARGIN + 4;

        final EditorKeyframe keyframe = session.selectedKeyframe();
        final EditorEffect effect = session.selectedEffect();
        if (keyframe != null) {
            initKeyframePanel(keyframe);
        }
        else if (effect != null) {
            initEffectPanel(effect);
        }
        else {
            initPathPanel();
        }

        panelBottom = nextRowY + 1;
    }

    private void initKeyframePanel(EditorKeyframe keyframe) {
        final int index = session.selectedIndex();
        final int left = panelLeft + 6;
        final int right = panelRight - 6;
        final int control = rowHeight - 3;

        panelTitle = "Keyframe " + (index + 1) + " of " + session.keyframeCount();

        int y = nextRow();
        add(new EditorButton(right - 30, y, 14, control, ICON_CHEVRON_LEFT, "", () -> selectNext(-1)).enabledWhen(() -> index > 0), "Previous keyframe (Left)");
        add(new EditorButton(right - 14, y, 14, control, ICON_CHEVRON_RIGHT, "", () -> selectNext(1)).enabledWhen(() -> index < session.keyframeCount() - 1), "Next keyframe (Right)");

        final boolean traveled = index > 0 || session.fromCurrentCamera;
        y = labeledRow("Duration", "Ticks it takes to get here from the previous keyframe, 0 cuts straight to it", traveled);
        add(new NumberField(right - 66, y, 66, control, 1.0, () -> keyframe.durationTicks, value -> {
            keyframe.durationTicks = (int) value;
            session.markDirty();
        }).range(0, 100000).suffix(" ticks")).active = traveled;

        y = nextRow();
        add(new EasingButton(left, y, right - left, control, () -> session.easingOf(index), () -> openPicker(index)), "How the camera speeds up and slows down on its way here, chained keyframes share it");

        final boolean chainable = session.canChain(index);
        y = labeledRow("Chain with previous", "Goes through the previous keyframe without slowing down (C)", chainable);
        add(new EditorToggle(right - TOGGLE_WIDTH, y, TOGGLE_WIDTH, control, chainable && keyframe.chained, value -> {
            keyframe.chained = value;
            session.markDirty();
        })).active = chainable;

        y = nextRow();
        final int third = (right - left - 4) / 3;
        add(new NumberField(left, y, third, control, 0.05, () -> keyframe.position.x, value -> move(keyframe, new Vec3(value, keyframe.position.y, keyframe.position.z))).prefix("X", 0xF0565E));
        add(new NumberField(left + third + 2, y, third, control, 0.05, () -> keyframe.position.y, value -> move(keyframe, new Vec3(keyframe.position.x, value, keyframe.position.z))).prefix("Y", 0x74DC68));
        add(new NumberField(right - third, y, third, control, 0.05, () -> keyframe.position.z, value -> move(keyframe, new Vec3(keyframe.position.x, keyframe.position.y, value))).prefix("Z", 0x6A98FA));

        y = nextRow();
        final int half = (right - left - 2) / 2;
        add(new NumberField(left, y, half, control, 0.5, () -> keyframe.yaw, value -> {
            keyframe.yaw = Mth.wrapDegrees((float) value);
            session.markDirty();
        }).prefix("Yaw", TEXT_MUTED));
        add(new NumberField(right - half, y, half, control, 0.5, () -> keyframe.pitch, value -> {
            keyframe.pitch = (float) value;
            session.markDirty();
        }).range(-90, 90).prefix("Pitch", TEXT_MUTED));

        y = labeledRow("Link handles", "Dragging a handle of the curve moves the other one too", session.smoothPosition);
        add(new EditorButton(right - TOGGLE_WIDTH - 36, y, 34, control, null, "Reset", () -> {
            keyframe.resetTangents();
            session.markDirty();
        }).enabledWhen(() -> session.smoothPosition && keyframe.hasCustomTangents()), "Go back to the automatic curve");
        add(new EditorToggle(right - TOGGLE_WIDTH, y, TOGGLE_WIDTH, control, keyframe.linkedHandles, value -> keyframe.linkedHandles = value)).active = session.smoothPosition;

        y = nextRow();
        add(new EditorButton(left, y, 72, control, null, "Set to view", () -> {
            CameraPathEditor.stopLookingThrough();
            keyframe.yaw = freeCamera().yaw();
            keyframe.pitch = freeCamera().pitch();
            move(keyframe, freeCamera().position());
        }), "Move this keyframe to where you are");
        add(new EditorButton(left + 74, y, 56, control, null, "Go to", () -> {
            CameraPathEditor.stopLookingThrough();
            freeCamera().moveTo(keyframe.position.subtract(Vec3.directionFromRotation(keyframe.pitch, keyframe.yaw).scale(3.0)));
            freeCamera().setRotation(keyframe.yaw, keyframe.pitch);
        }), "Fly right behind this keyframe");
        add(new EditorButton(right - 20, y, 20, control, ICON_TRASH, "", this::removeSelected), "Delete (Del)");
    }

    private void initEffectPanel(EditorEffect effect) {
        final int left = panelLeft + 6;
        final int right = panelRight - 6;
        final int half = (right - left - 2) / 2;
        final int control = rowHeight - 3;

        panelTitle = switch (effect.effect) {
            case FADE -> "Fade to black";
            case BLUR -> "Blur";
            case LETTERBOX -> "Black bars";
        };

        int y = nextRow();
        add(new EditorButton(right - 20, y, 20, control, ICON_TRASH, "", this::removeSelected), "Delete (Del)");

        y = nextRow();
        add(new NumberField(left, y, half, control, 1.0, () -> effect.start, value -> effect.start = Math.min((int) value, effect.end - 1)).range(0, 100000).prefix("Start", TEXT_MUTED));
        add(new NumberField(right - half, y, half, control, 1.0, () -> effect.end, value -> effect.end = Math.max((int) value, effect.start + 1)).range(1, 100000).prefix("End", TEXT_MUTED));

        y = nextRow();
        final String[] modes = Arrays.stream(EffectMode.values()).map(mode -> prettify(mode.name())).toArray(String[]::new);
        add(new Segments(left, y, right - left, control, modes, () -> effect.mode.ordinal(), index -> effect.mode = EffectMode.values()[index]),
                "In\tstarts at full strength and goes away\nOut\tbuilds up\nFull\tbuilds up and goes away\nHold\tfull strength all the time");
    }

    private void initPathPanel() {
        final int right = panelRight - 6;
        final int control = rowHeight - 3;
        final boolean placed = !session.isEmpty();

        panelTitle = "Path";

        int y = nextRow();
        add(new EditorButton(right - 38, y, 38, control, null, "Clear", () -> {
            CameraPathEditor.stopLookingThrough();
            session.clear();
            selectionChanged();
        }).enabledWhen(() -> !session.isEmpty()), "Delete everything");

        y = labeledRow("Smooth curve", "Curves through the keyframes instead of going straight from one to the next", true);
        add(new EditorToggle(right - TOGGLE_WIDTH, y, TOGGLE_WIDTH, control, session.smoothPosition, value -> {
            session.smoothPosition = value;
            session.markDirty();
        }));

        y = labeledRow("Start from the player", "Travels from the view of the player to the first keyframe", true);
        add(new EditorToggle(right - TOGGLE_WIDTH, y, TOGGLE_WIDTH, control, session.fromCurrentCamera, value -> session.fromCurrentCamera = value));

        y = labeledRow("Return to the player", "Travels back to the view of the player at the end", true);
        add(new EditorToggle(right - TOGGLE_WIDTH, y, TOGGLE_WIDTH, control, session.returnToPlayer, value -> session.returnToPlayer = value));

        y = labeledRow("Black bars", "Cinematic bars during the whole path", true);
        add(new EditorToggle(right - TOGGLE_WIDTH, y, TOGGLE_WIDTH, control, session.letterbox, value -> session.letterbox = value));

        y = labeledRow("Wait at the end", "Ticks the camera rests on the last keyframe, like dragging the end of the timeline", placed);
        add(new NumberField(right - 58, y, 58, control, 1.0, session::holdTicks, value -> session.setEndTicks(session.travelTicks() + (int) value)).range(0, 100000).suffix(" ticks")).active = placed;
    }

    private int nextRow() {
        final int y = nextRowY;
        nextRowY += rowHeight;
        return y;
    }

    private int labeledRow(String text, String tip, boolean active) {
        final int y = nextRow();
        labels.add(new Label(text, y, active));
        tips.add(new Tip(panelLeft + 1, y, panelRight - 1, y + rowHeight, tip));
        return y;
    }

    private <T extends AbstractWidget> T add(T widget) {
        return addRenderableWidget(widget);
    }

    private void add(AbstractWidget widget, String tip) {
        addRenderableWidget(widget);

        tips.add(0, new Tip(widget.getX(), widget.getY(), widget.getX() + widget.getWidth(), widget.getY() + widget.getHeight(), tip));
    }

    private static String shortcut(@Nullable KeyMapping key) {
        return key == null ? "" : " (" + key.getTranslatedKeyMessage().getString() + ")";
    }

    private boolean isOverPanel(double mouseX, double mouseY) {
        return mouseX >= panelLeft && mouseX < panelRight && mouseY >= MARGIN && mouseY < panelBottom;
    }

    private boolean isOverViewport(double mouseX, double mouseY) {
        return mouseY < dockTop && !isOverPanel(mouseX, mouseY);
    }

    private void openPicker(int index) {
        picker = new EasingPicker(panelLeft - 4, MARGIN, () -> session.easingOf(index), easing -> session.setEasing(index, easing));
    }

    private void move(EditorKeyframe keyframe, Vec3 position) {
        keyframe.position = position;
        session.markDirty();
    }

    private void selectionChanged() {
        if (CameraPathEditor.isLookingThrough() && session.selectedKeyframe() != null) {
            session.scrubTicks = timeline.seenAt(session.selectedIndex());
        }

        rebuildWidgets();
    }

    private void selectNext(int direction) {
        final int from = session.selectedIndex() < 0 && direction < 0 ? session.keyframeCount() : session.selectedIndex();
        session.select(from + direction);
        selectionChanged();
    }

    private void removeSelected() {
        session.removeSelected();
        selectionChanged();
    }

    private void undo() {
        session.undo();
        selectionChanged();
    }

    private void redo() {
        session.redo();
        selectionChanged();
    }

    private void addKeyframeAtView() {
        CameraPathEditor.stopLookingThrough();
        session.addKeyframe(freeCamera().position(), freeCamera().yaw(), freeCamera().pitch());
        selectionChanged();
    }

    private void toggleLookThrough() {
        if (CameraPathEditor.isLookingThrough()) {
            CameraPathEditor.stopLookingThrough();
        }
        else {
            CameraPathEditor.lookThrough();
        }

    }

    private void copyCode() {
        if (!session.isEmpty()) {
            minecraft.keyboardHandler.setClipboard(session.toCode());
            copiedAt = Util.getMillis();
        }

    }

    private EditorFreeCamera freeCamera() {
        return CameraPathEditor.freeCamera();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (picker != null) {
            if (!picker.mouseClicked(mouseX, mouseY)) {
                picker = null;
            }

            return true;
        }

        if (getFocused() instanceof NumberField field && !field.isMouseOver(mouseX, mouseY)) {
            setFocused(null);
        }

        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (mouseY >= dockTop) {
            timeline.mouseClicked(mouseX, mouseY, button);
            return true;
        }

        if (isOverPanel(mouseX, mouseY)) {
            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            final EditorPathRenderer.PickResult result = EditorPathRenderer.pick(session, mouseX, mouseY);
            if (result == null) {
                if (session.selectedKeyframe() != null || session.selectedEffect() != null) {
                    session.deselect();
                    selectionChanged();
                }

                return true;
            }

            if (result.kind() == EditorPathRenderer.PickKind.KEYFRAME && result.index() != session.selectedIndex()) {
                session.select(result.index());
                selectionChanged();
                return true;
            }

            beginDrag(result, mouseX, mouseY);
            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            beginLook();
            return true;
        }

        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (looking && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            final double scale = minecraft.getWindow().getGuiScale();
            freeCamera().look(dragX * scale, dragY * scale);
            return true;
        }

        if (timeline.isDragging()) {
            timeline.mouseDragged(mouseX, dragX);
            return true;
        }

        if (dragKind != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (isGizmoDrag()) {
                dragGizmo(mouseX, mouseY);
                return true;
            }

            final EditorPathRenderer.PickRay ray = EditorPathRenderer.pickRay(mouseX, mouseY);
            if (ray != null) {
                final Vec3 hit = EditorPathRenderer.intersectPlane(ray, dragPlanePoint, dragPlaneNormal);
                if (hit != null) {
                    applyDrag(hit.add(dragOffset));
                }

            }

            return true;
        }

        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && looking) {
            endLook();
            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragKind = null;
            if (getFocused() instanceof NumberField field) {
                field.release();
            }

        }

        timeline.mouseReleased();
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalDelta, double delta) {
        if (picker != null || (dragKind != null && isGizmoDrag())) {
            return true;
        }

        if (dragKind != null) {
            final double step = Math.max(0.25, dragPlanePoint.distanceTo(freeCamera().position()) * 0.06);
            final Vec3 shift = dragPlaneNormal.scale(-delta * step);

            final Vec3 current = currentDragPosition();
            if (current != null) {
                dragPlanePoint = dragPlanePoint.add(shift);
                dragOffset = dragOffset.add(shift);
                applyDrag(current.add(shift));
            }

            return true;
        }

        if (!looking) {
            if (super.mouseScrolled(mouseX, mouseY, horizontalDelta, delta)) {
                return true;
            }

            if (mouseY >= dockTop) {
                timeline.mouseScrolled(mouseX, delta);
                return true;
            }

            if (isOverPanel(mouseX, mouseY)) {
                return true;
            }

            final EditorPathRenderer.PickResult hover = EditorPathRenderer.pick(session, mouseX, mouseY);
            if (hover != null && (hover.kind() == EditorPathRenderer.PickKind.HANDLE_IN || hover.kind() == EditorPathRenderer.PickKind.HANDLE_OUT)) {
                scaleHoveredTangent(hover, delta > 0 ? 1.15 : 1 / 1.15);
                return true;
            }

        }

        freeCamera().adjustSpeed((int) Math.signum(delta));
        speedChangedAt = Util.getMillis();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (picker != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                picker = null;
            }

            return true;
        }

        if (getFocused() instanceof NumberField field && field.isEditing()) {
            if (keyCode == GLFW.GLFW_KEY_TAB) {
                editNextField(field, hasShiftDown() ? -1 : 1);
                return true;
            }

            return field.keyPressed(keyCode, scanCode, modifiers);
        }

        if (KnightLibClientEvents.campathEditorKey() != null && KnightLibClientEvents.campathEditorKey().matches(keyCode, scanCode)) {
            CameraPathEditor.close();
            return true;
        }

        if (KnightLibClientEvents.campathPreviewKey() != null && KnightLibClientEvents.campathPreviewKey().matches(keyCode, scanCode)) {
            CameraPathEditor.preview();
            return true;
        }

        if (setFlyKey(keyCode, true)) {
            return true;
        }

        if (isDraggingAnything()) {
            return true;
        }

        if (hasControlDown()) {
            switch (keyCode) {
                case GLFW.GLFW_KEY_Z -> {
                    if (hasShiftDown()) {
                        redo();
                    }
                    else {
                        undo();
                    }

                    return true;
                }
                case GLFW.GLFW_KEY_Y -> {
                    redo();
                    return true;
                }
                case GLFW.GLFW_KEY_C -> {
                    copyCode();
                    return true;
                }
                case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT -> {
                    session.moveSelected(keyCode == GLFW.GLFW_KEY_RIGHT ? 1 : -1);
                    selectionChanged();
                    return true;
                }

            }

        }

        switch (keyCode) {
            case GLFW.GLFW_KEY_F -> {
                addKeyframeAtView();
                return true;
            }
            case GLFW.GLFW_KEY_C -> {
                final EditorKeyframe keyframe = session.selectedKeyframe();
                if (keyframe != null && session.canChain(session.selectedIndex())) {
                    keyframe.chained = !keyframe.chained;
                    session.markDirty();
                    selectionChanged();
                }

                return true;
            }
            case GLFW.GLFW_KEY_V -> {
                toggleLookThrough();
                return true;
            }
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT -> {
                selectNext(keyCode == GLFW.GLFW_KEY_RIGHT ? 1 : -1);
                return true;
            }
            case GLFW.GLFW_KEY_DELETE -> {
                removeSelected();
                return true;
            }

        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        return setFlyKey(keyCode, false) || super.keyReleased(keyCode, scanCode, modifiers);
    }

    private boolean setFlyKey(int keyCode, boolean down) {
        switch (keyCode) {
            case GLFW.GLFW_KEY_W -> keyForward = down;
            case GLFW.GLFW_KEY_S -> keyBack = down;
            case GLFW.GLFW_KEY_A -> keyLeft = down;
            case GLFW.GLFW_KEY_D -> keyRight = down;
            case GLFW.GLFW_KEY_SPACE -> keyUp = down;
            case GLFW.GLFW_KEY_LEFT_SHIFT -> keyDown = down;
            default -> {
                return false;
            }

        }

        return true;
    }

    private void editNextField(NumberField current, int step) {
        final List<NumberField> fields = children().stream().filter(child -> child instanceof NumberField field && field.active).map(child -> (NumberField) child).toList();
        final NumberField next = fields.get(Math.floorMod(fields.indexOf(current) + step, fields.size()));
        setFocused(null);
        setFocused(next);
        next.beginEdit();
    }

    private boolean isDraggingAnything() {
        return isDragging() || timeline.isDragging() || dragKind != null;
    }

    @Override
    public void tick() {
        final boolean down = keyDown && !timeline.isDragging();
        if (keyForward || keyBack || keyLeft || keyRight || keyUp || down) {
            CameraPathEditor.stopLookingThrough();
        }

        freeCamera().setInput(keyForward, keyBack, keyLeft, keyRight, keyUp, down, hasControlDown());

        if (!isDraggingAnything()) {
            session.recordChanges();
        }

    }

    private void beginDrag(EditorPathRenderer.PickResult result, double mouseX, double mouseY) {
        dragKind = result.kind();
        dragIndex = result.index();
        dragPlanePoint = result.position();
        dragPlaneNormal = freeCamera().lookDirection().scale(-1);
        dragOffset = Vec3.ZERO;

        final EditorPathRenderer.PickRay ray = EditorPathRenderer.pickRay(mouseX, mouseY);
        if (ray == null) {
            dragKind = null;
            return;
        }

        final EditorKeyframe keyframe = (dragIndex >= 0 && dragIndex < session.keyframeCount()) ? session.keyframes().get(dragIndex) : null;

        switch (result.kind()) {
            case AXIS_X, AXIS_Y, AXIS_Z -> {
                if (keyframe == null) {
                    dragKind = null;
                    return;
                }

                dragAxis = EditorPathRenderer.axisDirection(result.kind());
                dragStartPosition = keyframe.position;
                dragGrabScalar = EditorPathRenderer.axisParameter(ray, dragStartPosition, dragAxis);
            }
            case RING_YAW -> {
                final Vec3 hit = keyframe == null ? null : EditorPathRenderer.intersectPlane(ray, keyframe.position, new Vec3(0, 1, 0));
                if (hit == null) {
                    dragKind = null;
                    return;
                }

                dragStartYaw = keyframe.yaw;
                dragStartAngle = KnightLibMath.yawAngleOf(hit.subtract(keyframe.position));
            }
            case RING_PITCH -> {
                final Vec3 hit = keyframe == null ? null : EditorPathRenderer.intersectPlane(ray, keyframe.position, EditorPathRenderer.rightVector(keyframe.yaw));
                if (hit == null) {
                    dragKind = null;
                    return;
                }

                dragStartYaw = keyframe.yaw;
                dragStartPitch = keyframe.pitch;
                dragStartAngle = pitchAngleOf(hit.subtract(keyframe.position), keyframe.yaw);
            }
            default -> {
                final Vec3 hit = EditorPathRenderer.intersectPlane(ray, dragPlanePoint, dragPlaneNormal);
                if (hit != null) {
                    dragOffset = result.position().subtract(hit);
                }

            }

        }

    }

    private boolean isGizmoDrag() {
        return dragKind == EditorPathRenderer.PickKind.AXIS_X
                || dragKind == EditorPathRenderer.PickKind.AXIS_Y
                || dragKind == EditorPathRenderer.PickKind.AXIS_Z
                || dragKind == EditorPathRenderer.PickKind.RING_YAW
                || dragKind == EditorPathRenderer.PickKind.RING_PITCH;
    }

    /**
     * Drags the gizmo of the selected keyframe
     */
    private void dragGizmo(double mouseX, double mouseY) {
        final EditorPathRenderer.PickRay ray = EditorPathRenderer.pickRay(mouseX, mouseY);
        if (ray == null || dragIndex < 0 || dragIndex >= session.keyframeCount()) {
            return;
        }

        final EditorKeyframe keyframe = session.keyframes().get(dragIndex);

        switch (dragKind) {
            case AXIS_X, AXIS_Y, AXIS_Z -> {
                final double s = EditorPathRenderer.axisParameter(ray, dragStartPosition, dragAxis);
                keyframe.position = dragStartPosition.add(dragAxis.scale(s - dragGrabScalar));
            }
            case RING_YAW -> {
                final Vec3 hit = EditorPathRenderer.intersectPlane(ray, keyframe.position, new Vec3(0, 1, 0));
                if (hit != null) {
                    keyframe.yaw = Mth.wrapDegrees(dragStartYaw + KnightLibMath.yawAngleOf(hit.subtract(keyframe.position)) - dragStartAngle);
                }

            }
            case RING_PITCH -> {
                final Vec3 hit = EditorPathRenderer.intersectPlane(ray, keyframe.position, EditorPathRenderer.rightVector(dragStartYaw));
                if (hit != null) {
                    keyframe.pitch = Mth.clamp(dragStartPitch + pitchAngleOf(hit.subtract(keyframe.position), dragStartYaw) - dragStartAngle, -89.9f, 89.9f);
                }

            }
            default -> {
                ;;
            }

        }

        session.markDirty();
    }

    /**
     * Angle of an offset within the vertical pitch ring plane
     */
    private static float pitchAngleOf(Vec3 offset, float yaw) {
        final Vec3 forward = EditorPathRenderer.forwardVector(yaw);
        final double forwardComponent = offset.x * forward.x + offset.z * forward.z;

        return (float) Math.toDegrees(Math.atan2(-offset.y, forwardComponent));
    }

    private void applyDrag(Vec3 position) {
        if (dragKind == null || dragIndex < 0 || dragIndex >= session.keyframeCount()) {
            return;
        }

        final EditorKeyframe keyframe = session.keyframes().get(dragIndex);

        switch (dragKind) {
            case KEYFRAME -> keyframe.position = position;
            case HANDLE_OUT -> {
                if (hasAltDown()) {
                    keyframe.linkedHandles = false;
                }

                keyframe.dragOutHandle(position);
            }
            case HANDLE_IN -> {
                if (hasAltDown()) {
                    keyframe.linkedHandles = false;
                }

                keyframe.dragInHandle(position);
            }

        }

        session.markDirty();
    }

    @Nullable
    private Vec3 currentDragPosition() {
        if (dragKind == null || dragIndex < 0 || dragIndex >= session.keyframeCount()) {
            return null;
        }

        return switch (dragKind) {
            case KEYFRAME -> session.keyframes().get(dragIndex).position;
            case HANDLE_OUT -> EditorPathRenderer.outHandle(session, dragIndex);
            case HANDLE_IN -> EditorPathRenderer.inHandle(session, dragIndex);
            default -> null;
        };

    }

    /**
     * Expands/shrinks the hovered tangent handle
     */
    private void scaleHoveredTangent(EditorPathRenderer.PickResult hover, double factor) {
        final CameraPathSampler sampler = session.sampler();
        if (sampler == null || hover.index() < 0 || hover.index() >= session.keyframeCount()) {
            return;
        }

        final EditorKeyframe keyframe = session.keyframes().get(hover.index());

        if (hover.kind() == EditorPathRenderer.PickKind.HANDLE_OUT) {
            keyframe.scaleOutTangent(factor, sampler.outTangent(hover.index()));
        }
        else {
            keyframe.scaleInTangent(factor, sampler.inTangent(hover.index()));
        }

        session.markDirty();
    }

    private void beginLook() {
        CameraPathEditor.stopLookingThrough();

        looking = true;
        lookStartX = minecraft.mouseHandler.xpos();
        lookStartY = minecraft.mouseHandler.ypos();

        InputConstants.grabOrReleaseMouse(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR_DISABLED, lookStartX, lookStartY);
    }

    private void endLook() {
        looking = false;
        InputConstants.grabOrReleaseMouse(minecraft.getWindow().getWindow(), GLFW.GLFW_CURSOR_NORMAL, lookStartX, lookStartY);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        advanceFrame();

        final int x = picker == null ? mouseX : -10000;
        final int y = picker == null ? mouseY : -10000;

        if (dragKind == null) {
            EditorPathRenderer.setHovered(looking || !isOverViewport(x, y) || isDraggingAnything() ? null : EditorPathRenderer.pick(session, x, y));
        }

        renderNumbers(graphics);

        graphics.fill(0, dockTop, width, height, opaque(SURFACE));
        graphics.fill(0, dockTop - 1, width, dockTop, opaque(FIELD_BORDER));
        timeline.render(graphics, x, y);
        renderTime(graphics);

        renderPanel(graphics);
        super.render(graphics, x, y, partialTick);

        renderSpeed(graphics);
        if (picker != null) {
            picker.render(graphics, font, mouseX, mouseY);
        }

        renderTip(graphics, x, y);
    }

    private void renderNumbers(GuiGraphics graphics) {
        for (int i = 0; i < session.keyframeCount(); i++) {
            if (i != session.selectedIndex()) {
                renderNumber(graphics, i, isHoveredInWorld(i) ? FIELD_BORDER_HOVER : SURFACE, TEXT);
            }

        }

        if (session.selectedKeyframe() != null) {
            renderNumber(graphics, session.selectedIndex(), ACCENT, BACKGROUND);
        }

    }

    private static boolean isHoveredInWorld(int index) {
        return EditorPathRenderer.isHovered(EditorPathRenderer.PickKind.KEYFRAME, index);
    }

    private void renderNumber(GuiGraphics graphics, int index, int fill, int color) {
        final Vec2 point = EditorPathRenderer.project(session.keyframes().get(index).position.add(0.0, 0.4, 0.0));
        if (point == null) {
            return;
        }

        final String text = String.valueOf(index + 1);
        final int half = font.width(text) / 2 + 3;
        final int x = Math.round(point.x);
        final int y = Math.round(point.y) - 13;

        rounded(graphics, x - half, y, x + half, y + 11, withAlpha(fill, 0xE0), 1);
        graphics.drawString(font, text, x - half + 3, y + 2, opaque(color), false);
    }

    private void renderTime(GuiGraphics graphics) {
        if (session.isEmpty()) {
            return;
        }

        final String now = String.valueOf(Math.round(Math.min(session.scrubTicks, session.endTicks())));
        final String total = " / " + session.endTicks() + " ticks";
        if (timeX + font.width(now + total) > width - MARGIN - 114) {
            return;
        }

        graphics.drawString(font, now, timeX, dockTop + 8, opaque(TEXT), false);
        graphics.drawString(font, total, timeX + font.width(now), dockTop + 8, opaque(TEXT_MUTED), false);
    }

    private void renderPanel(GuiGraphics graphics) {
        frame(graphics, panelLeft, MARGIN, panelRight, panelBottom, opaque(SURFACE), opaque(FIELD_BORDER), 2);

        final int offset = (rowHeight - 3 - 9) / 2 + 1;
        graphics.drawString(font, panelTitle, panelLeft + 7, MARGIN + 4 + offset, 0xFFFFFFFF, false);
        for (final Label label : labels) {
            graphics.drawString(font, label.text(), panelLeft + 7, label.y() + offset, opaque(label.active() ? TEXT_SOFT : TEXT_FAINT), false);
        }

    }

    private void renderSpeed(GuiGraphics graphics) {
        final int alpha = (int) (0xFF * Math.min(1f, (1200L - (Util.getMillis() - speedChangedAt)) / 300f));
        if (alpha < 0x08) {
            return;
        }

        final String text = String.format(Locale.ROOT, "Fly speed %.2f", freeCamera().speed());
        graphics.drawString(font, text, (width - font.width(text)) / 2, dockTop - 16, withAlpha(0xFFFFFF, alpha), true);
    }

    private void renderTip(GuiGraphics graphics, int mouseX, int mouseY) {
        Tip hovered = null;
        for (final Tip tip : tips) {
            if (tip.contains(mouseX, mouseY)) {
                hovered = tip;
                break;
            }

        }

        final long now = Util.getMillis();
        if (hovered == null || isDraggingAnything() || looking || !hovered.equals(hoveredTip)) {
            hoveredTip = hovered;
            tipHoveredAt = now;
            return;
        }

        final boolean copied = now - copiedAt < 1200L && hovered.text().startsWith("Copy");
        final float fade = copied ? 1f : (now - tipHoveredAt - 400L) / 120f;
        if (fade <= 0f) {
            return;
        }

        if (hovered.text().contains("\t")) {
            renderTable(graphics, hovered.text().split("\n"), mouseX, mouseY);
            return;
        }

        final Component text = Component.literal(copied ? "Copied to the clipboard" : hovered.text());
        drawTooltip(graphics, font, List.of(TooltipLine.of(text)), mouseX, mouseY, Math.min(1f, fade), width, height);
    }

    private void renderTable(GuiGraphics graphics, String[] lines, int mouseX, int mouseY) {
        int firstWidth = 0;
        int secondWidth = 0;
        for (final String line : lines) {
            firstWidth = Math.max(firstWidth, font.width(line.substring(0, line.indexOf('\t'))));
            secondWidth = Math.max(secondWidth, font.width(line.substring(line.indexOf('\t') + 1)));
        }

        final int boxWidth = firstWidth + 10 + secondWidth + 13;
        final int boxHeight = lines.length * 11 + 9;
        final int x = Mth.clamp(mouseX + 10, 4, Math.max(4, width - 4 - boxWidth));
        final int y = mouseY - boxHeight - 4 < 4 ? Math.min(mouseY + 12, height - 4 - boxHeight) : mouseY - boxHeight - 4;

        graphics.pose().pushPose();
        graphics.pose().translate(0f, 0f, 400f);
        frame(graphics, x, y, x + boxWidth, y + boxHeight, opaque(SURFACE), opaque(FIELD_BORDER_HOVER), 1);

        for (int i = 0; i < lines.length; i++) {
            final int tab = lines[i].indexOf('\t');
            graphics.drawString(font, lines[i].substring(0, tab), x + 7, y + 6 + i * 11, opaque(TEXT), false);
            graphics.drawString(font, lines[i].substring(tab + 1), x + 7 + firstWidth + 10, y + 6 + i * 11, opaque(TEXT_DIM), false);
        }

        graphics.pose().popPose();
    }

    @Override
    public void onClose() {
        CameraPathEditor.onScreenClosed();
        super.onClose();
    }

    @Override
    public void removed() {
        if (looking) {
            endLook();
        }

        if (getFocused() instanceof NumberField field) {
            field.release();
        }

        setFocused(null);
        session.recordChanges();

        EditorPathRenderer.setHovered(null);
        freeCamera().stopMoving();
        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        ;;
    }

    private record Label(
            String text,
            int y,
            boolean active
    ) {
        ;;
    }

    private record Tip(
            int x0,
            int y0,
            int x1,
            int y1,
            String text
    ) {

        boolean contains(double x, double y) {
            return x >= x0 && x < x1 && y >= y0 && y < y1;
        }

    }

}