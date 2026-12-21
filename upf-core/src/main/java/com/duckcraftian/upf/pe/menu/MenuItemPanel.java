package com.duckcraftian.upf.pe.menu;

import com.duckcraftian.upf.pe.item.PEInventory;
import org.tinylog.Logger;

import static com.duckcraftian.upf.pe.ParasiteEve.AYA_STATS;
import static com.duckcraftian.upf.pe.ParasiteEve.PEAUDIO;
import static com.duckcraftian.upf.system.DataTypeHelper.*;

public class MenuItemPanel {

    public static byte[] panelRec;
    public static int panelAt;
    public static int itemDiscardMode = 0;

    public static void createItemUsePanel(int itemId) {
        panelRec = PEInventory.lookupRecord(itemId);
        panelAt = PEInventory.recAt;
        int kind = u8(panelRec, panelAt + 6);
        if (kind < 10) Logger.error("Item Panel for Equipment (Kind below 10) not ported");
        else {
            MenuWidgetNode n = MenuWidget.createSimpleNode(0x37, null, null, 0);
            n.setDraw(MenuItemPanel::drawItemIcon);
            n.setUpdate(MenuItemPanel::handleItemInput);
            MenuWidget.setCurrentNode(n);
        }

        Logger.debug("ItemId: " + itemId + ", kind: " + kind + ", u8(panelRec, panelAt): 0x" + Integer.toHexString(u8(panelRec, panelAt)).toUpperCase() + ", u8(panelRec, panelAt + 4): 0x" + Integer.toHexString(u8(panelRec, panelAt + 4)).toUpperCase() + ", u8(panelRec, panelAt + 5): 0x" + Integer.toHexString(u8(panelRec, panelAt + 5)).toUpperCase());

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

        Logger.error("Item row count (number printing) not ported");
        MenuText.pop();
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