package stream;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import static stream.StreamMod.*;

public class MenuScreen extends Screen {
    private TextFieldWidget name, number;
    private int n;

    public MenuScreen() { super(Text.literal("Donut Stream")); }

    private void button(String label, Runnable action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> action.run())
            .dimensions(width / 2 - 154 + (n % 2) * 156, 68 + (n / 2) * 22, 152, 20).build());
        n++;
    }

    private int value() {
        try { return Integer.parseInt(number.getText().trim()); } catch (NumberFormatException e) { return 0; }
    }

    @Override
    protected void init() {
        n = 0;
        name = new TextFieldWidget(textRenderer, width / 2 - 154, 20, 152, 20, Text.literal("Twitch name"));
        name.setText(TwitchChat.channel);
        name.setPlaceholder(Text.literal("Twitch username"));
        number = new TextFieldWidget(textRenderer, width / 2 + 2, 20, 152, 20, Text.literal("Number"));
        number.setPlaceholder(Text.literal("Number for bounty/goal"));
        addDrawableChild(name);
        addDrawableChild(number);
        button("Connect Twitch", () -> TwitchChat.connect(name.getText()));
        button("Random challenge", () -> say(CHALLENGES[RNG.nextInt(CHALLENGES.length)]));
        button("Stream event", () -> say(EVENTS[RNG.nextInt(EVENTS.length)]));
        button("Set bounty", () -> bounty = value());
        button("Set goal", () -> goal = value());
        button("Goal +1", () -> progress++);
        button("Top donors", () -> say(donors.entrySet().stream()
            .sorted((a, b) -> Double.compare(b.getValue(), a.getValue())).limit(5)
            .map(e -> e.getKey() + " $" + String.format("%,.0f", e.getValue()))
            .reduce((a, b) -> a + ", " + b).orElse("No donos yet")));
        button("Leaderboard", () -> say(score.entrySet().stream()
            .sorted((a, b) -> b.getValue() - a.getValue()).limit(5)
            .map(e -> e.getKey() + " " + e.getValue()).reduce((a, b) -> a + ", " + b).orElse("Empty")));
        // One click sends one /tpa to the donor you choose
        for (String d : recent.subList(0, Math.min(4, recent.size())))
            button("TPA " + d, () -> {
                if (client != null && client.player != null) client.player.networkHandler.sendChatCommand("tpa " + d);
                close();
            });
        button("Reset all", () -> {
            score.clear(); donors.clear(); recent.clear(); raised = 0;
            deaths = kills = bounty = progress = ticks = 0; say("Everything reset");
        });
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, status, width / 2, 50, 0xFFFF55);
    }

    @Override
    public boolean shouldPause() { return false; }
}
