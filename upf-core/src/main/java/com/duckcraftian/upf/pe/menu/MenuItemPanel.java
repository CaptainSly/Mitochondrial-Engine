package com.duckcraftian.upf.pe.menu;

import com.duckcraftian.upf.pe.item.PEInventory;
import org.tinylog.Logger;

import static com.duckcraftian.upf.pe.ParasiteEve.AYA_STATS;
import static com.duckcraftian.upf.pe.ParasiteEve.PEAUDIO;
import static com.duckcraftian.upf.system.DataTypeHelper.*;

public class MenuItemPanel {

    public static byte[] actionRec;
    public static byte[] panelRec;
    public static int panelAt, actionAt;
    public static int itemUsable;
    public static int itemDiscardMode = 0;
    public static int layoutLocked = 0;

    public static void createItemUsePanel(int itemId) {
        panelRec = PEInventory.lookupRecord(itemId);
        panelAt = PEInventory.recAt;
        int kind = u8(panelRec, panelAt + 6);
        if (kind < 10) {
            MenuWidgetNode n5 = MenuWidget.createSimpleNode(5, null, null, 0);
            MenuWidgetNode list5 = MenuWidget.createNode(5, n5, n5);
            n5.setDraw(MenuItemPanel::drawEquipStatsPanel);
            n5.setUpdate(MenuItemPanel::handleItemInput);
            n5.gridWidth = 0x80;

            MenuWidget.offsetPosition(n5, 0x44, 0x14);
            list5.setDraw(MenuItemPanel::drawSelectedItemList);
            MenuWidget.clearColumnLayout(list5);
            MenuWidget.setCurrentNode(n5);
            list5.auxIndex = -1;
            MenuWidgetNode n6 = MenuWidget.createSimpleNode(6, null, null, 0);
            n6.gridWidth = 0x80;
            MenuWidget.offsetPosition(n6, 0x44, 0x14);
            MenuWidgetNode list6 = MenuWidget.createNode(6, n6, n6);
            list6.setDraw(MenuItemPanel::drawEquipItemDetailPanel);
            MenuWidget.clearColumnLayout(list6);
            list6.drawState = 0x3E;
            resizeList(list6, u8(panelRec, panelAt + 0x14));
            if (kind != 9) itemUsable = 1;
            else itemUsable = 0;
        } else {
            MenuWidgetNode n = MenuWidget.createSimpleNode(0x37, null, null, 0);
            n.setDraw(MenuItemPanel::drawItemIcon);
            n.setUpdate(MenuItemPanel::handleItemInput);
            MenuWidget.setCurrentNode(n);
        }

        MenuWidgetNode h = MenuWidget.createSimpleNode(0x13, null, null, 0);
        h.setDraw(MenuItemPanel::drawItemName);
        MenuInput.initQueue();
    }

    public static void drawItemName(MenuWidgetNode node) {
        MenuText.cursorX += 4;
        MenuText.cursorY += 4;
        int itemId = u8(panelRec, panelAt + 4);
        int at = MenuText.lookupText(2, itemId - 1);
        MenuText.printRawText(AYA_STATS.dataPack, at);
    }


    public static void drawItemIcon(MenuWidgetNode node) {
        MenuText.cursorX += 6;
        MenuText.cursorY += 6;
        cursorRenderData(panelRec, panelAt);
    }

    public static void drawEquipStatsDelta(byte[] rec, int at) {
        int base;
        if (itemUsable != 0) base = 0x7C;
        else base = 0x7F;

        MenuText.cursorX += 4;
        MenuText.cursorY += 28;
        MenuText.allocSprite(base);
        MenuText.cursorY += 14;
        MenuText.allocSprite(base + 1);
        MenuText.cursorY += 14;
        MenuText.allocSprite(base + 2);

        if (layoutLocked != 0 && MenuWidget.getCurrentNode().selectedBase == 7) {
            MenuText.cursorX += 24;
            MenuText.cursorY += 14;
            return;
        }

        MenuText.cursorX += 30;
        MenuText.cursorY -= 28;

        for (int s = 0; s < 3; s++) {
            int value = u8(rec, at + 7 + s) + s16LE(rec, at + 0x0E + s * 2);
            if (value >= 1000) value = 999;
            MenuText.printGlyphNumber(value, 4);
            MenuText.cursorX -= 36;
            MenuText.cursorY += 14;
        }
    }

