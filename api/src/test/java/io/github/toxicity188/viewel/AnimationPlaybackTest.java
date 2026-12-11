package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.GamlBuilder;
import io.github.toxicity188.lexel.Lexel;
import io.github.toxicity188.lexel.context.Context;
import io.github.toxicity188.viewel.animation.AnimationPlayback;
import io.github.toxicity188.viewel.animation.AnimationTemplate;
import io.github.toxicity188.viewel.animation.FrameAnimations;
import io.github.toxicity188.viewel.animation.Timeline;
import io.github.toxicity188.viewel.definition.ViewDefinition;
import io.github.toxicity188.viewel.definition.ViewelGaml;
import io.github.toxicity188.viewel.internal.ViewCompiler;
import io.github.toxicity188.viewel.layout.CanvasLayout;
import io.github.toxicity188.viewel.view.ViewContent;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;

import static io.github.toxicity188.viewel.animation.AnimationPlayback.Operation.*;
import static io.github.toxicity188.viewel.animation.AnimationPlayback.State.*;
import static io.github.toxicity188.viewel.animation.AnimationTemplate.Easing.*;
import static org.junit.jupiter.api.Assertions.*;

class AnimationPlaybackTest {
    @Test
    void finiteBoundariesAndTerminalControls() {
        var template = new AnimationTemplate<>(new Timeline<>(List.of("a", "b"), 5, 2), false, LINEAR);
        var playback = template.playback();
        assertEquals("a", playback.sample(4).value());
        assertEquals("b", playback.sample(5).value());
        assertEquals(0, playback.sample(10).frame());
        assertEquals(PLAYING, playback.sample(19).state());
        assertEquals(COMPLETED, playback.sample(20).state());
        assertEquals(1.0, playback.sample(20).progress());
        playback.control(STOP, 21, 0);
        assertEquals(STOPPED, playback.sample(30).state());
        assertEquals("b", playback.sample(30).value());
        playback.control(RESUME, 30, 0);
        assertEquals(STOPPED, playback.sample(30).state());
        playback.control(START, 30, 0);
        playback.control(START, 34, 0);
        assertEquals(5, playback.sample(35).elapsed());
        playback.control(SEEK, 36, Long.MAX_VALUE);
        assertEquals(COMPLETED, playback.sample(37).state());
        playback.control(RESTART, 38, 0);
        assertEquals(0, playback.sample(38).elapsed());
        assertThrows(IllegalArgumentException.class, () -> playback.control(SEEK, 38, -1));
    }

    @Test
    void loopPauseSeekAndInterpolation() {
        var template = new AnimationTemplate<>(new Timeline<>(List.of(0.0, 100.0), 8, 1), true, SMOOTHSTEP,
            (from, to, t) -> Timeline.interpolate(from, to, t, false));
        var playback = template.playback();
        assertEquals(15.625, playback.sample(2).value());
        assertEquals(100.0, playback.sample(8).value());
        assertEquals(0.0, playback.sample(16).value());
        playback.control(TOGGLE, 18, 0);
        assertEquals(PAUSED, playback.sample(100).state());
        assertEquals(18, playback.sample(100).elapsed());
        playback.control(SEEK, 100, 35);
        assertEquals(3, playback.sample(101).position());
        assertEquals(PAUSED, playback.sample(101).state());
        playback.control(RESUME, 110, 0);
        assertEquals(50.0, playback.sample(111).value());
        playback.control(SEEK, 112, Long.MAX_VALUE);
        assertEquals(Long.MAX_VALUE, playback.sample(117).elapsed());
    }

    @Test
    void renderSamplesEachProviderOnceAndKeepsFrameClocksIndependent() {
        var builds = new AtomicInteger();
        FrameAnimations.Value<String> frame = (p, c) -> builds.incrementAndGet();
        var tracks = Map.of("meter", new AnimationTemplate<>(new Timeline<>(List.of(frame), 10, 1), false, LINEAR));
        var parent = new FrameAnimations<>(tracks, 50);
        var other = new FrameAnimations<>(tracks, 80);
        var context = parent.evaluate("A", Context.empty(), parent.frameTicks(54));
        assertEquals(1, context.get("animation.meter.value"));
        assertEquals(4L, context.get("animation.meter.position"));
        assertEquals(1, builds.get());
        assertTrue(parent.advancing());
        parent.suspend(54);
        assertFalse(parent.advancing());
        assertEquals(4, parent.frameTicks(100));
        assertEquals("COMPLETED", other.evaluate("B", Context.empty(), other.frameTicks(100)).get("animation.meter.state"));
        assertFalse(other.advancing());
        parent.resume(101);
        parent.control("meter", PAUSE, parent.frameTicks(102), 0);
        assertEquals(5L, parent.evaluate("A", Context.empty(), parent.frameTicks(110)).get("animation.meter.elapsed"));
        assertFalse(parent.advancing());
        assertEquals(3, builds.get());
    }

    @Test
    void declarativeNumericTextAndSpriteUseTheSameRenderSnapshot() {
        var binder = ViewelGaml.registerDefinitions(new GamlBuilder()).create();
        var source = """
            title: Track
            renderer: canvas
            canvas:
              width: 64
              height: 32
              elements:
                - {type: image, sprite: '@animation:icon'}
            body:
              - {type: track, id: meter, kind: number, frames: [0, 100], ticks-per-frame: 4, repetitions: 1, loop: false, easing: linear}
              - {type: track, id: icon, kind: sprite, frames: [a, b], ticks-per-frame: 2, repetitions: 1, loop: true, easing: linear}
              - {type: track, id: label, kind: text, frames: ['First', 'Second'], ticks-per-frame: 2, repetitions: 1, loop: true, easing: linear}
            buttons:
              - {label: Seek, action: {type: animation, id: meter, operation: seek, tick: 2}}
            """;
        var compiler = new ViewCompiler<String, String>(Lexel.<String>builder().create(), Map.of(), Map.of(), Map.of(), UnaryOperator.identity());
        var definition = binder.fromYaml(source, ViewDefinition.class);
        var view = compiler.compile(binder.fromYaml(binder.toYaml(definition), ViewDefinition.class));
        var context = new FrameAnimations<>(view.animations()).evaluate("A", Context.empty(), 2);
        assertEquals(50.0, context.get("animation.meter.value"));
        assertEquals("b", ((CanvasLayout.Image) view.canvas().orElseThrow().elements().getFirst()).resolve(context));
        assertEquals(Component.text("Second"), ((ViewContent.Text<?>) view.renderSampled("A", context).body().getFirst()).component());
        assertThrows(IllegalArgumentException.class, () -> compiler.compile(binder.fromYaml(source.replace("id: meter, operation", "id: missing, operation"), ViewDefinition.class)));
        assertThrows(IllegalArgumentException.class, () -> compiler.compile(binder.fromYaml(source.replace("@animation:icon", "@animation:meter"), ViewDefinition.class)));
    }
}
