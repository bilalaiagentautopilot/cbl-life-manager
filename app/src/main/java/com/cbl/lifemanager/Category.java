package com.cbl.lifemanager;

public class Category {
    public String name;
    public String color;
    public String icon;

    public Category(String name, String color, String icon) {
        this.name = name;
        this.color = color == null ? "#0F766E" : color;
        this.icon = icon == null ? "book" : icon;
    }
}
