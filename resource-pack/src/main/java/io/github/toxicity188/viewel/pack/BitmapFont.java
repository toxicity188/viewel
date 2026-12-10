package io.github.toxicity188.viewel.pack;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Compiles equally sized RGBA cells into one bitmap provider plus signed cursor advances. */
public final class BitmapFont {
    /** Maximum source cell edge in the Minecraft 26.4 client font texture. */
    public static final int MAX_CELL_SIZE = 256;
    private BitmapFont() {}
    public record Glyph(String text,int width,int height,int advance) {}
    public record Result(ResourcePack pack,Map<String,Glyph> glyphs) {
        public Result { glyphs=Map.copyOf(glyphs); }
    }
    public static String space(int pixels) {
        if (Math.abs((long)pixels)>1023) throw new IllegalArgumentException("Space exceeds 1023 pixels");
        var text=new StringBuilder();
        for(int i=0;i<10;i++) if ((Math.abs(pixels)&(1<<i))!=0) text.append((char)((pixels<0?0xe010:0xe000)+i));
        return text.toString();
    }
    /** Keys are explicit private-use codepoints. Existing assignments survive asset additions. */
    public record Sprite(int codepoint,BufferedImage image,int displayHeight,int ascent) {
        public Sprite(int codepoint,BufferedImage image) { this(codepoint,image,image.getHeight(),Math.min(7,image.getHeight())); }
        public Sprite {
            Objects.requireNonNull(image);
            if(displayHeight<1 || displayHeight>4096 || ascent>displayHeight) throw new IllegalArgumentException("Invalid bitmap height/ascent for U+"+Integer.toHexString(codepoint));
            if (image.getWidth() > MAX_CELL_SIZE || image.getHeight() > MAX_CELL_SIZE)
                throw new IllegalArgumentException("Bitmap source cell exceeds 256 pixels: " + image.getWidth() + "x" + image.getHeight());
        }
    }
    private static int inkWidth(BufferedImage image) {
        for (int x=image.getWidth()-1;x>=0;x--)
            for (int y=0;y<image.getHeight();y++)
                if ((image.getRGB(x,y)>>>24)!=0) return x+1;
        throw new IllegalArgumentException("Empty bitmap glyph");
    }
    /** Adds independently sized plate glyphs to the same font and resource snapshot. */
    public static Result plates(String namespace,Result base,Map<String,Sprite> plates) throws IOException {
        var files=new TreeMap<>(base.pack.merged(Map.of(),ResourcePack.Collision.FAIL));
        var glyphs=new TreeMap<>(base.glyphs);
        var path="assets/"+namespace+"/font/journal.json";
        var original=new String(Objects.requireNonNull(files.get(path)),StandardCharsets.UTF_8);
        var json=new StringBuilder(original.substring(0,original.length()-2));
        var used=new HashSet<String>();
        glyphs.values().forEach(g -> used.add(g.text));
        var textureFiles=new HashMap<String,String>();
        for(var e:new TreeMap<>(plates).entrySet()) {
            if(!e.getKey().matches("[a-z0-9_]+") || glyphs.containsKey(e.getKey())) throw new IllegalArgumentException("Invalid plate id");
            var s=e.getValue(); var image=s.image(); var symbol=Character.toString(s.codepoint());
            if(s.codepoint()<0xe100 || s.codepoint()>0xf8ff || !used.add(symbol)) throw new IllegalArgumentException("Invalid plate");
            var out=new ByteArrayOutputStream(); ImageIO.write(image,"png",out);
            byte[] bytes=out.toByteArray();
            String name=textureFiles.computeIfAbsent(ResourcePack.sha1(bytes),hash->"font/plate_"+e.getKey()+".png");
            files.putIfAbsent("assets/"+namespace+"/textures/"+name,bytes);
            json.append(",{\"type\":\"bitmap\",\"file\":\"").append(namespace).append(':').append(name)
                    .append("\",\"height\":").append(s.displayHeight()).append(",\"ascent\":").append(s.ascent()).append(",\"chars\":[\"").append(symbol).append("\"]}");
            int width=Math.round(inkWidth(image)*((float)s.displayHeight()/image.getHeight()));
            glyphs.put(e.getKey(),new Glyph(symbol,width,s.displayHeight(),width+1));
        }
        files.put(path,json.append("]}").toString().getBytes(StandardCharsets.UTF_8));
        return new Result(new ResourcePack(files.entrySet().stream().map(e -> new PackEntry(e.getKey(),e.getValue())).toList()),glyphs);
    }
    /** Compiles a heterogeneous manifest, grouping the most common cell and display metrics in an atlas. */
    public static Result compileCatalog(String namespace,Map<String,Sprite> sprites) throws IOException {
        record Metrics(int width,int height,int display,int ascent) {}
        if(sprites.isEmpty() || sprites.size()>256) throw new IllegalArgumentException("Invalid font catalog size");
        var groups=new LinkedHashMap<Metrics,Map<String,Sprite>>();
        new TreeMap<>(sprites).forEach((id,s)->groups.computeIfAbsent(
                new Metrics(s.image().getWidth(),s.image().getHeight(),s.displayHeight(),s.ascent()),key->new TreeMap<>()).put(id,s));
        var main=groups.entrySet().stream().max(Comparator.comparingInt(e->e.getValue().size())).orElseThrow();
        var rest=new TreeMap<>(sprites);
        main.getValue().keySet().forEach(rest::remove);
        return plates(namespace,compile(namespace,main.getValue(),main.getKey().display,main.getKey().ascent),rest);
    }
    /** References a fixed cell of a texture already supplied by the host pack or vanilla. */
    public record SheetGlyph(String file,int columns,int rows,int column,int row,int codepoint,int height,int ascent,int inkWidth,int cellHeight) {
        public SheetGlyph {
            if(!file.matches("[a-z0-9_.-]+:[a-z0-9_/-]+\\.png") || file.contains("..") ||
                    columns<1 || rows<1 || (long)columns*rows>4096 || column<0 || column>=columns || row<0 || row>=rows ||
                    codepoint<0xe100 || codepoint>0xf8ff || height<1 || height>4096 || ascent>height ||
                    cellHeight<1 || cellHeight>MAX_CELL_SIZE || inkWidth<1 || inkWidth>MAX_CELL_SIZE)
                throw new IllegalArgumentException("Invalid bitmap sheet region: "+file);
        }
    }
    public static Result referenceCells(String namespace,Result base,Map<String,SheetGlyph> cells) {
        var files=new TreeMap<>(base.pack.toMap());
        String path="assets/"+namespace+"/font/journal.json";
        String source=new String(Objects.requireNonNull(files.get(path)),StandardCharsets.UTF_8);
        var json=new StringBuilder(source.substring(0,source.length()-2));
        var glyphs=new TreeMap<>(base.glyphs);
        var used=new HashSet<String>(); glyphs.values().forEach(g->used.add(g.text));
        for(var entry:new TreeMap<>(cells).entrySet()) {
            var c=entry.getValue(); String symbol=Character.toString(c.codepoint);
            if(glyphs.containsKey(entry.getKey()) || !used.add(symbol)) throw new IllegalArgumentException("Duplicate sheet glyph: "+entry.getKey());
            var rows=new StringJoiner(",");
            for(int y=0;y<c.rows;y++){
                var row=new StringBuilder();
                for(int x=0;x<c.columns;x++) row.append(x==c.column && y==c.row?symbol:"\\u0000");
                rows.add("\""+row+"\"");
            }
            json.append(",{\"type\":\"bitmap\",\"file\":\"").append(c.file).append("\",\"height\":").append(c.height)
                    .append(",\"ascent\":").append(c.ascent).append(",\"chars\":[").append(rows).append("]}");
            int width=Math.round(c.inkWidth*((float)c.height/c.cellHeight));
            glyphs.put(entry.getKey(),new Glyph(symbol,width,c.height,width+1));
        }
        files.put(path,json.append("]}").toString().getBytes(StandardCharsets.UTF_8));
        return new Result(new ResourcePack(files.entrySet().stream().map(e->new PackEntry(e.getKey(),e.getValue())).toList()),glyphs);
    }
    public static Result compile(String namespace, Map<String,Sprite> sprites,int ascent) throws IOException {
        if (sprites.isEmpty()) throw new IllegalArgumentException("Empty font catalog");
        return compile(namespace,sprites,sprites.values().iterator().next().image().getHeight(),ascent);
    }
    /** Compiles equal source cells at a logical display height independent of the source dimensions. */
    public static Result compile(String namespace, Map<String,Sprite> sprites,int displayHeight,int ascent) throws IOException {
        if (!namespace.matches("[a-z0-9_]+") || sprites.isEmpty() || sprites.size()>256)
            throw new IllegalArgumentException("Invalid font catalog");
        var ordered=new TreeMap<>(sprites);
        var first=ordered.firstEntry().getValue().image();
        int w=first.getWidth(),h=first.getHeight();
        if (displayHeight<1 || ascent>displayHeight) throw new IllegalArgumentException("Invalid bitmap height or ascent");
        float scale=(float)displayHeight/h;
        if ((double)scale*w+1.5>Integer.MAX_VALUE) throw new IllegalArgumentException("Scaled advance exceeds integer range");
        int cols=Math.min(16,sprites.size()), rows=Math.ceilDiv(sprites.size(),cols);
        var atlas=new BufferedImage(w*cols,h*rows,BufferedImage.TYPE_INT_ARGB);
        var graphics=atlas.createGraphics();
        var glyphs=new TreeMap<String,Glyph>();
        var chars=new ArrayList<String>();
        var codes=new HashSet<Integer>();
        var row=new StringBuilder();
        int i=0;
        try {
            for(var entry:ordered.entrySet()) {
                var sprite=entry.getValue(); var image=sprite.image(); int cp=sprite.codepoint();
                if (cp<0xe100 || cp>0xf8ff || !codes.add(cp) || image.getWidth()!=w || image.getHeight()!=h)
                    throw new IllegalArgumentException("Invalid sprite: "+entry.getKey());
                int width=(int)(inkWidth(image)*scale+0.5d);
                graphics.drawImage(image,i%cols*w,i/cols*h,null);
                String symbol=Character.toString(cp);
                glyphs.put(entry.getKey(),new Glyph(symbol,width,displayHeight,width+1));
                row.append(symbol);
                if (++i%cols==0 || i==sprites.size()) {
                    row.append("\\u0000".repeat((cols-i%cols)%cols));
                    chars.add("\""+row+"\""); row.setLength(0);
                }
            }
        } finally { graphics.dispose(); }
        var advances=new StringJoiner(",");
        for(int bit=0;bit<10;bit++) for(int sign:new int[]{1,-1})
            advances.add("\""+space(sign*(1<<bit))+"\":"+sign*(1<<bit));
        var font="{\"providers\":[{\"type\":\"space\",\"advances\":{"+advances+"}},{\"type\":\"bitmap\",\"file\":\""+
                namespace+":font/journal.png\",\"height\":"+displayHeight+",\"ascent\":"+ascent+",\"chars\":["+String.join(",",chars)+"]}]}";
        var png=new ByteArrayOutputStream(); ImageIO.write(atlas,"png",png);
        return new Result(new ResourcePack(List.of(new PackEntry("assets/"+namespace+"/font/journal.json",font.getBytes(StandardCharsets.UTF_8)),
                new PackEntry("assets/"+namespace+"/textures/font/journal.png",png.toByteArray()))),glyphs);
    }
}
