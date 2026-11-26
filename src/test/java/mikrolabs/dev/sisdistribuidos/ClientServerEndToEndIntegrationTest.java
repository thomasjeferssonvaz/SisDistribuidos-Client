package mikrolabs.dev.sisdistribuidos;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import mikrolabs.dev.sisdistribuidos.DTOs.Response;
import mikrolabs.dev.sisdistribuidos.DTOs.Ticket;
import mikrolabs.dev.sisdistribuidos.DTOs.User;
import mikrolabs.dev.sisdistribuidos.DTOs.Vaga;
import mikrolabs.dev.sisdistribuidos.DTOs.Vehicle;
import mikrolabs.dev.sisdistribuidos.managers.ConfigManager;
import mikrolabs.dev.sisdistribuidos.managers.SocketManager;
import mikrolabs.dev.sisdistribuidos.utils.LoginResponseValidation;
import mikrolabs.dev.sisdistribuidos.utils.ProfileResponseValidation;
import mikrolabs.dev.sisdistribuidos.utils.TicketResponseValidation;
import mikrolabs.dev.sisdistribuidos.utils.TrafficLogManager;
import mikrolabs.dev.sisdistribuidos.utils.VagaResponseValidation;
import mikrolabs.dev.sisdistribuidos.utils.VehicleResponseValidation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

class ClientServerEndToEndIntegrationTest {

    private static final Gson gson = new GsonBuilder().serializeNulls().create();

    private ServerSocket serverSocket;
    private String originalIp;
    private int originalPort;

    private final Map<String, Map<String, String>> users = new ConcurrentHashMap<>();
    private final Map<String, String> sessions = new ConcurrentHashMap<>();
    private final Map<String, JsonObject> vagas = new ConcurrentHashMap<>();
    private final Map<String, JsonObject> vehicles = new ConcurrentHashMap<>();
    private final Map<String, JsonObject> activeTickets = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() throws Exception {
        TrafficLogManager.clearLogs();
        originalIp = ConfigManager.getServerIp();
        originalPort = ConfigManager.getServerPort();

        Map<String, String> admin = new HashMap<>();
        admin.put("name", "admin");
        admin.put("username", "admin");
        admin.put("password", "Admin123!");
        admin.put("role", "admin");
        users.put("admin", admin);

        serverSocket = new ServerSocket(0);
        int port = serverSocket.getLocalPort();
        ConfigManager.save("127.0.0.1", String.valueOf(port));

        Thread acceptThread = new Thread(() -> {
            while (!serverSocket.isClosed()) {
                try {
                    Socket client = serverSocket.accept();
                    new Thread(() -> handleClient(client)).start();
                } catch (Exception ignored) {
                }
            }
        });
        acceptThread.setDaemon(true);
        acceptThread.start();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (serverSocket != null && !serverSocket.isClosed()) {
            serverSocket.close();
        }
        ConfigManager.save(originalIp, String.valueOf(originalPort));
    }

