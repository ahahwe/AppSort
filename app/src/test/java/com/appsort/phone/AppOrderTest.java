package com.appsort.phone;

import java.text.Collator;
import java.util.Locale;
import org.junit.Test;
import static org.junit.Assert.assertTrue;

public class AppOrderTest {
    private final Collator names = Collator.getInstance(Locale.ENGLISH);

    private int compare(int mode) {
        return AppOrder.compare(mode, names, "Alpha", "Zulu", 2000, 1000, "a", "z");
    }

    @Test public void alphabeticSortsInBothDirections() {
        assertTrue(compare(0) < 0);
        assertTrue(compare(1) > 0);
    }

    @Test public void installationTimeSortsInBothDirections() {
        assertTrue(compare(2) > 0);
        assertTrue(compare(3) < 0);
    }

    @Test public void equalLabelsAndInstallTimesUseStablePackageOrder() {
        for (int mode = 0; mode < 4; mode++) {
            assertTrue(AppOrder.compare(mode, names, "App", "App", 1000, 1000, "a", "b") < 0);
        }
    }
}
