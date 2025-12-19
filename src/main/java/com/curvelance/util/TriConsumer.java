package com.curvelance.util;

public interface TriConsumer<T, U, V> {
    void accept(T val1, U val2, V val3);
}
