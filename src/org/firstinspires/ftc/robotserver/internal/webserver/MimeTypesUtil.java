package org.firstinspires.ftc.robotserver.internal.webserver;

import java.util.Map;

public final class MimeTypesUtil {
    private static final Map<String, String> TYPES = Map.of("html", "text/html", "js", "application/javascript", "css", "text/css",
            "json", "application/json", "png", "image/png", "svg", "image/svg+xml", "woff", "font/woff", "woff2", "font/woff2");

    private MimeTypesUtil() {}

    public static String determineMimeType(String path) {
        return TYPES.getOrDefault(path.substring(path.lastIndexOf('.') + 1), "application/octet-stream");
    }
}
