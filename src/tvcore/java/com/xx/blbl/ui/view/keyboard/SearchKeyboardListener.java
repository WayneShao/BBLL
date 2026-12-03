package com.xx.blbl.ui.view.keyboard;

/**
 * Contract between the search keyboard and the page that owns the search input.
 *
 * <p>Every operation the keyboard needs is expressed here, so {@code
 * KeyboardView} never reaches into the page's fields.</p>
 */
public interface SearchKeyboardListener {

    /** Clears the current input and its suggestions. */
    void onClearInput();

    /** Deletes the last character of the current input. */
    void onBackspace();

    /** Appends {@code str} to the current input. */
    void onAppendText(String str);

    /** Submits the current input as a search. */
    void onSubmitSearch();

    /**
     * Clears the search input, its suggestions and any open chooser state.
     * Called once for a single clear-button press.
     */
    void clearSearchInput();

    /**
     * Submits the current search input, trimmed the way the shipped page did
     * before handing it to {@link #o0()}. Called once for a single
     * search-button press.
     */
    void submitSearchInput();
}
