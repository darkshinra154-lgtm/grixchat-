package com.darkshinra.amdarkchat.utils;

public interface ResultCallback<T> {
    void onSuccess(T data);
    void onError(String message, int httpCode);
}
