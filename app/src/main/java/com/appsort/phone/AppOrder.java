package com.appsort.phone;

import java.text.Collator;

final class AppOrder {
    private AppOrder() {}

    static int compare(int mode, Collator collator, String left, String right,
                       long leftTime, long rightTime, String leftId, String rightId) {
        int result = mode < 2 ? collator.compare(left, right) : Long.compare(leftTime, rightTime);
        if (mode == 1 || mode == 3) result = -result;
        return result == 0 ? leftId.compareTo(rightId) : result;
    }
}
