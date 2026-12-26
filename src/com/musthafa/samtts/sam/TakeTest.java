package com.musthafa.samtts.sam;

/** Desktop harness: prints the pieces the splitter makes, one per line. */
public final class TakeTest {
    public static void main(String[] args) {
        String rest = args[0];
        while (rest != null && rest.trim().length() > 0) {
            String[] piece = Text.take(rest, 190);
            rest = piece[1];
            if (piece[0].length() == 0) continue;
            System.out.println("PIECE:" + piece[0]);
        }
    }
}
