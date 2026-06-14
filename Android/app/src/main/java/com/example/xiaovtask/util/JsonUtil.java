package com.example.xiaovtask.util;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

public final class JsonUtil {
    private JsonUtil() {
    }

    public static String stringListToJson(List<String> values) {
        JSONArray array = new JSONArray();
        if (values == null) {
            return array.toString();
        }
        for (String value : values) {
            array.put(value);
        }
        return array.toString();
    }

    public static List<String> jsonToStringList(String json) throws JSONException {
        List<String> values = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) {
            return values;
        }
        JSONArray array = new JSONArray(json);
        for (int i = 0; i < array.length(); i++) {
            values.add(array.optString(i));
        }
        return values;
    }

    public static String intListToJson(List<Integer> values) {
        JSONArray array = new JSONArray();
        if (values == null) {
            return array.toString();
        }
        for (Integer value : values) {
            array.put(value);
        }
        return array.toString();
    }

    public static List<Integer> jsonToIntList(String json) throws JSONException {
        List<Integer> values = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) {
            return values;
        }
        JSONArray array = new JSONArray(json);
        for (int i = 0; i < array.length(); i++) {
            values.add(array.optInt(i));
        }
        return values;
    }
}
