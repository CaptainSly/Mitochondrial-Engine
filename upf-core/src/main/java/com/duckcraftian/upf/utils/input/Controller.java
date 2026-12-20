package com.duckcraftian.upf.utils.input;

import org.lwjgl.sdl.SDLGamepad;
import org.tinylog.Logger;

import static org.lwjgl.sdl.SDLGamepad.*;

public class Controller {

    public static float DEADZONE = 0.2f;

    private long gamepad;
    private int id;
    private int type;

    private byte[] downButtons = new byte[SDL_GAMEPAD_BUTTON_COUNT];
    private byte[] prevButtons = new byte[SDL_GAMEPAD_BUTTON_COUNT];

    private short[] axis = new short[SDL_GAMEPAD_AXIS_COUNT];
    private short[] prevAxis = new short[SDL_GAMEPAD_AXIS_COUNT];

    public Controller(long gamepad, int id, int type) {
        this.gamepad = gamepad;
        this.id = id;
        this.type = type;
        Logger.debug("Id: " + id + ", type: " + type);
    }

    public void update() {
        for (int i = 0; i < downButtons.length; i++) prevButtons[i] = downButtons[i];
        for (int i = 0; i < axis.length; i++) prevAxis[i] = axis[i];
    }

    public short getAxis(int idx) {
        return axis[idx];
    }

    public boolean isButtonDown(int button) {
        return downButtons[button] == 1;
    }

    public boolean isButtonJustDown(int button) {
        return downButtons[button] == 1 && prevButtons[button] == 0;
    }

    public void onAxis(int idx, short value) {
        axis[idx] = value;
    }

    public void onButtonDown(int button, boolean down) {
        downButtons[button] = (byte) (down ? 1 : 0);
    }

    public long getGamepad() {
        return gamepad;
    }

    public int getId() {
        return id;
    }

    public int getType() {
        return type;
    }
}