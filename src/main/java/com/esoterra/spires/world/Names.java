package com.esoterra.spires.world;

import com.esoterra.spires.city.Rand;

/** What the cities were called. */
final class Names {
    private Names() {}

    private static final String[] FIRST = {"Al", "Ama", "Ar", "Ath", "Bel", "Cal", "Cer", "Dal", "El", "Eri", "Fal", "Gal", "Hal", "Il", "Iv", "Ka", "Lor", "Lu", "Mar", "Mel", "Mir", "Na", "Ner", "Ol", "Or", "Pel", "Ras",
            "Sel", "Ser", "Sol", "Ta", "Tel", "Tha", "Um", "Val", "Ver", "Vol", "Yl", "Ys", "Zar"};
    private static final String[] MID = {"a", "ae", "ami", "ane", "ara", "ava", "e", "ela", "ema", "eri", "i", "ila", "ina", "iru", "o", "ola", "ona", "ori", "u", "uma", "ura"};
    private static final String[] LAST = {"dis", "dor", "dra", "lis", "lon", "mar", "mir", "nar", "neth", "nis", "ra", "ris", "rune", "sar", "seth", "sor", "tha", "thea", "this", "thys", "tor", "ven", "vis", "zeth"};

    static String of(long seed) {
        Rand r = new Rand(Rand.hash(seed, 0x4E41, 0x4D45));
        String a = FIRST[r.below(FIRST.length)], b = MID[r.below(MID.length)], c;
        // a name does not stammer
        do c = LAST[r.below(LAST.length)]; while (b.indexOf(c.charAt(0)) >= 0 || a.toLowerCase(java.util.Locale.ROOT).indexOf(c.charAt(0)) >= 0);
        // two vowels never meet
        return "aeiou".indexOf(a.charAt(a.length() - 1)) >= 0 ? a + c : a + b + c;
    }
}
