package com.duckcraftian.upf.pe.menu;

import com.duckcraftian.upf.pe.PEPad;

public class MenuInput {

    public static int[] queueType = new int[20];
    public static int[] queueFlags = new int[20];

    public static int nodeFlags;

    public static int queueHead, queueCount;
    public static int active, pollingPaused, heldMask;

    private static int repeatTimer, repeatStep;

    public static void initQueue() {
        queueHead = 0;
        queueCount = 0;
        active = 0;
        pollingPaused = 0;
        heldMask = 0;
    }

    public static void enqueue(int evType, int evFlags) {
        if (queueCount < 20) {
            int slot = (queueHead + queueCount) % 20;
            queueType[slot] = evType;
            queueFlags[slot] = evFlags;
            queueCount += 1;
        }
    }

    public static int remapStatusFlags() {
        int pad = PEPad.bits;
        int mask = (pad << 9) & 0x1000;

        if ((pad & 0x20) != 0) mask |= 0x4000;
        if ((pad & 0x40) != 0) mask |= 0x8000;
        if ((pad & 0x10) != 0) mask |= 0x2000;
        if ((pad & 0x20000000) != 0) mask |= 0x20;
        if ((pad & 0x40000000) != 0) mask |= 0x40;
        if ((pad & 0x10000000) != 0) mask |= 0x10;
        if (pad < 0) mask |= 0x80;
        if ((pad & 0x04000000) != 0) mask |= 0x4;
        if ((pad & 0x08000000) != 0) mask |= 0x8;
        if ((pad & 0x01000000) != 0) mask |= 0x1;
        if ((pad & 0x02000000) != 0) mask |= 0x2;
        if ((pad & 0x2) != 0) mask |= 0x100;
        if ((pad & 0x4) != 0) mask |= 0x800;

        return mask;
    }

    public static void enqueueStatusChanges(int nodeFlags) {
        boolean repeatReset = false;
        int mapped = remapStatusFlags();

        if (active != 0) {
            int changed = ~mapped & heldMask;
            if (changed != 0) enqueue(4, changed);
            if (heldMask != mapped) repeatTimer = 0x10;
            int timer = repeatTimer - 2;
            repeatTimer = timer;

            if (timer < 0) {
                if ((nodeFlags != 0 && timer < -0x5A) || (timer & 3) == 0) {
                    heldMask = 0;
                    repeatReset = true;
                }
            }

            if (repeatTimer >= -0x12B) repeatStep = 1;
            else repeatStep = 8;

            changed = mapped & ~heldMask;
            if (changed != 0) {
                if (!repeatReset || (changed & 0x40) == 0) {
                    if (repeatReset) enqueue(2, changed);
                    else enqueue(1, changed);
                }
            }

            heldMask = mapped;
        } else if (mapped == 0) active = 1;
    }

    public static void dispatch() {
        MenuWidgetNode node = MenuWidget.getCurrentNode();
        if (node == null) nodeFlags = 0;
        else nodeFlags = node.flags;

        if (pollingPaused == 0) enqueueStatusChanges(nodeFlags);
        if (queueCount == 0) return;

        int evType = queueType[queueHead];
        int evFlags = queueFlags[queueHead];
        queueHead = (queueHead + 1) % 20;
        queueCount -= 1;

        if (evType <= 0) return;
        if (evType >= 3 && evType != 4) return;
        if (evType < 3) {
            if (node == null) return;

            while (node != null) {
                int f = evFlags;
                if (evType == 2) f |= 0x20000;
                if (node.update.update(node, f) != 0) return;
                node = node.parent;
            }
        } else {
            if ((evFlags & 0x20) == 0) return;
            node = MenuWidget.getCurrentNode();
            if (node == null) return;

            while (node != null) {
                if (node.update.update(node, 0x10000) != 0) return;
                node = node.parent;
            }
        }
    }

    public static boolean hasConfirm() {
        if (active == 0) return false;
        return (remapStatusFlags() & 0x20) != 0;
    }

    public static boolean hasNavigationRepeat() {
        if (active == 0) return false;
        return (remapStatusFlags() & 0x5000) != 0;
    }

    public static int getStatusFlags() {
        if (active == 0) return 0;
        return remapStatusFlags();
    }

    public static int getRepeatStep() {
        return repeatStep;
    }

    public static void setPollingPaused(int p) {
        pollingPaused = p;
    }

}