package com.krikbuzz.util;

import java.util.List;

/** Fictional squads for the demo match. Odd innings: team A bats. Even innings: team B bats. */
public final class Teams {
    private Teams() { }
    public static final List<String> A = List.of("R. Verma", "A. Kapoor", "S. Iyer", "K. Nair", "V. Rao", "M. Singh",
            "H. Patel", "D. Chauhan", "P. Menon", "T. Reddy", "N. Gill");
    public static final List<String> B = List.of("J. Carter", "L. Walsh", "B. Hughes", "O. Mason", "C. Dawson", "E. Fraser",
            "G. Holt", "I. Barlow", "F. Doyle", "Z. Kemp", "W. Pryce");

    public static boolean teamABats(int inningsNo) { return inningsNo % 2 == 1; }
    public static List<String> batting(int inningsNo) { return teamABats(inningsNo) ? A : B; }
    public static List<String> bowling(int inningsNo) { return teamABats(inningsNo) ? B : A; }
    /** Five bowlers rotate over by over. */
    public static String bowler(int inningsNo, int over) { return bowling(inningsNo).get(6 + over % 5); }
}
