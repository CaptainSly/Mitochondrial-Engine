package com.duckcraftian.upf.pe.menu;

import com.duckcraftian.upf.pe.gfx.PEHud;
import com.duckcraftian.upf.pe.gfx.PEText;

import static com.duckcraftian.upf.pe.ParasiteEve.AYA_STATS;
import static com.duckcraftian.upf.system.DataTypeHelper.*;

public class MenuText {

    public static final int MENU_CLUT = 0x89C;
    public static final int FONT_PAGE = 5;
    public static final int SPRITE_PAGE = 7;
    public static final int TEXT_SLOT = 2;

    public static final int DIGIT_CLUT = 0x395D;
    public static final int DIGIT_BASE_U = 0x84;
    public static final int DIGIT_BASE_V = 0xA4;
    public static final int BLANK_U = 88;
    public static final int BLANK_V = 164;

    public static int color = 0x808080;
    public static int shaded = 0x404040;
    public static int renderMode = 0;
    public static int glyphAdvance = 0;

    public static int cursorX, cursorY;
    public static int[] stackX = new int[8], stackY = new int[8];
    public static int stackSize;
    public static int dimmed;
    public static int boxWidth;
    public static int listCellWidth, listRowHeight;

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

    public static void emitDigitSprite(int digit) {
        int rgb;
        if (dimmed != 0) rgb = shaded;
        else rgb = color;

        int u, v;
        if (digit >= 0) {
            u = DIGIT_BASE_U + (digit % 10) * 5;
            v = DIGIT_BASE_V;
        } else {
            u = BLANK_U;
            v = BLANK_V;
        }

        PEHud.addSprite(PEHud.opaque, cursorX, cursorY, u, v, 5, 7, SPRITE_PAGE, DIGIT_CLUT, rgb, TEXT_SLOT);
    }

    public static void printGlyphNumber(int value, int width) {
        int advance = width;
        int divisor = 1;
        for (int i = 1; i < width; i++) divisor *= 10;
        if (value < 0) {
            value = -value;
            divisor /= 10;
            width -= 1;

            while (value < divisor) {
                allocGlyph(15);
                divisor /= 10;
                width -= 1;
            }

            byte[] pack = AYA_STATS.dataPack;
            printRawText(pack, lookupText(0, 0x70));
            cursorX += 9;
        }

        for (int i = 0; i < width; i++) {
            int q = value / divisor;

            int glyph;
            if (i < width - 1 && q == 0) glyph = 15;
            else glyph = q % 10;

            allocGlyph(glyph);
            divisor /= 10;
        }

        cursorX += advance;
    }

    public static void printNumberWidth(int value, int width, boolean isSigned) {
        int place = 1;
        if (value < 0) {
            value = -value;
            allocSprite(0x52);
            width -= 1;
            cursorX += 5;
        } else if (isSigned && value > 0) {
            allocSprite(0x89);
            width -= 1;
            cursorX += 5;
        }

        for (int i = 1; i < width; i++) place *= 10;
        for (int i = 0; i < width; i++) {
            int q = value / place;
            int digit;
            if (i < width - 1 && q == 0) digit = -1;
            else digit = q;
            emitDigitSprite(digit);
            cursorX += 5;
            place /= 10;
        }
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
        while (u8(pack, at) != 0xFF) {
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