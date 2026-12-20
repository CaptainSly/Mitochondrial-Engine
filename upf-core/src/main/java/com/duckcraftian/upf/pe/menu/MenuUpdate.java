package com.duckcraftian.upf.pe.menu;

@FunctionalInterface
public interface MenuUpdate {

    int update(MenuWidgetNode node, int flags);

}