    private void handleClient(Socket client) {
        try (Socket s = client;
             BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true)) {
            String line = in.readLine();
            if (line == null) return;
            JsonObject req = JsonParser.parseString(line).getAsJsonObject();
            String method = req.get("method").getAsString();
            JsonObject data = req.get("data").getAsJsonObject();
            JsonObject res = route(method, data);
            out.println(gson.toJson(res));
        } catch (Exception ignored) {
        }
    }

    private synchronized JsonObject route(String method, JsonObject d) {
        return switch (method) {
            case "login" -> {
                String u = d.get("username").getAsString();
                String p = d.get("password").getAsString();
                Map<String, String> user = users.get(u);
                if (user == null || !Objects.equals(user.get("password"), p)) {
                    yield resp(401, "Usuario ou senhas inválidos", null);
                }
                String tok = UUID.randomUUID().toString();
                sessions.put(tok, u);
                JsonObject tokObj = new JsonObject();
                tokObj.addProperty("token", tok);
                yield resp(200, "Sucesso no Login", tokObj);
            }
            case "register" -> {
                String u = d.get("username").getAsString();
                if (users.containsKey(u)) yield resp(409, "O username já está em uso.", null);
                String role = d.has("role") && !d.get("role").isJsonNull() ? d.get("role").getAsString() : "user";
                Map<String, String> created = new HashMap<>();
                created.put("name", d.get("name").getAsString());
                created.put("username", u);
                created.put("password", d.get("password").getAsString());
                created.put("role", role);
                users.put(u, created);
                yield resp(201, "Usuário criado com sucesso", null);
            }
            case "getuser" -> {
                String u = d.get("username").getAsString();
                Map<String, String> target = users.get(u);
                if (target == null) yield resp(404, "Usuário não encontrado", null);
                JsonObject obj = new JsonObject();
                obj.addProperty("name", target.get("name"));
                obj.addProperty("username", target.get("username"));
                obj.addProperty("role", target.get("role"));
                yield resp(200, "Usuário encontrado com sucesso", obj);
            }
            case "readusers" -> {
                JsonArray arr = new JsonArray();
                for (Map<String, String> u : users.values()) {
                    JsonObject obj = new JsonObject();
                    obj.addProperty("name", u.get("name"));
                    obj.addProperty("username", u.get("username"));
                    obj.addProperty("role", u.get("role"));
                    arr.add(obj);
                }
                yield resp(200, "Usuários obtidos com sucesso", arr);
            }
            case "createvaga" -> {
                String spotName = d.get("spotName").getAsString();
                JsonObject v = new JsonObject();
                v.addProperty("spotName", spotName);
                v.addProperty("floor", d.get("floor").getAsInt());
                v.addProperty("status", "disponivel");
                v.addProperty("type", d.get("type").getAsString());
                v.add("licensePlate", null);
                vagas.put(spotName, v);
                yield resp(201, "Vaga criada com sucesso", null);
            }
            case "getvagas" -> {
                JsonArray arr = new JsonArray();
                vagas.values().forEach(arr::add);
                yield resp(200, "Vagas obtidas com sucesso", arr);
            }
            case "getavailability" -> {
                JsonArray arr = new JsonArray();
                JsonObject floorObj = new JsonObject();
                floorObj.addProperty("floor", 2);
                floorObj.addProperty("totalSpots", vagas.size());
                long availElec = vagas.values().stream()
                        .filter(v -> "disponivel".equals(v.get("status").getAsString()) && "eletrico".equals(v.get("type").getAsString()))
                        .count();
                floorObj.addProperty("availableSpots", (int) availElec);
                floorObj.addProperty("availableEletrico", (int) availElec);
                floorObj.addProperty("availableCombustao", 0);
                arr.add(floorObj);
                yield resp(200, "Vagas obtidas com sucesso", arr);
            }
            case "entervehicle" -> {
                String plate = d.get("licensePlate").getAsString().toUpperCase();
                JsonObject spot = vagas.get("E1");
                spot.addProperty("status", "ocupada");
                spot.addProperty("licensePlate", plate);

                JsonObject ticket = new JsonObject();
                ticket.addProperty("ticketId", UUID.randomUUID().toString());
                ticket.addProperty("licensePlate", plate);
                ticket.addProperty("spotName", "E1");
                ticket.addProperty("floor", 2);
                ticket.addProperty("type", "eletrico");
                ticket.addProperty("entryTime", "2026-11-16T14:05:00");
                activeTickets.put(plate, ticket);
                yield resp(201, "Entrada registrada com sucesso", ticket);
            }
            case "findvehicle" -> {
                String plate = d.get("licensePlate").getAsString().toUpperCase();
                JsonObject ticket = activeTickets.get(plate);
                if (ticket == null) yield resp(404, "O veículo não está estacionado.", null);
                JsonObject loc = new JsonObject();
                loc.addProperty("floor", ticket.get("floor").getAsInt());
                loc.addProperty("spotName", ticket.get("spotName").getAsString());
                loc.addProperty("status", "ocupada");
                loc.addProperty("ticketId", ticket.get("ticketId").getAsString());
                loc.addProperty("entryTime", ticket.get("entryTime").getAsString());
                yield resp(200, "Veículo localizado com sucesso", loc);
            }
            case "exitvehicle" -> {
                String plate = d.get("licensePlate").getAsString().toUpperCase();
                int duration = d.get("durationMinutes").getAsInt();
                JsonObject ticket = activeTickets.remove(plate);
                JsonObject spot = vagas.get(ticket.get("spotName").getAsString());
                spot.addProperty("status", "disponivel");
                spot.add("licensePlate", null);

                JsonObject receipt = new JsonObject();
                receipt.addProperty("ticketId", ticket.get("ticketId").getAsString());
                receipt.addProperty("licensePlate", plate);
                receipt.addProperty("spotName", ticket.get("spotName").getAsString());
                receipt.addProperty("floor", ticket.get("floor").getAsInt());
                receipt.addProperty("entryTime", ticket.get("entryTime").getAsString());
                receipt.addProperty("exitTime", "2026-11-16T15:15:00");
                receipt.addProperty("durationMinutes", duration);
                receipt.addProperty("amount", 10.00);
                yield resp(200, "Saída registrada com sucesso", receipt);
            }
            case "updatevaga" -> {
                String spotName = d.get("spotName").getAsString();
                JsonObject v = vagas.get(spotName);
                if (d.has("newSpotName") && !d.get("newSpotName").isJsonNull()) {
                    String newName = d.get("newSpotName").getAsString();
                    vagas.remove(spotName);
                    v.addProperty("spotName", newName);
                    vagas.put(newName, v);
                }
                if (d.has("status") && !d.get("status").isJsonNull()) {
                    v.addProperty("status", d.get("status").getAsString());
                }
                yield resp(200, "Vaga atualizada com sucesso", null);
            }
            case "createvehicle" -> {
                String owner = sessions.get(d.get("token").getAsString());
                String plate = d.get("licensePlate").getAsString().toUpperCase();
                JsonObject veh = new JsonObject();
                veh.addProperty("brand", d.get("brand").getAsString());
                veh.add("model", d.get("model"));
                veh.addProperty("type", d.get("type").getAsString());
                veh.addProperty("licensePlate", plate);
                veh.addProperty("ownerUsername", owner);
                vehicles.put(plate, veh);
                yield resp(201, "Veículo criado com sucesso", null);
            }
            case "getvehicles", "readvehicles" -> {
                JsonArray arr = new JsonArray();
                for (JsonObject veh : vehicles.values()) {
                    JsonObject pub = veh.deepCopy();
                    pub.remove("ownerUsername");
                    arr.add(pub);
                }
                yield resp(200, "Veículos obtidos com sucesso", arr);
            }
            case "logout" -> {
                sessions.remove(d.get("token").getAsString());
                yield resp(200, "Usuário deslogado com sucesso", null);
            }
            default -> resp(404, "Ação desconhecida: " + method, null);
        };
    }

    private JsonObject resp(int code, String msg, JsonElement data) {
        JsonObject o = new JsonObject();
        o.addProperty("statusCode", code);
        o.addProperty("message", msg);
        o.add("data", data);
        return o;
    }

    @Test
    void testCompleteEp2AndEp3WorkflowOverRealTcpSocketsAndTrafficMonitor() {
        // 1. Admin logs in, creates spot E1
        Response adminLogin = SocketManager.sendRequest(User.loginRequest("admin", "Admin123!"));
        assertEquals(200, adminLogin.statusCode());
        String adminToken = LoginResponseValidation.extractToken(adminLogin);

        Response createSpot = SocketManager.sendRequest(Vaga.createVagaRequest(adminToken, "E1", 2, "eletrico"));
        assertEquals(201, createSpot.statusCode());

        // 2. User registers, logs in, creates vehicle BYD1E11
        assertEquals(201, SocketManager.sendRequest(User.registerRequest("Alice Silva", "alice", "Senha@123")).statusCode());
        String aliceToken = LoginResponseValidation.extractToken(
                SocketManager.sendRequest(User.loginRequest("alice", "Senha@123")));

        assertEquals(201, SocketManager.sendRequest(
                Vehicle.createVehicleRequest(aliceToken, "BYD", "Dolphin", "eletrico", "BYD1E11")).statusCode());

        // 3. Admin reads all users (readusers) and all vehicles (readvehicles)
        Response readUsersRes = SocketManager.sendRequest(User.readUsersRequest(adminToken));
        assertEquals(200, readUsersRes.statusCode());
        assertEquals(2, ProfileResponseValidation.readUsersList(readUsersRes.data()).size());

        Response readVehRes = SocketManager.sendRequest(Vehicle.readVehiclesRequest(adminToken));
        assertEquals(200, readVehRes.statusCode());
        assertEquals(1, VehicleResponseValidation.readVehicles(readVehRes.data()).size());

        // 4. User checks availability (getavailability) -> 1 electric spot available
        Response availRes = SocketManager.sendRequest(Vaga.getAvailabilityRequest(aliceToken));
        assertEquals(200, availRes.statusCode());
        List<Vaga.FloorAvailability> avail = VagaResponseValidation.readAvailability(availRes.data());
        assertEquals(1, avail.getFirst().availableEletrico());

        // 5. User enters parking lot (entervehicle) -> receives digital ticket
        Response enterRes = SocketManager.sendRequest(Ticket.enterVehicleRequest(aliceToken, "BYD1E11"));
        assertEquals(201, enterRes.statusCode());
        Ticket.EntryTicket ticket = TicketResponseValidation.readEntryTicket(enterRes.data());
        assertEquals("E1", ticket.spotName());

        // 6. User locates parked vehicle (findvehicle EP3) -> receives spot + ticketId + entryTime
        Response findRes = SocketManager.sendRequest(Vaga.findVehicleRequest(aliceToken, "BYD1E11"));
        assertEquals(200, findRes.statusCode());
        Vaga.Location loc = VagaResponseValidation.readLocation(findRes.data());
        assertEquals("E1", loc.spotName());
        assertEquals(ticket.ticketId(), loc.ticketId());

        // 7. User exits parking lot (exitvehicle, 70 min -> R$ 10,00)
        Response exitRes = SocketManager.sendRequest(Ticket.exitVehicleRequest(aliceToken, "BYD1E11", 70));
        assertEquals(200, exitRes.statusCode());
        Ticket.ExitReceipt receipt = TicketResponseValidation.readExitReceipt(exitRes.data());
        assertEquals(10.00, receipt.amount(), 0.001);

        // 8. Admin renames released spot E1 -> E10 via EP3 updatevaga
        Response renameRes = SocketManager.sendRequest(Vaga.updateVagaAdminRequest(adminToken, "E1", "E10", 2));
        assertEquals(200, renameRes.statusCode());

        // 9. Logout & verify TrafficLogManager captured C->S and S->C JSON messages (OBS 3)
        assertEquals(200, SocketManager.sendRequest(User.logoutRequest(aliceToken)).statusCode());
        List<String> logs = TrafficLogManager.getLogsSnapshot();
        assertTrue(logs.stream().anyMatch(l -> l.contains("[CLIENTE → SERVIDOR]") && l.contains("\"entervehicle\"")));
        assertTrue(logs.stream().anyMatch(l -> l.contains("[SERVIDOR → CLIENTE]") && l.contains("\"ticketId\"")));
    }
}
