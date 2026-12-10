package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.viewel.pack.BitmapFont;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;

import javax.imageio.ImageIO;
import javax.net.ssl.HttpsURLConnection;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.ByteBuffer;
import java.util.Map;

/** One shared set of font masks paints the face and hat of any standard player skin. */
final class JournalPortrait {
    private static final int FIRST_ROW = 0xed00;
    private static final int MAX_BYTES = 64 * 1024;

    static void masks(Map<String, BitmapFont.Sprite> plates, int size) {
        for (int row = 0; row < 8; row++) {
            var mask = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB);
            mask.setRGB(0, row, 0xffffffff);
            plates.put("portrait_row_" + row, new BitmapFont.Sprite(FIRST_ROW + row, mask, size, 7));
        }
    }

    static Component load(URL texture, int size) throws IOException {
        if (!"textures.minecraft.net".equalsIgnoreCase(texture.getHost()) || !texture.getPath().matches("/texture/[0-9a-fA-F]{32,64}")) {
            throw new IOException("Unsupported player texture URL");
        }
        var url = URI.create("https://textures.minecraft.net" + texture.getPath()).toURL();
        var connection = (HttpsURLConnection) url.openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(3000);
        try (var stream = connection.getInputStream()) {
            var data = stream.readNBytes(MAX_BYTES + 1);
            if (data.length < 33 || data.length > MAX_BYTES) throw new IOException("Invalid skin length");
            var header = ByteBuffer.wrap(data);
            if (header.getLong() != 0x89504e470d0a1a0aL || header.getInt(16) != 64 || (header.getInt(20) != 32 && header.getInt(20) != 64)) {
                throw new IOException("Expected a standard player skin PNG");
            }
            var skin = ImageIO.read(new ByteArrayInputStream(data));
            if (skin == null) throw new IOException("Unreadable skin");
            return render(skin, size);
        } finally {
            connection.disconnect();
        }
    }

    static Component render(BufferedImage skin, int size) {
        var face = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        var graphics = face.createGraphics();
        try {
            graphics.drawImage(skin, 0, 0, 8, 8, 8, 8, 16, 16, null);
            graphics.drawImage(skin, 0, 0, 8, 8, 40, 8, 48, 16, null);
        } finally {
            graphics.dispose();
        }
        var text = Component.text().font(Key.key("viewel:journal"));
        var spacing = Component.text(BitmapFont.space(-1));
        for (int y = 0; y < 8; y++) {
            if (y > 0) text.append(Component.text(BitmapFont.space(-size)));
            for (int x = 0; x < 8; x++) {
                text.append(Component.text(String.valueOf((char) (FIRST_ROW + y)), TextColor.color(face.getRGB(x, y) & 0xffffff)));
                text.append(spacing);
            }
        }
        return text.build();
    }
}
