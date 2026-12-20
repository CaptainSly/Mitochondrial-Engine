package com.duckcraftian.upf.pe.menu;

public class MenuText {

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

}