package com.phonebox.app;

import android.content.SharedPreferences;

/** Colours. Chosen in the Settings screen and saved on the phone. */
final class Theme {
    static final String[] NAMES = {"Dark", "AMOLED", "Light", "Neon"};
    // background, card, line, text, muted text
    private static final int[][] SETS = {
        {0xFF0B0D10, 0xFF14181D, 0xFF232A32, 0xFFE8EDF2, 0xFF7D8894},
        {0xFF000000, 0xFF0A0A0A, 0xFF1A1A1A, 0xFFF2F2F2, 0xFF7A7A7A},
        {0xFFF4F6F8, 0xFFFFFFFF, 0xFFDDE2E8, 0xFF14181D, 0xFF667280},
        {0xFF07060F, 0xFF110E20, 0xFF2A2150, 0xFFE8E6FF, 0xFF8A84C0},
    };
    static final int[] ACCENTS = {0xFFFFC531, 0xFF3DDC84, 0xFF4DA3FF, 0xFFFF3DF5, 0xFFFF5D5D, 0xFFAAAAAA};
    static final int OK = 0xFF3DDC84, WARN = 0xFFFFC531, BAD = 0xFFFF5D5D;

    static int index, accentIndex, bg, card, line, fg, mut, accent;

    static void load(SharedPreferences p) {
        index = Math.max(0, Math.min(NAMES.length - 1, p.getInt("theme", 0)));
        accentIndex = Math.max(0, Math.min(ACCENTS.length - 1, p.getInt("accent", 0)));
        int[] s = SETS[index];
        bg = s[0];
        card = s[1];
        line = s[2];
        fg = s[3];
        mut = s[4];
        accent = ACCENTS[accentIndex];
    }
}
