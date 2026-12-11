# Getting started

Add the [dependencies](../README.md#install) to a JDK 25 Paper plugin. Save this descriptor as `src/main/resources/plugin.yml` and tailor the main class to your plugin's package. The descriptor uses the 26.3 API floor declared by the reference plugin. Use Folia support only if the rest of your plugin follows Folia's scheduler rules.

```yaml
name: JournalExample
version: '1.0.0'
main: example.journal.JournalPlugin
api-version: '26.3'
folia-supported: true
commands:
  journal:
    description: Open the journal
```

Save the bundled [README profile](../README.md#open-your-first-view) as `src/main/resources/profile.yml`. The class below starts with a Java template. Set `USE_YAML` to `true` to load the bundled profile instead.

```java
package example.journal;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.itemel.paper.PaperItemel;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.paper.PaperViewel;
import io.github.toxicity188.viewel.view.ViewBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public final class JournalPlugin extends JavaPlugin {
    private static final boolean USE_YAML = false;

    private PaperViewel engine;

    @Override
    public void onEnable() {
        var lexel = Lexel.<Player>builder().localeProvider(Player::locale).create();
        var itemel = PaperItemel.builder(lexel).create();
        var builder = PaperViewel.builder(this, lexel, itemel);
        if (USE_YAML) {
            var bundle = readBundle();
            engine = builder.create();
            engine.reload(bundle);
        } else {
            var profile = new ViewBuilder<Player, ItemStack>(lexel.parse("Profile"))
                .text((player, context) -> Component.text(player.getName()))
                .button(lexel.parse("Close"), ActionIntent.CANCEL, action -> action.session().close())
                .build();
            engine = builder.view("profile", profile).create();
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player player) {
            player.getScheduler().run(this, task -> engine.open(player, "profile"), null);
        }
        return true;
    }

    @Override
    public void onDisable() {
        if (engine != null) {
            engine.close();
        }
    }

    private ViewBundle readBundle() {
        var gaml = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var resource = Objects.requireNonNull(getResource("profile.yml"), "Missing profile.yml");
        try (var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            return Objects.requireNonNull(gaml.fromYaml(reader, ViewBundle.class), "Empty profile.yml");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
```

Run `/journal` as a player. The default Renderer opens a native Dialog. The command uses the player's entity scheduler on both Paper and Folia. Use the same ownership rule for session operations and for providers that read player data. Shared provider state may be accessed concurrently by Folia regions.

Continue with [view bundles and providers](schema.md) to display equipment and player-specific text.
