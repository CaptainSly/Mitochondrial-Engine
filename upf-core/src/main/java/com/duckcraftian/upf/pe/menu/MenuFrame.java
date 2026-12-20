package com.duckcraftian.upf.pe.menu;

public class MenuFrame {

    public static int commandResult;

    public static int run() {
        commandResult = 0;
        MenuInput.dispatch();
        return commandResult;
    }

}