package com.duckcraftian.upf.pe.menu;

import com.duckcraftian.upf.pe.gfx.PEHud;
import org.tinylog.Logger;

public class MenuWidget {

    public static final MenuWidgetNode[] pool = new MenuWidgetNode[24];
    public static MenuWidgetNode freeHead, activeHead, currentNode, savedNode;

    public static int[] SIMPLE;

    public static void initPool() {
        for (int i = 0; i < pool.length; i++) pool[i] = new MenuWidgetNode();
        for (int i = 0; i < 22; i++) pool[i].next = pool[i + 1];
        pool[23].next = null;

        freeHead = pool[0];
        currentNode = null;
        activeHead = null;
    }

    public static MenuWidgetNode allocNode(MenuWidgetNode parent, MenuWidgetNode attachTo) {
        MenuWidgetNode n = freeHead;
        freeHead = n.next;
        n.next = activeHead;
        activeHead = n;
        n.parent = parent;
        n.update = null;
        n.draw = null;

        for (int k = 0; k < 4; k++) n.children[k] = null;
        n.y = 0;
        n.x = 0;
        n.selectedBase = 0;
        n.mode = 0;
        n.flags = 0;
        if (attachTo != null) {
            int k = 0;
            while (k < 4 && attachTo.children[k] != null) k += 1;
            if (k < 4) attachTo.children[k] = n;
        }

        return n;
    }

    public static MenuWidgetNode findLastMode1WithCursorX() {
        MenuWidgetNode found = null;
        MenuWidgetNode n = activeHead;
        while (n != null) {
            if (n.mode == 1 && n.cursorX != 0) found = n;
            n = n.next;
        }

        return found;
    }

    public static MenuWidgetNode createSimpleNode(int mode, MenuWidgetNode parent, MenuWidgetNode attachTo, int cursorX) {
        int row = mode * 4;
        MenuWidgetNode n = allocNode(parent, attachTo);
        if (cursorX == 0) {
            MenuWidgetNode found = findLastMode1WithCursorX();
            if (found != null) {
                MenuWidgetNode head = activeHead;
                MenuWidgetNode foundNext = found.next;
                MenuWidgetNode nodeNext = head.next;
                head.next = foundNext;
                found.next = head;
                activeHead = nodeNext;
            }
        }

        n.mode = 1;
        n.selectedBase = mode;
        if (SIMPLE[row] != 0) {
            n.x = SIMPLE[row];
            n.y = SIMPLE[row + 1];
        } else {
            int base;
            n.x = 0xA0 - (SIMPLE[row + 2] / 2);
            if (SIMPLE[row + 1] != 0) base = 0x50;
            else base = 0x78;
            n.y = base - (SIMPLE[row + 3] / 2);
        }

        n.gridWidth = SIMPLE[row + 2];
        n.visibleRows = SIMPLE[row + 3];
        n.drawState = 0;
        n.disabled = 0;
        n.cursorX = cursorX;
        n.cursorY = 0;
        n.appearance = 0;
        return n;
    }

    public static MenuWidgetNode findByModeAndSelectedBase(int mode, int selectedBase) {
        MenuWidgetNode n = activeHead;
        while (n != null) {
            if (n.mode == mode && n.selectedBase == selectedBase) return n;
            n = n.next;
        }

        return null;
    }

    public static boolean menuOpen() {
        return findByModeAndSelectedBase(1, 0) != null;
    }

    public static boolean hasActiveNodes() {
        return activeHead != null;
    }

    public static void setCurrentNode(MenuWidgetNode n) {
        currentNode = n;
    }

    public static MenuWidgetNode getCurrentNode() {
        return currentNode;
    }

    public static void saveAndSetCurrentNode(MenuWidgetNode n) {
        savedNode = currentNode;
        currentNode = n;
    }

    public static void restoreSavedCurrentNode() {
        MenuWidgetNode n = activeHead;
        if (n != null) {
            while (n != null && n != savedNode) n = n.next;
            if (n != null) currentNode = n;
        }

        savedNode = null;
    }

    public static void destroyNode(MenuWidgetNode node) {
        destroyNodeRecursive(node);
    }

    public static void destroyNodeRecursive(MenuWidgetNode node) {
        MenuWidgetNode cur = activeHead;
        MenuWidgetNode prev = null;

        while (cur != null && cur != node) {
            prev = cur;
            cur = cur.next;
        }

        if (cur != null) {
            if (prev != null) prev.next = cur.next;
            else activeHead = cur.next;

            cur.next = freeHead;
            freeHead = cur;

            for (int i = 0; i < 4; i++) {
                if (cur.children[i] != null) destroyNodeRecursive(cur.children[i]);
            }

            if (getCurrentNode() == cur) setCurrentNode(cur.parent);
            MenuWidgetNode c = activeHead;
            while (c != null) {
                if (c.parent == node) c.parent = null;
                for (int i = 0; i < 4; i++) if (c.children[i] == node) c.children[i] = null;
                c = c.next;
            }

        }
    }

    public static void pushPrimToList(MenuWidgetNode node) {
        MenuText.push();
        MenuText.cursorX += node.x;
        MenuText.cursorY += node.y;

        if (node.draw != null) {
            MenuText.push();
            node.draw.draw(node);
            MenuText.pop();
        }

        for (int k = 0; k < 4; k++) {
            MenuWidgetNode child = node.children[k];
            if (child != null) pushPrimToList(child);
        }

        MenuText.pop();
    }

    public static void updateAndDraw() {
        int anyFlag = 0;
        int orderFlag = 0;
        MenuWidgetNode node = activeHead;

        while (node != null) {
            if (node.mode == 1) {
                node.drawState = 0;
                anyFlag |= node.cursorX;
            }

            node = node.next;
        }

        node = currentNode;

        while (node != null) {
            if (node.mode == 1) {
                node.drawState = orderFlag;
                orderFlag = 1;
            }

            node = node.parent;
        }

        node = activeHead;

        while (node != null) {
            if (node.mode == 1 && node.cursorY == 0) {
                int enabled;
                if (node.disabled != 0) enabled = 0;
                else enabled = node.drawState & 1;

                node.drawState = enabled;
                int extra = 0;
                if (anyFlag != 0 && node.cursorX == 0) extra = 1;
                node.drawState = enabled | extra;
                MenuText.dimmed = enabled | extra;
                MenuText.cursorX = 0;
                MenuText.cursorY = 0;
                MenuText.boxWidth = node.gridWidth;
                pushPrimToList(node);
                MenuText.cursorX = node.x;
                MenuText.cursorY = node.y;
                MenuText.dimmed = node.drawState;

                MenuPanel.drawFrame(node.gridWidth, node.visibleRows);

                Logger.debug("NodeX: " + node.x + ", NodeY: " + node.y + ", NodeGridWidth: " + node.gridWidth + ", NodeVisibleRows: " + node.visibleRows);
            }

            node = node.next;
        }

        if (activeHead != null) {
            Logger.debug("Opaque Size: " + PEHud.opaque.size() + ", Additive Size: " + PEHud.additive.size() + ", Subtract Size: " + PEHud.subtract.size() + ", CurrentNode Exists: " + (currentNode != null));
        }

    }

}