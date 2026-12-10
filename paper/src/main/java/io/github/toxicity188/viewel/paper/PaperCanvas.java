package io.github.toxicity188.viewel.paper;

import io.github.toxicity188.viewel.*;
import io.github.toxicity188.lexel.context.Context;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import java.util.*;
import java.util.function.*;

/** Host-owned font mapping for a specific pack revision. No network or file IO in rendering. */
public record PaperCanvas(String revision,Predicate<Player> applied,Function<String,Component> sprite,IntFunction<Component> space,
                          Function<ItemStack,Component> itemIcon,ToIntFunction<Component> iconAdvance,BiFunction<ItemStack,Integer,Component> sizedItemIcon) {
    public PaperCanvas(String revision,Predicate<Player> applied,Function<String,Component> sprite,IntFunction<Component> space,
                       Function<ItemStack,Component> itemIcon,ToIntFunction<Component> iconAdvance) {
        this(revision,applied,sprite,space,itemIcon,iconAdvance,(item,height)->itemIcon.apply(item));
    }
    public PaperCanvas {
        Objects.requireNonNull(revision); Objects.requireNonNull(applied);
        Objects.requireNonNull(sprite); Objects.requireNonNull(space); Objects.requireNonNull(itemIcon); Objects.requireNonNull(iconAdvance); Objects.requireNonNull(sizedItemIcon);
    }
    List<DialogBody> paint(CanvasLayout layout,ViewContent<Player,ItemStack> view,Context context,IntFunction<ClickEvent> bind,Function<String,Component> caption) {
        if(!layout.elements().isEmpty()) return List.of(scene(layout,view,context,bind,caption));
        var body=new ArrayList<DialogBody>();
        int width=layout.width();
        var brass=TextColor.color(0xe2c189);
        body.add(DialogBody.plainMessage(Component.empty().append(sprite.apply("panel")).append(Component.text("  ")).append(view.title().colorIfAbsent(brass))
                .append(Component.text("  ")).append(sprite.apply("panel")),width));
        for(var element:view.body()) {
            Component line=switch(element) {
                case ViewContent.Text<ItemStack> t -> t.component().colorIfAbsent(TextColor.color(0xffedcf));
                case ViewContent.Item<ItemStack> i -> {
                    var owned=i.value().clone();
                    if(owned.isEmpty()) throw new IllegalArgumentException("Empty item body");
                    yield Component.empty().append(itemIcon.apply(owned)).append(Component.text("  ")).append(owned.displayName())
                            .append(owned.getAmount()>1?Component.text(" ×"+owned.getAmount()):Component.empty())
                            .hoverEvent(owned.asHoverEvent());
                }
            };
            body.add(DialogBody.plainMessage(line,width));
        }
        for(int start=0;start<view.buttons().size();start+=layout.columns()) {
            var row=Component.text();
            for(int index=start;index<Math.min(start+layout.columns(),view.buttons().size());index++) {
                var button=view.buttons().get(index);
                if(index>start) row.append(Component.text("    "));
                var face=Component.text().append(sprite.apply("button")).append(Component.text(" "))
                        .append(button.label().colorIfAbsent(brass)).append(Component.text(" ")).append(sprite.apply("button")).build()
                        .clickEvent(bind.apply(index)).hoverEvent(HoverEvent.showText(button.tooltip()==null?button.label():button.tooltip()));
                row.append(face);
            }
            body.add(DialogBody.plainMessage(row.build(),width));
        }
        return List.copyOf(body);
    }
    private record Run(int x,int width,Component component) {}
    /** Optional revision-scoped lookup for precompiled display sizes and button skins. */
    public interface SpriteCatalog extends Function<String,Component> {
        boolean contains(String name);
        default Component atHeight(String name,int height) {
            String variant=name+"_"+height;
            return apply(contains(variant)?variant:name);
        }
    }
    private static final Set<Integer> FITTED=Set.of(79,88,102,104,154,157,159);
    private static final int[] ASCII={4,2,4,6,6,6,6,2,4,4,4,6,2,6,2,6,6,6,6,6,6,6,6,6,6,6,2,2,5,6,5,6,7,6,6,6,6,6,6,6,6,4,6,6,6,6,6,6,6,6,6,6,6,6,6,6,6,6,6,4,6,4,6,6,3,6,6,6,6,6,5,6,6,2,6,5,3,6,6,6,6,6,6,6,4,6,6,6,6,6,6,4,2,4,7};
    private static int measure(Component text) { return measure(text,false); }
    private static int measure(Component text,boolean parentBold) {
        var bold=text.decoration(net.kyori.adventure.text.format.TextDecoration.BOLD);
        boolean active=bold==net.kyori.adventure.text.format.TextDecoration.State.TRUE || (bold==net.kyori.adventure.text.format.TextDecoration.State.NOT_SET && parentBold);
        String content=text instanceof net.kyori.adventure.text.TextComponent literal ? literal.content() :
                net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(text.children(List.of()));
        int width=content.codePoints().map(cp->(cp>=32 && cp<=126?ASCII[cp-32]:cp>=0xac00 && cp<=0xd7a3?9:6)+(active?1:0)).sum();
        for(var child:text.children()) width+=measure(child,active);
        return width;
    }
    private DialogBody scene(CanvasLayout layout,ViewContent<Player,ItemStack> view,Context context,IntFunction<ClickEvent> bind,Function<String,Component> caption) {
        var lines=new TreeMap<Integer,List<Run>>();
        for(var e:layout.elements()) {
            if(!e.shown(context)) continue;
            var r=e.bounds();
            Component face;
            int advance;
            if(e.action()) {
                if(e.index()>=view.buttons().size()) continue;
                var button=view.buttons().get(e.index());
                boolean enabled=e.active(context);
                var style=enabled?(e.kind()==CanvasLayout.Kind.BUTTON && "danger".equals(e.sprite())?"danger":"button"):"disabled";
                if(enabled && e.value()!=null && Boolean.TRUE.equals(context.get(e.value()))) style="selected";
                var click=enabled?bind.apply(e.index()):null;
                for(int dy=0;dy<r.height();dy+=9) {
                    boolean fitted=r.height()==18 && (sprite instanceof SpriteCatalog catalog ?
                            catalog.contains(style+"_face_"+r.width()) && catalog.contains("hit_"+r.width()) : FITTED.contains(r.width()));
                    var skin=fitted ? Component.empty().append(sprite.apply((dy==0?style+"_face_":"hit_")+r.width())).append(space.apply(-1)) : tile(style,r.width());
                    var strip=Component.text().append(skin);
                    if(dy==(r.height()/18)*9) {
                        var label=button.label(); int labelWidth=measure(label);
                        if(e.kind()==CanvasLayout.Kind.ICON_BUTTON && e.sprite()!=null) {
                            var icon=sprite.apply(e.sprite());
                            label=Component.empty().append(icon).append(space.apply(2)).append(label);
                            labelWidth+=iconAdvance.applyAsInt(icon)+2;
                        } else if(e.kind()==CanvasLayout.Kind.CHECKBOX) {
                            String prefix=style.equals("selected")?"[x] ":"[ ] ";
                            label=Component.text(prefix).append(label);
                            labelWidth+=measure(Component.text(prefix));
                        }
                        if(labelWidth>r.width()-4) { label=Component.text("…"); labelWidth=6; }
                        int lead=(r.width()-labelWidth)/2;
                        strip.append(space.apply(lead-r.width())).append(label.colorIfAbsent(TextColor.color(0xffe9bb)))
                                .append(space.apply(r.width()-lead-labelWidth));
                    }
                    add(lines,r.y()+dy,new Run(r.x(),r.width(),strip.build().clickEvent(click)
                            .hoverEvent(HoverEvent.showText(button.tooltip()==null?button.label():button.tooltip()))));
                }
                continue;
            }
            switch(e.kind()) {
                case PANEL -> {
                    face=e.sprite()==null ? Component.empty().append(sprite.apply("journal_left")).append(space.apply(-1))
                            .append(sprite.apply("journal_right")) : sprite.apply(e.sprite());
                    advance=e.sprite()==null ? 353 : iconAdvance.applyAsInt(face);
                }
                case IMAGE -> { String name=Objects.requireNonNull(e.sprite()); face=sprite instanceof SpriteCatalog catalog?catalog.atHeight(name,r.height()):sprite.apply(name); advance=iconAdvance.applyAsInt(face); }
                case SPACER -> { continue; }
                case PROGRESS -> {
                    var n=context.get(Objects.requireNonNull(e.value()),Number.class);
                    int fill=n==null?0:(int)Math.round(r.width()*Math.clamp(n.doubleValue(),0,1));
                    face=Component.empty().append(tile(e.sprite()==null?"progress":e.sprite(),fill)).append(tile("track",r.width()-fill)); advance=r.width();
                }
                case ITEM_SLOT -> {
                    if(e.index()>=view.body().size() || !(view.body().get(e.index()) instanceof ViewContent.Item<ItemStack> item)) continue;
                    var stack=item.value();
                    if(stack.isEmpty()) throw new IllegalArgumentException("Empty item body");
                    var count=stack.getAmount()>1?Component.text(" ×"+stack.getAmount()):Component.empty();
                    var owned=stack.clone();
                    var icon=sizedItemIcon.apply(owned,r.height());
                    int available=Math.max(1,r.width()-measure(count));
                    int ink=Math.max(1,iconAdvance.applyAsInt(icon)-1);
                    if(ink>available) {
                        int fitHeight=Math.max(1,(int)((long)r.height()*available/ink));
                        icon=sizedItemIcon.apply(owned,fitHeight);
                    }
                    face=Component.empty().append(icon).append(count).hoverEvent(stack.asHoverEvent());
                    advance=iconAdvance.applyAsInt(icon)+measure(count);
                }
                case TEXT -> {
                    if("title".equals(e.value())) face=view.title();
                    else if(e.value()!=null) face=caption.apply(e.value());
                    else if(e.index()<view.body().size() && view.body().get(e.index()) instanceof ViewContent.Text<ItemStack> t) face=t.component();
                    else continue;
                    advance=measure(face);
                    if(advance>r.width()) { face=Component.text("…").hoverEvent(HoverEvent.showText(face)); advance=6; }
                    face=face.colorIfAbsent(TextColor.color(0xffe9d4));
                }
                default -> throw new IllegalStateException("Unexpected non-action: "+e.kind());
            }
            int offset=switch(e.align()) {case "end" -> r.width()-advance; case "center" -> (r.width()-advance)/2; default -> 0;};
            add(lines,r.y(),new Run(r.x()+Math.max(0,offset),advance,face));
        }
        var page=Component.text().shadowColor(net.kyori.adventure.text.format.ShadowColor.none());
        for(int y=0;y<layout.height();y+=9) {
            if(y!=0) page.append(Component.newline());
            int cursor=0;
            for(var run:lines.getOrDefault(y,List.of())) {
                page.append(space.apply(run.x-cursor)).append(run.component);
                cursor=run.x+run.width;
            }
            page.append(space.apply(layout.width()-cursor));
        }
        return DialogBody.plainMessage(page.build(),Math.min(1024,layout.width()+128));
    }
    private static void add(Map<Integer,List<Run>> rows,int y,Run run) {
        rows.computeIfAbsent(y,ignored->new ArrayList<>()).add(run);
    }
    private Component tile(String name,int width) {
        var out=Component.text();
        for(int size=128;size>0;size/=2) while(width>=size) {
            out.append(sprite.apply(name+"_"+size)).append(space.apply(-1)); width-=size;
        }
        return out.build();
    }
}
