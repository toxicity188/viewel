import io.github.toxicity188.viewel.*;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;

/** Verifies public dependency exposure through a published artifact. */
public final class Consumer {
    public static void main(String[] args) {
        if(io.github.toxicity188.viewel.pack.BitmapFont.space(-9).length()!=2) throw new AssertionError("Missing pack compiler");
        var lexel = Lexel.<String>builder().create();
        var view = new ViewBuilder<String,String>(lexel.parse("Profile")).build();
        if (view.render("player", Context.empty()).title() == null) throw new AssertionError("Missing title");
    }
}
