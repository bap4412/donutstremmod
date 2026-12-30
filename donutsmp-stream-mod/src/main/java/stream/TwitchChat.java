package stream;

import net.minecraft.client.MinecraftClient;
import javax.net.ssl.SSLSocketFactory;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

// Read-only anonymous Twitch chat: no password or token needed.
public class TwitchChat {
    static volatile Socket socket;
    static String channel = "";

    static void connect(String name) {
        channel = name.trim().toLowerCase();
        if (!channel.matches("[a-z0-9_]{3,25}")) { StreamMod.say("Bad Twitch name"); return; }
        try { if (socket != null) socket.close(); } catch (IOException ignored) {}
        String ch = channel;
        Thread t = new Thread(() -> {
            try (Socket s = SSLSocketFactory.getDefault().createSocket("irc.chat.twitch.tv", 6697)) {
                socket = s;
                var out = new PrintWriter(new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8), true);
                var in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                out.print("CAP REQ :twitch.tv/tags\r\nNICK justinfan12345\r\nJOIN #" + ch + "\r\n"); out.flush();
                status("Connected to " + ch);
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.startsWith("PING")) { out.print("PONG :tmi.twitch.tv\r\n"); out.flush(); continue; }
                    String bits = null;
                    if (line.startsWith("@")) {
                        int space = line.indexOf(' ');
                        if (space < 0) continue;
                        for (String tag : line.substring(1, space).split(";"))
                            if (tag.startsWith("bits=")) bits = tag.substring(5);
                        line = line.substring(space + 1);
                    }
                    int bang = line.indexOf('!'), msg = line.indexOf(" PRIVMSG #");
                    int colon = msg < 0 ? -1 : line.indexOf(" :", msg);
                    if (bang < 1 || colon < 0) continue;
                    String user = line.substring(1, bang), text = line.substring(colon + 2);
                    String cheered = bits;
                    MinecraftClient.getInstance().execute(() -> {
                        if (cheered != null) StreamMod.cheer(user, cheered);
                        StreamMod.onChat(user, text);
                    });
                }
                status("Twitch disconnected");
            } catch (IOException e) { status("Twitch disconnected"); }
        });
        t.setDaemon(true);
        t.start();
    }

    static void status(String s) { MinecraftClient.getInstance().execute(() -> StreamMod.say(s)); }
}
