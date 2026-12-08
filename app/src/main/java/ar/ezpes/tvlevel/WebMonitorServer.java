package ar.ezpes.tvlevel;

import android.content.Intent;
import android.util.Log;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Servidor web minimalista integrado sin dependencias externas.
 * Utiliza ServerSocket puro para evitar problemas con librerías ausentes en Android.
 */
public class WebMonitorServer {
    private static final int PORT = 8080;
    private static Thread serverThread;
    private static volatile boolean running;

    public static void start() {
        if (running) return;
        running = true;
        serverThread = new Thread(WebMonitorServer::runServer, "TVLevel-Web");
        serverThread.start();
        Log.i("TVLevelWeb", "Monitor Web iniciado en puerto " + PORT);
    }

    public static void stop() {
        running = false;
        if (serverThread != null) {
            serverThread.interrupt();
            serverThread = null;
        }
    }

    private static void runServer() {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (running) {
                try {
                    Socket client = serverSocket.accept();
                    new Thread(() -> handleClient(client)).start();
                } catch (IOException e) {
                    if (running) Log.e("TVLevelWeb", "Error aceptando conexión", e);
                }
            }
        } catch (IOException e) {
            Log.e("TVLevelWeb", "Error en el servidor web", e);
        }
    }

    private static void handleClient(Socket client) {
        try (BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
             OutputStream out = client.getOutputStream()) {

            String line = in.readLine();
            if (line == null) return;

            String[] parts = line.split(" ");
            if (parts.length < 2) return;

            String path = parts[1];
            
            if (path.equals("/")) {
                sendDashboard(out);
            } else if (path.startsWith("/api/status")) {
                sendStatus(out);
            } else if (path.startsWith("/api/control")) {
                handleControl(path, out);
            } else {
                send404(out);
            }
        } catch (Exception e) {
            Log.e("TVLevelWeb", "Error manejando cliente", e);
        } finally {
            try { client.close(); } catch (IOException ignored) {}
        }
    }

    private static void sendDashboard(OutputStream out) throws IOException {
        String html = "<!DOCTYPE html>\n" +
            "<html lang=\"es\">\n" +
            "<head>\n" +
            "    <meta charset=\"UTF-8\">\n" +
            "    <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
            "    <title>Nivelador TV - Monitor Web</title>\n" +
            "    <style>\n" +
            "        :root {\n" +
            "            --bg: #0b0b0d;\n" +
            "            --card: #161b22;\n" +
            "            --accent: #00c896;\n" +
            "            --text: #ffffff;\n" +
            "            --text-dim: #8b949e;\n" +
            "            --danger: #f85149;\n" +
            "        }\n" +
            "        * { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, -apple-system, sans-serif; }\n" +
            "        body { background: var(--bg); color: var(--text); padding: 20px; display: flex; justify-content: center; }\n" +
            "        .container { width: 100%; max-width: 900px; display: flex; flex-direction: column; gap: 20px; }\n" +
            "        header { display: flex; justify-content: space-between; align-items: center; border-bottom: 1px solid #30363d; padding-bottom: 15px; }\n" +
            "        h1 { font-size: 1.5rem; display: flex; align-items: center; gap: 10px; }\n" +
            "        .badge { background: rgba(0,200,150,0.15); color: var(--accent); padding: 4px 12px; border-radius: 20px; font-size: 0.85rem; font-weight: 600; }\n" +
            "        .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 20px; }\n" +
            "        .card { background: var(--card); border: 1px solid #30363d; border-radius: 12px; padding: 20px; display: flex; flex-direction: column; gap: 15px; box-shadow: 0 4px 12px rgba(0,0,0,0.3); }\n" +
            "        .card h2 { font-size: 1.1rem; color: var(--text-dim); text-transform: uppercase; letter-spacing: 0.05em; }\n" +
            "        .metric-row { display: flex; justify-content: space-between; align-items: center; }\n" +
            "        .metric-value { font-size: 1.8rem; font-weight: bold; }\n" +
            "        .meter-container { background: #21262d; border-radius: 6px; height: 16px; width: 100%; overflow: hidden; position: relative; margin-top: 5px; }\n" +
            "        .meter-fill { background: var(--accent); height: 100%; width: 0%; transition: width 0.1s linear; }\n" +
            "        .btn-group { display: flex; gap: 10px; flex-wrap: wrap; }\n" +
            "        button { background: #21262d; color: var(--text); border: 1px solid #30363d; padding: 10px 16px; border-radius: 8px; font-weight: 600; cursor: pointer; transition: all 0.2s; flex: 1; }\n" +
            "        button:hover { background: #30363d; border-color: #8b949e; }\n" +
            "        button.active { background: var(--accent); color: var(--bg); border-color: var(--accent); }\n" +
            "        button.danger { background: rgba(248,81,73,0.15); color: var(--danger); border-color: var(--danger); }\n" +
            "        .status-dot { width: 10px; height: 10px; border-radius: 50%; background: var(--danger); display: inline-block; }\n" +
            "        .status-dot.active { background: var(--accent); box-shadow: 0 0 8px var(--accent); }\n" +
            "    </style>\n" +
            "</head>\n" +
            "<body>\n" +
            "    <div class=\"container\">\n" +
            "        <header>\n" +
            "            <h1><span id=\"status-dot\" class=\"status-dot\"></span> Nivelador TV <span class=\"badge\" id=\"profile-badge\">Cargando...</span></h1>\n" +
            "            <div id=\"status-text\" style=\"color: var(--text-dim); font-size: 0.9rem;\">Conectando...</div>\n" +
            "        </header>\n" +
            "        <div class=\"grid\">\n" +
            "            <div class=\"card\">\n" +
            "                <h2>Monitoreo de Audio (RMS / Pico)</h2>\n" +
            "                <div>\n" +
            "                    <div class=\"metric-row\"><span>RMS de Salida</span><span id=\"val-rms\" class=\"metric-value\">-70.0 dB</span></div>\n" +
            "                    <div class=\"meter-container\"><div id=\"fill-rms\" class=\"meter-fill\" style=\"width: 0%\"></div></div>\n" +
            "                </div>\n" +
            "                <div>\n" +
            "                    <div class=\"metric-row\"><span>Pico de Salida</span><span id=\"val-peak\" class=\"metric-value\">-70.0 dB</span></div>\n" +
            "                    <div class=\"meter-container\"><div id=\"fill-peak\" class=\"meter-fill\" style=\"width: 0%\"></div></div>\n" +
            "                </div>\n" +
            "                <div>\n" +
            "                    <div class=\"metric-row\"><span>Compensación AGC</span><span id=\"val-agc\" class=\"metric-value\" style=\"color: var(--accent);\">+0.0 dB</span></div>\n" +
            "                </div>\n" +
            "            </div>\n" +
            "            <div class=\"card\">\n" +
            "                <h2>Selección de Perfil</h2>\n" +
            "                <div class=\"btn-group\" style=\"flex-direction: column;\">\n" +
            "                    <button onclick=\"setProfile('dialog-natural')\" id=\"btn-dialog-natural\">Diálogo Natural</button>\n" +
            "                    <button onclick=\"setProfile('dynamic-5')\" id=\"btn-dynamic-5\">Película / Dinámica 5B</button>\n" +
            "                    <button onclick=\"setProfile('music')\" id=\"btn-music\">Música / Radio</button>\n" +
            "                </div>\n" +
            "            </div>\n" +
            "            <div class=\"card\">\n" +
            "                <h2>Controles Principales</h2>\n" +
            "                <div class=\"btn-group\">\n" +
            "                    <button onclick=\"sendAction('bypass')\" id=\"btn-bypass\">Bypass A/B</button>\n" +
            "                    <button onclick=\"sendAction('stop')\" class=\"danger\">Detener Servicio</button>\n" +
            "                </div>\n" +
            "                <div style=\"margin-top: 10px;\">\n" +
            "                    <h2 style=\"margin-bottom: 8px;\">Nivel Objetivo AGC</h2>\n" +
            "                    <div class=\"btn-group\">\n" +
            "                        <button onclick=\"adjustTarget(-1)\">-1 dB</button>\n" +
            "                        <button id=\"val-target\" style=\"flex: 2; cursor: default;\">-18 dB</button>\n" +
            "                        <button onclick=\"adjustTarget(1)\">+1 dB</button>\n" +
            "                    </div>\n" +
            "                </div>\n" +
            "            </div>\n" +
            "        </div>\n" +
            "    </div>\n" +
            "    <script>\n" +
            "        function dbToPercent(db) { let p = (db + 70) / 70 * 100; return Math.max(0, Math.min(100, p)); }\n" +
            "        async function updateStatus() {\n" +
            "            try {\n" +
            "                let res = await fetch('/api/status');\n" +
            "                let data = await res.json();\n" +
            "                document.getElementById('status-text').innerText = data.status;\n" +
            "                document.getElementById('profile-badge').innerText = data.profileName;\n" +
            "                let dot = document.getElementById('status-dot');\n" +
            "                dot.className = (data.running && !data.bypassed) ? 'status-dot active' : 'status-dot';\n" +
            "                document.getElementById('val-rms').innerText = data.rmsDb.toFixed(1) + ' dB';\n" +
            "                document.getElementById('fill-rms').style.width = dbToPercent(data.rmsDb) + '%';\n" +
            "                document.getElementById('val-peak').innerText = data.peakDb.toFixed(1) + ' dB';\n" +
            "                document.getElementById('fill-peak').style.width = dbToPercent(data.peakDb) + '%';\n" +
            "                document.getElementById('val-agc').innerText = (data.agcTrimDb >= 0 ? '+' : '') + data.agcTrimDb.toFixed(1) + ' dB';\n" +
            "                document.getElementById('val-target').innerText = data.targetDb + ' dB';\n" +
            "                ['dialog-natural', 'dynamic-5', 'music'].forEach(p => {\n" +
            "                    document.getElementById('btn-' + p).className = (p === data.profile) ? 'active' : '';\n" +
            "                });\n" +
            "                let bypassBtn = document.getElementById('btn-bypass');\n" +
            "                bypassBtn.className = data.bypassed ? 'active danger' : '';\n" +
            "                bypassBtn.innerText = data.bypassed ? 'Bypass: ON' : 'Bypass A/B';\n" +
            "            } catch (e) { document.getElementById('status-text').innerText = 'Sin conexión'; }\n" +
            "        }\n" +
            "        async function setProfile(p) { await fetch('/api/control?action=profile&value=' + p); updateStatus(); }\n" +
            "        async function sendAction(a) { await fetch('/api/control?action=' + a); updateStatus(); }\n" +
            "        async function adjustTarget(d) { await fetch('/api/control?action=target&delta=' + d); updateStatus(); }\n" +
            "        setInterval(updateStatus, 300); updateStatus();\n" +
            "    </script>\n" +
            "</body>\n" +
            "</html>";
        sendResponse(out, "text/html", html);
    }

    private static void sendStatus(OutputStream out) throws IOException {
        LevelerService s = LevelerService.instance;
        String profileName = LevelerService.profile != null ? Profiles.name(LevelerService.profile) : "Desconocido";
        int targetDb = -18;
        if (s != null) {
            targetDb = s.getSharedPreferences(LevelerService.PREFS, android.content.Context.MODE_PRIVATE).getInt(LevelerService.KEY_TARGET, -18);
        }

        String json = String.format("{\"running\":%b,\"bypassed\":%b,\"profile\":\"%s\",\"profileName\":\"%s\",\"status\":\"%s\",\"rmsDb\":%.2f,\"peakDb\":%.2f,\"agcTrimDb\":%.2f,\"targetDb\":%d}",
                LevelerService.running, LevelerService.bypassed,
                LevelerService.profile != null ? LevelerService.profile : "", profileName,
                LevelerService.status != null ? LevelerService.status : "",
                LevelerService.rmsDb, LevelerService.peakDb, LevelerService.agcTrimDb, targetDb);
        sendResponse(out, "application/json", json);
    }

    private static void handleControl(String path, OutputStream out) throws IOException {
        LevelerService s = LevelerService.instance;
        if (s != null) {
            Map<String, String> params = parseParams(path);
            String action = params.get("action");
            if ("profile".equals(action)) {
                Intent intent = new Intent(s, LevelerService.class).setAction(LevelerService.ACTION_START).putExtra(LevelerService.EXTRA_PROFILE, params.get("value"));
                s.startService(intent);
            } else if ("bypass".equals(action)) {
                s.startService(new Intent(s, LevelerService.class).setAction(LevelerService.ACTION_BYPASS));
            } else if ("stop".equals(action)) {
                s.startService(new Intent(s, LevelerService.class).setAction(LevelerService.ACTION_STOP));
            } else if ("target".equals(action)) {
                int delta = Integer.parseInt(params.getOrDefault("delta", "0"));
                android.content.SharedPreferences p = s.getSharedPreferences(LevelerService.PREFS, android.content.Context.MODE_PRIVATE);
                p.edit().putInt(LevelerService.KEY_TARGET, Math.max(-26, Math.min(-10, p.getInt(LevelerService.KEY_TARGET, -18) + delta))).apply();
            }
        }
        sendResponse(out, "application/json", "{\"success\":true}");
    }

    private static Map<String, String> parseParams(String path) {
        Map<String, String> map = new HashMap<>();
        int idx = path.indexOf('?');
        if (idx != -1) {
            for (String pair : path.substring(idx + 1).split("&")) {
                String[] kv = pair.split("=");
                if (kv.length == 2) map.put(kv[0], kv[1]);
            }
        }
        return map;
    }

    private static void sendResponse(OutputStream out, String type, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: " + type + "; charset=UTF-8\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes());
        out.write(b);
    }

    private static void send404(OutputStream out) throws IOException {
        out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes());
    }
}
