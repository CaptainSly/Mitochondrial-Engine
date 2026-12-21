package com.duckcraftian.upf.pe.gfx;

import org.tinylog.Logger;

public class SceneDim {

    public static int flags = 0;
    public static int dimLevel = 0x60;
    public static int appliedLevel = 0x80;

    public static void beginSceneLoad() {
        int old = flags;
        int value = old | 0x1000;
        if ((value & 0x2000) != 0) {
            flags = value & ~0x2000;
        } else flags = old | 0x3000;

        flags = (flags & ~0xC000) | 0x4000;
        Logger.debug("Flags: 0x" + Integer.toHexString(flags).toUpperCase());
    }

    public static void applyScreenTint() {
        if ((flags & 0x1000) == 0) return;
        int level = 0x80;
        if ((flags & 0x2000) != 0) level = dimLevel;
        appliedLevel = level;
        int mode = flags;

        flags &= ~0xC000;
        if ((mode & 0xC000) == 0x4000) flags |= 0x8000;
        else if ((mode & 0xC000) == 0x8000) flags &= ~0x1000;
    }

    public static void resetForRoom() {
        flags = 0;
        dimLevel = 0x60;
        appliedLevel = 0x80;
    }


}