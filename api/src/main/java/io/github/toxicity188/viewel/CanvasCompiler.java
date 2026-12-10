package io.github.toxicity188.viewel;

import io.github.toxicity188.gaml.tree.*;
import java.util.*;

/** Resolves declarative groups to a bounded, ordered rectangle list at template compilation. */
final class CanvasCompiler {
    private CanvasCompiler() {}
    static YamlMapping encode(CanvasLayout layout) {
        var scene=new YamlMapping();
        scene.put("width",new YamlScalar(layout.width()));
        scene.put("height",new YamlScalar(layout.height()));
        scene.put("columns",new YamlScalar(layout.columns()));
        scene.put("theme",new YamlScalar(layout.theme()));
        var elements=new YamlSequence();
        for(var element:layout.elements()) {
            var node=new YamlMapping();
            node.put("id",new YamlScalar(element.id()));
            node.put("type",new YamlScalar(element.kind().name().toLowerCase(Locale.ROOT).replace('_','-')));
            var rect=element.bounds();
            node.put("x",new YamlScalar(rect.x()));
            node.put("y",new YamlScalar(rect.y()));
            node.put("width",new YamlScalar(rect.width()));
            node.put("height",new YamlScalar(rect.height()));
            node.put("index",new YamlScalar(element.index()));
            if(!element.align().equals("start")) node.put("align",new YamlScalar(element.align()));
            if(element.sprite()!=null) node.put("sprite",new YamlScalar(element.sprite()));
            if(element.value()!=null) node.put("value",new YamlScalar(element.value()));
            if(element.enabled()!=null) node.put("enabled",new YamlScalar(element.enabled()));
            if(element.visible()!=null) node.put("visible",new YamlScalar(element.visible()));
            elements.add(node);
        }
        scene.put("elements",elements);
        return scene;
    }
    static CanvasLayout compile(YamlMapping scene,String theme) {
        check(scene,"width","height","columns","elements");
        int width=number(scene,"width",-1),height=number(scene,"height",-1),columns=number(scene,"columns",1);
        var out=new ArrayList<CanvasLayout.Element>();
        if(scene.contains("elements")) arrange(nodes(scene,"elements"),new CanvasLayout.Rect(0,0,width,height),"absolute",1,0,out,0,new int[]{512});
        return new CanvasLayout(width,height,columns,theme,out);
    }
    private static void arrange(List<YamlElement> nodes,CanvasLayout.Rect parent,String mode,int columns,int gap,
                                List<CanvasLayout.Element> out,int depth,int[] budget) {
        if(depth>16 || columns<1 || columns>64 || gap<0 || gap>512) throw new IllegalArgumentException("Invalid layout group");
        int cursor=0, rowHeight=0;
        for(int i=0;i<nodes.size();i++) {
            if(--budget[0]<0) throw new IllegalArgumentException("Layout expansion exceeds limit");
            var node=nodes.get(i).asMapping();
            check(node,"type","id","x","y","width","height","margin","padding","gap","columns","anchor","children","index","sprite","value","enabled","visible","align");
            int margin=number(node,"margin",0),pad=number(node,"padding",0);
            if(margin<0 || margin>256 || pad<0 || pad>256) throw new IllegalArgumentException("Invalid inset");
            int cell=(parent.width()-(columns-1)*gap)/columns;
            int w=number(node,"width",(mode.equals("grid")?cell:parent.width())-2*margin);
            int h=number(node,"height",9);
            int dx=number(node,"x",0),dy=number(node,"y",0);
            if(dx<0 || dx>512 || dy<0 || dy>512 || w<1 || w>512 || h<1 || h>512)
                throw new IllegalArgumentException("Invalid child dimensions");
            switch(mode) {
                case "row" -> { dx+=cursor; cursor+=w+2*margin+gap; }
                case "column" -> { dy+=cursor; cursor+=h+2*margin+gap; }
                case "grid" -> {
                    if(i>0 && i%columns==0) { cursor+=rowHeight+gap; rowHeight=0; }
                    rowHeight=Math.max(rowHeight,dy+h+2*margin);
                    dx+=(i%columns)*(cell+gap);
                    dy+=cursor;
                    if(w+2*margin>cell) throw new IllegalArgumentException("Grid cell overflow");
                }
                case "stack","absolute" -> {}
                default -> throw new IllegalArgumentException("Unknown layout: "+mode);
            }
            int available=mode.equals("grid")?cell:parent.width();
            switch(string(node,"anchor","start")) {
                case "start" -> {}
                case "center" -> dx+=(available-w-2*margin)/2;
                case "end" -> dx+=available-w-2*margin;
                default -> throw new IllegalArgumentException("Unknown anchor");
            }
            var rect=new CanvasLayout.Rect(Math.addExact(parent.x(),Math.addExact(dx,margin)),Math.addExact(parent.y(),Math.addExact(dy,margin)),w,h);
            if(rect.x()+w>parent.x()+parent.width() || rect.y()+h>parent.y()+parent.height()) throw new IllegalArgumentException("Canvas group overflow");
            String type=string(node,"type","");
            if(node.contains("children")) {
                arrange(nodes(node,"children"),new CanvasLayout.Rect(rect.x()+pad,rect.y()+pad,w-2*pad,h-2*pad),
                        type,number(node,"columns",1),number(node,"gap",0),out,depth+1,budget);
            } else out.add(new CanvasLayout.Element(string(node,"id","cell-"+out.size()),
                    CanvasLayout.Kind.valueOf(type.toUpperCase(Locale.ROOT).replace('-','_')),rect,number(node,"index",0),
                    string(node,"sprite",null),string(node,"value",null),string(node,"enabled",null),string(node,"visible",null),string(node,"align","start")));
        }
    }
    private static List<YamlElement> nodes(YamlMapping node,String key) { return Objects.requireNonNull(node.get(key)).asSequence().elements(); }
    private static int number(YamlMapping node,String key,int fallback) {
        var v=node.get(key); return v==null?fallback:v.asScalar().asInt();
    }
    private static String string(YamlMapping node,String key,String fallback) {
        var v=node.get(key); return v==null?fallback:v.asScalar().asString();
    }
    private static void check(YamlMapping node,String... keys) {
        if(!Set.of(keys).containsAll(node.entries().keySet())) throw new IllegalArgumentException("Unexpected canvas fields: "+node.entries().keySet());
    }
}
