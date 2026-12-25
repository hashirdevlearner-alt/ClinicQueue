
package com.clinic;

import jakarta.servlet.http.*;
import java.util.*;

public final class View {

    private View() {}

    // HTML Escaping - XSS Protection
    public static String h(Object o) {

        if (o == null) {
            return "";
        }

        return o.toString()
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;");
    }

    // Secure CSRF Token Rendering
    public static String csrf(HttpServletRequest r) {

        HttpSession session = r.getSession(false);

        if (session == null) {
            return "";
        }

        Object token = session.getAttribute("csrf");

        return token instanceof String ? h(token) : "";
    }

    // Safe Database Result Handling
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> rows(
            HttpServletRequest r, String key) {

        Object data = r.getAttribute(key);

        if (!(data instanceof List<?>)) {
            return List.of();
        }

        List<?> list = (List<?>) data;

        for (Object item : list) {

            if (!(item instanceof Map<?, ?>)) {
                return List.of();
            }
        }

        return (List<Map<String, Object>>) data;
    }
}
