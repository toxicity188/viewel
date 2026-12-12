/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

package io.github.toxicity188.viewel.demo;

import io.github.toxicity188.viewel.pack.Raster;

import javax.imageio.ImageIO;
import javax.net.ssl.HttpsURLConnection;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.ByteBuffer;

/** Downloads bounded standard skins and extracts opaque face pixels with the hat layer composited. */
final class JournalPortrait {
    private static final int MAX_BYTES = 64 * 1024;

    static Raster load(URL texture) throws IOException {
        if (!"textures.minecraft.net".equalsIgnoreCase(texture.getHost()) || !texture.getPath().matches("/texture/[0-9a-fA-F]{32,64}")) {
            throw new IOException("Unsupported player texture URL");
        }
        var url = URI.create("https://textures.minecraft.net" + texture.getPath()).toURL();
        var connection = (HttpsURLConnection) url.openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(3000);
        connection.setReadTimeout(3000);
        try (var stream = connection.getInputStream()) {
            return decode(stream);
        } finally {
            connection.disconnect();
        }
    }

    static Raster decode(InputStream stream) throws IOException {
        var data = stream.readNBytes(MAX_BYTES + 1);
        if (data.length < 33 || data.length > MAX_BYTES) throw new IOException("Invalid skin length");
        var header = ByteBuffer.wrap(data);
        if (header.getLong() != 0x89504e470d0a1a0aL || header.getInt(16) != 64 || (header.getInt(20) != 32 && header.getInt(20) != 64)) {
            throw new IOException("Expected a standard player skin PNG");
        }
        var skin = ImageIO.read(new ByteArrayInputStream(data));
        if (skin == null) throw new IOException("Unreadable skin");
        return face(skin);
    }

    static Raster face(BufferedImage skin) {
        var face = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
        var graphics = face.createGraphics();
        try {
            graphics.drawImage(skin, 0, 0, 8, 8, 8, 8, 16, 16, null);
            graphics.drawImage(skin, 0, 0, 8, 8, 40, 8, 48, 16, null);
        } finally {
            graphics.dispose();
        }
        return Raster.image(face);
    }
}
