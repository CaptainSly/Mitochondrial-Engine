package com.duckcraftian.upf.utils.input;

import org.lwjgl.sdl.SDLGamepad;
import org.tinylog.Logger;

import java.util.HashMap;
import java.util.Map;

import static com.duckcraftian.upf.utils.input.Controller.DEADZONE;

public class Input {

    public static enum MouseBtns {
        LEFT, MIDDLE, RIGHT, SIDE1, SIDE2,
    }

    private static byte[] currentKeys = new byte[512];
    private static byte[] previousKeys = new byte[512];

    private static byte[] currentBtns = new byte[10];
    private static byte[] previousBtns = new byte[10];

    // Controllers
    public static final Map<Integer, Long> CONTROLLER_MAP = new HashMap<>();
    private static final boolean[] pluggedControllers = new boolean[4];
    private static final Controller[] controllers = new Controller[4];

    public static float mouseDeltaX, mouseDeltaY, mouseX, mouseY, scrollDeltaX, scrollDeltaY;

    public static void update() {
        for (int i = 0; i < currentKeys.length; i++) {
            previousKeys[i] = currentKeys[i];
        }

        for (int i = 0; i < currentBtns.length; i++) {
            previousBtns[i] = currentBtns[i];
        }

        for (Controller controller : controllers) {
            if (controller != null)
                controller.update();
        }

        mouseDeltaX = 0;
        mouseDeltaY = 0;
        scrollDeltaX = 0;
        scrollDeltaY = 0;
    }

    public static void addController(long gamepad, int id, int type) {
        // Add a new controller to an open slot
        for (int i = 0; i < controllers.length; i++) {
            if (controllers[i] != null) continue;
            controllers[i] = new Controller(gamepad, id, type);
            pluggedControllers[i] = true;
            Logger.debug("Connected Controller: " + i + ", ID: " + id + ", type: " + type + " | " + SDLGamepad.SDL_GetGamepadStringForType(type));
            break;
        }
    }

    public static void removeController(int id) {
        // Remove the appropriate controller from the list
        for (int i = 0; i < controllers.length; i++) {
            if (controllers[i] != null) {
                if (controllers[i].getId() == id) {
                    Controller controller = controllers[i];
                    controllers[i] = null;
                    pluggedControllers[i] = false;
                    Logger.debug("Removing Controller: " + i + ", ID: " + controller.getId() + ", type: " + controller.getType() + " | " + SDLGamepad.SDL_GetGamepadStringForType(controller.getType()));
                    break;
                }
            }
        }
    }

    public static Controller getController(int id) {
        for (Controller controller : controllers)
            if (controller != null) {
                if (controller.getId() == id) return controller;
            }

        return null;
    }

    public static boolean doesPlayerExist(int player) {
        return pluggedControllers[player];
    }

    public static float getControllerAxis(int player, int axis) {
        if (controllers[player] != null) {
            short axisValue = controllers[player].getAxis(axis);
            float value = axisValue / 32767.0f;
            value = Math.clamp(value, -1.0f, 1.0f);

            if (Math.abs(value) < DEADZONE) return 0.0f;

            float sign = value < 0 ? -1.0f : 1.0f;
            return sign * (Math.abs(value) - DEADZONE) / (1.0f - DEADZONE);
        }

        return 0.0f;
    }

    public static boolean isControllerButtonDown(int player, int button) {
        if (controllers[player] != null)
            return controllers[player].isButtonDown(button);

        return false;
    }

    public static boolean isControllerButtonJustDown(int player, int button) {
        if (controllers[player] != null)
            return controllers[player].isButtonJustDown(button);

        return false;
    }

    public static boolean isKeyDown(int scancode) {
        return currentKeys[scancode] == 1;
    }

    public static boolean isKeyJustDown(int scancode) {
        return currentKeys[scancode] == 1 && previousKeys[scancode] == 0;
    }

    public static boolean isKeyJustUp(int scancode) {
        return currentKeys[scancode] == 0 && previousKeys[scancode] == 1;
    }

    public static boolean isMouseButtonDown(MouseBtns btn) {
        return currentBtns[btn.ordinal()] == 1;
    }

    public static boolean isMouseButtonJustDown(MouseBtns btn) {
        return currentBtns[btn.ordinal()] == 1 && previousBtns[btn.ordinal()] == 0;
    }

    public static boolean isMouseButtonJustUp(MouseBtns btn) {
        return currentBtns[btn.ordinal()] == 0 && previousBtns[btn.ordinal()] == 1;
    }

    public static void onKeyDown(int scancode, boolean down) {
        currentKeys[scancode] = (byte) (down ? 1 : 0);
    }

    public static void onControllerAxis(int gamepadId, byte axis, short value) {
        getController(gamepadId).onAxis(axis, value);
    }

    public static void onControllerButtonDown(int gamepadId, byte button, boolean down) {
        getController(gamepadId).onButtonDown(button, down);
    }

    public static void onMouseMotion(float dx, float dy, float mx, float my) {
        mouseDeltaX += dx;
        mouseDeltaY += dy;

        mouseX = mx;
        mouseY = my;
    }

    public static void onMouseButtonDown(int button, boolean down) {
        currentBtns[button] = (byte) (down ? 1 : 0);
    }

    public static void onMouseWheel(float x, float y) {
        scrollDeltaX += x;
        scrollDeltaY += y;
    }

    public static byte[] getCurrentKeys() {
        return currentKeys;
    }

    public static byte[] getPreviousKeys() {
        return previousKeys;
    }

    public static float getMouseX() {
        return mouseX;
    }

    public static float getMouseY() {
        return mouseY;
    }

    public static float getMouseDeltaX() {
        return mouseDeltaX;
    }

    public static float getMouseDeltaY() {
        return mouseDeltaY;
    }

}