package com.duckcraftian.upf.pe.menu;

import com.duckcraftian.upf.pe.gfx.PEHud;

import java.util.List;

public class MenuPanel {

    public static int windowColor = 0x404040;
    public static int mixedColor;

    public static int FRAME_SLOT = 3;

    public static void setWindowColor(int c) {
        windowColor = c & 0xFFFFFF;
        int b2 = (c >> 16) & 0xFF;
        int b1 = (c >> 8) & 0xFF;
        int b0 = c & 0xFF;
        int low = (b2 + b1) >> 1;
        if (low >= 0x100) low = 0xFF;
        int mid = (b2 + b0) >> 1;
        if (mid >= 0x100) mid = 0xFF;
        int high = (b1 + b0) >> 1;
        if (high >= 0x100) high = 0xFF;
        mixedColor = low | (mid << 8) | (high << 16);
    }

    public static void addQuad(List<Integer> out, int ax, int ay, int bx, int by, int farBx, int farBy, int farAx, int farAy, int rgb) {
        PEHud.addPolyVertex(out, ax, ay, 0, 0, -1, 0, FRAME_SLOT, rgb);
        PEHud.addPolyVertex(out, bx, by, 0, 0, -1, 0, FRAME_SLOT, rgb);
        PEHud.addPolyVertex(out, farAx, farAy, 0, 0, -1, 0, FRAME_SLOT,
                rgb);
        PEHud.addPolyVertex(out, farBx, farBy, 0, 0, -1, 0, FRAME_SLOT,
                rgb);
        PEHud.addPolyVertex(out, farAx, farAy, 0, 0, -1, 0, FRAME_SLOT,
                rgb);
        PEHud.addPolyVertex(out, bx, by, 0, 0, -1, 0, FRAME_SLOT, rgb);
    }

    public static void drawFrame(int w, int h) {
        int x = MenuText.cursorX;
        int y = MenuText.cursorY;
        int full = windowColor;
        int half = (windowColor >> 1) & 0x7F7F7F;
        int fullMix = mixedColor;
        int halfMix = (mixedColor >> 1) & 0x7F7F7F;

        addQuad(PEHud.additive, x, y, x + w, y, x + w - 2, y + 2, x + 2, y + 2, full);
        addQuad(PEHud.additive, x, y, x, y + h, x + 2, y + h - 2, x + 2, y
                + 2, half);
        addQuad(PEHud.subtract, x + w, y, x + w, y + h, x + w - 2, y + h -
                2, x + w - 2, y + 2, halfMix);
        addQuad(PEHud.subtract, x, y + h, x + w, y + h, x + w - 2, y + h -
                2, x + 2, y + h - 2, fullMix);
    }

}