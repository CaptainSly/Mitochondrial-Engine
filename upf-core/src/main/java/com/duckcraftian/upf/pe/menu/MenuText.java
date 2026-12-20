package com.duckcraftian.upf.pe.menu;

import com.duckcraftian.upf.pe.AyaStats;
import com.duckcraftian.upf.pe.gfx.PEHud;
import com.duckcraftian.upf.pe.gfx.PEText;

import static com.duckcraftian.upf.pe.ParasiteEve.AYA_STATS;
import static com.duckcraftian.upf.system.DataTypeHelper.*;

public class MenuText {

    public static final int MENU_CLUT = 0x89C;
    public static final int FONT_PAGE = 5;
    public static final int SPRITE_PAGE = 7;
    public static final int TEXT_SLOT = 2;

    public static int color = 0x808080;
    public static int shaded = 0x404040;
    public static int renderMode = 0;
    public static int glyphAdvance = 0;

    public static int cursorX, cursorY;
    public static int[] stackX = new int[8], stackY = new int[8];
    public static int stackSize;
    public static int dimmed;
    public static int boxWidth;

    public static void push() {
        if (stackSize < 8) {
            stackX[stackSize] = cursorX;
            stackY[stackSize] = cursorY;
            stackSize += 1;
        }
    }

    public static void pop() {
        if (stackSize > 0) {
            stackSize -= 1;
            cursorX = stackX[stackSize];
            cursorY = stackY[stackSize];
        }
    }

    public static void setColor(int value) {
        color = value;
        shaded = (value >> 1) & 0x7F7F7F;
    }

    public static void resetDrawState() {
        cursorX = 0;
        cursorY = 0;
        stackSize = 0;
        setColor(0x808080);
    }

    public static int lookupText(int tableIndex, int id) {
        byte[] pack = AYA_STATS.dataPack;
        int tableAt = 0x30 + s32LE(pack, 0x30 + 4 + tableIndex * 4);
        int count = u16LE(pack, tableAt);
        if (id >= count) return -1;
        int off = s16LE(pack, tableAt + 2 + id * 2);
        return tableAt + off;
    }

    public static int decodeGlyph(int code) {
        int low = code & 0xFF;
        int g = low;

        if (renderMode != 0) {
            g = low + (renderMode << 8);
            renderMode = 0;
        }

        if (low >= 0xFA) {
            renderMode = low - 0xFA;
            g = -1;
        }

        return g;
    }

    public static void allocSprite(int index) {
        byte[] pack = AYA_STATS.dataPack;
        int d = 0x3100 + index * 8;
        int rgb;
        if (dimmed != 0) rgb = shaded;
        else rgb = color;

        PEHud.addSprite(PEHud.opaque, cursorX, cursorY, u8(pack, d), u8(pack, d + 1), u8(pack, d + 4), u8(pack, d + 5), SPRITE_PAGE, u16LE(pack, d + 2), rgb, TEXT_SLOT);
    }

    public static void allocGlyph(int code) {
        int g = decodeGlyph(code);
        if (g == 0x100) {
            allocSprite(0x77);
            cursorX += 0xC;
            return;
        }

        if (g < 0) return;
        if (g >= 0x101) g -= 0x13;
        g %= 0x1B9;
        int row = g / 21;
        int col = g - row * 21;

        int m = PEText.metrics[g] & 0xFF;
        int width = m >> 4;
        int nibble = m & 15;
        int spacing = 1;
        if (g < 10 || g == 15) spacing = 2;
        glyphAdvance = spacing;
        int half = spacing >> 1;

        int rgb;
        if (dimmed != 0) rgb = shaded;
        else rgb = color;
        PEHud.addSprite(PEHud.opaque, cursorX + half, cursorY + 1, col * 12 + nibble, row * 12, width, 12, FONT_PAGE, MENU_CLUT, rgb, TEXT_SLOT);
        cursorX += width + glyphAdvance;
    }

    public static void printRawText(byte[] pack, int at) {
        if (at < 0) return;
        push();
        while (u8(pack, at) != 0xFF) {
            allocGlyph(u8(pack, at));
            at += 1;
        }

        pop();
    }

    public static int measureTextWidth(byte[] pack, int at) {
        int width = 0;
        while (u8(pack, at) != 0xFF) {
            int g = decodeGlyph(u8(pack, at));
            at += 1;

            if (g >= 0) {
                int narrow = 0;
                if (g < 10 || g == 15) narrow = 1;
                glyphAdvance = narrow + 1;
                if (g >= 256) g -= 19;
                width += ((PEText.metrics[g] & 0xFF) >> 4) + glyphAdvance;
            }
        }

        return width;
    }

    public static void printCenteredInWidth(byte[] pack, int at, int width) {
        push();
        int measured = measureTextWidth(pack, at) + 4;
        cursorX += ((width - measured) >> 1);
        push();
        while(u8(pack, at) != 0xFF) {
            allocGlyph(u8(pack, at));
            at += 1;
        }

        pop();
        pop();
    }

    public static void flushPrimList(int textId) {
        int at = lookupText(0, textId);
        printCenteredInWidth(AYA_STATS.dataPack, at, boxWidth);
    }

}