package io.github.toxicity188.viewel;

/** Bounded scene viewport and action grid. Units are Minecraft GUI pixels. */
public record CanvasLayout(int width,int height,int columns,String theme,java.util.List<Element> elements) {
    public enum Kind { IMAGE, TEXT, ITEM_SLOT, BUTTON, ICON_BUTTON, PANEL, PROGRESS, CHECKBOX, TAB, SPACER }
    /** Half-open rectangle shared by paint and interaction. */
    public record Rect(int x,int y,int width,int height) {
        public Rect {
            if(x<0 || y<0 || width<1 || height<1 || x>512 || y>512 || width>512 || height>512)
                throw new IllegalArgumentException("Invalid canvas bounds");
        }
        public boolean contains(int px,int py) { return px>=x && px<x+width && py>=y && py<y+height; }
        public boolean intersects(Rect b) { return x<b.x+b.width && b.x<x+width && y<b.y+b.height && b.y<y+height; }
    }
    public record Element(String id,Kind kind,Rect bounds,int index,String sprite,String value,String enabled,String visible,String align) {
        public Element(String id,Kind kind,Rect bounds,int index,String sprite,String value,String enabled,String visible) { this(id,kind,bounds,index,sprite,value,enabled,visible,"start"); }
        public Element {
            if(!java.util.Set.of("start","center","end").contains(align)) throw new IllegalArgumentException("Invalid text alignment: "+align);
            if(id.isBlank() || index<0 || index>1023) throw new IllegalArgumentException("Invalid canvas element");
            java.util.Objects.requireNonNull(kind); java.util.Objects.requireNonNull(bounds);
        }
        public boolean action() { return switch(kind) { case BUTTON, ICON_BUTTON, CHECKBOX, TAB -> true; default -> false; }; }
        public boolean active(io.github.toxicity188.lexel.context.Context context) {
            return (enabled==null || Boolean.TRUE.equals(context.get(enabled))) && shown(context);
        }
        public boolean shown(io.github.toxicity188.lexel.context.Context context) { return visible==null || Boolean.TRUE.equals(context.get(visible)); }
    }
    public CanvasLayout(int width,int height,int columns,String theme) { this(width,height,columns,theme,java.util.List.of()); }
    public CanvasLayout {
        if(width<64 || width>512 || height<16 || height>512 || columns<1 || columns>4)
            throw new IllegalArgumentException("Invalid canvas dimensions");
        if (!"rpg".equals(theme)) throw new IllegalArgumentException("Unknown canvas theme: "+theme);
        elements=java.util.List.copyOf(elements);
        var ids=new java.util.HashSet<String>();
        var actions=new java.util.HashSet<Integer>();
        if(elements.size()>256) throw new IllegalArgumentException("Too many canvas elements");
        for(int i=0;i<elements.size();i++) {
            var e=elements.get(i); var r=e.bounds();
            if(!ids.add(e.id()) || r.x+r.width>width || r.y+r.height>height || r.y%9!=0)
                throw new IllegalArgumentException("Invalid placement: "+e.id());
            if(e.action() && !actions.add(e.index())) throw new IllegalArgumentException("Duplicate action projection: "+e.index());
            for(int j=0;j<i;j++) if(e.action() && elements.get(j).action() && r.intersects(elements.get(j).bounds))
                throw new IllegalArgumentException("Overlapping actions: "+e.id()+" and "+elements.get(j).id());
        }
    }
}
