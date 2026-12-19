package com.inxups.inxvscore.client.guide;

import net.minecraft.Item;
import net.minecraft.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One snapshot per open guide. Only the selected item needs its full description. */
final class GuideCatalog {
    static final class Book {
        final ItemGuide.Registration registration;
        final Map<String, Chapter> chapters = new LinkedHashMap<>();

        Book(ItemGuide.Registration registration) {
            this.registration = registration;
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

    GuideCatalog(Map<String, ItemGuide.Registration> registrations, ItemStack initial) {
        registrations.forEach((namespace, registration) -> books.put(namespace, new Book(registration)));
        List<ItemStack> variants = new ArrayList<>();
        for (Item item : Item.itemsList) {
            if (item == null) continue;
            Book book = books.get(ItemGuide.namespace(item));
            if (book == null || item.getCreativeTab() == null) continue;
            variants.clear();
            if (item.getHasSubtypes()) item.getSubItems(item.itemID, item.getCreativeTab(), variants);
            if (variants.isEmpty()) variants.add(new ItemStack(item));
            for (ItemStack stack : variants) {
                if (stack.itemID == initial.itemID && stack.getItemSubtype() == initial.getItemSubtype()) {
                    if (selected == null) selected = add(book, initial);
                } else {
                    add(book, stack);
                }
            }
        }
        // Preserve the exact hovered stack, including custom names and non-creative variants.
        if (selected == null) selected = add(books.get(ItemGuide.namespace(initial.getItem())), initial);
        expandedBook = selected.book;
        expandedChapter = selected.chapter;
        rebuild();
    }

    private Row add(Book book, ItemStack stack) {
        String name = book.registration.category().apply(stack);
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
            rows.add(new Row(book, null, null, book.registration.name()));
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
