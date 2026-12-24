package com.chaoshelper.all.utils.other;

import java.util.Comparator;
import java.util.List;

public final class JavaUtility {
    private JavaUtility() {}

    public static <T> void sortedInsert(List<T> list, T element, Comparator<T> comparator) {
        int i = 0;
        while (i < list.size() && comparator.compare(list.get(i), element) < 0) {
            i++;
        }
        list.add(i, element);
    }
}
