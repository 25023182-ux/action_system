package util;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;

public final class ClientJsonUtil {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ClientJsonUtil() {}

    public static <T> T fromJson(String json, Class<T> clazz) throws Exception {
        return MAPPER.readValue(json, clazz);
    }

    public static <T> List<T> fromJsonList(String json, Class<T> clazz) throws Exception {
        return MAPPER.readValue(
                json,
                MAPPER.getTypeFactory().constructCollectionType(List.class, clazz)
        );
    }

    public static String toJson(Object object) throws Exception {
        return MAPPER.writeValueAsString(object);
    }

    public static boolean isValidJson(String json) {
        if (json == null || json.isBlank()) {
            return false;
        }

        try {
            MAPPER.readTree(json);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}