package stream;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class StreamMod implements ClientModInitializer {
    static final Random RNG = new Random();
    static final Map<String, Double> donors = new HashMap<>();
    static final java.util.regex.Pattern PAID =
        java.util.regex.Pattern.compile("^(\\.?[A-Za-z0-9_]{3,16}) paid you \\$([0-9][0-9,.]*)([KMBkmb]?)\\.?$");
    static final Map<String, Integer> score = new HashMap<>();        // viewer leaderboard
    static int deaths = 0, kills = 0, bounty = 0, goal = 10, progress = 0;
    static double raised = 0;
    static final LinkedList<String> recent = new LinkedList<>(); // newest donor first
    static boolean wasDead = false;
    static int ticks = 0;
    static String status = "Ready";

    static final String[] CHALLENGES = {"Mine 32 blocks without sprinting", "Build a tiny house in 3 minutes",
        "Eat only bread for 10 minutes", "No shield for 5 minutes", "Name your next 3 tools after viewers"};
    static final String[] EVENTS = {"HYDRATE BREAK", "BUILD BATTLE with chat ideas", "Fishing contest: 5 minutes",
        "Chat picks your next skin color", "Parkour over your own base"};

    @Override
    public void onInitializeClient() {
        KeyBinding open = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("Stream Menu", GLFW.GLFW_KEY_RIGHT_SHIFT, "Donut Stream"));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (open.wasPressed()) mc.setScreen(new MenuScreen());
            if (mc.player != null) {
                ticks++;
                boolean dead = mc.player.isDead();
                if (dead && !wasDead) deaths++;
                wasDead = dead;
            }
        });

        // Best effort: counts server messages shaped like "victim was slain by YOU"
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            String me = MinecraftClient.getInstance().getSession().getUsername();
            String s = msg.getString();
            if (!overlay) donation(s);
            if (!overlay && !s.contains(":") && (s.contains("slain by " + me) || s.contains("killed by " + me))) kills++;
        });

        HudRenderCallback.EVENT.register((ctx, counter) -> {
            var font = MinecraftClient.getInstance().textRenderer;
            int s = ticks / 20;
            String[] lines = {
                String.format("Kills %d  Deaths %d  Time %d:%02d:%02d", kills, deaths, s / 3600, s / 60 % 60, s % 60),
                "Bounty $" + bounty + "   Goal " + progress + "/" + goal,
                "Donos this stream $" + String.format("%,.0f", raised),
                status };
            for (int i = 0; i < lines.length; i++) ctx.drawTextWithShadow(font, lines[i], 4, 4 + i * 10, 0xFFFFFF);
        });
    }

    static void say(String s) {
        status = s;
        var mc = MinecraftClient.getInstance();
        if (mc.player != null) mc.player.sendMessage(Text.literal("[Stream] " + s), false); // only you see this
    }

    static void donation(String line) {
        var m = PAID.matcher(line.trim());
        if (!m.matches()) return;
        double amount;
        try { amount = Double.parseDouble(m.group(2).replace(",", "")); } catch (NumberFormatException e) { return; }
        amount *= switch (m.group(3).toUpperCase()) { case "K" -> 1e3; case "M" -> 1e6; case "B" -> 1e9; default -> 1; };
        raised += amount;
        donors.merge(m.group(1), amount, Double::sum);
        recent.remove(m.group(1));
        recent.addFirst(m.group(1));
        var hud = MinecraftClient.getInstance().inGameHud;
        hud.setTitle(Text.literal("$" + m.group(2) + m.group(3)));
        hud.setSubtitle(Text.literal("Thanks " + m.group(1) + "!"));
        status = "Dono from " + m.group(1);
    }

    // Thank-you only: Bits never give items or teleports
    static void cheer(String user, String bits) {
        var hud = MinecraftClient.getInstance().inGameHud;
        hud.setTitle(Text.literal(bits + " Bits"));
        hud.setSubtitle(Text.literal("Thanks " + user + "!"));
        status = user + " cheered " + bits + " Bits";
    }

    // Runs on the game thread. Counts viewers who take part.
    static void onChat(String user, String text) {
        if (text.trim().toLowerCase().startsWith("!join")) score.merge(user, 1, Integer::sum);
    }
}
