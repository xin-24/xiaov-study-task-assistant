package com.example.xiaovtask.util;

import com.example.xiaovtask.BuildConfig;
import com.example.xiaovtask.constant.AppConstants;

import java.util.ArrayList;
import java.util.List;

/** Builds the current debug endpoint candidates in one place for all remote services. */
public class BackendUrlProvider {
    public List<String> buildUrls(String path) {
        List<String> urls = new ArrayList<>();
        addUrl(urls, BuildConfig.BACKEND_REVERSE_BASE_URL, path);
        addUrl(urls, BuildConfig.BACKEND_BASE_URL, path);
        addUrl(urls, BuildConfig.BACKEND_LAN_BASE_URL, path);
        return urls;
    }

    private void addUrl(List<String> urls, String baseUrl, String path) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            return;
        }
        String url = baseUrl.trim() + AppConstants.API_PREFIX + path;
        if (!urls.contains(url)) {
            urls.add(url);
        }
    }
}
