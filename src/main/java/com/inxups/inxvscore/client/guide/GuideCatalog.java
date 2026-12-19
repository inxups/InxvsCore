package com.inxups.inxvscore.client.guide;

import net.minecraft.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One snapshot per open guide. Only the selected item needs its full description. */
final class GuideCatalog {
    static final class Book {
        final String name;
        final Map<String, Chapter> chapters = new LinkedHashMap<>();

        Book(String name) {
            this.name = name;
        }
    }

    static final class Chapter {
        final String name;
        final List<Row> items = new ArrayList<>();

        Chapter(String name) { this.name = name; }
    }

    // A mod header has no chapter, a chapter header has no stack.
    record Row(Book book, Chapter chapter, ItemStack stack, String name) {}

    private final Map<String, Book> books = new LinkedHashMap<>();
    final List<Row> rows = new ArrayList<>();
    private Book expandedBook;
    private Chapter expandedChapter;
    Row selected;

    GuideCatalog(Map<ItemGuide.Key, ItemGuide.Registration> registrations, ItemStack initial) {
        Map<ItemGuide.Key, ItemStack> icons = new LinkedHashMap<>();
        for (var entry : registrations.entrySet()) {
            ItemStack icon = entry.getValue().icon();
            var item = icon.getItem();
            if (entry.getKey().subtype() != null) {
                icons.put(entry.getKey(), icon);
                continue;
            }
            if (item.getHasSubtypes() && item.getCreativeTab() != null) {
                List<ItemStack> variants = new ArrayList<>();
                item.getSubItems(item.itemID, item.getCreativeTab(), variants);
                variants.removeIf(variant -> variant.itemID != icon.itemID);
                for (ItemStack variant : variants) {
                    icons.putIfAbsent(ItemGuide.Key.of(variant), variant);
                }
                if (!variants.isEmpty()) continue;
            }
            icons.putIfAbsent(ItemGuide.Key.of(icon), icon);
        }
        icons.put(ItemGuide.Key.of(initial), initial);
        for (ItemStack stack : icons.values()) {
            String namespace = ItemGuide.namespace(stack.getItem());
            Book book = books.computeIfAbsent(namespace == null ? "minecraft" : namespace, Book::new);
            Row row = add(book, stack);
            if (stack == initial) selected = row;
        }
        expandedBook = selected.book;
        expandedChapter = selected.chapter;
        rebuild();
    }

    private Row add(Book book, ItemStack stack) {
        String name = ItemGuide.lookup(stack).chapter().get();
        Chapter chapter = book.chapters.computeIfAbsent(name, Chapter::new);
        ItemStack icon = stack.copy();
        icon.stackSize = 1;
        Row row = new Row(book, chapter, icon, icon.getDisplayName());
        chapter.items.add(row);
        return row;
    }

    private void rebuild() {
        rows.clear();
        for (Book book : books.values()) {
            if (book.chapters.isEmpty()) continue;
            rows.add(new Row(book, null, null, book.name));
            if (book != expandedBook) continue;
            for (Chapter chapter : book.chapters.values()) {
                rows.add(new Row(book, chapter, null, chapter.name));
                if (chapter == expandedChapter) rows.addAll(chapter.items);
            }
        }
    }

    boolean expanded(Row row) {
        return row.chapter == null ? row.book == expandedBook : row.chapter == expandedChapter;
    }

    void index() {
        expandedChapter = null;
        rebuild();
    }

    int toggle(Row header) {
        if (header.chapter == null) {
            expandedBook = expanded(header) ? null : header.book;
            expandedChapter = null;
        } else {
            expandedChapter = expanded(header) ? null : header.chapter;
        }
        rebuild();
        return rows.indexOf(header);
    }
}
