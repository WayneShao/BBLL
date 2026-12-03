package com.xx.blbl.network;

/* Ported from classes.dex. */
public interface NetResultCallback<T> {
    void onFailure(Throwable th);

    void onResponse(T t7);
}
