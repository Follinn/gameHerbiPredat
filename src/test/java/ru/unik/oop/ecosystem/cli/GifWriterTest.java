package ru.unik.oop.ecosystem.cli;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Проверки кодировщика GIF: структура файла и точное совпадение пикселей
 * после декодирования собственным разборщиком.
 */
class GifWriterTest {

    private static final int[] PALETTE = {
            0, 0, 0,
            255, 0, 0,
            0, 255, 0,
            0, 0, 255,
            255, 255, 0,
            255, 0, 255,
            0, 255, 255,
            255, 255, 255,
            128, 128, 128,
            64, 64, 64,
            32, 32, 32,
            96, 96, 96,
            160, 160, 160,
            200, 100, 50,
            50, 100, 200,
            10, 20, 30
    };

    @Test
    void writesHeaderTrailerAndFrames() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] frame = new byte[12];
        Arrays.fill(frame, (byte) 3);
        try (GifWriter writer = new GifWriter(out, 4, 3, PALETTE, 10, 0)) {
            writer.writeFrame(frame);
            writer.writeFrame(frame);
            assertEquals(2, writer.frames());
        }
        byte[] gif = out.toByteArray();
        assertEquals("GIF89a", new String(gif, 0, 6, java.nio.charset.StandardCharsets.US_ASCII));
        assertEquals(4, gif[6] & 0xFF);
        assertEquals(3, gif[8] & 0xFF);
        assertEquals(0x3B, gif[gif.length - 1] & 0xFF);
        assertEquals(2, countFrames(gif));
    }

    @Test
    void roundTripsGradientImage() throws IOException {
        int width = 40;
        int height = 30;
        byte[] pixels = new byte[width * height];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = (byte) ((i / 3 + i % 7) % 16);
        }
        byte[] decoded = roundTrip(width, height, pixels);
        assertArrayEquals(pixels, decoded);
    }

    @Test
    void roundTripsNoisyImageWithDictionaryReset() throws IOException {
        int width = 120;
        int height = 120;
        Random random = new Random(7);
        byte[] pixels = new byte[width * height];
        random.nextBytes(pixels);
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = (byte) (pixels[i] & 0x0F);
        }
        byte[] decoded = roundTrip(width, height, pixels);
        assertArrayEquals(pixels, decoded);
    }

    @Test
    void roundTripsSingleColour() throws IOException {
        byte[] pixels = new byte[16 * 16];
        Arrays.fill(pixels, (byte) 9);
        assertArrayEquals(pixels, roundTrip(16, 16, pixels));
    }

    @Test
    void rejectsWrongFrameSize() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GifWriter writer = new GifWriter(out, 4, 4, PALETTE, 10, 0)) {
            org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                    () -> writer.writeFrame(new byte[5]));
        }
    }

    private byte[] roundTrip(int width, int height, byte[] pixels) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GifWriter writer = new GifWriter(out, width, height, PALETTE, 10, 0)) {
            writer.writeFrame(pixels);
        }
        List<byte[]> frames = readFrames(out.toByteArray());
        assertEquals(1, frames.size());
        return frames.get(0);
    }

    private int countFrames(byte[] gif) {
        return readFrames(gif).size();
    }

    /** Минимальный разбор GIF89a: изображения и их LZW-данные. */
    private List<byte[]> readFrames(byte[] gif) {
        List<byte[]> frames = new ArrayList<>();
        int pos = 13; // заголовок и дескриптор экрана
        int packed = gif[10] & 0xFF;
        if ((packed & 0x80) != 0) {
            pos += 3 * (1 << ((packed & 0x07) + 1));
        }
        while (pos < gif.length) {
            int block = gif[pos++] & 0xFF;
            if (block == 0x3B) {
                break;
            }
            if (block == 0x21) {
                pos++; // метка расширения
                pos = skipBlocks(gif, pos);
            } else if (block == 0x2C) {
                int width = (gif[pos + 4] & 0xFF) | ((gif[pos + 5] & 0xFF) << 8);
                int height = (gif[pos + 6] & 0xFF) | ((gif[pos + 7] & 0xFF) << 8);
                int localPacked = gif[pos + 8] & 0xFF;
                pos += 9;
                if ((localPacked & 0x80) != 0) {
                    pos += 3 * (1 << ((localPacked & 0x07) + 1));
                }
                int minCodeSize = gif[pos++] & 0xFF;
                byte[] data = collectBlocks(gif, pos);
                pos = skipBlocks(gif, pos);
                frames.add(decode(data, minCodeSize, width * height));
            } else {
                throw new IllegalStateException("Неизвестный блок GIF: " + block);
            }
        }
        return frames;
    }

    private int skipBlocks(byte[] gif, int pos) {
        while (true) {
            int size = gif[pos++] & 0xFF;
            if (size == 0) {
                return pos;
            }
            pos += size;
        }
    }

    private byte[] collectBlocks(byte[] gif, int pos) {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        while (true) {
            int size = gif[pos++] & 0xFF;
            if (size == 0) {
                return data.toByteArray();
            }
            data.write(gif, pos, size);
            pos += size;
        }
    }

    /** Декодер LZW по правилам формата GIF. */
    private byte[] decode(byte[] data, int minCodeSize, int expected) {
        int clear = 1 << minCodeSize;
        int end = clear + 1;
        int codeSize = minCodeSize + 1;
        List<byte[]> table = new ArrayList<>();
        resetTable(table, clear);
        int nextCode = end + 1;
        byte[] previous = null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int acc = 0;
        int bits = 0;
        int pos = 0;
        while (true) {
            while (bits < codeSize) {
                if (pos >= data.length) {
                    return out.toByteArray();
                }
                acc |= (data[pos++] & 0xFF) << bits;
                bits += 8;
            }
            int code = acc & ((1 << codeSize) - 1);
            acc >>>= codeSize;
            bits -= codeSize;
            if (code == clear) {
                resetTable(table, clear);
                nextCode = end + 1;
                codeSize = minCodeSize + 1;
                previous = null;
                continue;
            }
            if (code == end) {
                return out.toByteArray();
            }
            byte[] entry;
            if (previous == null) {
                entry = table.get(code);
                out.write(entry, 0, entry.length);
                previous = entry;
                continue;
            }
            if (code < table.size() && table.get(code) != null) {
                entry = table.get(code);
            } else if (code == nextCode) {
                entry = new byte[previous.length + 1];
                System.arraycopy(previous, 0, entry, 0, previous.length);
                entry[previous.length] = previous[0];
            } else {
                throw new IllegalStateException("Некорректный код LZW: " + code);
            }
            out.write(entry, 0, entry.length);
            byte[] added = new byte[previous.length + 1];
            System.arraycopy(previous, 0, added, 0, previous.length);
            added[previous.length] = entry[0];
            if (nextCode < 4096) {
                table.add(nextCode, added);
                nextCode++;
                if (nextCode == (1 << codeSize) && codeSize < 12) {
                    codeSize++;
                }
            }
            previous = entry;
        }
    }

    private void resetTable(List<byte[]> table, int clear) {
        table.clear();
        for (int i = 0; i < clear; i++) {
            table.add(new byte[]{(byte) i});
        }
        table.add(null);
        table.add(null);
    }

    @Test
    void decodedLengthMatchesFrame() throws IOException {
        byte[] pixels = new byte[8 * 5];
        byte[] decoded = roundTrip(8, 5, pixels);
        assertEquals(pixels.length, decoded.length);
        assertTrue(decoded.length > 0);
    }
}
