package com.duckcraftian.upf.pe;

import com.duckcraftian.upf.pe.menu.MenuWidget;
import com.duckcraftian.upf.pe.script.ScriptVM;
import com.duckcraftian.upf.ps1.PSXPad;

public class PEPad {

    public static int bits;
    public static int pressed;
    public static int released;
    public static int lastFrame;
    public static int previous;
    public static int comboProgress;

    public static final int[] held = new int[32];
    public static final int[] TABLE = new int[32];
    static {
            TABLE[0] = 0x4000; TABLE[1] = 0x1; TABLE[2] = 0x8;
            TABLE[3] = 0x10; TABLE[4] = 0x20; TABLE[5] = 0x40;
            TABLE[6] = 0x80; TABLE[7] = 0x1000; TABLE[8] = 0x2000;
            TABLE[9] = 0x2000; TABLE[10] = 0x4000; TABLE[13] = 0x8000;
            TABLE[24] = 0x100; TABLE[25] = 0x200; TABLE[26] = 0x400;
            TABLE[27] = 0x800; TABLE[28] = 0x1000; TABLE[29] = 0x2000;
            TABLE[30] = 0x4000; TABLE[31] = 0x8000;
    };

    public static final int[] COMBO = {
            0x10000000, 0x20000000, 0x40000000, 0x40, 0x8, 0x10, 0x20, 0x2, 0x4
    };

    public static void poll() {
        int raw = PSXPad.readKeyInput();
        int mode = PSXPad.mode;

        if (mode == 0x4000 || mode == 0x7000) {
            lastFrame = bits;
            int p = ~raw & 0xFFFF9FFF;
            if ((~raw & 0x2000) != 0) p |= 0x4000;
            if ((~raw & 0x4000) != 0) p |= 0x2000;
            bits = 0;

            for (int i = 0; i < 32; i++) {
                if (((p & 0xFFFF) & TABLE[i]) != 0) {
                    bits |= (1 << i);
                    held[i] += 1;
                } else held[i] = 0;
            }


            if ((ScriptVM.gameStateFlags & 1) != 0) {
                if (bits < 0) {
                    int changed = (bits ^ previous) & bits & 0x7000007E;
                    if (changed != 0) {
                        int step = COMBO[comboProgress];
                        if ((changed & step) == step) {
                            comboProgress += 1;
                            if (comboProgress == 9) {
                                ScriptVM.sceneDispatchToken = 0xAA108448;
                                ScriptVM.gameStateFlags |= 0x12000;
                            }
                        } else comboProgress = 0;
                    }
                } else comboProgress = 0;

                previous = bits;
            }

            if ((ScriptVM.loopFlags & 0x400) != 0) bits &= 0x40FFDC7F;
            if ((ScriptVM.loopFlags & 0x200) != 0) {
                bits &= 0x60FFDB04;
                if (ScriptVM.movieIndex != 1) bits &= 0xDFFFFCFF;
            }

            if ((bits & 0x10000080) != 0) bits &= 0x7FFFFFFF;
            if ((bits & 0x40000401) != 0) {
                bits &= 0xEFFFFF7F;
                bits &= 0x7FFFFFFF;
            }

            if ((bits & 0x20000300) != 0) {
                bits &= 0xBFFFFBFE;
                bits &= 0xEFFFFF7F;
                bits &= 0x7FFFFFFF;
            }

            // Analog Mode
            if (mode == 0x7000) {
                bits &= ~0x79;
                boolean inMenu = MenuWidget.menuOpen();
                int y = PSXPad.leftY;
                if (inMenu) {
                    if (y < 0x14) bits |= 0x8;
                    else if (y >= 0xE7) bits |= 0x20;
                    int x = PSXPad.leftX;
                    if (x < 0x14) bits |= 0x40;
                    else if (x >= 0xE7) bits |= 0x10;
                } else {
                    if (y < 0x5A) {
                        bits |= 0x8;
                        if (y < 0x14) bits |= 0x1;
                    } else if (y >= 0xA1) {
                        bits |= 0x20;
                        if (y >= 0xE7) bits |= 0x1;
                    }
                    int x = PSXPad.leftX;
                    if (x < 0x5A) {
                        bits |= 0x40;
                        if (x < 0x14) bits |= 0x1;
                    } else if (x >= 0xA1) {
                        bits |= 0x10;
                        if (x >= 0xE7) bits |= 0x1;
                    }
                }
            }

            int diff = bits ^ lastFrame;
            pressed = diff & bits;
            released = diff & lastFrame;
        } else {
            bits = 0;
            pressed = 0;
            released = 0;
        }
    }

}