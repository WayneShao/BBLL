package com.xx.blbl.network;

import android.content.Context;
import com.google.gson.Gson;
import java.io.IOException;
import java.lang.reflect.Type;
import java.util.Objects;
import okhttp3.ResponseBody;
import retrofit2.Converter;

public final class MyResponseBodyConverter<T> implements Converter<ResponseBody, T> {
    private final Gson gson;
    private final Type type;

    public MyResponseBodyConverter(Gson gson, Type type, Context context) {
        this.gson = Objects.requireNonNull(gson, "gson");
        this.type = Objects.requireNonNull(type, "type");
        Objects.requireNonNull(context, "context");
    }

    @Override
    public T convert(ResponseBody value) throws IOException {
        String text = Objects.requireNonNull(value, "value").string();
        try {
            return gson.fromJson(text, type);
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}