    public static void drawEquipStatsPanel(MenuWidgetNode node) {
        drawEquipStatsDelta(panelRec, panelAt);
        MenuText.cursorX += 42;
        MenuText.cursorY -= 12;
        MenuText.printNumberWidth(u8(panelRec, panelAt + 9), 4, false);
        MenuText.cursorX += 5;
        MenuText.printNumberWidth(s16LE(panelRec, panelAt + 0x12), 4, true);
        MenuText.cursorX -= 45;
        MenuText.cursorY -= 14;
        MenuText.printNumberWidth(u8(panelRec, panelAt + 8), 4, false);
        MenuText.cursorX += 5;
        MenuText.printNumberWidth(s16LE(panelRec, panelAt + 0x10), 4, true);
        MenuText.cursorX -= 45;
        MenuText.cursorY -= 14;
        MenuText.printNumberWidth(u8(panelRec, panelAt + 7), 4, false);
        MenuText.cursorX += 5;
        MenuText.printNumberWidth(s16LE(panelRec, panelAt + 0x0E), 4, true);
        MenuText.cursorX -= 45;
        MenuText.cursorY -= 10;
        MenuText.allocSprite(0x87);
        MenuText.cursorX += 25;
        MenuText.allocSprite(0x88);
    }

    public static void drawSelectedItemList(MenuWidgetNode node) {
        MenuWidget.drawList(node, MenuItemPanel::drawSelectedItemRow);
    }

    public static void drawEquipItemDetailPanel(MenuWidgetNode node) {
        MenuWidget.activeWidget = node;
        actionRec = panelRec;
        actionAt = panelAt;
        MenuWidget.drawList(node, MenuItemPanel::drawActionCodeItem);
    }

    public static void resizeList(MenuWidgetNode n, int itemCount) {
        n.yLimit = (itemCount + n.gridWidth - 1) / n.gridWidth;
        int hasScroll = 0;
        if (n.gridWidth == 2) hasScroll = itemCount & 1;
        n.hasScroll = hasScroll;

        if (n.cursorY >= n.yLimit) n.cursorY = n.yLimit - 1;
        if (n.hasScroll != 0 && n.cursorX == 1 && n.cursorY == n.yLimit - 1) n.cursorX = 0;
        int oldRows = n.visibleRows;
        int newRows = n.visibleRowsMirror;
        if (n.yLimit < newRows) newRows = n.yLimit;
        n.visibleRows = newRows;
        if (n.yLimit - newRows < n.scrollY) n.scrollY = n.yLimit - newRows;
        MenuWidgetNode p = n.parent;
        if (p != null && p.mode == 1) p.visibleRows += n.disabled * (n.visibleRows - oldRows);
        if (n.popupNode == null && n.visibleRowsMirror < n.yLimit) {
            Logger.error("Scroll Popup not ported");
        }
    }

    public static void cursorRenderData(byte[] rec, int at) {
        if ((u8(rec, at + 5) & 0x10) != 0) {
            Logger.error("Generic-Description Item Text not Ported");
            return;
        }

        int itemId = u8(rec, at + 4);
        int textAt = MenuText.lookupText(1, itemId - 1);
        drawSlotRow(rec, at, textAt);
    }

    public static void drawSlotRow(byte[] rec, int at, int textAt) {
        MenuText.push();
        int kind = u8(rec, at + 6);
        if (kind < 8) {
            int cap = u8(rec, at + 9) + s16LE(rec, at + 0x12);
            int ammo = u16LE(rec, at + 0x0A);
            if (cap < 1000) {
                if (ammo == cap) MenuText.allocSprite(0x69);
            } else if (ammo == 999) {
                MenuText.allocSprite(0x69);
            }
        }

        MenuText.allocSprite(u8(rec, at) - 1);
        MenuText.cursorX += 0x12;
        if (textAt >= 0) MenuText.printRawText(AYA_STATS.dataPack, textAt);
        if (kind == 0 || (kind >= 8 && kind < 0x13)) {
            MenuText.pop();
            return;
        }

        MenuText.cursorX += 0x56;
        int sprite;
        if (kind < 8) {
            if (kind <= 4) sprite = 0x1F;
            else sprite = kind + 0x1A;
        } else sprite = kind + 0xC;

        MenuText.allocSprite(sprite);
        MenuText.cursorY += 5;
        MenuText.printNumberWidth(u16LE(rec, at + 0x0A), 3, false);
        MenuText.pop();
    }

    public static void drawActionCodeItem(int cell) {
        int tailCount = u8(actionRec, actionAt + 0x14);
        if (cell < tailCount) {
            int code = u8(actionRec, actionAt + 0x15 + cell) & 0x1F;
            if (code == 0) return;
            if (itemUsable != 0) MenuText.allocSprite(code + 0x22);
            else MenuText.allocSprite(code + 0x36);
        } else MenuText.allocSprite(0x46);
    }

    public static void drawSelectedItemRow(int i) {
        cursorRenderData(panelRec, panelAt);
    }

    public static int handleItemInput(MenuWidgetNode node, int flags) {
        if ((flags & 0x10040) != 0) {
            if (itemDiscardMode != 0) {
                itemDiscardMode = 0;
                MenuFrame.commandResult = u8(panelRec, panelAt + 4) + 3;
            } else MenuFrame.commandResult = -1;

            MenuWidget.initPool();
            PEAUDIO.playCommonSfx(0x44C, 0, 0x80, 0x7F);
        }

        return 1;
    }


}