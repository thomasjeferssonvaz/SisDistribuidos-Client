package mikrolabs.dev.sisdistribuidos.utils;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

public final class ProfileResponseValidation {
    private ProfileResponseValidation() {}

    public record ProfileData(String name, String username, String role) {
        public ProfileData(String name, String username) {
            this(name, username, null);
        }
    }

    public static List<ProfileData> readUsersList(JsonElement data) {
        if (data == null || !data.isJsonArray()) {
            throw new IllegalArgumentException("Resposta de usuários inválida: esperado array JSON.");
        }
        JsonArray array = data.getAsJsonArray();
        List<ProfileData> users = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            if (element == null || !element.isJsonObject()) {
                throw new IllegalArgumentException("Item de usuário inválido.");
            }
            JsonObject obj = element.getAsJsonObject();
            String name = readText(obj.get("name"));
            String username = readText(obj.get("username"));
            String role = readRole(obj.get("role"));
            if (username == null || name == null) {
                throw new IllegalArgumentException("Usuário retornado sem nome ou username válido.");
            }
            users.add(new ProfileData(name, username, role != null ? role : "user"));
        }
        return users;
    }

    public static ProfileData readData(JsonElement data) {
        if (data == null || !data.isJsonObject()) return null;

        JsonObject object = data.getAsJsonObject();
        String name = readText(object.get("name"));
        String username = readText(object.get("username"));
        String role = readRole(object.get("role"));
        return name == null && username == null && role == null ? null : new ProfileData(name, username, role);
    }

    private static String readText(JsonElement value) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return null;
        String text = value.getAsString();
        return text.isBlank() ? null : text;
    }

    private static String readRole(JsonElement value) {
        String text = readText(value);
        if (text == null) return null;
        String trimmed = text.trim();
        return FieldValidation.validRole(trimmed) ? trimmed : null;
    }
}
