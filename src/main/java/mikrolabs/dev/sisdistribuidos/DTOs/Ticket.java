package mikrolabs.dev.sisdistribuidos.DTOs;

import com.google.gson.JsonObject;

public final class Ticket {
    private Ticket() {}

    public record EntryTicket(
            String ticketId,
            String licensePlate,
            String spotName,
            int floor,
            String type,
            String entryTime
    ) {}

    public record ExitReceipt(
            String ticketId,
            String licensePlate,
            String spotName,
            int floor,
            String entryTime,
            String exitTime,
            int durationMinutes,
            double amount
    ) {}

    public static Request enterVehicleRequest(String token, String licensePlate) {
        JsonObject data = new JsonObject();
        data.addProperty("token", token);
        data.addProperty("licensePlate", licensePlate);
        return new Request("entervehicle", data);
    }

    public static Request exitVehicleRequest(String token, String licensePlate, int durationMinutes) {
        JsonObject data = new JsonObject();
        data.addProperty("token", token);
        data.addProperty("licensePlate", licensePlate);
        data.addProperty("durationMinutes", durationMinutes);
        return new Request("exitvehicle", data);
    }
}
