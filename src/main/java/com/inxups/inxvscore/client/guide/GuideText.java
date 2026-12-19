package com.inxups.inxvscore.client.guide;

import com.inxups.inxvscore.client.font.GuiFont;

import java.util.function.Consumer;

final class GuideText {
    private GuideText() {}

    static void wrap(GuiFont font, String text, int textWidth, Consumer<String> output) {
        for (String paragraph : text.split("\\R")) {
            while (!paragraph.isEmpty()) {
                int end = 1;
                while (end < paragraph.length() && font.getStringWidth(paragraph.substring(0, end + 1)) <= textWidth) end++;
                if (end < paragraph.length() && paragraph.charAt(end) < 128) {
                    int space = paragraph.lastIndexOf(' ', end);
                    if (space > end / 2) end = space;
                }
                output.accept(paragraph.substring(0, end).trim());
                paragraph = paragraph.substring(end).stripLeading();
            }
        }
    }

    static String fit(GuiFont font, String text, int limit) {
        if (font.getStringWidth(text) <= limit) return text;
        int end = text.length();
        while (end > 0 && font.getStringWidth(text.substring(0, end) + "...") > limit) end--;
        return text.substring(0, end) + "...";
    }
}
