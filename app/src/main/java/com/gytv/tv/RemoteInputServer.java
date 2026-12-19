package com.gytv.tv;

import android.content.Context;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;

/**
 * 电视端局域网「远程文字投送」服务（零第三方依赖，API 14 可用）：
 *  - 在固定端口（不展示在设置里，仅二维码内的地址会带出）启动一个极简 HTTP 服务；
 *  - 手机用微信扫描电视搜索页的二维码后打开本机页面，输入文字提交；
 *  - 电视收到文字后通过回调交给搜索页填入搜索框并立即搜索。
 */
final class RemoteInputServer {

    /** 固定端口：不在设置界面展示，仅在扫码后的手机页面地址中使用。 */
    static final int PORT = 8787;

    interface Listener {
        void onText(String text);
    }

    private final Context context;
    private final Listener listener;
    private ServerSocket serverSocket;
    private Thread acceptThread;
    private volatile boolean running = false;

    RemoteInputServer(Context context, Listener listener) {
        this.context = context.getApplicationContext();
        this.listener = listener;
    }

    boolean isRunning() {
        return running;
    }

    synchronized boolean start() {
        if (running) {
            return true;
        }
        try {
            ServerSocket ss = new ServerSocket();
            ss.setReuseAddress(true);
            ss.bind(new InetSocketAddress(PORT));
            serverSocket = ss;
            running = true;
        } catch (Exception e) {
            running = false;
            serverSocket = null;
            return false;
        }
        acceptThread = new Thread(new Runnable() {
            @Override
            public void run() {
                while (running) {
                    try {
                        final Socket socket = serverSocket.accept();
                        Thread worker = new Thread(new Runnable() {
                            @Override
                            public void run() {
                                handle(socket);
                            }
                        }, "gytv-remote-input");
                        worker.setDaemon(true);
                        worker.start();
                    } catch (Exception e) {
                        if (!running) {
                            break;
                        }
                    }
                }
            }
        }, "gytv-remote-accept");
        acceptThread.setDaemon(true);
        acceptThread.start();
        return true;
    }

    synchronized void stop() {
        running = false;
        if (serverSocket != null) {
            try {
                serverSocket.close();
            } catch (Exception ignored) {
            }
            serverSocket = null;
        }
        if (acceptThread != null) {
            acceptThread.interrupt();
            acceptThread = null;
        }
    }

    /** 手机扫码后要访问的地址（电视当前局域网 IP + 固定端口）。 */
    String buildUrl() {
        String ip = LanAddress.find(context);
        if (ip == null || ip.length() == 0) {
            return "";
        }
        return "http://" + ip + ":" + PORT + "/";
    }

    private void handle(Socket socket) {
        try {
            socket.setSoTimeout(6000);
            BufferedReader in = new BufferedReader(
                    new InputStreamReader(socket.getInputStream(), "UTF-8"));
            String requestLine = in.readLine();
            if (requestLine == null || requestLine.length() == 0) {
                return;
            }
            String[] parts = requestLine.split(" ");
            String method = parts.length > 0 ? parts[0] : "GET";
            String target = parts.length > 1 ? parts[1] : "/";
            int contentLength = 0;
            String line;
            while ((line = in.readLine()) != null && line.length() > 0) {
                int colon = line.indexOf(':');
                if (colon > 0 && "content-length".equalsIgnoreCase(line.substring(0, colon).trim())) {
                    try {
                        contentLength = Integer.parseInt(line.substring(colon + 1).trim());
                    } catch (Exception ignored) {
                    }
                }
            }
            String body = "";
            if (contentLength > 0) {
                int limit = Math.min(contentLength, 4096);
                char[] buf = new char[limit];
                int read = 0;
                while (read < limit) {
                    int n = in.read(buf, read, limit - read);
                    if (n < 0) {
                        break;
                    }
                    read += n;
                }
                body = new String(buf, 0, read);
            }
            String path = target;
            String query = "";
            int qi = target.indexOf('?');
            if (qi >= 0) {
                path = target.substring(0, qi);
                query = target.substring(qi + 1);
            }
            if ("/".equals(path) || "/index.html".equals(path)) {
                respond(socket, 200, "text/html; charset=utf-8", PAGE_HTML);
            } else if ("/send".equals(path)) {
                String params = "POST".equalsIgnoreCase(method) ? body : query;
                String text = param(params, "text");
                text = text == null ? "" : text.trim();
                if (text.length() > 40) {
                    text = text.substring(0, 40);
                }
                if (text.length() == 0) {
                    respond(socket, 400, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"empty\"}");
                } else {
                    if (listener != null) {
                        try {
                            listener.onText(text);
                        } catch (Exception ignored) {
                        }
                    }
                    respond(socket, 200, "application/json; charset=utf-8", "{\"ok\":true}");
                }
            } else if ("/favicon.ico".equals(path)) {
                respond(socket, 204, "text/plain; charset=utf-8", "");
            } else {
                respond(socket, 404, "text/plain; charset=utf-8", "not found");
            }
        } catch (Exception ignored) {
        } finally {
            try {
                socket.close();
            } catch (Exception ignored) {
            }
        }
    }

