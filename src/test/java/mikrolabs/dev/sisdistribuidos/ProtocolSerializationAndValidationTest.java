package mikrolabs.dev.sisdistribuidos;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mikrolabs.dev.sisdistribuidos.DTOs.Request;
import mikrolabs.dev.sisdistribuidos.DTOs.Response;
import mikrolabs.dev.sisdistribuidos.DTOs.Ticket;
import mikrolabs.dev.sisdistribuidos.DTOs.User;
import mikrolabs.dev.sisdistribuidos.DTOs.Vaga;
import mikrolabs.dev.sisdistribuidos.DTOs.Vehicle;
import mikrolabs.dev.sisdistribuidos.utils.FieldValidation;
import mikrolabs.dev.sisdistribuidos.utils.LoginResponseValidation;
import mikrolabs.dev.sisdistribuidos.utils.ProfileResponseValidation;
import mikrolabs.dev.sisdistribuidos.utils.TicketResponseValidation;
import mikrolabs.dev.sisdistribuidos.utils.VagaResponseValidation;
import mikrolabs.dev.sisdistribuidos.utils.VehicleResponseValidation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProtocolSerializationAndValidationTest {

    @Test
    void testUserRequestBuildersConformToProtocol() {
        Request login = User.loginRequest("alice", "Senha@123");
        assertEquals("login", login.method());
        assertEquals("alice", login.data().getAsJsonObject().get("username").getAsString());
        assertEquals("Senha@123", login.data().getAsJsonObject().get("password").getAsString());

        Request regPublic = User.registerRequest("Alice Silva", "alice", "Senha@123");
        assertEquals("register", regPublic.method());
        JsonObject regData = regPublic.data().getAsJsonObject();
        assertEquals("Alice Silva", regData.get("name").getAsString());
        assertFalse(regData.has("role"));
        assertFalse(regData.has("token"));

        Request regAdmin = User.registerWithRoleRequest("Novo Admin", "admin2", "Senha@123", "admin", "tok-123");
        JsonObject regAdminData = regAdmin.data().getAsJsonObject();
        assertEquals("admin", regAdminData.get("role").getAsString());
        assertEquals("tok-123", regAdminData.get("token").getAsString());

        Request getUser = User.getUserRequest("tok-123", "alice");
        assertEquals("getuser", getUser.method());
        assertEquals("alice", getUser.data().getAsJsonObject().get("username").getAsString());

        Request readUsers = User.readUsersRequest("tok-123");
        assertEquals("readusers", readUsers.method());
        assertEquals("tok-123", readUsers.data().getAsJsonObject().get("token").getAsString());

        Request updName = User.updateUserNameRequest("tok-123", "alice", "Alice Nova");
        assertEquals("updateusername", updName.method());
        assertEquals("Alice Nova", updName.data().getAsJsonObject().get("name").getAsString());

        Request updPass = User.updateUserPasswordRequest("tok-123", "alice", "Senha@123", "Nova@1234");
        assertEquals("updateuserpassword", updPass.method());
        assertEquals("Nova@1234", updPass.data().getAsJsonObject().get("newPassword").getAsString());

        Request delUser = User.deleteUserRequest("tok-123", "alice");
        assertEquals("deleteuser", delUser.method());
        assertEquals("alice", delUser.data().getAsJsonObject().get("username").getAsString());
    }

    @Test
    void testEp3VagaTicketAndVehicleRequestBuilders() {
        Request createVaga = Vaga.createVagaRequest("tok", "A1", 2, "eletrico");
        assertEquals("createvaga", createVaga.method());
        JsonObject cv = createVaga.data().getAsJsonObject();
        assertEquals("A1", cv.get("spotName").getAsString());
        assertEquals(2, cv.get("floor").getAsInt());
        assertFalse(cv.has("status"));
        assertEquals("eletrico", cv.get("type").getAsString());

        Request getVagas = Vaga.getVagasRequest("tok");
        assertEquals("getvagas", getVagas.method());

        Request getAvail = Vaga.getAvailabilityRequest("tok");
        assertEquals("getavailability", getAvail.method());
        assertEquals("tok", getAvail.data().getAsJsonObject().get("token").getAsString());

        // EP3 UpdateVaga omits licensePlate and supports optional newSpotName, floor, status
        Request updVaga = Vaga.updateVagaRequest("tok", "A1", "B1", 1, "fora_de_servico");
        assertEquals("updatevaga", updVaga.method());
        JsonObject uv = updVaga.data().getAsJsonObject();
        assertEquals("A1", uv.get("spotName").getAsString());
        assertEquals("B1", uv.get("newSpotName").getAsString());
        assertEquals(1, uv.get("floor").getAsInt());
        assertEquals("fora_de_servico", uv.get("status").getAsString());
        assertFalse(uv.has("licensePlate"));

        Request enterVeh = Ticket.enterVehicleRequest("tok", "ABC1D23");
        assertEquals("entervehicle", enterVeh.method());
        assertEquals("ABC1D23", enterVeh.data().getAsJsonObject().get("licensePlate").getAsString());

        Request exitVeh = Ticket.exitVehicleRequest("tok", "ABC1D23", 70);
        assertEquals("exitvehicle", exitVeh.method());
        assertEquals("ABC1D23", exitVeh.data().getAsJsonObject().get("licensePlate").getAsString());
        assertEquals(70, exitVeh.data().getAsJsonObject().get("durationMinutes").getAsInt());

        Request findVeh = Vaga.findVehicleRequest("tok", "ABC1D23");
        assertEquals("findvehicle", findVeh.method());
        assertEquals("ABC1D23", findVeh.data().getAsJsonObject().get("licensePlate").getAsString());
        assertFalse(findVeh.data().getAsJsonObject().has("ticketId"));

        Request createVehNullModel = Vehicle.createVehicleRequest("tok", "BYD", null, "eletrico", "BYD1E11");
        assertEquals("createvehicle", createVehNullModel.method());
        JsonObject cvm = createVehNullModel.data().getAsJsonObject();
        assertTrue(cvm.has("model") && cvm.get("model").isJsonNull());
        assertFalse(cvm.has("ownerUsername"));

        Request readVehs = Vehicle.readVehiclesRequest("tok");
        assertEquals("readvehicles", readVehs.method());
    }

    @Test
    void testFieldValidationRules() {
        assertTrue(FieldValidation.validName("Maria Silva"));
        assertFalse(FieldValidation.validName("Maria 123"));
        assertFalse(FieldValidation.validName(""));
        assertFalse(FieldValidation.validName(null));

        assertTrue(FieldValidation.validUsername("maria.silva_1"));
        assertFalse(FieldValidation.validUsername("Maria"));
        assertFalse(FieldValidation.validUsername("ab"));

        assertTrue(FieldValidation.validPassword("Senha@123"));
        assertFalse(FieldValidation.validPassword("senha@123"));
        assertFalse(FieldValidation.validPassword("SENHA@123"));
        assertFalse(FieldValidation.validPassword("Senhaaaaa"));
        assertFalse(FieldValidation.validPassword("Senha1234"));

        assertEquals(70, FieldValidation.parseDurationMinutes("70"));
        assertNull(FieldValidation.parseDurationMinutes("0"));
        assertNull(FieldValidation.parseDurationMinutes("-10"));
        assertNull(FieldValidation.parseDurationMinutes("abc"));

        assertTrue(FieldValidation.validPort("34345"));
        assertFalse(FieldValidation.validPort("0"));
        assertFalse(FieldValidation.validPort("70000"));
    }

    @Test
    void testResponseValidatorsForEp2AndEp3Payloads() {
        String uuid = UUID.randomUUID().toString();
        JsonObject loginData = new JsonObject();
        loginData.addProperty("token", uuid);
        assertEquals(uuid, LoginResponseValidation.extractToken(new Response(200, "OK", loginData)));

        // readUsersList validation
        JsonElement usersArr = JsonParser.parseString(
                "[{\"name\":\"Maria Silva\",\"username\":\"maria\",\"role\":\"user\"},{\"name\":\"Administrador\",\"username\":\"admin\",\"role\":\"admin\"}]"
        );
        List<ProfileResponseValidation.ProfileData> users = ProfileResponseValidation.readUsersList(usersArr);
        assertEquals(2, users.size());
        assertEquals("maria", users.getFirst().username());

        // getavailability validation + negative count rejection
        JsonElement availJson = JsonParser.parseString(
                "[{\"floor\":1,\"totalSpots\":10,\"availableSpots\":4,\"availableEletrico\":1,\"availableCombustao\":3}]"
        );
        List<Vaga.FloorAvailability> avail = VagaResponseValidation.readAvailability(availJson);
        assertEquals(1, avail.size());
        assertEquals(4, avail.getFirst().availableSpots());

        JsonElement negativeAvail = JsonParser.parseString(
                "[{\"floor\":1,\"totalSpots\":10,\"availableSpots\":-1,\"availableEletrico\":0,\"availableCombustao\":0}]"
        );
        assertThrows(IllegalArgumentException.class, () -> VagaResponseValidation.readAvailability(negativeAvail));

        // EP3 Location validation (requires ticketId & entryTime)
        JsonElement locJson = JsonParser.parseString(
                "{\"floor\":1,\"spotName\":\"A3\",\"status\":\"ocupada\",\"ticketId\":\"9b2f6c1e-4d7a\",\"entryTime\":\"2026-11-16T14:05:00\"}"
        );
        Vaga.Location loc = VagaResponseValidation.readLocation(locJson);
        assertEquals(1, loc.floor());
        assertEquals("A3", loc.spotName());
        assertEquals("9b2f6c1e-4d7a", loc.ticketId());
        assertEquals("2026-11-16T14:05:00", loc.entryTime());

        // EntryTicket & ExitReceipt validation + ISO formatting
        JsonElement entryJson = JsonParser.parseString(
                "{\"ticketId\":\"4f3b-8a51\",\"licensePlate\":\"ABC1D23\",\"spotName\":\"A3\",\"floor\":1,\"type\":\"combustao\",\"entryTime\":\"2026-11-16T14:05:00\"}"
        );
        Ticket.EntryTicket entryTicket = TicketResponseValidation.readEntryTicket(entryJson);
        assertEquals("A3", entryTicket.spotName());
        TicketResponseValidation.FormattedDateTime fmt = TicketResponseValidation.formatIsoDateTime(entryTicket.entryTime());
        assertEquals("16/11/2026", fmt.date());
        assertEquals("14:05:00", fmt.time());

        JsonElement exitJson = JsonParser.parseString(
                "{\"ticketId\":\"4f3b-8a51\",\"licensePlate\":\"ABC1D23\",\"spotName\":\"A3\",\"floor\":1,\"entryTime\":\"2026-11-16T14:05:00\",\"exitTime\":\"2026-11-16T15:15:00\",\"durationMinutes\":70,\"amount\":10.00}"
        );
        Ticket.ExitReceipt receipt = TicketResponseValidation.readExitReceipt(exitJson);
        assertEquals(70, receipt.durationMinutes());
        assertEquals(10.00, receipt.amount(), 0.001);

        // Vehicle validation
        JsonArray vehiclesJson = JsonParser.parseString(
                "[{\"brand\":\"BYD\",\"model\":null,\"type\":\"eletrico\",\"licensePlate\":\"BYD1E11\"}]"
        ).getAsJsonArray();
        List<Vehicle> vehicles = VehicleResponseValidation.readVehicles(vehiclesJson);
        assertEquals(1, vehicles.size());
        assertNull(vehicles.getFirst().model());
    }
}
