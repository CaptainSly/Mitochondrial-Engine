package com.duckcraftian.upf.pe.menu;

public class MenuWidgetNode {

    MenuWidgetNode next, parent, popupNode;
    final MenuWidgetNode[] children = new MenuWidgetNode[4];

    int x, y, mode, selectedBase, flags;

    MenuUpdate update;
    MenuDraw draw;

    int xLimit, yLimit, scrollY, scrollAdjust, targetY, layoutFlags, hasScroll;
    int visibleRowsMirror, auxIndex;

    int gridWidth, visibleRows, drawState, disabled, cursorX, cursorY;
    int appearance;

    public void setDraw(MenuDraw draw) {
        this.draw = draw;
    }

    public void setUpdate(MenuUpdate update) {
        this.update = update;
    }

}