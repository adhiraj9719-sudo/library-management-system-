package com.library.model;

public record Book(int id, String title, String author, String genre, int totalCopies, int availableCopies) {

    public boolean isAvailable() {
        return availableCopies > 0;
    }

    public Book withId(int newId) {
        return new Book(newId, title, author, genre, totalCopies, availableCopies);
    }
}
