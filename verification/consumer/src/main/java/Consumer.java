import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.action.ActionIntent;
import io.github.toxicity188.viewel.definition.ViewBundle;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.pack.BitmapFont;
import io.github.toxicity188.viewel.view.ViewBuilder;

/**
 * Verifies public dependency exposure through the local verification repository.
 */
public final class Consumer {
    public static void main(String[] args) throws ClassNotFoundException {
        var loader = Consumer.class.getClassLoader();
        Class.forName("io.github.toxicity188.viewel.paper.internal.folialib.FoliaLib", false, loader);
        if (loader.getResource("com/tcoded/folialib/FoliaLib.class") != null) throw new AssertionError("Unrelocated FoliaLib");
        Class.forName("io.github.toxicity188.viewel.paper.internal.anvilgui.AnvilGUI", false, loader);
        if (loader.getResource("net/wesjd/anvilgui/AnvilGUI.class") != null) throw new AssertionError("Unrelocated AnvilGUI");
        if (BitmapFont.space(-9).length() != 2) throw new AssertionError("Missing pack compiler");
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var bundle = binder.fromYaml("config-version: 1\nviews: {profile: {title: Profile}}", ViewBundle.class);
        if (!bundle.views().containsKey("profile")) throw new AssertionError("Missing bundled view");
        var lexel = Lexel.<String>builder().create();
        var view = new ViewBuilder<String, String>(lexel.parse("Profile"))
            .button(lexel.parse("Close"), ActionIntent.CANCEL, action -> action.session().close())
            .build();
        if (view.render("player", Context.empty()).buttons().getFirst().intent() != ActionIntent.CANCEL) {
            throw new AssertionError("Missing cancel intent");
        }
    }
}
