/*
 * This source file is part of Viewel.
 * Copyright (c) 2026 toxicity188
 * SPDX-License-Identifier: MIT
 * See LICENSE.md for the full license text.
 */

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;

/**
 * Creates intentionally oversized control cells exclusively for the isolated client fixture.
 */
class FontBoundary {
    public static void main(String[] args) throws IOException {
        int[][] cases = {{128, 128, 512}, {256, 256, 512}, {512, 512, 128}, {256, 257, 256}, {257, 256, 256}};
        int[] colors = {0xff00ff, 0x00ffff, 0xff8800, 0x55ff00, 0x3366ff};
        if (args[0].equals("measure")) {
            BufferedImage image = ImageIO.read(Path.of(args[1]).toFile());
            for (int i = 0; i < colors.length; i++) {
                int count = 0;
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        if ((image.getRGB(x, y) & 0xffffff) == colors[i]) {
                            count++;
                        }
                    }
                }
                System.out.println("Cell " + cases[i][0] + "x" + cases[i][1] + ": " + count + " exact marker pixels");
                if ((count >= 16) != (i < 2)) throw new AssertionError("Unexpected marker coverage");
            }
            return;
        }
        try (var zip = new ZipOutputStream(Files.newOutputStream(Path.of(args[0])))) {
            write(zip, "pack.mcmeta", "{\"pack\":{\"description\":\"Viewel font boundary fixture\",\"min_format\":[104,0],\"max_format\":[104,0]}}");
            var font = new java.util.StringJoiner(",", "{\"providers\":[", "]}");
            for (int i = 0; i < cases.length; i++) {
                int[] c = cases[i];
                var image = new BufferedImage(c[0], c[1], BufferedImage.TYPE_INT_ARGB);
                // A compact marker remains visible on screen even with display height 512.
                for (int y = 0; y < 8; y++) {
                    for (int x = 0; x < 8; x++) {
                        image.setRGB(x, y, 0xff000000 | colors[i]);
                    }
                }
                zip.putNextEntry(new ZipEntry("assets/viewel_test/textures/font/cell" + i + ".png"));
                ImageIO.write(image, "png", zip);
                zip.closeEntry();
                font.add("{\"type\":\"bitmap\",\"file\":\"viewel_test:font/cell" + i + ".png\",\"height\":" + c[2]
                    + ",\"ascent\":7,\"chars\":[\"" + (char) (0xe800 + i) + "\"]}");
            }
            write(zip, "assets/viewel_test/font/boundary.json", font.toString());
        }
    }

    private static void write(ZipOutputStream zip, String path, String value) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(value.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
