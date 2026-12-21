package com.duckcraftian.upf.ps1;

import com.duckcraftian.upf.utils.input.Input;
import org.lwjgl.sdl.SDLGamepad;
import org.tinylog.Logger;

import static org.lwjgl.sdl.SDLGamepad.*;
import static org.lwjgl.sdl.SDLScancode.*;

public class PSXPad {

    public static final int BUTTON_SELECT = 0x0001;
    public static final int BUTTON_START = 0x0008;
    public static final int DPAD_UP = 0x0010;
    public static final int DPAD_RIGHT = 0x0020;
    public static final int DPAD_DOWN = 0x0040;
    public static final int DPAD_LEFT = 0x0080;
    public static final int BUTTON_L2 = 0x0100;
    public static final int BUTTON_R2 = 0x0200;
    public static final int BUTTON_L1 = 0x0400;
    public static final int BUTTON_R1 = 0x0800;
    public static final int BUTTON_TRIANGLE = 0x1000;
    public static final int BUTTON_CIRCLE = 0x2000;
    public static final int BUTTON_CROSS = 0x4000;
    public static final int BUTTON_SQUARE = 0x8000;
    public static final int KEYS_MASK = 0xFFFF;

    public static int mode = 0x4000;
    public static int leftX = 0x80;
    public static int leftY = 0x80;

    private static int keyBit(int scancode, int bit) {
        if (Input.isKeyDown(scancode)) return bit;

        return 0;
    }

    private static int padBit(int gamepadInput, int bit, boolean trigger) {
        if (trigger) {
            if (Input.getControllerAxis(0, gamepadInput) >= 0.5f) return bit;
        } else {
            if (Input.isControllerButtonDown(0, gamepadInput)) return bit;
        }

        return 0;
    }

    public static int readKeyInput() {
        int down = 0;

        if (Input.doesPlayerExist(0)) {
            down |= padBit(SDL_GAMEPAD_BUTTON_NORTH, BUTTON_TRIANGLE, false);
            down |= padBit(SDL_GAMEPAD_BUTTON_EAST, BUTTON_CIRCLE, false);
            down |= padBit(SDL_GAMEPAD_BUTTON_SOUTH, BUTTON_CROSS, false);
            down |= padBit(SDL_GAMEPAD_BUTTON_WEST, BUTTON_SQUARE, false);

            down |= padBit(SDL_GAMEPAD_BUTTON_DPAD_UP, DPAD_UP, false);
            down |= padBit(SDL_GAMEPAD_BUTTON_DPAD_RIGHT, DPAD_RIGHT, false);
            down |= padBit(SDL_GAMEPAD_BUTTON_DPAD_DOWN, DPAD_DOWN, false);
            down |= padBit(SDL_GAMEPAD_BUTTON_DPAD_LEFT, DPAD_LEFT, false);

            down |= padBit(SDL_GAMEPAD_BUTTON_LEFT_SHOULDER, BUTTON_L1, false);
            down |= padBit(SDL_GAMEPAD_AXIS_LEFT_TRIGGER, BUTTON_L2, true);

            down |= padBit(SDL_GAMEPAD_BUTTON_RIGHT_SHOULDER, BUTTON_R1, false);
            down |= padBit(SDL_GAMEPAD_AXIS_RIGHT_TRIGGER, BUTTON_R2, true);

            down |= padBit(SDL_GAMEPAD_BUTTON_BACK, BUTTON_SELECT, false);
            down |= padBit(SDL_GAMEPAD_BUTTON_START, BUTTON_START, false);

        } else {
            down |= keyBit(SDL_SCANCODE_I, BUTTON_TRIANGLE);
            down |= keyBit(SDL_SCANCODE_L, BUTTON_CIRCLE);
            down |= keyBit(SDL_SCANCODE_K, BUTTON_CROSS);
            down |= keyBit(SDL_SCANCODE_J, BUTTON_SQUARE);

            down |= keyBit(SDL_SCANCODE_W, DPAD_UP);
            down |= keyBit(SDL_SCANCODE_D, DPAD_RIGHT);
            down |= keyBit(SDL_SCANCODE_S, DPAD_DOWN);
            down |= keyBit(SDL_SCANCODE_A, DPAD_LEFT);

            down |= keyBit(SDL_SCANCODE_2, BUTTON_L1);
            down |= keyBit(SDL_SCANCODE_F1, BUTTON_L2);

            down |= keyBit(SDL_SCANCODE_3, BUTTON_R1);
            down |= keyBit(SDL_SCANCODE_F3, BUTTON_R2);

            down |= keyBit(SDL_SCANCODE_BACKSPACE, BUTTON_SELECT);
            down |= keyBit(SDL_SCANCODE_RETURN, BUTTON_START);
        }


        return ~down & KEYS_MASK;
    }

}