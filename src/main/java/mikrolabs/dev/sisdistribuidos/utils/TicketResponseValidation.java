package mikrolabs.dev.sisdistribuidos.utils;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import mikrolabs.dev.sisdistribuidos.DTOs.Ticket;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class TicketResponseValidation {
    private static final DateTimeFormatter BR_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter BR_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private TicketResponseValidation() {}

    public record FormattedDateTime(String date, String time, String combined) {}

    public static Ticket.EntryTicket readEntryTicket(JsonElement data) {
        if (data == null || !data.isJsonObject()) {
            throw new IllegalArgumentException("Resposta de ticket de entrada inválida.");
        }
        JsonObject obj = data.getAsJsonObject();
        String ticketId = readRequiredString(obj.get("ticketId"), "ticketId");
        String licensePlate = readRequiredString(obj.get("licensePlate"), "licensePlate");
        String spotName = readRequiredString(obj.get("spotName"), "spotName");
        int floor = readRequiredInt(obj.get("floor"), "floor");
        String type = readRequiredString(obj.get("type"), "type");
        if (!FieldValidation.validType(type)) {
            throw new IllegalArgumentException("Tipo de vaga inválido no ticket: " + type);
        }
        String entryTime = readRequiredString(obj.get("entryTime"), "entryTime");
        return new Ticket.EntryTicket(ticketId, licensePlate, spotName, floor, type, entryTime);
    }

    public static Ticket.ExitReceipt readExitReceipt(JsonElement data) {
        if (data == null || !data.isJsonObject()) {
            throw new IllegalArgumentException("Resposta de comprovante de saída inválida.");
        }
        JsonObject obj = data.getAsJsonObject();
        String ticketId = readRequiredString(obj.get("ticketId"), "ticketId");
        String licensePlate = readRequiredString(obj.get("licensePlate"), "licensePlate");
        String spotName = readRequiredString(obj.get("spotName"), "spotName");
        int floor = readRequiredInt(obj.get("floor"), "floor");
        String entryTime = readRequiredString(obj.get("entryTime"), "entryTime");
        String exitTime = readRequiredString(obj.get("exitTime"), "exitTime");
        int durationMinutes = readRequiredInt(obj.get("durationMinutes"), "durationMinutes");
        if (durationMinutes <= 0) {
            throw new IllegalArgumentException("Duração inválida na resposta: " + durationMinutes);
        }
        double amount = readRequiredAmount(obj.get("amount"), "amount");
        if (amount < 0) {
            throw new IllegalArgumentException("Valor de cobrança inválido: " + amount);
        }
        return new Ticket.ExitReceipt(
                ticketId,
                licensePlate,
                spotName,
                floor,
                entryTime,
                exitTime,
                durationMinutes,
                amount
        );
    }

    public static FormattedDateTime formatIsoDateTime(String rawIso) {
        if (rawIso == null || rawIso.isBlank()) {
            return new FormattedDateTime("—", "—", "—");
        }
        String trimmed = rawIso.trim();
        try {
            LocalDateTime dt = LocalDateTime.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            String d = dt.format(BR_DATE_FMT);
            String t = dt.format(BR_TIME_FMT);
            return new FormattedDateTime(d, t, d + " às " + t);
        } catch (DateTimeParseException ignored) {
        }
        try {
            OffsetDateTime odt = OffsetDateTime.parse(trimmed, DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            String d = odt.format(BR_DATE_FMT);
            String t = odt.format(BR_TIME_FMT);
            return new FormattedDateTime(d, t, d + " às " + t);
        } catch (DateTimeParseException ignored) {
        }
        int sep = trimmed.indexOf('T');
        if (sep < 0) sep = trimmed.indexOf(' ');
        if (sep > 0 && sep < trimmed.length() - 1) {
            String d = trimmed.substring(0, sep);
            String t = trimmed.substring(sep + 1);
            return new FormattedDateTime(d, t, d + " " + t);
        }
        return new FormattedDateTime(trimmed, "—", trimmed);
    }

    private static String readRequiredString(JsonElement value, String field) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Campo obrigatório inválido: " + field);
        }
        String text = value.getAsString();
        if (text.isBlank()) {
            throw new IllegalArgumentException("Campo obrigatório em branco: " + field);
        }
        return text;
    }

    private static int readRequiredInt(JsonElement value, String field) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Campo numérico inválido: " + field);
        }
        try {
            return new BigDecimal(value.getAsString()).intValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            throw new IllegalArgumentException("Campo deve ser inteiro: " + field, e);
        }
    }

    private static double readRequiredAmount(JsonElement value, String field) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Campo numérico inválido: " + field);
        }
        double d = value.getAsDouble();
        if (Double.isNaN(d) || Double.isInfinite(d)) {
            throw new IllegalArgumentException("Valor numérico inválido: " + field);
        }
        return d;
    }
}