    private static String param(String params, String key) {
        if (params == null || params.length() == 0) {
            return "";
        }
        String[] pairs = params.split("&");
        for (String pair : pairs) {
            int eq = pair.indexOf('=');
            String k = eq >= 0 ? pair.substring(0, eq) : pair;
            if (!key.equals(k)) {
                continue;
            }
            String v = eq >= 0 ? pair.substring(eq + 1) : "";
            try {
                return URLDecoder.decode(v, "UTF-8");
            } catch (Exception e) {
                return v;
            }
        }
        return "";
    }

    private static void respond(Socket socket, int code, String contentType, String body) throws Exception {
        byte[] payload = body == null ? new byte[0] : body.getBytes("UTF-8");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        String head = "HTTP/1.1 " + code + " " + (code == 200 ? "OK" : code == 204 ? "No Content"
                : code == 400 ? "Bad Request" : "Not Found") + "\r\n"
                + "Content-Type: " + contentType + "\r\n"
                + "Content-Length: " + payload.length + "\r\n"
                + "Cache-Control: no-store\r\n"
                + "Connection: close\r\n\r\n";
        out.write(head.getBytes("UTF-8"));
        out.write(payload);
        OutputStream os = socket.getOutputStream();
        os.write(out.toByteArray());
        os.flush();
    }

    private static final String PAGE_HTML = "<!DOCTYPE html>"
            + "<html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
            + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no\">"
            + "<title>GYTV 电视投屏输入</title>"
            + "<style>"
            + "*{box-sizing:border-box;-webkit-tap-highlight-color:transparent}"
            + "body{margin:0;min-height:100vh;background:#0b1118;color:#fff;font-family:-apple-system,BlinkMacSystemFont,'PingFang SC','Microsoft YaHei',sans-serif;display:flex;align-items:center;justify-content:center;padding:24px}"
            + ".wrap{width:100%;max-width:420px;background:#111a24;border:1px solid #243448;border-radius:20px;padding:28px 22px}"
            + ".logo{display:inline-block;background:#06b6d4;color:#041016;font-weight:800;font-size:14px;letter-spacing:1px;border-radius:8px;padding:4px 10px}"
            + "h1{font-size:24px;margin:16px 0 6px}"
            + ".sub{margin:0 0 20px;color:#94a3b8;font-size:14px;line-height:1.6}"
            + "input{width:100%;height:52px;border-radius:12px;border:1px solid #2a3a4d;background:#0b1118;color:#fff;font-size:18px;padding:0 14px;outline:none}"
            + "input:focus{border-color:#06b6d4}"
            + "button{width:100%;height:52px;margin-top:14px;border:0;border-radius:12px;background:#06b6d4;color:#041016;font-size:17px;font-weight:700}"
            + "button:active{opacity:.8}"
            + ".status{margin:14px 0 0;min-height:20px;font-size:13px;color:#94a3b8;text-align:center}"
            + "</style></head><body>"
            + "<div class=\"wrap\">"
            + "<span class=\"logo\">GYTV</span>"
            + "<h1>电视投屏输入</h1>"
            + "<p class=\"sub\">在下方输入片名，点击发送后电视会立即开始搜索。请保持手机与电视连接同一个 Wi-Fi。</p>"
            + "<input id=\"t\" type=\"text\" placeholder=\"输入片名，例如：庆余年\" autocomplete=\"off\" maxlength=\"40\">"
            + "<button onclick=\"return send()\">发送到电视</button>"
            + "<p id=\"st\" class=\"status\"></p>"
            + "</div>"
            + "<script>"
            + "var t=document.getElementById('t'),st=document.getElementById('st');"
            + "function show(m){st.textContent=m;}"
            + "function send(){"
            + "var v=t.value.replace(/^\\s+|\\s+$/g,'');"
            + "if(!v){show('请输入片名');return false;}"
            + "show('发送中…');"
            + "var x=new XMLHttpRequest();"
            + "x.open('POST','/send',true);"
            + "x.setRequestHeader('Content-Type','application/x-www-form-urlencoded');"
            + "x.onreadystatechange=function(){"
            + "if(x.readyState===4){"
            + "if(x.status===200){show('已发送到电视，可继续输入');t.value='';t.focus();}"
            + "else{show('发送失败，请确认电视仍停留在搜索页');}"
            + "}};"
            + "x.send('text='+encodeURIComponent(v));"
            + "return false;"
            + "}"
            + "t.addEventListener('keydown',function(e){if(e.key==='Enter'){send();}});"
            + "</script></body></html>";
}
