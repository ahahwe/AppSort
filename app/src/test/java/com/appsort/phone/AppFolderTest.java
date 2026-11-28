package com.appsort.phone;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class AppFolderTest {
    @Test public void recognizesCommonAppsWithoutMetadata() {
        assertEquals(AppFolder.MONEY, AppFolder.classify("CIMB Bank PH", -1, false));
        assertEquals(AppFolder.MONEY, AppFolder.classify("UnionDigital", -1, false));
        assertEquals(AppFolder.CREATE, AppFolder.classify("Hailuo AI", -1, false));
        assertEquals(AppFolder.GAMES, AppFolder.classify("MechaStick Fighter", -1, false));
        assertEquals(AppFolder.SOCIAL, AppFolder.classify("WA Business", -1, false));
    }
    @Test public void usesAndroidMetadataAndKeepsUnclassifiedApps() {
        assertEquals(AppFolder.GAMES, AppFolder.classify("Sample", 0, false));
        assertEquals(AppFolder.WORK, AppFolder.classify("Sample", 7, false));
        assertEquals(AppFolder.OTHER, AppFolder.classify("Sample", -1, false));
    }
}
